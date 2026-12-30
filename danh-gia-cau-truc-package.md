# Đánh giá cấu trúc package hiện tại

> Ngày lập: 2026-12-27 (cập nhật đối chiếu code: `2026-12-30`, commit `33e6a637`)
> Phạm vi: `backend/src/main/java/com/chatbot/**` — **1.152 file Java**
> - 3 tầng kiến trúc sau refactor: `core` 937 / `spokes` 135 / `shared` 33 (= 1.105)
> - Ngoài 3 tầng: `com.chatbot.config` 46 files + `ChatbotApplication.java` 1 file (= 47)

---

## 1. Kiến trúc tổng thể

Chia 3 tầng theo mô hình **hub-and-spoke**:

| Tầng | Package | Vai trò |
|---|---|---|
| Domain | `core/` — **24** package con trực tiếp | tenant, tenantprofile, tenantprofessional, tenantgrpc, message, payment, penny, customer, routing, training, identity, membership, user, kernel, address, location... |
| Adapter | `spokes/` — **6** package con trực tiếp | facebook, minio, social, marketplace, pennyllm, webchat |
| Kernel | `shared/` — 33 files còn lại | exceptions, dto, utils, constants, model, storage, saga |

> Số package đếm theo thư mục con trực tiếp dưới mỗi tầng (không tính sub-package lồng sâu).

Mỗi domain theo convention `controller/service/repository/model/dto/mapper` nhất quán. Multi-DB tách `transactionManager` per domain — phù hợp hướng microservice-in-monolith.

### Quy mô từng package (số file Java)

| Files | Package |
|---|---|
| 139 | `core.penny` |
| 120 | `core.payment` |
| 115 | `core.message` |
| 93 | `spokes.facebook` |
| 82 | `core.tenant` |
| 67 | `core.customer` |
| 54 | `core.routing` |
| 50 | `core.training` |
| 46 | `config` |
| 42 | `core.identity` |
| 40 | `core.kernel` |
| 33 | `shared` |
| 32 | `core.membership` |
| 30 | `core.app` |
| 26 | `core.analytics` |
| 23 | `spokes.minio` |
| 21 | `core.user` |
| 20 | `core.config` |
| còn lại | < 20 files/package (`ai` 17, `license` 16, `notification` 16, `webchat` 13, `address` 10, `tenantprofile` 7, `tenantprofessional` 7, `marketplace`/`pennyllm`/`social` 6, `location` 5, `tenantgrpc` 5, `presence` 3, `spokes.webchat` 1) |

---

## 2. Điểm mạnh

- **Phần lớn spokes phụ thuộc đúng chiều vào core**: `spokes.minio`→8 files, `spokes.pennyllm`→4, `spokes.social`→2, `spokes.marketplace`→2, `spokes.webchat`→1
- **Ngoại lệ**: `spokes.facebook` có **93 files** — không hề "mỏng"; adapter này đang giữ cả connection, webhook, outbound, token và user processing. Cần xem xét tách nhỏ hoặc chấp nhận nó là spoke lớn nhất
- Phần lớn `core.*` là hub được import nhiều — cho thấy phân chia domain hợp lý (số file import từ ngoài tính tại `2026-12-30`, commit `33e6a637`):
  - `core.kernel` (`core.kernel.tenant` chiếm `177`): **189** files import
  - `core.tenant`: **107** files import *(tăng lại từ `56` do `TenantPermissionValidator`/`TenantAccessGuard`/`TenantSecurityEvaluator`/`TenantContextInterceptor` chuyển về `core.tenant.guard` để `core.kernel` đạt `0` import domain — vẫn giảm mạnh so với `192` ban đầu)*
  - `core.message`: **46**
  - `core.user`: **37**
  - `core.identity`: **16**
  - `core.membership`: **15**
  - `core.notification`: **13**
  - `core.penny`: **12**
  - `core.payment`: **11**
  - `core.tenantprofile` / `core.tenantgrpc` / `core.tenantprofessional`: **7** / **4** / **2**
- Convention package con đồng nhất, dễ onboard
- Đã có audit docs per package (`nang-cap-goi-*.md`) — quy trình rà soát hệ thống

