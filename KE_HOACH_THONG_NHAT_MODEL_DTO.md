# Kế hoạch thống nhất Model và DTO

**Cập nhật:** 19/12/2026
**Phạm vi:** Backend Java Spring Boot (`backend/src/main/java/com/chatbot/**`) và các API contract liên quan.
**Mục tiêu:** Phân định rõ model lưu trữ, request/response API và payload tích hợp; thống nhất cách đặt tên, mapping, validation và tenant isolation mà không làm vỡ API hoặc schema hiện tại.

---

## 1. Nguyên tắc

1. **Entity là model persistence, không phải API contract.** Không nhận entity trực tiếp từ request và không trả entity trực tiếp ra API.
2. **Không đổi contract chỉ để đồng bộ tên class.** JSON field, kiểu dữ liệu, enum, nullability, định dạng ngày giờ và status code hiện hành phải được giữ nguyên, trừ khi có quyết định versioning riêng.
3. **Chuẩn hóa theo module, không big-bang.** Mỗi đợt giới hạn trong một domain và các call site phụ thuộc trực tiếp.
4. **Tenant isolation và quyền mutation là tiêu chí bắt buộc.** Việc chuyển DTO không được bỏ `tenantId` scope, permission check hoặc allowlist field được cập nhật.
5. **Không tự động ép mọi entity vào cùng một base class.** Base class chỉ dùng khi audit fields, tenant ownership và schema thực tế tương thích.
6. **Build pass chưa đủ chứng minh contract không đổi.** Cần test serialization/API và kiểm tra các consumer như frontend, WebSocket, gRPC, webhook.

---

## 2. Thuật ngữ và cấu trúc chuẩn

```text
core/<module>/
├── model/       # JPA entity/domain model
├── dto/         # API request/response
├── mapper/      # Chuyển đổi giữa model và API DTO
├── repository/
├── service/
└── controller/

spokes/<integration>/
├── payload/     # Payload của provider/webhook nếu cần tách riêng
└── ...          # Giữ cấu trúc hiện tại nếu đổi package gây rủi ro
```

### 2.1 Model

- JPA entity đặt trong `model/`; tên thể hiện domain, không thêm hậu tố `Entity` nếu module đã dùng quy ước hiện tại.
- Entity chỉ chứa trạng thái persistence/domain. Không dùng entity làm request/response.
- Dùng `BaseTenantEntity` cho dữ liệu thuộc tenant và cần tenant scoping; dùng base audit phù hợp khi lifecycle/schema tương ứng.
- Entity có semantics đặc biệt (append-only event, token có expiry riêng, timestamp `Instant`, bảng legacy) được giữ nguyên cho tới khi có migration và lý do cụ thể.
- Thay đổi mapping/cột/schema phải có migration tương ứng; không dựa vào `ddl-auto` để âm thầm đổi production schema.

### 2.2 API DTO

- `*Request`: dữ liệu đầu vào của endpoint.
- `*Response`: dữ liệu trả về cho API.
- Ưu tiên Java record cho DTO bất biến khi tương thích với validation, Jackson và cách dùng hiện tại; không chuyển đổi máy móc các class đang ổn định.
- Request khai báo validation Jakarta phù hợp (`@NotNull`, `@NotBlank`, `@Size`, ...); controller/service vẫn kiểm tra quyền và quy tắc domain.
- Response chỉ chứa field cần cho client; không trả password/hash, token bí mật, internal config hoặc entity relationship ngoài ý muốn.
- DTO không chứa JPA annotation và không được dùng làm nơi lưu business logic.

### 2.3 Payload và DTO nội bộ

- Payload từ provider, webhook, gRPC hoặc message broker là contract tích hợp; đặt trong package `payload/` khi có thể phân biệt rõ với API DTO.
- Các class `*Dto` nội bộ chỉ được giữ khi có ranh giới dữ liệu thực sự (ví dụ kết quả service hoặc provider response). Đặt trong package nội bộ phù hợp, không dùng chung như API model.
- Không đổi tên payload bên ngoài chỉ để tuân theo naming nếu việc đó làm tăng rủi ro hoặc không đem lại lợi ích; ưu tiên xử lý riêng khi có thay đổi tích hợp.

### 2.4 Mapping

- Quy ước đích: mapper tường minh theo module, ví dụ `CustomerMapper`, `ConversationMapper`; controller không tự map entity bằng `Map` hoặc copy field tùy tiện.
- Mapper đơn giản có thể viết thủ công; mapper phức tạp được dùng thư viện hiện có nếu thực sự giảm boilerplate và có test.
- Không trộn mapping logic mới vào controller. Không tạo mapper chỉ để bọc một phép gán tầm thường nếu không tăng tính nhất quán.
- Mapping request → entity phải dùng allowlist field; không bind request trực tiếp vào entity để tránh mass assignment.
- Mapping response phải được test với field nhạy cảm, giá trị null, enum và timestamp quan trọng.

---

## 3. Hiện trạng và trạng thái

- Backend có các convention song song: `Request/Response`, `DTO/Dto`, mapper riêng và mapping trong service/record.
- Một số DTO cũ đã được xóa hoặc thay thế trong worktree hiện tại; thay đổi đang trải trên nhiều module nên cần hoàn tất theo từng nhóm, không tiếp tục xóa hàng loạt trước khi đối chiếu call site và contract.
- Nhiều entity đã dùng base class, nhưng không nên ép các entity có lifecycle/schema khác nhau kế thừa cùng base.
- **Kiểm tra gần nhất ngày 18/12/2026:** `./gradlew build` thành công sau final consistency audit. `git diff --check` toàn worktree pass. Đây là bằng chứng compile/build tại thời điểm kiểm tra, không thay thế kiểm thử runtime/API contract cho các module đang chuẩn hóa.

### Tiến độ triển khai kế hoạch — 17/12/2026

