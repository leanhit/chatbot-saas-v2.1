# Kế hoạch đồng bộ Frontend với Backend

> Ngày lập: `2026-12-30` (đối chiếu trực tiếp với backend tại commit `79c233c4`)
> Phạm vi: `frontend/src/**` (`510` lượt gọi API, `14` tham chiếu WebSocket, router/guards, Pinia stores, role UI) đối chiếu với `788` endpoint backend.
>
> **Kết quả quét nhanh:** `441/510` lời gọi khớp chính xác; phần vênh còn lại gồm **lỗi runtime/bảo mật P0**, **lệch hợp đồng API/DTO do các bản vá backend** (OAuth Facebook, `SystemRole` `USER`/`MANAGER`/`ADMIN`, `TenantRole` `OWNER`/`EDITOR`/`MEMBER`), và **nhiều API wrapper cũ/chết chưa dọn**.

---

## 1. Tổng quan mức độ ưu tiên

| Mức | Hạng mục | Số vấn đề | Tác động |
|---|---|---|---|
| **P0** | Lỗi runtime, refresh 401, rò JWT qua URL, Facebook token contract vỡ | **5** | Crash, vòng lặp 401, rò JWT, tạo/sửa kết nối FB bị backend từ chối |
| **P1** | Phân quyền `ADMIN` vs `MANAGER` vs `OWNER`/`EDITOR`/`MEMBER` | **6** | Cho `MANAGER` vào trang `ADMIN` gây `403`, thiếu option `MANAGER`, `TenantRole.ADMIN` ma, nút thao tác hiển thị sai quyền |
| **P2** | Lệch endpoint/DTO đang được UI gọi thật & hợp đồng validation | **6** | `404`, truyền field bị server bỏ qua, thiếu validation client |
| **P3** | Dead API files/methods, duplicate keys, cleanup & bảo mật nhẹ | **6** | Gây nhầm lẫn bảo trì, nguy cơ gọi nhầm route không tồn tại |

---

## 2. P0 — Lỗi nghiêm trọng & broken flows (sửa ngay)

### P0-1. `ReferenceError: validToken` & rò JWT qua query string `?authToken=`
- **Vị trí:**
  - `frontend/src/stores/authStore.js:136-141` *(dùng biến `validToken` chưa khai báo trong `loginWithCredentials` → crash khi `redirect=/api/...`)*
  - `frontend/src/stores/authStore.js:229-235` *(append `?authToken=<JWT>` trong `register`)*
  - `frontend/src/router/index.js:61-65` *(append `?authToken=<JWT>` trong navigation guard)*
- **Rủi ro:** crash runtime + lộ access token trong URL/nginx log/browser history/Referer.
- **Cách sửa:**
  1. Bỏ toàn bộ đoạn append `?authToken=${encodeURIComponent(...)}` ở cả `authStore.js` và `router/index.js`.
  2. Chỉ cho phép `redirect` là relative path nội bộ SPA (`startsWith('/') && !startsWith('//') && !startsWith('/api/')`).
  3. Nếu thực sự cần SSO/callback về endpoint backend, dùng session cookie `HttpOnly` hoặc one-time code ngắn hạn thay vì truyền JWT trần trên URL.

### P0-2. `axios` interceptor thiếu guard `!originalRequest._retry` + logout nhầm khi sai mật khẩu
- **Vị trí:** `frontend/src/plugins/axios.js:116-160` và `EXCLUDED_PATHS` (dòng `28-50`).
- **Vấn đề:**
  1. Dòng `136` gán `originalRequest._retry = true`, nhưng dòng `124` (`if (!isAuthRequest)`) **không kiểm tra `!originalRequest._retry`** → nếu request retry vẫn trả `401`, dễ lặp refresh vô hạn.
  2. Nhánh `else` (dòng `156-160`): mọi `401` trên `/auth/*` (kể cả gõ sai mật khẩu khi `/auth/login`) đều gọi `authStore.logout()` + redirect `/login` (gây reload trắng trang, mất message lỗi).
  3. `EXCLUDED_PATHS` có `'/api/customers/statuses'` (sai prefix: `config.url` là `/customers/statuses`, không có `/api`) và `'/tenants'` khớp theo `.includes('/tenants')` nên **tự động loại bỏ header `X-Tenant-Key` trên mọi URL `/tenants/key/...`**.
  4. `'/images'` khớp theo `.includes('/images')` có thể loại nhầm `X-Tenant-Key` trên route khác chứa chuỗi này.
