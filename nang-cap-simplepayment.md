# Kế hoạch sửa lỗi và hoàn thiện gói `simplepayment`

> Phạm vi rà soát: `backend/src/main/java/com/chatbot/core/payment/transaction/**` cùng các thành phần liên quan trực tiếp (`gateway`, `invoice`, `plan`, `common/audit`, `PaymentHubConfig`, `SecurityConfig`).
> Ngày lập: 2026-12-22

---

## 1. Tóm tắt điều hành

Gói `simplepayment` hiện đang ở trạng thái **chuyển đổi dở dang (migration in progress)**. Có nhiều lỗi **Critical/High** ảnh hưởng trực tiếp tới tính đúng đắn tài chính (nâng gói/xuất hóa đơn/bắn webhook khi đơn còn `PENDING`), cô lập dữ liệu multi-tenant (`extractUserId()` trả `0L`, `validateTenantAccess()` rỗng, thiếu check `tenantId` khi hủy đơn/đọc trạng thái), an toàn giao dịch (`completePayment()` không lock và không check hết hạn, listener chạy trước commit), và cấu hình JPA (`deleteByTenantId` sai transaction manager, entity shadow `createdAt`).

Trước khi bật thanh toán thật trên production, **bắt buộc hoàn tất Phase 1 (P0) và Phase 2 (P1)**.

### Cập nhật triển khai

- Các sửa lỗi cốt lõi về trạng thái thanh toán, tenant/ownership, `AFTER_COMMIT`, QR BIDV, invoice, retry và ledger số dư đã được triển khai.
- Kiểm thử `./gradlew test --tests 'com.chatbot.core.payment.*'` đã pass; migration V5–V7 được kiểm tra trên PostgreSQL cô lập, bao gồm unique bank transaction ID, refund outbox, và mapping `created_at`. Full `./gradlew build` đã thử nhưng integration contexts vượt giới hạn kết nối PostgreSQL của Testcontainers (`too many clients already`).
- Đã sửa test security configuration để không bị component-scan vào application context; payment suite và PostgreSQL integration tests chạy lại pass. Lần xác minh gần nhất chạy 129 test thuộc payment suite và simulation authorization, không có lỗi hoặc test bị bỏ qua.
- Đơn nạp hiện trả QR payload cho frontend; frontend dùng payload để dựng ảnh QR.
- Đã thêm khóa/idempotency cho xử lý nâng gói, invoice, refund. Webhook event được ghi idempotently vào outbox trong `BEFORE_COMMIT` cùng payment transaction; dispatcher retry có lưu trạng thái qua restart và gửi `X-Webhook-Delivery-Id` ổn định. Delivery vẫn là at-least-once nếu endpoint nhận request nhưng DB chưa kịp commit trạng thái `SENT`.
- Simulation đã gom về `SimplePaymentController`, validate request/amount, chỉ dành cho `SYSTEM_ADMIN`, có feature flag tắt ở prod; frontend gọi endpoint đã bảo vệ này.
- Đã gỡ Redis payment subscriber `PaymentEventListener` và hai topic không có publisher; simulation local hoàn tất qua controller có xác thực. Chỉ đưa lại pub/sub khi có provider tin cậy, xác minh chữ ký/transaction, idempotency và retry rõ ràng.
- Các API tạo/đọc/hủy/refund/retry, debug và SSE đã map lỗi sang status phù hợp với body `ApiResponse`; lỗi nội bộ không trả message thô. SSE dọn từng emitter khi gửi lỗi, không xóa nhầm subscriber mới. Test controller/SSE mục tiêu đã pass.
- `debug/context` cũng xác minh membership của user với tenant context trước khi trả dữ liệu; public status chỉ trả reference/status/timestamps, không trả thông tin user hay số tiền.
- Đã chuẩn hóa role endpoint: cấu hình bank/webhook và thao tác refund/simulate yêu cầu `SYSTEM_ADMIN`; analytics chỉ cho OWNER tenant hiện tại hoặc `SYSTEM_ADMIN`; invoice đọc theo user/tenant, còn sửa/xóa chỉ `SYSTEM_ADMIN`. Merchant API key CRUD/rotate giới hạn theo OWNER của tenant key hoặc `SYSTEM_ADMIN`; tác vụ deactivate hàng loạt chỉ cho `SYSTEM_ADMIN`. Refund dùng payment outbox + saga retry giữa payment DB và user-balance DB; endpoint trả `202` và báo `REFUND_PENDING` đến khi hoàn tất. Khi refund payment nâng gói, giữ entitlement hiện tại và ghi audit yêu cầu manual review. Nghiệp vụ xác nhận hiện không áp dụng hạn mức nạp theo tháng.
- Discount validation hiện yêu cầu danh tính đã đăng nhập và lấy user ID từ principal, không tin `userId` trong query/body; code và amount POST được validate thay vì thay bằng ID/amount mặc định.
- Đã tránh đếm trùng metric tạo/hoàn tất giữa service và AOP; retry ghi `PAYMENT_RETRIED` trên reference mới và không tăng metric tạo thêm lần nữa. Khi hoàn tất payment, bank transaction ID bắt buộc và được trim; nhánh payment hết hạn cũng tăng metric expired.
- `cancelPayment` và `retryPayment` xác minh tenant membership trước kiểm tra OWNER. Bank webhook từ chối payload `records` nhiều giao dịch thay vì chỉ xử lý record đầu tiên; bank transaction ID được trim trước idempotency/completion.
- Cấu hình beneficiary bank hiện chỉ đọc từ env/config triển khai; API ghi `/admin/bank-info` đã bị gỡ, UI admin chỉ hiển thị. `PaymentBankConfig` validate account number, bank BIN và các trường bắt buộc khi khởi động.
- Theo yêu cầu chạy local, adapter/đối soát SePay/Casso/BIDV thật và cấu hình webhook bên ngoài được **tạm hoãn**. Chỉ bật thanh toán thật sau khi hoàn tất các mục này và kiểm thử trên môi trường phù hợp.