- **Identity — request/response:** khôi phục Jakarta Validation trên `LoginRequest`/`RegisterRequest`, bổ sung validation cho đổi mật khẩu/đổi role/refresh token và bật `@Valid` cho endpoint tương ứng. Xóa `TokenRefreshRequest` trùng với `RefreshTokenRequest` sau khi xác nhận không có reference trong source. Tách mapping User → `AuthUserResponse` sang `AuthUserMapper`; response chỉ xuất id/email/systemRole, giữ các wrapper token hiện có.
- **Customer — request/response:** yêu cầu tên khi tạo profile (phù hợp với cột bắt buộc của entity) và từ chối `responseTimeSeconds` âm. Tách mapping profile/feedback/timeline sang `CustomerProfileMapper`, `FeedbackMapper` và `CustomerTimelineMapper`; giữ nguyên response fields, enum/null semantics, `readAt` → `reviewedAt`, message truncation, timeline sorting và cap.
- **Message — request/response contract:** `MessageSendRequest` kiểm tra conversation ID dương, sender/content không rỗng; endpoint gửi message kích hoạt `@Valid`. Giữ JSON property legacy `mine` cho component Java `isMine`; map `conversationId`/`isRead` từ entity, không đưa `tenantId` vào response. Khôi phục định dạng UTC legacy cho timestamp `ConversationResponse`; map trực tiếp `lastMessageId`. Thêm batch enrichment cho mọi endpoint trả conversation: tải last message theo tenant và đếm unread incoming (`sender=user`, `isRead=false`), không N+1; từ chối mismatch tenant, không trả `tenantId`.
- **Agent — response mapping:** tách mapping `Agent` → `AgentResponse` khỏi DTO sang `AgentMapper`, cập nhật service/controller và giữ nguyên toàn bộ field cùng định dạng timestamp JSON. Test mapper/serialization và full backend build pass.
- **Takeover — response mapping:** chuyển mapping `Conversation` → `TakeoverStatusResponse`/`ActiveTakeoverResponse` từ controller sang `TakeoverResponseMapper`; giữ nguyên status/default/null behavior, `agentAssignedId` kiểu number-or-empty-string và biểu diễn `takenAt`. Mapper tests và full backend build pass.
- **WebChat — response mapping:** chuyển mapping widget/message từ static factory trên DTO sang `WebChatMapper`; cập nhật admin controller và service, giữ nguyên fields, public key contract, null behavior và timestamp JSON. Test mapper/serialization pass; widget response không expose `tenantId` hoặc `ownerId`.
- **License — response DTO cleanup:** xác nhận mapper thực tế là `LicenseMapper`, xóa hai static factory chết trên `LicenseResponse` và `DeviceBindingResponse` chỉ tạo object toàn `null`, đồng thời thêm test mapper cho license/device binding, detached collections và timestamp `Instant`. Full backend build pass.
- **Merchant Payment — response DTO cleanup:** xác nhận `MerchantMapper` là mapper hoạt động, xóa các static factory chết trên `MerchantApiKeyResponse`, `MerchantPaymentResponse` và `MerchantPaymentSessionResponse` vì không có call site và chỉ tạo object toàn `null`. Thêm test cho secret-once, session fields, enum status và null behavior; full backend build pass.
- **Payment — remaining response DTO cleanup:** xóa các static factory chết trên `InvoiceResponse`, `DepositResponse`, `PackageResponse`, `DiscountResponse` và `WebhookResponse`; các factory này không có call site và không ánh xạ entity. Các mapper hoạt động tương ứng đã được test cho invoice/package/discount/webhook/status, đồng thời giữ legacy bank defaults của Deposit; full backend build pass.
- **Facebook cross-spoke payload:** tách `FacebookConnectionPayload` khỏi entity với `FacebookConnectionMapper`; cập nhật `FacebookConnectionQueryService` và giữ nguyên toàn bộ field cross-spoke, gồm tenant, page token, booleans và timestamps. Không thay external payload shape; test mapper và full backend build pass.
- **Conversation statistics — response mapping:** tách mapping statistics/chart/activity khỏi `ConversationStatisticsService` sang `ConversationStatisticsMapper`; giữ nguyên công thức, label chart, fallback rỗng và activity status. Thêm test mapper/service; full backend build pass.
- **Agent conversation statistics — response mapping:** tách nested daily point và `AgentConversationStatsResponse` khỏi `AgentConversationStatsService` sang `AgentConversationStatsMapper`; giữ nguyên KPI, tenant-scoped lookup, period, current load và leaderboard data shape. Test mapper và full backend build pass.
- **Training — aggregate response mapping:** đưa `TrainingDashboardStats` và `AgentTrainingSummary` vào `TrainingMapper`; `TrainingService` chỉ điều phối repository và domain calculation, không build aggregate DTO trực tiếp. Mapper test và full backend build pass.
- **AI — response contract coverage:** xác nhận `AiMapper` đã tách mapping `AiSuggestion`/`ConversationSentiment` sang response DTO; thêm test cho enum, timestamps, field mapping và null behavior. Không thay response DTO hoặc mapper implementation; full backend build pass.
- **Tenant — mapper contract:** bổ sung null guard cho `TenantMapper`/`TenantDetailMapper` và test tenant/profile/detail/address, API key/webhook/delivery. Giữ response fields và Instant conversion; xác nhận hash/secret không nằm trong response. Full backend build pass.
- **Analytics — mapper contract:** thêm test cho `AnalyticsSummaryMapper`, `FunnelStageMapper` và `ReportMapper`, bao phủ enum, metrics JSON, timestamps, field mapping và null behavior. Không thay implementation; request validation và full backend build pass.
- **Routing — response contract coverage:** thêm test cho `RoutingRuleMapper`, `EscalationTierMapper` và `SLAConfigurationMapper`, bao phủ rule enum, JSON conditions/action, booleans, timestamps, tenantId và null behavior. Request validation/default Boolean và full backend build pass.
- **Routing rule validation:** thêm MVC test xác nhận request create thiếu name/type/priority/target bị trả 400 trước service; standalone test cấu hình Bean Validation tường minh.
- **Escalation rule validation:** thêm MVC test xác nhận request create thiếu name/trigger/action/priority bị trả 400 trước service.
- **Membership:** bổ sung `@NotNull` cho role/status mutation; xóa `UpdateRoleRequest` trùng không có reference, giữ `UpdateMemberRoleRequest` đang được API dùng. Tách mapping member, join request và invitation sang `MembershipMapper`, giữ nguyên các response fields, fallback thời gian và hành vi khi user/profile bị thiếu.
- **Membership — pending mapping:** chuyển `TenantJoinRequest` → `TenantPendingResponse` khỏi `TenantSelfService` sang `MembershipMapper`; giữ tenant key/name/status/visibility/logo và requested timestamp. Bulk invitation vẫn là operation-result DTO, không map entity. Test mapper và full backend build pass.
- **Identity — auth response contract:** bổ sung test cho `AuthUserResponse`, `UserResponse` và `TokenRefreshResponse`, bảo vệ 3 public user fields, password không lộ, refresh wrapper và default `Bearer`. Auth service login/register/change-password/change-role/refresh tests và full backend build pass.
- **Penny — response contract:** thêm test cho Escalation Ticket, Knowledge Article, Knowledge Document và payload success/failure của LLM/Middleware. Giữ tenant/bot IDs, status, timestamp conversion, metadata và không expose embedding vector. Full backend build pass.
- **Penny BotRule request validation:** thêm MVC test cho create/update để xác nhận `@Valid` chặn field required/range sai trước khi gọi permission validator, repository hoặc manager.
- **App Registry/Subscription — contract hardening:** bổ sung null guard cho `AppSubscriptionMapper`; giữ redaction config mã hóa, timestamp nested và linked app contract. App Guard không có public response DTO trong phạm vi hiện tại nên giữ entity là internal/service model, không tạo DTO thừa. Mapper tests và full backend build pass.
- **Customer — legacy response mapping:** tách `FacebookUser` → `CustomerResponse` và `CustomerStatsResponse` khỏi `CustomerService` sang `CustomerLegacyMapper`; giữ fallback tên PSID, status `COMPLETED/PENDING`, timestamp fallback và counts. Mapper/service tests và full backend build pass.
- **Shared Address — mapper contract:** thêm null guard cho response summary, test request→entity, country default, owner fields và full-address composition. Giữ legacy full-address contract không thêm country nếu đã không có trong phần address. Full backend build pass.
- **Runtime Config — response mapping:** tách `RuntimeConfig` → `ConfigResponse` khỏi service sang `RuntimeConfigMapper`; giữ redaction `***ENCRYPTED***`, tenant/user scope, enum names, readonly flag và timestamps. Mapper test và full backend build pass.
- **Environment Config — response mapping:** thêm `EnvironmentConfigResponse` và `EnvironmentConfigMapper`, đổi get/create/update public methods sang DTO thay vì trả entity. Giữ redaction encrypted, environment/key/active/tenant/timestamps; cache/internal logic vẫn dùng entity. Mapper tests và full backend build pass.
- **Tenant Audit / Notifications:** xác nhận `TenantAuditLogMapper` đang tách audit response, có test service/controller/pagination/filter/page-size và thêm mapper contract timestamp. Notification ack-all dùng `AcknowledgeAllNotificationsRequest` cho `notificationIds`, giữ success/count 0 khi danh sách thiếu hoặc rỗng; Map operation result/Redis state vẫn không tách DTO entity thừa.
- **Tenant Profile/Professional:** tách mapping `TenantProfile` sang `TenantProfileMapper`, loại private map khỏi `TenantProfileService`; giữ Professional mapper/request→entity và response/Instant contract. Thêm test profile/professional fields và null behavior; full backend build pass.
- **Customer mapper null hardening:** bổ sung null guard cho `CustomerProfileMapper`, `FeedbackMapper` và toàn bộ method của `CustomerTimelineMapper`; test null entity contract pass. Final controller audit không tìm thấy public `ApiResponse`/`ResponseEntity` trả trực tiếp entity persistence trong package `core`.
- **Final Package audit:** xác nhận Package/Discount controllers đều map entity qua `PackageMapper`/`DiscountMapper`; `PackageUpgradeAudit` chỉ được trả bởi internal upgrade service, không có controller public hiện tại. Không tạo DTO thừa cho audit; full backend build pass.
- **Final whitespace cleanup:** dọn trailing whitespace trong `LicenseController` ở các dòng response/expiration/log; không đổi logic hoặc contract. `git diff --check` toàn worktree pass và full backend build pass.
- **Facebook public response secret masking:** tách `FacebookConnectionResponse` mapping sang `FacebookConnectionResponseMapper` và thay raw `pageAccessToken` bằng `"***MASKED***"` trong public/dashboard response; giữ null behavior và field shape. Raw token vẫn chỉ giữ ở entity/cross-spoke internal payload. Test public/cross-spoke và full backend build pass.
- **Facebook token health response masking:** endpoint kiểm tra valid token không còn trả raw token hoặc prefix trong các field `token`/`tokenPreview`; giữ nguyên response keys và `tokenLength`, dùng chung mask `***MASKED***` với Facebook connection response. MVC test xác nhận response không chứa secret.
- **Facebook auto-connect credential logging:** không stringify request có `userAccessToken` vào log; chỉ ghi `botId`. Test xác nhận token không xuất hiện trong log event.
- **Facebook auto-connect mutation authorization:** áp dụng quyền tenant owner/editor cho cả hai route auto-connect trước khi xử lý token hoặc connection; test xác nhận user không đủ quyền bị từ chối trước service side effect.
- **Facebook auto-connect frontend contract:** trang Connections chỉ hiển thị nút auto-connect cho tenant OWNER/EDITOR, khớp permission backend; `npm run build` frontend pass sau thay đổi (cảnh báo Browserslist/deprecation và bundle-size hiện hữu).
- **Facebook webhook verification logging:** bỏ `hub.verify_token` khỏi log controller/service; test gọi flow xác thực thực tế và xác nhận token không xuất hiện trong log event.
- **Facebook API token failure logging:** các lỗi trong `FacebookApiService` không log exception message/stack hay raw response; chỉ ghi operation, HTTP status hoặc exception type. Test tạo lỗi request URL chứa `fb_exchange_token` và `client_secret`, xác nhận credentials không có trong log.
- **Facebook Graph API failure logging:** `FacebookApiGraphService` không ghi response body, exception message/stack hoặc raw response map cho request mang access token; chỉ giữ operation, page ID và HTTP status. Test xác nhận response body echo token không làm lộ token qua log.
- **Facebook token refresh failure logging:** `FacebookTokenRefreshService` thay exception text/stack từ URL token exchange bằng operation, page ID và HTTP status/exception type; test đi qua refresh/token-exchange failure và xác nhận page/user/app credentials không được log.
- **Facebook connection failure logging:** auto-connect batch và long-lived connection controller không ghi exception message có thể chứa credential; test batch failure xác nhận token trong exception không xuất hiện trong log.
- **Facebook connection service token exchange:** khi đổi token thất bại, service không còn log/rethrow message hoặc cause có thể chứa credential; response lỗi bên ngoài giữ thông điệp tổng quát. Test service xác nhận token không có trong log hoặc exception message.
- **Facebook connection health-check logging:** health check không ghi response body/exception có thể echo page token trong URL; log giữ page/connection ID cùng HTTP status hoặc exception type. Test mô phỏng Facebook trả body chứa token và xác nhận không bị log.
- **Facebook user lookup error logging:** lỗi khi lấy user info chỉ log page/PSID và HTTP status/exception type, không ghi response body có thể echo page token. `FacebookErrorHandler` cũng chỉ log/build token error từ page ID và error code/subcode, không dùng provider message; bổ sung test cho cả hai contract.
- **Facebook token health failure logging:** `FacebookTokenManager` và `TokenHealthController` không ghi throwable/cause khi refresh/status lỗi; giữ page ID và exception type, response API vẫn trả thông điệp chung. Test xác nhận token trong cause không xuất hiện ở logs/response.
- **Facebook webhook payload error logging:** controller không ghi exception message/stack có thể chứa user message khi payload xử lý thất bại; log chỉ ghi loại exception và response body vẫn là lỗi chung. Test xác nhận private message không xuất hiện trong log.
- **Facebook Kafka deserialization logging:** consumer không ghi JSON/exception text khi event deserialize lỗi, chỉ ghi exception type; test malformed payload chứa user message xác nhận không log nội dung và không xử lý event.
- **Spokes controller boundary audit (18/12/2026):** Facebook user/connection và Minio category/file endpoints trả response DTO hoặc payload tương thích đã map, không trả persistence entity; binary file routes trả `byte[]`. Facebook connection response che page token, endpoint list-format không đưa token vào map; auto-connect response không chứa token. Rà logger ở core/spokes controllers không thấy nơi nào khác ghi nguyên request có credential.
- **Minio spokes — response mapping:** tách Minio Category và FileMetadata private entity→DTO converters sang `CategoryMapper`/`FileMetadataMapper`; giữ tenant/category/timestamp/tags/file fields và null category fallback. Mapper tests và full backend build pass.
- **External payload / location contract:** thêm test cho Facebook `WebhookEventDto` JSON property `object`, `AutoConnectResponse` lists/errors và Province/District/Ward fields. Không đổi external payload shape; full backend build pass.
- **Final consistency audit:** rà static factory/response names và public controller signatures; không còn public `ApiResponse`/`ResponseEntity` trả trực tiếp entity persistence trong package `core`. Các static factory còn lại thuộc `ApiResponse`, `ErrorResponse`, `LlmResponse`/`MiddlewareResponse` hoặc nested payload/integration payload, không phải entity-to-API mapper chết. DTO legacy đã xóa không còn reference ngoài test. `AppConfigurationDto` là nested record hợp lệ trong `AppResponse`, không phải DTO trùng tên legacy. Full backend build và `git diff --check` pass.
- **Final service/API boundary audit:** các service còn trả entity (ví dụ Merchant payment session, Penny API key, Training/Package entities) chủ yếu phục vụ internal mutation/query hoặc controller map ngay sang DTO. Không phát hiện public controller signature còn entity persistence; các API nhạy cảm cần kiểm tra consumer/runtime bổ sung, đặc biệt Facebook page token đã được mask ở public response.
- **Tenant gRPC error contract:** loại bỏ response thành công giả khi mapping tenant lỗi; `getTenant` phân biệt `NOT_FOUND` với lỗi nội bộ, và các RPC get/update/delete/activate/suspend trả `NOT_FOUND` nhất quán khi tenant không tồn tại. Thêm test cho response fields, UTC timestamps, lỗi mapping và status của các RPC này; focused tests và full backend build pass. Chưa thay thế runtime smoke test cho toàn bộ gRPC consumers.
- **Tenant create request validation/defaults:** khôi phục `@NotBlank` cho tên tenant; request không truyền visibility map về `PUBLIC` trong mapper và gRPC, còn visibility enum sai hoặc tên rỗng trả `INVALID_ARGUMENT`. Thêm test validation, default và gRPC error contract.
- **Tenant API key request DTO:** chuyển create request khỏi nested record trong controller sang `tenant.dto`; giữ JSON fields, để role/expiry tùy chọn như trước, yêu cầu name không rỗng và tối đa 255 ký tự theo schema. Controller bật `@Valid`; MVC test xác nhận name rỗng/quá dài bị từ chối trước khi gọi service.
- **Knowledge Base bulk import validation:** bật validation ở tham số request body đồng thời cascade tới từng `KnowledgeArticleRequest`; MVC test xác nhận item thiếu title/content bị trả 400 trước persistence.
- **User profile request/persistence limits:** `UserRequest` giữ mọi field tùy chọn nhưng giới hạn độ dài theo `user_profiles`; bật `@Valid` cho current/legacy full-profile endpoints. Đồng bộ `UserProfile` với schema Flyway (`fullname`, `phone_number` 50, `languages` 255) và `User` với `users` (`system_role` 50, `totp_secret` 64, `balance NOT NULL`); MVC test xác nhận null/biên hợp lệ và từ chối phone quá dài trước service.
- **Membership persistence mapping:** đồng bộ độ dài enum `role/status` về 50 ký tự theo migration tenant; loại bỏ unique constraint dư thừa `(tenant_id,user_id,status)` khi schema đã áp dụng unique mạnh hơn `(tenant_id,user_id)`.
- **Tenant persistence mapping:** override timestamp kế thừa sang đúng cột `createdat/updatedat` của bảng `tenants`; đồng bộ chiều dài `status/visibility` (50) và `current_package_id` (100) theo Flyway.
- **Tenant field limits:** đồng bộ deletion status (20), profile primary color (50) và professional text/hourly-rate columns với kiểu/độ dài schema.
- **Tenant profile request validation:** thêm `@Size` theo giới hạn `tenant_profiles`, giữ field nullable cho partial update và bật `@Valid` cho hai JSON endpoints cùng multipart request part; MVC test xác nhận color quá dài bị chặn trước service.
- **Tenant professional profile request validation:** áp dụng `@Size` cho các cột có giới hạn trong bảng profile mới; giữ các field optional và dựa trên `@Valid` hiện có. MVC test xác nhận company dài hơn 200 ký tự bị chặn trước service.
- **Tenant webhook request/defaults:** yêu cầu URL không rỗng, giới hạn URL/secret theo schema, giữ `isActive=false` khi client gửi và default active chỉ khi field bị bỏ. Update giữ `secret/events/isActive` hiện tại nếu request không gửi field; `*` vẫn là cú pháp tường minh để subscribe mọi event. Có MVC/service tests.
- **Tenant deletion processing isolation:** controller truyền tenant ID vào processing service và truy vấn theo `id + tenantId`; scheduled system job vẫn dùng entry point toàn cục riêng. Test xác nhận tenant mismatch không kích hoạt xóa/anonymize.
- **Tenant deletion request input:** thay map body bằng `CreateDataDeletionRequest`, giữ JSON field `reason` và default chuỗi rỗng khi field thiếu/null; thêm test controller mapping.
- **Tenant ownership transfer input:** thay map body bằng `TransferOwnershipRequest`, bắt buộc `newOwnerId` dương; giữ nguyên field JSON và từ chối null/ID không dương trước service.
- **Tenant inter-hub validation input:** thay hai map body bằng `ValidateTokenRequest` và `ValidateUserRequest`, giữ nguyên JSON keys `token`/`userId`, yêu cầu nội dung không rỗng và test giữ nguyên response contract.
- **Identity inter-hub tenant-key input:** thay map body của validate/check-exists bằng `TenantKeyRequest`, giữ nguyên JSON key `tenantKey`, yêu cầu key không rỗng và test giữ nguyên response contract.
- **Identity inter-hub create-tenant input:** thay map body bằng `CreateTenantInterHubRequest`; chỉ `name` bắt buộc, giữ nguyên các field khác ở dạng tùy chọn. Khi tạo protobuf request, field tùy chọn null được ánh xạ sang chuỗi rỗng đúng với protobuf defaults; có test validation và service mapping.
- **Protobuf HTTP serialization:** đăng ký Jackson serializer dùng Protobuf `JsonFormat` để các protobuf response serialize đúng chuẩn protobuf JSON, bao gồm payload lồng trong `ApiResponse`/map; thêm test nested response contract.
- **User status request:** thay map body bằng `UpdateUserStatusRequest`, giữ JSON key `isActive`, giá trị `false` được chuyển chính xác; giữ hành vi legacy no-op khi field null/thiếu do chưa xác nhận consumer cho phép siết validation.
- **2FA request:** thay map body enable/disable bằng `TwoFactorCodeRequest`, giữ JSON key `code` và kiểm tra rỗng cùng `ApiResponse.error("code is required")` như trước; frontend call site xác nhận cùng payload.
- **Auth logout-by-token input:** thay map body bằng `LogoutByTokenRequest`, giữ JSON key `token`, chặn token thiếu/rỗng trước service để tránh revoke no-op nhưng trả success; test invalid/valid body và response.
- **Takeover assignment input:** thay map body bằng `AssignConversationRequest`, giữ key `agentId`; null/thiếu vẫn biểu thị release, ID dương được chấp nhận và ID không dương bị chặn trước repository.
- **Agent status request:** thay map body bằng `UpdateAgentStatusRequest`, giữ JSON string key `status`, bắt buộc giá trị không rỗng và từ chối null/blank trước kiểm tra quyền hoặc service.
- **Invoice status request:** thay map body bằng `UpdateInvoiceStatusRequest`, giữ `status` dạng chuỗi và giữ enum parsing/error behavior trong controller; test JSON field, status mapping và 400 khi thiếu status.
- **Discount validation POST input:** thay map body bằng `DiscountValidationRequest` với kiểu cụ thể cho `userId`/`amount`; giữ cùng JSON keys và defaults `userId=0`, `amount=0` khi thiếu.
- **Payment simulation input:** thay map body ở cả internal/public simulate endpoints bằng `PaymentSimulationRequest`, giữ JSON keys `referenceCode`/`amount` (amount hiện vẫn không tham gia xử lý); test cả hai routes và lỗi 400 nếu thiếu reference code.
- **Payment cancellation/refund input:** thay map body bằng `PaymentReasonRequest`; giữ key `reason`, fallback chỉ khi field vắng mặt và truyền `null` tường minh như contract trước.
- **Payment bank-info update:** giữ `Map<String,String>` có chủ đích vì endpoint merge partial key/value tùy ý vào bank-info store; ép sang record cố định sẽ làm mất key/partial-update semantics. Chuẩn hóa lại nếu contract được giới hạn rõ ràng.
- **Penny escalation ticket input:** thay map assign/resolve bằng `AssignEscalationTicketRequest` và `ResolveEscalationTicketRequest`; giữ key `agentId`/`notes`, blank agent trả 400 và notes optional được giữ nguyên.
- **Penny bot create/auto/chat/API-key input:** thay map bằng `CreatePennyBotRequest`, `AutoCreatePennyBotRequest`, `PennyBotChatRequest` và `CreatePennyBotApiKeyRequest`; giữ keys đang được đọc, mặc định chỉ áp dụng khi create fields vắng mặt, body API-key vẫn optional, chat tiếp tục chấp nhận middleware payload có field mở rộng.
- **Penny bot partial update:** dùng `UpdatePennyBotRequest` ở controller với presence flags; manager vẫn nhận map để giữ field-presence semantics, gồm field null/boolean false.
- **Penny bot dynamic import:** full config import dùng DTO cho envelope nhưng giữ map/list động ở nested config/rules/templates.
- **Penny custom logic toggle:** thay map bằng `ToggleCustomLogicRequest`, giữ key `enabled` dạng nullable boolean để `false` vẫn hợp lệ còn thiếu/null tiếp tục trả lỗi `enabled field is required`.
- **Response template create/update:** thay request map bằng `CreateResponseTemplateRequest` và `UpdateResponseTemplateRequest`; giữ defaults `templateType=TEXT`/`language=vi` khi create field vắng mặt, nullable semantics khi update, cùng cấu trúc `variables`/`quickReplies`. Payload biến cho preview/process vẫn là map động theo mục đích.
- **Custom logic diff input:** thay map ngoài bằng `DiffCustomLogicRequest` với `version1`/`version2` là map để giữ cấu trúc export động; khi thiếu version, giữ nguyên lỗi 400 do controller trả.
- **Custom logic import input:** thay map envelope của validate/import bằng `ImportCustomLogicRequest`; nested rules/templates giữ map động, đồng thời presence flags giữ semantics khi field bị thiếu so với explicit null.
- **Tenant professional profile split:** chuyển entity/API service sang bảng `tenant_professional_profiles` riêng; giữ `tenant_professionals` hiện hữu cho provider registrations, migration V2 tạo profile theo tenant và backfill field profile mới nhất không-null mà không xóa dữ liệu cũ.
- **Identity/User gRPC input contract:** user ID sai định dạng trong các RPC Identity và User đọc dữ liệu trả `INVALID_ARGUMENT` thay vì `INTERNAL`; giữ nguyên `UserServiceGrpcImpl.validateUser` trả `valid=false` cho ID sai định dạng như contract hiện tại. Thêm test focused cho status, không gọi repository khi input không hợp lệ và giữ response validation hiện hữu.
- **Message gRPC contract:** giữ nguyên `INVALID_ARGUMENT`/`NOT_FOUND` từ validator thay vì bọc thành `INTERNAL`; gọi ID validator cho message/conversation read, update và delete; map `request.message_id` vào entity khi update. Thêm test status, malformed ID và request ID mapping.
- **Notification WebSocket priority:** tạo bản sao khi thêm `priority` vào notification dạng map, tránh mutate input và hỗ trợ immutable map; test giữ nguyên JSON fields, thêm priority và không đổi map ban đầu. Chưa phải runtime smoke test cho tất cả WebSocket consumers.
- **Notification WebSocket tenant payload:** thống nhất payload tenant broadcast giữa local sessions và Redis fan-out bằng cách gửi map có `tenantId` ở cả hai đường; payload không phải map được gói trong `data`. Test so sánh JSON local/Redis, kiểm tra non-map payload và xác nhận Redis listener route/forward payload đúng tenant; giữ nguyên fields của notification map.
- **Routing assignment/transfer input:** thay map assign, manual transfer và reject transfer bằng `AssignConversationRequest`, `TransferConversationRequest` và `RejectTransferRequest`; giữ các ID/`reason`, reason vẫn optional và reject vẫn chấp nhận body vắng mặt.
- **Transfer create validation:** MVC test xác nhận request thiếu conversation/from-agent/to-agent IDs trả 400 trước service.
- **Supervisor session actions:** thay map end-session, whisper và takeover bằng `EndSupervisorSessionRequest`, `SendSupervisorWhisperRequest` và `SupervisorTakeoverRequest`; giữ `content`, các ID, mặc định `TAKEOVER` khi sessionType thiếu, cùng phân biệt rating thiếu với explicit null.
- **Supervisor session validation:** MVC test xác nhận request start thiếu supervisor/conversation/session type bị trả 400 trước service; validator được cấu hình trực tiếp trong standalone MockMvc.
- **Payment webhook test input:** thay map body tùy chọn bằng `TestWebhookRequest`, chỉ đọc key `url`; test DTO và MVC xác nhận frontend gọi route được bằng body vắng mặt.
- **License activation configuration input:** thay map tùy chọn bằng `GenerateActivationTokenRequest`; giữ default lists/limits khi cấu hình hoặc field vắng mặt, và giữ explicit null field như cũ.
- **Remaining intentional request maps:** giữ map cho (1) payment bank-info partial merge, (2) Penny component/runtime configuration với schema phụ thuộc component và `putAll`, (3) routing conversation context có key do điều kiện routing cấu hình, (4) response-template variables có placeholder tùy ý, và (5) rule/custom-logic sample data vì context mở và response echo lại input. Chỉ chuyển các payload này khi contract được giới hạn rõ và có rollout/consumer tương ứng.
- **Request-body Map audit (18/12/2026):** quét các controller trong `backend/src/main/java`; còn đúng 7 tham số `@RequestBody Map` thuộc các nhóm ngoại lệ phía trên (hai endpoint template variables). Không phát hiện request-body map có contract cố định cần chuyển thêm.
- **User — response mapping:** tách summary/profile/full response mapping khỏi `UserService` và `UserController` sang `UserMapper`; `UserProfileResponse.email` map từ profile email, `UserFullResponse` giữ cả profile lồng lẫn các field phẳng legacy, map `userId` theo `User.id` (không nhầm với profile ID), giữ address list behavior và không trả password. Mapper test bao phủ các field contract.
- **Analytics:** khôi phục validation bị mất khi chuyển `CustomReportRequest`, `FunnelStageRequest` và `ReportScheduleRequest` sang record; controller đã bật `@Valid`.
- **Routing:** khôi phục validation của create routing/escalation rules và thêm test cho required fields cùng Boolean defaults.
- **Defaults record:** sửa các compact constructor của License/Discount, config, app subscription/registry và Facebook connection để chỉ áp dụng default khi field thiếu/null, không ghi đè giá trị `false`/`true` do client gửi.
- **App Registry/Subscription — response contract:** tách mapping sang `AppRegistryMapper` và `AppSubscriptionMapper`; giữ timestamp của config lồng nhau, che config mã hóa và giữ field/accessor JSON hiện hành. Phần ghép AppResponse của subscription vẫn thuộc service vì cần tra cứu app và giữ nguyên log khi app không còn tồn tại.
- **Kiểm thử:** test Identity mapper/service/controller contract, Customer profile/feedback/timeline/legacy mapper, service/validation, Message/Conversation serialization, field mapping, batch enrichment/tenant isolation và request contract, Agent, Takeover, WebChat, License, Merchant, Payment, Facebook public/cross-spoke/external payload, Conversation Statistics, Agent Conversation Statistics, Training, AI, Tenant, Analytics, Routing, Membership, Penny, App Registry/Subscription, Shared Address, User, Runtime Config, Environment Config, Tenant Audit, Tenant Profile/Professional, Package/Discount, Minio và Location mapper/serialization, Membership pending/member/invitation/validation, Identity auth/user/token wrapper, Routing request/default, License/Payment và record defaults pass. Full `cd backend && ./gradlew build` pass sau final consistency audit. Còn cảnh báo Gradle deprecation. `git diff --check` toàn worktree pass. Đây là các bước đầu tiên của Giai đoạn 1/2, **không có nghĩa toàn bộ domain đã chuẩn hóa**; các module còn lại vẫn cần kiểm kê và thực hiện theo thứ tự ưu tiên.

