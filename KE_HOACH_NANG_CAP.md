# Kế hoạch nâng cấp chatbot-saas-v2.1

**Ngày tạo:** 17/12/2026
**Mục tiêu:** Định vị lại sản phẩm thành **Unified Inbox + Chatbot cho doanh nghiệp nhỏ Việt Nam**, theo hướng ưu tiên cao trong `xu-huong.md` (quản lý tin nhắn khách hàng, mô hình freemium B2B).

---

## 1. Hiện trạng

Dự án đã có sẵn ~70% nền móng:

- Multi-tenant SaaS hoàn chỉnh (8 hub DB, gRPC, tenant isolation).
- Facebook webhook → Penny Bot (chính) / Botpress (fallback).
- Takeover: agent nhận hội thoại từ bot qua WebSocket real-time.
- Billing/Wallet/Package/License: sẵn sàng cho mô hình FREE/PRO/BUSINESS.
- Redis, RabbitMQ (DLQ), MinIO, monitoring.

**Điểm yếu:** chỉ hỗ trợ Facebook; thiếu CRM-lite; chưa có kênh chat website/Zalo.

---

## 2. Lộ trình nâng cấp (3 phase)

### Phase 1 — Unified Inbox mở rộng kênh (ưu tiên cao nhất)

Mục tiêu: gom tin nhắn từ nhiều kênh vào một inbox chung cho agent.

| # | Tính năng | Mô tả | Độ khó | Ghi chú kỹ thuật |
|---|-----------|-------|--------|------------------|
| 1.1 | Web chat widget | Script JS nhúng vào website khách hàng, tin nhắn đi vào cùng inbox | Trung bình | Kênh mới: thêm `ChannelType.WEB`, endpoint public nhận tin nhắn, widget JS + WebSocket |
| 1.2 | Zalo OA | Nhận/gửi tin nhắn Zalo OA qua Official Account API | Cao | Zalo API yêu cầu xác thực doanh nghiệp; webhook + access token refresh |
| 1.3 | Instagram DM | Mở rộng Meta webhook hiện có sang Instagram Business | Trung bình | Cùng Meta app, thêm page subscription Instagram |
| 1.4 | Kênh abstraction layer | Refactor `FacebookWebhookService` → `ChannelAdapter` interface | Trung bình | Điều kiện tiên quyết cho 1.1–1.3; tránh copy-paste per channel |
| 1.5 | Unified conversation view | UI inbox gom mọi kênh, filter theo kênh/nhân viên/trạng thái | Trung bình | Frontend Vue: tab kênh, badge nguồn tin nhắn |

**Deliverable Phase 1:** Agent xử lý được tin nhắn Facebook + web chat trong cùng một màn hình.

### Phase 2 — CRM-lite (tận dụng dữ liệu hội thoại sẵn có)

| # | Tính năng | Mô tả | Độ khó |
|---|-----------|-------|--------|
| 2.1 | Customer profile mở rộng | Tag, ghi chú, nguồn khách, lịch sử mua hàng thủ công | Thấp |
| 2.2 | Pipeline trạng thái khách | Lead → Đang tư vấn → Chốt → Chăm sóc; kéo-thả trên board | Trung bình |
| 2.3 | Nhắc follow-up | Tạo task nhắc gọi/chat lại, hiển thị trong inbox | Thấp |
| 2.4 | Quick reply / mẫu tin nhắn | Thư viện câu trả lời mẫu theo ngành hàng, gán phím tắt | Thấp |
| 2.5 | Báo cáo cơ bản | Số hội thoại, thời gian phản hồi, agent hiệu suất | Trung bình |
| 2.6 | Import/export Excel khách hàng | Đồng bộ với workflow hiện tại của SMB Việt Nam | Thấp |

**Deliverable Phase 2:** Sản phẩm đủ sức cạnh tranh với CRM mini trong bảng xếp hạng xu hướng.

### Phase 3 — AI & monetization

| # | Tính năng | Mô tả | Độ khó |
|---|-----------|-------|--------|
| 3.1 | Penny Bot nâng cấp | Fine-tune theo dữ liệu hội thoại từng tenant, RAG trên tài liệu sản phẩm | Cao |
| 3.2 | AI gợi ý trả lời | Agent bấm 1 nút → AI soạn câu trả lời theo context hội thoại | Trung bình |
| 3.3 | Chatbot builder không cần code | Flow builder trực quan thay vì cấu hình phức tạp | Cao |
| 3.4 | Gói cước theo usage | Tính phí theo số hội thoại/tin nhắn AI thay vì chỉ theo seat | Trung bình |
| 3.5 | Tích hợp sàn TMĐT | Shopee/Lazada chat (nếu API cho phép) | Cao |

---

## 3. Việc cần làm ngay (Sprint 1 — 2 tuần)

1. **Refactor ChannelAdapter** — tách logic kênh khỏi `FacebookWebhookService`, chuẩn bị cho web widget.
2. **Web chat widget MVP** — endpoint nhận tin nhắn public + widget JS nhúng + hiển thị trong inbox hiện có.
3. **Customer profile + tag + ghi chú** — bảng `customer_tag`, `customer_note` trong message hub.
4. **Quick reply templates** — CRUD mẫu tin nhắn, phân quyền theo tenant.

## 4. Quyết định cần chốt trước khi code

- [ ] Thứ tự kênh: web widget trước (dễ, kiểm soát được) hay Zalo OA trước (thị trường VN lớn)?
- [ ] Zalo OA: doanh nghiệp đã có Zalo OA xác thực chưa? (yêu cầu bắt buộc của Zalo API)
- [ ] Mô hình giá: giữ package theo seat hay chuyển sang usage-based?
- [ ] Có giữ Botpress fallback không hay tập trung Penny Bot?

## 5. Rủi ro

- **Zalo API**: chính sách thay đổi thường xuyên, cần theo dõi.
- **Meta API**: review app cho Instagram/TikTok cần thời gian.
- **Chi phí AI**: Penny Bot per-message cost — cần tính vào gói cước.
- **Nợ kỹ thuật**: 30 file docs vừa dọn cho thấy nhiều plan dở dang — nên chốt Phase 4 trước khi thêm tính năng mới.

## 6. KPI đề xuất

- Phase 1: 1 tenant pilot chạy web widget + Facebook trong 1 inbox.
- Phase 2: 3 tenant trả phí gói PRO dùng CRM-lite.
- Phase 3: tỷ lệ tin nhắn do AI xử lý > 60% trên tenant pilot.
