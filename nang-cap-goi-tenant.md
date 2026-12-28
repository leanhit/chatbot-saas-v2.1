# Kế hoạch sửa lỗi và hoàn thiện gói `com.chatbot.core.tenant`

> Phạm vi rà soát: `backend/src/main/java/com/chatbot/core/tenant/**` (`108` file) và các điểm nối trực tiếp (`core/membership/service/TenantMemberService.java`, `config/CacheConfig.java`).
> Tầm ảnh hưởng: **`174` file** ở hầu hết module khác (`core/message`, `core/customer`, `spokes/facebook`, `core/training`, `core/penny`, `core/membership`, `core/payment`, `spokes/minio`, `core/analytics`, ...) import trực tiếp từ `core.tenant`.
> Ngày lập: 2026-12-23
> Điểm chạm chéo: `core/identity`, `core/membership`, `core/payment`, `core/message`, `shared`, `config/CacheConfig`, `frontend/src/plugins/axios.js`.

---

## 1. Tóm tắt điều hành

`com.chatbot.core.tenant` là **trục multi-tenant xương sống** của toàn dự án. Mọi lỗ hổng ở đây (gRPC bypass, `TenantContext` lệch ID/Key, `TenantContextInterceptor` không kiểm tra membership, `TenantPackageController` nâng gói miễn phí, cache eviction lệch key, xóa vĩnh viễn dữ liệu tài chính/audit khi soft-delete) đều có **blast radius toàn hệ thống**.

Cần xử lý **Phase 1 (P0)** trước tiên vì đang tồn tại các lỗ hổng leo thang đặc quyền, đọc/sửa chéo tenant, bypass thanh toán và mất dữ liệu tài chính/audit.

---

## 2. Danh sách chi tiết các lỗi đã phát hiện

### 2.1 Mức độ Nghiêm trọng (Critical)

#### C-01. Bypass xác thực và thiếu phân quyền trên toàn bộ gRPC Tenant Service
- **Vị trí:**
  - `core/tenant/grpc/GrpcAuthInterceptor.java` (dòng 48–60)
  - `core/tenant/grpc/TenantServiceGrpcImpl.java` (dòng 72–346)
- **Hiện trạng:**
  1. `GrpcAuthInterceptor` chấp nhận token cứng `"health-check-token"` cho **mọi method gRPC** (không giới hạn riêng health check).
  2. Sau khi validate JWT thành công, interceptor **không gán danh tính user vào gRPC `Context` / `SecurityContext`**.
  3. `TenantServiceGrpcImpl` **không kiểm tra quyền** trên bất kỳ RPC nào: `listTenants`, `searchTenants`, `getTenant`, `updateTenant`, `deleteTenant`, `activateTenant`, `suspendTenant`.
- **Tác động:** Bất kỳ client nào **có thể kết nối tới cổng gRPC** và biết `"health-check-token"` (đã nằm trong source), hoặc có JWT user thường, đều có thể liệt kê, sửa, khóa, kích hoạt lại hoặc xóa **bất kỳ tenant nào**. Mã nguồn xác nhận Tenant Hub cấu hình `50053` (`application.properties:273`; `50052` là User Hub), nhưng không tự chứng minh cổng này được phơi ra Internet. `GrpcServerConfig.java:24` default `0`, còn `TenantGrpcClient.java:41` default `50057` — cần chuẩn hóa port mặc định.
- **Cách sửa:**
  - Xóa backdoor `"health-check-token"`; nếu cần health check thì dùng `grpc.health.v1.Health` riêng hoặc allowlist đúng method name `grpc.health.v1.Health/Check` từ mạng nội bộ.
  - Gắn identity/roles (và service-account claim nếu inter-hub) vào `io.grpc.Context` từ `GrpcAuthInterceptor`.
  - Áp dụng kiểm tra quyền (`SYSTEM_ADMIN` / `OWNER` / service identity) trong từng RPC của `TenantServiceGrpcImpl` và ủy quyền qua `TenantService` thay vì sửa trực tiếp `tenantRepository`.
  - Giới hạn `size` tối đa trong `listTenants`/`searchTenants` (ví dụ `1..100`) để chống DoS.

#### C-02. Tự nâng cấp gói cước miễn phí (bypass thanh toán)
- **Vị trí:** `core/tenant/controller/TenantPackageController.java` (dòng 186–213)
- **Hiện trạng:** Endpoint `POST /api/v1/tenant-packages/upgrade-my-package?packageId=...` chỉ kiểm tra `isAdminOrOwner(tenantId, currentUserEmail)` rồi gọi thẳng `tenantPackageService.upgradeTenantPackage(tenantId, packageId)` mà **không có bất kỳ xác minh thanh toán hay kiểm tra gói đích là gói miễn phí**.
- **Tác động:** Mọi tenant `OWNER` có thể tự nâng lên `pro`, `business`, `enterprise` miễn phí vô hạn.
- **Xác minh sử dụng:** Grep toàn bộ `backend/src/`, `frontend/src/`, `docs/` **không có caller nào** gọi `upgrade-my-package` (frontend chỉ gọi `GET /v1/tenant-packages/current` tại `frontend/src/api/tenantApi.js:45`). Endpoint này cũng **không dùng để test thanh toán** vì bỏ qua toàn bộ `SimplePayment`, `Invoice`, `UserBalanceEntry`, `PaymentCompletedEvent`, SSE và webhook. Muốn test thanh toán đúng luồng thì dùng `POST /api/simple-payment/test/simulate-payment` (`SYSTEM_ADMIN`, bật bằng `simplepayment.payment.simulation-enabled=true`) hoặc `POST /api/webhooks/simple-payment/bank`.
- **Cách sửa:**
  - Gỡ bỏ endpoint `upgrade-my-package` (nếu admin cần cấp gói thủ công thì đã có `POST /api/v1/tenant-packages/upgrade/{tenantId}`), hoặc chỉ cho phép chuyển sang gói có `isFree() == true` và từ chối mọi gói trả phí.
  - Mọi nâng cấp gói trả phí bắt buộc đi qua luồng thanh toán (`SimplePaymentService` → `PaymentPackageUpgradeService` sau khi `COMPLETED`).