---

## 4. Lộ trình thực hiện

### Giai đoạn 0 — Chốt baseline và phạm vi

1. Giữ nguyên các chỉnh sửa hiện có trong worktree; không revert hoặc ghi đè thay đổi chưa commit.
2. Lập danh sách class đã xóa/đổi tên/đổi field theo module; xác nhận mọi reference trong `src/main`, `src/test`, cấu hình serialization, frontend API client và các integration boundary.
3. Ghi lại các API/WebSocket/gRPC contract có liên quan trước khi tiếp tục thay đổi.
4. Lấy build hiện tại làm baseline; khi bắt đầu đợt sửa mới, chạy test liên quan trước để phân biệt lỗi có sẵn với lỗi phát sinh.

**Hoàn tất khi:** phạm vi mỗi đợt refactor được giới hạn, các contract bị ảnh hưởng đã xác định và có cách kiểm tra tương ứng.

### Giai đoạn 1 — Hoàn tất thay đổi đang thực hiện

1. Hoàn tất thay thế các DTO cũ đã được migration trong worktree; không xóa thêm class chỉ dựa trên tên hoặc tìm kiếm hẹp.
2. Với từng class bị xóa, kiểm tra toàn bộ `src/`, test, reflection/Jackson usage, mapper, dependency injection và frontend/API references.
3. Xác nhận Request/Response mới giữ đúng field, validation, JSON name, nullability, date format và quyền truy cập của endpoint cũ.
4. Bổ sung hoặc cập nhật test cho các trường hợp conversion/contract bị ảnh hưởng.

