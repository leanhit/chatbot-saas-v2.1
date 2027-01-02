# Đánh giá cấu trúc package hiện tại

> Ngày lập: 2026-12-27 (cập nhật đối chiếu code: `2027-01-01`, worktree dựa trên commit `d40b08ea`)
> Phạm vi: `backend/src/main/java/com/chatbot/**` — **1.202 file Java**
> - 3 tầng kiến trúc sau refactor: `core` 988 / `spokes` 137 / `shared` 33 (= 1.158)
> - Ngoài 3 tầng: `com.chatbot.config` 43 files + `ChatbotApplication.java` 1 file (= 44)
> Cách rà soát: quét package/import trên toàn bộ Java production source, đọc các rule ArchUnit và các class đại diện tại boundary. “Chu trình” trong báo cáo là chu trình import tĩnh ở cấp package, không phải kết luận về runtime.

---

## 1. Kiến trúc tổng thể

Chia 3 tầng theo mô hình **hub-and-spoke**:

| Tầng | Package | Vai trò |
|---|---|---|
| Domain + platform | `core/` — **22** package con trực tiếp | Domain chính như tenant, message, payment, penny, customer, routing, identity, membership, user; profile/professional là subpackage của tenant. Đồng thời có package platform/infrastructure như `kernel`, `app`, `config`, `tenantgrpc`. Không phải 22 module độc lập. |
| Adapter | `spokes/` — **6** package con trực tiếp | facebook, minio, social, marketplace, pennyllm, webchat |
| Shared library | `shared/` — 33 files | DTO, exceptions, utils, constants, model, storage, saga; dependency rule làm sạch nhưng không tự chứng minh mọi abstraction đều thuộc shared kernel. |

> Số package đếm theo thư mục con trực tiếp dưới mỗi tầng (không tính sub-package lồng sâu).

Các domain lớn thường dùng convention `controller/service/repository/model/dto/mapper`; package nhỏ không nhất thiết có đủ mọi layer. Database được cấu hình theo các hub/nhóm dữ liệu trong một Gradle project, không phải mỗi package domain là một module có transaction manager riêng.

### Quy mô từng package (số file Java)

| Files | Package |
|---|---|
| 144 | `core.penny` |
| 122 | `core.payment` |
| 122 | `core.message` |
| 95 | `spokes.facebook` |
| 110 | `core.tenant` (gồm profile/professional) |
| 69 | `core.customer` |
| 54 | `core.routing` |
| 50 | `core.training` |
| 46 | `core.kernel` |
| 43 | `config` |
| 41 | `core.identity` |
| 33 | `shared` |
| 36 | `core.membership` |
| 30 | `core.app` |
| 26 | `core.analytics` |
| 23 | `spokes.minio` |
| 27 | `core.user` |
| 20 | `core.config` |
| còn lại | < 20 files/package (`ai` 18, `license` 16, `notification` 16, `webchat` 13, `address` 11, `tenant.profile` 7 và `tenant.professional` 7 (nested trong `core.tenant`), `marketplace`/`pennyllm`/`social` 6, `location` 5, `tenantgrpc` 8, `presence` 3, `spokes.webchat` 1) |

---

## 2. Điểm mạnh

- **Spokes không phụ thuộc lẫn nhau** theo 6 ArchUnit rules; spokes có thể phụ thuộc core. Import scan hiện tại: file trong `spokes.facebook/minio/social/marketplace/pennyllm/webchat` import core lần lượt **20/8/3/3/4/1** files.
- **Ngoại lệ**: `spokes.facebook` có **95 files** — không hề "mỏng"; adapter này đang giữ cả connection, webhook, outbound, token và user processing. Các chức năng đã có sub-package; chỉ nên tách tiếp khi có nhu cầu ownership hoặc thay đổi độc lập.
- Nhiều `core.*` được các package khác dùng trực tiếp. Theo import scan trên worktree hiện tại (số source file bên ngoài package có import tường minh):
  - `core.kernel`: **207**
  - `core.tenant`: **81**
  - `core.message`: **40**
  - `core.penny`: **12**
  - `core.payment`: **13**
  - `core.user` / `core.identity` / `core.membership`: **41** / **7** / **9**
  - `core.customer` / `core.routing` / `core.training`: **9** / **0** / **1**
  - `core.app` / `core.analytics` / `core.notification`: **0** / **0** / **13**
  - Con số importer thể hiện mức sử dụng trực tiếp, không tự nó chứng minh domain được chia hợp lý hay không.
- Convention package con đồng nhất, dễ onboard
- Đã có audit docs per package (`nang-cap-goi-*.md`) — quy trình rà soát hệ thống

---

## 3. Vấn đề phát hiện

### 3.1 `core.tenant` là domain có độ ảnh hưởng rộng

- Hiện có **105 files**; **81 source files ngoài package** import trực tiếp từ `core.tenant` (đếm theo import tường minh trên worktree hiện tại). Profile/professional (7 files mỗi subpackage) được nhóm dưới aggregate tenant sau khi xác nhận chúng dùng cùng entity/JPA relationship. Số `108 files / 192 importers` là trước các lần tách package.
- Trước refactor package này còn chứa context/infrastructure. Hiện `TenantContext`, `BaseTenantEntity`, `TenantContextFilter` nằm trong `core.kernel`; các guard cần tenant service/model vẫn ở `core.tenant.guard`.
- Rủi ro hiện tại là số lượng consumer lớn và API tenant được dùng rộng, không còn là việc `core.tenant` chứa toàn bộ tenant kernel.

**Đề xuất ban đầu (đã điều chỉnh theo code hiện tại)**: tách `tenant.domain` khỏi `tenant.kernel`.
**Trạng thái triển khai (`2026-12-30`, cập nhật cuối ngày)**: tenant kernel đã đảo chiều — `TenantPermissionValidator`/`TenantAccessGuard`/`TenantSecurityEvaluator`/`TenantContextInterceptor` move `core.kernel.tenant` → **`core.tenant.guard`**; `CacheWarmer` move `core.kernel.cache` → **`com.chatbot.config`**. `core.kernel` giữ `TenantContext`, `BaseTenantEntity`, `TenantContextFilter`, exceptions và hạ tầng cache/gRPC/logging/security/messaging — **0 import domain**. Lịch sử package: `core.tenant` giảm `108` → `82` files qua các lần extract profile/professional, gRPC/config và port. Sau lần gom profile/professional về subpackages cùng bounded context, tenant có 100 files; hiện có **105** sau boundary adapters và việc chuyển `GrpcTestController` sang `core.tenantgrpc.controller`.

### 3.2 Lịch sử layering violation: `core → spokes` — 8 files đã xử lý

Đã đếm chính xác bằng script quét `import com.chatbot.spokes.` và fully-qualified reference — **8 files**:

```
core/tenant/service/PackageLimitValidationService.java   ← import spokes repositories
core/customer/service/CustomerService.java
core/customer/mapper/CustomerLegacyMapper.java
core/penny/routing/ProviderSelector.java
core/penny/routing/dto/ProviderSelection.java
core/penny/providers/adapters/ChatbotProviderWrapper.java
core/penny/core/config/PennyConfig.java
core/penny/service/PennyBotCrudService.java
```

Core không được biết spokes tồn tại — vi phạm nguyên tắc dependency inversion. Lưu ý: con số 8 là số **file/class** vi phạm trực tiếp; chưa tính các tham chiếu gián tiếp qua interface/DI.

**Cách xử lý đã áp dụng**: 8 vi phạm đã đảo qua port/adapters; `coreIndependentOfSpokes` là rule ArchUnit active. Danh sách ở trên là lịch sử trước refactor, không phải import còn tồn tại.

### 3.3 Package quá lớn, đa trách nhiệm

- **`core.penny` — 144 files**: 4 rule ArchUnit cô lập `rules`/`kb`/`escalation`/`providers` và rule `pennyIndependentOfTenant` ngăn phụ thuộc tenant; `service/` có 10 files sau khi chuyển 5 document/text services sang `kb/`. Rule không cô lập toàn bộ các package Penny còn lại.
- **`core.payment` — 122 files**: hai rule khóa chiều `transaction → invoice/gateway/merchant/plan` và hạn chế `plan/gateway/invoice → transaction.model/repository/service` ngoài `adapter`. `paymentIndependentOfTenant` khóa chiều tenant; tenant tiếp tục phụ thuộc payment qua adapters/ports. Đây là các boundary cụ thể đã được test, không có nghĩa mọi subdomain Payment đã độc lập hoàn toàn.
- **`core.message` — 122 files**: `store` (100) đã split `service/` `23` → `16` qua `store.agent` (5 agent services) + `store.webhook` (2 webhook services)
- **`core.tenant` — 105 files**: xem 3.1

### 3.4 `shared/` sau khi dọn dependency

Trước refactor, `shared/address`, `shared/location`, `shared/messaging`, `shared/messenger` và `shared/saga` làm `shared/` chứa lẫn domain logic; **10 files** có import trực tiếp `core.*`.

