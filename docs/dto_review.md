Báo cáo đầy đủ ở 
dto_model_report.md
.

Kết luận: Chưa thống nhất, 4 vấn đề lớn
❌ 1. Tên: *Dto vs *DTO trộn lẫn
21 file *Dto.java + 38 file *DTO.java — cùng domain có cả hai (ví dụ customer có cả CustomerDto và FeedbackDTO)
Đề xuất: chọn *Dto (theo Java naming convention, camelCase)
❌ 2. Cấu trúc: class @Data vs record trộn trong cùng domain
customer vừa có CustomerDto (class + @Data @Builder) vừa có CreateCustomerNoteRequest (record)
Record immutable nên dùng cho request; class @Data nên dùng cho response/mutable → hiện không có quy ước rõ
❌ 3. Không có BaseEntity — 54/89 entity tự khai báo createdAt/updatedAt
@EnableJpaAuditing chỉ có ở PaymentConfig, không phải config chính
Chỉ 3 entity dùng @CreatedDate đúng cách
Đây là vấn đề quan trọng nhất vì ảnh hưởng tính chính xác của dữ liệu
❌ 4. Response wrapper không nhất quán
9 file dùng ApiResponse<T>, phần còn lại dùng bare ResponseEntity<X>
ResponseEntity<Map<String,Object>> xuất hiện nhiều lần — không có contract, không type-safe


=========================


Tóm tắt nhanh
Hạng mục	Trạng thái	Mức độ ảnh hưởng
Tên DTO: *Dto vs *DTO	❌ Không thống nhất — cùng tồn tại	Thấp (compile OK, nhưng messy)
Cấu trúc DTO: class vs record	❌ Trộn lẫn trong cùng domain	Trung bình
Kiểu ID entity: Long vs UUID vs String	❌ Không nhất quán, không có BaseEntity	Cao
Response wrapper	❌ ApiResponse<T> và bare ResponseEntity<X> trộn lẫn	Trung bình
Mapper	❌ Thủ công hoàn toàn, không nhất quán (static/instance/component)	Trung bình
JPA Auditing	❌ Không có BaseEntity; 54/89 entity tự khai báo createdAt	Cao
Validation @Valid	⚠️ Training domain: 0 controller có @Valid	Trung bình
@Builder + @NoArgsConstructor	✅ Phổ biến, đủ nhất quán trong class-based DTO	—
1. Đặt tên DTO: *Dto vs *DTO
Hai quy ước đang dùng song song:

Domain	*Dto	*DTO
ai	0	2
analytics	0	1
customer	2	4
message	0	8
penny	2	0
routing	0	6
training	0	7
Tổng: 21 file *Dto.java và 38 file *DTO.java — tỷ lệ gần 1:2, không domain nào thống nhất hoàn toàn trừ penny và message.

NOTE

*Request.java (79) và *Response.java (60) dùng quy ước riêng, nhất quán nội bộ. Vấn đề nằm ở các file có hậu tố Dto/DTO — nên chọn 1 quy ước (đề xuất: camelCase Dto theo Java convention) và đổi tên dần.

2. Cấu trúc DTO: class vs record

Dùng @Data class (Lombok):  273 file
Dùng Java record:             8 file
Dùng @Getter/@Setter thuần:  11 file
8 file dùng record nằm ở: ai, analytics, customer — trong khi các DTO cùng domain vẫn dùng class:


customer: records=3  classes=7   ← trộn lẫn
ai:       records=2  classes=...
Ví dụ cụ thể (customer):

java

// Class style (CustomerDto.java):
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class CustomerDto { ... }
// Record style (CreateCustomerNoteRequest.java):
public record CreateCustomerNoteRequest(
    @NotBlank String content,
    ...
) {}
// Record style (TimelineEventDTO.java):
@Builder
public record TimelineEventDTO(...) {}
WARNING

Record và @Data class không hoán đổi được — record immutable, không có setter. Khi service cần modify fields thì phải đổi sang class. Nên chọn 1 style per domain trước khi mix gây nhầm lẫn.

3. Kiểu ID Entity: Long vs UUID vs String

Long id:    139 entities (chiếm đại đa số)
UUID id:     21 entities
String id:   17 entities
Long ID (ví dụ): Address, FacebookUser, RefreshToken, AppSubscription, AppGuard, Tenant, ...

UUID ID (ví dụ): PennyBot, BotRule, ResponseTemplate, AnalyticsEvent, FacebookConnection, FileMetadata, ...

String ID: chủ yếu ở các entity dùng external ID (Facebook user ID, v.v.)

CAUTION

Không có BaseEntity chung → 3 vấn đề:

54/89 entity khai báo lại createdAt/updatedAt thủ công — không đồng bộ kiểu (LocalDateTime vs Instant vs ZonedDateTime)
@EnableJpaAuditing chỉ có ở PaymentConfig — 86 entity còn lại không được audit tự động
Chỉ 3 file dùng @CreatedDate/@EntityListeners(AuditingEntityListener) — các entity khác phải tự quản lý timestamp
Việc cần làm: Tạo BaseEntity<ID> với createdAt, updatedAt, @EntityListeners, và @EnableJpaAuditing ở config chính.