---

## 3. Vấn đề phát hiện

### 3.1 `core.tenant` là god-package — rủi ro lớn nhất

- 108 files, bị **192 files** import — mọi thứ phụ thuộc tenant (`TenantContext`, `TenantAccessGuard`, `PackageLimitValidationService`...)
- Vừa là domain (entity/service/repository) vừa là infrastructure (`TenantContext` ThreadLocal, interceptors, filters trong `guard/`, `infra/`)
- Mọi thay đổi nhỏ ở tenant có blast radius toàn hệ thống

**Đề xuất**: tách `tenant.domain` (entity/repo/service) khỏi `tenant.kernel` (TenantContext, guards, filters) — kernel nên nằm ở `shared/security` hoặc `core.kernel` để giảm coupling.
**Trạng thái triển khai (`2026-12-30`, cập nhật cuối ngày)**: tenant kernel đã đảo chiều — `TenantPermissionValidator`/`TenantAccessGuard`/`TenantSecurityEvaluator`/`TenantContextInterceptor` move `core.kernel.tenant` → **`core.tenant.guard`**; `CacheWarmer` move `core.kernel.cache` → **`com.chatbot.config`**. `core.kernel` giờ chỉ còn `TenantContext`, `BaseTenantEntity`, `TenantContextFilter`, exceptions, cache infra, gRPC kernel — **0 import domain**. `core.tenant` giảm `108` → **`82`** files qua 3 bước: extract `profile`/`professional` → `core.tenantprofile`/`core.tenantprofessional` (99→85), `grpc`+`config` → `core.tenantgrpc` (85→82), `port` (ChannelConnection SPI) → `core.kernel.port`. Phần còn lại (dto 22, controller 12, service 12, model 9, exception 7, guard 6, mapper 7, repository 6, scheduler 1) là lõi domain — tách thêm sẽ phá cohesion.

### 3.2 Layering violation: `core → spokes` — đúng 8 files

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

**Fix**: định nghĩa port/interface trong core (vd `ChannelConnectionCounter`, `SocialAccountGateway`), spokes implement. `PackageLimitValidationService` là ví dụ điển hình: cần interface `ChannelConnectionRegistry` trong `core.tenant` hoặc `core.kernel`, mỗi spoke tự implement count theo channel.
**Trạng thái triển khai**: 8 vi phạm đã đảo qua port/adapters; `coreIndependentOfSpokes` là rule ArchUnit active.

### 3.3 Package quá lớn, đa trách nhiệm

- **`core.penny` — 139 files**: `rules`/`kb`/`escalation`/`providers` cách ly sạch qua ArchUnit + `port`; `service/` đã giảm `15` → `10` (5 document/text services move sang `kb/` — `DocumentParsingService`, `DocumentProcessingService`, `TextChunkerService`, `KnowledgeIndexRebuildService`, `VietnameseTextNormalizer`); coupling còn lại ở `core`, `controller`, `routing`, `analytics`
- **`core.payment` — 120 files**: `transaction → *` khóa sạch bằng ArchUnit; **chiều ngược đã fix** — `PaymentContextService` → `common.context`, `BankWebhookController` → `BankPaymentPort` + `TransactionBankPaymentAdapter`, `PaymentPackageUpgradeService` → `PackageUpgradePaymentPort` + `UpgradePaymentSnapshot` + `TransactionPackageUpgradeAdapter`; transaction imports chỉ còn ở adapters được phép
- **`core.message` — 115 files**: `store` (94) đã split `service/` `23` → `16` qua `store.agent` (5 agent services) + `store.webhook` (2 webhook services)
- **`core.tenant` — 82 files**: xem 3.1

### 3.4 `shared/` không phải kernel thuần — vi phạm 2 chiều

`shared/address`, `shared/location`, `shared/messaging`, `shared/messenger`, `shared/saga` — address/location là domain logic hơn là shared kernel.

Đã verify: **10 files trong `shared/` import trực tiếp `core.*`** (đặc biệt `shared/address`, `shared/messenger`) — shared đang phụ thuộc vào domain, ngược với định nghĩa kernel.