**Thay đổi đã hoàn tất**:
- Chuyển `address`/`location` về `core/`, `messenger` về `core/message`, infrastructure/security/gRPC về `core/kernel`, messaging về `core/notification`.
- `shared/` hiện còn 33 files thuộc `dto`, `exceptions`, `utils`, `constants`, `model`, `storage`, `saga`; ArchUnit xác nhận không có dependency trực tiếp `shared → core/spokes`.
- Ranh giới import đã xác minh; việc base model/storage/saga có nên nằm ở `shared` là quyết định semantic/ownership riêng, không phải vi phạm dependency hiện tại.

### 3.5 Webchat: ba package với boundary đã chốt

- `core/webchat` (**13** files, đã gồm `WebChatChannelConnectionCounter`) — admin/widget service
- `spokes/webchat` (1 file) — channel adapter
- WebSocket/takeover handling trong `core/message/store/takeover/websocket` (trước là `decision/websocket`)

**Đề xuất ban đầu (đã hoàn tất)**: xác định boundary riêng cho widget, transport và adapter.
**Trạng thái triển khai**: đã chốt boundary (Phase 5.1) và active rule `webchatDomainIsolation`.

### 3.6 Naming gây nhầm

- `spokes.pennyllm` (6 files) vs `core.penny` (144 files) — 2 package LLM khác nhau, tên đã được phân biệt
- `core.app`, `core.config` — domain/service vẫn có ownership hợp lệ trong core
- `core.cache`, `core.logging`, `core.metrics`, `core.grpc` đã move sang `core/kernel/*`

### 3.7 Rào chắn dependency (ArchUnit)

Single Gradle module đã có `ArchitectureTest` với **37 rules active, 0 freeze** (không còn thư mục `archunit_store/`):
- `core → spokes`: **0** (`coreIndependentOfSpokes` active).
- `shared → core/spokes`: **0** (`sharedIndependentOfCore`, `sharedIndependentOfSpokes` active).
- `spokes → spokes`: **0** (`6` rules `facebook/minio/social/marketplace/pennyllm/webchatIndependent` active). `social → marketplace` đã tách bằng `ChannelCredentialEncryptionService` trong `core/kernel/security`; `pennyllm → facebook` đã dùng `PennyConnectionPort`.
- Sub-domain isolation active: `pennyRules/Kb/Escalation/ProvidersIsolation`, `paymentSubDomainIsolation` (1 chiều `transaction → *`), `tenantSubDomainIsolation`, `webchatDomainIsolation`.
- `core.kernel → core.<domain>`: **0** — rule `kernelIndependentOfCoreDomains` active; tenant-security classes đã về `core.tenant.guard`, `CacheWarmer` về `com.chatbot.config`, channel SPI về `core.kernel.port`.
- `core/spokes → config`: **0** — rule `coreAndSpokesIndependentOfConfig` active; rule được thêm sau khi chuyển các dependency dùng chung ra khỏi composition root.
- `core.user → core.membership`: **0** — rule `userIndependentOfMembership` active; user phụ thuộc contract `TenantMembershipPort` do user sở hữu, còn adapter nằm ở membership.
- `core.user → core.identity`: **0** — rule `userIndependentOfIdentity` active; controller user phụ thuộc `AuthenticatedUserPrincipal` do user sở hữu, identity principal triển khai contract này.
- `core.user → core.tenant`: **0** — rule `userIndependentOfTenant` active; user sở hữu các port cho tenant authorization/package lookup, adapter nằm ở tenant.
- `core.tenant.controller → core.message.store.model/repository`: **0** — rule `tenantControllersDoNotDependOnMessagePersistence` active; `TenantPublicApiController` đã chuyển sang package message.
- `core.tenant → core.message`: **0** — rule `tenantIndependentOfMessage` active; deletion/export/retention/cleanup dùng `TenantMessageDataPort` do tenant sở hữu, adapter truy cập repository nằm trong message.
- Toàn bộ `core.tenant` không phụ thuộc trực tiếp `core.membership`; rule `tenantIndependentOfMembership` khóa boundary. Membership data, authorization và cleanup được truy cập qua tenant-owned ports; adapter đặt trong membership.
- `core.membership → core.message`: **0** — rule `membershipIndependentOfMessage` active; message là consumer của membership lifecycle events.
- `core.message → core.notification`: **0** — rule `messageIndependentOfNotification` active; message gọi `MessageNotificationPort` do message sở hữu, notification cung cấp adapter triển khai port.
- `core.message → core.webchat`: **0** — rule `messageIndependentOfWebchat` active; router hỏi `ChannelAdapter.supportsConnection`, còn `WebChannelAdapter` kiểm tra connection trong webchat repository.
- `core.address → core.tenant`: **0** — rule `addressIndependentOfTenant` active; tenant-key lookup và authorization được cung cấp qua `TenantAddressAccessPort` do address sở hữu, tenant adapter triển khai.
- `core.address → core.user`: **0** — rule `addressIndependentOfUser` active; current-user lookup dùng address-owned port, tenant adapter gọi `TenantPermissionValidator`, user module vẫn sở hữu API user/address response.
- `core.ai → core.tenant`: **0** — rule `aiIndependentOfTenant` active; AI controllers gọi `AiTenantAccessPort` do AI sở hữu, tenant adapter ủy quyền các kiểm tra membership/role cho `TenantPermissionValidator`.
- `core.customer → core.tenant`: **0** — rule `customerIndependentOfTenant` active; customer-owned access/audit ports được triển khai bởi tenant adapters.
- `core.tenantgrpc → core.identity`: **0** — rule `tenantGrpcIndependentOfIdentity` active; gRPC authentication đi qua `GrpcUserAuthenticator`, identity triển khai adapter và principal contract.
- `core.tenant → core.tenantgrpc`: **0** — rule `tenantIndependentOfTenantGrpc` active; gRPC test REST controller thuộc `core.tenantgrpc.controller`.
- `core.user → core.payment`: **0** — rule `userIndependentOfPayment` active; current-package lookup trả user-owned `PackageSummary`, tenant adapter ánh xạ từ payment `Package`.
- `core.payment → core.tenant`: **0** — rule `paymentIndependentOfTenant` active; payment-owned tenant access/package ports được tenant adapters triển khai; các SpEL security checks cũng gọi contract payment-owned.
- `core.penny → core.tenant`: **0** — rule `pennyIndependentOfTenant` active; Penny access, directory, chatbot-limit và audit contracts do Penny sở hữu; tenant adapters triển khai và package-limit count adapter đi ngược tenant→Penny.
- **Ngoại lệ composition root (`config/` → `spokes/`):** 4 imports tại `KafkaConfig`, `FacebookDatabaseConfig`, `LLMHealthIndicator`.

---

### 3.8 Phụ thuộc ngược qua `config/`

**Đã xử lý trên worktree hiện tại:** không còn import hay dependency bytecode `core/spokes → com.chatbot.config`; rule `coreAndSpokesIndependentOfConfig` khóa boundary này. Trước thay đổi có **14 import statement trong 14 source files** (**12 từ `core`**, **2 từ `spokes`**). Đây là phụ thuộc trực tiếp; không phải kết luận về bean/runtime cycle. `config/` vẫn là composition root:

- `FacebookKafkaProducer` và `FacebookEventConsumer` dùng contract topic trong `core.kernel.messaging`; `KafkaConfig` tiếp tục wiring topic và metrics mà không bị spokes phụ thuộc ngược.
- `GrpcTracingInterceptor`, `StructuredLogging`, `WebSocketOriginPolicy` được chuyển lần lượt sang `core.kernel.grpc`, `core.kernel.logging.util`, `core.kernel.security`.
- Topic constants của Kafka và Redis Pub/Sub được đặt tại `core.kernel.messaging`; bean wiring/listener registration vẫn ở `config`.

Các thay đổi chỉ chuyển ownership của infrastructure/helper và contract topic; không đổi giá trị topic hoặc behavior wiring.

### 3.9 Coupling giữa domain và giới hạn của single-module