#### C-03. Truy cập chéo tenant ở `TenantProfileController`, `TenantProfessionalController`, `TenantPackageController`, `TenantApiKeyController`, `TenantWebhookController`
- **Vị trí:**
  - `core/tenant/guard/TenantContextInterceptor.java` (dòng 42–67)
  - `core/tenant/profile/controller/TenantProfileController.java` (dòng 58–67)
  - `core/tenant/professional/controller/TenantProfessionalController.java` (dòng 28–37)
  - `core/tenant/controller/TenantPackageController.java` (dòng 65–77, 112–129, 152–165, 243–255)
  - `core/tenant/controller/TenantApiKeyController.java` (dòng 27–46)
  - `core/tenant/controller/TenantWebhookController.java` (dòng 29–71)
  - `core/tenant/controller/AuditLogController.java` (dòng 34–60)
- **Hiện trạng:**
  1. `TenantContextInterceptor` set `TenantContext` theo header `X-Tenant-Key` **mà không kiểm tra user hiện tại có thuộc tenant đó không**.
  2. `resolveTenantForRead()` ở `TenantProfileController` và `TenantProfessionalController` chỉ so `TenantContext.getTenantId().equals(tenant.getId())` — **không gọi `permissionValidator.isActiveMember(...)`**. User A gửi cả header `X-Tenant-Key: <key-B>` và URL `.../<key-B>/...` sẽ đọc được profile/thông tin chuyên môn của Tenant B.
  3. `TenantPackageController` (`getCurrentPackageInfoByKey`, `getCurrentPackageByKey`, `hasTenantPackage`) chỉ gắn `@PreAuthorize("isAuthenticated()")` và không kiểm tra membership.
  4. `TenantApiKeyController`, `TenantWebhookController`, `AuditLogController` dùng `@PreAuthorize("hasAnyRole('ADMIN', 'OWNER', 'EDITOR')")` / `hasAnyRole('ADMIN', 'MANAGER')` — kiểm tra role **toàn cục** của Spring Security thay vì role **trong đúng tenant ở `TenantContext`**, và service chỉ gọi `requireTenantId()` mà không validate quyền user đối với `tenantId`.
- **Cách sửa:**
  - Ưu tiên đặt kiểm tra membership theo **route/helper tập trung** (`TenantAccessGuard.requireActiveMember / requireRole`) với nhánh bypass rõ ràng cho `SYSTEM_ADMIN` và service nội bộ (có ghi audit); tránh áp một điều kiện chung trong `TenantContextInterceptor` mà chưa rà các endpoint đặc biệt.
  - Bổ sung kiểm tra `isActiveMember(tenantId, email)` (hoặc `isAdmin`) trong `resolveTenantForRead()` của cả `TenantProfileController` và `TenantProfessionalController`.
  - Siết toàn bộ endpoint trong `TenantPackageController` kiểm tra tenant ownership/membership (kể cả khi `tenantId` lấy qua `extractTenantId()`).
  - Chuyển `TenantApiKeyController`, `TenantWebhookController`, `AuditLogController` (và `DataExportController`, `DataDeletionController` nếu cho tenant owner dùng) sang kiểm tra quyền theo **đúng `tenantId`** bằng `TenantPermissionValidator`.

#### C-04. Cache eviction lệch key (`tenant-roles`) & thiếu evict `user-roles`
- **Vị trí:**
  - `core/tenant/service/TenantPermissionValidator.java` (dòng 55, 66, 98)
  - `core/membership/service/TenantMemberService.java` (dòng 76–77, 110, 152–153)
  - `config/CacheConfig.java` (dòng 73–74)
- **Hiện trạng:**
  - `TenantPermissionValidator` cache theo **`userEmail`**:
    - `key = "#tenantId + ':' + #userEmail + ':owner'"`
    - `key = "#tenantId + ':' + #userEmail + ':active'"`
  - `TenantMemberService.updateRole()` và `removeMember()` lại evict theo **`targetUserId` (Long)**:
    - `key = "#tenantId + ':' + #targetUserId + ':owner'"`
    - `key = "#tenantId + ':' + #targetUserId + ':active'"`
- **Tác động (đã tinh chỉnh):**
  - `tenant-roles`: key eviction dùng `targetUserId` trong khi cache dùng email nên không khớp với email thông thường (trừ trường hợp email tình cờ bằng chuỗi user ID). Vì code hiện tại cấm đổi/xóa trực tiếp `OWNER` và `transferOwnership()` evict `allEntries = true`, rủi ro rõ nhất ở `tenant-roles` là **`isActiveMember()` giữ quyền tới 15 phút sau khi thành viên bị xóa** (lệch key vẫn là bug cần sửa).
  - **`user-roles` (rủi ro cao hơn):** `isAdmin()` cache tới **30 phút** (`CacheConfig.java:73`), nhưng không có nơi nào evict cache `user-roles` khi thay đổi `SystemRole` → quyền `ADMIN` đã bị thu hồi vẫn còn hiệu lực cache tối đa 30 phút.
- **Cách sửa:**
  - Chuẩn hóa cache key sang `#tenantId + ':' + #userId` (đồng bộ cả `TenantPermissionValidator` và `TenantMemberService`), hoặc tra `email` của `targetUserId` và evict đúng key `#tenantId + ':' + #email + ':...'` sau commit (`AFTER_COMMIT`).
  - Bổ sung evict cache `user-roles` (`key = "'admin:' + #userEmail"`) tại mọi luồng cập nhật `SystemRole`, đồng thời cân nhắc giảm TTL.