---

## 2. Danh sách chi tiết các lỗi đã phát hiện

### 2.1 Mức độ Nghiêm trọng (Critical)

#### C-01. Bắn `PaymentCompletedEvent` ngay khi mới tạo đơn `PENDING`
- **Vị trí:** `backend/src/main/java/com/chatbot/core/payment/transaction/service/SimplePaymentService.java` (dòng 60–82)
- **Hiện trạng:** Trong `createDeposit()`, sau khi lưu bản ghi với `status = PaymentStatus.PENDING`, service lập tức gọi:
  ```java
  eventPublisher.publishEvent(new PaymentCompletedEvent(
      this, referenceCode, userId, tenantId, request.amount(), request.currency(),
      null, request.targetPackageId(), savedPayment.getCreatedAt(), request.description()
  ));
  ```
- **Tác động:** Khách **chưa thanh toán** nhưng 4 `@Async @EventListener` vẫn chạy ngay:
  1. `PaymentPackageUpgradeService.handlePaymentCompletedEvent` (dòng 41–62): nâng cấp gói miễn phí.
  2. `InvoiceService.handlePaymentCompletedEvent` (dòng 34–49): xuất hóa đơn sớm.
  3. `WebhookService.handlePaymentCompletedEvent` (dòng 47–62): bắn webhook `PAYMENT_COMPLETED` giả.
  4. `PaymentSseService.handlePaymentCompletedEvent` (dòng 83–99): gửi sự kiện `payment_completed` (`status = "COMPLETED"`) qua SSE.
- **Cách sửa:**
  - Xóa hoàn toàn lời gọi `eventPublisher.publishEvent(new PaymentCompletedEvent(...))` khỏi `createDeposit()`.
  - Nếu cần phát sự kiện lúc tạo đơn, tạo riêng `PaymentCreatedEvent` (không dùng lại `PaymentCompletedEvent`).
  - Chỉ bắn `PaymentCompletedEvent` duy nhất trong `completePayment()` sau khi cập nhật trạng thái từ `PENDING` → `COMPLETED` thành công.

#### C-02. `PaymentContextService` bị stub → vô hiệu hóa cô lập user & tenant
- **Vị trí:** `backend/src/main/java/com/chatbot/core/payment/transaction/service/PaymentContextService.java` (dòng 19–24, 29–47, 52–55)
- **Hiện trạng:**
  - `extractUserId(UserDetails)` luôn trả về `0L` (placeholder).
  - `validateTenantAccess(Long userId, Long tenantId)` rỗng (no-op).
  - `extractTenantId()` fallback header `X-Tenant-ID`, trong khi client/frontend gửi `X-Tenant-Key`.
- **Tác động:**
  - Mọi đơn nạp đều bị lưu với `user_id = 0`.
  - `getUserPayments(userId, tenantId)` trả chung toàn bộ đơn của tenant cho mọi user.
  - Kết hợp với `SimplePaymentController.cancelPayment()` (dòng 278–286) chỉ kiểm tra `payment.getUserId().equals(userId)` (luôn là `0L.equals(0L)`) và **không kiểm tra `tenantId`** → `OWNER` của tenant A có thể hủy đơn của tenant B nếu biết `referenceCode`.