Quét import tường minh trên Java production source cho thấy **không còn cặp phụ thuộc hai chiều giữa các domain** đã liệt kê. Đây là kết quả ở cấp package, không khẳng định không còn bean/runtime dependency. Cặp `penny ↔ tenant` vừa được gỡ: Penny không còn import tenant classes; tenant authorization, directory, package limit và audit được truy cập qua Penny-owned ports, tenant adapters chuyển tiếp tới guard/service hiện có. Tenant còn duy nhất một chiều phụ thuộc Penny qua `PennyChatbotCountPort` cho usage count và qua các Penny adapter contracts. Cặp `payment ↔ tenant` đã được gỡ: payment không còn import/type reference hay SpEL security reference tới tenant; `PaymentTenantAccessPort` và `PaymentTenantPackagePort` do payment sở hữu, tenant adapters vẫn ủy quyền cho guard/package service hiện có. Chiều `tenant → payment` còn do tenant quản lý package; ArchUnit khóa payment độc lập với tenant. Cặp `tenant ↔ tenantgrpc` đã được gỡ: `GrpcTestController` chuyển sang `core.tenantgrpc.controller`, giữ nguyên route `/api/tenant/grpc-test/**` và profile dev/test; chiều `tenantgrpc → tenant` còn qua gRPC service implementation. Cặp `payment ↔ user` cũng đã được gỡ: user không còn import payment; `UserTenantPackagePort` trả user-owned `PackageSummary`, tenant adapter ánh xạ từ payment entity và giữ nguyên JSON response; payment → user vẫn tồn tại. Cặp `identity ↔ tenantgrpc` cũng đã được gỡ ở chiều ngược: tenantgrpc không còn import identity; `GrpcAuthInterceptor` gọi `GrpcUserAuthenticator` do tenantgrpc sở hữu, identity cung cấp implementation, còn identity → tenantgrpc vẫn tồn tại qua Tenant gRPC client/protocol. Cặp `customer ↔ tenant` cũng đã được gỡ: customer controllers/services không còn import tenant authorization/audit APIs, dùng các port do customer sở hữu; tenant triển khai adapters, còn tenant → customer vẫn tồn tại qua GDPR repositories/models. Cặp `ai ↔ tenant` cũng đã được gỡ: AI không còn import tenant, còn tenant phụ thuộc AI qua retention repositories và adapter triển khai port. Cặp `address ↔ tenant` đã được gỡ: address không còn import tenant, còn tenant tiếp tục phụ thuộc address. Cặp `address ↔ user` cũng đã được gỡ: address không còn import user, còn user tiếp tục dùng address services/DTOs. Cặp `message ↔ notification` đã được gỡ: message không còn import notification, nhưng chiều `notification → message` vẫn tồn tại qua hai notification services và adapter triển khai port. Cặp `message ↔ webchat` cũng đã được gỡ: message không còn import webchat, còn webchat tiếp tục phụ thuộc message. Các cặp `identity ↔ user` và `tenant ↔ user` cũng đã được gỡ; chiều `identity → user` và `tenant → user` vẫn tồn tại. `tenant.profile` và `tenant.professional` được nhóm thành subpackages của `core.tenant` vì chúng cùng chia sẻ entity/JPA association; đây là gom ownership, không phải tách chúng thành các subdomain độc lập:

- `TenantPublicApiController` đã chuyển từ `core.tenant.controller` sang `core.message.store.controller`; route `/api/tenant-api/**` và contract phản hồi giữ nguyên, còn controller truy cập repository/entity bên trong package sở hữu dữ liệu.
- `DataDeletionService`, `DataExportService`, `DataRetentionPurgeService` và `TenantCleanupService` dùng `TenantMessageDataPort` do tenant sở hữu; `TenantMessageDataAdapter` trong message giữ quyền sở hữu và truy cập message repositories. Tenant không còn import message trực tiếp.
- `ConversationService` gọi `TenantMemberService` và dùng `TenantRole` từ `membership`.
- `TenantMembershipController` trong membership sở hữu các membership endpoints dưới `/api/tenants/key/{tenantKey}/...`; route và DTO giữ nguyên. `TenantController` không còn phụ thuộc membership.
- `TenantPermissionValidator`, `TenantValidationService`, `TenantCleanupService`, `TenantPackageService`, `TenantContextInterceptor` và `TenantService` gọi tenant-owned ports; adapter membership giữ repository/model access và JPQL truy vấn active tenants.
- `TenantService` tạo owner membership và yêu cầu publish activation event qua port trong transaction tenant; membership adapter phát `MemberActivatedEvent`, message listener provision Agent sau commit. `MemberEventListener` cũng nằm ở message để membership không gọi ngược `AgentProvisioningService`.
- `TenantInvitationController` và membership services vẫn dùng `User`; phía user không còn chạm trực tiếp membership repository/model: `UserController` dùng `TenantMembershipPort`, còn membership triển khai port qua `UserMembershipAdapter`. `UserService` không còn giữ join-request repository; thao tác hủy request chạy qua membership service, nơi transaction và audit thuộc về.
- `SystemRole` và `UserNotFoundException` hiện thuộc `core.user`; exception vẫn dùng `ErrorCode.USER_NOT_FOUND` và nay kế thừa trực tiếp `BaseException` thay vì `IdentityException`. Global handler xử lý `BaseException`; không có consumer/catch `IdentityException` riêng trong source. `AuthenticatedUserPrincipal` là contract do user sở hữu, `CustomUserDetails` trong identity triển khai nó, còn các controller user không còn phụ thuộc kiểu principal cụ thể của identity.
- `UserController` không còn gọi `TenantPermissionValidator` hoặc `TenantPackageService` trực tiếp; `UserTenantAccessPort` và `UserTenantPackagePort` do user sở hữu, được các adapter trong tenant triển khai. `UserGrpcClient` cũng không còn import exception từ tenant: `GrpcIntegrationException` được đặt trong `core.kernel.grpc.exception` cho các gRPC clients dùng chung.
- `tenantprofile` và `tenantprofessional` đã được chuyển thành `core.tenant.profile` và `core.tenant.professional`; `TenantHubConfig` vẫn scan các entity/repository mới, không đổi schema/table. `Tenant` và profile entities giữ nguyên quan hệ hai chiều JPA; rule `tenantSubDomainIsolation` tiếp tục cấm profile phụ thuộc professional.
- Các workflow/SLA/escalation và takeover websocket trong message không còn gọi notification classes trực tiếp; `MessageNotificationPort` trong message định nghĩa broadcast/email/Slack contract, `MessageNotificationAdapter` trong notification chuyển tiếp tới các implementation hiện có. Payload broadcast giữ nguyên; email/SLA dùng `ConversationNotificationData` chỉ chứa các trường cần cho thông báo, được tạo bởi message-owned mapper. Catch/log hiện có ở các caller được giữ nguyên. Rule ArchUnit khóa chiều `message → notification`.
- `ChannelMessengerRouter` không còn truy vấn `WebWidgetConnectionRepository`; `ChannelAdapter` khai báo `supportsConnection`, còn `WebChannelAdapter` tự xác định connection thuộc kênh WEB. Router vẫn chọn Facebook làm mặc định cho connection không được adapter nào nhận; rule ArchUnit khóa chiều `message → webchat`.
- `AddressController` và `AddressService` không còn import tenant APIs; `TenantAddressAccessPort` giữ tenant lookup/read/write và current-user contract, tenant adapter gọi repository và guard. `getCurrentUserId` tiếp tục dùng `TenantPermissionValidator.getCurrentUser()` như trước, giữ lại tra cứu user hiện hành; route và policy `ADDRESS_READ`/`ADDRESS_WRITE` được giữ nguyên.
- `core.address` không còn import trực tiếp `core.user`; response DTO và `AddressService` tiếp tục được dùng từ user. Hai chiều ngược sang tenant/user đều được khóa bằng ArchUnit.
- `AiSuggestionController` và `SentimentController` không còn import tenant authorization API; `AiTenantAccessPort` do AI sở hữu, tenant triển khai adapter gọi `TenantPermissionValidator`. Membership, owner/editor checks và lỗi authorization vẫn giữ nguyên.
- Customer controllers/services không còn import tenant APIs; `CustomerTenantAccessPort` giữ các membership/role checks, `CustomerAuditPort` giữ audit contract. Tenant adapters chuyển tiếp tới validator và `TenantAuditLogService`; việc ghi audit vẫn bất đồng bộ.
- `GrpcAuthInterceptor` không còn phụ thuộc `AuthService`/`JwtService` trực tiếp; `GrpcUserAuthenticator` là contract tenantgrpc, `IdentityGrpcUserAuthenticator` xác thực bằng implementation hiện có. `GrpcAuthenticatedPrincipal` thay `CustomUserDetails` trong gRPC context, giữ nguyên username, authorities và user lookup cho tenant/app gRPC services.
- `UserController` và `UserTenantPackagePort` không còn import payment `Package`; user-owned `PackageSummary` chứa đúng các trường cần cho API, tenant adapter ánh xạ package entity, còn endpoint JSON và fallback package hiện hữu giữ nguyên.
- `GrpcTestController` thuộc `core.tenantgrpc.controller` thay vì tenant; vẫn giữ nguyên URL prefix, methods và profile giới hạn dev/test. Rule ArchUnit khóa chiều `tenant → tenantgrpc`.
- Payment không còn tham chiếu trực tiếp tenant: payment-owned ports tách owner checks, current package ID và package upgrade khỏi `TenantPermissionValidator`, `TenantSecurityEvaluator` và `TenantPackageService`; tenant adapters tiếp tục gọi đúng các service/guard trước đây. Cập nhật các SpEL checks sang contract `paymentTenantAccess`, giữ nguyên policy OWNER và fallback khi đọc current package.

Chu trình `tenant ↔ membership`, `identity ↔ user`, `tenant ↔ user`, `address ↔ tenant`, `address ↔ user`, `message ↔ notification`, `message ↔ webchat`, `ai ↔ tenant`, `customer ↔ tenant`, `identity ↔ tenantgrpc`, `payment ↔ user`, `tenant ↔ tenantgrpc`, `payment ↔ tenant` và `penny ↔ tenant` đã được gỡ. Các phụ thuộc một chiều còn lại gồm Membership → tenant, identity → user, tenant → user, tenant → address, user → address, message → tenant, membership → user, notification → message, webchat → message, tenant → AI, tenant → customer, identity → tenantgrpc, payment → user, tenantgrpc → tenant, tenant → payment và tenant → Penny. Profile/professional không còn là package con trực tiếp có chu trình với tenant; chúng là các subpackage cùng bounded context.

