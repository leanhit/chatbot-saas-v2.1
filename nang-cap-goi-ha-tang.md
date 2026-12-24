# Kế hoạch sửa lỗi và hoàn thiện cụm gói hạ tầng (`config`, `shared`, `core/grpc`)

> Phạm vi rà soát:
> - `backend/src/main/java/com/chatbot/config/**` (`43` file)
> - `backend/src/main/java/com/chatbot/shared/**` (`79` file)
> - `backend/src/main/java/com/chatbot/core/grpc/**` (`3` file)
> Tổng cộng: **`125` file** — nền dùng chung cho toàn bộ dự án.
> Ngày lập: `2026-12-24`
> Điểm chạm chéo: toàn bộ `core/*`, `spokes/*`, `application.properties`, `frontend/src/plugins/axios.js` (CORS/WebSocket/ErrorResponse).

---

## 1. Tóm tắt điều hành

Cụm `config` + `shared` + `core/grpc` quyết định **bảo mật biên (CORS, WebSocket origin, Redis typing, `SecurityConfig`, rate limit), độ tin cậy dữ liệu (10 connection pool riêng biệt, Flyway tắt validate), mã hóa dùng chung (`EncryptionUtils`), xử lý lỗi (`GlobalExceptionHandler`), và upload file (`UploadSafetyValidator`)**.

Rà soát phát hiện **6 lỗi Critical**, **9 lỗi High**, **9 lỗi Medium**, cùng **1 nhóm code stub / chưa đăng ký**. Vì mọi module khác đều kế thừa hoặc chạy qua lớp này, **bắt buộc hoàn thành Phase 1 (P0) và đồng bộ các mục nguy cơ cao ở Mục 3** trước khi chốt các tầng nghiệp vụ phía trên.

---

## 2. Danh sách lỗi chi tiết

### 2.1 Mức độ Nghiêm trọng (Critical)

#### C-01. Mở rộng CORS thành `*` kèm `allowCredentials(true)` ghi đè cấu hình bảo mật
- **Vị trí:**
  - `config/WebConfig.java` (dòng 43–51)
  - `config/SecurityConfig.java` (dòng 60–86)
  - `config/SecurityHeadersConfig.java` (dòng 24–35)
- **Hiện trạng:** Hệ thống khai báo CORS ở **3 nơi khác nhau**. Trong khi `SecurityConfig` và `SecurityHeadersConfig` đọc `ALLOWED_ORIGINS`, thì `WebConfig.addCorsMappings()` lại hardcode:
  ```java
  registry.addMapping("/**")
          .allowedOriginPatterns("*")
          .allowedMethods("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS")
          .allowedHeaders("*")
          .allowCredentials(true)
  ```
- **Tác động:** Mọi domain độc hại đều gửi được request có kèm credential/cookie qua Spring MVC CORS; đồng thời 3 cấu hình song song dễ gây lệch behavior giữa Security filter chain và MVC.
- **Cách sửa:** Giữ **một nguồn CORS duy nhất** trong `SecurityConfig.corsConfigurationSource()` (đọc từ `ALLOWED_ORIGINS`, cấm `*` khi `allowCredentials=true` ở production). Xóa `addCorsMappings()` khỏi `WebConfig.java` và `SecurityHeadersConfig.java`.

#### C-02. Cả 3 WebSocket endpoint đều hardcode `setAllowedOriginPatterns("*")`
- **Vị trí:**
  - `config/NotificationWebSocketConfig.java` (dòng 24–26)
  - `config/PresenceWebSocketConfig.java` (dòng 20–23)
  - `config/TakeoverWebSocketConfig.java` (dòng 20–23)
- **Hiện trạng:** Cả `/ws/notifications`, `/ws/presence`, `/ws/takeover` đều mở `*`, bỏ qua cấu hình `websocket.allowed-origin-patterns` đã có trong `application.properties:327` (hiện chỉ `WebSocketAuthInterceptor` đọc biến này).
- **Tác động:** Dễ bị tấn công Cross-Site WebSocket Hijacking (CSWSH) nếu bất kỳ cấu hình/đường bypass nào không chặn origin ở interceptor.
- **Cách sửa:** Inject `${websocket.allowed-origin-patterns}` (split/trim giống `SecurityConfig`) vào cả 3 file `*WebSocketConfig` (hoặc tạo helper bean dùng chung).

#### C-03. Deserialization không giới hạn kiểu (`DefaultTyping.EVERYTHING` + `LaissezFaireSubTypeValidator`) trên Redis cache
- **Vị trí:**
  - `config/CacheConfig.java` (dòng 47–51)
  - `config/UnifiedRedisConfig.java` (dòng 93–97)
- **Hiện trạng:** Cả hai nơi đều cấu hình:
  ```java
  objectMapper.activateDefaultTyping(
          objectMapper.getPolymorphicTypeValidator(),
          ObjectMapper.DefaultTyping.EVERYTHING,
          JsonTypeInfo.As.PROPERTY
  );
  ```
  Trong Jackson 2, `objectMapper.getPolymorphicTypeValidator()` mặc định trả về `LaissezFaireSubTypeValidator` (cho phép deserialize **mọi class trên classpath** có `@class` trong JSON).
