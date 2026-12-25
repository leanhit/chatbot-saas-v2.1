# Kế hoạch sửa lỗi và hoàn thiện cụm kênh tích hợp

> Phạm vi: `spokes/minio`, `core/webchat`, `spokes/webchat`, `spokes/pennybot`, `spokes/marketplace`, `spokes/social`, `core/presence` (56 file).
> Ngày cập nhật: `2026-12-25`
> Điểm chạm chéo: `core/tenant`, `core/message`, `core/penny`, `shared/storage`, cấu hình CORS và reverse proxy.

## 1. Tóm tắt điều hành

Toàn bộ 7 package trong cụm kênh tích hợp đã được rà soát mã nguồn và vá các lỗi Critical/High quan trọng:
- Đợt trước: `core/webchat`, `spokes/webchat` (23 tests) và `spokes/marketplace` (3 tests).
- Đợt `2026-12-25`: **`spokes/minio`** (SSRF, path traversal, cross-tenant file read, thiếu magic-bytes validation), **`spokes/pennybot`** (leak lịch sử LLM cross-tenant, bịa trạng thái đơn hàng GHN), **`core/presence`** (GET online members không kiểm tra quyền, NPE `Map.of` khi `avatar == null`) và **`spokes/social`** (GET accounts thiếu check active membership).
Còn lại các mục thiết kế public webchat (`M-01`/`M-02`) và một số stub/hardening nhỏ ở provider AI.

## 2. Danh sách lỗi chi tiết

### 2.1 Critical