- **Cách sửa:**
  - Inject `UserRepository` (giống `PaymentAnalyticsController`) để tra cứu `userId` từ `userDetails.getUsername()` (email/username); ném ngoại lệ rõ ràng nếu không tìm thấy user.
  - Triển khai `validateTenantAccess(userId, tenantId)` dùng service phân quyền tenant hiện có (từ chối nếu `tenantId == null` hoặc user không thuộc tenant).
  - Thống nhất đọc tenant từ `TenantContext.getTenantId()`; nếu cần fallback thì đồng bộ với `X-Tenant-Key` thông qua `TenantResolver` thay vì parse số từ `X-Tenant-ID`.
  - Trong `cancelPayment()`, truy vấn bằng `findByReferenceCodeAndTenantId(referenceCode, tenantId)` và kiểm tra cả `tenantId` lẫn `userId` (hoặc `OWNER` của đúng tenant).

#### C-03. Sai `transactionManager` trong `SimplePaymentRepository.deleteByTenantId`
- **Vị trí:** `backend/src/main/java/com/chatbot/core/payment/transaction/repository/SimplePaymentRepository.java` (dòng 76–79)
- **Hiện trạng:**
  ```java
  @Modifying
  @Transactional(value = "messageTransactionManager", rollbackFor = Exception.class)
  @Query("DELETE FROM SimplePayment p WHERE p.tenantId = :tenantId")
  void deleteByTenantId(@Param("tenantId") Long tenantId);
  ```
- **Nguyên nhân:** `PaymentHubConfig.java` (dòng 23–34) gắn package `com.chatbot.core.payment.transaction.repository` với `paymentEntityManagerFactory` và `paymentTransactionManager`, không phải `messageTransactionManager`.
- **Tác động:** Gọi `deleteByTenantId` sẽ lỗi transaction/datasource hoặc không rollback đúng.
- **Cách sửa:** Đổi sang `value = "paymentTransactionManager"`.

#### C-04. Shadowing cột `created_at` trong `SimplePayment` (và `PaymentAuditLog`)
- **Vị trí:**
  - `backend/src/main/java/com/chatbot/core/payment/transaction/model/SimplePayment.java` (dòng 67–70) — kế thừa `BaseEntity` (`createdAt` dòng 24–26)
  - `backend/src/main/java/com/chatbot/core/payment/common/audit/PaymentAuditLog.java` (dòng 73–76) — kế thừa `BaseCreatedEntity`
- **Hiện trạng:** Entity con khai báo lại field `private LocalDateTime createdAt` với `@CreatedDate` và `@Column(name = "created_at")`, trùng cột với superclass.
- **Tác động:** Gây xung đột mapping/JPA Auditing (`DuplicateMappingException` hoặc giá trị `createdAt` giữa lớp cha và con không đồng bộ).
- **Cách sửa:** Xóa field `createdAt` bị trùng trong `SimplePayment` (và kiểm tra/xóa trong `PaymentAuditLog` sau khi đối chiếu `BaseCreatedEntity`). Đảm bảo `SimplePayment.builder()` hoặc `@PrePersist` không phụ thuộc field shadow; nếu cần giữ builder set `createdAt`, cấu hình `@SuperBuilder` trên `BaseEntity` hoặc để JPA Auditing tự điền.

---

### 2.2 Mức độ Cao (High)

#### H-01. Race condition & thiếu kiểm tra hết hạn trong `completePayment()`
- **Vị trí:** `backend/src/main/java/com/chatbot/core/payment/transaction/service/SimplePaymentService.java` (dòng 144–193)
- **Hiện trạng:**
  - Đọc `findByReferenceCode()` không khóa bản ghi, kiểm tra `status != PENDING` rồi mới `save()`.
  - Hai webhook hoặc 2 lần gọi `simulatePayment` đồng thời có thể cùng vượt qua check `PENDING`, ghi đè lẫn nhau và bắn `PaymentCompletedEvent` 2 lần.
  - Không kiểm tra `payment.getExpiresAt().isBefore(now)` → đơn quá hạn vẫn được hoàn thành.
  - Không kiểm tra idempotency theo `bankTransactionId` (1 mã giao dịch ngân hàng có thể gán cho nhiều đơn).
- **Cách sửa:**
  - Dùng câu lệnh atomic conditional update trong `SimplePaymentRepository` (`UPDATE SimplePayment p SET p.status = 'COMPLETED', p.bankTransactionId = :bankTxId, p.completedAt = :now WHERE p.referenceCode = :ref AND p.status = 'PENDING' AND (p.expiresAt IS NULL OR p.expiresAt > :now)`) hoặc `@Lock(LockModeType.PESSIMISTIC_WRITE)` trên query đọc.
  - Chỉ bắn `PaymentCompletedEvent`, ghi audit và tăng metric khi số dòng cập nhật == `1` (hoặc trạng thái chuyển đổi hợp lệ sau khi giữ lock).
  - Thêm unique constraint (hoặc check tồn tại) cho `bank_transaction_id` khi khác `NULL`.