- **Tác động:** Nếu dữ liệu Redis bị ghi đè/đầu độc (hoặc qua bug cache key), có nguy cơ RCE / gadget deserialization toàn ứng dụng khi đọc cache.
- **Cách sửa:** Thay bằng `BasicPolymorphicTypeValidator.builder().allowIfBaseType("com.chatbot.").allowIfSubType("java.util.").allowIfSubType("java.time.").allowIfSubType("java.math.").build()` và dùng `DefaultTyping.NON_FINAL` (chỉ áp dụng sau khi kiểm thử round-trip các DTO/record đang cache).

#### C-04. `AddressController` hở truy cập/sửa chéo user & chéo tenant không kiểm tra quyền
- **Vị trí:**
  - `shared/address/controller/AddressController.java` (dòng 201–238, và dòng 41–199)
  - `shared/address/service/AddressService.java` (dòng 68–72, 76–96, 151–171)
- **Hiện trạng:**
  1. `GET /api/addresses/user/{type}/{id}`, `GET .../ensure`, `PUT /api/addresses/user/{type}/{ownerId}` **không kiểm tra `ownerId` có phải user hiện tại (hoặc `ADMIN`) hay không** → user bất kỳ xem/tạo/sửa địa chỉ của user khác.
  2. `PUT /api/addresses/tenant/{tenantKey}` **không kiểm tra `TenantContext` lẫn membership/quyền `OWNER`/`EDITOR`** → user A sửa được địa chỉ Tenant B nếu biết `tenantKey`.
  3. Các endpoint `/owner/{type}/{id}`, `/{id}`, `PUT /{id}`, `PUT /{id}/fields`, `DELETE /{id}` chỉ lấy `TenantContext.getTenantId()`, không kiểm tra membership/role trong tenant.
- **Cách sửa:**
  - Bắt buộc kiểm tra user sở hữu (hoặc `ADMIN`) cho mọi route `/user/{type}/{id}`.
  - Bắt buộc kiểm tra `TenantContext` khớp `tenantKey` và quyền `OWNER`/`EDITOR` (hoặc `ADMIN`) cho `PUT /tenant/{tenantKey}`.
  - Kiểm tra membership cho đọc, quyền ghi cho `POST`/`PUT`/`DELETE` trên mọi route `/api/addresses/**`.
  - Xóa đoạn check debug cứng `if (dto.street().contains("gradlew"))` trong `AddressService.java:249-252`.

#### C-05. `EncryptionUtils` cung cấp thuật toán yếu và AES-CBC không xác thực toàn vẹn
- **Vị trí:**
  - `shared/utils/EncryptionUtils.java` (dòng 18–19, 36–135, 175–195, 227–260, 300–308)
  - Caller chính hiện có: `spokes/marketplace/service/MarketplaceCredentialEncryptionService.java` (dòng 20, 26)
- **Hiện trạng:**
  1. `encryptAES`/`decryptAES` dùng `AES/CBC/PKCS5Padding` **không có HMAC/tag xác thực** (dễ bị padding oracle / bit-flipping) và nhận IV nhưng không validate độ dài `encrypted.length > IV_SIZE`.
  2. Còn hàm không an toàn: `encryptAESECB`/`decryptAESECB`, `hashMD5`/`verifyMD5`, `xorEncrypt`/`xorDecrypt`, `caesarCipher`, `reverseString`.
  3. `verifyPassword`, `verifySHA256`, `verifySHA512`, `verifyMD5` dùng `.equals()` (không constant-time).
  4. `encryptPassword` hash bằng PBKDF2 nhưng lại bọc vào `SecretKeySpec(..., "AES")` rồi base64 (mô hình lưu mật khẩu sai, nên dùng `BCryptPasswordEncoder` của `SecurityConfig`).
  5. `maskCreditCard()` (dòng 306) ném `IllegalArgumentException` nếu độ dài chuỗi từ `5..7` (`"*".repeat(len - 8)` âm).
- **Cách sửa:**
  - Chuyển mã hóa credential sang `AES/GCM/NoPadding` (12-byte random IV, 128-bit auth tag), có prefix phiên bản (`v2:`) để giải mã tương thích ngược `v1` cũ khi migrate `MarketplaceCredentialEncryptionService`.
  - Gỡ bỏ hoặc `@Deprecated` + chặn sử dụng `ECB`, `MD5`, `XOR`, `Caesar`, `encryptPassword`/`verifyPassword`.
  - Dùng `MessageDigest.isEqual(...)` cho các hàm verify hash và sửa biên `maskCreditCard`.

#### C-06. `MultiFlywayConfig` tắt kiểm tra toàn vẹn migration trên cả 8 Hub
- **Vị trí:** `config/MultiFlywayConfig.java` (dòng 21–22, 31–33, lặp lại trên cả 8 bean)
- **Hiện trạng:**
  ```java
  @Value("${spring.flyway.validate-on-migrate:false}")
  ...
  .outOfOrder(true)
  .validateOnMigrate(validateOnMigrate)
  .ignoreMigrationPatterns("*:missing", "*:pending", "*:ignored")
  ```
- **Tác động:** File migration bị sửa checksum, thiếu file, hoặc còn migration `pending` sẽ bị **bỏ qua âm thầm** → schema production dễ lệch khỏi code mà app vẫn khởi động bình thường.
- **Cách sửa:** Mặc định `validate-on-migrate=true`, `outOfOrder=false` ở profile `prod`/`staging`, và bỏ `*:pending` khỏi `ignoreMigrationPatterns` (hoặc cấu hình theo môi trường, chỉ nới lỏng ở `dev`/`test` nếu thực sự cần).

---

### 2.2 Mức độ Cao (High)

