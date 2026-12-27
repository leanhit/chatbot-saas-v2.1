# Migration Preflight (Read-Only)

Bộ script kiểm tra dữ liệu **chỉ đọc** (`PGOPTIONS='-c default_transaction_read_only=on'`) trước khi chạy Flyway trên database cũ (staging / production / read-replica).

## Ánh xạ database ↔ migration

Theo `MultiFlywayConfig.java`, `HubDatabaseConfig.java`, `SpokesDatabaseConfig.java` và `application.properties`:

| Script | Database mặc định | Migration được kiểm tra |
|---|---|---|
| `user_shared_preflight.sql` | `chatbot_user_db` (`5434`) | `user/V3`, `shared/V5`, `shared/V8` |
| `tenant_preflight.sql` | `chatbot_tenant_db` (`5435`) | `tenant/V5` |
| `app_preflight.sql` | `chatbot_app_db` (`5436`) | `app/V7`, `app/V8`, `app/V9` |
| `config_preflight.sql` | `chatbot_config_db` (`5439`) | `config/V2` |
| `message_preflight.sql` | `chatbot_message_db` (`5440`) | `message/V11` |

## Cách chạy

```bash
chmod +x backend/scripts/preflight/run_preflight.sh

PGUSER=postgres PGPASSWORD='***' \
USER_DB_URL='postgresql://host:5434/chatbot_user_db' \
TENANT_DB_URL='postgresql://host:5435/chatbot_tenant_db' \
APP_DB_URL='postgresql://host:5436/chatbot_app_db' \
CONFIG_DB_URL='postgresql://host:5439/chatbot_config_db' \
MESSAGE_DB_URL='postgresql://host:5440/chatbot_message_db' \
./backend/scripts/preflight/run_preflight.sh
```

Script trả mã thoát:
- `0`: không có `BLOCKER` và không có lỗi kết nối/SQL.
- `1`: phát hiện ít nhất 1 `BLOCKER` (migration sẽ fail) hoặc lỗi thực thi.
- `2`: thiếu `psql`.

## Ý nghĩa mức độ cảnh báo

- **`BLOCKER`**: migration tạo unique index / `CHECK` constraint **không** tự dedupe — chắc chắn fail nếu `count > 0`.
  - `users_unexpected_system_role`: chuẩn hóa giá trị lạ về `USER`/`MANAGER`/`ADMIN` trước khi chạy `user/V3`.
  - `simple_payments_dup_bank_tx_id`: đối soát các giao dịch trùng `bank_transaction_id` trước khi chạy `shared/V5`.
  - `conversation_transfers_dup_pending`, `agent_workload_dup_tenant_agent`: xử lý trùng trước khi chạy `app/V9`.
  - `runtime_configs_dup_*`: xóa mềm (`is_deleted = true`) hoặc gộp key trùng trước khi chạy `config/V2`.
  - `usage_events_dup_tenant_idempotency`: đối soát/gộp event trùng trước khi chạy `message/V11`.
- **`WARN`**: migration **tự `DELETE` dòng trùng** (giữ `MIN(id)`) hoặc có dữ liệu `NULL` cần rà soát. **Bắt buộc backup bảng** trước khi rollout nếu `count > 0`:
  - `merchant_payment_sessions` (`shared/V8`)
  - `tenant_join_requests`, `tenant_invitations` (`tenant/V5`)
  - `licenses`, `device_bindings` (`app/V7`)
  - `customer_profiles` (`app/V8`)
  - `users.system_role IS NULL` (`user/V3`)
  - `runtime_configs` scope `TENANT`/`USER` nhưng ID tương ứng bị `NULL` (`config/V2`)
- **`INFO`**: số liệu tham khảo để theo dõi sau rollout (`SYSTEM_ADMIN` sẽ được đổi sang `ADMIN`, số bản ghi có key `NULL`).

## Ghi chú về `app/V7` và `app/V9` (đã sửa `2026-12-27`)

- **`app/V7__license_activation_unique_constraints.sql`:** đã bỏ `CURRENT_TIMESTAMP` khỏi mệnh đề `WHERE` của partial unique index (`uk_active_license_per_user`) để tương thích PostgreSQL (chỉ giữ `WHERE is_active = true`, khớp với `LicenseService.revokeLicenseForUser`).
- **`app/V9__routing_transfer_workload_constraints.sql`:** đã bổ sung `CREATE TABLE IF NOT EXISTS` cho `conversation_transfers` và `agent_workload` khớp `AppHubConfig` (trước đây hai bảng này chỉ có trong `message/V1__baseline.sql` bên `chatbot_message_db`). `app_preflight.sql` dùng `\gset` + `\if` của `psql` nên chạy an toàn cả trước và sau khi bảng tồn tại.