#### C-05. Xóa vĩnh viễn dữ liệu tài chính & audit log ngay lúc soft-delete tenant
- **Vị trí:**
  - `core/tenant/service/TenantService.java` (dòng 511–537)
  - `core/tenant/service/TenantCleanupService.java` (dòng 58–84, 142–266)
- **Hiện trạng:**
  1. `TenantService.deleteTenant(tenantId)` đánh dấu `status = DELETED`, `isDeleted = true` nhưng **ngay lập tức gọi đồng bộ** `tenantCleanupService.cleanupTenantData(tenantId)` (dù comment ghi "asynchronously").
  2. `cleanupTenantData()` **hard-delete** ngay lập tức: messages, conversations, agents, routing rules, SLA configs, auto-assign config, **`simplePaymentRepository.deleteByTenantId`**, **`invoiceRepository.deleteByTenantId`**, members, invitations, join requests, profile, professional, và **cả `tenantAuditLogRepository.deleteByTenantId`** (xóa luôn dấu vết ai đã xóa tenant).
  3. Toàn bộ hàm `cleanup*()` nuốt ngoại lệ (`catch (Exception e) { log.error(...); }`), khiến `cleanupTenantData()` luôn báo thành công dù xóa thất bại; đồng thời `@Transactional(value = "tenantTransactionManager")` không bao phủ được các repo thuộc `messageTransactionManager` / `paymentTransactionManager`.
  4. `scheduledCleanup()` chạy mỗi ngày lúc 2h sáng nhưng quét `findDeletedTenantsOlderThan(cutoffDate)` mãi mãi các tenant đã xử lý vì không có cờ `purged_at`.
- **Tác động:** Mất hoàn toàn ân hạn 30 ngày, phá hủy hồ sơ kế toán/thanh toán/hóa đơn và audit log (vi phạm pháp lý/tuân thủ).
- **Cách sửa:**
  - Xóa lời gọi `tenantCleanupService.cleanupTenantData(tenantId)` ra khỏi `deleteTenant()` (chỉ đánh dấu soft-delete, vô hiệu hóa API keys/webhooks, evict cache).
  - Chỉ chạy purge thật trong `scheduledCleanup()` sau khi quá thời gian ân hạn 30 ngày, và **giữ lại** (hoặc archive) `simple_payments`, `invoices`, `tenant_audit_logs` theo chính sách lưu trữ kế toán.
  - Bổ sung cột `purged_at` (hoặc trạng thái `PURGED`) để job không lặp lại vô hạn; tách transaction theo đúng `transactionManager` từng hub và không nuốt lỗi.

#### C-06. Secret nội bộ hardcode mặc định trong `TenantInterHubController`
- **Vị trí:** `core/tenant/controller/TenantInterHubController.java` (dòng 25–26, 38, 63, 89, 114, 139)
- **Hiện trạng:**
  - `@Value("${app.internal.api-key:default-secret-for-dev}")` → nếu thiếu env trên production, controller dùng secret mặc định ai cũng biết.
  - So sánh bằng `internalApiKey.equals(internalSecret)` (không constant-time).
  - `getUserProfile` (dòng 136) trả trực tiếp protobuf `GetUserResponse` (cần kiểm tra lại serialization/schema trước khi kết luận có lộ trường nội bộ hay không) và trả `build()` rỗng khi lỗi.
- **Cách sửa:**
  - Bỏ giá trị mặc định trên production (fail-fast khi thiếu `app.internal.api-key`).
  - Dùng `MessageDigest.isEqual(...)` để so sánh constant-time.
  - Map `GetUserResponse` sang typed DTO và chuẩn hóa `ApiResponse.error(...)`.

---

### 2.2 Mức độ Cao (High)

#### H-01. `TenantContext.executeWithTenant()` / `executeWithTenantId()` gây lệch `tenantKey` và `tenantId`
- **Vị trí:** `core/tenant/infra/TenantContext.java` (dòng 61–98)
- **Hiện trạng:**
  - `executeWithTenant(tenantKey, op)` ghi đè `CURRENT_TENANT` nhưng **giữ nguyên `CURRENT_TENANT_ID` cũ** của thread!
  - `executeWithTenantId(tenantId, op)` ghi đè `CURRENT_TENANT_ID` nhưng **giữ nguyên `CURRENT_TENANT` cũ** của thread!
- **Tác động:** Nếu thread đang xử lý Tenant A rồi gọi `executeWithTenant("key-B", ...)`, mọi code đọc `getCurrentTenant()` thấy `"key-B"` nhưng đọc `getTenantId()` lại thấy ID của **Tenant A** → **ghi dữ liệu sai tenant**!
- **Cách sửa:**
  - Trong `executeWithTenant(key, op)`: tạm xóa `CURRENT_TENANT_ID.remove()` trong khối chạy và khôi phục lại ở `finally`.
  - Trong `executeWithTenantId(id, op)`: tạm xóa `CURRENT_TENANT.remove()` trong khối chạy và khôi phục lại ở `finally`.
  - Khuyến khích bổ sung `executeWithTenant(Long tenantId, String tenantKey, ...)` để set đồng bộ cả hai.

#### H-02. Silent fallback sang tenant khác khi `X-Tenant-Key` sai hoặc không tồn tại
- **Vị trí:**
  - `core/tenant/guard/TenantContextInterceptor.java` (dòng 44–93)
  - `core/tenant/service/TenantPackageService.java` (dòng 156–181)