4. Response Wrapper: ApiResponse<T> vs bare ResponseEntity
java

// Cách 1: Có wrapper (9 file dùng ResponseEntity<ApiResponse<T>>)
return ResponseEntity.ok(ApiResponse.success(data));
// Cách 2: Bare (phổ biến hơn)
return ResponseEntity.ok(data);
return new ResponseEntity<>(errorResponse, HttpStatus.BAD_REQUEST);
return ResponseEntity.ok(Map.of("key", value));  // ← anti-pattern
Phân bố per domain:

Domain	ApiResponse	Bare ResponseEntity
tenant	5	14
message	3	9
penny	1	11
ai, analytics, customer, payment, routing, training	0	2–9
Vấn đề bổ sung phát hiện:

ResponseEntity<Map<String, Object>> xuất hiện 3+ lần — không type-safe, không contract rõ ràng
ResponseEntity<Object> xuất hiện (simulate payment) — nên dùng sealed type
Swagger annotation @io.swagger.v3.oas.annotations.responses.ApiResponse và custom com.chatbot.*.ApiResponse đang trùng tên → 10 file import Swagger @ApiResponses cần chú ý
5. Mapper: Thủ công vs MapStruct
Không có MapStruct (@Mapper annotation: 0 file). Toàn bộ mapping là thủ công:

File	Style
AddressMapper	@Component, instance method
TenantMapper	static method (no Spring bean)
TenantProfessionalMapper	instance method (@Component?)
ConversationMapper	@Component, Spring bean
MessageMapper	Spring bean
ErrorCodeMapper	static utility
4 pattern khác nhau trong 6 file Mapper:

static method → không injectable, không mockable trong test
@Component instance → OK nhưng verbose
Không có class, mapping inline trong Service → khó test
Mapping trong Controller → vi phạm separation of concerns
6. JPA Auditing
java

// Hiện tại (54 entity tự khai báo):
@Column(name = "created_at")
private LocalDateTime createdAt;
// Chỉ 3 entity dùng:
@CreatedDate
@EntityListeners(AuditingEntityListener.class)
private LocalDateTime createdAt;
// @EnableJpaAuditing chỉ ở PaymentConfig — không phải config chính
Hậu quả: timestamp trong các entity khác không tự cập nhật trừ khi service tự gán.

7. Validation
Domain	Có @Valid trong controller
training	❌ 0 file
customer	⚠️ 1 file
ai, analytics	⚠️ 2 file
message, routing	✅ 4–5 file
102 annotation @NotNull/@NotBlank trong DTO nhưng không được enforce do thiếu @Valid ở controller → validation trang trí.

Danh sách việc cần làm (theo ưu tiên)
🔴 Cao (ảnh hưởng runtime)
Thêm @EnableJpaAuditing vào HubDatabaseConfig hoặc config chính; chuyển 54+ entity sang dùng @CreatedDate/@LastModifiedDate
Tạo BaseEntity abstract với id, createdAt, updatedAt cho 2 nhóm ID: BaseEntityLong và BaseEntityUUID
🟠 Trung bình (ảnh hưởng maintainability)
Chọn 1 style response wrapper — đề xuất giữ ApiResponse<T> và áp dụng toàn bộ; bỏ ResponseEntity<Map<String,Object>>
Chuẩn hóa Mapper — chuyển static Mapper thành @Component, tách mapping ra khỏi Controller/Service
Thêm @Valid cho controller training và customer còn thiếu
Thống nhất tên: chọn *Dto (camelCase) hay *DTO (all-caps), migrate dần
🟡 Thấp (cleanup)
Thống nhất cấu trúc DTO per domain: hoặc dùng record cho request-only (immutable), class @Data cho response (mutable/builder); không trộn trong cùng domain
Giải quyết tên trùng ApiResponse vs Swagger @ApiResponse bằng alias import
Đề xuất chuẩn áp dụng thống nhất
java

// Entity
@Entity @Table(name = "...")
@EntityListeners(AuditingEntityListener.class)
public class Foo extends BaseEntityLong { ... }
// Request DTO (immutable input)
public record FooRequest(
    @NotBlank String name,
    @NotNull Long tenantId
) {}
// Response DTO (cần builder/null-safe)
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class FooDto {
    private Long id;
    private String name;
    // ...
}
// Controller
@PostMapping
public ResponseEntity<ApiResponse<FooDto>> create(
    @Valid @RequestBody FooRequest request) {
    return ResponseEntity.ok(ApiResponse.success(service.create(request)));
}
// Mapper
@Component
public class FooMapper {
    public FooDto toDto(Foo entity) { ... }
    public Foo toEntity(FooRequest req, Long tenantId) { ... }
}