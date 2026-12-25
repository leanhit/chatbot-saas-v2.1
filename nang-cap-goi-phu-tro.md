# Kế hoạch sửa lỗi và hoàn thiện cụm phụ trợ

> Phạm vi: `core/ai` (17), `core/app` (30), `core/analytics` (26), `core/notification` (5), `core/cache` (4), `core/metrics` (7), `core/logging` (4) — 93 file.
> Ngày cập nhật: `2026-12-25`
> Điểm chạm chéo: `core/tenant`, `core/message`, `core/penny`, `config`, shared cache/logging và gRPC.

## 1. Tóm tắt điều hành

Đã hoàn tất audit và vá toàn bộ mục ưu tiên của cụm phụ trợ (`30/30` package backend đã được rà soát).
Đợt `2026-12-25` đã vá các lỗi xác nhận trong `core/notification` (namespace Redis global + thiếu check active membership + thiếu giới hạn batch), `core/logging` (endpoint test không gắn `@Profile`), `core/cache` (thay `KEYS *` bằng `SCAN`, đóng connection bằng try-with-resources, bỏ hit-rate giả `0.85`), và `core/app` (ẩn raw exception, gắn `GrpcAuthInterceptor` + giữ TLS/tracing ở fallback port cho `AppGrpcServerConfig`, gửi `x-internal-service-token` từ `AppGrpcClient`, kiểm tra identity trong `AppServiceGrpcImpl`).
Đã xác minh contract `AiSuggestionController`: frontend (`AiAssistantPanel.vue:195`) chủ đích gửi `authStore.user?.id` làm `agentId`, khớp với phép so sánh `currentUser.getUser().getId()`.

## 2. Danh sách lỗi chi tiết

### 2.1 Critical

| ID | Gói / Vị trí | Hiện trạng / tác động | Trạng thái |
|---|---|---|---|
| C-01 | `core/notification` (`NotificationAckController.java`) | Key Redis global `notification:ack:{id}` không tách theo `tenantId`/`userId`, thiếu check `isActiveMember`, không giới hạn kích thước batch `ack-all` hay độ dài ID. | **ĐÃ VÁ (`2026-12-25`)**: tách key `notification:ack:tenant:{tenantId}:user:{userId}:{id}`, bắt buộc `isActiveMember`, giới hạn 100 ID/lần và tối đa 128 ký tự/ID. |
| C-02 | `core/app` (`AppGrpcServerConfig.java`, `AppGrpcClient.java`, `AppServiceGrpcImpl.java`) | App gRPC server (`:50054`) chưa gắn `GrpcAuthInterceptor`; fallback builder làm rơi cả `tracingInterceptor` và TLS. `AppServiceGrpcImpl` nhận `userId`/`tenantId` trực tiếp từ payload. | **ĐÃ VÁ (`2026-12-25`)**: gom `buildServerBuilder()` dùng chung (gắn `GrpcAuthInterceptor`, `GrpcTracingInterceptor`, `GrpcFailureInterceptor`, TLS cho cả fallback port); `AppGrpcClient` gửi header `x-internal-service-token`; `AppServiceGrpcImpl` bắt buộc auth trên cả 6 RPC và chặn user JWT giả mạo `userId` trên `registerApp`/`subscribeToApp`. |

### 2.2 High

| ID | Gói / Vị trí | Hiện trạng / tác động | Trạng thái |
|---|---|---|---|
| H-01 | `core/ai` | Suggestion rate limiter fail-open khi Redis lỗi. | **Đã vá** đợt trước (fail-closed). |
| H-02 | `core/ai` (`AiSuggestionController.java:51`) | So sánh `request.agentId()` với `currentUser.getUser().getId()` — cần xác minh không lệch với `Agent.id`. | **ĐÃ XÁC MINH (`2026-12-25`)**: `frontend/src/components/chat/AiAssistantPanel.vue:195` gửi `authStore.user?.id || null` làm `agentId`, nên phép so sánh với `user.getId()` khớp contract hiện tại; đã bổ sung comment ghi rõ contract. |
| H-03 | `core/logging` (`StructuredLoggingTest.java`) | Controller `GET /api/logging/test` thiếu `@Profile`, lộ ở production và log exception giả. | **ĐÃ VÁ (`2026-12-25`)**: thêm `@Profile({"development", "dev", "local", "test"})`. |
| H-04 | `core/app` (`AppServiceGrpcImpl.java`) | Trả raw `e.getMessage()` trong `Status.INTERNAL`. | **ĐÃ VÁ (`2026-12-25`)**: trả `"Internal server error"` và log class lỗi server-side. |

### 2.3 Medium

