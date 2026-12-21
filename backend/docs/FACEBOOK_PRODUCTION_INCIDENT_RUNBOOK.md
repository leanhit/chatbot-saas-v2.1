# Facebook Messenger Production Incident Runbook

Runbook này áp dụng cho webhook, Kafka, token và outbound Facebook Messenger. Mục tiêu là khôi phục dịch vụ mà không làm lộ credential, nhân đôi tin nhắn hoặc làm mất event.

## Guardrails

- Không đưa App Secret, access token, webhook signature, PSID, nội dung hội thoại hoặc nguyên payload vào ticket/chat/log chia sẻ.
- Log ứng dụng có thể chứa page ID hoặc nội dung tin nhắn; chỉ truy cập trong hệ thống được phân quyền và chỉ trích xuất phần tối thiểu cần thiết.
- Không tắt signature verification trong production để “khắc phục tạm”.
- Không tạo hoặc thay `FACEBOOK_CREDENTIAL_ENCRYPTION_KEY_V1/V2` khi xử lý token lỗi. Mất key có thể khiến credential đã mã hóa không giải mã được.
- Không xóa/reset Kafka offset, xóa topic, sửa trạng thái DB hoặc tự publish lại event/outbound. Replay chỉ được thực hiện qua endpoint `/api/facebook/webhook/dedup/replay` cho tenant OWNER/system ADMIN; endpoint reset dedup terminal để redelivery đã có thể reclaim, không lưu hoặc phát lại payload.
- Dashboard token health là số lượt quan sát tổng hợp, không phải số page/token duy nhất; dashboard không xác định page bị ảnh hưởng.

## Triage ban đầu

1. Ghi lại alert name, thời điểm bắt đầu, severity, môi trường và thời điểm deploy gần nhất. Không chép token, PSID hay message body vào incident log.
2. Mở dashboard [Facebook Token Health](../monitoring/grafana/dashboards/json/facebook-token-health.json) và kiểm tra trạng thái `spring-boot` trong Prometheus. Để xem chi tiết từng page, dùng mục Token Health tại `/penny-connections` trong tenant context tương ứng.
3. Kiểm tra health và alert:

   ```bash
   curl -fsS http://localhost:8080/actuator/health
   curl -fsS http://localhost:9090/-/healthy
   curl -fsS 'http://localhost:9090/api/v1/targets?state=active'
   curl -fsS http://localhost:9093/-/healthy
   curl -fsS http://localhost:9093/api/v2/alerts
   ```

4. Nếu cần log backend, dùng log viewer được phân quyền có filter/redaction tại chỗ. Không dump raw backend logs ra terminal/ticket vì một số code path có thể ghi nội dung tin nhắn. Kafka/monitoring container logs không chứa message body:

   ```bash
   docker logs --since=15m chatbot_saas_kafka
   docker compose -f backend/docker-compose.monitoring.yml logs --since=15m prometheus alertmanager grafana
   ```

5. Trước khi thay đổi cấu hình hoặc khởi động lại, xác nhận deploy gần nhất, sức khỏe Kafka và khả năng truy cập Graph API; lưu thời điểm và người thực hiện.

## Xử lý theo alert

### `FacebookWebhookAppSecretMissing` — critical

1. Xác nhận secret `FACEBOOK_APP_SECRET` có trong secret manager/deploy environment; không in giá trị ra terminal hoặc `docker inspect`.
2. Không nhầm App Secret với key mã hóa credential `FACEBOOK_CREDENTIAL_ENCRYPTION_KEY_V1`.
3. Nếu vừa cập nhật secret, recreate/rollout ứng dụng theo quy trình deploy để process nhận cấu hình mới.
4. Xác nhận metric `facebook_webhook_app_secret_configured` có giá trị `1` và alert đã resolved. Không tắt HMAC để duy trì nhận webhook.

### `FacebookWebhookSignatureMismatch` — warning

1. Kiểm tra cấu hình Facebook App và backend dùng cùng App Secret, cũng như secret có được cập nhật đồng bộ trong lần deploy gần nhất không.
2. Xác nhận Facebook gửi `X-Hub-Signature-256`; không ghi hoặc chia sẻ raw signature/payload.
3. Kiểm tra thay đổi gần đây về endpoint, proxy/body transformation hoặc cấu hình webhook.
4. Webhook bị từ chối sẽ không được xử lý; sửa cấu hình nguồn và để Facebook gửi lại theo cơ chế retry. Không phát lại payload từ log.

### `FacebookTokenExpired`, `FacebookTokenExpiringSoon`, `FacebookTokenRevocationSuspected`

1. Các metric không có page/tenant label. Tìm connection cần xử lý tại `/penny-connections`; chỉ tenant OWNER hoặc system ADMIN mới xem được, và dữ liệu được giới hạn theo tenant đang chọn. Không suy ra số page từ counter.
2. `ExpiringSoon` là token được quan sát sắp hết hạn trong một giờ; `Expired` là quan sát token hết hạn; `RevocationSuspected` nghĩa là refresh logic đánh dấu nghi ngờ sau chính sách retry/failure, không xác nhận chắc chắn Facebook đã revoke token. Không có observation cũng không chứng minh mọi token đều khỏe.
3. Kiểm tra lỗi Graph API, trạng thái refresh và quyền của Facebook App. Force-refresh thủ công chỉ dành cho system ADMIN; không liên tục refresh khi nguyên nhân là quyền/ủy quyền.
4. Nếu refresh không thể khôi phục token hoặc cần cấp lại quyền, yêu cầu owner của page kết nối lại qua OAuth flow được hỗ trợ; không yêu cầu gửi token qua chat/ticket.
5. Chỉ xác nhận khôi phục sau khi connection hợp lệ, thao tác cần token thành công và alert không còn tăng. Không xoay encryption key để sửa lỗi token.

