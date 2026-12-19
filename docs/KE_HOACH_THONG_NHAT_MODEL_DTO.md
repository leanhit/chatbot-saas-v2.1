# Kế hoạch thống nhất Model / DTO

**Ngày:** 17/12/2026
**Phạm vi:** `backend/src/main/java/com/chatbot/**`
**Mục tiêu:** Một convention duy nhất cho entity, DTO, mapper — làm nền trước khi thêm tính năng mới (xem `KE_HOACH_NANG_CAP.md`).

---

## 1. Kiểm kê hiện trạng

### 1.1. Số lượng

| Loại | Số file | Ghi chú |
|------|---------|---------|
| `@Entity` (JPA) | ~91 | Đặt trong package `model/` |
| `*Request.java` | 84 | API input |
| `*Response.java` | 97 | API output |
| `*Dto.java` | 25 | Nội bộ / legacy / payload |
| Package `mapper/` | 18 | MapStruct-style thủ công |

### 1.2. Quy ước thư mục — ĐÃ thống nhất

```
core/<module>/
├── model/     # JPA entities
├── dto/       # request/response/dto
├── mapper/    # entity ↔ dto (tùy chọn)
├── service/
├── controller/
└── repository/
```

Không có package `entity/` — dùng `model/` là chuẩn.

### 1.3. Base entity

- `shared/model/BaseEntity` — createdAt/updatedAt (JPA Auditing)
- `shared/model/BaseCreatedEntity` — chỉ createdAt
- `shared/model/BaseInstantEntity` — dùng Instant thay LocalDateTime
- `core/tenant/infra/BaseTenantEntity` — thêm tenantId

---

## 2. Vấn đề phát hiện

### 2.1. DTO chết (dead code) — Xóa được ngay

7 class `*Dto` trong `core/training/dto/` **không được tham chiếu ở đâu ngoài chính file của nó** (đã grep toàn `src/`):

- `AgentSkillDto.java`
- `AgentCertificationDto.java`
- `AgentTrainingProgressDto.java`
- `CertificationLevelDto.java`
- `OnboardingProgressDto.java`
- `OnboardingTaskDto.java`
- `TrainingMaterialDto.java`

Module training đã có bộ `*Request`/`*Response` đầy đủ thay thế.

### 2.2. DTO trùng lặp semantics

| Cặp file | Vấn đề |
|----------|--------|
| `core/penny/dto/PennyBotDto.java` vs `PennyBotResponse.java` | Gần như giống hệt nhau (cùng 11 fields), cả hai đều được `PennyBotService` dùng |
| `core/app/registry/dto/AppConfigurationDto.java` | Chỉ dùng nội bộ trong `AppRegistryService`, nhưng nằm chung package `dto/` với API DTO |
| `spokes/facebook/dto/FacebookConnectionDto.java` vs `connection/dto/FacebookConnectionResponse.java` | Hai biểu diễn cùng connection ở 2 package khác nhau |
| `spokes/facebook/webhook/dto/*Dto.java` (12 file) | Payload webhook Meta — hợp lệ nhưng naming `*Dto` lẫn với API DTO |

### 2.3. Entity không extend Base class

Ít nhất 4 entity tự quản lý timestamp, không dùng `BaseEntity`:

- `shared/address/model/Address.java`
- `core/identity/model/RefreshToken.java`
- `core/penny/analytics/AnalyticsEvent.java`
- `core/penny/model/PennyConversationContext.java`

### 2.4. Mapper coverage không đều

- 18 package có `mapper/`; ~21 package `dto/` không có mapper — mapping nằm trong service hoặc static `fromEntity()` trong record (vd `AgentResponse.fromEntity`).
- Hai style song song: `TenantMapper`/`MerchantMapper` (class `@Component`) vs `AgentResponse.fromEntity` (static trong record).

---

## 3. Convention đề xuất

### 3.1. Naming

| Loại | Pattern | Ví dụ |
|------|---------|-------|
| API input | `*Request` (record) | `CreateTenantRequest`, `AgentRequest` |
| API output | `*Response` (record) | `TenantResponse`, `AgentResponse` |
| Payload ngoài (webhook, gRPC, provider) | `*Payload` hoặc giữ `*Dto` nhưng **package riêng** `payload/` | `WebhookEventPayload` |
| Internal service DTO (không ra API) | `*Dto` trong package `internal/` hoặc `service/` | — |

**Quy tắc:** `dto/` chỉ chứa `*Request`/`*Response`. Không đặt `*Dto` trong `dto/` nữa.

### 3.2. Mapping

Chọn **một** style cho code mới:

- **Ưu tiên:** static factory trong record — `public static XxxResponse fromEntity(Xxx entity)` (đơn giản, không cần Spring bean, đã dùng trong `AgentResponse`).
- **Cho phép:** class `Mapper` `@Component` khi mapping phức tạp (nhiều entity, custom logic) — vd `TenantMapper`, `MerchantMapper`.
- **Cấm:** MapStruct annotation processing (chưa có trong build.gradle, tránh thêm dependency).

### 3.3. Entity

- Mọi entity mới **bắt buộc** extend `BaseEntity` (hoặc `BaseTenantEntity` nếu thuộc tenant scope).
- `BaseInstantEntity` chỉ dùng khi thực sự cần `Instant` (gRPC boundary).

### 3.4. Validation

- `*Request` record bắt buộc có Jakarta validation (`@NotBlank`, `@Size`...) như `AgentRequest`.
- `*Response` không chứa field nhạy cảm (secret, password hash) — xem `MerchantMapper.toResponse(key, includeSecrets)`.

---

## 4. Kế hoạch thực hiện

### Sprint A — Dọn dead code & trùng lặp (an toàn, ~0.5 ngày)