Đây vẫn là **một Gradle project** (`settings.gradle` chỉ khai báo root project). ArchUnit đang làm rào chắn theo quy ước; package chưa có compile-time/module encapsulation. Chỉ nên tách Gradle module nếu có nhu cầu thực tế về build, ownership hoặc kiểm thử độc lập — không cần làm chỉ để giảm số file.

## 4. Khuyến nghị theo thứ tự ưu tiên

| Ưu tiên | Việc | Effort | Impact |
|---|---|---|---|
| 1 | **Hoàn tất:** loại bỏ 14 import `core/spokes → config` và thêm ArchUnit rule khóa chiều dependency | Trung bình | Cao — tránh domain/adapter phụ thuộc composition root |
| 2 | **Hoàn tất:** đã gỡ các chu trình tenant/membership, identity/user, tenant/user, address/tenant, address/user, message/notification, message/webchat, AI/tenant, customer/tenant, identity/tenantgrpc, payment/user, tenant/tenantgrpc, payment/tenant và penny/tenant. Không còn cặp import hai chiều trong danh sách mục 3.9 | Thấp-Trung bình | Cao — loại bỏ coupling chu trình |
| 3 | Giữ các rule ArchUnit hiện tại; bổ sung rule cho layering/domain coupling khi xác định rõ boundary mong muốn | Thấp | Cao — chống regression |
| 4 | Chỉ tách thêm `core.message.store` hoặc `spokes.facebook` theo nhu cầu thay đổi/ownership, không chỉ theo kích thước | Trung bình | Trung bình |
| 5 | Cân nhắc multi-module Gradle nếu cần compile/build/test độc lập | Cao | Có điều kiện — không bắt buộc với monolith hiện tại |

---

## 5. ArchUnit: hiện trạng và rule còn thiếu

Các rule cho `core → spokes`, `shared → core/spokes`, độc lập giữa spokes, kernel, Penny, Payment, tenant-profile và webchat đã tồn tại trong `ArchitectureTest`. Boundary `core/spokes → config` cũng đã được xử lý và khóa bằng rule mới.

Một số rule đang hoạt động:

```java
noClasses()
    .that().resideInAnyPackage("com.chatbot.core..", "com.chatbot.spokes..")
    .should().dependOnClassesThat().resideInAPackage("com.chatbot.config..")
    .allowEmptyShould(true);
```

Toàn bộ package tenant cũng không phụ thuộc trực tiếp vào message:

```java
noClasses()
    .that().resideInAPackage("com.chatbot.core.tenant..")
    .should().dependOnClassesThat()
    .resideInAPackage("com.chatbot.core.message..")
    .allowEmptyShould(true);
```

Và rule cô lập chiều phụ thuộc từ user sang membership:

```java
noClasses()
    .that().resideInAPackage("com.chatbot.core.user..")
    .should().dependOnClassesThat()
    .resideInAPackage("com.chatbot.core.membership..")
    .allowEmptyShould(true);
```

Membership cũng không phụ thuộc trực tiếp vào message; lifecycle event được xử lý ở message:

```java
noClasses()
    .that().resideInAPackage("com.chatbot.core.membership..")
    .should().dependOnClassesThat()
    .resideInAPackage("com.chatbot.core.message..")
    .allowEmptyShould(true);
```

Các controller tenant không truy cập trực tiếp message persistence:

```java
noClasses()
    .that().resideInAPackage("com.chatbot.core.tenant.controller..")
    .should().dependOnClassesThat()
    .resideInAnyPackage(
        "com.chatbot.core.message.store.model..",
        "com.chatbot.core.message.store.repository..")
    .allowEmptyShould(true);
```

Tenant authorization không truy cập membership model/repository trực tiếp:

```java
noClasses()
    .that().haveSimpleName("TenantPermissionValidator")
    .or().haveSimpleName("TenantValidationService")
    .or().haveSimpleName("TenantCleanupService")
    .should().dependOnClassesThat()
    .resideInAPackage("com.chatbot.core.membership..")
    .allowEmptyShould(true);
```

Với coupling giữa domain, xác định boundary mong muốn trước khi thêm rule để không chặn nhầm tích hợp nghiệp vụ hợp lệ.

---

## 6. Kết luận

Cấu trúc package có **nền tảng tốt cho monolith phân vùng theo domain**: hub-and-spoke rõ, convention nhất quán, và **37/37 ArchUnit rules hiện có pass, 0 freeze** trên worktree hiện tại. Boundary `core/spokes → config`, `core.user → core.membership`, `core.user → core.identity`, `core.user → core.tenant`, `core.user → core.payment`, `core.payment → core.tenant`, `core.penny → core.tenant`, `core.tenant → core.tenantgrpc`, `core.tenant → core.message`, `core.tenant → core.membership`, `core.membership → core.message`, `core.message → core.notification`, `core.message → core.webchat`, `core.address → core.tenant`, `core.address → core.user`, `core.ai → core.tenant`, `core.customer → core.tenant` và `core.tenantgrpc → core.identity` đã được gỡ/khóa. Tenant-owned ports giữ boundary dữ liệu, user/payment/Penny-owned ports đảo dependency đúng ownership, message ports cô lập notification/webchat, address-owned port cô lập address khỏi tenant/user, AI/customer ports tách authorization và audit, gRPC auth dùng SPI/principal contract thay vì gọi identity trực tiếp; profile/professional nằm dưới cùng bounded context `core.tenant`. Không còn chu trình import hai chiều giữa các cặp domain đã liệt kê; toàn backend vẫn là một Gradle module. Không cần big-bang refactor; ưu tiên xử lý coupling còn lại theo nhu cầu thay đổi thực tế.

1. **Tiếp tục giảm coupling domain**; `user → membership`, `tenant → message`, `tenant → membership`, `user → identity` và `user → tenant` đã đảo chiều/khóa; ưu tiên các cặp import hai chiều còn liệt kê ở mục 3.9, đồng thời đánh giá `identity → user` và `tenant → user`.
2. **Giữ package lớn có sub-domain rõ**: `core.penny` 144, `core.payment` 122, `core.message` 122 (`store` 100) và `spokes.facebook` 95. Tách tiếp khi trách nhiệm hoặc vòng phụ thuộc thực tế gây khó khăn, không theo ngưỡng file.
3. `core.tenant` có 110 files, gồm profile/professional nested, cùng các phần gRPC đặt riêng; giữ cấu trúc này vì profile/professional dùng chung aggregate/JPA relation, chỉ tách sâu hơn khi có boundary thực tế.
4. Mục tiêu multi-module Gradle là tùy chọn, phụ thuộc nhu cầu build/ownership độc lập, không phải điều kiện để cấu trúc package hiện tại được xem là hợp lý.

*(Phase 5.1 webchat đã hoàn tất boundary và move `WebChatChannelConnectionCounter` vào `core.webchat.service`.)*

---

# Kế hoạch chia lại package

> **Trạng thái hiện tại (2027-01-01):** Phase 0–5 và ưu tiên 1 đã hoàn tất; ưu tiên 2 đang được triển khai từng boundary. Các checklist/code snippet chi tiết ở những phase này là kế hoạch và ghi chép lịch sử, một số giả định ban đầu đã thay đổi trong quá trình triển khai. Việc còn mở hiện được liệt kê tại mục 4 (coupling giữa domain; multi-module là tùy chọn). Khi có khác biệt, ưu tiên trạng thái code đã xác nhận ở mục 3.7–3.9 và đối chiếu Phase 6.

Nguyên tắc xuyên suốt:

- **Không big-bang**: mỗi phase là một PR độc lập, compile + test pass trước khi merge
- **Không đổi behavior**: đây là refactor cấu trúc, không sửa business logic
- **ArchUnit**: giữ rule active, không freeze; chỉ thêm rule mới khi boundary và ngoại lệ đã rõ
- **Giữ nguyên API**: controller endpoint, DTO, DB schema không đổi — chỉ di chuyển class và đảo dependency qua interface

---

## Phase 0 — Nền móng: ArchUnit baseline (1-2 ngày)

**Mục tiêu**: có rào chắn tự động trước khi đụng vào code.
**Trạng thái triển khai (`2026-12-27`)**: đã hoàn tất. ArchUnit dependency và `ArchitectureTest` đã được thêm; rule `core→spokes` đã chuyển sang active không freeze sau khi Phase 1 sạch.
**Trạng thái hiện tại (`2027-01-02`)**: `ArchitectureTest` có 37 rules active, 0 freeze; test Penny/tenant, tenant package limit/adapters và các boundary trước đó pass. Full suite chạy lại thành công: **1.617 tests, 0 failures**.

### Bước 0.1 — Thêm dependency

`backend/build.gradle`:

```gradle
testImplementation 'com.tngtech.archunit:archunit-junit5:1.3.0'
```

### Bước 0.2 — Viết `ArchitectureTest.java`

`backend/src/test/java/com/chatbot/architecture/ArchitectureTest.java`:

```java
@AnalyzeClasses(packages = "com.chatbot", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    // spokes không phụ thuộc lẫn nhau
    @ArchTest
    static final ArchRule spokesIndependent =
        noClasses().that().resideInAPackage("..spokes..")
            .should().dependOnClassesThat().resideInAPackage("..spokes..")
            .allowEmptyShould(true);

    // Bản nháp ban đầu: freeze 8 vi phạm ở thời điểm viết (đã xử lý; không còn freeze hiện tại)
    @ArchTest
    static final ArchRule coreIndependentOfSpokes =
        noClasses().that().resideInAPackage("..core..")
            .should().dependOnClassesThat().resideInAPackage("..spokes..")
            .allowEmptyShould(true)
            .freeze(true);   // Ví dụ lịch sử, không phải rule hiện tại

    // shared là kernel — không phụ thuộc core/spokes
    @ArchTest
    static final ArchRule sharedIsKernel =
        noClasses().that().resideInAPackage("..shared..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("..core..", "..spokes..")
            .allowEmptyShould(true)
            .freeze(true);   // Ví dụ lịch sử, không phải rule hiện tại
}
```

`freeze(true)` lưu snapshot vi phạm vào `src/test/resources/archunit_store/` — CI fail nếu có vi phạm **mới**, pass với vi phạm cũ. Đây là cách đưa ArchUnit vào codebase đang nợ kỹ thuật mà không block ngay.

### Bước 0.3 — Verify

```bash
./gradlew test --tests "com.chatbot.architecture.ArchitectureTest"
```

**Tiêu chí ban đầu (đã đạt)**: test pass. Snapshot `archunit_store/` thuộc thiết kế ban đầu; trạng thái hiện tại là 0 freeze.

---

## Phase 1 — Đảo dependency `core → spokes` (3-5 ngày)

**Mục tiêu**: 8 files vi phạm → 0, xóa freeze rule.
**Trạng thái triển khai (`2026-12-27`)**: đã hoàn tất cho 8 file vi phạm bằng port/adapters:
- `ChannelConnectionCounter/Registry` cho tenant channel limits.
- `CustomerChannelGateway` cho customer/Facebook.
- `ChatbotProviderPort/Factory` cho Penny.
- `PennyConnectionPort` cho bot/Facebook connections.
Các bước 1.1–1.4 bên dưới là phương án trước khi triển khai; những mô tả “hiện import trực tiếp” chỉ trạng thái lịch sử. Hiện `core → spokes` bằng 0 và rule không freeze đang pass.

### Nguyên tắc

Core định nghĩa **port interface**, spokes implement. Core chỉ biết interface; Spring inject implementation từ spokes.

### Bước 1.1 — `PackageLimitValidationService` (tenant)

File: `core/tenant/service/PackageLimitValidationService.java`

Import trực tiếp trước refactor:
- `spokes.facebook.connection.repository.FacebookConnectionRepository` (+ model)
- `spokes.social.repository.SocialChannelAccountRepository` (+ model)
- `spokes.marketplace.repository.MarketplaceChannelAccountRepository` (+ model)
- `core.webchat.repository.WebWidgetConnectionRepository` (web widget — đã là core, OK)

**Thiết kế port**:

```java
// core/kernel/port/ChannelConnectionCounter.java (mới)
public interface ChannelConnectionCounter {
    ChannelType channelType();
    long countActiveConnections(Long tenantId);
}
```

```java
// core/kernel/port/ChannelConnectionRegistry.java (mới)
public interface ChannelConnectionRegistry {
    List<ChannelConnectionCounter> counters();
}
```

Mỗi spoke tạo 1 implementation, vd:

```java
// spokes/facebook/connection/FacebookChannelConnectionCounter.java (mới)
@Component
public class FacebookChannelConnectionCounter implements ChannelConnectionCounter {
    private final FacebookConnectionRepository repo;
    public ChannelType channelType() { return ChannelType.FACEBOOK; }
    public long countActiveConnections(Long tenantId) { ... }
}
```

Tương tự: `ZaloChannelConnectionCounter`, `InstagramChannelConnectionCounter` (có thể gộp trong `SocialChannelConnectionCounter` switch theo channel), `Shopee/Lazada/TikTok` trong marketplace.

`PackageLimitValidationService` inject `ChannelConnectionRegistry` thay vì 3 repositories — xóa toàn bộ import `spokes.*`.

**Lưu ý**: `ChannelType` enum hiện nằm ở đâu cần kiểm tra — nếu đang ở `spokes.*` thì move enum sang `core.kernel.port` hoặc `shared.constants` trước.

### Bước 1.2 — `core/customer` (2 files)

`CustomerService.java`, `CustomerLegacyMapper.java` — kiểm tra import spokes nào (có thể là facebook/social profile mapping). Tương tự: định nghĩa port `CustomerChannelProfileGateway` trong `core.customer.port`, spokes implement.

### Bước 1.3 — `core/penny` (5 files)

- `routing/ProviderSelector.java` + `routing/dto/ProviderSelection.java` — đang reference `spokes.pennyllm`? Kiểm tra: nếu pennybot là LLM provider adapter thì định nghĩa `LlmProviderPort` trong `core.penny.providers.port`, `spokes.pennyllm` implement.
- `providers/adapters/ChatbotProviderWrapper.java` — wrapper gọi chatbot API; nếu nó gọi `spokes.facebook` outbound thì chuyển call qua port `MessageChannelGateway` trong core.
- `core/config/PennyConfig.java` — config class import spokes? Có thể đang reference bean class; chuyển sang `@ConditionalOnClass` hoặc interface.
- `service/PennyBotCrudService.java` — kiểm tra import cụ thể.

### Bước 1.4 — Xóa freeze

Sau khi 8 files sạch: bỏ `.freeze(true)` ở `coreIndependentOfSpokes`, regenerate `archunit_store`.

**Tiêu chí hoàn tất (đã đạt)**: `ArchitectureTest` pass không freeze và `core → spokes` = 0.

**Rủi ro**: 
- Circular dependency khi spokes implement port của core mà core service lại được spokes dùng — kiểm tra bằng `./gradlew compileJava` sau mỗi bước
- `PackageLimitValidationService` được gọi trong transaction — đảm bảo port call không phá transaction boundary (counter chỉ đọc, OK)

---

## Phase 2 — Tách `tenant.kernel` (2-3 ngày)

**Mục tiêu**: giảm blast radius của `core.tenant` (108 files, 192 importers).
**Trạng thái triển khai (`2026-12-30`, commit `4793a6c0`–`dd46cb64`)**: `core.kernel` chỉ giữ phần thuần hạ tầng/SPI (`TenantContext`, `BaseTenantEntity`, `TenantContextFilter`, exceptions, cache, metrics, logging, gRPC, security, messaging, `port`) và đạt **`0` import domain** (được khóa bởi rule `kernelIndependentOfCoreDomains`). Các class phụ thuộc domain (`TenantPermissionValidator`, `TenantAccessGuard`, `TenantSecurityEvaluator`, `TenantContextInterceptor`) nằm tại `core.tenant.guard`; `CacheWarmer` nằm tại `com.chatbot.config`. `core.tenant` giảm từ `108` → **`82`** files.
Các bước 2.1–2.4 bên dưới là kế hoạch ban đầu, không phải việc cần làm tiếp. Lưu ý: các guard phụ thuộc domain hiện nằm ở `core.tenant.guard`, không chuyển tất cả vào `core.kernel.tenant`; trạng thái đích ban đầu “60–70 files” cũng không còn là mục tiêu vì `core.tenant` hiện có 105 files và giữ cohesion.

### Bước 2.1 — Phân loại file trong `core/tenant`

Chạy script liệt kê theo sub-package hiện có:

```
core/tenant/
├── controller/ service/ repository/ model/ dto/ mapper/   ← domain
├── guard/ infra/ security/                                 ← kernel (context, filter, interceptor)
├── grpc/ event/ scheduler/ config/                         ← infra
└── port/ (mới, từ Phase 1)
```

### Bước 2.2 — Move kernel sang `core/kernel/tenant`

Tạo package mới `com.chatbot.core.kernel.tenant` chứa:
- `TenantContext` (ThreadLocal)
- `TenantContextInterceptor` / filter
- `TenantAccessGuard`, `TenantSecurityEvaluator`
- `BaseTenantEntity` (nếu chỉ là infra concern)

**Lý do đặt trong `core.kernel` thay vì `shared`**: kernel này phụ thuộc JPA/Spring và domain tenant — `shared` phải là pure kernel (Phase 4 mới dọn shared). `core.kernel` là "platform services trong core" — mọi domain được dùng, không domain nào bị kernel phụ thuộc ngược.

### Bước 2.3 — Update imports hàng loạt

```bash
# ví dụ
grep -rl "com.chatbot.core.tenant.infra.TenantContext" backend/src/main/java | xargs sed -i 's/com.chatbot.core.tenant.infra.TenantContext/com.chatbot.core.kernel.tenant.TenantContext/g'
```

~192 files import tenant — đa số chỉ cần `TenantContext`/`TenantAccessGuard`, mechanical replace được.

### Bước 2.4 — Thêm ArchUnit rule mới