#### H-02. Listener dùng `@Async @EventListener` thay vì `@TransactionalEventListener(AFTER_COMMIT)`
- **Vị trí:**
  - `PaymentSseService.java` (dòng 83–85)
  - `WebhookService.java` (dòng 47–50, 68–71)
  - `InvoiceService.java` (dòng 34–37)
  - `PaymentPackageUpgradeService.java` (dòng 41–44)
- **Tác động:** Listener có thể thực thi trước khi transaction `completePayment()` commit xong, hoặc vẫn gửi SSE / webhook / nâng gói / xuất hóa đơn **ngay cả khi DB rollback**.
- **Cách sửa:**
  - SSE, nâng gói và invoice chỉ chạy sau commit (`AFTER_COMMIT`) và cần guard idempotency.
  - Webhook ghi delivery vào `webhook_delivery_outbox` trong `BEFORE_COMMIT` trên cùng payment transaction; scheduler gửi sau commit, retry bằng payload đã lưu và đẩy delivery terminal vào DLQ.
  - Outbox delivery là at-least-once; consumer cần deduplicate theo `X-Webhook-Delivery-Id`.

#### H-03. Nuốt `InsufficientPermissionException` thành HTTP `400 Bad Request`
- **Vị trí:** `SimplePaymentController.java`
  - `createDeposit` (dòng 83–97)
  - `cancelPayment` (dòng 274–293)
  - `retryPayment` (dòng 351–364)
- **Hiện trạng:** `throw new InsufficientPermissionException(...)` nằm trong khối `try { ... } catch (Exception e)` nên bị bắt lại và trả `400 Bad Request` thay vì `403 Forbidden`.
- **Cách sửa:**
  - Bắt riêng `InsufficientPermissionException` → trả `403 Forbidden` (hoặc đưa check ra ngoài `try`, để `GlobalExceptionHandler` xử lý thống nhất).
  - Bắt riêng `PaymentNotFoundException` → trả `404 Not Found`.

#### H-04. Thiếu kiểm tra tenant/ownership khi đọc trạng thái & subscribe SSE
- **Vị trí:**
  - `SimplePaymentController.checkPaymentStatus` (dòng 108–121)
  - `SimplePaymentController.subscribePaymentEvents` (dòng 414–417)
  - `SecurityConfig.java` (dòng 186–191): `/api/public/simple-payment/**` và `/api/simple-payment/events/**` đều `permitAll()`.
- **Tác động:** Bất kỳ ai biết/đoán được `referenceCode` đều xem được số tiền, mô tả, gói mục tiêu, `bankTransactionId` và nghe luồng SSE realtime của giao dịch tenant khác.
- **Cách sửa:**
  - Với endpoint authenticated (`/api/simple-payment/status/{referenceCode}`, `/api/simple-payment/events/{referenceCode}`): yêu cầu xác thực, validate `tenantId` bằng `findByReferenceCodeAndTenantId`.
  - Với endpoint public (nếu thực sự cần cho trang QR không đăng nhập): dùng short-lived signed token hoặc chỉ trả trạng thái tối thiểu (`PENDING`/`COMPLETED`/`EXPIRED`), ẩn `description`, `bankTransactionId`, `targetPackageId`; đồng thời áp dụng rate-limit.

---

### 2.3 Mức độ Trung bình (Medium)

#### M-01. Phân quyền role không nhất quán giữa các endpoint admin
- **Hiện trạng ban đầu:** Cấu hình bank và payment analytics dùng `ADMIN`, trong khi refund/simulation dùng `SYSTEM_ADMIN`; public simulation bị trùng endpoint và đã được gỡ trong M-02.
- **Lưu ý thực tế:** Khi test `POST /api/simple-payment/test/simulate-payment` ngày 22/12/2026 bằng tài khoản `theanh.it@gmail.com` (JWT hợp lệ), server trả `403 FORBIDDEN` do thiếu `ROLE_SYSTEM_ADMIN`.
- **Cách sửa:** Đã chuẩn hóa ma trận: bank config/webhook registry, refund/simulation, cập nhật/xóa invoice và thao tác merchant API key xuyên tenant yêu cầu `SYSTEM_ADMIN`; analytics, invoice đọc theo user/tenant và merchant API key theo tenant cho phép OWNER phù hợp. `TenantRole` không có `TENANT_ADMIN` riêng, nên OWNER được xác minh bằng `TenantSecurityEvaluator`. Simulation tiếp tục bị khóa bằng feature flag ở production.