- **Cách sửa:**
  1. Thêm `&& !originalRequest._retry` ở nhánh refresh.
  2. Không gọi `authStore.logout()` khi `401` đến từ `/auth/login` hoặc `/auth/register`; chỉ logout khi `/auth/refresh-token` fail hoặc token hiện có đã hỏng.
  3. Chuẩn hóa hàm match `EXCLUDED_PATHS` theo exact/prefix (`urlPath === p || urlPath.startsWith(p + '/')`), sửa `'/api/customers/statuses'` → `'/customers/statuses'`, và tách rõ `'/tenants'` (exact POST/GET) khỏi `'/tenants/key/*'`.

### P0-3. Facebook connection tạo/sửa thủ công vẫn gửi `pageAccessToken` (bị backend từ chối)
- **Vị trí:**
  - `frontend/src/api/pennyConnectionApi.js:56,76`
  - `frontend/src/views/penny/connections/components/PennyConnectionModal.vue:138-155, 460, 495, 530, 583, 646`
  - `frontend/src/types/penny.js:924, 970, 989, 1008`
- **Vấn đề:** Backend đã hardening OAuth (`FacebookConnectionControllerOAuthTest`: `rejectsLegacyCreateRequestWithPageToken`, `rejectsTokenUpdatesButAllowsTokenlessConnectionEdits`). Trong khi đó form & API frontend vẫn bắt buộc nhập `pageAccessToken` khi tạo mới và gửi `pageAccessToken` lên cả `POST /connection/facebook` lẫn `PUT /connection/facebook/{id}`.
- **Cách sửa:**
  1. Bỏ field `pageAccessToken` khỏi payload `createConnection` / `updateConnection` (và validation bắt buộc trong `types/penny.js`).
  2. Chuyển luồng tạo kết nối Facebook sang OAuth / `auto-connect` (chỉ giữ form sửa metadata không chứa token: `botName`, `botId`, `fanpageUrl`, `isEnabled`, `isActive`).
  3. Xóa nút copy / input `pageAccessToken` khỏi `PennyConnectionModal.vue` và i18n thừa nếu không còn dùng.