#### H-01. **5 connection pool Hikari riêng biệt** cùng trỏ vào `app.datasource.user` (tổng 10 pool/instance)
- **Vị trí:**
  - `config/UserHubConfig.java:35` (`userDataSource`)
  - `config/HubDatabaseConfig.java:40` (`sharedDataSource`)
  - `config/SpokesDatabaseConfig.java:38` (`spokesDataSource`)
  - `config/FacebookDatabaseConfig.java:54` (`facebookDataSource`)
  - `config/MinioDatabaseConfig.java:41` (`minioDataSource`)
  - Cộng 5 hub còn lại (`identity`, `tenant`, `app`, `config`, `message`)
- **Hiện trạng:** Mỗi class tự gọi `DataSourceBuilder.create().build()` mới với `@ConfigurationProperties(prefix = "app.datasource.user")`.
- **Tác động:** Tạo **5 Hikari pool trùng lặp** tới cùng 1 DB `user` (mặc định 5 × 10 = 50 connection chỉ riêng DB `user`, tổng ~100 connection/instance) → trực tiếp gây lỗi `too many clients already` (đã gặp khi chạy gộp integration test Testcontainers và có nguy cơ cạn kết nối trên production khi scale).
- **Cách sửa:** Chỉ tạo **1 `DataSource` duy nhất** cho `app.datasource.user` (ở `UserHubConfig`) và `@Qualifier("userDataSource")` inject lại cho `HubDatabaseConfig`, `SpokesDatabaseConfig`, `FacebookDatabaseConfig`, `MinioDatabaseConfig` (và kiểm tra `maximum-pool-size` rõ ràng theo môi trường).

#### H-02. `UnifiedRedisConfig` bỏ qua timeout, password, TLS và database index
- **Vị trí:** `config/UnifiedRedisConfig.java` (dòng 27–45)
- **Hiện trạng:** Đã khai báo `@Value("${spring.data.redis.timeout:2000ms}")` nhưng **không áp dụng**. `RedisStandaloneConfiguration` chỉ truyền `(redisHost, redisPort)` — bỏ qua `password`, `username`, `ssl`, `database`.
- **Tác động:** Không thể bật xác thực Redis/TLS ở production; lệnh treo khi Redis chậm vì không có command timeout.
- **Cách sửa:** Bổ sung `spring.data.redis.password`, `username`, `database`, `ssl.enabled` và dùng `LettuceClientConfiguration` gắn `commandTimeout` (đọc từ `Duration`).

#### H-03. `RateLimitingFilter` tin mặc định `X-Forwarded-For` / `X-Real-IP` → dễ bypass rate limit
- **Vị trí:** `shared/security/RateLimitingFilter.java` (dòng 61–62, 126–140, 143–151)
- **Hiện trạng:**
  - `rate.limit.trust-proxy-headers` mặc định `true` → client chỉ cần giả mạo header `X-Forwarded-For` ngẫu nhiên mỗi request là bypass hoàn toàn rate limit.
  - `shouldNotFilter()` bỏ qua `/actuator/` và `/api/internal/`, nhưng **không khớp `/api/actuator/`** (lệch với `SecurityConfig`).
  - Dùng `startsWith("/public/")` nhưng không khớp `/api/public/`, `/api/webchat/public/`, `/api/webhooks/`.
- **Cách sửa:** Đổi mặc định `rate.limit.trust-proxy-headers` sang `false` (chỉ bật khi đứng sau nginx/load balancer ghi đè header); chuẩn hóa danh sách path `public` / `webhook` / `actuator`.

#### H-04. `SecurityConfig`: phạm vi `permitAll()` quá rộng & lặp/lệch rule
- **Vị trí:** `config/SecurityConfig.java` (dòng 156–205)
- **Hiện trạng:**
  - `Swagger UI` (`/swagger-ui/**`, `/v3/api-docs/**`, `/api/swagger-ui/**`, `/api/v3/api-docs/**`) đang `permitAll()` trên mọi profile kể cả production.
  - `GET /api/v1/packages/**`, `/api/payment/packages/**` đang `permitAll()` — cần kiểm tra lại không lộ endpoint quản trị gói/draft/inactive.
  - `/api/public/payment/**` và `/api/public/simple-payment/**` vẫn `permitAll()` ở filter chain (dù controller đã tự check ở từng route — nên thu hẹp đúng path công khai thực sự như `/health`, `/status/*`, `/webhook`).
  - `/auth/logout-simple`, `/auth/logout-by-token` đang `permitAll()` (cần đối chiếu khi rà `core/identity`).
- **Cách sửa:** Khóa Swagger theo profile (`!prod`) hoặc `hasRole('ADMIN')`; thu hẹp `permitAll()` theo danh sách HTTP method + path cụ thể.

#### H-05. `GrpcResilienceConfig` cấu hình sai thứ tự `ignoreExceptions` làm vô hiệu hóa retry gRPC
- **Vị trí:** `core/grpc/resilience/GrpcResilienceConfig.java` (dòng 68–86)
- **Hiện trạng:**
  ```java
  .retryOnException(e -> {
      if (e instanceof StatusRuntimeException grpcEx) { ... }
      ...
  })
  .ignoreExceptions(IllegalArgumentException.class)
  .ignoreExceptions(io.grpc.StatusRuntimeException.class)
  ```
  Trong Resilience4j, `ignoreExceptions` **được ưu tiên hơn** `retryOnException` → **mọi `StatusRuntimeException` (`UNAVAILABLE`, `DEADLINE_EXCEEDED`, `ABORTED`, `INTERNAL`) đều KHÔNG bao giờ được retry!**
