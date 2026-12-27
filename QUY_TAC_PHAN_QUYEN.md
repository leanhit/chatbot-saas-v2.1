# Quy tắc phân quyền hệ thống và tenant

> Ngày chốt: `2026-12-25`
> Nguyên tắc cốt lõi: **`SystemRole` và `TenantRole` là hai trục quyền độc lập.**
> `SystemRole` quản lý toàn hệ thống/ứng dụng; `TenantRole` quản lý tài nguyên bên trong từng tenant.

---

## 1. SystemRole (cấp hệ thống)

Enum chuẩn: `com.chatbot.core.identity.model.SystemRole`

| Role | Vai trò | Phạm vi quyền |
|---|---|---|
| `ADMIN` | Quản trị cao nhất (thay thế `SYSTEM_ADMIN` cũ) | Toàn quyền cấu hình hệ thống, quản lý user/role `MANAGER`, thay đổi trạng thái tenant (`ACTIVE`/`SUSPENDED`), webhooks/invoice/API keys cấp hệ thống, endpoint test/admin. |
| `MANAGER` | Quản lý hệ thống được `ADMIN` phân quyền | Quản lý vận hành hệ thống theo các API được cấp rõ ràng (không tự nâng quyền lên `ADMIN`, không thay đổi cấu hình bảo mật tối cao nếu chưa được cấp). |
| `USER` | Người dùng ứng dụng thông thường | Không có quyền quản trị hệ thống; quyền trong từng tenant phụ thuộc hoàn toàn vào `TenantRole`. |

### Cơ chế Break-glass cho `ADMIN` truy cập dữ liệu tenant
- Đường xử lý nghiệp vụ thông thường **bắt buộc** đi theo `TenantRole` (`OWNER`/`EDITOR`/`MEMBER`).
- Khi cần hỗ trợ khẩn cấp / kiểm tra chéo tenant, `ADMIN` chỉ đi qua `TenantAccessGuard` (`allowAdmin()`), **luôn ghi audit log** với action `ADMIN_BREAK_GLASS_TENANT_ACCESS` (ai truy cập, tenant nào, thao tác gì).
- **Không** dùng bypass ngầm cho `SystemRole.ADMIN` ở các mutation thông thường nếu chưa có audit log.

---

## 2. TenantRole (cấp tenant)

Enum chuẩn: `com.chatbot.core.membership.model.TenantRole`

| Role | Quyền trong tenant | Giới hạn |
|---|---|---|
| `OWNER` | Toàn quyền tenant: quản lý thành viên & phân quyền (`EDITOR`/`MEMBER`), billing/gói cước, merchant API keys của tenant, chuyển quyền sở hữu, xóa tenant. | Chỉ thao tác trong tenant của chính mình. |
| `EDITOR` | CRUD bot, rules, KB, flow, routing, escalation, supervisor session, báo cáo/analytics, customer/profile/tag, kết nối kênh. | **Không** chuyển ownership, **không** xóa tenant, **không** đổi gói/billing hoặc tạo deposit/refund. |
| `MEMBER` | Xem & xử lý hội thoại, follow-up, transfer, AI suggestion/sentiment; **được** tạo feedback, tạo customer note, và cập nhật tiến độ training của chính mình. | **Không** sửa cấu hình bot/rules/KB/routing/báo cáo, **không** xóa note/feedback/dữ liệu khách hàng, **không** quản lý thành viên/billing. |
| `NONE` | Không thuộc tenant (sentinel mặc định). | Bị từ chối (`403`) trên mọi tài nguyên tenant. |

---

## 3. Quy tắc cài đặt trong mã nguồn

1. **API cấp hệ thống:** dùng `@PreAuthorize("hasRole('ADMIN')")` (hoặc `hasAnyRole('ADMIN', 'MANAGER')` khi endpoint được giao cho `MANAGER`).
2. **API cấp tenant:** dùng `@PreAuthorize("isAuthenticated()")` và kiểm tra quyền qua `TenantPermissionValidator` / `TenantAccessGuard` (`requireActiveMember`, `requireOwnerOrEditor`, `requireOwner`).
3. **Không** dùng các role/authority không tồn tại như `TENANT_ADMIN`, `BOT_OWNER`, `SUPERVISOR`, `AGENT`, `APP_MANAGER` trong `@PreAuthorize`.
4. Mọi dữ liệu DB lưu `system_role = 'SYSTEM_ADMIN'` được chuyển sang `'ADMIN'` qua migration `backend/src/main/resources/db/migration/user/V3__standardize_system_role.sql`.

---

## 4. Trạng thái đồng bộ

- [x] Chuẩn hóa enum `SystemRole` (`USER`, `MANAGER`, `ADMIN`), migration `user/V3__standardize_system_role.sql`.
- [x] Đồng bộ toàn bộ `SYSTEM_ADMIN` → `ADMIN` trong backend (`Webhook`, `Invoice`, `MerchantApiKey`, `PaymentAnalytics`, `SimplePayment`, `TenantService`, `TenantAccessGuard`) và tests.
- [x] Đồng bộ frontend (`authStore.js`, `UserManagement.vue`, `History.vue`, `Deposit.vue`).
- [x] Đã tách độc lập `TenantRole` ở `AnalyticsController`, `ReportController`, `IntelligentRoutingController`, `IntelligentEscalationController`, `IntelligentSupervisorController`, `AiSuggestionController`, `SentimentController`.
- [x] Đã dọn toàn bộ `@PreAuthorize` cũ (`TENANT_ADMIN`, `BOT_OWNER`, `APP_MANAGER`, `OWNER`, `EDITOR`) ở:
  - `UsageBillingController`, `KnowledgeDocumentController`, `KnowledgeBaseController`, `BotFlowController`, `EscalationTicketController` (chuyển sang `isAuthenticated()` + `TenantPermissionValidator`; thêm `findByIdAndBotIdAndTenantId` cho `EscalationTicketRepository`).
  - `PennyMetricsEndpoint` (`hasAnyRole('ADMIN', 'MANAGER')`), `AppRegistryController` (`hasAnyRole('ADMIN', 'MANAGER')` cho ghi, `isAuthenticated()` cho đọc).
- [x] Tenant-scoped `ADMIN` access now goes through `TenantAccessGuard.allowAdminBreakGlass(...)` or `allowOwnerOrAdminBreakGlass(...)`, which records `ADMIN_BREAK_GLASS_TENANT_ACCESS` and rejects missing tenant/email. Applied to membership/invitation/join-request operations, tenant update/delete/logo, gRPC tenant access, takeover overrides, Facebook token/replay access, and existing Facebook/Penny break-glass paths.
- [x] Removed the unaudited `TenantPermissionValidator.isAdminOrOwner(...)` shortcut; `canAssignRole(...)` no longer grants system admins implicit tenant-role assignment. User-specific address routes no longer bypass ownership for system admins.
- System-level `ADMIN` checks remain for explicitly global operations such as user management, tenant status administration, and gRPC system-admin endpoints; these are not tenant-data break-glass paths.
- *(In `backend/src/main/java/`, only `AuthService.java` bootstrap and `TenantPermissionValidator.isAdmin()` inspect `SystemRole.ADMIN` directly; other call sites use the validator or audited guard.)*