| ID | Vị trí | Hiện trạng / tác động | Cách xử lý / trạng thái |
|---|---|---|---|
| C-01 | `FileMetadataService.java` (`uploadFromUrl`) | SSRF: mở 3 kết nối tới URL tùy ý không kiểm tra scheme/IP nội bộ; `fileSize=-1` vượt check size; tên file không sanitize. | **ĐÃ VÁ (`2026-12-25`)**: chỉ cho phép `http`/`https`, chặn loopback/link-local/private/multicast/IPv6 ULA, tắt redirect, 1 connection có timeout, đọc giới hạn `MAX_FILE_SIZE + 1`. |
| C-02 | `PennyBotProviderService.java:242` | Cross-tenant leak lịch sử LLM: gọi `findByExternalUserId(senderId)` không theo `tenantId`, có thể nạp tin nhắn tenant khác vào prompt. | **ĐÃ VÁ (`2026-12-25`)**: bắt buộc `tenantId != null` và dùng `findByExternalUserIdAndTenantId`. |
| C-03 | `PresenceController.java:28` | `GET /api/presence/tenants/key/{tenantKey}/members/online` không kiểm tra active membership; lộ email/tên/vai trò thành viên online. | **ĐÃ VÁ (`2026-12-25`)**: thêm `permissionValidator.isActiveMember(tenantId, email)`. |
| C-04 | `FileMetadataService.java` & `AvatarController.java` | Path traversal trên `getFileContentByFilename`, `deleteUserAvatar`, `deleteTenantLogo`; `getFileContent` fallback unscoped `findById`. | **ĐÃ VÁ (`2026-12-25`)**: chặn `..`, `/`, `\`; thêm `getFileContentForTenant()` bắt buộc `tenantId != null` cho `GET /api/images/{id}/content`; thêm `X-Content-Type-Options: nosniff`. |

### 2.2 High

| ID | Vị trí | Hiện trạng / tác động | Cách xử lý / trạng thái |
|---|---|---|---|
| H-01 | `WebChatService.java:57` | Origin/Referer malformed bỏ qua allowlist. | **Đã vá** đợt trước. |
| H-02 | `WebChatRateLimiter.java:40` | Redis lỗi/null counter làm limiter fail-open. | **Đã vá** đợt trước (`503`/`429`). |
| H-03 | `WebChatService.java:153` | Public polling chưa đi qua rate limiter. | **Đã vá** đợt trước. |
| H-04 | `WebChatService.java:200` | Truyền `tenant-{id}` giả làm owner ID cho Penny. | **Đã vá** đợt trước. |
| H-05 | `FileMetadataService.java` (`uploadFile`, `updateFileContent`) | `uploadFile` chỉ check header `Content-Type`; `updateFileContent` thiếu validation và xóa file cũ trước khi upload mới. | **ĐÃ VÁ (`2026-12-25`)**: dùng `UploadSafetyValidator.validateImage` cho cả hai; upload mới trước rồi mới xóa cũ. |
| H-06 | `FileMetadataController.java`, `CategoryController.java`, `SocialChannelAccountController.java` | Các endpoint GET nội bộ thiếu check `isActiveMember`; `CategoryService.getCategoryById` unscoped và `updateCategory` có thể NPE khi `tenantId == null`. | **ĐÃ VÁ (`2026-12-25`)**: thêm `requireActiveMember()` trên cả 3 controller, lọc tenant trong `CategoryService.getCategoryById`, null-safe `updateCategory`. |
| H-07 | `OrderLookupService.java:90` | Bịa trạng thái giao hàng GHN giả khi không tìm thấy đơn hàng. | **ĐÃ VÁ (`2026-12-25`)**: trả thông báo không tìm thấy đơn hàng thực tế và guard `tenantId`/`amount` null. |
| H-08 | `PresenceService.java:154` | `Map.of(..., "avatar", avatar, ...)` ném NPE khi user chưa có avatar, làm mất broadcast `MEMBER_ONLINE`. | **ĐÃ VÁ (`2026-12-25`)**: đổi sang `HashMap`. |
| H-09 | `AvatarStorageService.java:163` | Extension file lấy từ filename gốc chưa allowlist ký tự. | **ĐÃ VÁ (`2026-12-25`)**: allowlist `jpg/jpeg/png/webp/gif`, fallback `jpg`. |
| H-10 | `GptProviderService.java:274` | Tải toàn bộ conversation của tenant vào RAM để lọc `senderId`. | **ĐÃ VÁ (`2026-12-25`)**: dùng `findByExternalUserIdAndTenantId`. |

### 2.3 Medium

| ID | Vị trí | Hiện trạng / tác động | Cách xử lý / trạng thái |
|---|---|---|---|
| M-01 | `WebChatRateLimiter`, `WebChatController` | Bucket dựa trên `visitorId` do client chọn có thể bypass bằng cách đổi ID. | **ĐÃ VÁ (`2026-12-25`)**: thêm `checkIpLimit(connectionId, clientIp)` (mặc định `120` req/phút, fail-closed `503`/`429`) trên cả `POST` và `GET` `/messages`, dùng `rate.limit.trust-proxy-headers` (mặc định `false`). |
| M-02 | `WebChatController` public polling | `publicKey` định danh widget, không xác thực visitor; người biết visitor ID có thể thử truy xuất lịch sử. | **Quyết định còn mở:** đổi API sẽ gãy widget đã nhúng nếu chưa phối hợp frontend; cần cấp session token ngắn hạn đồng bộ khi nâng cấp widget. |
| M-03 | `ClaudeProviderService.java`, `GptProviderService.java` | Trả raw `e.getMessage()` trong field `"error"`; `ClaudeProviderService.healthCheck()` gửi request tốn token. | **Còn mở (nhỏ):** đã gỡ raw error ở `PennyBotProviderService.sendMessage`; còn rà tương tự ở Claude/GPT. |
| M-04 | `PresenceWebSocketHandler.java:64` | Khi `onboardingService.isOnboardingComplete()` lỗi thì fail-open cho lên `ONLINE`. | **Còn mở (nhỏ):** cân nhắc giữ trạng thái cũ khi lỗi. |

### 2.4 Stub / chưa hoàn thiện

- `PennyBotProviderService.sendEvent()` và `healthCheck()` hiện trả mock success/`true`.
- `FileMetadataController.getPublicFileContent()` và `getPublicFileContentByFilename()` vẫn mở public cho ảnh avatar (đã chặn path traversal và thêm `nosniff`, nhưng cần xác nhận mọi file trong bucket có chủ đích public hay không).

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

- **Thay đổi hành vi có chủ đích:**
  - User ngoài tenant bị `403` trên `/api/presence/.../members/online`, `/api/images`, `/api/images/{id}/content`, `/api/categories`, `/api/social/accounts`.
  - `uploadFromUrl` từ chối scheme lạ, redirect, IP nội bộ và file > 10MB.
  - `OrderLookupService` không còn bịa hành trình GHN cho mã đơn không tồn tại.
  - `PennyBotProviderService` không nạp lịch sử hội thoại khi thiếu `TenantContext`.
- Không thay đổi DB schema hoặc URL/DTO contract.

## 4. Kế hoạch hoàn thiện theo đợt

- [x] Đợt 1 (P0) — Public webchat (`H-01`..`H-04`).
- [x] Đợt 2 (P0/P1) — Audit & vá `spokes/minio`, `spokes/pennybot`, `spokes/social`, `core/presence` (`C-01`..`C-04`, `H-05`..`H-10`).
- [ ] Đợt 3 (P2) — Chốt `M-01`/`M-02` (IP rate limit & session binding webchat), dọn `M-03`/`M-04` và kiểm tra tính public của bucket ảnh.

## 5. Kế hoạch kiểm thử & lệnh xác minh

- **Đã chạy `2026-12-25`:**
  - `cd backend && ./gradlew test --tests 'com.chatbot.spokes.minio.*' --tests 'com.chatbot.spokes.pennybot.*' --tests 'com.chatbot.spokes.social.*' --tests 'com.chatbot.core.presence.*' --no-daemon` — **pass (6 suites, 12 tests, 0 lỗi/skip)**.
- **Đã chạy `2026-12-24`:**
  - `com.chatbot.core.webchat.*` (5 suites, 16 tests), `com.chatbot.spokes.webchat.*` (1 suite, 7 tests), `com.chatbot.spokes.marketplace.*` (1 suite, 3 tests) — tất cả pass.
- Còn mở: regression E2E với MinIO thật và frontend upload/avatar.

## 6. Tiêu chí hoàn thành (Definition of Done)

- [x] Các gói trong cụm (`minio`, `webchat`, `pennybot`, `marketplace`, `social`, `presence`) đã được rà theo 4 nhóm rủi ro.
- [x] Các lỗi Critical/High xác nhận đã vá và có unit test pass (`2026-12-24`–`2026-12-25`).
- [ ] `M-01`/`M-02` được giải quyết hoặc có quyết định triển khai được ghi rõ.
- [x] `git diff --check` pass và đã cập nhật trạng thái trong `ra-xoat-tung-goi.md`.