### P0-4. `PennyAutoConnectModal.vue` gọi trực tiếp Facebook Graph API bằng `access_token` trên query string
- **Vị trí:** `frontend/src/views/penny/connections/components/PennyAutoConnectModal.vue:378`
  ```js
  fetch(`https://graph.facebook.com/v18.0/me/accounts?access_token=${userAccessToken.value}`)
  ```
- **Rủi ro:** Lộ user access token qua URL, phụ thuộc CORS/version Graph API ở client, bỏ qua kiểm tra phía server.
- **Cách sửa:** Dùng luồng backend `/connection/facebook/auto-connect` (gửi `userAccessToken` qua POST body HTTPS về server) hoặc thêm endpoint proxy server-side để lấy danh sách pages mà không đưa token lên URL.

### P0-5. `paymentApi.js` gọi endpoint đã xóa `POST /simple-payment/admin/complete/{referenceCode}`
- **Vị trí:** `frontend/src/api/paymentApi.js:65-74` (`manualCompletePayment`)
- **Xác minh backend:** không còn route `simple-payment/admin/complete` trong `backend/src/main/java`.
- **Cách sửa:** Xóa `manualCompletePayment` khỏi `paymentApi.js` (nếu admin cần duyệt thủ công thực sự thì thiết kế endpoint mới kèm audit log + `bankTransactionId` bắt buộc + `hasRole('ADMIN')`, không dùng route chết).

---

## 3. P1 — Đồng bộ phân quyền (`SystemRole` & `TenantRole`)

> Tham chiếu chuẩn tại [QUY_TAC_PHAN_QUYEN.md](./QUY_TAC_PHAN_QUYEN.md):
> - `SystemRole`: **`ADMIN`**, **`MANAGER`**, **`USER`** (độc lập với `TenantRole`).
> - `TenantRole`: **`OWNER`**, **`EDITOR`**, **`MEMBER`**, **`NONE`** (không có `TenantRole.ADMIN`).

### P1-1. Route guard `requiresSystemAdmin` cho phép `MANAGER` vào toàn bộ trang `ADMIN`-only
- **Vị trí:**
  - `frontend/src/router/index.js:84` (`if (to.meta.requiresSystemAdmin && !authStore.isAnyAdmin)`)
  - `frontend/src/router/routes/admin.js:15-24`
  - `frontend/src/components/Sidebar.vue:424` (`v-if="authStore.isAnyAdmin"`)
- **Xác minh backend:**
  - `ADMIN`-only (`hasRole('ADMIN')`): `WebhookController`, `PackageController`, `DiscountController`, `SimplePaymentController` (`/admin/refund`, `/test/simulate-payment`), `AuthController` (`/change-role`), `InvoiceController` (write), `MerchantApiKeyController` (global), `PackageLimitController` (by tenantId), `TenantPackageController` (`/upgrade/{tenantId}`, `/initialize-existing`).
  - `ADMIN` hoặc `MANAGER` (`hasAnyRole('ADMIN', 'MANAGER')`): `AppRegistryController` (write), `PennyMetricsEndpoint`.
- **Cách sửa:**
  1. Tách meta route thành `requiresAdmin` (chỉ `authStore.isAdmin`) và `requiresSystemStaff` (`authStore.isAnyAdmin`).
  2. Gắn `requiresAdmin` cho các trang `ADMIN`-only (`/admin/bank-account`, `/admin/packages`, `/admin/discounts`, `/admin/analytics`, `/admin/webhooks`, `/admin/users`, …) để `MANAGER` không bị vào trang rồi ăn `403`.
  3. Ẩn/hiện từng menu con trong `Sidebar.vue` đúng theo `isAdmin` vs `isAnyAdmin`.

### P1-2. `UserManagement.vue` thiếu option `MANAGER` trong bộ lọc và modal đổi role
- **Vị trí:** `frontend/src/views/admin/UserManagement.vue:41-42, 175-176` *(trong khi map badge dòng `373-375` đã có `MANAGER`)*.
- **Cách sửa:** Thêm `<option value="MANAGER">MANAGER</option>` vào cả dropdown lọc và modal đổi role (chỉ `ADMIN` mới gọi được `PUT /auth/change-role`).

### P1-3. `RoleBadge.vue` vẫn tham chiếu `TenantRole.ADMIN` (không tồn tại)
- **Vị trí:** `frontend/src/components/common/RoleBadge.vue:9, 46, 58` *(trong khi `frontend/src/types/tenant.js:24-28` và backend `TenantRole.java` chỉ có `OWNER`, `EDITOR`, `MEMBER`, `NONE`)*.
- **Cách sửa:** Xóa các nhánh `TenantRole.ADMIN` trong `RoleBadge.vue` (chỉ giữ `OWNER`, `EDITOR`, `MEMBER`, `NONE`).

### P1-4. `Deposit.vue` & `History.vue` tự parse `localStorage.getItem('user')` và không kiểm tra `OWNER`
- **Vị trí:**
  - `frontend/src/views/payment/Deposit.vue:477` (`const isSystemAdmin = JSON.parse(localStorage.getItem('user') || '{}').systemRole === 'ADMIN'`)
  - `frontend/src/views/payment/History.vue:252-255` (tương tự, không reactive khi user đổi state)
- **Xác minh backend:** `POST /simple-payment/deposit`, `cancel`, `retry` bắt buộc **`OWNER`**; `simulate-payment`, `admin/refund` bắt buộc **`ADMIN`**.
- **Cách sửa:**
  1. Thay `localStorage.getItem('user')` bằng `authStore.isAdmin` (reactive computed).
  2. Chuẩn hóa tên getter `isSystemAdmin` → `isAdmin` trong `authStore.js`, `Deposit.vue`, `History.vue`.
  3. Khóa/ẩn nút tạo deposit, hủy, retry cho `EDITOR`/`MEMBER` (chỉ hiển thị cho `OWNER`).

### P1-5. Kiểm tra quyền UI (`OWNER`/`EDITOR`/`MEMBER`) trên các màn hình tenant
- **Hiện trạng:** chỉ `CustomerProfiles.vue:493` có check `['OWNER', 'EDITOR'].includes(tenantStore.currentTenant?.role)`.
- **Cần bổ sung UX guard** (khớp `@PreAuthorize` + `TenantPermissionValidator` backend) để `MEMBER` không thấy nút bấm dẫn tới `403`:
  - `views/penny/bots/`, `rules/`, `flows/`, `knowledge-base/`, `connections/`: chỉ `OWNER`/`EDITOR` được tạo/sửa/xóa.
  - `views/routing/` & `views/admin/RoutingRules.vue`, `SLAMonitoring.vue`, `EscalationTiers.vue`: chỉ `OWNER`/`EDITOR` cấu hình rule.
  - `views/customer/CustomerProfileDetail.vue`: `MEMBER` được tạo feedback/note nhưng **không** được xóa note/feedback/profile.
  - `views/tenant/member/`: chỉ `OWNER` mới mời/đổi role/xóa thành viên hoặc chuyển ownership.
  - `views/tenant/settings/TenantApiKeys.vue`, `TenantWebhooks.vue`: chỉ `OWNER` quản lý.

### P1-6. Rà soát giá trị role/enum trong các màn hình Routing/Agent
- **Vị trí:** `views/tenant/agent/AgentManagement.vue:376` (`<option value="SUPERVISOR">`), `views/routing/EscalationHistory.vue` (`ASSIGN_TO_SUPERVISOR`), `views/routing/TransferHistory.vue` (`SUPERVISOR_REQUEST`), `views/admin/EscalationTiers.vue:172`.
- **Cách sửa:** Đối chiếu với enum backend tương ứng (`AgentRole`, `EscalationAction`, `TransferType`) — giữ nguyên nếu là enum nghiệp vụ hợp lệ, ghi rõ comment phân biệt với `SystemRole`/`TenantRole`.

---

## 4. P2 — Lệch endpoint & DTO đang được UI sử dụng thật

| # | File Frontend | Đang gọi / gửi | Backend thực tế | Hành động |
|---|---|---|---|---|
| **P2-1** | `frontend/src/api/paymentApi.js:163` | `GET /v1/invoices/number/{invoiceNumber}` | `GET /v1/invoices/{invoiceNumber}` (`InvoiceController.java:34`) | Sửa URL bỏ `/number` |
| **P2-2** | `frontend/src/api/routingApi.js:218` | `GET /routing/history/{conversationId}` | `GET /api/routing/intelligent/history/{conversationId}` (`IntelligentRoutingController`) hoặc escalation history | Kiểm tra prefix basePath trong `routingApi.js` và sửa đúng route |
| **P2-3** | `frontend/src/views/penny/knowledge-base/DocumentUpload.vue:326` & `api/pennyApi.js:500-508` | Gửi `uploadedBy` từ client | Backend lấy `uploadedBy` từ user xác thực (bỏ qua giá trị client) | Bỏ field `uploadedBy` khỏi formData/UI |
| **P2-4** | `frontend/src/views/training/CertificationOverview.vue:111, 118, 142, 200, 217` | Input bắt buộc `issuedBy` từ client | Backend bỏ qua `issuedBy`, tự suy ra `permissionValidator.getCurrentUserEmail()` | Bỏ input bắt buộc `issuedBy` (hiển thị read-only nếu cần) |
| **P2-5** | `frontend/src/views/training/TrainingDetail.vue:245` | Gửi `quizScore` chưa validate client | Backend bắt buộc `quizScore` trong `[0, 100]`, URL là `/...` hoặc `http(s)://...` | Thêm validation client `min="0" max="100"` và hiển thị lỗi rõ ràng |
| **P2-6** | `frontend/src/views/auth/ForgotPassword.vue:143-145` & `views/tenant/member/components/InviteMemberTab.vue:225-244` | Giả lập `setTimeout` / `toast.success(...)` dù backend **chưa có** `/auth/forgot-password` và `/invitations/{id}/resend` | Backend chưa implement 2 endpoint này | Ẩn/disable nút hoặc gắn nhãn "Chưa hỗ trợ" thay vì báo thành công giả |