- **Cách sửa:** Xóa dòng `.ignoreExceptions(io.grpc.StatusRuntimeException.class)` (giữ logic lọc mã lỗi trong `retryOnException`, đồng thời cân nhắc **không retry** `INTERNAL` với mutation không idempotent).

#### H-06. `GlobalExceptionHandler` lộ chi tiết nội bộ & tin header client chưa xác thực
- **Vị trí:** `shared/exceptions/GlobalExceptionHandler.java` (dòng 146–152, 169, 184, 281–283, 329, 345, 439–460)
- **Hiện trạng:**
  - `handleAuthenticationException` (dòng 282) trả thẳng `ex.getMessage()` về client.
  - `handleMethodArgumentTypeMismatchException` (dòng 148–152) trả `ex.getCause().getMessage()` / `ex.getMessage()` (có thể lộ tên class/enum/converter nội bộ).
  - `addContextToErrorResponse` (dòng 445–459) copy trực tiếp header client `X-User-ID` và `X-Tenant-ID` vào body `ErrorResponse` mà không đối chiếu `SecurityContext` / `TenantContext`.
- **Cách sửa:** Ẩn thông điệp exception thô ở `AuthenticationException` và `TypeMismatchException` (chỉ log server-side); lấy `userId`/`tenantId` từ context đã xác thực (hoặc bỏ khỏi response lỗi) và sanitise `X-Correlation-ID`/`X-Request-ID`.

#### H-07. `DLQManagementService` & `DLQManagementController`: nguy cơ mất message & thiếu validate queue
- **Vị trí:**
  - `shared/messaging/DLQManagementController.java` (dòng 55, 73–118, 124–148)
  - `shared/messaging/DLQManagementService.java` (dòng 78–114, 119–148, 248–266)
- **Hiện trạng:**
  1. `inspectDLQ()` dùng `template.receive()` rồi `template.send()` lại (mất message nếu process crash giữa chừng, làm sai thứ tự queue và mất metadata gốc).
  2. `findAndRemoveMessage()` chỉ pop **đúng 1 message đầu queue**; nếu không khớp ID thì đẩy lại xuống cuối queue rồi trả `null` — hoàn toàn không tìm được message thứ 2 trở đi.
  3. `replayMessage` và `replayAllMessages` **không kiểm tra `dlqName` kết thúc bằng `.dlq`** và **không allowlist `originalQueue`** (admin nhầm/bị lợi dụng có thể gửi message sang queue bất kỳ).
  4. Cả `DLQManagementService` lẫn `KafkaDlqService` trả raw `e.getMessage()` về client.
- **Cách sửa:** Allowlist tên queue/DLQ từ cấu hình `RabbitMQConfig`; sửa `inspectDLQ` dùng AMQP `basicGet` với `requeue=true` (hoặc management HTTP API); sửa `findAndRemoveMessage` duyệt có giới hạn + `basicNack(requeue=true)` để không làm mất message; ẩn raw `e.getMessage()`.

#### H-08. `KafkaDlqService` rò rỉ `AdminClient` & thiếu allowlist/validate topic
- **Vị trí:** `shared/messaging/KafkaDlqService.java` (dòng 38–45, 48–69, 109–138)
- **Hiện trạng:** Tạo `AdminClient.create(...)` trong constructor nhưng không có `@PreDestroy` đóng kết nối; `countRecords()` gọi `partitionsFor()` 2 lần; `pollLastRecords()` không kiểm tra `maxRecords <= 0` hoặc `topic` rỗng; `listDlqTopics()` trả raw `e.getMessage()`.
- **Cách sửa:** Thêm `@PreDestroy` đóng `adminClient`, validate `maxRecords` (`1..500`), gọi `partitionsFor()` 1 lần, kiểm tra allowlist DLT topic và chuẩn hóa thông báo lỗi.

#### H-09. `HubSecurityInterceptor` sai logic nghiêm trọng (hiện chưa được đăng ký — rủi ro nếu ai đó gắn lại)
- **Vị trí:** `shared/security/HubSecurityInterceptor.java` (dòng 25–142)
- **Hiện trạng:**
  - `isOwnerOrAdmin()` (dòng 139–141) trả `true` cho **mọi `ROLE_USER`**.
  - Dùng role không nhất quán với hệ thống (`TENANT_ADMIN`, `CONFIG_ADMIN`, `MESSAGE_ADMIN`, `SYSTEM_ADMIN`).
  - `validateBillingHub()` chặn cứng mọi method khác `GET` (sẽ làm gãy toàn bộ API thanh toán nếu đăng ký).
  - Hiện grep toàn dự án **không thấy nơi nào đăng ký** bean này (dead code nhưng vẫn là `@Component`).
- **Cách sửa:** Xóa bỏ (vì phân quyền thực tế đã đi qua `SecurityConfig` + `@PreAuthorize` + `TenantPermissionValidator`), không để tồn tại bean bảo mật sai làm nhầm lẫn dev sau.

---

### 2.3 Mức độ Trung bình (Medium)