**Hoàn tất khi:** backend build và test liên quan pass; không còn reference tới class đã xóa; API contract được giữ hoặc thay đổi có chủ đích, có ghi nhận.

### Giai đoạn 2 — Chuẩn hóa theo domain

Thực hiện lần lượt từng module. Mỗi module đi qua các bước:

1. Kiểm kê entity, request, response, internal DTO, payload và mapper.
2. Chọn model canonical cho mỗi aggregate; xác định rõ trường nào thuộc persistence, API hay integration.
3. Chuẩn hóa request/response và mapper mà không đổi JSON contract ngoài chủ đích.
4. Rà soát tenant scope, authorization, validation và field allowlist trên các mutation.
5. Thêm test cho mapper và API contract; chạy test module cùng build backend.
6. Cập nhật trạng thái và known gaps của module trước khi chuyển sang module tiếp theo.

**Thứ tự ưu tiên đề xuất:**

1. **Identity và membership:** request đăng nhập/đổi quyền, user response, invitation/member.
2. **Customer:** profile, note, feedback, timeline và segmentation.
3. **Message/conversation:** agent, conversation, message, routing và escalation; kiểm tra thêm WebSocket payload.
4. **Analytics/AI:** summary, report, schedule, sentiment và suggestion.
5. **Payment/license/app registry:** dữ liệu nhạy cảm, webhook contract, config và subscription.
6. **Các module còn lại:** chỉ chuẩn hóa khi có thay đổi chức năng hoặc chi phí bảo trì rõ ràng.