**Kiểm tra thêm đã xác nhận hoạt động đúng (giữ nguyên, chỉ lưu ý):**
- `api/tenantApi.js:45, 55`: `/v1/tenant-packages/current` và `/v1/package-limits/channel-info` **có tồn tại** (qua `ApiConstants.BASE_PATH = "/api/v1"`).
- `stores/tenant/gateway/userInvitationStore.js`: đã truyền `targetToken` vào `tenantApi.acceptInvitation/rejectInvitation` — **chỉ cần đổi tên tham số** `invitationId` → `token` trong `api/tenantApi.js:257, 260` cho đỡ nhầm.
- `api/customerApi.js:6-8`: mặc định `page=0, size=20, sort='updatedAt', direction='desc'` khớp với allowlist của `CustomerController` (cần chặn input `size > 100` nếu UI cho phép nhập tay).
- `views/tenant/settings/TenantApiKeys.vue`: không tham chiếu `keyHash` — sạch.
- `views/payment/Deposit.vue` / `History.vue`: đã gửi `{ reason }` đúng contract `PaymentReasonRequest`.

---

## 5. P3 — Dọn dẹp dead code, duplicate keys & bảo mật nhẹ

### P3-1. Các file API wrapper hoàn toàn không được import (đề xuất xóa sau khi xác nhận)
- `frontend/src/api/auth.js` *(trùng với `usersApi.js`; chứa 6 route chết `/auth/me`, `/auth/refresh`, `/auth/forgot-password`, `/auth/reset-password`, `/auth/check-email`, `/auth/check-username`)*
- `frontend/src/api/botApi.js` *(toàn bộ 17 endpoint `/bots/**` không tồn tại; app đang dùng `pennyApi.js`)*
- `frontend/src/api/fbConnectionApi.js` *(trùng với `pennyConnectionApi.js`; chứa 6 route chết/sai method)*
- `frontend/src/api/tempUserApi.js` *(9 endpoint `/temp-users/**`, `/phone-captured` không tồn tại)*
- `frontend/src/api/professionalApi.js` *(4 endpoint `/professionals/**` không tồn tại; backend dùng `/api/v1/tenant` / `/api/v1/user-info`)*
- `frontend/src/api/imageApi.js` *(4 endpoint `/images/{id}`, `/images/batch`, `/images/statistics`, `/images/owner/**` không tồn tại/sai method)*

