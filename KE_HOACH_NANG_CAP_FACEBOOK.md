# Kế hoạch nâng cấp Facebook Messenger

Tài liệu này dành riêng cho Facebook Messenger và bám theo implementation hiện có trong repository.

> Phạm vi: `backend/src/main/java/com/chatbot/spokes/facebook/**` (91 file).
> Ngày lập: `2026-12-24` (chuẩn hóa tài liệu; nội dung kế hoạch ban đầu được giữ).
> Điểm chạm chéo: `core/penny`, `core/message`, `config`, Kafka, Redis, OAuth và deployment secrets.

## 1. Tóm tắt điều hành

- Tiếp nhận và xử lý webhook Facebook an toàn.
- Đảm bảo tenant/page/MID không bị cross-tenant hoặc replay.
- Hoàn thiện outbound text/attachment/template theo hợp đồng Graph API.
- Mã hóa và xoay credential an toàn.
- Có retry/DLQ, metric, alert và test end-to-end.
- Giữ canonical channel DTO thống nhất để phục vụ Unified Inbox.

### Implementation record

- [x] Sprint F1 — webhook fail-closed đã implement ở mức service.
- [x] Ambiguous page mapping đã reject thay vì route tenant đầu tiên.
- [x] OAuth state one-time/expiry và server-side authorization-code exchange.
- [x] Credential encryption at rest bằng AES-256-GCM, keyring theo version và startup migration.
- [x] Sprint F2 — persisted inbound dedup đã implement.
- [x] Inbound processing lease và fencing token cho crash recovery.
- [x] Read/delivery được map vào `Message.deliveredAt/readAt`.
- [x] Referral payload được lưu như message provenance.
- [x] Kafka retry/DLQ riêng cho Facebook event.
- [x] Sprint F3 — outbound reconciliation record đã implement.
- [x] Outbound idempotency dùng caller key hoặc operation ID riêng, không suy ra từ nội dung.
- [x] Provider message ID được lưu sau Graph API response.
- [x] Retry backoff/DLQ state logic và permanent Graph error guard.
- [x] Canonical outbound metadata được lưu và map cho text, image/video/audio/file, quick reply và template.
- [x] Kiểm tra outbound 24 giờ dựa trên inbound user cuối cùng; chặn thiếu timestamp/tag không hợp lệ.
- [x] Scheduled retry worker, atomic claim và đưa các lần gửi có kết quả không xác định vào DLQ.
- [x] Metrics cơ bản cho signature, dedup duplicate, Kafka fallback, page ambiguity, inbound latency, outbound status và token health.
- [x] Sprint F3 — outbound completeness: canonical payload, messaging window/tag purpose, reconciliation, retry/DLQ, sender actions, persistent menu, list/product templates.
- [x] Sprint F4 — observability và E2E composed (Kafka integration, dashboard token, incident runbook, per-page drilldown, persistence smoke và processor/bot/Graph regression đều đã có).
- [x] Backend và UI per-page token health drilldown được tenant-scope; tenant OWNER/system ADMIN được xem, force-refresh chỉ dành cho system ADMIN.

### Đối chiếu P0/P1/P2 với code hiện tại (`2026-12-24`)