```java
// kernel không phụ thuộc domain cụ thể (chỉ được phụ thuộc shared + jpa)
noClasses().that().resideInAPackage("..core.kernel..")
    .should().dependOnClassesThat()
    .resideInAnyPackage("..core.tenant..", "..core.penny..", "..core.payment..", ...)
```

**Hoàn tất**: tenant profile/professional/gRPC đã tách; kernel thuần ở `core.kernel`, guard phụ thuộc tenant ở `core.tenant.guard`. Không tiếp tục theo tiêu chí 60–70 files của kế hoạch ban đầu.

**Rủi ro**: 
- `TenantAccessGuard` có thể đang được tenant service dùng → nếu guard move sang kernel mà kernel không được depend tenant domain, phải kiểm tra guard có import tenant entity không. Nếu có, tách guard làm 2 phần: pure check (kernel) + audit write (tenant service)
- Flyway/entity scan: `@Entity` move package vẫn được scan nếu basePackages đúng — kiểm tra `application.yml` `spring.jpa` / auto-config

---

## Phase 3 — Dọn `shared/` về đúng kernel (3-4 ngày)

**Mục tiêu**: `shared/` chỉ chứa code không depend `core`/`spokes`.
**Trạng thái triển khai (`2026-12-27`)**: đã move `address`/`location` sang `core/address`/`core/location`, messenger sang `core/message/messenger`, infrastructure sang `core/kernel/infrastructure`, security/grpc sang `core/kernel/security`/`core/kernel/grpc`, messaging sang `core/notification/messaging`, và exception handler sang `core/kernel/exceptions`. Regenerate import scan: không còn file trong `shared/` import trực tiếp `core.*`/`spokes.*`; ArchUnit shared rules pass.
Các bước 3.1–3.3 tiếp theo là checklist lịch sử, đã hoàn tất; không còn 10 file cần audit hay freeze cần xóa. `shared/` hiện có 33 file và các rule `shared → core/spokes` pass.

### Bước 3.1 — Audit 10 files `shared → core`

```bash
grep -rln "com.chatbot.core\." backend/src/main/java/com/chatbot/shared
```

Phân loại từng file:
- **Transport/DTO thuần** (chỉ import `core.*.dto` hoặc constant) → giữ, hoặc move DTO về shared
- **Chứa business rule** → move về domain tương ứng trong `core/`

### Bước 3.2 — Move domain packages ra khỏi shared

| Package | Hành động |
|---|---|
| `shared/address` | → `core/address` (là domain: address book của customer/tenant) |
| `shared/location` | → `core/location` hoặc merge vào `core/address` |
| `shared/messaging` | Audit: nếu là Kafka/queue wrapper thuần → giữ; nếu chứa routing rule → về `core/message` |
| `shared/messenger` | Tương tự — kiểm tra import `core.*` |
| `shared/saga` | Nếu là saga orchestration framework thuần → giữ; nếu gắn domain → về `core/` |

### Bước 3.3 — Xóa freeze `sharedIsKernel`

Sau khi shared sạch: bỏ `.freeze(true)`, regenerate store.

**Tiêu chí hoàn tất (đã đạt)**: `shared → core/spokes` = 0, được xác nhận bởi import scan và ArchUnit.

---

## Phase 4 — Siết sub-domain trong package lớn (tuần tự, mỗi package 1 PR)

Không move package — chỉ chặn cross-import giữa sub-domain bằng ArchUnit.
**Trạng thái triển khai (`2026-12-30`)**: các baseline rules cho Penny, Payment, Tenant và webchat đang **active không freeze** (không còn `archunit_store/`). `core.payment` đã đảo sạch chiều ngược (`BankPaymentPort`, `PackageUpgradePaymentPort`, `PaymentContextService` → `common.context`); `core.penny` đã chuyển 5 document/text services từ `service/` sang `kb/` (`service/` còn 10 files).
**Đối chiếu hiện tại (`2027-01-02`)**: các rule đang có trong `ArchitectureTest` gồm Penny (4 + `pennyIndependentOfTenant`), Payment (2), tenant profile/professional (nested dưới tenant), webchat, `coreAndSpokesIndependentOfConfig`, `userIndependentOfMembership`, `userIndependentOfIdentity`, `userIndependentOfPayment`, `userIndependentOfTenant`, `paymentIndependentOfTenant`, `tenantIndependentOfTenantGrpc`, `tenantControllersDoNotDependOnMessagePersistence`, `tenantIndependentOfMessage`, `tenantIndependentOfMembership`, `membershipIndependentOfMessage`, `messageIndependentOfNotification`, `messageIndependentOfWebchat`, `addressIndependentOfTenant`, `addressIndependentOfUser`, `aiIndependentOfTenant`, `customerIndependentOfTenant` và `tenantGrpcIndependentOfIdentity`; không có rule `messageSubDomainIsolation`. `tenantSubDomainIsolation` giữ profile không phụ thuộc professional trong package hierarchy mới. Tất cả 37 rules pass, 0 freeze.

### Bước 4.1 — `core.penny` (144 files hiện tại)

Sub-domain `rules`, `kb`, `escalation`, `providers` đã được cô lập bằng 4 rule active; `service/` còn 10 files sau khi chuyển document/text services sang `kb/`. Penny vẫn có coupling nội bộ ngoài các boundary này; xử lý theo ưu tiên ở mục 4, không dùng freeze.

### Bước 4.2 — `core.payment` (122 files hiện tại)

Sub-domain: `transaction`, `invoice`, `gateway`, `merchant`, `plan`, `common`. Tương tự Phase 4.1 — rule `payment.transaction` không depend `payment.invoice` trực tiếp (phải qua event/service port).
**Tiến triển (`2026-12-28`)**: đã thêm `payment.transaction.port.RefundInvoiceUpdater` và `payment.invoice.InvoiceRefundUpdater`; `PaymentRefundService` không còn import `payment.invoice` repository/model. Targeted refund test và full suite pass.
**Tiến triển tiếp theo (`2026-12-28`)**: thêm `PaymentGatewayPort` và `PaymentPlanPort`; `SimplePaymentService`, `DepositMapper`, `SimplePaymentController` không còn import concrete gateway/plan subdomain. Payment targeted suite 33 suites / 142 tests pass.
**Trạng thái hiện tại**: hai rule Payment đang active, gồm `transaction → các subdomain` và cấm `plan/gateway/invoice` truy cập transaction internals ngoài adapter. Không còn việc phase này đang chờ bật rule.

### Bước 4.3 — `core.message` (122 files hiện tại)

Package `decision` cũ đã được merge vào `store.takeover` (hoàn tất `2026-12-28`); hiện `store` có 100 files. Không có rule `messageSubDomainIsolation`; các boundary message độc lập với notification và webchat hiện được khóa bằng rule riêng.

### Bước 4.4 — `core.tenant` domain còn lại

Kế hoạch ban đầu dự kiến đánh giá tenant domain khoảng 60 files và kiểm tra overlap membership.
**Hoàn tất (`2026-12-28`)**: overlap thực tế nhỏ — membership domain đã nằm ở `core.membership`; chỉ có DTO mồ côi ở `tenant.dto`. Đã move: `BulkInvitationRequest` → `membership.dto`, `InvitationResponse`(minimal email/status) → `membership.dto.BulkInviteResult` (tránh trùng tên với `membership.dto.InvitationResponse`). Đồng thời move authz kernel: `TenantPermissionValidator` → `core.kernel.tenant`, `TenantException` + `InsufficientPermissionException` → `core.kernel.tenant.exception` (validator được ~40 files ở spokes/core dùng — đúng chất kernel). Tenant + membership + kernel.tenant + ArchitectureTest pass.
**Cập nhật vị trí hiện tại**: các guard phụ thuộc tenant, gồm `TenantPermissionValidator`, hiện ở `core.tenant.guard`; membership data/authorization/cleanup được truy cập qua tenant-owned ports. `TenantMembershipController` trong membership giữ các endpoints cũ; `TenantController` không phụ thuộc membership. Boundary được khóa bởi `tenantIndependentOfMembership`; profile/professional nằm trong `core.tenant.profile`/`core.tenant.professional` và được kiểm soát bởi `tenantSubDomainIsolation`. `core.tenant` hiện có 105 files.

---

## Phase 5 — Dọn dẹp nhỏ (mỗi mục 1 PR nhỏ)

| # | Việc | Files ảnh hưởng |
|---|---|---|
| 5.1 | Consolidate webchat: `core/webchat` (domain) + `spokes/webchat` (adapter) + `core/message/store/takeover/websocket` (transport, đã move từ `decision`) — định nghĩa rõ: connection/widget config ở `core.webchat`, WS transport ở `core.message`, public widget API ở `core.webchat` và adapter transport ở `spokes.webchat` | ~15 files — **hoàn tất (`2026-12-28`)**: boundary đúng sẵn, `WebChatChannelConnectionCounter` move vào `webchat.service`, không move public API |
| 5.2 | Rename `spokes.pennybot` → `spokes/pennyllm` để phân biệt với `core.penny` | 6 files + imports — **đã hoàn tất (`2026-12-27`)** |
| 5.3 | Move infra ra khỏi core: `core.cache`, `core.logging`, `core.metrics`, `core.grpc` → `core/kernel/*`; giữ `core.app` và `core.config` là domain/service riêng | 18 files — **đã hoàn tất cho cache/logging/metrics/gRPC (`2026-12-27`)** |
| 5.4 | Fix lint warnings tồn đọng: unused imports và deprecated API; Redis typing đã dùng `RedisCacheTypeValidator` allowlist | ~7 files — **sweep hoàn tất (`2026-12-28`)**: xóa ~90 unused imports (main + test), `DefaultTyping.EVERYTHING` còn lại là pattern đúng với validator allowlist |