#### M-02. `simulatePayment` nhận `amount` nhưng bỏ qua
- **Vị trí:**
  - `SimplePaymentController.java` (dòng 428–440)
  - `PublicSimplePaymentController.java` (dòng 140–152)
- **Hiện trạng:** `PaymentSimulationRequest` có trường `amount`, nhưng controller chỉ lấy `referenceCode` và gọi `completePayment(referenceCode, bankTxId)` mà không so khớp số tiền.
- **Cách sửa:**
  - Validate `request.amount() != null && request.amount().compareTo(BigDecimal.ZERO) > 0`.
  - So khớp `payment.getAmount().compareTo(request.amount()) == 0`; nếu lệch thì từ chối (`400 Bad Request`).
  - Loại bỏ duplicate giữa 2 controller (chỉ giữ 1 endpoint admin có guard môi trường).

#### M-03. Ghi sai `AuditAction` trong `InvoiceService`
- **Vị trí:** `InvoiceService.java` (dòng 54–64) và `PaymentAuditLog.java` (dòng 78–92)
- **Hiện trạng:** `InvoiceService` ghi `AuditAction.PACKAGE_UPGRADED` khi tạo hóa đơn vì enum `AuditAction` chưa có `INVOICE_GENERATED`.
- **Cách sửa:** Bổ sung `INVOICE_GENERATED` (và `INVOICE_CANCELLED`/`INVOICE_REFUNDED` nếu cần) vào `PaymentAuditLog.AuditAction` và cập nhật `InvoiceService`.

#### M-04. `BANK_INFO_STORE` trên RAM tách rời với `DepositMapper` và thiếu validation
- **Vị trí:** `SimplePaymentController.java` (dòng 174–209), `DepositMapper.java` (dòng 24–27), `QRCodeService.java` (dòng 52–59)
- **Hiện trạng ban đầu:** `PUT /admin/bank-info` sửa cấu hình runtime không bền và các thành phần dùng nguồn bank info không đồng nhất.
- **Cách sửa:** Đã dùng `PaymentBankConfig` từ env/config làm nguồn chung, thêm validation lúc khởi động, gỡ API ghi runtime và chuyển trang admin thành read-only.

#### M-05. `PaymentExpirationService` self-invocation cùng 1 transaction
- **Vị trí:** `PaymentExpirationService.java` (dòng 35–57)
- **Hiện trạng:** `expirePendingPayments()` gắn `@Transactional` gọi `this.expirePayment(payment)` trong vòng lặp. Proxy Spring bị bypass nên mọi bản ghi chạy chung 1 transaction; 1 bản ghi lỗi có thể đánh dấu rollback-only cả batch.
- **Cách sửa:** Tách hàm `expireSinglePayment` sang bean riêng hoặc dùng `TransactionTemplate` (`PROPAGATION_REQUIRES_NEW`) cho từng bản ghi; thêm kiểm tra điều kiện `status = PENDING` trước khi update để tránh đụng độ với `completePayment()`.

#### M-06. Lỗi chuẩn VietQR & placeholder ảnh QR trong `QRCodeService`
- **Vị trí:** `QRCodeService.java` (dòng 23–47, 64–68, 94–101)
- **Hiện trạng:**
  - `formatAmount()` nhân `amount` với `100` (coi VND có 2 số thập phân) và hardcode độ dài tag `5407`.
  - Độ dài TLV bị sai: `5910CHATBOT SaaS` (12 ký tự, không phải 10), `6007VIETCOMBANK` (11 ký tự, không phải 7), `62071234567890` (10 ký tự, không phải 7).
  - Không có tag 38 (NAPAS AID + Bank BIN + STK) và tag 62.08 (nội dung chuyển khoản `referenceCode`).
  - `generateQRImage()` trả về Base64 của chuỗi text `"QR_CODE_IMAGE_PLACEHOLDER_..."`.
- **Cách sửa:** Triển khai EMVCo/VietQR đúng chuẩn TLV (tự tính length động, VND không nhân 100, có Bank BIN + account number + `referenceCode` ở tag `62.08`, CRC-16-CCITT chuẩn) và render ảnh PNG bằng ZXing (hoặc trả URL VietQR chính thức theo cấu hình).