**Đề xuất**: 
- Chuyển `shared/address`, `shared/location` về `core/` (vd `core.address`) — chúng là domain, không phải kernel
- Giữ trong `shared/` chỉ những gì thực sự generic và **không import core/spokes**: exceptions, dto, utils, security primitives, grpc base
- `shared/messaging`, `shared/messenger`, `shared/saga` cần audit từng file: cái nào chỉ là transport/DTO thuần thì giữ, cái nào chứa business rule thì đưa về domain tương ứng
**Trạng thái triển khai**: address/location/messenger/messaging/infrastructure/security/grpc/exceptions đã move; shared còn 33 files và rules `shared→core/spokes` pass.

### 3.5 Webchat bị chia 3 nơi

- `core/webchat` (**13** files, đã gồm `WebChatChannelConnectionCounter`) — admin/widget service
- `spokes/webchat` (1 file) — channel adapter
- WebSocket/takeover handling trong `core/message/store/takeover/websocket` (trước là `decision/websocket`)

**Đề xuất**: consolidate về một chỗ — widget connection thuộc `core.webchat`, transport thuộc `core.message` hoặc `spokes.webchat` tùy vai trò.
**Trạng thái triển khai**: đã chốt boundary (Phase 5.1) và active rule `webchatDomainIsolation`.

### 3.6 Naming gây nhầm

- `spokes.pennyllm` (6 files) vs `core.penny` (139 files) — 2 package LLM khác nhau, tên đã được phân biệt
- `core.app`, `core.config` — domain/service vẫn có ownership hợp lệ trong core
- `core.cache`, `core.logging`, `core.metrics`, `core.grpc` đã move sang `core/kernel/*`

### 3.7 Rào chắn dependency (ArchUnit)

Single Gradle module đã có `ArchitectureTest` với **17 rules active, 0 freeze** (không còn thư mục `archunit_store/`):
- `core → spokes`: **0** (`coreIndependentOfSpokes` active).
- `shared → core/spokes`: **0** (`sharedIndependentOfCore`, `sharedIndependentOfSpokes` active).
- `spokes → spokes`: **0** (`6` rules `facebook/minio/social/marketplace/pennyllm/webchatIndependent` active). `social → marketplace` đã tách bằng `ChannelCredentialEncryptionService` trong `core/kernel/security`; `pennyllm → facebook` đã dùng `PennyConnectionPort`.
- Sub-domain isolation active: `pennyRules/Kb/Escalation/ProvidersIsolation`, `paymentSubDomainIsolation` (1 chiều `transaction → *`), `tenantSubDomainIsolation`, `webchatDomainIsolation`.
- `core.kernel → core.<domain>`: **0** — rule `kernelIndependentOfCoreDomains` active; tenant-security classes đã về `core.tenant.guard`, `CacheWarmer` về `com.chatbot.config`, channel SPI về `core.kernel.port`.
- **Ngoại lệ composition root (`config/` → `spokes/`):** 4 imports tại `KafkaConfig`, `FacebookDatabaseConfig`, `LLMHealthIndicator`.

---

## 4. Khuyến nghị theo thứ tự ưu tiên

| Ưu tiên | Việc | Effort | Impact |
|---|---|---|---|
| 1 | Thêm ArchUnit rules chặn `core→spokes`, `spokes→spokes`, `shared→core` | Thấp | Cao — ngăn regression ngay |
| 2 | Tách `tenant.kernel` (context/guard/filter) khỏi tenant domain | Trung bình | Cao — giảm blast radius |
| 3 | Đảo dependency `PackageLimitValidationService` + các core→spokes khác qua port/interface | Trung bình | Cao — đúng hexagonal |
| 4 | Consolidate webchat về 1 chỗ | Thấp | Trung bình |
| 5 | Siết ranh giới sub-domain trong `core.penny`/`payment`/`message` (đã có sub-package, chỉ cần chặn cyclic/cross-import) | Trung bình-Cao | Trung bình |
| 6 | Dọn `shared/` — chuyển address/location về domain | Trung bình | Thấp-Trung bình |
| 7 | Di chuyển infra packages (`core.app/config/grpc/cache/logging/metrics`) ra khỏi core | Trung bình | Thấp |