Thứ tự có thể điều chỉnh theo module đang được sửa, nhưng không gộp nhiều domain lớn vào một đợt.

### Giai đoạn 3 — Chuẩn hóa tích hợp và ngoại lệ

1. Phân loại các `*Dto` còn lại thành API DTO, internal DTO hoặc external payload.
2. Đổi tên/chuyển package payload chỉ khi không làm vỡ deserialization hoặc consumer; duy trì adapter/compatibility nếu cần.
3. Ghi ngoại lệ có chủ đích (lý do, owner/module và điều kiện xem xét lại) thay vì cố đồng nhất bằng mọi giá.
4. Không thay đổi protobuf, webhook hoặc WebSocket shape trong cùng thay đổi với việc đổi tên model/DTO; nếu bắt buộc thì tách thay đổi và thêm contract test riêng.

---

## 5. Definition of Done cho mỗi module

- [x] Mỗi JPA entity chỉ phục vụ persistence/domain; không được nhận/trả trực tiếp qua API.
- [x] API input/output dùng Request/Response theo convention; internal DTO và external payload có vị trí rõ ràng.
- [ ] Request có validation phù hợp; mutation có authorization và allowlist field.
- [ ] Tenant-owned data được truy vấn/cập nhật theo tenant; không tin `tenantId` do client gửi.
- [x] Response không làm lộ secret hoặc field persistence không cần thiết.
- [x] Mapping tường minh, có test cho field bắt buộc, null, enum và thời gian.
- [ ] JSON/API contract, WebSocket, gRPC, webhook và frontend consumer liên quan được kiểm tra.
- [x] Không có reference tới class đã xóa/đổi tên; không tạo DTO dead code mới.
- [x] Test module và `./gradlew build` pass; frontend build pass nếu API contract tiêu thụ trực tiếp bị ảnh hưởng.
- [x] Cập nhật danh sách ngoại lệ và known gaps trong kế hoạch này.

