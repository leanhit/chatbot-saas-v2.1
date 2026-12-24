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

Chưa ghi nhận mục Critical đã xác nhận trong đợt này; cần hoàn tất rà controller/WebSocket authorization trước khi chốt package.

### 2.2 High

| Vấn đề | Vị trí | Trạng thái |
|---|---|---|
| Conversation/message save/delete dùng lookup không tenant | `ConversationService`, `MessageService`, repositories | Đã chuyển tenant-first. |
| SLA/end/error/AI/timeout/reassignment dùng ID không tenant | Workflow/assignment services | Đã tenant-scope các luồng chính. |
| Usage idempotency key dedup toàn hệ thống | Usage billing repository/service | Đã scope bằng tenant + idempotency key. |
| Takeover cleanup/bot auto-assign dùng conversation ID không tenant | Takeover/assignment services | Đã thêm TenantContext lookup; WebSocket handler vẫn cần rà sâu. |

### 2.3 Medium

Agent/owner inbox mutation policy và MEMBER assignment cần xác minh role, agent identity mapping và controller/WebSocket entry points.

### 2.4 Stub / chưa hoàn thiện

- TakeoverWebSocketHandler và một số AgentService method còn lookup cross-tenant theo ghi nhận trước đó.
- MEMBER assignment cần map user ID sang agent ID; không để TODO được xem là đã hoàn tất.

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

- Tenant-first queries yêu cầu TenantContext sẵn có trên mọi scheduled, WebSocket và async path.
- Usage idempotency thay đổi key scope; giữ compatibility với billing/reconciliation retries.
- Authorization bổ sung ở inbox/WebSocket có thể đổi hành vi client và cần regression integration.

## 4. Kế hoạch hoàn thiện theo đợt

- [x] Đợt 1 (P0) — Tenant scope cho message/conversation operations và workflows chính.
- [x] Đợt 2 (P1) — Tenant-scoped idempotency, takeover cleanup và auto-assignment.
- [ ] Đợt 3 (P2) — Rà WebSocket/AgentService, chốt role mapping và chạy regression.

## 5. Kế hoạch kiểm thử & lệnh xác minh

- [x] Rerun `cd backend && ./gradlew test --tests 'com.chatbot.core.message.*'` pass trong lượt chuẩn hóa sau khi sửa test fixtures dùng tenant-scoped repository methods.
- [x] Các test idempotency được cập nhật theo tenant + key; cùng idempotency key ở tenant khác được kiểm tra độc lập.
- [ ] Regression chéo với `core/payment` và rà takeover WebSocket/AgentService còn mở.

## 6. Tiêu chí hoàn thành (Definition of Done)

- [x] Full message suite pass tại revision hiện tại.
- [ ] Takeover WebSocket và AgentService tenant/role guards được rà và test.
- [ ] Cross-package regression với tenant/payment pass; `git diff --check` sạch.
