# Kế hoạch rà soát và hoàn thiện `core/training`

> Phạm vi: `backend/src/main/java/com/chatbot/core/training/**` (49 file).
> Ngày lập: `2026-12-24`
> Điểm chạm chéo: `shared/storage`, `core/tenant`, Penny/AI training consumers và background jobs.

## 1. Tóm tắt điều hành

`core/training` chưa được rà trong các đợt trước. Đây là package xử lý upload và dữ liệu training; cần kiểm tra tenant isolation, file safety, giới hạn tài nguyên và quyền truy cập trước production.
Không suy diễn rằng package an toàn chỉ vì `shared/storage` hoặc `core/penny` đã có các vá liên quan.

## 2. Danh sách lỗi chi tiết

### 2.1 Critical

Chưa audit; chưa xác nhận lỗi.

### 2.2 High

- Cần rà tenant scoping của dataset/job/status/read/delete và mọi repository query.
- Cần rà upload validation, storage path/presigned access và ownership khi tải/xóa file.

### 2.3 Medium

- Cần rà size/row/token limits, background retry/idempotency, cleanup và error/log redaction.

### 2.4 Stub / chưa hoàn thiện

Chưa có audit findings/test evidence; các mục trên là phạm vi cần kiểm tra, không phải lỗi đã xác nhận.

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

- Giữ API contract nếu chỉ bổ sung tenant-first repository guards và input limits.
- Thay đổi upload/storage path hoặc job state cần phối hợp caller, worker, storage config và retention.
- Mọi migration cần preflight dữ liệu tồn tại và chạy suite độc lập nếu dùng Testcontainers.

## 4. Kế hoạch hoàn thiện theo đợt

- [ ] Đợt 1 (P0) — Audit tenant ownership và authorization trên controller/service/repository.
- [ ] Đợt 2 (P1) — Audit upload/storage safety, quotas và tenant-safe downloads.
- [ ] Đợt 3 (P2) — Audit worker retry/idempotency, cleanup, metrics và error handling.

## 5. Kế hoạch kiểm thử & lệnh xác minh

- Sau audit: `cd backend && ./gradlew test --tests 'com.chatbot.core.training.*'`.
- Chạy regression với `shared/storage` và package tiêu thụ training data.
- Chưa có test result để báo cáo.

## 6. Tiêu chí hoàn thành (Definition of Done)

- [ ] Findings Critical/High/Medium/Stub được xác nhận bằng code path cụ thể.
- [ ] Tenant, upload, quota và background-job tests pass.
- [ ] Regression trực tiếp và `git diff --check` pass; ghi kết quả và residual risks.