| ID | Gói / Vị trí | Hiện trạng / tác động | Trạng thái |
|---|---|---|---|
| M-01 | `core/cache` (`CacheService.java`) | Dùng `redisTemplate.keys(pattern)` (chặn Redis prod), rò rỉ `RedisConnection` không đóng, fallback `hitRate = 0.85` giả. | **ĐÃ VÁ (`2026-12-25`)**: đổi sang `SCAN` (`count=200`) + try-with-resources, fallback `0.0`. |
| M-02 | `core/analytics` (`AnalyticsController`, `ReportController`) | Service/repository (`ReportScheduleService`, `FunnelService`, `ReportService`) đã tenant-scope chặt, nhưng controller từng dùng `@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', ...)")` — trộn lẫn `SystemRole` với `TenantRole`. | **ĐÃ VÁ (`2026-12-25`)**: đổi `@PreAuthorize` sang `isAuthenticated()`, kiểm tra độc lập bằng `TenantPermissionValidator` (`requireActiveMember()` cho đọc/`generate`, `requireOwnerOrEditor()` cho `aggregate`/tạo/sửa/xóa report, schedule & funnel stage). |
| M-03 | `core/metrics` | `MetricsTestController` đã có `@Profile` dev/test; `BusinessMetricsService` dùng tag `operation`, `type`, `component` hữu hạn. | **Đạt.** |
| M-04 | `core/ai` (`AiSuggestionController`, `SentimentController`) | Từng dùng `@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")` và `isAdmin(...)` trong `AiSuggestionController` (trộn `SystemRole` với `TenantRole`). | **ĐÃ VÁ (`2026-12-25`)**: đổi `@PreAuthorize` sang `isAuthenticated()`, thêm `requireActiveMember()` trên mọi endpoint, đổi `isAdmin(...)` sang `isOwnerOrEditor(tenantId, email)`. |

### 2.4 Stub / chưa hoàn thiện

- `core/metrics`, `core/logging` chưa có unit test package riêng (đã verify compile và test cụm).
- `core/cache` đã có `CacheServiceScanTest.java` (`3/3` test pass `2026-12-25`).
- `CacheService.clearAll()` gọi `flushDb()` — chỉ dùng cho bảo trì nội bộ.

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

- **Thay đổi hành vi có chủ đích:**
  - `/api/notifications/**` trả `403` khi user không phải active member của tenant, tách namespace theo tenant/user và trả `400` khi `ack-all` > 100 ID.
  - `/api/logging/test` không còn đăng ký ở profile production.
  - `CacheService.getStatistics().hitRate` trả `0.0` thay vì `0.85` khi Redis chưa có stats.
  - `AppServiceGrpcImpl` trả thông báo chung cho `Status.INTERNAL`.
- Không thay đổi DB schema.

## 4. Kế hoạch hoàn thiện theo đợt

- [x] Đợt 1 (P0) — Tenant/auth guard và rate limiter fail-closed trong AI suggestion.
- [x] Đợt 2 (P1) — Audit toàn bộ 6 gói phụ trợ còn lại (`app`, `analytics`, `notification`, `cache`, `metrics`, `logging`) và vá `C-01`, `H-03`, `H-04`, `M-01`.
- [x] Đợt 3 (P2) — Đồng bộ `AppGrpcServerConfig`/`AppGrpcClient`/`AppServiceGrpcImpl` (`C-02`) và xác minh contract `agentId`/`userId` ở `AiSuggestionController` (`H-02`).

## 5. Kế hoạch kiểm thử & lệnh xác minh

- **Đã chạy `2026-12-25`:**
  - `cd backend && ./gradlew test --tests 'com.chatbot.core.ai.*' --tests 'com.chatbot.core.app.*' --tests 'com.chatbot.core.analytics.*' --tests 'com.chatbot.core.notification.*' --tests 'com.chatbot.core.cache.*' --tests 'com.chatbot.core.metrics.*' --tests 'com.chatbot.core.logging.*' --no-daemon` — **pass (16 suites, 86 tests, 0 lỗi/skip)**, gồm test mới trong `NotificationAckRequestContractTest`.
  - Sau khi vá `C-02` & xác minh `H-02`: `cd backend && ./gradlew test --tests 'com.chatbot.core.app.*' --tests 'com.chatbot.core.ai.*' --no-daemon` — **pass (7 suites, 22 tests, 0 lỗi/skip)**, gồm `AppServiceGrpcAuthTest`.
- `cd backend && ./gradlew test --tests 'com.chatbot.core.training.*' --tests 'com.chatbot.core.cache.*' --no-daemon` — **pass `2026-12-25` (7 suites, 38 tests, 0 lỗi/skip; `CacheServiceScanTest`: 3/3 pass)**, xác nhận dùng `SCAN` (không dùng `KEYS *`), đóng cursor/connection, bỏ qua `delete` khi rỗng và fallback `hitRate = 0.0`.
- `cd backend && ./gradlew test --tests 'com.chatbot.core.ai.*' --tests 'com.chatbot.core.analytics.*' --no-daemon` — **pass `2026-12-25` (13 suites, 80 tests, 0 lỗi/skip)**, gồm `AiControllerSecurityTest` và `AnalyticsControllerSecurityTest` (xác nhận tách độc lập `TenantRole` khỏi `SystemRole`).

## 6. Tiêu chí hoàn thành (Definition of Done)

- [x] AI tenant/auth/rate-limit patch có test package pass (`2026-12-25`).
- [x] Agent/user identifier mapping (`H-02`) đã xác minh với frontend và App gRPC auth (`C-02`) đã vá đồng bộ client/server (`2026-12-25`).
- [x] Sáu gói phụ trợ còn lại đã được audit và trạng thái từng gói được ghi rõ (`2026-12-25`).
- [x] Test cụm pass và `git diff --check` sạch; đã cập nhật `ra-xoat-tung-goi.md`.