#### M-07. Response lỗi không đồng nhất (`ApiResponse`)
- **Vị trí:** `SimplePaymentController.java` (dòng 119, 136, 151), `PublicSimplePaymentController.java` (dòng 71, 101–107, 122–128)
- **Hiện trạng:** Trả `ResponseEntity.badRequest().build()` / `status(UNAUTHORIZED).build()` không có JSON body theo chuẩn `ApiResponse.error(...)`.
- **Cách sửa:** Chuẩn hóa toàn bộ response lỗi dùng `ApiResponse.error(...)` với mã HTTP đúng (`400`/`401`/`403`/`404`/`409`).

#### M-08. Log có thể làm nhiễu hoặc lộ thông tin nhạy cảm
- **Vị trí:** `SimplePaymentController.java` (dòng 204, 430), `PublicSimplePaymentController.java` (dòng 142)
- **Cách sửa:** Không log toàn bộ object `request` hay raw map bank info; chỉ log `referenceCode`, `tenantId`, `userId`, `amount`, trạng thái.

---

### 2.4 Các thành phần đang là stub / chưa hoàn thiện

| Thành phần | Vị trí | Tình trạng hiện tại | Rủi ro nếu gọi |
|---|---|---|---|
| `UserBalanceService` | `transaction/service/UserBalanceService.java` | Ledger DB, lock user, credit/debit và chống lặp theo reference | Ghi ledger và balance atomic trong user DB; không atomic với payment/tenant DB |
| `PaymentRetryService` | `transaction/service/PaymentRetryService.java` | Tạo payment mới với reference code và QR mới | Kiểm tra entitlement/limit vẫn cần thống nhất theo nghiệp vụ |
| `PaymentRefundService` | `transaction/service/PaymentRefundService.java` | Ghi trạng thái `REFUND_PENDING` và refund outbox cùng payment transaction; worker trừ balance idempotently rồi chốt invoice/payment, retry qua restart | Không có atomic commit đa datasource; convergence dựa trên saga và idempotency ledger |
| `PublicSimplePaymentController` | `createDeposit`, `getPaymentHistory` | Có xác thực/kiểm tra user-tenant; simulate đã bỏ khỏi public controller; SSE trả JSON `ApiResponse` cho lỗi 401/403/404 | Cần tiếp tục kiểm thử trên môi trường tích hợp |
| `SimplePaymentService.createDeposit` | `SimplePaymentService.java` | Trả VietQR payload trong response | Xác nhận QR bằng app ngân hàng chỉ làm được khi tích hợp provider thật |
| `SimplePaymentService.checkPendingPayments` | `SimplePaymentService.java` (dòng 225–243) | Vòng lặp rỗng | Không đối soát được giao dịch ngân hàng |
| `SimplePaymentService.getCurrentDepositLimits` | `SimplePaymentService.java` | Trả thống kê số đơn/tổng tiền đã hoàn tất trong tháng; nghiệp vụ hiện không áp dụng hạn mức tháng | Thống kê không phải policy enforcement; thay đổi giới hạn cần quyết định nghiệp vụ mới |
| `BankApiService` | `gateway/service/BankApiService.java` (dòng 25–96) | Mock in-memory + Redis trả UUID ngẫu nhiên; `validateTransaction()` luôn `false` nếu không có trong RAM | Không thể dùng production |
| `WebhookDeliveryOutbox` | `gateway/model/WebhookDeliveryOutbox.java` | Lưu delivery trong transaction thanh toán, retry sau commit, DLQ khi hết lượt | At-least-once; consumer phải deduplicate theo delivery ID |
| Redis payment subscriber | Trước đây `transaction/listener/PaymentEventListener.java` | Đã gỡ vì không có publisher trong ứng dụng; local simulation gọi trực tiếp payment service | Chỉ khôi phục khi có nguồn bank/provider tin cậy, xác minh chữ ký/transaction, idempotency, retry và kiểm thử multi-instance |

---

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

- Thay đổi trạng thái payment/outbox phải cùng transaction; chỉ phát completion effects sau commit.
- Simulation có feature flag và role guard; production phải giữ flag tắt.
- Bank adapter thật, webhook verification/replay protection và consumer dedup còn là production blockers.
- Migration V5–V7 cần preflight duplicate bank transaction/reference data; không bật live payment chỉ dựa trên unit tests.

## 4. Kế hoạch hoàn thiện theo giai đoạn