- **P0 3.1 Webhook security fail-open — ĐÃ VÁ (`2026-12-24`):** `FacebookWebhookService.verifySignature()` từ chối khi thiếu/placeholder App Secret hoặc thiếu/sai signature; đã tách danh sách profile ngăn cách bởi dấu phẩy (`isProductionProfile()`, hỗ trợ kiểu `aws, prod`), và `verifyWebhook()` dùng `MessageDigest.isEqual` (constant-time, null-safe).
- **P0 3.2 Page ownership ambiguity — ĐÃ VÁ:** `spokes/V1__baseline.sql` có `uk_facebook_connection_tenant_page (tenant_id, page_id)` và `FacebookWebhookService.findTenantIdByPageId()` trả `null` + gọi `recordAmbiguousPageMapping()` khi 1 `pageId` thuộc nhiều tenant.
- **P0 3.3 Credential encryption at rest — ĐÃ VÁ:** `FacebookConnection` lưu `token_key_version`, `FacebookCredentialEncryptionMigration` xoay/migrate key theo batch.
- **P0 3.4 OAuth state CSRF — ĐÃ VÁ:** `FbAutoConnectController` có `/oauth/start` & `/oauth/callback`; `facebook.autoconnect.legacy-token-endpoints.enabled` mặc định `false`.
- **P1 4.1 Dedup bền vững — ĐÃ VÁ (`2026-12-24`):** `spokes/V4` unique `(tenant_id, page_id, mid)`, `V8` lease, `V9` index retention. Đã sửa `FacebookEventProcessor.extractMid()` cho reaction thành `reaction:<senderId>:<action>:<emoji>:<mid>[:<timestamp>]` để không trùng MID tin nhắn gốc.
- **P1 4.2 Read/delivery state — ĐÃ VÁ:** `handleRead()`/`handleDelivery()` cập nhật `readAt`/`deliveredAt` tenant-scoped và không tạo `Conversation`/`Customer` mới.
- **P1 4.3 Referral/opt-in — ĐÃ VÁ:** `handleReferral()` lưu metadata `ref`, `source`, `adId`, `postId` với nội dung `[Referral] ...` (không rỗng).
- **P2 Rate limit webhook — ĐÃ VÁ (`2026-12-24`):** Chuyển `@Autowired` sang constructor 3 tham số của `FacebookWebhookController` để Spring inject `FacebookWebhookRateLimiter`; thêm `FacebookWebhookControllerRateLimitTest`.

Các checkbox trên là trạng thái triển khai được ghi nhận trước đây; mục đối chiếu ngày `2026-12-24` ở trên ưu tiên hơn các đoạn mô tả phát hiện cũ (“hiện tại thiếu…”) được giữ bên dưới để lưu lịch sử.

## 2. Danh sách lỗi chi tiết và trạng thái

Đã có:

- [FacebookWebhookController.java](/home/ubuntu/ltanh/chatbot-saas/chatbot-saas-v2.1/backend/src/main/java/com/chatbot/spokes/facebook/webhook/controller/FacebookWebhookController.java)
  - Xác thực webhook GET.
  - Nhận POST, đọc `X-Hub-Signature-256` và `X-Hub-Signature`.
- [FacebookWebhookService.java](/home/ubuntu/ltanh/chatbot-saas/chatbot-saas-v2.1/backend/src/main/java/com/chatbot/spokes/facebook/webhook/service/FacebookWebhookService.java)
  - Resolve tenant/page.
  - HMAC HMAC-SHA256/SHA1.
  - Kafka producer + synchronous fallback.
- [FacebookEventProcessor.java](/home/ubuntu/ltanh/chatbot-saas/chatbot-saas-v2.1/backend/src/main/java/com/chatbot/spokes/facebook/webhook/processor/FacebookEventProcessor.java)
  - Text, attachment, quick reply, postback, reaction, read, delivery.
  - Dedup bền vững theo tenant/page/MID, có lease xử lý 15 phút.
  - Tenant context cleanup.
- [FacebookMessengerService.java](/home/ubuntu/ltanh/chatbot-saas/chatbot-saas-v2.1/backend/src/main/java/com/chatbot/spokes/facebook/messenger/service/FacebookMessengerService.java)
  - Text và image outbound.
  - Retry 3 lần.
- [FacebookChannelAdapter.java](/home/ubuntu/ltanh/chatbot-saas/chatbot-saas-v2.1/backend/src/main/java/com/chatbot/spokes/facebook/adapter/FacebookChannelAdapter.java)
  - Normalize inbound/outbound.
  - Dispatch theo connection.
- [FacebookTokenManager.java](/home/ubuntu/ltanh/chatbot-saas/chatbot-saas-v2.1/backend/src/main/java/com/chatbot/spokes/facebook/token/service/FacebookTokenManager.java)
  - JIT refresh.
- [FacebookTokenRefreshService.java](/home/ubuntu/ltanh/chatbot-saas/chatbot-saas-v2.1/backend/src/main/java/com/chatbot/spokes/facebook/service/FacebookTokenRefreshService.java)
  - Proactive/reactive refresh, retry và revoked tracking.
- Tenant isolation cho phần lớn connection/event lookup.
- Page access token được mask trong [FacebookConnectionResponseMapper.java](/home/ubuntu/ltanh/chatbot-saas/chatbot-saas-v2.1/backend/src/main/java/com/chatbot/spokes/facebook/connection/mapper/FacebookConnectionResponseMapper.java).

