# Kế hoạch sửa lỗi và hoàn thiện `core/customer`

> Phạm vi: `backend/src/main/java/com/chatbot/core/customer/**` (65 file).
> Ngày lập: `2026-12-24`
> Điểm chạm chéo: `core/tenant`, `core/message`, `shared/storage`, migration app/V8.

## 1. Tóm tắt điều hành

Đợt vá tập trung tenant isolation, ownership, CSV formula safety và follow-up routing.
Customer suite và FollowUpReminderServiceTest đã pass theo ghi nhận trước đó.
Trước rollout cần giữ V8 migration đồng bộ và chạy regression với caller tenant/message.

## 2. Danh sách lỗi chi tiết

### 2.1 Critical

`externalId` unique toàn hệ thống trước đây chặn cùng PSID ở nhiều tenant; đã chuyển sang composite tenant/external ID với migration app/V8.

### 2.2 High

| Vấn đề | Vị trí | Trạng thái |
|---|---|---|
| Profile/timeline/stats dùng lookup cross-tenant hoặc check sau query | Customer profile/timeline/segmentation services | Tenant-first repository lookup. |
| Profile/tag/note/feedback/follow-up/customer endpoints thiếu `isActiveMember`/`isOwnerOrEditor` nhất quán; `CustomerController` thiếu giới hạn `page`/`size` và allowlist `sort` | `CustomerController`, `CustomerProfileController`, `CustomerTagController`, `FeedbackController`, `FollowUpController` | **ĐÃ VÁ (`2026-12-25`)**: thêm `requireActiveMember()` cho toàn bộ read/agent-action endpoints, `requireOwnerOrEditor()` cho `FeedbackController` (`PUT`/`DELETE`/`satisfaction`) & `CustomerProfileController` (`DELETE /notes`, `recalculate-tier(s)`), derive `reviewedBy` từ user xác thực, giới hạn `size <= 100` và allowlist `sort` trong `CustomerController`. |
| CSV export có thể tạo spreadsheet formula | Customer CSV export | Prefix apostrophe cho giá trị bắt đầu bằng `=,+,-,@`. |
| Feedback mutation lookup cross-tenant | Feedback service/repository | Đã chuyển sang tenant-scoped lookup. |
| Reminder có thể gửi cho agent tenant khác | Follow-up reminder service | Agent lookup đã thêm tenant ID. |

### 2.3 Medium

- CSV import formula validation đã có trước preview/import.
- GDPR export/anonymize đã tenant-first.
- Due reminder query loại record soft-deleted.

### 2.4 Stub / chưa hoàn thiện

Không có stub được ghi trong đợt này; cần xác nhận lại các caller của export/anonymize khi chạy regression.

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

- Composite unique index có thể fail nếu dữ liệu hiện có duplicate trong cùng tenant; migration cần preflight.
- Owner/editor guard có thể siết hành vi các client trước đây dựa vào authenticated-only.
- Formula neutralization thay đổi CSV output có chủ đích để bảo vệ spreadsheet consumers.

## 4. Kế hoạch hoàn thiện theo đợt

- [x] Đợt 1 (P0) — Tenant-first lookups và owner/editor write guard.
- [x] Đợt 2 (P1) — CSV formula safety, feedback scope, reminder tenant binding.
- [ ] Đợt 3 (P2) — Regression chéo với tenant/message và migration preflight.

## 5. Kế hoạch kiểm thử & lệnh xác minh

- [x] Rerun `cd backend && ./gradlew test --tests 'com.chatbot.core.customer.*' --no-daemon` — **pass `2026-12-25` (17 suites, 96 tests, 0 failures/errors/skipped)**, gồm `CustomerControllerSecurityTest`.
- Cần xác nhận migration `app/V8` trên dữ liệu target trước rollout.

## 6. Tiêu chí hoàn thành (Definition of Done)

- [x] Tenant isolation/CSV/formula changes có test package pass theo lần kiểm trước.
- [ ] Migration preflight và regression với `core/tenant`, `core/message` pass.
- [ ] Ghi lại kết quả test của revision hiện tại và residual risk.