### Phase 1 (P0 — Bắt buộc sửa ngay: An toàn dữ liệu & cô lập tenant)
- [x] **C-01:** Xóa `PaymentCompletedEvent` khỏi `SimplePaymentService.createDeposit()`.
- [x] **C-02:** Hoàn thiện `PaymentContextService` (`extractUserId` dùng `UserRepository`, `validateTenantAccess` dùng service tenant, đồng bộ `X-Tenant-Key`).
- [x] **C-02:** Sửa `SimplePaymentController.cancelPayment()` kiểm tra `tenantId` (`findByReferenceCodeAndTenantId`) + quyền `OWNER`/chủ sở hữu.
- [x] **C-03:** Đổi `messageTransactionManager` → `paymentTransactionManager` tại `SimplePaymentRepository.deleteByTenantId`.
- [x] **C-04:** Xóa field `createdAt` bị shadow trong `SimplePayment` (và kiểm tra `PaymentAuditLog`).
- [x] **H-01:** Khóa payment khi hoàn tất, chỉ chuyển `PENDING` chưa hết hạn, và ngăn dùng trùng `bankTransactionId` bằng migration unique.
- [x] **H-03:** Không nuốt `InsufficientPermissionException` và `PaymentNotFoundException` thành `400`; trả đúng `403` / `404`.

### Phase 2 (P1 — Toàn vẹn sự kiện, bảo mật API & chuẩn hóa quyền)
- [x] **H-02 (ứng dụng gửi):** Webhook có transactional/idempotent outbox, retry bền qua restart và delivery ID ổn định; nâng gói/invoice có guard idempotency. Delivery vẫn at-least-once.
- [ ] **H-02 (consumer bên ngoài):** Ứng dụng nhận webhook cần deduplicate theo `X-Webhook-Delivery-Id`; chưa có consumer cụ thể trong repository này để triển khai.
- [x] **H-04:** Siết `checkPaymentStatus` và `subscribePaymentEvents` theo tenant/ownership; rà soát lại `permitAll()` trong `SecurityConfig.java` (dòng 186–191).
- [x] **M-01:** Chuẩn hóa quyền: cấu hình bank/webhook và refund/simulate, sửa/xóa invoice, deactivate hàng loạt API key yêu cầu `SYSTEM_ADMIN`; analytics, invoice đọc và CRUD/rotate API key chỉ cho user/OWNER đúng tenant hoặc `SYSTEM_ADMIN`. Test method-security xác nhận OWNER/user hợp lệ và SYSTEM_ADMIN được phép; USER/ADMIN khác tenant bị từ chối.
- [x] **M-01 (simulation):** Chỉ cho `SYSTEM_ADMIN`, feature flag mặc định tắt và tắt trong prod.
- [x] **M-02:** Bắt buộc validate `referenceCode`/`amount`, so khớp số tiền payment và gom simulate về một controller; frontend dùng endpoint cần quyền.
- [x] **M-03:** Thêm `AuditAction.INVOICE_GENERATED` và sửa `InvoiceService`.
- [x] **M-05:** Xử lý expire từng payment bằng conditional update/transaction riêng, tránh một payment lỗi rollback cả lượt quét.
- [x] **M-07 / M-08:** Chuẩn hóa body `ApiResponse` cho lỗi của các luồng chính, API phụ, debug và SSE; status SSE phù hợp, không trả lỗi nội bộ. Rà soát log không ghi raw bank map/request hay email; test controller/SSE mục tiêu đã pass.

### Phase 3 (P2 — Hoàn thiện nghiệp vụ còn stub)
- [x] **M-04 & M-06:** Đưa cấu hình ngân hàng về 1 nguồn (`PaymentBankConfig`), triển khai VietQR TLV chuẩn, và trả QR payload từ `SimplePaymentService.createDeposit()`.
- [x] Dùng env/config triển khai cho bank info, validate cấu hình khi khởi động, gỡ `PUT /admin/bank-info` và chuyển trang admin thành read-only.
- [x] Hoàn thiện `UserBalanceService` (ledger DB, khóa bi quan, `hasSufficientBalance()` đọc số dư thật).
- [x] Hoàn thiện `PaymentRetryService` (tạo payment mới với `referenceCode` và QR mới).
- [x] Chốt policy refund payment nâng gói: giữ entitlement hiện tại, không tự downgrade; ghi audit “pending manual review”.
- [x] Hoàn thiện tính nhất quán xuyên datasource của refund bằng payment outbox + saga retry; user-balance debit idempotent theo reference, payment/invoice/webhook chỉ hoàn tất sau ledger.
- [x] Enforce min/max giao dịch và currency được khai báo trong `simplepayment.payment` tại `createDeposit()`.
- [x] Nghiệp vụ xác nhận hiện không giới hạn số tiền/số đơn nạp theo tháng; `getCurrentDepositLimits()` chỉ trả thống kê, không phải enforcement.
- [x] Triển khai `PublicSimplePaymentController.createDeposit` và `getPaymentHistory` có xác thực user/tenant.
- [ ] Bổ sung adapter đối soát ngân hàng thật (SePay/Casso/VietQR webhook hoặc bank API) thay `BankApiService` mock, gắn lại vào `checkPendingPayments()` và webhook handler có verify HMAC + chống replay.
- [x] Gỡ Redis payment subscriber và hai topic chết vì không có publisher trong ứng dụng; chỉ khôi phục khi hoàn tất tích hợp provider có xác minh giao dịch, idempotency/retry và kiểm thử nhiều instance.