---

## 6. Không nằm trong phạm vi

- Không đổi schema/database hoặc tên cột nếu không có migration và kế hoạch rollout.
- Không đổi toàn bộ public API, JSON field hay enum chỉ để đổi naming convention.
- Không chuyển hàng loạt mọi class sang record, thêm mapper/framework mới hoặc xóa các payload tích hợp đang hoạt động.
- Không refactor frontend, thêm kênh mới, CRM workflow hay AI feature trong cùng đợt chuẩn hóa.
- Không xóa DTO chỉ vì class ít được dùng; phải xác nhận không có dynamic/reflection/external consumer.

---

## 7. Quy trình kiểm thử và rollout

### Trước khi sửa

1. Kiểm tra trạng thái git và giữ nguyên mọi thay đổi có sẵn.
2. Chạy test liên quan module; ghi lại lỗi baseline nếu có.
3. Ghi lại API contract hoặc bổ sung contract test cho endpoint bị ảnh hưởng.

### Sau mỗi thay đổi nhỏ

1. Chạy test mapper/service/controller tương ứng.
2. Chạy `cd backend && ./gradlew build`.
3. Nếu API contract thay đổi: chạy test tích hợp hoặc smoke test và xác nhận frontend/WebSocket/gRPC/webhook consumer.
4. Rà soát diff để chắc chắn không có đổi schema, field hoặc behavior ngoài phạm vi.

