# Ma trận phân quyền đã chốt

> Trạng thái: đã quyết định và đồng bộ theo [QUY_TAC_PHAN_QUYEN.md](./QUY_TAC_PHAN_QUYEN.md). Tài liệu đó là nguồn chuẩn chi tiết.

## SystemRole

- Chỉ dùng `ADMIN`, `MANAGER`, `USER`; migration đổi dữ liệu `SYSTEM_ADMIN` sang `ADMIN` và `@PreAuthorize` dùng authority tương ứng.
- `ADMIN` quản trị cấp hệ thống. `MANAGER` chỉ có quyền vận hành ở các API được cấp rõ ràng. `USER` không có quyền quản trị hệ thống; quyền tenant được quyết định bởi `TenantRole`.

## ADMIN truy cập dữ liệu tenant

- Luồng nghiệp vụ thông thường luôn kiểm tra `TenantRole`; không có bypass ngầm cho `ADMIN`.
- Hỗ trợ khẩn cấp dùng `TenantAccessGuard.allowAdminBreakGlass(...)` và bắt buộc ghi audit `ADMIN_BREAK_GLASS_TENANT_ACCESS` gồm người thao tác, tenant và hành động.

## TenantRole

| Role | Quyền đã chốt | Giới hạn |
|---|---|---|
| `OWNER` | Toàn quyền trong tenant; quản lý thành viên và phân quyền; billing/gói; chuyển ownership; xóa tenant. | Chỉ trong tenant của mình. |
| `EDITOR` | Quản lý bot, rules, knowledge base, routing, báo cáo, customer và kết nối kênh. | Không chuyển ownership, xóa tenant, đổi billing/gói, hoặc tạo deposit/refund. |
| `MEMBER` | Xem và xử lý hội thoại, follow-up, transfer, AI suggestion/sentiment; tạo feedback, customer note và cập nhật tiến độ training của chính mình. | Không quản lý cấu hình, thành viên, billing; không xóa note, feedback hoặc dữ liệu khách hàng. |
| `NONE` | Không có quyền tenant. | Bị từ chối truy cập tài nguyên tenant. |