---

## 5. ArchUnit rules đề xuất

```java
// spokes chỉ phụ thuộc core + shared, không phụ thuộc lẫn nhau
noClasses().that().resideInAPackage("..spokes..")
    .should().dependOnClassesThat().resideInAPackage("..spokes..")
    .allowEmptyShould(true);

// core không phụ thuộc spokes (phải qua port/interface)
noClasses().that().resideInAPackage("..core..")
    .should().dependOnClassesThat().resideInAPackage("..spokes..")
    .allowEmptyShould(true);

// shared là kernel — không phụ thuộc core/spokes
noClasses().that().resideInAPackage("..shared..")
    .should().dependOnClassesThat().resideInAPackage("..core..")
    .allowEmptyShould(true);

noClasses().that().resideInAPackage("..shared..")
    .should().dependOnClassesThat().resideInAPackage("..spokes..")
    .allowEmptyShould(true);
```

Lưu ý: rules trên sẽ fail ngay với 8 vi phạm hiện tại — cần sửa code trước hoặc dùng `.ignoreDependency` tạm thời kèm TODO.

---

## 6. Kết luận

Cấu trúc package đã **hoàn thiện ở mức kiến trúc cốt lõi (~95%)** — hub-and-spoke rõ ràng, domain convention nhất quán, **`18/18` ArchUnit rules active, `0` freeze**, **`0` `@Transactional` trần** trên toàn bộ backend (cập nhật `2026-12-30`, commit `33e6a637`). Đủ sạch để dừng refactor cấu trúc lớn; các điểm nợ nhỏ còn lại chỉ nên xử lý khi đụng tới module tương ứng:

1. **`core.tenant` 82 files (`107` importers)** — đã giảm từ `108` (`192` importers) sau khi tách `tenantprofile`/`tenantprofessional`/`tenantgrpc` và `core.kernel.tenant`/`core.kernel.port`; phần còn lại là lõi domain + `guard/` (6 files), tách thêm sẽ phá cohesion.
2. **Package lớn có sub-domain rõ**: `core.penny` 139 (`rules` 23/`kb` 13/`escalation` 8/`providers` 14 đã isolated, `service` còn 10), `core.payment` 120 (đảo chiều xong qua ports/adapters), `core.message` 115 (`store` 94 — `service` đã `23→16` nhờ `store.agent` & `store.webhook`), `spokes.facebook` 93 (spoke lớn nhất nhưng tách sub-package rõ ràng).
3. **`@Transactional` trần**: **đã sạch `0` toàn backend** (commit `61fd10c7`, xác nhận lại ngày `2026-12-30` — chỉ còn `@TransactionalEventListener` và meta-annotation `TransactionalWith`).
4. ~~**Rule ArchUnit tùy chọn**~~ — **đã thêm** (`2026-12-30`, commit `33e6a637`): `paymentSubDomainsUsePortsNotTransactionInternals` khóa `plan`/`gateway`/`invoice` (trừ `..adapter..`) không import thẳng `transaction.{model,repository,service}`; `InvoicePaymentAdapter` move vào `invoice.adapter`. ArchUnit: **18 rules**.
5. ~~**Dọn nhỏ trong `core.kernel`**~~ — **đã xong** (`2026-12-30`, commit `33e6a637`): 2 dev-only endpoints đổi tên `StructuredLoggingDevController`/`MetricsDevController`, package `*.test` → `*.dev` (chúng là `@RestController` debug endpoints, không phải unit test).
6. **Lint/deprecated Redis typing**: không còn `LaissezFaireSubTypeValidator`; Redis hiện dùng allowlist `RedisCacheTypeValidator`.

*(Phase 5.1 webchat đã hoàn tất boundary và move `WebChatChannelConnectionCounter` vào `core.webchat.service`.)*

---

# Kế hoạch chia lại package

Nguyên tắc xuyên suốt:

- **Không big-bang**: mỗi phase là một PR độc lập, compile + test pass trước khi merge
- **Không đổi behavior**: đây là refactor cấu trúc, không sửa business logic
- **ArchUnit đi trước**: bật rule sau khi vi phạm đã được sửa hoặc freeze bằng `ignoreDependency` có TODO
- **Giữ nguyên API**: controller endpoint, DTO, DB schema không đổi — chỉ di chuyển class và đảo dependency qua interface

---

## Phase 0 — Nền móng: ArchUnit baseline (1-2 ngày)

**Mục tiêu**: có rào chắn tự động trước khi đụng vào code.
**Trạng thái triển khai (`2026-12-27`)**: đã hoàn tất. ArchUnit dependency và `ArchitectureTest` đã được thêm; rule `core→spokes` đã chuyển sang active không freeze sau khi Phase 1 sạch.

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

    // core không phụ thuộc spokes — freeze 8 vi phạm hiện tại
    @ArchTest
    static final ArchRule coreIndependentOfSpokes =
        noClasses().that().resideInAPackage("..core..")
            .should().dependOnClassesThat().resideInAPackage("..spokes..")
            .allowEmptyShould(true)
            .freeze(true);   // ArchUnit freeze: lưu violations.txt, chỉ fail khi THÊM vi phạm mới

    // shared là kernel — không phụ thuộc core/spokes
    @ArchTest
    static final ArchRule sharedIsKernel =
        noClasses().that().resideInAPackage("..shared..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("..core..", "..spokes..")
            .allowEmptyShould(true)
            .freeze(true);   // freeze 10 vi phạm shared→core hiện tại
}
```

`freeze(true)` lưu snapshot vi phạm vào `src/test/resources/archunit_store/` — CI fail nếu có vi phạm **mới**, pass với vi phạm cũ. Đây là cách đưa ArchUnit vào codebase đang nợ kỹ thuật mà không block ngay.

### Bước 0.3 — Verify

```bash
./gradlew test --tests "com.chatbot.architecture.ArchitectureTest"
```

**Done khi**: test pass, `archunit_store/` được commit.

---

## Phase 1 — Đảo dependency `core → spokes` (3-5 ngày)

**Mục tiêu**: 8 files vi phạm → 0, xóa freeze rule.
**Trạng thái triển khai (`2026-12-27`)**: đã hoàn tất cho 8 file vi phạm bằng port/adapters:
- `ChannelConnectionCounter/Registry` cho tenant channel limits.
- `CustomerChannelGateway` cho customer/Facebook.
- `ChatbotProviderPort/Factory` cho Penny.
- `PennyConnectionPort` cho bot/Facebook connections.

### Nguyên tắc

Core định nghĩa **port interface**, spokes implement. Core chỉ biết interface; Spring inject implementation từ spokes.

### Bước 1.1 — `PackageLimitValidationService` (tenant)

File: `core/tenant/service/PackageLimitValidationService.java`

Hiện import trực tiếp:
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

**Done khi**: `ArchitectureTest` pass không freeze, `git grep "import com.chatbot.spokes" backend/src/main/java/com/chatbot/core` = 0.

**Rủi ro**: 
- Circular dependency khi spokes implement port của core mà core service lại được spokes dùng — kiểm tra bằng `./gradlew compileJava` sau mỗi bước
- `PackageLimitValidationService` được gọi trong transaction — đảm bảo port call không phá transaction boundary (counter chỉ đọc, OK)

---

## Phase 2 — Tách `tenant.kernel` (2-3 ngày)

**Mục tiêu**: giảm blast radius của `core.tenant` (108 files, 192 importers).
**Trạng thái triển khai (`2026-12-30`, commit `4793a6c0`–`dd46cb64`)**: `core.kernel` chỉ giữ phần thuần hạ tầng/SPI (`TenantContext`, `BaseTenantEntity`, `TenantContextFilter`, exceptions, cache, metrics, logging, grpc, security, `port`) và đạt **`0` import domain** (được khóa bởi rule `kernelIndependentOfCoreDomains`). Các class phụ thuộc domain (`TenantPermissionValidator`, `TenantAccessGuard`, `TenantSecurityEvaluator`, `TenantContextInterceptor`) nằm tại `core.tenant.guard`; `CacheWarmer` nằm tại `com.chatbot.config`. `core.tenant` giảm từ `108` → **`82`** files.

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

**Done khi**: `core.tenant` chỉ còn domain (entity/service/repo/controller ~60-70 files), kernel ở `core.kernel.tenant`, mọi test pass.

**Rủi ro**: 
- `TenantAccessGuard` có thể đang được tenant service dùng → nếu guard move sang kernel mà kernel không được depend tenant domain, phải kiểm tra guard có import tenant entity không. Nếu có, tách guard làm 2 phần: pure check (kernel) + audit write (tenant service)
- Flyway/entity scan: `@Entity` move package vẫn được scan nếu basePackages đúng — kiểm tra `application.yml` `spring.jpa` / auto-config

---

## Phase 3 — Dọn `shared/` về đúng kernel (3-4 ngày)

**Mục tiêu**: `shared/` chỉ chứa code không depend `core`/`spokes`.
**Trạng thái triển khai (`2026-12-27`)**: đã move `address`/`location` sang `core/address`/`core/location`, messenger sang `core/message/messenger`, infrastructure sang `core/kernel/infrastructure`, security/grpc sang `core/kernel/security`/`core/kernel/grpc`, messaging sang `core/notification/messaging`, và exception handler sang `core/kernel/exceptions`. Regenerate import scan: không còn file trong `shared/` import trực tiếp `core.*`/`spokes.*`; ArchUnit shared rules pass.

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

**Done khi**: `git grep "com.chatbot.core\." backend/src/main/java/com/chatbot/shared` = 0.

---

## Phase 4 — Siết sub-domain trong package lớn (tuần tự, mỗi package 1 PR)

Không move package — chỉ chặn cross-import giữa sub-domain bằng ArchUnit.
**Trạng thái triển khai (`2026-12-30`)**: baseline rules cho Penny, Payment, Message và Tenant đều **active không freeze** (không còn `archunit_store/`). `core.payment` đã đảo sạch chiều ngược (`BankPaymentPort`, `PackageUpgradePaymentPort`, `PaymentContextService` → `common.context`); `core.penny` đã chuyển 5 document/text services từ `service/` sang `kb/` (`service/` còn 10 files).

### Bước 4.1 — `core.penny` (134 files)

Sub-domain hiện có: `routing`, `kb`, `rules`, `providers`, `escalation`, `service`, `core/config`, `controller`...
**Tiến triển (`2026-12-28`)**: đã tạo `penny.port.KnowledgeContextPort`; `providers.llm.SystemPromptBuilderService` không còn import KB service trực tiếp. Direct import giữa rules/kb/escalation/providers đã quét được 0, nhưng Penny freeze vẫn active vì còn coupling giữa repository/model/controller/core và các sub-domain khác. Full suite rerun pass 349 suites / 1.553 tests.
**Tiến triển tiếp theo (`2026-12-28`)**: đã thêm `penny.port.CustomLogicPort`; `PennyMiddlewareEngine` không còn import `penny.rules.CustomLogicEngine`. `PennyMiddlewareEngineTest` và `CustomLogicEngineTest` cùng ArchUnit pass.
**Composition root (`2026-12-28`)**: `PennyConfig.customLogicEngine` trả `CustomLogicPort`; middleware/composition không inject concrete `CustomLogicEngine`. Full suite rerun pass 349 suites / 1.553 tests.

```java
@ArchTest
static final ArchRule pennySubDomains =
    noClasses().that().resideInAPackage("..core.penny.rules..")
        .should().dependOnClassesThat()
        .resideInAnyPackage("..core.penny.providers..", "..core.penny.escalation..");