### `FacebookOutboundFailureBurst`, `FacebookOutboundDeadLetter` — warning/critical

1. Kiểm tra metric theo trạng thái:

   ```promql
   sum(increase(facebook_outbound_messages_total{status="failed"}[5m]))
   sum(increase(facebook_outbound_messages_total{status="dlq"}[15m]))
   ```

2. Kiểm tra loại lỗi Graph API, token/quyền, recipient hợp lệ và messaging window. Xem `last_error` chỉ trong công cụ DB được phân quyền; không đọc/chia sẻ `payload` hoặc `recipient_psid`.
3. Retry tự động hiện chỉ dành cho HTTP 429 đã xác nhận. Lỗi permanent hoặc kết quả gửi không xác định có thể vào DLQ để tránh gửi trùng.
4. Đếm trạng thái outbound trong database/schema nơi migration Facebook Spokes được áp dụng nếu cần; chỉ truy vấn tổng hợp, không lấy payload:

   ```sql
   SELECT status, COUNT(*)
   FROM facebook_outbound_messages
   WHERE created_at >= now() - interval '1 hour'
   GROUP BY status
   ORDER BY status;
   ```

5. Chưa có thao tác admin an toàn để retry DLQ. Không đổi `status` thủ công; khắc phục nguyên nhân, lưu danh sách xử lý qua workflow được phê duyệt và escalate cho người phụ trách để quyết định phương án khôi phục.

### `FacebookWebhookKafkaFallbackBurst`, `FacebookWebhookDeadLetter`

1. `FacebookWebhookKafkaFallbackBurst` nghĩa là ít nhất 5 webhook trong 5 phút dùng synchronous fallback vì publish không thành công. Nếu fallback cũng lỗi, webhook trả HTTP 503 để Facebook có thể gửi lại.
2. `FacebookWebhookDeadLetter` chỉ tăng khi consumer đã retry tối đa 3 lần với backoff 2 giây và DLT recoverer xác nhận event đã được chuyển vào `facebook-events.DLT`.
3. Kiểm tra consumer group lag và trạng thái broker bằng công cụ Kafka được phê duyệt:

   ```bash
   docker exec chatbot_saas_kafka kafka-consumer-groups \
     --bootstrap-server chatbot_saas_kafka:9092 \
     --describe --group facebook-consumer-group
   ```

4. Dùng công cụ Kafka nội bộ để kiểm tra metadata/offset của DLT; không dump event body hoặc reset consumer offset. Giữ nguyên DLT để bảo toàn bằng chứng và escalate trước mọi hành động replay.
5. Nếu có lỗi hạ tầng, khôi phục broker/consumer trước; theo dõi lag và error logs sau khi service hoạt động lại. Xác nhận event cụ thể đã được xử lý qua trạng thái DB được phân quyền trước khi yêu cầu thêm lần gửi từ Facebook.

## Xác nhận khôi phục và đóng incident

- Prometheus target `spring-boot` đang `UP`, `/actuator/health` healthy, và alert đã resolved.
- Kafka consumer lag không tăng bất thường; kiểm tra DLT bằng metadata/offset, không bằng cách đọc công khai payload.
- Outbound `FAILED`/`DLQ` không tiếp tục tăng; không retry thủ công khi chưa xác nhận trạng thái phía Facebook.
- Webhook thử nghiệm bằng page/test account được xử lý đúng; không dùng nội dung người dùng thật để smoke test.
- Ghi nguyên nhân gốc, thời điểm, thay đổi đã thực hiện, người phê duyệt và việc cần bổ sung (đặc biệt công cụ replay/alert DLT nếu incident liên quan).

## Điều kiện bắt buộc cho thông báo Alertmanager

File [alertmanager.yml](../monitoring/alertmanager.yml) lấy SMTP password từ file deployment-only `backend/monitoring/secrets/alertmanager_smtp_password`, được mount read-only vào Alertmanager; Compose được cấu hình để từ chối deploy nếu file chưa tồn tại thay vì tự tạo thư mục. Thư mục secret đã được thêm vào `.gitignore`. SMTP bắt buộc dùng TLS (`smtp_require_tls: true`). Slack/webhook không được cấu hình mặc định; route mặc định gửi qua email. Tạo file từ secret manager trên host, đặt owner UID:GID `65534:65534` và mode `0400` (user của image Alertmanager v0.25.0), recreate container sau khi xoay secret, rồi gửi thử thành công; xác nhận subject/body phân biệt trạng thái `firing` và `resolved` trước khi coi email alert là hoạt động. Không in nội dung file ra log/terminal.

`app-deploy/docker-compose.yml` yêu cầu `FACEBOOK_APP_ID` và `FACEBOOK_APP_SECRET` từ `app-deploy/.env` và chuyển chúng vào backend container. Sau khi thay đổi `.env`, recreate container; không dùng `docker inspect` hoặc lệnh in environment để kiểm tra secret.

Trước deploy/thay đổi route, chạy các lệnh xác thực cấu hình Alertmanager/Prometheus trong mục ghi chú deploy tại [KE_HOACH_NANG_CAP_FACEBOOK.md](../../KE_HOACH_NANG_CAP_FACEBOOK.md). Không commit credential thật vào repository.