### 2.1 Critical (P0) cần đối chiếu

### 3.1 Webhook security fail-open

Hiện tại thiếu App Secret hoặc placeholder sẽ bỏ qua signature verification.

Yêu cầu:

- Production bắt buộc App Secret hợp lệ.
- Thiếu/mismatch signature → HTTP 401/403.
- Không log raw payload, signature hoặc token.
- Dev/test chỉ có thể disable bằng feature flag tối danh sách không production.

Acceptance:

- Không header → reject.
- Sai signature → reject.
- Đúng HMAC-SHA256 → process.
- Thiếu App Secret production → reject webhook, không fallback fail-open.

### 3.2 Page ownership ambiguity

Một page ID hiện có thể xuất hiện ở nhiều tenant hoặc nhiều connection; code đang chọn connection đầu tiên.

Yêu cầu:

- Unique mapping `(tenant_id, page_id)` trong database.
- Nếu webhook page ID map tới nhiều tenant:
  - Không route event.
  - Ghi audit/metric ambiguous-page.
  - Cần admin giải quyết mapping.
- Outbound bắt buộc tra connection theo cả `connectionId`, `tenantId`, `pageId`.

### 3.3 Mã hóa credential tại rest

Đã triển khai:

- `page_access_token` và `user_access_token` được mã hóa AES-256-GCM ở tầng JPA; ciphertext có nonce ngẫu nhiên và version.
- Keyring Facebook riêng, cấu hình bằng `FACEBOOK_CREDENTIAL_ENCRYPTION_CURRENT_KEY_VERSION`, `FACEBOOK_CREDENTIAL_ENCRYPTION_KEY_V1` và `FACEBOOK_CREDENTIAL_ENCRYPTION_KEY_V2`. Mỗi key phải là Base64 của 32 bytes; không lưu key trong repository.
- Startup migration chuyển plaintext cũ và ciphertext dùng key version cũ sang version hiện hành theo batch 100, bao gồm cả connection đã soft-delete. Migration mặc định bật; thiếu key cần thiết sẽ làm startup thất bại thay vì để plaintext tiếp tục tồn tại.
- `token_key_version` và `token_encryption_rotated_at` lưu metadata; ciphertext phiên bản cũ chỉ giải mã được khi key cũ còn trong keyring.
- Response connection tiếp tục mask token; giá trị token trong bộ nhớ được giải mã tự động khi đọc qua JPA.
- Phải cấu hình key hiện hành trước khi khởi động backend; dừng/drain bản backend cũ trước rollout để tránh instance cũ tiếp tục ghi plaintext.

Quy trình xoay key: thêm key mới vào keyring, đặt version hiện hành sang version mới và giữ key cũ cho tới khi startup migration hoàn tất trên toàn bộ instance; sau đó mới gỡ key cũ khỏi cấu hình.

Migration `spokes/V7` thêm metadata version và thời điểm xoay key. Token ciphertext được lưu tại các cột token hiện hữu để giữ tương thích với truy vấn và luồng tích hợp hiện tại.

Ghi chú bắt buộc khi deploy:

- `app-deploy/.env` là file ignored, không được đóng gói cùng Git; môi trường deploy mới phải lấy key từ secret backup/manager và đặt `FACEBOOK_CREDENTIAL_ENCRYPTION_CURRENT_KEY_VERSION=v1` cùng `FACEBOOK_CREDENTIAL_ENCRYPTION_KEY_V1` trước khi khởi động.
- `app-deploy/docker-compose.yml` chuyển hai biến này vào container. Sau khi cập nhật `.env`, phải recreate container ứng dụng để Docker áp dụng giá trị mới.
- `app-deploy/docker-compose.yml` cũng yêu cầu `FACEBOOK_APP_ID` và `FACEBOOK_APP_SECRET` từ file `.env` và chuyển vào backend; môi trường production phải cung cấp cả hai, không commit giá trị thật.
- Không tạo key mới thay cho key đã dùng để mã hóa dữ liệu hiện có. Tất cả instance phải dùng cùng keyring; giữ key version cũ cho tới khi migration hoàn tất trên tất cả instance.
- Backend mặc định validate key và chạy migration lúc startup; thiếu key, key sai định dạng hoặc thiếu key cũ cần giải mã sẽ làm deployment fail-fast.