// + freeze violations hiện tại
```

Sau đó dần đảo các cross-import qua interface trong `core.penny.port`.

### Bước 4.2 — `core.payment` (107 files)

Sub-domain: `transaction`, `invoice`, `gateway`, `merchant`, `plan`, `common`. Tương tự Phase 4.1 — rule `payment.transaction` không depend `payment.invoice` trực tiếp (phải qua event/service port).
**Tiến triển (`2026-12-28`)**: đã thêm `payment.transaction.port.RefundInvoiceUpdater` và `payment.invoice.InvoiceRefundUpdater`; `PaymentRefundService` không còn import `payment.invoice` repository/model. Targeted refund test và full suite pass.
**Tiến triển tiếp theo (`2026-12-28`)**: thêm `PaymentGatewayPort` và `PaymentPlanPort`; `SimplePaymentService`, `DepositMapper`, `SimplePaymentController` không còn import concrete gateway/plan subdomain. Payment targeted suite 33 suites / 142 tests pass.

### Bước 4.3 — `core.message` (108 files)

Sub-domain: `store`, `decision`, `usage`, `grpc`. Kiểm tra `decision` ↔ `store` coupling trước.
**Hoàn tất (`2026-12-28`)**: package `decision` thực chất chỉ chứa takeover/handoff (conversation-state management), không có bot decision logic → merge toàn bộ vào `store.takeover`. `store→decision` chỉ là import `ConversationNotFoundException` (đi cùng package). Rule `messageSubDomainIsolation` đã xóa vì không còn package `decision`. Message + ArchitectureTest pass.

### Bước 4.4 — `core.tenant` domain còn lại

Sau Phase 2, tenant domain ~60 files — đánh giá có cần tách `tenant.membership` (join/invite) ra `core.membership` không (hiện `core.membership` đã tồn tại riêng — kiểm tra overlap).
**Hoàn tất (`2026-12-28`)**: overlap thực tế nhỏ — membership domain đã nằm ở `core.membership`; chỉ có DTO mồ côi ở `tenant.dto`. Đã move: `BulkInvitationRequest` → `membership.dto`, `InvitationResponse`(minimal email/status) → `membership.dto.BulkInviteResult` (tránh trùng tên với `membership.dto.InvitationResponse`). Đồng thời move authz kernel: `TenantPermissionValidator` → `core.kernel.tenant`, `TenantException` + `InsufficientPermissionException` → `core.kernel.tenant.exception` (validator được ~40 files ở spokes/core dùng — đúng chất kernel). Tenant + membership + kernel.tenant + ArchitectureTest pass.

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

**Done khi**: toàn bộ ArchUnit rules pass không freeze, không regression test, app boot được.

---

## Thứ tự merge đề xuất

```
Phase 0 (ArchUnit baseline)
   └─→ Phase 1 (đảo core→spokes)     ─┐
   └─→ Phase 3 (dọn shared)           ─┤ có thể song song, khác package
   └─→ Phase 2 (tenant kernel)        ─┘ phụ thuộc Phase 1 (port interfaces)
            └─→ Phase 4 (sub-domain)   ── tuần tự từng package
                 └─→ Phase 5 (cleanup) ── bất kỳ lúc nào sau Phase 0