1. Xóa 7 file `*Dto` chết trong `core/training/dto/`.
2. Merge `PennyBotDto` → `PennyBotResponse` (cập nhật `PennyBotService`).
3. Quyết định `AppConfigurationDto`: đổi tên thành `AppConfiguration` (nếu là model nội bộ) hoặc chuyển sang package `internal/`.
4. `FacebookConnectionDto` vs `FacebookConnectionResponse`: giữ `Response` cho API, đổi `Dto` thành `FacebookConnectionPayload` hoặc đánh dấu deprecated nếu chỉ dùng nội bộ.

### Sprint B — Entity base (ĐÃ REVIEW 17/12/2026 — không cần sửa)

Kết quả rà soát 4 entity không extend Base:

| Entity | Lý do KHÔNG ép về BaseEntity |
|--------|------------------------------|
| `RefreshToken` | Dùng `Instant` + cột `created_date`/`expiry_date` riêng, `@PrePersist` set expiry 30 ngày. Đổi sang BaseInstantEntity = rename cột → cần migration. |
| `AnalyticsEvent` | Append-only event log; `created_at` (Instant, updatable=false) đã đủ — `updatedAt` vô nghĩa với event. |
| `PennyConversationContext` | Đã có `created_at` + `last_updated` (Instant) — semantics tương đương audit. |
| `Address` | Chưa có audit field nào. Thêm `created_at`/`updated_at` cần `ALTER TABLE addresses` trên hub DB — production chạy `ddl-auto: validate` nên **bắt buộc migration thủ công**, để khi nào có dịp migrate schema. |

**Quyết định:** giữ nguyên 4 entity, ghi nhận là ngoại lệ có chủ đích. Entity mới vẫn bắt buộc extend `BaseEntity`/`BaseTenantEntity`/`BaseInstantEntity`.

### Sprint C — Áp dụng cho module mới (liên tục)

7. Module mới (web widget, Zalo, CRM-lite) viết theo convention mục 3 ngay từ đầu.
8. Khi refactor module cũ (vd `FacebookWebhookService` → `ChannelAdapter`), nhân tiện đổi `*Dto` → `*Payload`/`Response`.

### Không làm

- Không rename hàng loạt 200+ file DTO cũ — rủi ro cao, lợi ích thấp.
- Không đổi package structure `model/dto/mapper` — đã ổn.

---

## 5. Checklist review cho PR mới

- [ ] Entity extend `BaseEntity`/`BaseTenantEntity`?
- [ ] API dùng `*Request`/`*Response`, không dùng `*Dto` trong `dto/`?
- [ ] `*Request` có validation annotation?
- [ ] `*Response` không lộ secret?
- [ ] Mapping theo style đã chọn (static `fromEntity` hoặc Mapper class)?
- [ ] Không tạo file DTO chết (phải có ít nhất 1 nơi sử dụng)?

---

## 6. Quy trình chống regression sau mỗi lần sửa

Mỗi Sprint A/B là refactor — rủi ro chính là **compile pass nhưng runtime/API contract vỡ** (đổi tên field, mất validation, sai mapping, entity thiếu cột timestamp). Quy trình bắt buộc:

### 6.1. Trước khi sửa

1. **Chạy baseline test**: `./gradlew test` — ghi nhận test nào đang fail sẵn (nếu có) để không đổ lỗi cho thay đổi của mình.
2. **Grep usage**: với mỗi class sẽ xóa/rename, grep toàn `src/` (kể cả `src/test`) xác nhận không còn tham chiếu. Đặc biệt cẩn thận với:
   - Jackson serialization (field rename → frontend vỡ, không lỗi compile).
   - WebSocket payload (DTO đổi shape → agent UI vỡ).
   - gRPC proto mapping (đổi DTO → hub-spoke contract vỡ).
3. **Chụp API contract**: nếu module có controller, gọi thử endpoint chính trước khi sửa (hoặc dùng test hiện có) để có "before" response.

### 6.2. Trong khi sửa

4. **Một thay đổi một lần commit**: xóa 1 file DTO chết = 1 commit; merge `PennyBotDto` = 1 commit. Dễ bisect khi lỗi.
5. **Không đổi tên field trong cùng commit với đổi class** — tách 2 bước để biết lỗi đến từ đâu.

### 6.3. Sau khi sửa

6. **Compile + test**: `./gradlew build` (gồm test).
7. **Test integration liên quan**: module nào đụng tới thì chạy test của module đó, vd training → `./gradlew test --tests "*Training*"`.
8. **Smoke test API thủ công** cho endpoint bị ảnh hưởng (nếu không có integration test): login → gọi endpoint → so response với "before".
9. **Kiểm tra frontend**: nếu DTO là API response, mở màn hình tương ứng trên UI kiểm tra hiển thị (field null, sai format ngày `DateUtils.API_DATETIME_FORMAT`).

### 6.4. Rollback

10. Mỗi commit nhỏ + message rõ ràng (`refactor: remove dead training DTOs`) → revert được từng phần.
11. Nếu phát hiện lỗi sau deploy: ưu tiên revert commit gây lỗi thay vì fix nóng.

### 6.5. Test coverage hiện có (tham khảo)

- 104 file test, có Testcontainers (Postgres thật) + H2.
- Đã có contract test mẫu: `shared/dto/ErrorResponseContractTest`, `config/JacksonUtcContractTest` — nên bổ sung contract test cho DTO sắp refactor trước khi sửa.

---

## 7. Ước lượng

| Sprint | Effort | Rủi ro |
|--------|--------|--------|
| A — dead code + trùng lặp | 0.5 ngày | Thấp |
| B — entity base | 1–2 ngày | Trung bình (cần check DB schema có cột created_at/updated_at chưa) |
| C — convention cho code mới | 0 (áp dụng dần) | Không |
