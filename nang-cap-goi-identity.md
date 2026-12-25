# Kế hoạch sửa lỗi và hoàn thiện `core/identity`

> Phạm vi: `backend/src/main/java/com/chatbot/core/identity/**` (41 file).
> Ngày lập: `2026-12-24`
> Điểm chạm chéo: `core/user`, `core/tenant`, `core/membership`, `config/SecurityConfig`.

## 1. Tóm tắt điều hành

Đợt vá đã xử lý refresh-token reuse/rotation, logout invalidation, JWT key rotation và access token trong query string.
Identity test suite đã pass theo lần xác minh gần nhất.
Các vấn đề bootstrap nhiều instance, multi-session refresh và một số logout endpoint còn mở.

## 2. Danh sách lỗi chi tiết

### 2.1 Critical

| Vấn đề | Vị trí | Trạng thái |
|---|---|---|
| Đăng ký đồng thời có thể tạo nhiều ADMIN đầu tiên | Auth registration/bootstrap flow | Có process-local lock; chưa có distributed lock khi scale nhiều instance. |
| Refresh token reuse/chạy trùng | Refresh token service/repository | Consume atomically; reject reuse. |

### 2.2 High

| Vấn đề | Vị trí | Trạng thái |
|---|---|---|
| Logout/change-password chưa revoke đủ token | `AuthService`, `RefreshTokenService` | Revoke refresh/access token đã triển khai. |
| JWT rotation thiếu `kid`/không dùng current rotation key | `JwtService` | Đã gắn `kid` và dùng current HS key khi rotation bật. |
| Access token qua query string | `JwtFilter` | Đã bỏ `authToken`/`token` fallback. |

### 2.3 Medium

Refresh rotation trước đây tạo token mới/xóa token cũ không đồng bộ; đã gom vào `rotateRefreshToken(...)` transaction trong identity datasource.

### 2.4 Stub / chưa hoàn thiện

- `logout-simple` và `logout-by-token` đã yêu cầu `.authenticated()` trong `SecurityConfig`; **đã vá (`2026-12-25`)** ownership check ở `AuthController` (từ chối `401` khi thiếu auth và `403` khi token không thuộc caller hiện tại).
- Distributed bootstrap lock (nhiều instance) và multi-session policy: vẫn giữ mức residual kiến trúc cần chốt trước khi scale ngang nhiều instance.

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

- Refresh rotation transaction và JWT `kid` thay đổi token lifecycle; caller phải giữ đúng refresh/logout contract.
- Distributed admin bootstrap cần coordination giữa các instance; process-local lock không đủ cho horizontal scaling.
- Chính sách nhiều session cần quyết định trước khi thêm lock/user-wide revocation.

## 4. Kế hoạch hoàn thiện theo đợt

- [x] Đợt 1 (P0) — Atomic refresh consume/rotation, token revocation, query-token removal.
- [x] Đợt 2 (P1) — JWT key rotation `kid` và current-key handling.
- [x] Đợt 3 (P2 — phần auth endpoint) — Đã vá ownership check trên `logout-simple`/`logout-by-token` (`2026-12-25`); distributed bootstrap lock và multi-session policy giữ mở cho bài toán scale ngang.

## 5. Kế hoạch kiểm thử & lệnh xác minh

- Đã chạy `2026-12-25`: `cd backend && ./gradlew test --tests 'com.chatbot.core.identity.*' --tests 'com.chatbot.core.license.*' --tests 'com.chatbot.core.webchat.*' --no-daemon` — **pass** (bao gồm `LogoutByTokenRequestValidationTest` kiểm tra chặn revoke token user khác).
- Bao phủ AuthService, refresh reuse/expiry, JwtService rotation/blacklist và JwtFilter Authorization header.
- Cần chạy regression chéo với `core/user`, `core/membership`, `config/SecurityConfig` sau khi cập nhật policy.

## 6. Tiêu chí hoàn thành (Definition of Done)

- [x] Identity suite pass theo lần kiểm trước.
- [ ] Distributed bootstrap, multi-session policy và logout endpoint authorization được chốt.
- [ ] Cross-package regression pass và trạng thái test được cập nhật theo revision hiện tại.