### P3-2. Dead methods & duplicate keys trong API files đang dùng
- `frontend/src/api/tenantApi.js`:
  - **Duplicate keys:** `revokeInvitation` (dòng `231` và `278`), `requestJoinTenant` (dòng `237` và `284`).
  - **Dead methods** (backend không có): `uploadTenantFavicon` (`163`), `getTenantStats` (`200`, đang comment ở `TenantOverview.vue:229`), `resendInvitation` (`234`), `getPendingJoinRequests` (`295`), `getPendingInvitations` (`301`), `bulkUpdateMemberRoles` (`313`), `importMembers` (`327`), `getMemberActivityLog` (`337`), `updateMemberProfile` (`343`), `deactivateMember` (`349`), `reactivateMember` (`355`).
- `frontend/src/api/pennyConnectionApi.js` & `frontend/src/stores/pennyConnectionStore.js`:
  - `getConnectionsByType` (non-facebook fallback `/penny/bots/{botId}/connections/by-type/{type}`) và `getConnectionStatistics` (`/penny/bots/{botId}/connections/statistics`) — backend không có.
- `frontend/src/api/usersApi.js:53`: `updateTenantLogo` gọi `PUT /v1/tenant/logo` (backend thực tế là `PUT /tenants/key/{tenantKey}/logo`).
- `frontend/src/api/categoryApi.js:34`: `GET /categories/parent/{parentId}` (backend chỉ có `GET/POST /categories`, `GET/PUT/DELETE /categories/{id}`).
- `frontend/src/api/paymentApi.js`: dọn các hàm stub `throw new Error('... not implemented')` (`validateAmount`, `getPaymentStats`, `exportPaymentHistory`).

### P3-3. Security & hygiene nhẹ
- `frontend/src/views/messages/chat/components/RealTimeMessageIndicator.vue:153`: thay `icon.innerHTML = '<i ...>'` bằng DOM API (`createElement`) hoặc component `<Icon>` để bỏ hẳn `innerHTML`.
- **WebSocket (`takeoverWebSocketService.js`, `presenceWebSocketService.js`, `websocketService.js`):** hiện đều truyền `?token=...&tenantKey=...` trên URL query — cân nhắc chuyển sang short-lived WS ticket nếu triển khai production nghiêm ngặt (lưu ý `VITE`/`VUE_APP_WS_URL` không hardcode `localhost:8080` khi deploy).
- **Bundle & env:** `frontend/package.json` chưa có script `lint` hay unit test (chỉ có `serve`, `dev`, `build`, `windsass`). Nên bổ sung script `lint` (ESLint) hoặc smoke test E2E (Playwright) cho các luồng login → tenant switch → deposit → FB connect → chat.

