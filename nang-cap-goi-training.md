# Kế hoạch rà soát và hoàn thiện `core/training`

> Phạm vi: `backend/src/main/java/com/chatbot/core/training/**` (49 file).
> Ngày cập nhật: `2026-12-25`
> Điểm chạm chéo: `core/message` (`Agent`, `AgentRepository`, `AgentAssignmentService`, `AgentConversationStatsService`), `core/tenant` (`TenantContext`, `TenantPermissionValidator`, `TenantAuditLogService`).

## 1. Tóm tắt điều hành

Đã hoàn tất rà soát mã nguồn `core/training` theo thực tế code: package này quản lý **đào tạo nhân viên/agent** (tài liệu, danh mục, onboarding, kỹ năng, chứng chỉ), **không** xử lý upload file hay dataset AI model như giả định ban đầu.
Các lỗi Critical/High về thiếu kiểm tra active membership ở toàn bộ READ endpoint, thiếu quyền ở `startOnboardingTask`, task cross-tenant/duplicate progress, giới hạn điểm kỹ năng và nguy cơ NPE đã được vá và kiểm chứng bằng unit test.

## 2. Danh sách lỗi chi tiết

### 2.1 Critical

| Vấn đề | Vị trí | Trạng thái |
|---|---|---|
| `POST /api/training/onboarding/tasks/{taskId}/start` không kiểm tra quyền caller (`agentId` tùy ý) | `TrainingController.java` | **ĐÃ VÁ (`2026-12-25`)**: thêm `requireSelfAgentOrOwnerOrEditor(request.agentId)`. |
| `OnboardingService.startTask()` không kiểm tra `taskId` thuộc `tenantId` và tạo dòng progress trùng khi gọi lặp | `OnboardingService.java`, `AgentOnboardingTaskRepository.java` | **ĐÃ VÁ (`2026-12-25`)**: thêm `findByIdAndTenantId`, bắt buộc `tenantId != null`, trả bản ghi hiện có nếu đã start. |

### 2.2 High

| Vấn đề | Vị trí | Trạng thái |
|---|---|---|
| Toàn bộ endpoint GET ở cả 4 controller (`Training`, `Onboarding`, `Certification`, `Skill`) không kiểm tra active membership của tenant | `TrainingController`, `OnboardingController`, `CertificationController`, `SkillController` | **ĐÃ VÁ (`2026-12-25`)**: thêm `requireActiveMember()` ở cả 4 controller và gọi trên mọi GET endpoint. |
| `TrainingController.awardCertification()` không kiểm tra `agentId` thuộc `tenantId` trước khi gọi service | `TrainingController.java` | **ĐÃ VÁ (`2026-12-25`)**: xác minh `agentRepository.findByIdAndTenantId(request.agentId, currentTenantId)`. |
| `SkillAssessmentService.updateSkill()` chấp nhận điểm ngoài khoảng `[0, 100]` hoặc `null` | `SkillAssessmentService.java` | **ĐÃ VÁ (`2026-12-25`)**: bắt buộc `tenantId != null` và `0 <= score <= 100`. |

### 2.3 Medium

| Vấn đề | Vị trí | Trạng thái |
|---|---|---|
| Nguy cơ NPE khi `progress`, `score`, `displayOrder` hoặc `quizScore` là `null` | `TrainingService.java` | **ĐÃ VÁ (`2026-12-25`)**: null-safe ở `getAgentsWithTrainingStats()` và `updateSkillScore()` (clamp `0..100`). |
| `CertificationController.awardCertification()` nhận `issuedBy` từ client thay vì tự lấy email người cấp | `CertificationController.java` | **Còn mở (nhỏ):** giữ nguyên signature để không đổi API contract; nên rà cùng frontend nếu muốn ép server-side. |
| `TrainingController.updateProgress()` cho phép self-agent tự gửi `quizScore`/`COMPLETED` | `TrainingController.java` | **Còn mở (nhỏ):** cần quyết định nghiệp vụ chấm quiz phía server hay giữ client-reported cho tài liệu tự học. |
| URL ngoài (`externalUrl`/`fileUrl`) chưa giới hạn scheme `http/https` | DTO/service training | **Còn mở (nhỏ):** cần xác thực scheme để tránh `javascript:` nếu frontend render trực tiếp. |

### 2.4 Stub / chưa hoàn thiện

- Không có file-upload / storage / dataset worker trong `core/training`; phần storage safety thuộc `spokes/minio` (trong [nang-cap-goi-kenh-tich-hop.md](./nang-cap-goi-kenh-tich-hop.md)).

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

- User không phải active member của tenant sẽ nhận `403` thay vì đọc được dữ liệu training/skill/certification.
- `startTask` sẽ từ chối `taskId` thuộc tenant khác và trả lại bản ghi tiến độ cũ thay vì tạo bản ghi trùng.
- `updateSkill` sẽ trả lỗi `IllegalArgumentException` nếu `score` nằm ngoài `0..100`.
- Không thay đổi DB schema hoặc URL/DTO contract.

## 4. Kế hoạch hoàn thiện theo đợt

- [x] Đợt 1 (P0) — Audit & vá tenant ownership và authorization trên cả 4 controller + `OnboardingService`.
- [x] Đợt 2 (P1) — Vá `SkillAssessmentService` score bounds và `TrainingController.awardCertification` agent-tenant check.
- [x] Đợt 3 (P2) — Vá null-safety trong `TrainingService`; ghi nhận các điểm residual nhỏ về `issuedBy`, server-side quiz grading và URL scheme.

## 5. Kế hoạch kiểm thử & lệnh xác minh

- [x] `cd backend && ./gradlew test --tests 'com.chatbot.core.training.*' --no-daemon` — **pass `2026-12-25` (6 suites, 32 tests, 0 lỗi/skip)**, bao gồm `TrainingControllerSecurityTest` và test mới trong `OnboardingServiceTest`, `SkillAssessmentServiceTest`.
- Chưa chạy integration/frontend test cho các thay đổi `403` mới trên các GET endpoint.

## 6. Tiêu chí hoàn thành (Definition of Done)

- [x] Findings Critical/High/Medium/Stub được xác nhận bằng code path cụ thể (và sửa lại phạm vi sai so với giả định file-upload ban đầu).
- [x] Tenant/auth/score-bound/idempotency unit tests pass (`6 suites, 32 tests`).
- [x] `git diff --check` pass; các residual risks nhỏ đã ghi rõ.
