# Kế hoạch sửa lỗi và hoàn thiện `core/message`

> Phạm vi: `backend/src/main/java/com/chatbot/core/message/**` (108 file).
> Ngày lập: `2026-12-24`
> Điểm chạm chéo: `core/tenant`, `core/payment` usage billing, WebSocket auth, `core/penny`.

## 1. Tóm tắt điều hành

Các luồng conversation/message mutation, workflows và usage idempotency đã được chuyển tenant-first.
104 test của package pass trước các chỉnh sửa cuối; production compile pass sau đó, nên cần rerun suite đầy đủ.
TakeoverWebSocketHandler/AgentService và agent identity mapping còn mở.

## 2. Danh sách lỗi chi tiết

### 2.1 Critical

| Vấn đề | Vị trí | Trạng thái |
|---|---|---|
| **Unique index `usage_events` vẫn là global, lệch với code tenant-scoped** | `db/migration/message/V6__create_usage_billing.sql:14-15` + `V11__scope_usage_events_idempotency_per_tenant.sql` | **ĐÃ VÁ (`2026-12-24`)**: thêm migration `message/V11` drop `uk_usage_events_idempotency` và tạo unique index `(tenant_id, idempotency_key)`. Cần chạy preflight duplicate nếu DB cũ đã có dữ liệu lệch. |
| **WebSocket handshake không kiểm tra active membership của tenant** | `WebSocketAuthInterceptor.java` (dùng chung `/ws/takeover`, `/ws/presence`, `/ws/notifications`) | **ĐÃ VÁ (`2026-12-24`)**: thêm `tenantPermissionValidator.isActiveMember(tenantId, email)` trong `beforeHandshake`; từ chối user không thuộc tenant. |
| **Vòng lặp vô hạn Redis Pub/Sub cho takeover broadcast** | `RedisTakeoverMessageListener.java:50` ↔ `TakeoverWebSocketHandler.broadcastToTenant()` | **ĐÃ VÁ (`2026-12-24`)**: thêm `broadcastToTenantLocal()` và đổi listener gọi hàm local thay vì publish lại Redis. |

Cần hoàn tất thêm rà controller/WebSocket còn lại (ví dụ `MEMBER` assignment mapping) trước khi chốt package.

### 2.2 High

| Vấn đề | Vị trí | Trạng thái |
|---|---|---|
| Conversation/message save/delete dùng lookup không tenant | `ConversationService`, `MessageService`, repositories | Đã chuyển tenant-first. |
| SLA/end/error/AI/timeout/reassignment dùng ID không tenant | Workflow/assignment services | Đã tenant-scope các luồng chính. |
| Usage idempotency key dedup toàn hệ thống | `UsageBillingService` + `message/V11` | **ĐÃ VÁ (`2026-12-24`)**: DB index `(tenant_id, idempotency_key)`, dùng `saveAndFlush` và bắt `DataIntegrityViolationException` trả `false` khi race. |
| Tin nhắn user trên gói **giới hạn** không ghi `UsageEvent` | `MessageUsageService.validateAndIncrementMessageCount` | **ĐÃ VÁ (`2026-12-24`)**: gọi `recordMessageUsageEvent(tenantId)` sau khi pass limit check (không ghi nếu vượt limit). |
| Key idempotency phụ thuộc counter Redis & thiếu null-check `messageLimit` | `MessageUsageService.java` | **ĐÃ VÁ (`2026-12-24`)**: chuyển key sang UUID không phụ thuộc counter Redis; set TTL 32 ngày khi `count == 1`; null-safe `messageLimit` mặc định `0`. |
| `canUseAiTokens` tính theo tháng dương lịch thay vì chu kỳ gói | `UsageBillingService.java` | **ĐÃ VÁ (`2026-12-24`)**: dùng chung helper `resolveBillingPeriodStart(now, activatedAt)` theo `packageActivatedAt`. |
| Takeover WebSocket thiếu đóng session rỗng tenant, rò rỉ `tenantSessions`, thiếu kiểm tra tenant khi gửi local | `TakeoverWebSocketHandler.java` | **ĐÃ VÁ (`2026-12-24`)**: đóng `POLICY_VIOLATION` khi thiếu `tenantId` (connect & message), dọn `tenantSessions` trong health check, chặn cross-tenant delivery trong `sendToConversationLocal`. |
| `AgentService.updateAgentFromDto` thiếu `tenantId`/`currentLoad` khi gọi `validateAgent`; các method load/activity chưa theo `TenantContext` | `AgentService.java`, `AgentController.java` | **ĐÃ VÁ (`2026-12-24`)**: gán `tenantId` và giữ `currentLoad` cũ khi null; chuyển `updateAgent`/`deleteAgent`/`getAgentByIdAndTenantId` sang `findByIdAndTenantId`; `incrementAgentLoad`/`decrementAgentLoad`/`updateLastActivity` dùng `findScopedAgent`; chặn `subList` vượt giới hạn trong `AgentController.getAgents`. |