#### M-01. `UploadSafetyValidator` thiếu kiểm tra magic bytes / decode nội dung ảnh thật
- **Vị trí:** `shared/storage/UploadSafetyValidator.java` (dòng 15–46)
- **Hiện trạng:** Chỉ kiểm tra phần mở rộng (`jpg`, `jpeg`, `png`, `webp`) và header `Content-Type.startsWith("image/")` (dễ spoof, chấp nhận file HTML/JS đổi đuôi `.png`). Đã ghi nhận liên đới từ `nang-cap-goi-tenant.md` (H-07).
- **Cách sửa:** Đọc magic bytes (JPEG `FF D8 FF`, PNG `89 50 4E 47`, WebP `RIFF....WEBP`) và/hoặc decode thử với `ImageIO.read(...)` (kèm giới hạn kích thước pixel chống image bomb).

#### M-02. `KafkaConfig` thiếu đồng nhất `group.id` và thiếu error/retry guard theo loại lỗi
- **Vị trí:** `config/KafkaConfig.java` (dòng 65, 77–80, 122–125)
- **Hiện trạng:** `consumerFactory()` hardcode `group.id = "facebook-consumer-group"` cho **toàn bộ** Kafka listener dùng chung factory; `FixedBackOff(2000L, 3)` retry cả lỗi deserialization/validation không thể tự phục hồi; replication factor cố định `1` (chỉ phù hợp single-broker).
- **Cách sửa:** Cấu hình `group.id` / replication factor qua properties; thêm `errorHandler.addNotRetryableExceptions(IllegalArgumentException.class, ...)` để gửi lỗi poison-pill thẳng vào DLT.

#### M-03. `GrpcTracingInterceptor` chỉ log `traceId`/`spanId` mà không khôi phục Span/MDC
- **Vị trí:** `config/GrpcTracingInterceptor.java` (dòng 46–64)
- **Hiện trạng:** Phía server parse `traceparent` nhưng chỉ `log.debug(...)`, không mở span mới và không đưa vào `MDC`, đồng thời `GrpcMetricsInterceptor` (`core/grpc/metrics/GrpcMetricsInterceptor.java:109-110`) tính `serviceName`/`methodName` nhưng không dùng tag, và **cả hai interceptor hiện chưa thấy được đăng ký** trên server/client gRPC (chỉ `GrpcFailureInterceptor` được gắn ở `IdentityGrpcServerConfig` và `AppGrpcServerConfig`).
- **Cách sửa:** Đăng ký thống nhất `GrpcFailureInterceptor`, `GrpcTracingInterceptor` và `GrpcMetricsInterceptor` qua builder dùng chung, đồng thời propagate span/MDC đúng chuẩn Micrometer Tracing (bắt buộc clear MDC trong `finally`).

#### M-04. `GrpcFailureRecorder` lưu không giới hạn & có thể chứa thông tin nhạy cảm
- **Vị trí:** `shared/grpc/GrpcFailureRecorder.java` (dòng 21–32) và `shared/grpc/GrpcFailureController.java`
- **Hiện trạng:** Lưu nguyên `status.getDescription()` xuống DB (có thể chứa message/exception nội bộ), không có job dọn dữ liệu cũ (retention) và không cắt độ dài.
- **Cách sửa:** Redact/cắt ngắn `statusDescription` (ví dụ tối đa 500 ký tự), thêm scheduled purge cho bản ghi cũ (>30 ngày).

#### M-05. `SecurityUtils` dùng reflection `setAccessible(true)` & fallback `defaultTenantId` nguy hiểm
- **Vị trí:** `shared/security/SecurityUtils.java` (dòng 73–148)
- **Hiện trạng:** Dùng reflection đọc field `tenantId` trên `principal`/`details` (dễ vỡ với Java module system / class rename và nuốt lỗi) và cung cấp `getCurrentTenantIdOrDefault(Long)` dễ dẫn đến fallback sai tenant ở code nghiệp vụ.
- **Cách sửa:** Định nghĩa interface chuẩn (ví dụ `TenantAwarePrincipal`) thay reflection; gắn `@Deprecated` hoặc xóa `getCurrentTenantIdOrDefault` nếu không còn caller.

#### M-06. `LLMHealthIndicator` gọi API OpenAI/Claude trực tiếp trên endpoint public `/actuator/health`
- **Vị trí:** `config/health/LLMHealthIndicator.java` (dòng 29–119) và `config/SecurityConfig.java:167`
- **Hiện trạng:** `/actuator/health` đang `permitAll()`. Nếu LLM provider được cấu hình, mỗi lần probe health sẽ gọi `healthCheck("system-check")` ra ngoài (chậm, tốn quota/rate limit LLM) và trả chi tiết `openaiError`/`claudeError` nếu cấu hình Actuator hiển thị detail.
- **Cách sửa:** Chuyển LLM check sang cache ngắn (ví dụ 60–120s) hoặc đưa vào readiness group/admin health riêng, tránh lộ thông tin lỗi provider.

#### M-07. `JacksonConfig` có thể fallback sai múi giờ khi chuỗi ngày không chuẩn & `Protobuf` module
- **Vị trí:** `config/JacksonConfig.java` (dòng 58–66, 70–77)
- **Hiện trạng:**
  - Khi `parseUtcLocalDateTime` ném lỗi, code nuốt lỗi rồi fallback `LocalDateTime.parse(text)` (dễ lỗi với chuỗi có offset lạ).
  - `gen.writeRawValue(JsonFormat.printer().print(value))` tạo JSON hợp lệ cho protobuf message nhưng chưa cấu hình giới hạn/loại bỏ trường nhạy cảm khi trả trực tiếp protobuf ra HTTP response (liên đới `C-06` ở `nang-cap-goi-tenant.md`).
