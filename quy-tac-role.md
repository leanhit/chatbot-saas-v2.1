2. Ma trận quyền cần chốt trước khi sửa đồng bộ
Chuẩn hóa SystemRole:
Chuyển sang đúng ADMIN, MANAGER, USER (cần migration đổi SYSTEM_ADMIN → ADMIN và thống nhất toàn bộ @PreAuthorize)?

Quyền của ADMIN  với dữ liệu bên trong tenant:
Hay vẫn giữ break-glass bypass (chỉ đọc/hỗ trợ khẩn cấp và bắt buộc ghi audit log)?

Ranh giới giữa EDITOR và MEMBER trong tenant:
OWNER: toàn quyền tenant, quản lý thành viên/phân quyền EDITOR/MEMBER, billing/gói, chuyển ownership, xóa tenant.
EDITOR: tạo/sửa/xóa bot, rules, KB, routing, report, customer, kết nối kênh (không chuyển ownership, không xóa tenant, không đổi gói/billing?).
MEMBER: xem & xử lý hội thoại/follow-up/transfer/AI suggestion — xác nhận có được tạo feedback, note, cập nhật tiến độ training của chính mình không - có