### 2.3 Medium

Agent/owner inbox mutation policy và MEMBER assignment cần xác minh role, agent identity mapping và controller/WebSocket entry points.

### 2.4 Stub / chưa hoàn thiện

- MEMBER assignment cần map user ID sang agent ID; không để TODO được xem là đã hoàn tất.
- `TakeoverWebSocketHandler.heartbeatExecutor` được khởi tạo nhưng chưa sử dụng/shutdown (code thừa nhỏ).

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

- Tenant-first queries yêu cầu TenantContext sẵn có trên mọi scheduled, WebSocket và async path.
- Usage idempotency thay đổi key scope; giữ compatibility với billing/reconciliation retries.
- Authorization bổ sung ở inbox/WebSocket có thể đổi hành vi client và cần regression integration.

## 4. Kế hoạch hoàn thiện theo đợt

- [x] Đợt 1 (P0) — Tenant scope cho message/conversation operations và workflows chính.
- [x] Đợt 2 (P1) — Tenant-scoped idempotency, takeover cleanup và auto-assignment.
- [ ] Đợt 3 (P2) — Rà WebSocket/AgentService, chốt role mapping và chạy regression.

## 5. Kế hoạch kiểm thử & lệnh xác minh

- [x] Rerun `cd backend && ./gradlew test --tests 'com.chatbot.core.message.*' --tests 'com.chatbot.config.RedisTakeoverMessageListenerTest' --no-daemon` pass ngày `2026-12-24` (29 suites, 120 tests, 0 lỗi/skip) bao gồm `WebSocketAuthInterceptorTest`, `TakeoverWebSocketHandlerSecurityTest`, `RedisTakeoverMessageListenerTest` và `AgentServiceTenantSecurityTest`.
- [x] Các test idempotency được cập nhật theo tenant + key; cùng idempotency key ở tenant khác được kiểm tra độc lập.
- [x] Preflight migration `2026-12-28`: message DB có unique index `(tenant_id, idempotency_key)`; không phát hiện duplicate dữ liệu hiện tại cho usage idempotency hoặc public widget key.
- [x] Official `backend/scripts/preflight/run_preflight.sh`: message preflight pass `0 BLOCKER, 0 WARN, 0 ERROR`, không phát hiện duplicate usage `(tenant_id, idempotency_key)`.
- [ ] Regression chéo với `core/payment` (đã pass riêng, chưa chạy cùng invocation) và hoàn tất `MEMBER` assignment mapping.

## 6. Tiêu chí hoàn thành (Definition of Done)

- [x] Full message suite pass tại revision hiện tại.
- [x] Takeover WebSocket (`WebSocketAuthInterceptor`, `TakeoverWebSocketHandler`, `RedisTakeoverMessageListener`) và `AgentService`/`AgentController` tenant/role guards đã được rà, vá và test (`2026-12-24`).
- [ ] Cross-package regression với tenant/payment pass; `git diff --check` sạch.