- **Cách sửa:** Giữ contract UTC hiện có nhưng hạn chế trả trực tiếp protobuf ra controller (ưu tiên typed DTO).

#### M-08. `WebClientConfig` thiếu timeout kết nối/đọc
- **Vị trí:** `config/WebClientConfig.java` (dòng 10–19)
- **Hiện trạng:** `WebClient.builder()` không cấu hình `connectTimeout` / `responseTimeout` → các service dùng bean chung (`WebhookService`, gọi API ngoài) có thể treo thread vô hạn khi bên thứ ba chậm.
- **Cách sửa:** Cấu hình Reactor Netty `HttpClient` với `connectTimeout` (5s) và `responseTimeout` (15–30s) qua properties.

#### M-09. `ApiRateLimiterConfig` comment lệch cấu hình thật & `OpenApiConfig` hardcode `localhost`
- **Vị trí:**
  - `config/ApiRateLimiterConfig.java` (dòng 40–46, 80): cấu hình `authRateLimit = 100 req/sec` nhưng log/comment ghi `10/sec` — quá lỏng đối với endpoint đăng nhập/đăng ký (chống brute-force kém).
  - `config/OpenApiConfig.java` (dòng 31): hardcode server URL `http://localhost:8080`.
  - `config/SecurityHeadersConfig.java` (dòng 50–57): CSP cho phép `'unsafe-inline' 'unsafe-eval'` trên `script-src` (nên ghi nhận lộ trình siết bằng nonce khi tách frontend/admin).
  - `config/LocationCacheConfig.java` & `config/CacheConfig.java`: cần rà trùng lặp bean cache nếu còn định nghĩa song song.
  - `shared/address/controller/AddressController.java`: trả `badRequest().build()` / `notFound().build()` rỗng body thay vì `ApiResponse.error(...)`.

---

### 2.4 Thành phần đang là stub / code chết cần xử lý

| Thành phần | Vị trí | Hiện trạng | Hành động đề xuất |
|---|---|---|---|
| `HubSecurityInterceptor` | `shared/security/HubSecurityInterceptor.java` | `@Component` không được đăng ký; logic quyền sai nghiêm trọng | Xóa bỏ (đã nêu ở **H-09**) |
| `EventHandler` | `shared/messaging/EventHandler.java` | ~30 method `handle*Event()` chỉ ghi log, không có nghiệp vụ | Đánh giá caller; xóa các stub không dùng hoặc nối đúng consumer |
| `SagaManager` | `shared/saga/SagaManager.java` | Lưu `runningSagas` hoàn toàn trong RAM (`ConcurrentHashMap`), mất state khi restart, `generateSagaId()` dùng `Math.random()` | Nếu chưa dùng thực tế thì đánh dấu experimental/gỡ bỏ; nếu dùng thì persist DB + UUID |
| `GrpcTracingInterceptor` & `GrpcMetricsInterceptor` | `config/` & `core/grpc/` | Có định nghĩa `@Component` nhưng chưa đăng ký trên gRPC server/client | Gắn vào builder dùng chung (xem **M-03**) |
| `AddressService` | `shared/address/service/AddressService.java:249` | Check debug `street.contains("gradlew")` | Xóa bỏ |

---

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

### 3.1 Nhóm CÓ nguy cơ gãy runtime nếu sửa đơn lẻ (bắt buộc sửa đồng bộ)

| Mã | Thành phần liên quan | Rủi ro nếu sửa thiếu đồng bộ | Cách vá an toàn |
|---|---|---|---|
| **C-01** | `WebConfig.java`, `SecurityConfig.java`, `SecurityHeadersConfig.java`, env `ALLOWED_ORIGINS` | Bỏ `allowedOriginPatterns("*")` ở `WebConfig` nếu `ALLOWED_ORIGINS` trên môi trường deploy thiếu domain frontend/widget → **frontend bị chặn CORS toàn bộ**. | Kiểm tra `ALLOWED_ORIGINS` ở `app-deploy/env.example` & server trước khi gỡ CORS khỏi `WebConfig` / `SecurityHeadersConfig`. |
| **C-02** | 3 file `*WebSocketConfig.java`, `WEBSOCKET_ALLOWED_ORIGIN_PATTERNS` | Siết origin trên WebSocket mà thiếu domain production → **mất kết nối realtime** notification/presence/takeover. | Dùng chung env `WEBSOCKET_ALLOWED_ORIGIN_PATTERNS` với danh sách domain production/dev đầy đủ. |
| **C-03** | `CacheConfig.java`, `UnifiedRedisConfig.java` | Đổi `DefaultTyping.EVERYTHING` sang allowlist có thể gây lỗi deserialize các key cũ đang nằm trong Redis hoặc DTO chưa nằm trong allowlist. | Test round-trip tất cả cache chính (`tenants`, `tenant-roles`, `packages`, `licenses`, `users`, ...) và flush Redis cache cũ khi deploy. |
| **H-01** | 5 file `*DatabaseConfig.java` | Đổi 4 config dùng `@Qualifier("userDataSource")` thay vì tự tạo pool mới cần đảm bảo không tạo vòng phụ thuộc `@DependsOn` giữa Flyway và EMF. | Sửa đồng bộ `UserHubConfig`, `HubDatabaseConfig`, `SpokesDatabaseConfig`, `FacebookDatabaseConfig`, `MinioDatabaseConfig` và chạy full test startup. |
| **H-02** | `UnifiedRedisConfig.java` | Nếu bật `password`/`ssl` mà env dev không có hoặc format `timeout` sai → **app không kết nối được Redis**. | Chỉ set password/username khi không rỗng (`StringUtils.hasText`), giữ default `ssl.enabled=false`, `timeout=2000ms`. |
| **C-06** | `MultiFlywayConfig.java` | Bật `validateOnMigrate=true` trên DB cũ từng sửa checksum có thể chặn app start. | Chạy `flyway validate` thử trên bản sao DB trước; sửa/repair history nếu cần trước khi bật mặc định trên prod. |

