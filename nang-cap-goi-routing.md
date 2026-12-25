# Kế hoạch sửa lỗi và hoàn thiện `core/routing`

> Phạm vi: `backend/src/main/java/com/chatbot/core/routing/**` (54 file).
> Ngày lập: `2026-12-24`
> Điểm chạm chéo: `core/message`, `core/tenant`, SLA và auto-assignment.

## 1. Tóm tắt điều hành

Các transfer/workload race và tenant target validation đã được vá bằng pessimistic locks, tenant checks và DB constraints.
Package suite (143 test), compile và diff check pass theo lần xác minh trước.
Migration V9 cần duplicate-data preflight trước production rollout.

## 2. Danh sách lỗi chi tiết

### 2.1 Critical

Chưa ghi nhận Critical riêng; các High issues dưới đây liên quan đến assignment consistency và tenant isolation.

### 2.2 High

| Vấn đề | Vị trí | Trạng thái |
|---|---|---|
| Transfer accept/cancel/reject có race trạng thái | `TransferService`, transfer repository | Pessimistic lock theo transfer tenant. |
| Workload tăng/giảm có lost update | `AgentWorkloadRepository`/routing services | Lock theo tenant/agent. |
| `TransferController`, `AgentWorkloadController`, `IntelligentRoutingController`, `IntelligentEscalationController`, `IntelligentSupervisorController` thiếu `isActiveMember`/`isOwnerOrEditor` và trộn `SystemRole` với `TenantRole` (`@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', ...)")`) | 5 controllers trong `core/routing/controller/` | **ĐÃ VÁ (`2026-12-25`)**: đổi `@PreAuthorize` trên 3 `Intelligent*Controller` sang `isAuthenticated()`, dùng độc lập `requireActiveMember()`/`requireOwnerOrEditor()` theo `TenantRole` trên cả 5 controller. |

### 2.3 Medium

- Pending transfer/workload thiếu DB uniqueness; migration app/V9 thêm unique indexes.
- Routing history/escrow query đã tenant-scoped theo ghi nhận trước đó.

### 2.4 Stub / chưa hoàn thiện

Không có stub được ghi; migration rollout vẫn cần kiểm tra duplicate hiện hữu.

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

- Pessimistic locks làm tăng contention trong routing cao tải; cần quan sát lock wait/transaction duration.
- V9 unique indexes fail nếu pending transfer/workload duplicates tồn tại; preflight/dedupe trước deploy.
- Tenant context bắt buộc có thể từ chối các async/scheduled callers chưa propagate context.

## 4. Kế hoạch hoàn thiện theo đợt

- [x] Đợt 1 (P0) — Lock transfer/workload và tenant ownership checks.
- [x] Đợt 2 (P1) — DB constraints cho pending transfer/workload.
- [ ] Đợt 3 (P2) — Preflight migration và regression với `core/message`.

## 5. Kế hoạch kiểm thử & lệnh xác minh

- [x] Rerun `cd backend && ./gradlew test --tests 'com.chatbot.core.routing.*' --no-daemon` — **pass `2026-12-25` (19 suites, 145 tests, 0 failures/errors/skipped)**, gồm `RoutingControllerSecurityTest` phủ cả 5 controller.
- Compile production và `git diff --check` pass (`2026-12-25`).
- Đã tách độc lập `TenantRole` khỏi `SystemRole` trên cả 3 `Intelligent*Controller` (`@PreAuthorize("isAuthenticated()")` + `TenantPermissionValidator`).

## 6. Tiêu chí hoàn thành (Definition of Done)

- [x] Locking/tenant tests và production compile pass theo lần kiểm trước.
- [ ] Preflight dữ liệu cho V9 và cross-package message regression pass.
- [ ] Theo dõi lock contention sau rollout.