---

## 6. Lộ trình thực hiện đề xuất (4 đợt nhỏ)

1. **Đợt 1 — P0 (bắt buộc trước khi test E2E / deploy):**
   - Sửa `authStore.js` + `router/index.js` (bỏ `?authToken=`, fix `validToken`).
   - Sửa `plugins/axios.js` (guard `!originalRequest._retry`, xử lý `401` login/register, sửa `EXCLUDED_PATHS`).
   - Sửa `pennyConnectionApi.js` + `PennyConnectionModal.vue` + `types/penny.js` (bỏ `pageAccessToken`).
   - Chuyển `PennyAutoConnectModal.vue:378` khỏi `fetch` Graph API trực tiếp có token trên URL.
   - Xóa `manualCompletePayment` trong `paymentApi.js`.
2. **Đợt 2 — P1 (đồng bộ phân quyền):**
   - Tách `requiresAdmin` vs `requiresSystemStaff` ở `router/index.js`, `router/routes/admin.js`, `Sidebar.vue`.
   - Thêm `MANAGER` vào `UserManagement.vue`.
   - Xóa `TenantRole.ADMIN` ở `RoleBadge.vue`.
   - Chuyển `Deposit.vue` & `History.vue` sang `authStore.isAdmin` + check `OWNER`.
   - Rà UX guard `OWNER`/`EDITOR`/`MEMBER` ở `penny/`, `routing/`, `customer/`, `tenant/`.
3. **Đợt 3 — P2 (sửa endpoint/DTO lệch):**
   - Fix URL `/v1/invoices/{invoiceNumber}` & `/routing/history/{conversationId}`.
   - Bỏ gửi `uploadedBy` (`DocumentUpload.vue`) & `issuedBy` (`CertificationOverview.vue`); thêm bound `[0, 100]` cho `quizScore` (`TrainingDetail.vue`).
   - Tắt thông báo thành công giả ở `ForgotPassword.vue` & `InviteMemberTab.vue`.
   - Đổi tên tham số `acceptInvitation(token)` / `rejectInvitation(token)` trong `tenantApi.js`.
4. **Đợt 4 — P3 (dọn dead code & hygiene):**
   - Xóa 6 API wrapper không dùng (`auth.js`, `botApi.js`, `fbConnectionApi.js`, `tempUserApi.js`, `professionalApi.js`, `imageApi.js`) và các dead methods / duplicate keys trong `tenantApi.js`, `pennyConnectionApi.js`, `usersApi.js`, `categoryApi.js`.
   - Thay `innerHTML` ở `RealTimeMessageIndicator.vue`.
   - Verify build + kiểm tra lại không còn URL chết:
     ```bash
     cd frontend && npm run build
     # chạy lại kiểm tra chéo route frontend <-> backend
     ```

---

## 7. Tiêu chí hoàn thành (DoD)
- [ ] `0` chỗ dùng `?authToken=` hoặc `validToken` chưa khai báo.
- [ ] `axios.js` có `!originalRequest._retry`, không logout khi `401` sai mật khẩu ở `/auth/login`, và không strip `X-Tenant-Key` trên `/tenants/key/*`.
- [ ] Không còn `pageAccessToken` trong payload tạo/sửa kết nối Facebook; không còn `fetch` Graph API từ trình duyệt kèm token trên URL.
- [ ] `MANAGER` chỉ thấy/vào được route `ADMIN|MANAGER`; `UserManagement.vue` có đủ `USER`, `MANAGER`, `ADMIN`; không còn `TenantRole.ADMIN` ở frontend.
- [ ] `Deposit.vue` & `History.vue` dùng reactive `authStore.isAdmin` và khóa thao tác billing theo `OWNER`.
- [ ] Đã sửa P2-1..P2-6 và không còn toast "thành công giả" cho API chưa có backend.
- [ ] Đã dọn 6 file API chết & duplicate keys trong `tenantApi.js`.
- [ ] `cd frontend && npm run build` pass, `git diff --check` sạch, và smoke-test thủ công các luồng chính (login, đổi tenant, tạo bot, kết nối FB OAuth, nạp tiền/hủy/hoàn tiền, phân quyền `ADMIN`/`MANAGER`/`OWNER`/`EDITOR`/`MEMBER`).
