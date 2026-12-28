# Kế hoạch sửa lỗi và hoàn thiện phần còn lại của `core/payment`

> Phạm vi: `core/payment/{plan,invoice,gateway,merchant,common}`; không gồm `transaction` trong [nang-cap-simplepayment.md](./nang-cap-simplepayment.md).
> Ngày lập: `2026-12-24`
> Điểm chạm chéo: `core/tenant` package/role, `core/user` balance ledger, `core/message` usage billing, shared payment datasource.

## 1. Tóm tắt điều hành

Đợt đã vá tập trung vào tenant-scoped merchant/invoice operations, secure secrets, atomic usage counts và discount concurrency.
Package payment suite và production compile đã pass theo lần xác minh gần nhất.
External bank adapter và webhook consumer/dedup chưa hoàn tất; không bật thanh toán thật cho tới khi các phần này được tích hợp và xác minh.

## 2. Danh sách lỗi chi tiết

### 2.1 Critical

Chưa ghi nhận mục Critical còn mở trong phần đã vá; external payment adapter/consumer vẫn là điều kiện production riêng.

### 2.2 High

| Mục | Hiện trạng ban đầu | Trạng thái |
|---|---|---|
| Merchant order ID | Unique toàn hệ thống thay vì theo merchant. | Unique theo merchant + merchant order ID. |
| Merchant credentials/session | UUID substring có entropy thấp. | Thay bằng secure random token. |
| Merchant usage count | Lost update dưới concurrency. | Atomic increment repository. |
| Discount usage | Không lock nên có thể vượt total/per-user limit. | Pessimistic lock và kiểm tra hạn mức. |
| Invoice mutation | Update/delete chưa tenant scoped đầy đủ. | Thêm tenant-scoped update và delete. |
| Invoice number | Dựa global count nên có race. | Date + secure random suffix. |
| Merchant filter | TenantContext có thể rò sang request reuse thread. | Clear trong finally. |

### 2.3 Medium

- Migration shared/V8 thêm constraints cho merchant/discount; cần xác minh dữ liệu trùng trước production.
- External bank adapter, webhook consumer dedup/reconciliation chưa triển khai/kiểm thử đầu-cuối.

### 2.4 Stub / chưa hoàn thiện

Chưa hoàn tất adapter ngân hàng thật và webhook consumer/dedup; đây là blocker production, không phải phần đã được unit suite chứng minh.

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

- Constraints có thể fail khi production có dữ liệu duplicate; chạy preflight/dedupe trước migration.
- API merchant và invoice hiện phụ thuộc tenant context đã xác thực; caller cần gửi context đúng.
- Tích hợp bank/webhook thay đổi contract và phải cùng cập nhật cấu hình/provider, consumer idempotency và retry.

## 4. Kế hoạch hoàn thiện theo đợt

- [x] Đợt 1 (P0) — Merchant secret/order/usage, discount locking, invoice tenant scope.
- [x] Đợt 2 (P1) — Preflight unique migrations trên Docker app DB; không phát hiện duplicate dữ liệu hiện tại cho license/customer/tag/transfer/workload. Regression tenant/user/message còn theo dõi riêng.
- [ ] Đợt 3 (P2) — Tích hợp bank adapter thật, webhook consumer/dedup và reconciliation end-to-end.

## 5. Kế hoạch kiểm thử & lệnh xác minh

- Đã chạy: `cd backend && ./gradlew test --tests 'com.chatbot.core.payment.*'` — pass theo lần xác minh gần nhất.
- Đã chạy production compile và `git diff --check`.
- [x] Preflight Docker `2026-12-28`: app DB có 6 unique index mục tiêu; tenant/message/user/shared/payment index tồn tại và các bảng target hiện không có duplicate row.
- [x] Official `backend/scripts/preflight/run_preflight.sh`: pass `0 BLOCKER, 0 WARN, 0 ERROR` trên 5 database; không phát hiện duplicate migration blockers.
- [x] Refactor subdomain `2026-12-28`: `PaymentRefundService` dùng `RefundInvoiceUpdater` port; không còn import `payment.invoice` trực tiếp.
- [x] Refactor subdomain `2026-12-28`: `SimplePaymentService` dùng `PaymentGatewayPort`/`PaymentPlanPort`; controller/mapper dùng port thay gateway/plan concrete. Payment suite 33 suites / 142 tests pass.
- Cần chạy regression chéo với `core/tenant`, `core/user`, `core/message` trước rollout.
- Adapter/provider thật và webhook consumer cần integration test trên môi trường phù hợp.

## 6. Tiêu chí hoàn thành (Definition of Done)

- [x] Các vá tenant/concurrency/secret có package tests pass theo lần xác minh gần nhất.
- [x] Migration preflight đọc-only pass trên Docker hiện tại; cross-package regression với tenant/user/message tiếp tục theo dõi.
- [ ] Bank adapter thật, webhook dedup/retry và reconciliation được triển khai/test.
- [ ] Không bật live payment trước khi các mục production blocker hoàn tất.