### 3.2 Nhóm thay đổi hành vi nhẹ có chủ đích
- **C-04 (`AddressController`):** User/tenant khác quyền sẽ bị `403` thay vì đọc/sửa được (cần test lại luồng sửa địa chỉ user và tenant trên frontend).
- **C-05 (`EncryptionUtils`):** Phải giữ nhánh giải mã tương thích ngược cho ciphertext cũ (`v1`) trước khi rotate credential của `MarketplaceCredentialEncryptionService`.
- **H-03 (`RateLimitingFilter`):** Trên production sau nginx phải bật `rate.limit.trust-proxy-headers=true` rõ ràng trong env deploy; mặc định `false`.
- **H-04 (`SecurityConfig` Swagger):** Tắt/khóa Swagger ở prod, giữ mở ở `dev`/`staging`.
- **H-05 (`GrpcResilienceConfig`):** Bỏ `ignoreExceptions(StatusRuntimeException.class)` sẽ làm gRPC thực sự retry các lỗi tạm thời — đảm bảo **không** retry lỗi mutation không idempotent.

### 3.3 Nhóm an toàn tuyệt đối
- **H-06** (`GlobalExceptionHandler` ẩn raw message & không tin `X-User-ID`/`X-Tenant-ID` client header)
- **H-07 / H-08** (`DLQManagement*`, `KafkaDlqService` đóng `AdminClient`, allowlist queue/topic)
- **H-09** (xóa `HubSecurityInterceptor` dead code)
- **M-01** (`UploadSafetyValidator` thêm kiểm tra magic bytes)
- **M-02 / M-03 / M-04 / M-05 / M-06 / M-08 / M-09** (dọn `gradlew`, timeout `WebClient`, redaction `GrpcFailureRecorder`, tách auth rate limit, cache LLM health)

---

## 4. Kế hoạch hoàn thiện theo đợt

### Đợt 1 (P0 — An toàn cao, ít rủi ro gãy app)
- [x] **C-04:** Siết kiểm tra quyền user/tenant trên toàn bộ `AddressController`; xóa check debug `"gradlew"` ở `AddressService`.
- [x] **H-05:** Gỡ `.ignoreExceptions(StatusRuntimeException.class)` trong `GrpcResilienceConfig` và tinh chỉnh danh sách mã gRPC được retry.
- [x] **H-06:** Ẩn raw exception message trong `GlobalExceptionHandler` và ngừng copy `X-User-ID`/`X-Tenant-ID` từ header client.
- [x] **H-07 / H-08:** Allowlist queue/DLQ ở `DLQManagementController`/`DLQManagementService`, inspect Rabbit không ACK message, giới hạn replay đúng queue gốc; thêm allowlist topic và `@PreDestroy` đóng `AdminClient` ở `KafkaDlqService`.
- [x] **H-09:** Xóa `HubSecurityInterceptor` (dead code sai logic quyền).
- [x] **M-01:** Kiểm tra magic bytes (JPEG/PNG/WebP) + decode ảnh an toàn trong `UploadSafetyValidator`.

### Đợt 2 (P1 — Đồng bộ cấu hình & môi trường)
- [x] **C-01:** Gom CORS về `SecurityConfig`; loại CORS MVC trùng và chặn wildcard credential. Cập nhật `ALLOWED_ORIGINS` trong `app-deploy/env.example`.
- [x] **C-02:** Áp `WebSocketOriginPolicy` dùng chung cho cả 3 `*WebSocketConfig`, chặn wildcard tùy ý.
- [x] **C-03:** Siết `RedisCacheTypeValidator` allowlist cho `CacheConfig` & `UnifiedRedisConfig`; test round-trip.
- [x] **C-05:** Nâng `EncryptionUtils` lên `AES/GCM/NoPadding`, giữ đọc legacy CBC, constant-time SHA verify, sửa card mask và vô hiệu hóa ECB/MD5/XOR/Caesar/password helpers.
- [x] **H-01:** Các bean `sharedDataSource`, `spokesDataSource`, `facebookDataSource`, `minioDataSource` alias về `userDataSource`; EntityManager/transaction manager/DB Flyway không tự tạo pool trùng.
- [x] **H-02:** Áp dụng timeout, password, username, database và SSL trong `UnifiedRedisConfig`.
- [x] **H-03 / H-04:** Mặc định `rate.limit.trust-proxy-headers=false`, chuẩn hóa `shouldNotFilter` theo context path; khóa Swagger bằng `hasRole('ADMIN')`, thu hẹp public package/payment routes và kiểm tra package active.