---

## Phase 6 — Verify tổng thể

**Trạng thái triển khai (`2026-12-30`)**:
- **Đối chiếu hiện tại (`2027-01-02`)**: `./gradlew test --no-daemon` **BUILD SUCCESSFUL — 1.617 tests, 0 failures, 0 errors, 0 skipped**. `37/37` ArchUnit rules pass trong cùng suite.
- `ArchitectureTest`: **`17/17` rules pass, `0` freeze** (`./gradlew test --tests 'com.chatbot.architecture.*' --no-daemon`, `BUILD SUCCESSFUL in 36s`).
- `./gradlew build -x test`: **BUILD SUCCESSFUL**.
- `./gradlew test --no-daemon`: **BUILD SUCCESSFUL — 349 suites, 1.553 tests, 0 failures, 0 errors, 0 skipped**.
- Webchat core/adapter suites: **23 tests pass**.
- Sau khi move `cache/logging/metrics/gRPC` vào `core/kernel`, full suite rerun: **349 suites, 1.553 tests, 0 failures, 0 errors, 0 skipped**.
- Sau khi fix 2 vi phạm `spokes→spokes`, full suite rerun: **349 suites, 1.553 tests, 0 failures, 0 errors, 0 skipped**.
- Boot smoke với PostgreSQL/Redis Docker thật: **application started**, Flyway/Hikari 6 database beans và Redis PubSub initialized, Tomcat started trên port 18080.
- Chi tiết actuator: database và Redis UP; tổng health DOWN vì Botpress API `localhost:3001` không chạy. Đây là dependency optional tại lần smoke, không phải lỗi JPA/package wiring.
- `git diff --check`: sạch.
- Phase 5.3 đã hoàn tất cho cache/logging/metrics/gRPC; `core.app` và `core.config` vẫn domain/service hợp lệ trong core.

**Đối chiếu tenant trước khi xử lý identity/user (`2027-01-01`, worktree dựa trên `d40b08ea`)**: chạy ArchitectureTest cùng test tenant/message data ports, tenant membership authorization/cleanup/data, `TenantMembershipControllerValidationTest`, `TenantPackageServiceTest`, `TenantServiceTest` và `TenantServiceIntegrationTest`; khi đó **24/24 ArchUnit rules và 135 test chọn lọc pass**, `BUILD SUCCESSFUL`. Test xác nhận API transfer ownership giữ validation; event owner được phát trong transaction tenant; membership authorization giữ policy owner/editor; adapters giữ thứ tự cleanup, mapping dữ liệu/trạng thái và thứ tự active tenant. Quét source không còn import `com.chatbot.config` từ `core`/`spokes`, membership từ `core.user` hoặc `core.tenant`, message từ `core.tenant`/`core.membership`; tenant gọi membership qua ports, membership routes được sở hữu bởi membership controller.
**Đối chiếu bổ sung identity/user (2027-01-01)**: `ArchitectureTest` và các test chọn lọc identity, user, tenant authorization/gRPC, AI security đều pass (**25/25 ArchUnit rules**). `core.user` không còn import `core.identity`; `SystemRole`/`UserNotFoundException` thuộc user, các controller user dùng `AuthenticatedUserPrincipal`, còn `CustomUserDetails` triển khai contract này. MockMvc validation test đã đăng ký `AuthenticationPrincipalArgumentResolver` để mô phỏng principal resolution của Spring Security.
**Đối chiếu bổ sung tenant/user (2027-01-01)**: chạy `ArchitectureTest`, user controller authorization/validation/status contracts, `TenantPermissionValidatorTest`, `TenantPackageServiceTest`, `IdentityGrpcServiceTest` và `GrpcIntegrationExceptionTest`; tất cả test chọn lọc pass (**26/26 ArchUnit rules**). `core.user` không còn import `core.tenant`; tenant operations đi qua user-owned ports và tenant adapters. Exception gRPC dùng chung được chuyển sang kernel, giữ nguyên `INTEGRATION_ERROR`. Lần xác minh này không chạy full suite.
**Đối chiếu bổ sung tenant profile (2027-01-01)**: `tenantprofile`/`tenantprofessional` đã được đổi package thành `core.tenant.profile`/`core.tenant.professional`, cập nhật `TenantHubConfig` entity/repository scan và import trong call sites/tests. Giữ nguyên bảng/quan hệ JPA hai chiều và API; targeted migration tests cùng `ArchitectureTest` pass (**26/26 rules**). `TenantServiceGrpcImplTest` được làm độc lập khỏi SecurityContext rò từ test khác. Lần xác minh này không chạy full suite.
**Đối chiếu bổ sung message/notification (2027-01-01)**: message gọi notification qua `MessageNotificationPort`; `MessageNotificationAdapter` nằm trong notification và chuyển tiếp tới websocket/email/Slack services. Không còn import `core.notification` trong production source của message; còn chiều `notification → message`. ArchitectureTest (**27/27 rules**), 3 test `TakeoverWebSocketHandlerSecurityTest` và 3 test `NotificationWebSocketHandlerTest` pass; Gradle `test` chọn lọc báo `BUILD SUCCESSFUL`. Không chạy full suite.
**Đối chiếu bổ sung message/webchat (2027-01-01)**: `ChannelMessengerRouter` không còn import `core.webchat`; `WebChannelAdapter` triển khai lookup qua `ChannelAdapter.supportsConnection`, Facebook vẫn là fallback. ArchitectureTest (**28/28 rules**), 2 test router mới và test `WebChannelAdapterTest` pass; lần xác minh này không chạy full suite.
**Đối chiếu bổ sung address/tenant (2027-01-01)**: address không còn import `core.tenant`; tenant lookup, quyền đọc/ghi và current user ID đi qua `TenantAddressAccessPort`, adapter triển khai trong tenant. Lấy user ID vẫn gọi `TenantPermissionValidator.getCurrentUser()` để giữ cách tra cứu user hiện hành. ArchitectureTest (**29/29 rules**) cùng AddressController authorization, TenantAddressAccessAdapter và TenantService tests pass. Full suite chưa chạy.
**Đối chiếu bổ sung address/user (2027-01-01)**: quét production source xác nhận `core.address` không còn import `core.user`; chiều `core.user → core.address` còn do UserService/DTO sử dụng address. Thêm `addressIndependentOfUser`; ArchitectureTest có 30 rules.
**Đối chiếu bổ sung AI/tenant (2027-01-01)**: `AiSuggestionController` và `SentimentController` dùng AI-owned `AiTenantAccessPort`; `AiTenantAccessAdapter` trong tenant chuyển tiếp membership/owner/editor checks tới `TenantPermissionValidator`. Authorization behavior được giữ nguyên; `aiIndependentOfTenant` được thêm và ArchitectureTest (**31/31 rules**), `AiControllerSecurityTest` cùng `AiTenantAccessAdapterTest` pass. Full suite chưa chạy.
**Đối chiếu bổ sung customer/tenant (2027-01-01)**: customer không còn import `core.tenant`; membership checks và audit chuyển qua `CustomerTenantAccessPort`/`CustomerAuditPort` do customer sở hữu, tenant adapters vẫn gọi validator và async audit service hiện có. ArchitectureTest (**32/32 rules**), `CustomerControllerSecurityTest`, `CustomerProfileServiceTest`, `FollowUpServiceTest`, `CustomerImportFormulaTest` và hai adapter tests pass. Full suite chưa chạy.
**Đối chiếu bổ sung identity/tenantgrpc (2027-01-01)**: tenantgrpc không còn import identity; `GrpcAuthInterceptor` gọi `GrpcUserAuthenticator`, identity adapter giữ nguyên JWT extraction, user lookup và token validation; context principal vẫn cung cấp user/username/authorities cho tenant/app gRPC. ArchitectureTest (**33/33 rules**), `IdentityGrpcUserAuthenticatorTest`, `TenantServiceGrpcImplTest` và `AppServiceGrpcAuthTest` pass. Identity → tenantgrpc vẫn là dependency một chiều qua Tenant gRPC client/protocol; full suite chưa chạy.
**Đối chiếu bổ sung user/payment (2027-01-01)**: user không còn import payment `Package`; `UserTenantPackagePort.PackageSummary` là contract do user sở hữu, tenant adapter ánh xạ từ entity và giữ nguyên các trường response/fallback API. Thêm/áp dụng `userIndependentOfPayment`; ArchitectureTest (**34/34 rules**), `UserControllerAuthorizationTest` và `UserTenantPackageAdapterTest` pass. Payment → user còn một chiều; full suite chưa chạy.
**Đối chiếu bổ sung tenant/tenantgrpc (2027-01-01)**: `GrpcTestController` chuyển sang `core.tenantgrpc.controller`, giữ route `/api/tenant/grpc-test/**` và profile dev/test; production source của tenant không còn import tenantgrpc. Thêm `tenantIndependentOfTenantGrpc`; ArchitectureTest (**35/35 rules**) và `TenantServiceGrpcImplTest` pass. Tenant gRPC implementation vẫn phụ thuộc tenant theo một chiều; full suite chưa chạy.
**Đối chiếu bổ sung payment/tenant (2027-01-01)**: payment không còn Java/SpEL dependency trực tiếp tới tenant. `PaymentTenantAccessPort` và `PaymentTenantPackagePort` do payment sở hữu; tenant adapters tiếp tục delegate owner authorization, package lookup và package upgrade tới services/guards hiện có. Thêm `paymentIndependentOfTenant`. ArchitectureTest (**36/36 rules**) cùng Payment Analytics/Invoice/Merchant authorization, payment controller contract/SSE, package-upgrade service và hai adapter tests pass. Tenant → payment còn một chiều; full suite chưa chạy.
**Đối chiếu bổ sung penny/tenant (2027-01-02)**: Penny không còn Java import trực tiếp tới tenant. Access, directory, package-limit và audit contracts do Penny sở hữu; tenant adapters chuyển tiếp tới guards/services hiện có. `PackageLimitValidationService` không còn import Penny repository; tenant adapter duy nhất truy cập `PennyBotRepository` để đếm chatbot active. Thêm `pennyIndependentOfTenant`. ArchitectureTest (**37/37 rules**) và tập test Penny/tenant chọn lọc pass.
**Trạng thái Phase 6 (`2027-01-02`)**: full suite hiện tại chạy thành công bằng `./gradlew test --no-daemon` — **1.617 tests, 0 failures, 0 errors**, BUILD SUCCESSFUL trong 5m16s. Trong quá trình xác minh phát hiện và sửa hai nhóm fixture test cũ: Facebook outbound fixtures cần `isActive=true`, và Penny `ErrorHandlerTest` cần recovery duration đủ lớn để tránh timing transition sang half-open. Các thay đổi này không thay đổi production logic.

