# Kế hoạch sửa lỗi và hoàn thiện cụm kênh tích hợp

> Phạm vi: `spokes/minio`, `core/webchat`, `spokes/webchat`, `spokes/pennybot`, `spokes/marketplace`, `spokes/social`, `core/presence` (56 file).
> Ngày lập: `2026-12-24`
> Điểm chạm chéo: `core/tenant`, `core/message`, `core/penny`, `shared/storage`, cấu hình CORS và reverse proxy.

## 1. Tóm tắt điều hành

Đợt này xử lý các lỗi đã xác nhận trong public webchat: Origin malformed bị chấp nhận, Redis limiter fail-open, polling chưa có rate limit, và bot được gọi với owner ID tổng hợp sai semantics.
Các gói còn lại trong cụm chưa được audit; không suy diễn trạng thái an toàn từ kết quả webchat.
Chưa hoàn tất DoD vì còn kiểm tra session binding, giới hạn chống abuse và regression chéo.

## 2. Danh sách lỗi chi tiết

### 2.1 Critical

Chưa xác nhận lỗi Critical trong phạm vi đã rà; các gói tích hợp khác chưa được audit.

### 2.2 High

| ID | Vị trí | Hiện trạng / tác động | Cách xử lý / trạng thái |
|---|---|---|---|
| H-01 | `backend/src/main/java/com/chatbot/core/webchat/service/WebChatService.java:57` | Origin/Referer có giá trị nhưng malformed bị xem như không có header, bỏ qua allowlist. | Reject nếu candidate parse không ra host. Đã vá. |
| H-02 | `backend/src/main/java/com/chatbot/core/webchat/service/WebChatRateLimiter.java:40` | Redis lỗi/null counter làm limiter fail-open. | Fail-closed; lỗi hạ tầng trả `503`, vượt ngưỡng trả `429`. Đã vá. |
| H-03 | `backend/src/main/java/com/chatbot/core/webchat/service/WebChatService.java:153` | Public polling chưa đi qua rate limiter. | Dùng cùng bucket connection/visitor như gửi tin nhắn. Đã vá. |
| H-04 | `backend/src/main/java/com/chatbot/core/webchat/service/WebChatService.java:200` | Luồng webchat truyền `tenant-{id}` làm owner ID; Penny có thể từ chối vì nó không phải owner thực. | Gọi overload tenant-scoped; không giả lập owner. Đã vá. |

### 2.3 Medium

| ID | Vị trí | Hiện trạng / tác động | Cách xử lý / trạng thái |
|---|---|---|---|
| M-01 | `WebChatRateLimiter` | Bucket dựa trên `visitorId` do client chọn; đổi ID có thể tạo bucket mới. | Cần thiết kế rate limit bổ sung theo IP/connection cùng trusted-proxy policy. Chưa xử lý do cần chốt semantics triển khai. |
| M-02 | `WebChatController` public polling | `publicKey` định danh widget, không xác thực visitor; người biết visitor ID có thể thử truy xuất lịch sử. | Đánh giá session binding/credential ngắn hạn trước khi thay đổi public API. Chưa xử lý. |

### 2.4 Stub / chưa hoàn thiện

`spokes/minio`, `spokes/webchat`, `spokes/pennybot`, `spokes/marketplace`, `spokes/social`, `core/presence`: chưa audit trong đợt này.

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

- **Đã đổi hành vi có chủ đích:** Redis limiter unavailable giờ chặn public message/polling bằng 503; Origin malformed bị chặn khi allowlist được cấu hình.
- **Giữ contract:** response thành công và cấu trúc request hiện tại không đổi; polling chỉ yêu cầu `visitorId` hợp lệ (1–100 ký tự).
- **Cần thay đổi đồng bộ nếu triển khai:** session binding hoặc IP rate limit có thể đổi cách widget gọi API; phải kiểm tra frontend/embed client, proxy và CORS.

## 4. Kế hoạch hoàn thiện theo đợt

- [x] Đợt 1 (P0) — Fail-closed Redis limiter, giới hạn polling, reject Origin malformed, sửa owner semantics.
- [ ] Đợt 2 (P1) — Chốt trusted proxy/IP abuse control và session binding; triển khai đồng bộ client nếu cần.
- [ ] Đợt 3 (P2) — Audit các spoke còn lại trong cụm và rà redaction/operability.

## 5. Kế hoạch kiểm thử & lệnh xác minh

- Đã chạy: `cd backend && ./gradlew test --tests 'com.chatbot.core.webchat.*' --tests 'com.chatbot.spokes.webchat.*'`
- Kết quả: 22 test pass, gồm origin policy, limiter, polling, bot routing, mapper và adapter.
- Còn chạy regression trực tiếp với `core/message`, `core/penny` sau khi rà các luồng tích hợp.
- `git diff --check`: pass.

## 6. Tiêu chí hoàn thành (Definition of Done)

- [x] Các H-01..H-04 đã có test tập trung và pass (22 test package/adapter).
- [ ] M-01/M-02 được giải quyết hoặc có quyết định triển khai được ghi rõ.
- [ ] Các gói còn lại trong cụm được rà theo 4 mẫu lỗi ưu tiên.
- [ ] Test cụm và regression trực tiếp pass; cập nhật trạng thái trong `ra-xoat-tung-goi.md`.