- **Hiện trạng:** Nếu client gửi `X-Tenant-Key` nhưng key không tồn tại (hoặc tra cứu lỗi), code chỉ `log.warn`/`log.error` rồi **tiếp tục fallback sang tenant ACTIVE đầu tiên của user**.
- **Tác động:** Request nhắm vào tenant sai/bị xóa có thể âm thầm đọc/ghi trên một tenant khác của user (data corruption nghiêm trọng).
- **Cách sửa:** Khi header `X-Tenant-Key` **có mặt nhưng không hợp lệ / không tìm thấy**, trả `400`/`403`/`404` ngay (fail-closed) thay vì fallback. Chỉ fallback khi request hoàn toàn không gửi header (nếu business còn cần). Đồng thời `trim()` giá trị `tenantKey` trước khi set vào `TenantContext` và cache lookup.

#### H-03. Enumeration `tenantId` tuần tự qua `X-Tenant-Key` dạng số
- **Vị trí:** `core/tenant/service/TenantService.java` (dòng 220–240)
- **Hiện trạng:** `getTenantInfoByKey(String tenantKey)` nếu không tìm thấy theo UUID thì parse `Long.parseLong(tenantKey.trim())` và tra `findById(tenantId)`.
- **Tác động:** Cho phép dò tuần tự `X-Tenant-Key: 1`, `2`, `3`, ..., phá vỡ mục đích dùng UUID opaque key.
- **Cách sửa:** Gỡ fallback numeric ID khỏi `getTenantInfoByKey()` (nếu có client cũ cần ID thì tách API nội bộ có kiểm quyền riêng).

#### H-04. `TenantApiKeyAuthFilter` thiếu `tenantKey` và kiểm tra trạng thái tenant
- **Vị trí:** `core/tenant/guard/TenantApiKeyAuthFilter.java` (dòng 40–68)
- **Hiện trạng (phân cấp theo tác động thực tế):**
  1. **Tác động ngay:** **Không kiểm tra `Tenant.status == TenantStatus.ACTIVE`** → API key của tenant `SUSPENDED` / `DELETED` vẫn gọi được `/api/tenant-api/**`.
  2. **Tác động ngay:** `key.recordUsage()` ghi DB đồng bộ trên mọi GET request và tăng `usageCount` non-atomic (lost update khi tải cao).
  3. **Rủi ro tiềm ẩn:** Chỉ gọi `TenantContext.setTenantId(key.getTenantId())`, không set `CURRENT_TENANT` (tenantKey). Hiện `/api/tenant-api/**` mới chỉ có endpoint `GET`, nên chưa gây tạo entity thiếu `tenant_key`, nhưng sẽ thành lỗi ngay khi bổ sung endpoint ghi.
  4. **Defense-in-depth:** Chưa bọc `filterChain.doFilter(...)` trong `try { ... } finally { TenantContext.clear(); }` (hiện vẫn được `TenantContextFilter` bọc ở ngoài và dọn context).
- **Cách sửa:** Tra `Tenant` (qua cache `tenants`), từ chối `403` nếu không `ACTIVE`/`isDeleted`, set cả `tenantId` lẫn `tenantKey`, bọc `finally { TenantContext.clear(); }`, và update `usage_count = usage_count + 1` bằng query atomic hoặc async batch.

#### H-05. `TenantService.updateBasicInfo()` cho phép `OWNER` đổi `status` vượt quyền `ADMIN`
- **Vị trí:** `core/tenant/service/TenantService.java` (dòng 565–596) + `TenantValidationService.java` (dòng 29–43)
- **Hiện trạng:** `suspendTenant()` / `activateTenant()` yêu cầu `isAdmin()`, nhưng `updateBasicInfo()` (`PUT /api/tenants/key/{tenantKey}`) chỉ kiểm tra `isAdminOrOwner()` và cho phép cập nhật `req.getStatus()` nếu `validateStatusTransition` hợp lệ — mà `SUSPENDED -> ACTIVE` lại được `validateStatusTransition` cho phép!
- **Tác động:** Tenant `OWNER` có thể **tự mở khóa** tenant đang bị `ADMIN` đình chỉ (`SUSPENDED`).
- **Cách sửa:** Chỉ cho phép `SYSTEM_ADMIN` đổi `status` từ/tới `SUSPENDED` (hoặc bỏ hẳn field `status` khỏi `TenantBasicInfoRequest` và bắt buộc dùng endpoint lifecycle riêng).

#### H-06. Rò rỉ profile chéo tenant do dùng `List.hashCode()` làm cache key
- **Vị trí:** `core/tenant/profile/service/TenantProfileService.java` (dòng 173–185)
- **Hiện trạng:** `@Cacheable(value = "tenant-profiles-batch", key = "#tenantIds.hashCode()", ...)` — hai danh sách `tenantIds` khác nhau có thể trùng `hashCode()` (32-bit int), dẫn đến trả nhầm profile của tenant khác.
- **Cách sửa:** Sắp xếp/chuẩn hóa list ID thành key duy nhất không va chạm (ví dụ chuỗi nối ID đã sort), hoặc cache từng phần tử theo `tenantId`.

#### H-07. Thiếu validation ảnh upload ở `TenantController.updateLogo` và `TenantProfileController.updateTenantWithLogo`
- **Vị trí:**
  - `core/tenant/controller/TenantController.java` (dòng 279–284)
  - `core/tenant/profile/controller/TenantProfileController.java` (dòng 209–210)
- **Hiện trạng:**
  - `TenantController.updateLogo` chỉ kiểm tra `contentType.startsWith("image/")` (dễ spoof, chấp nhận cả `image/svg+xml` gây XSS) thay vì dùng `UploadSafetyValidator`.
  - `TenantProfileController.updateTenantWithLogo` (multipart) **bỏ qua hoàn toàn** `uploadSafetyValidator.validateImage(...)` dù `updateLogo` ngay phía trên đã dùng.
  - Bản thân `UploadSafetyValidator.java` hiện **chỉ kiểm tra phần mở rộng (`jpg`/`jpeg`/`png`/`webp`) và header `Content-Type`**, chưa kiểm tra magic bytes / nội dung ảnh thật — nên chưa đủ để chặn file giả mạo đổi đuôi.
  - `TenantProfileController.updateLogo` (dòng 162–165) bắt `Exception` và biến `InsufficientPermissionException` thành `BusinessLogicException` (`400` thay vì `403`).