### Rollout

- Tách thay đổi theo module và contract; ưu tiên thay đổi tương thích ngược.
- Nếu cần đổi contract không tương thích, dùng versioning hoặc rollout hai bước (server hỗ trợ cũ+mới trước, client chuyển sau).
- Khi phát hiện regression sau deploy, rollback thay đổi nhỏ gây lỗi; không sửa nóng bằng cách đưa entity trở lại API.

---

## 8. Tiêu chí hoàn thành toàn kế hoạch

1. Các module đã chọn có ranh giới model/API/payload rõ ràng và áp dụng convention nhất quán.
2. Không còn DTO trùng semantics hoặc DTO cũ trong phạm vi đã kiểm kê mà chưa có lý do giữ lại.
3. API và integration contract được bảo toàn hoặc có migration/versioning và test tương ứng.
4. Tenant isolation, validation, authorization và bảo vệ dữ liệu nhạy cảm không bị suy giảm.
5. Backend build/test và frontend build liên quan đều pass.
6. Các ngoại lệ còn lại được ghi nhận; không yêu cầu đổi toàn bộ codebase để đạt “đồng nhất tuyệt đối”.

### Kết luận audit cuối

- Đã hoàn tất các lát chuẩn hóa và contract test ở các domain có mapper/DTO chính; không còn public controller signature trong package `core` trả trực tiếp entity persistence.
- Các service internal/entity trả entity chỉ phục vụ mutation/query hoặc được map ngay trong controller/service boundary.
- External payload (Facebook webhook, Minio, location, LLM/middleware) có payload riêng hoặc đã có contract test; không đổi shape ngoài phạm vi.
- Secret hiện hành đã được che ở public response nơi xác định raw token/password/hash; raw token vẫn giữ ở entity/cross-spoke/internal payload khi business logic bắt buộc.
- Frontend đã được đối chiếu và điều chỉnh theo backend contract hiện tại: bổ sung utility unwrap `ApiResponse.data`, cập nhật request/response customer, feedback, analytics, auth, agent, routing, payment/package/tenant và các call site Penny/Facebook.
- Luồng Facebook/Penny dùng đúng DTO hiện tại: tạo/cập nhật connection gửi `botId`, `botName`, `pageId`, `fanpageUrl`, `pageAccessToken` và `isEnabled/isActive`; không gửi các secret đã bị backend che hoặc các field legacy không còn được cập nhật.
- Kết nối Facebook không còn dùng route giả cho test/toggle/health; test và health dùng `/api/facebook/tokens/status/{pageId}`, còn toggle dùng `PUT /api/connection/facebook/{connectionId}` với `isEnabled/isActive`.
- UI quản lý Facebook/Penny chỉ mở create/edit/toggle/delete/auto-connect cho role tương ứng: OWNER/EDITOR cho mutation quản lý; delete chỉ OWNER. Các handler đã có guard giống UI để chặn gọi thẳng từ event/click bên ngoài.
- Frontend production build ngày 19/12/2026 pass sau đối chiếu contract; còn warning cũ về Browserslist, `fs.Stats` deprecation và kích thước bundle.
- Known gaps còn lại: chưa có chứng cứ runtime cho mọi WebSocket/gRPC/protobuf endpoint; frontend build đã pass nhưng chưa thay thế smoke test consumer/runtime.