### 3.4 OAuth state chống CSRF

Đã triển khai backend OAuth callback:

- `POST /api/connection/facebook/auto-connect/oauth/start?botId=...` yêu cầu owner/editor và trả authorization URL.
- State có entropy 256-bit; Redis chỉ lưu payload tenant/owner/bot theo SHA-256(state), TTL 10 phút.
- `GET /api/connection/facebook/auto-connect/oauth/callback` consume state atomically một lần, đổi authorization code phía server và chạy auto-connect trong tenant context đã bind.
- Callback không trả access token về trình duyệt.
- Các endpoint cũ nhận access token/page token trực tiếp bị tắt mặc định; chỉ có thể bật tạm qua `FACEBOOK_LEGACY_TOKEN_ENDPOINTS_ENABLED=true`.

Cấu hình bắt buộc cho môi trường triển khai:

- Đặt `FACEBOOK_REDIRECT_URI` trùng chính xác callback URL đã đăng ký trong Facebook App.
- Có thể điều chỉnh quyền qua `FACEBOOK_OAUTH_SCOPES`.
- OAuth callback dùng state đã bind tenant, user và bot; không dựa vào tenant header của callback.
- Quyền tạo kết nối được kiểm tra lúc bắt đầu OAuth và kiểm tra lại trong callback trước khi xử lý page; editor chỉ được dùng bot của mình.

Ghi chú: callback hiện trả kết quả API JSON trên trình duyệt; frontend cần khởi tạo flow bằng endpoint start và điều hướng browser tới `authorizationUrl`.

### 2.2 High (P1) cần đối chiếu

### 4.1 Dedup bền vững

Đã có persistent dedup theo tenant/page/MID, replay thủ công có bảo vệ OWNER/system ADMIN và retention cleanup opt-in. Replay không lưu payload; chỉ reset dedup để redelivery/Kafka redelivery được reclaim. Sự kiện `PROCESSING` không bị xóa hoặc replay trực tiếp.

Yêu cầu:

- Migration table `facebook_inbound_dedup` hoặc unique key trong messages.
- Unique `(tenant_id, page_id, mid)`.
- TTL retention theo cấu hình `facebook.inbound-dedup.retention-days`; mặc định `0` tắt purge, không tự chọn TTL.
- Request retry không xóa dedup sau exception; chỉ mark processing/release theo lease.
- Trạng thái `PROCESSING`, `PROCESSED`, `FAILED`.
- [x] Lease 15 phút cho phép reclaim `PROCESSING` bị kẹt; fencing token chỉ cho worker sở hữu claim hoàn tất trạng thái.

### 4.2 Read/delivery state

- Map delivery/read webhook vào message.
- Cập nhật `deliveredAt`, `readAt`.
- Khác biệt delivery read theo tenant/page/user.
- Không tạo Conversation hoặc Customer mới từ read/delivery event.

### 4.3 Referral/opt-in

- Phân tích `ref`, `ad_id`, `post_id`, referral payload.
- Lưu provenance vào message/conversation metadata.
- Không route referral thành text trống.

### 4.4 Outbound message

Đã hỗ trợ qua `OutboundChannelMessage.metadata`:

- Text, image, video, audio, file.
- Quick reply buttons.
- Button/template.
- 24-hour window dựa trên thời điểm inbound user cuối cùng và tag allowlist; `HUMAN_AGENT` giới hạn tối đa 7 ngày.
- Strict payload validation rejects unsupported message types, blank text, empty quick replies, non-HTTP attachment URLs, unsupported messaging tags, and tags without a matching declared purpose before persistence.

Còn thiếu:

- [x] Product/list template với template payload chuẩn, whitelist template type, giới hạn elements và validation payload trước persistence.
- [x] Persistent menu Graph API set/delete cho Facebook connection, tenant-scoped và OWNER/EDITOR management; token expiry retry follows the existing refresh policy.
- [x] Sender actions typing_on, typing_off and mark_seen.
- [x] Ràng buộc tag theo mục đích sử dụng; sender action không dùng tag và không phụ thuộc cửa sổ 24 giờ.