### Đợt 3 (P2 — Hardening, observability & dọn stub)
- [x] **C-06:** Mặc định `validate-on-migrate=true`, `outOfOrder=false`; loại `*:pending` khỏi ignore patterns và cho phép cấu hình missing migrations/legacy theo profile.
- [x] **M-02:** Kafka đã thêm not-retryable exceptions; deserialization/poison-pill không retry. Group ID/replication vẫn nên đặt theo deployment nhưng không còn lỗi retry.
- [x] **M-03:** `GrpcTracingInterceptor` nối traceparent hợp lệ vào MDC và đã đăng ký cho tenant/identity/app server; tenant client gắn tracing/metrics.
- [x] **M-04:** `GrpcFailureRecorder` redact secret/token và cắt 500 ký tự; thêm purge theo retention 30 ngày.
- [x] **M-05:** `SecurityUtils` bỏ reflection tenantId và thêm `TenantAwarePrincipal`; giữ fallback cũ `@Deprecated(forRemoval=true)` nhưng không còn caller trong hạ tầng.
- [x] **M-06:** `LLMHealthIndicator` cache 120 giây, ẩn provider error chi tiết và health details chỉ hiển thị khi authorized.
- [x] **M-07:** Jackson đã kiểm tra offset ISO và legacy/plain local; Protobuf serializer giữ nguyên JSON module.
- [x] **M-08:** WebClient có timeout/codec giới hạn; auth rate-limit giảm 10 req/sec và timeout 100ms.
- [x] **M-09:** `SagaManager` chặn bước vượt size và test hoàn tất; `EventHandler` không còn stub ném exception khi chưa có processor.

---

## 5. Kế hoạch kiểm thử & lệnh xác minh

- **Đã chạy trong lượt chuẩn hóa trước:**
   - `cd backend && ./gradlew test --tests 'com.chatbot.config.*'` — pass.
   - `cd backend && ./gradlew test --tests 'com.chatbot.shared.*'` — pass.
- **Đã chạy trong lượt đối chiếu DoD & regression chéo (`2026-12-24`, chạy tách từng suite):**
   - `cd backend && ./gradlew test --tests 'com.chatbot.spokes.marketplace.*' --no-daemon` — **pass (1 suite, 3 tests, 0 lỗi/skip)**.
   - `cd backend && ./gradlew test --tests 'com.chatbot.core.identity.*' --no-daemon` — **pass (15 suites, 120 tests, 0 lỗi/skip)**.
   - `cd backend && ./gradlew test --tests 'com.chatbot.core.webchat.*' --no-daemon` — **pass (5 suites, 16 tests, 0 lỗi/skip)**.
   - `cd backend && ./gradlew test --tests 'com.chatbot.spokes.webchat.*' --no-daemon` — **pass (1 suite, 7 tests, 0 lỗi/skip)**.
   - `cd backend && ./gradlew test --tests 'com.chatbot.core.payment.*' --tests 'com.paymenttest.PaymentSimulationAuthorizationTest' --no-daemon` — **pass (33 suites, 130 tests, 0 lỗi/skip)**.
- **Đã bổ sung và chạy test gRPC resilience:**
   - `cd backend && ./gradlew test --tests 'com.chatbot.core.grpc.resilience.GrpcResilienceConfigTest' --no-daemon` — **pass (2 tests)**; transient `UNAVAILABLE` retries to the configured attempt limit, while `INVALID_ARGUMENT` and `PERMISSION_DENIED` are not retried.
- **Chưa có / chưa kiểm tra:**
   - Xác nhận env trên deployment thật: `ALLOWED_ORIGINS`, `WEBSOCKET_ALLOWED_ORIGIN_PATTERNS`, `rate.limit.trust-proxy-headers`, và đăng ký/hoạt động của gRPC interceptors.
- Chạy từng selector riêng để tránh lỗi `too many clients already` của Testcontainers khi nhiều Spring context cùng mở pool.

---

## 6. Tiêu chí hoàn thành (Definition of Done)

- [x] Toàn bộ **Đợt 1** và **Đợt 2** đã sửa, review và pass các suite mục tiêu *(đã xác minh code; pass `config`, `shared`, `marketplace`, `identity`, `webchat`, `payment` và `GrpcResilienceConfigTest`)*.
- [x] Chỉ còn 1 nguồn cấu hình CORS (`SecurityConfig`) và 1 nguồn cấu hình origin WebSocket (`WebSocketOriginPolicy`, không còn `*` mặc định).
- [x] Redis cache đã bỏ `LaissezFaireSubTypeValidator` và dùng allowlist `RedisCacheTypeValidator` *(chủ đích giữ `ObjectMapper.DefaultTyping.EVERYTHING` trong `CacheConfig`/`UnifiedRedisConfig` để round-trip Java `record`/DTO `final`, đã kiểm chứng bởi `RedisCacheSerializationSecurityTest`)*.
- [x] Không còn 5 Hikari pool trùng lặp trỏ vào `app.datasource.user` *(chỉ còn 1 `DataSourceBuilder` mỗi hub riêng biệt; 4 config phụ dùng alias)*.
- [x] `AddressController` kiểm tra đầy đủ ownership/tenant/role; `UploadSafetyValidator` kiểm tra magic bytes *(Apache Tika, WebP header và `ImageIO.read`)*.
- [x] `EncryptionUtils` mặc định `AES/GCM/NoPadding` (`v2:`) và có test tương thích ngược CBC trong `EncryptionUtilsSecurityTest`; `MarketplaceCredentialEncryptionServiceTest` pass 3/3 *(round-trip & fail-closed key; chưa có test ciphertext CBC cũ ở cấp service)*.
- [x] Đã cập nhật trạng thái gói hạ tầng trong `ra-xoat-tung-goi.md`.