```bash
# 1. ArchUnit sạch hoàn toàn (không freeze)
./gradlew test --tests "com.chatbot.architecture.*"

# 2. Full build
./gradlew build -x test

# 3. Full test suite (hoặc ít nhất các module bị move nhiều)
./gradlew test

# 4. Boot smoke test
./gradlew bootRun &  # check context load, Flyway migrate OK
```

**Tiêu chí ban đầu (đã đạt theo các lần verify được ghi ở trên)**: ArchUnit pass không freeze, tests không regression và ứng dụng boot được. Thời điểm kiểm tra từng loại được ghi rõ trong trạng thái Phase 6.

---

## Thứ tự ưu tiên hiện tại

Các phase 0–5 và ưu tiên 1 đã hoàn tất; ưu tiên 2 đang được triển khai từng boundary. Thứ tự cho phần việc còn lại:

1. Tiếp tục xử lý các cặp import hai chiều còn liệt kê ở mục 3.9 và đánh giá phụ thuộc một chiều `identity → user`, `tenant → user`; các chiều `user → tenant`, `user → membership`, `user → identity`, `tenant → membership` và `tenant → message` đã được đảo chiều qua port/contract.
2. Khi sửa luồng liên quan, giữ boundary mới bằng service/port/DTO và rule phù hợp.
3. Chỉ tách package hoặc Gradle module nếu coupling cản trở ownership, build hay kiểm thử độc lập.

## Metrics theo dõi

| Metric | Thực tế (baseline `2026-12-30`, bổ sung đối chiếu `2027-01-01`) | Mục tiêu sau Phase 6 |
|---|---|---|
| Tổng file Java (`core`/`spokes`/`shared`/`config`/root) | **`1.202`** (`988`/`137`/`33`/`43`/`1`), worktree `2027-01-02` | — |
| Package con trực tiếp dưới `core/` / `spokes/` | **`22`** / **`6`** | — |
| Files `core→spokes` | **0** | 0 |
| Files `shared→core/spokes` | **0** | 0 |
| `spokes→spokes` deps | **0** | 0 |
| `core.kernel→core.<domain>` deps | **0** | 0 |
| `@Transactional` trần trong code nghiệp vụ | **0** *(annotation trần duy nhất là meta-annotation trong `TransactionalWith`)* | 0 |
| `core.tenant` files / importers | **110** / **70** *(source files bên ngoài package import trực tiếp)* | — |
| `core.customer` files / importers | **69** / **9** *(source files bên ngoài package import trực tiếp)* | — |
| `core.message` files / importers | **122** / **40** *(source files bên ngoài package import trực tiếp)* | — |
| `core.membership` files / importers | **36** / **9** *(source files bên ngoài package import trực tiếp)* | — |
| `core.kernel` files / importers | **46** / **207** *(source files bên ngoài package import trực tiếp)* | — |
| `core.user` files / importers | **27** / **41** *(source files bên ngoài package import trực tiếp)* | — |
| `core.ai` files | **18** | — |
| `core.identity` files / importers | **41** / **7** *(source files bên ngoài package import trực tiếp)* | — |
| `core.tenantgrpc` files / importers | **8** / **6** *(source files bên ngoài package import trực tiếp)* | — |
| ArchUnit active / frozen rules | **37** / **0** *(37/37 pass ngày `2027-01-02`; không còn `archunit_store/`)* | 0 frozen |
| `config→spokes` (composition root/health) | 4 imports | Cho phép có chủ đích, tiếp tục xem xét ownership |
| `core/spokes→config` | **0 imports** *(14 cũ: `12` / `2`; đã gỡ và khóa bằng ArchUnit)* | 0 |
| `core.user→core.membership` | **0 imports** *(đã đảo chiều qua `TenantMembershipPort` và khóa bằng ArchUnit)* | 0 |
| `core.user→core.identity` | **0 imports** *(đã đảo chiều qua `AuthenticatedUserPrincipal`; khóa bằng ArchUnit)* | 0 |
| `core.user→core.tenant` | **0 imports** *(authorization và package lookup qua user-owned ports; khóa bằng ArchUnit)* | 0 |
| `core.user→core.payment` | **0 imports** *(package details qua user-owned `PackageSummary`; khóa bằng ArchUnit)* | 0 |
| `core.tenant.controller→message.persistence` | **0 imports** *(public tenant API chuyển sang package sở hữu message; khóa bằng ArchUnit)* | 0 |
| `core.tenant→core.message` | **0 imports** *(GDPR/cleanup services dùng `TenantMessageDataPort`; khóa bằng ArchUnit)* | 0 |
| `core.ai→core.tenant` | **0 imports** *(authorization qua `AiTenantAccessPort`; khóa bằng ArchUnit)* | 0 |
| `core.customer→core.tenant` | **0 imports** *(authorization/audit qua customer-owned ports; khóa bằng ArchUnit)* | 0 |
| `core.tenantgrpc→core.identity` | **0 imports** *(authentication qua tenantgrpc-owned `GrpcUserAuthenticator`; khóa bằng ArchUnit)* | 0 |
| `core.tenant→core.tenantgrpc` | **0 imports** *(gRPC test controller chuyển sang tenantgrpc; khóa bằng ArchUnit)* | 0 |
| `core.payment→core.tenant` | **0 imports** *(access/package behavior qua payment-owned ports và tenant adapters; khóa bằng ArchUnit)* | 0 |
| `core.penny→core.tenant` | **0 imports** *(access/directory/limit/audit qua Penny-owned ports; khóa bằng ArchUnit)* | 0 |
| `core.tenant→core.membership` | **0 imports** *(toàn package bị khóa bằng `tenantIndependentOfMembership`)* | 0 |
| Tenant authorization/cleanup → `core.membership` | **0 imports** *(guard, validator và cleanup dùng port tenant-owned; khóa bằng ArchUnit)* | 0 |
| `core.membership→core.message` | **0 imports** *(Agent provisioning nhận lifecycle events trong message module; khóa bằng ArchUnit)* | 0 |
| `core.message→core.notification` | **0 imports** *(message-owned port và notification adapter; khóa bằng ArchUnit)* | 0 |
| `core.message→core.webchat` | **0 imports** *(router dispatch qua ChannelAdapter SPI; khóa bằng ArchUnit)* | 0 |
| `core.address→core.tenant` | **0 imports** *(tenant lookup/access qua address-owned port; khóa bằng ArchUnit)* | 0 |
| `core.address→core.user` | **0 imports** *(current-user lookup qua address-owned port; khóa bằng ArchUnit)* | 0 |
| Gradle projects | **1** | Tách module khi có nhu cầu độc lập |

Importer được tính là số Java production source files **nằm ngoài package đích** có `import` tường minh vào package đó; một file chỉ được đếm một lần cho mỗi package. Vì vậy số liệu hiện tại có thể khác baseline cũ do code thay đổi và cách đếm được chuẩn hóa.