- **Cách sửa:** Dùng chung `UploadSafetyValidator.validateImage(file, ...)` cho cả 3 endpoint upload logo, **đồng thời bổ sung kiểm tra magic bytes / decode ảnh thực tế** trong `UploadSafetyValidator`; không nuốt `InsufficientPermissionException` / `TenantNotFoundException`.

#### H-08. `TenantRepository` thiếu lọc `isDeleted = false` & `tm.status = 'ACTIVE'`
- **Vị trí:**
  - `core/tenant/model/Tenant.java` (không có `@SQLRestriction` / `@Where`)
  - `core/tenant/repository/TenantRepository.java` (dòng 23–108)
- **Hiện trạng:**
  - Các query `findById`, `findByTenantKey`, `search`, `findExpiredTenants`, `findByCurrentPackageIdIsNull` không loại `isDeleted = true` / `status = DELETED`.
  - `findByUserId` và `existsByUserIdAndTenantId` (dòng 72–84) **không lọc `tm.status = 'ACTIVE'`**, nên user `PENDING`/`REMOVED` vẫn có thể được trả về.
- **Cách sửa:** Thêm `tm.status = com.chatbot.core.membership.model.MembershipStatus.ACTIVE` vào `findByUserId`/`existsByUserIdAndTenantId`; lọc `t.isDeleted = false` (hoặc `@SQLRestriction("is_deleted = false")` kèm native query riêng cho job cleanup).

---

### 2.3 Mức độ Trung bình (Medium)

#### M-01. `TenantHibernateInterceptor` bị chết và viết sai API Hibernate 6
- **Vị trí:** `core/tenant/infra/TenantHibernateInterceptor.java` (dòng 13–38)
- **Hiện trạng:** Không được đăng ký ở bất kỳ cấu hình Hibernate nào; kế thừa `EmptyInterceptor` đã deprecated; `onSave` sửa thẳng entity thay vì `state[]`; `onDelete` gọi `softDelete()` nhưng không hủy hard DELETE.
- **Cách sửa:** Xóa bỏ (vì `BaseTenantEntity.@PrePersist` + `@Where` đã đảm nhiệm) hoặc nâng cấp đúng Hibernate `StatementInspector` / `Interceptor` nếu thực sự cần auto-filter.

#### M-02. `TenantEntityListener` không evict cache `"tenant-key-info"`
- **Vị trí:** `core/tenant/model/TenantEntityListener.java` (dòng 38–50)
- **Hiện trạng:** Evict `"tenants"` và `"tenant-key-to-id"`, nhưng bỏ sót `"tenant-key-info"` (cache mà `TenantContextInterceptor` dùng để kiểm tra `status`). Ngược lại, `TenantService` lại dùng `allEntries = true` trên `"tenant-key-info"` làm mất cache toàn hệ thống mỗi khi đổi 1 tenant.
- **Cách sửa:** Evict đúng key `tenant.getTenantKey()` cho `"tenant-key-info"` (sau commit), bỏ `allEntries = true`.

#### M-03. Race condition trong `DataDeletionService.processRequest()`
- **Vị trí:** `core/tenant/service/DataDeletionService.java` (dòng 97–138, 141–153)
- **Hiện trạng:** Chuyển `PENDING -> PROCESSING` không khóa/atomic update → nếu admin kích hoạt thủ công trùng lúc cron `processDueRequests()` chạy, 2 luồng sẽ xử lý song song. Cũng không có `@SchedulerLock` cho `processDueRequests()`.
- **Cách sửa:** Dùng `@SchedulerLock` + atomic conditional update `WHERE id = :id AND status IN ('PENDING', 'FAILED')`.

#### M-04. `TenantContextInterceptor` gán mutate lên `CustomUserDetails` & nuốt exception
- **Vị trí:** `core/tenant/guard/TenantContextInterceptor.java` (dòng 85–87, 104–112)
- **Hiện trạng:** `userDetails.setTenantId(tenant.getId())` sửa trực tiếp object xác thực; `isExcludedPath()` chưa loại `/actuator` (chỉ có `/api/actuator/`), trong khi `TenantContextFilter` loại cả `/actuator` lẫn `/api/actuator`.
- **Cách sửa:** Không mutate `CustomUserDetails` trong interceptor; đồng bộ danh sách excluded path giữa filter và interceptor.

#### M-05. `TenantService.createTenant()` nuốt lỗi gán default package + code chết
- **Vị trí:** `core/tenant/service/TenantService.java` (dòng 135–142, 172–190) và `core/tenant/event/TenantEventListener.java`
- **Hiện trạng:** Nếu gán gói mặc định lỗi, tenant vẫn được tạo với `currentPackageId = null`. Ngoài ra tồn tại 2 hàm chết (`handleAddressCreation`, `assignDefaultPackage`) và `TenantEventListener` lắng nghe `TenantCreatedEvent` không còn được publish trong `createTenant()`.
- **Cách sửa:** Đảm bảo tenant có cơ chế retry/compensation hoặc fail rõ khi thiếu default package; dọn code chết và quyết định giữ hoặc xóa `TenantEventListener`.