Outbound service cần nhận:

- `tenantId`
- `connectionId/pageId`
- `recipientPSID`
- canonical `OutboundChannelMessage`
- idempotency key

### 4.5 Outbound reconciliation

- Lưu provider message ID sau Graph API trả kết quả.
- Trạng thái `PENDING`, `SENT`, `DELIVERED`, `READ`, `FAILED`.
- Retry exponenential có backoff.
- DLQ riêng cho outbound Facebook.
- Scheduled worker gửi lại message đến hạn; chỉ retry phản hồi HTTP 429 đã xác nhận.
- Atomic claim tránh nhiều worker gửi cùng message; processing quá hạn hoặc lỗi có kết quả không xác định chuyển DLQ, không tự retry.
- Không retry token/permission error vô hạn.

### 2.3 Medium (P2) cần đối chiếu

- [x] Rate limit webhook theo tenant/page bằng Redis counter, với fail-open khi Redis lỗi; unresolved/ambiguous page dùng key page-only *(đã chuyển `@Autowired` sang constructor 3 tham số và thêm `FacebookWebhookControllerRateLimitTest`, pass `2026-12-24`)*.
- Metric:
  - [x] webhook signature accepted/rejected
  - [x] signature failure theo nguyên nhân với label hữu hạn
  - [x] dedup duplicate
  - [x] Kafka fallback
  - [x] event processing latency
  - [x] Kafka publish fallback and Facebook DLT recoveries
  - [x] outbound status success/failure/DLQ
  - [x] ambiguous page mapping
  - [x] token expiry và revocation suspicion (metric không gắn nhãn page/tenant để tránh cardinality cao)
- Alert:
  - [x] App Secret missing
  - [x] webhook signature mismatch tăng đột biến
  - [x] Kafka synchronous fallback burst và Facebook inbound event vào DLT
  - [x] outbound failure/DLQ tăng
  - [x] token expired/expiring và revocation suspicion
- [x] [Grafana dashboard tổng hợp token health](./backend/monitoring/grafana/dashboards/json/facebook-token-health.json): hết hạn, sắp hết hạn, nghi ngờ revoke và alert đang firing.
- [x] Backend per-page token health API được tenant-scope; UI drilldown có phân quyền OWNER/system ADMIN, force-refresh chỉ dành cho system ADMIN. Metrics không gắn tenant/page label.
- [x] Webhook replay tool chỉ OWNER/system ADMIN, reset dedup tenant/page/MID và để redelivery reclaim; không phát lại payload.

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

Migration nằm `spokes` hoặc `message` tùy ownership:

### Spokes

- Unique `(tenant_id, page_id)`.
- `token_key_version` và `token_encryption_rotated_at`; token được mã hóa tại chỗ trong các cột hiện hữu.
- Facebook connection health fields.
- `V4` inbound dedup, `V5` outbound reconciliation, `V6` processing lease cho outbound.
- `V7` credential encryption metadata, `V8` inbound processing lease.

### Message

- Outbound provider message ID.
- Read/delivery timestamps.
- Referral metadata.
- Facebook inbound dedup table.
- Facebook outbound retry/DLQ.
- `message/V8` bổ sung trạng thái delivery/read cho message.

Không dùng `ddl-auto` production.

## 4. Kế hoạch hoàn thiện theo đợt

### Sprint F1: Security và tenant isolation

1. Fail-closed webhook signature.
2. Reject ambiguous page mapping.
3. Tenant-scoped outbound lookup.
4. [x] Encrypted token at rest, including legacy data migration.
5. [x] OAuth state foundation; raw-token endpoints disabled by default.

Exit criteria:

- Không cross-tenant.
- Không fail-open khi thiếu secret production.
- Không API response chứa token.
- Test cross-tenant bắt buộc pass.

### Sprint F2: Dedup và webhook reliability

1. Persisted inbound dedup.
2. [x] Kafka retry/DLQ riêng cho Facebook.
3. [x] Processing lease; replay reset dedup thủ công cho OWNER/system ADMIN.
4. Read/delivery state.
5. Referral/opt-in.

Kafka reliability đã triển khai:

- Consumer Facebook dùng `facebookKafkaListenerContainerFactory` riêng; retry tối đa 3 lần với backoff 2 giây, sau đó publish vào `facebook-events.DLT` (topic được tạo cùng số partition với topic gốc).
- Lỗi deserialize, payload thiếu trường bắt buộc và lỗi processor đều được ném lại cho Kafka error handler; không ack thành công giả.
- Producer chờ broker acknowledgment tối đa 3 giây. Nếu publish lỗi thì xử lý đồng bộ; nếu fallback cũng lỗi, webhook trả HTTP 503 để bên gửi có thể retry.

Exit criteria:

- Re-delivery cùng MID chỉ xử lý một lần.
- Kafka consumer retry tối đa ba lần, sau đó chuyển event lỗi sang `facebook-events.DLT`; publish failure dùng synchronous fallback, nếu fallback cũng lỗi thì webhook trả HTTP 503 để Facebook gửi lại.
- Read/delivery không tạo conversation mới.

### Sprint F3: Outbound completeness

1. Attachment/video/audio/file.
2. Quick reply/template/button.
3. 24-hour/messaging tag validation dùng thời điểm inbound user cuối cùng và tag allowlist.
4. Outbound ID, canonical payload và reconciliation.
5. Scheduled retry/DLQ và metrics.

Exit criteria:

- Outbound theo canonical DTO.
- Không gửi ngoài 24-hour window không có tag hợp lệ.
- Retry không duplicate provider message.

### Sprint F4: Observability và E2E

1. [x] Basic metric counters and inbound processing timer.
2. [x] Prometheus alert thresholds cho Facebook token, webhook signature/App Secret và outbound failure/DLQ; rules ở [`backend/monitoring/rules/alerts.yml`](./backend/monitoring/rules/alerts.yml).
3. [x] Signed webhook replay test: valid HMAC is accepted, invalid HMAC rejected, and a repeated MID is dropped by persisted dedup claim.
4. [x] Kafka producer/consumer integration using Embedded Kafka and a signed webhook payload.
5. [x] Composed E2E webhook → Kafka → DB entities → processor/bot → Graph API. A signed webhook runs through Embedded Kafka, the real event processor/outbound service and Graph HTTP stub; separate H2 persistence, takeover/read-delivery and bot regression tests cover the remaining boundaries. The nearly-five-minute monolithic full-app context was intentionally replaced by this fast composed suite.
   - [x] Fast H2 persistence smoke added for Conversation, Message, inbound dedup and outbound reconciliation entities; bot and Kafka/Graph remain separately tested in the composed integration suite.
   - [x] Fast persistence smoke covers takeover/release state and tenant/page/MID dedup isolation.
6. [x] Aggregate Grafana token health dashboard and per-page UI drilldown use the tenant-scoped backend API, without adding tenant/page labels to metrics.
7. [x] [Production incident runbook](./backend/docs/FACEBOOK_PRODUCTION_INCIDENT_RUNBOOK.md) cho webhook, token, outbound, Kafka DLT, Alertmanager và replay dedup được phân quyền.

### Ghi chú deploy Alertmanager/Prometheus

