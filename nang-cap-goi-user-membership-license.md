# Kế hoạch sửa lỗi và hoàn thiện cụm user, membership, license, config

> Phạm vi: `core/user` (21), `core/membership` (30), `core/license` (16), `core/config` (20) — 87 file.
> Ngày lập: `2026-12-24`
> Điểm chạm chéo: `core/tenant`, `core/identity`, `shared`, các migration user/tenant/app/config và caller gRPC.

## 1. Tóm tắt điều hành

Đợt rà trước đã vá các lỗi tenant authorization, membership race, cấu hình license do client điều khiển, và scope/cache runtime config.
Các suite từng được chạy riêng theo từng module; đợt chuẩn hóa này sẽ rerun chúng để xác nhận trạng thái hiện tại.
License activation state/nonce single-use vẫn là mục mở; không đánh dấu cụm hoàn tất chỉ vì các test package pass.

## 2. Danh sách lỗi chi tiết

### 2.1 Critical

| Gói | Hiện trạng ban đầu | Trạng thái |
|---|---|---|
| `core/license` | Client có thể tự cấp features/modules/limits khi tạo activation token. | Đã chuyển sang Free Plan cố định phía server. |
| `core/config` | Unique `configKey` toàn cục và `tenant_id NOT NULL` ngăn scope tenant/user/global hợp lệ. | Đã sửa model/migration V2 để unique theo scope và cho phép global scope. |

### 2.2 High

| Gói | Hiện trạng ban đầu | Trạng thái |
|---|---|---|
| `core/user` | Tenant owner tìm kiếm/deactivate user toàn cục hoặc đọc profile user ngoài tenant. | Siết SYSTEM_ADMIN cho thao tác toàn cục; profile yêu cầu active membership trong tenant. |
| `core/membership` | Accept/approve/revoke/transfer có thể race hoặc tạo membership trùng. | Thêm pessimistic locks và kiểm tra trạng thái/membership. |
| `core/license` | License activation/device binding có thể duplicate; chữ ký kiểm tra sai; state/device validation thiếu. | Thêm locks, migration V7 unique index, bỏ self-signature check sai và validate device/state. |
| `core/config` | Controller tin user/tenant ID từ caller; delete tra nhầm config ID/key; cache invalidate sai scope. | Authorization theo tenant/user, lookup theo ID và invalidate theo entity scope. |
| `core/config` | `isEncrypted=true` giả lập mã hóa; encrypted value có thể lộ qua getAll. | Từ chối cờ mã hóa khi chưa có encryption thật và redact giá trị trả về. |

### 2.3 Medium

| Gói | Hiện trạng ban đầu | Trạng thái |
|---|---|---|
| `core/user` | Profile native insert không race-safe; fallback email che lỗi; gRPC lộ exception detail; avatar chỉ tin MIME/size. | Chuyển sang JPA save, bỏ fallback, generic gRPC error và kiểm tra magic bytes. |
| `core/membership` | Join request/token thiếu unique constraint. | Migration tenant/V5 dedupe và tạo unique constraints. |
| `core/license` | Device binding chưa được DB enforce unique. | Migration app/V7 dedupe và tạo unique index. |
| `core/config` | Effective config thiếu ưu tiên USER/TENANT/GLOBAL rõ ràng. | Query có thứ tự ưu tiên explicit. |

### 2.4 Stub / chưa hoàn thiện

- **Đã vá (`2026-12-25`)** `jti` (`UUID`) trong `JwtService.generateLicenseToken()` và single-use replay protection ở `LicenseController.activationCallback()` (`isTokenBlacklisted` trả `409 CONFLICT`, `revokeToken` sau khi kích hoạt, fix NPE khi `redirectUrl == null`). *Lưu ý:* blacklist Redis mặc định TTL 24h — nếu activation token có hạn dài hơn 24h thì cần tăng TTL tương ứng theo `exp`.
- Kiểm tra khả năng nhiều session refresh-token song song và bootstrap ADMIN khi chạy nhiều instance nằm trong kế hoạch identity riêng.

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

- Authorization mới dựa vào `TenantContext` và active membership; frontend/caller cần gửi tenant context hợp lệ.
- Membership/license migrations có thể thất bại nếu dữ liệu hiện hữu còn duplicate; kiểm tra/dọn dữ liệu trước rollout.
- Runtime config cho phép global scope với `tenant_id = NULL`; mọi query/cache phải tiếp tục phân biệt GLOBAL/TENANT/USER.
- Thay đổi trạng thái membership và quyền user phải giữ cache eviction đồng bộ với `core/tenant`/`core/identity`.

## 4. Kế hoạch hoàn thiện theo đợt

- [x] Đợt 1 (P0) — Tenant/user authorization, server-owned license activation configuration, atomic membership/license mutations.
- [x] Đợt 2 (P1) — Unique constraints/migrations, config scope/priority/cache invalidation.
- [ ] Đợt 3 (P2) — Single-use activation nonce/JTI, distributed bootstrap lock và refresh multi-session policy.

## 5. Kế hoạch kiểm thử & lệnh xác minh

- [x] `cd backend && ./gradlew test --tests 'com.chatbot.core.user.*'` — pass trong lượt chuẩn hóa.
- [x] `cd backend && ./gradlew test --tests 'com.chatbot.core.membership.*'` — pass trong lượt chuẩn hóa.
- [x] `cd backend && ./gradlew test --tests 'com.chatbot.core.license.*'` — pass lại ngày `2026-12-25` (bao gồm `LicenseControllerActivationReplayTest`).
- [x] `cd backend && ./gradlew test --tests 'com.chatbot.core.config.*'` — pass trong lượt chuẩn hóa.
- [x] Preflight app migration (`2026-12-28`): database hiện có 10 Flyway app migration records (version 1–9 + V1.1) và 6 unique index mục tiêu (`customer_tags`, `customer_profiles`, `licenses`, `device_bindings`, `conversation_transfers`, `agent_workload`); các bảng target đều 0 row, không phát hiện duplicate dữ liệu hiện tại.
- [x] Official `backend/scripts/preflight/run_preflight.sh` (`2026-12-28`): pass `0 BLOCKER, 0 WARN, 0 ERROR` trên Docker user/shared, tenant, app, config và message databases.
- Chạy từng selector riêng để tránh chồng Testcontainers/DB contexts; ghi kết quả và test count sau khi rerun.

## 6. Tiêu chí hoàn thành (Definition of Done)

- [x] Bốn suite trên pass riêng trong lượt chuẩn hóa.
- [x] Tenant/user scope, membership lock và scope-aware config migration đã được triển khai.
- [x] License activation token có `jti` và single-use replay protection (TTL Redis 24h; ghi nhận nếu token sống dài hơn 24h thì cần đồng bộ TTL).
- [ ] Regression chéo với `core/tenant` và `core/identity` pass trước rollout.