#### M-06. `TenantPackageService`: kiểm tra duration & audit downgrade
- **Vị trí:** `core/tenant/service/TenantPackageService.java` (dòng 131–150), `core/tenant/scheduler/TenantSubscriptionScheduler.java` (dòng 51–52)
- **Hiện trạng:**
  - `calculateExpirationDate()` không chặn `amount <= 0` (ví dụ `0 months` hoặc `-1 month`).
  - `TenantSubscriptionScheduler` hardcode `"free"` (thay vì `${tenant.default.package:free}`), comment ghi sai `REQUIRES_NEW` trong khi `upgradeTenantPackage` là `REQUIRED` (lưu ý: vì scheduler không mở `@Transactional` bao ngoài nên mỗi lần gọi qua bean khác vẫn đang có transaction riêng — chỉ cần sửa comment, không bắt buộc đổi sang `REQUIRES_NEW`), và ghi audit `UPGRADE_PACKAGE` cho cả tác vụ hạ gói do hết hạn.
- **Cách sửa:** Validate `amount > 0`; inject `defaultPackageId`; sửa comment propagation và tách action audit `DOWNGRADE_PACKAGE_EXPIRED` cho tác vụ hạ gói hết hạn.

#### M-07. Lỗi biên & hiệu năng ở các API phụ
- `TenantPublicApiController.java` (dòng 40, 81): thiếu `Math.max(page, 0)` và `Math.max(size, 1)` (gửi `size=0` hoặc âm sẽ ném `500`).
- `TenantService.searchTenants()` (dòng 409–416): N+1 query gọi `addressService.getSingleAddressByOwner(...)` theo từng tenant trong trang.
- `DataExportService.java` (dòng 80–83, 93–133): tạo mới `ObjectMapper` mỗi lần export; N+1 load message theo từng conversation (tối đa 5.000 query); cắt dữ liệu âm thầm theo cap mà không trả cờ `truncated`.
- **[Mức Medium — không gửi verifier ra API] `TenantApiKeyService.java` (dòng 89–93):** `createApiKey()` trả `Map<String, Object>` chứa trực tiếp JPA entity `TenantApiKey` — bao gồm cả trường `keyHash`, là verifier nội bộ không nên trả về client. Mã hiện tạo raw key ngẫu nhiên 256-bit và không dùng hash làm bearer token, nên chỉ từ hash này chưa chứng minh được khả năng đăng nhập; vẫn cần map sang DTO không chứa `keyHash` (giữ `rawKey` trả 1 lần duy nhất lúc tạo).
- `TenantApiKeyService.java` (dòng 99–100) & `TenantWebhookService.java` (dòng 66–67, 87–88): ném `RuntimeException` chung thay vì `ResourceNotFoundException` (`404`).
- `TenantProfileService.upsertProfile()` (dòng 107–109): cho phép tenant `EDITOR` tự sửa field `plan` (có thể gây hiểu nhầm/giả mạo hiển thị gói trên profile).
- `TenantValidationService.validatePrivateTenantAccess()` (dòng 48–64): không cho `SYSTEM_ADMIN` xem tenant `PRIVATE`, và `getTenantDetailByTenantKey()` không chặn tenant `DELETED`.
- `TenantController.java`: comment dòng 104 ghi `Suspend tenant (OWNER)` sai với thực tế (`ADMIN`); dòng 223 ghi DTO có `expiresAt` sai với thực tế; `cancelJoinRequest` (dòng 421) không đối chiếu `tenantKey` trên path.

---

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

- Các thay đổi gRPC auth và internal API key phải đồng bộ server, clients, health checks và deployment env.
- Fail-closed tenant key có thể khiến browser còn lưu key cũ nhận `400/403/404`; frontend cần dọn tenant selection state.
- Migration/purge phải giữ dữ liệu kế toán/audit và dùng transaction manager đúng từng hub.
- Chi tiết risk matrix và thứ tự triển khai được giữ ở phụ lục cuối tài liệu.

## 4. Kế hoạch hoàn thiện theo giai đoạn

### Phase 1 (P0 — Bắt buộc sửa ngay: Đóng lỗ hổng bảo mật & mất dữ liệu)
- [x] **C-01:** Xóa token cứng `"health-check-token"` ở `GrpcAuthInterceptor`; truyền identity vào gRPC `Context`; kiểm quyền đầy đủ trong `TenantServiceGrpcImpl`, chuẩn hóa port mặc định (`50053`, tránh lệch `0`/`50057`) và cap `size`.
- [x] **C-02:** Chặn tự nâng cấp gói trả phí miễn phí ở `TenantPackageController.upgradeMyPackage`.
- [x] **C-03:** Bổ sung kiểm tra `isActiveMember` / role theo đúng `tenantId` tại `TenantProfileController`, `TenantProfessionalController`, `TenantPackageController`, `TenantApiKeyController`, `TenantWebhookController`, `AuditLogController`.
- [x] **C-04:** Sửa lệch cache key `userEmail` vs `targetUserId` giữa `TenantPermissionValidator` và `TenantMemberService`; bổ sung evict `user-roles` khi đổi `SystemRole`.
- [x] **C-05:** Bỏ gọi `cleanupTenantData()` đồng bộ trong `TenantService.deleteTenant()`; giữ lại `simple_payments`, `invoices`, `tenant_audit_logs` khi purge; thêm cờ `purged_at` và tách transaction đúng hub.
- [x] **C-06:** Bỏ default secret trong `TenantInterHubController`, so sánh constant-time, map `GetUserResponse` sang DTO.

