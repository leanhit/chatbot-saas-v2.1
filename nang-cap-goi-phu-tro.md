# Kế hoạch sửa lỗi và hoàn thiện cụm phụ trợ

> Phạm vi: `core/ai` (17), `core/app` (30), `core/analytics` (26), `core/notification` (5), `core/cache` (4), `core/metrics` (7), `core/logging` (4) — 93 file.
> Ngày lập: `2026-12-24`
> Điểm chạm chéo: `core/tenant`, `core/message`, `core/penny`, `config`, shared cache/logging và gRPC.

## 1. Tóm tắt điều hành

`core/ai` đã có một đợt vá tenant authorization và rate-limit; các gói phụ trợ còn lại chưa được rà theo checklist 4 mẫu lỗi.
Không suy rộng trạng thái AI sang `app`, `analytics`, `notification`, `cache`, `metrics` hay `logging`.
Gói này chỉ hoàn tất sau khi rà đủ các gói và chạy regression trực tiếp.

## 2. Danh sách lỗi chi tiết

### 2.1 Critical

Chưa xác nhận; các gói ngoài `core/ai` chưa audit.

### 2.2 High

| Gói | Hiện trạng ban đầu | Trạng thái |
|---|---|---|
| `core/ai` | Suggestion rate limiter fail-open khi Redis lỗi. | Đã chuyển fail-closed. |
| `core/ai` | Request có thể chỉ định agent khác và thiếu tenant context bắt buộc. | Controller kiểm tra tenant/auth và chặn agent khác ngoài admin. |

### 2.3 Medium

| Gói | Hiện trạng ban đầu | Trạng thái |
|---|---|---|
| `core/ai` | Suggestion/sentiment cần tenant isolation. | Giữ tenant-scoped repository; fallback hiện hữu được giữ. |
| Các gói còn lại | Cache namespace/TTL, analytics tenant scope, notification ownership, metric cardinality và log redaction chưa có kết quả rà trong đợt này. | Chưa audit. |

### 2.4 Stub / chưa hoàn thiện

`core/app`, `core/analytics`, `core/notification`, `core/cache`, `core/metrics`, `core/logging`: chưa audit. Xác minh semantics `agentId` với user ID trong `core/ai` vẫn cần trước khi chốt ownership policy.

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

- `core/ai` fail-closed có thể trả lỗi khi Redis unavailable; error mapping phải được kiểm tra cùng API contract.
- Agent ownership phụ thuộc việc `GenerateSuggestionRequest.agentId` cùng định danh với user hay được map qua entity riêng.
- Các thay đổi cache namespace, metrics labels hoặc log redaction phải giữ tương thích với dashboard/alert và caller.

## 4. Kế hoạch hoàn thiện theo đợt

- [x] Đợt 1 (P0) — Tenant/auth guard và rate limiter fail-closed trong AI suggestion.
- [ ] Đợt 2 (P1) — Xác nhận agent identity mapping và audit app/analytics/notification/cache.
- [ ] Đợt 3 (P2) — Audit metrics/logging, cardinality, retention và regression chéo.

## 5. Kế hoạch kiểm thử & lệnh xác minh

- Đã chạy trước đó: `cd backend && ./gradlew test --tests 'com.chatbot.core.ai.*'` — 15 test pass.
- Cần rerun AI suite sau khi xác nhận agent identity mapping.
- Bổ sung selector riêng cho từng package còn lại sau audit; chưa có kết quả test để báo cáo.

## 6. Tiêu chí hoàn thành (Definition of Done)

- [x] AI tenant/auth/rate-limit patch có test package pass tại lần kiểm trước.
- [ ] Agent/user identifier mapping được xác nhận bằng code/test.
- [ ] Sáu gói phụ trợ còn lại được audit và trạng thái từng gói được ghi rõ.
- [ ] Test suite package và cross-package pass; dashboard/logging contracts không bị gãy.