```

Phase 1 và Phase 3 độc lập nhau → có thể 2 người/2 PR song song. Phase 2 nên sau Phase 1 vì port interfaces đặt ở `core.kernel`/`core.kernel.port` sẽ move cùng kernel.

## Metrics theo dõi

| Metric | Thực tế (`2026-12-30`, `213ea5b0`) | Mục tiêu sau Phase 6 |
|---|---|---|
| Tổng file Java (`core`/`spokes`/`shared`/`config`/root) | **`1.152`** (`937`/`135`/`33`/`46`/`1`) | — |
| Package con trực tiếp dưới `core/` / `spokes/` | **`24`** / **`6`** | — |
| Files `core→spokes` | **0** | 0 |
| Files `shared→core/spokes` | **0** | 0 |
| `spokes→spokes` deps | **0** | 0 |
| `core.kernel→core.<domain>` deps | **0** | 0 |
| `@Transactional` trần toàn backend | **0** | 0 |
| `core.tenant` files / importers | **82** / **107** *(giảm từ `108` / `192`)* | ~60-85 (giữ cohesion) |
| `core.kernel` files / importers | **40** / **189** (`kernel.tenant`: `177`) | — |
| ArchUnit active / frozen rules | **17** / **0** *(không còn `archunit_store/`)* | 0 frozen |
| `config→spokes` (composition root/health) | 4 imports | Ngoại lệ có chủ đích |