### Phase 2 (P1 — Toàn vẹn TenantContext, cache & validation)
- [x] **H-01:** Sửa `TenantContext.executeWithTenant()` / `executeWithTenantId()` không để sót key/id cũ của thread.
- [x] **H-02:** Fail-closed khi `X-Tenant-Key` có mặt nhưng không hợp lệ trong `TenantContextInterceptor` và `TenantPackageService`; `trim()` header.
- [x] **H-03:** Gỡ fallback parse numeric ID trong `TenantService.getTenantInfoByKey()`.
- [x] **H-04:** Sửa `TenantApiKeyAuthFilter` set cả `tenantKey`, check `TenantStatus.ACTIVE` + `!isDeleted`, bọc `finally { TenantContext.clear(); }`, update `usage_count` atomic.
- [x] **H-05:** Cấm `OWNER` tự đổi `status` từ/tới `SUSPENDED` trong `TenantService.updateBasicInfo()`.
- [x] **H-06:** Sửa cache key `tenant-profiles-batch` không dùng `List.hashCode()`.
- [x] **H-07:** Dùng `UploadSafetyValidator.validateImage()` cho `TenantController.updateLogo` và `TenantProfileController.updateTenantWithLogo`, **bổ sung kiểm tra magic bytes / decode ảnh thực tế** trong `UploadSafetyValidator`; không nuốt `InsufficientPermissionException`.
- [x] **H-08:** Bổ sung lọc `tm.status = ACTIVE` ở `TenantRepository.findByUserId` / `existsByUserIdAndTenantId` và lọc `isDeleted = false`.

### Phase 3 (P2 — Dọn dẹp kiến trúc, scheduler & hiệu năng)
- [x] **M-01:** Xóa hoặc nâng cấp `TenantHibernateInterceptor`.
- [x] **M-02:** Cập nhật `TenantEntityListener` evict `"tenant-key-info"` theo key và bỏ `allEntries = true` ở `TenantService`.
- [x] **M-03:** Thêm `@SchedulerLock` và atomic state transition cho `DataDeletionService`.
- [x] **M-04:** Ngừng mutate `CustomUserDetails`, đồng bộ excluded path.
- [x] **M-05:** Dọn code chết (`handleAddressCreation`, `assignDefaultPackage`, quyết định về `TenantEventListener`) và gom default-package vào transaction tạo tenant.
- [x] **M-06:** Validate `amount > 0` trong `calculateExpirationDate()`, dùng `defaultPackageId` cấu hình, sửa comment propagation (không bắt buộc đổi sang `REQUIRES_NEW`) và tách action audit `DOWNGRADE_PACKAGE_EXPIRED`.
- [x] **M-07:** Sửa pagination bounds ở `TenantPublicApiController`, map `TenantApiKeyService.createApiKey` sang typed DTO **không chứa `keyHash`** (mức High), `ResourceNotFoundException` (`404`), xử lý N+1 ở `searchTenants` / `DataExportService`, và đồng bộ comment/contract.

---

## 5. Kế hoạch kiểm thử (Test & Verification)

1. **Security / Authorization tests**
   - gRPC từ chối `"health-check-token"`, từ chối user thường gọi `deleteTenant`/`suspendTenant`/`listTenants`.
   - `upgrade-my-package` từ chối nâng lên gói trả phí khi chưa có thanh toán.
   - Cross-tenant test: User Tenant A gửi `X-Tenant-Key: <key-B>` + URL `<key-B>` bị trả `403` trên Profile, Professional, Package, API Keys, Webhooks, Audit Logs.
   - `TenantApiKeyAuthFilter` từ chối API key của tenant `SUSPENDED`/`DELETED`, set đủ cả `tenantId` và `tenantKey`, và clear sau request.
   - `TenantService.updateBasicInfo` từ chối `OWNER` chuyển `SUSPENDED → ACTIVE`.
   - Khi không có tenant nào có literal `tenantKey = "1"`, `TenantService.getTenantInfoByKey("1")` trả `null` (không resolve ID tuần tự).
2. **Cache / Isolation / Lifecycle tests**
   - Xóa active member → `isActiveMember()` trả `false` ngay lập tức; hạ `SystemRole.ADMIN` → `isAdmin()` trả `false` ngay lập tức. Kiểm tra thêm transfer ownership để xác nhận owner cũ/mới được phản ánh đúng sau khi evict toàn cache.
   - `TenantContext.executeWithTenant("key-B", ...)` khi thread đang ở `(id=1, key="key-A")` thì bên trong `getTenantId()` phải là `null` (không rò `id=1`).
   - `TenantContext.executeWithTenantId(2L, ...)` khi thread đang ở `(id=1, key="key-A")` thì bên trong `getCurrentTenant()` phải là `null` (không rò `"key-A"`).
   - `TenantContextInterceptor` trả lỗi khi `X-Tenant-Key` sai thay vì fallback sang tenant khác của user.
   - `TenantService.deleteTenant()` **không** xóa ngay `simple_payments`, `invoices`, `tenant_audit_logs`.
   - `TenantProfileService.getProfilesByTenantIds` với 2 list ID khác nhau không va chạm cache.
   - `UploadSafetyValidator` từ chối SVG và nội dung không phải ảnh dù filename/MIME bị giả mạo; kiểm tra cả ba endpoint upload logo sau khi validator được tăng cường.
   - [x] Preflight migration `2026-12-28`: tenant DB có unique indexes membership/join/invitation; không phát hiện duplicate `(tenant_id, user_id)` hoặc invitation token trên dữ liệu Docker hiện tại.
   - [x] Official `backend/scripts/preflight/run_preflight.sh`: tenant preflight pass `0 WARN`, không phát hiện tenant join/invitation duplicates.
3. **Regression**
   - Chạy toàn bộ test liên quan: `./gradlew test --tests 'com.chatbot.core.tenant.*' --tests 'com.chatbot.core.membership.*' --tests 'com.chatbot.core.payment.*'`.

---

## 6. Tiêu chí hoàn thành (Definition of Done)

- [x] Toàn bộ **Phase 1** và **Phase 2** đã sửa, review và pass test bảo mật/cô lập tenant.
- [x] Không còn bypass xác thực gRPC, bypass thanh toán gói, hay silent fallback sai tenant.
- [x] Cache eviction khớp key 100% giữa `TenantPermissionValidator` và `TenantMemberService`.
- [x] Soft-delete tenant giữ nguyên ân hạn 30 ngày và bảo toàn dữ liệu kế toán/audit.
- [x] Test suite `core.tenant`, `core.membership`, `core.payment` đều pass không lỗi.