---

## 5. Kế hoạch kiểm thử (Test & Verification)

1. **Unit / Contract test**
   - [x] `createDeposit()` lưu `PENDING` và **không** phát `PaymentCompletedEvent`.
   - [x] `createDeposit()` từ chối amount ngoài min/max cấu hình, currency không hỗ trợ và amount VND lẻ.
   - [x] `completePayment()` thành công đúng 1 lần khi 2 thread gọi đồng thời (PostgreSQL race test).
   - [x] `completePayment()` từ chối đơn `EXPIRED`, `CANCELLED`, `FAILED`, đơn đã `COMPLETED`, và bank transaction ID đã dùng cho payment khác.
   - [x] `completePayment()` từ chối bank transaction ID thiếu/rỗng, trim ID hợp lệ và tăng metric expired khi đơn quá hạn.
   - [x] `PaymentRetryService` audit reference của payment mới; AOP không tăng trùng metric tạo/hoàn tất.
   - [x] `cancelPayment()` / `retryPayment()` từ chối user ngoài tenant trước khi kiểm tra OWNER.
   - [x] Bank webhook từ chối batch nhiều record thay vì bỏ qua các record sau record đầu tiên.
   - [x] `simulatePayment()` từ chối input thiếu/không hợp lệ và amount lệch; trả `404` khi feature flag tắt.
   - [x] Xác nhận bằng integration test HTTP rằng `simulatePayment()` trả `403` cho user không có `SYSTEM_ADMIN`; `SYSTEM_ADMIN` vào được handler.
   - [x] `cancelPayment()` trả `403` khi user khác tenant hoặc không phải `OWNER` (không còn trả `400`).
   - [x] `checkPaymentStatus()` / `subscribePaymentEvents()` chặn truy cập chéo tenant.
   - [x] `PaymentContextService` trích đúng `userId` và chặn khi user không thuộc tenant.
   - [x] `QRCodeService` sinh payload VietQR đúng TLV length, số tiền VND không nhân 100, CRC-16-CCITT khớp.
   - Webhook outbox giữ payload qua restart, retry cùng delivery ID, đánh dấu thành công khi gửi được và lưu DLQ nguyên payload khi hết lượt.
   - Phát lại cùng payment event không tạo duplicate outbox delivery.
2. **Integration test**
   - Rollback DB trong `completePayment()` → webhook outbox, SSE, Invoice, PackageUpgrade **không** được commit.
   - `SimplePaymentRepository.deleteByTenantId()` chạy đúng trên `paymentTransactionManager`.
   - [x] Chạy Flyway V5–V7 trên schema PostgreSQL cô lập; xác nhận unique bank transaction index từ chối ID trùng, hai outbox được tạo và refund reference unique.
   - [x] Kiểm tra schema payment chỉ có một cột `created_at` cho `SimplePayment`.
   - [x] Gọi đồng thời `completePayment()` từ hai thread trên PostgreSQL; chỉ một lần chuyển trạng thái và một webhook delivery được ghi.
   - Kiểm thử end-to-end luồng: tạo đơn → nhận QR → mô phỏng/webhook thanh toán (đúng chữ ký) → cập nhật `COMPLETED` → xuất invoice → nâng gói → bắn SSE & webhook.

---

## 6. Tiêu chí hoàn thành (Definition of Done)

- [ ] Toàn bộ mục **Phase 1** và **Phase 2** đã được sửa, review và pass test.
- [x] Không còn fallback `0L` cho user ID, `validateTenantAccess` đã kiểm tra membership; `PaymentCompletedEvent` chỉ phát sau khi `completePayment()` thành công, không phát khi tạo đơn.
- [x] Rà soát endpoint `/api/simple-payment/**` và `/api/public/simple-payment/**`: route có dữ liệu tenant kiểm tra membership/ownership hoặc SYSTEM_ADMIN; public status chỉ trả dữ liệu tối thiểu theo reference.
- [x] Endpoint test/simulate bị vô hiệu hóa ở profile `prod` (`simulation-enabled: false` và controller trả 404 khi cờ tắt).
- [x] Backend payment test suite và simulation authorization tests pass (129 tests ở lần chạy gần nhất).
- [x] Tài liệu `backend/docs/api/simple-payment-hub.md` được cập nhật đồng bộ theo contract mới.