- Monitoring stack dùng `backend/monitoring/prometheus.yml`, nạp rules từ `backend/monitoring/rules/*.yml`; giữ nguyên volume mount thư mục `monitoring/rules` trong `backend/docker-compose.monitoring.yml`.
- Trước khi bật Alertmanager, tạo `backend/monitoring/secrets/alertmanager_smtp_password` trên deployment host bằng secret manager; file được mount read-only, Compose sẽ báo lỗi nếu thiếu file, đặt owner UID:GID `65534:65534` và mode `0400` theo image v0.25.0, thư mục đã bị Git ignore. Cấu hình địa chỉ SMTP/nhận trong deployment-specific file; không commit credential thật. Nếu không dùng email, bỏ các `email_configs` hoặc route sang receiver đã được phê duyệt thay vì để file secret rỗng.
- SMTP bắt buộc TLS qua `smtp_require_tls: true`; dùng SMTP server hỗ trợ STARTTLS/TLS.
- Facebook webhook rate limit và dedup retention có cấu hình deployment: `FACEBOOK_WEBHOOK_RATE_LIMIT_ENABLED`, `FACEBOOK_WEBHOOK_RATE_LIMIT_REQUESTS_PER_MINUTE`, `FACEBOOK_INBOUND_DEDUP_RETENTION_DAYS` và `FACEBOOK_INBOUND_DEDUP_RETENTION_CRON`; retention mặc định `0` tắt purge.
- Route mặc định của Alertmanager dùng `warning-alerts` để email các alert không có severity route cụ thể; webhook localhost tới endpoint backend chưa được triển khai đã được loại bỏ. Nếu sau này cần webhook integration, phải implement endpoint trước, sau đó cấu hình receiver với hostname truy cập được từ Docker network và Basic Auth khớp endpoint.
- Prometheus scrape target hiện dùng `host.docker.internal:8080`; trên Linux cần bảo đảm hostname này resolve được (ví dụ cấu hình `host-gateway`) hoặc đổi sang hostname backend trên Docker network. Endpoint `/actuator/prometheus` phải truy cập được từ container Prometheus.
- Trước khi deploy, chạy `docker compose -f backend/docker-compose.monitoring.yml config`, `docker compose -f backend/docker-compose.monitoring.yml run --rm --entrypoint=/bin/amtool alertmanager check-config /etc/alertmanager/alertmanager.yml` và `docker compose -f backend/docker-compose.monitoring.yml run --rm --entrypoint=/bin/promtool prometheus check rules /etc/prometheus/rules/alerts.yml`; sau đó xác nhận target `spring-boot` ở trạng thái UP và Facebook rules xuất hiện trong Prometheus.
- Cấu hình trong repository có placeholder để tránh lưu secret; các bước trên là bắt buộc để tránh Alertmanager không khởi động hoặc không gửi được thông báo.

## 5. Kế hoạch kiểm thử & lệnh xác minh

Rerun hiện tại (`2026-12-24`): `cd backend && ./gradlew test --tests 'com.chatbot.spokes.facebook.*' --no-daemon` — **pass (47 suites, 146 tests, 0 lỗi/skip)**, bao gồm `FacebookWebhookControllerRateLimitTest`, `FacebookSignedWebhookReplayTest` (reaction dedup key) và test multi-profile/`verifyWebhook` trong `FacebookWebhookSecurityTest`. Kết quả suite không xác nhận riêng mọi acceptance item bên dưới.

### Unit

- Signature valid/invalid/missing/placeholder App Secret.
- MID dedup tenant/page/MID.
- Page ambiguity.
- Token encryption/decryption/rotation.
- OAuth state one-time/expired.
- 24-hour window và messaging tag.
- Attachment/video/audio/file payload mapping.

### Integration

- Webhook real payload.
- Kafka producer/consumer.
- Synchronous fallback.
- Cross-tenant page ID.
- Re-delivery/replay.
- Token refresh và revoke.
- Outbound Graph API mock.

### E2E

- Facebook webhook → canonical inbound → conversation/message → bot reply → Graph API.
- [x] Fast persistence smoke covers tenant-scoped Conversation, Message, inbound dedup and outbound reconciliation entities in H2; the complete webhook→Kafka→DB→bot→Graph chain remains composed/integration tested.
- [x] Agent takeover → không bot reply (processor-level regression test; takeover/release được tenant-scope trong ConversationService).
- [x] Agent handoff/release → bot reply resume; release đặt takeover false, bỏ agent assignment và chuyển conversation về OPEN.
- [x] Read/delivery persistence smoke verifies deliveredAt/readAt are restored on tenant-scoped outbound messages; processor-level regression tests cover watermark filtering (full DB E2E vẫn pending).
- [x] Token expired → refresh → one outbound retry (Facebook token API/Graph API stubbed; persistence is not covered by this test).

## 6. Tiêu chí hoàn thành (Definition of Done)

Facebook được xem production-ready khi:

- Signature fail-closed.
- Tenant/page mapping unique.
- Credential encrypted.
- OAuth state/nonce bảo vệ.
- Dedup persisted.
- Outbound idempotency và DLQ.
- Read/delivery/referral được xử lý.
- Metric/alert và E2E test pass.

### Ngoài phạm vi đợt đầu

- Instagram DM.
- Zalo OA.
- Marketplace chat.
- Persistent menu phức tạp trước khi outbound contract ổn định.
- AI auto-send mặc định.