---

## Phụ lục: Chi tiết ảnh hưởng runtime & Thứ tự vá an toàn

Bảng dưới đây giúp kiểm soát rủi ro làm gãy ứng dụng khi triển khai từng bản vá:

### 6.1 Nhóm CÓ nguy cơ làm hỏng runtime nếu sửa đơn lẻ (bắt buộc sửa đồng bộ)

| Mã | Thành phần liên quan | Rủi ro nếu sửa thiếu đồng bộ | Cách vá an toàn |
|---|---|---|---|
| **C-01** | `GrpcAuthInterceptor.java:48`, `TenantGrpcClient.java:81`, `GrpcHealthCheck.java:49` | Cả client gRPC lẫn health check đang gửi `"Bearer health-check-token"`. Xóa nhánh chấp nhận ở server trước khi cập nhật client → **mọi lời gọi gRPC nội bộ & health check lỗi `UNAUTHENTICATED`**. | Chuyển đồng bộ server + `TenantGrpcClient` + `GrpcHealthCheck` sang service credential/JWT nội bộ (hoặc `grpc.health.v1.Health` riêng cho health check) trong cùng 1 commit. |
| **C-06** | `TenantInterHubController.java:25`, `backend/src/main/resources/`, `app-deploy/` | Hiện **chưa thấy** khai báo `app.internal.api-key` / `INTERNAL_API_KEY` trong `application*.properties` hay `app-deploy/`. Bắt fail-fast ngay → **app không khởi động được** hoặc các hub gọi `/api/tenant-inter-hub/**` bị `401`. | Khai báo biến môi trường `INTERNAL_API_KEY` trong `.env` / `docker-compose.yml` / `application*.properties` trước hoặc cùng lúc khi bỏ default secret. |
| **H-02** | `TenantContextInterceptor.java:44-93`, `frontend/src/plugins/axios.js:75` | Trình duyệt có thể còn lưu `activeTenantKey` cũ (tenant đã xóa/đổi DB). Trước đây backend âm thầm fallback sang tenant đầu tiên; sau khi fail-closed → **sẽ trả `400`/`403`/`404`**. | Bật fail-closed ở backend và đồng thời cập nhật interceptor ở `frontend/src/plugins/axios.js` để tự xóa `activeTenantKey` không hợp lệ và chuyển user về màn chọn tenant. |

### 6.2 Nhóm thay đổi hành vi có chủ đích (mức ảnh hưởng nhẹ)

- **C-03 (kiểm tra quyền theo `tenantId`):** Cần giữ nhánh bypass rõ ràng cho `SYSTEM_ADMIN` (có ghi audit) để không làm màn admin toàn hệ thống bị `403`. Người dùng thuộc đúng tenant hoạt động bình thường.
- **H-03 (gỡ fallback numeric ID ở `getTenantInfoByKey`):** Nếu còn script/client cũ gửi `X-Tenant-Key: 1` sẽ lỗi; frontend chuẩn hiện dùng UUID (`tenantKey`).
- **H-05 (chặn `OWNER` tự đổi `SUSPENDED → ACTIVE`):** Không ảnh hưởng luồng chuẩn, chỉ chặn bypass.
- **H-07 (`UploadSafetyValidator` cho logo):** PNG/JPG/WebP hợp lệ hoạt động bình thường; validator cần kiểm tra nội dung ảnh thực tế để từ chối SVG và file giả mạo, không chỉ dựa vào filename/MIME.
- **C-02 (gỡ/khóa `upgrade-my-package`):** Không ảnh hưởng frontend (chưa có nơi nào gọi).

### 6.3 Nhóm an toàn tuyệt đối (không ảnh hưởng luồng hợp lệ)

- **C-04:** Đồng bộ cache key `userEmail` / `userId` giữa `TenantPermissionValidator` và `TenantMemberService`.
- **C-05:** Ngưng xóa cứng `simple_payments`, `invoices`, `tenant_audit_logs` ngay khi soft-delete tenant; thêm cột `purged_at` và tách transaction theo hub.
- **H-01:** Sửa `TenantContext.executeWithTenant*` không để sót ID/key cũ (hiện chỉ `AnalyticsAggregationService.java:70` gọi `executeWithTenantId`).
- **H-04:** `TenantApiKeyAuthFilter` set đủ `tenantKey`, check `TenantStatus.ACTIVE` + `!isDeleted`, tăng `usage_count` atomic; việc clear trong `finally` riêng ở filter là defense-in-depth vì `TenantContextFilter` hiện đã bọc và dọn context.
- **H-06:** Đổi cache key `tenant-profiles-batch` khỏi `List.hashCode()`.
- **H-08:** Bổ sung lọc `tm.status = ACTIVE` và `isDeleted = false` trong `TenantRepository`.
- **M-01 → M-07:** Dọn code/interceptor chết, fix evict `"tenant-key-info"`, lock GDPR deletion, validate duration, pagination bounds, typed DTO.

### 6.4 Thứ tự vá khuyến nghị

- [x] **Đợt 1 (An toàn cao, ít rủi ro gãy app):** `C-02`, `C-04`, `C-05`, `H-01`, `H-04`, `H-05`, `H-06`, `H-07`, `H-08` và `C-03` (giữ nhánh `SYSTEM_ADMIN`).
- [x] **Đợt 2 (Cần đồng bộ cấu hình & client nội bộ):** `C-01` (gRPC server + client + health check) và `C-06` (env `INTERNAL_API_KEY` + constant-time + DTO).
- [x] **Đợt 3:** `H-02` (fail-closed ở backend + tự dọn `activeTenantKey` cũ ở `frontend/src/plugins/axios.js`) và **Phase 3 (`M-01 → M-07`)**.
