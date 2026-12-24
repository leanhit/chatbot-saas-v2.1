# Quy tắc rà soát và vá lỗi theo từng gói

> Áp dụng cho toàn bộ `30` gói backend trong `backend/src/main/java/com/chatbot/` (~`1.125` file).
> Mục đích: giữ quy trình rà soát đồng nhất, kiểm soát rủi ro gãy runtime khi vá lẻ, và tránh loãng repo bằng quá nhiều file kế hoạch nhỏ.

---

## 1. Nguyên tắc chung

### 1.1 Quy tắc tạo file kế hoạch: tách riêng có chọn lọc
- **Tạo file kế hoạch riêng** khi gói thỏa một trong hai điều kiện:
  - Quy mô lớn (khoảng `≥ 20–30` file), **hoặc**
  - Rủi ro cao: chạm trực tiếp tới xác thực, phân quyền, tiền tệ, dữ liệu khách hàng, upload file, hoặc tích hợp webhook/OAuth bên ngoài.
- **Gộp vào 1 file kế hoạch chung** khi các gói:
  - Nhỏ (`1–17` file), **hoặc**
  - Gắn chặt với nhau về contract/cache/database (phải sửa đồng bộ mới an toàn).
- **Tổng số file kế hoạch mục tiêu:** `14` file theo bảng phân nhóm dưới đây (13 nếu gộp mục #12 thành một file; thay vì `30` file rời rạc).

### 1.2 Quy ước đặt tên & vị trí
- Tên file thống nhất: `nang-cap-goi-<tên>.md` (dùng dấu gạch ngang đơn `-`, chữ thường không dấu).
- Các file kế hoạch cũ đã có được giữ nguyên tên để không mất tham chiếu:
  - `nang-cap-simplepayment.md` (`core/payment/transaction`)
  - `nang-cap-goi-tenant.md` (`core/tenant`)
  - `KE_HOACH_NANG_CAP_FACEBOOK.md` (`spokes/facebook`)
- File điều phối trung tâm: `ra-xoat-tung-goi.md` (giữ trạng thái tổng thể và thứ tự ưu tiên).
- *(Tùy chọn)* Khi hoàn tất nhiều gói, có thể gom toàn bộ vào `docs/audit/` và đánh dấu `[DONE]` ở tiêu đề.

---

## 2. Phân nhóm & Danh sách file kế hoạch

Duyệt từ **Tầng 0 → Tầng 5** (từ hạ tầng/bảo mật nền tảng đi lên nghiệp vụ và phụ trợ).

### 2.1 Nhóm tách file kế hoạch riêng (gói lớn hoặc rủi ro cao)

| # | Tầng | Gói | Số file | File kế hoạch | Trạng thái | Điểm chạm chéo cần lưu ý |
|---|---|---|---|---|---|---|
| 1 | 1 | `core/tenant` | 108 | `nang-cap-goi-tenant.md` | **Đã rà & vá** *(đã xong C/H/M + gRPC `19/19` test)* | `core/identity`, `core/membership`, `core/payment`, `frontend/src/plugins/axios.js` |
| 2 | 1 | `core/identity` | 41 | `nang-cap-goi-identity.md` | Đã vá đợt đầu; package suite từng pass; còn bootstrap multi-instance/logout policy | `core/tenant` (gRPC auth, cache `user-roles`), `core/user`, `config/SecurityConfig` |
| 3 | 2 | `core/payment` *(transaction + phần còn lại: plan/invoice/gateway/merchant/common)* | 107 | `nang-cap-simplepayment.md` + `nang-cap-goi-payment-con-lai.md` | Transaction 129 test pass; phần còn lại đã vá và package suite từng pass; adapter thật/webhook consumer còn mở | `core/tenant`, `core/user`, `core/message` |
| 4 | 2 | `core/customer` | 65 | `nang-cap-goi-customer.md` | Đã vá tenant/CSV; suite package từng pass, cần cross-regression rollout | `core/tenant`, `core/message`, `shared/storage` |
| 5 | 3 | `core/message` | 108 | `nang-cap-goi-message.md` | Đã vá tenant-first; suite rerun pass; WebSocket/agent-role TODO còn mở | `core/tenant`, `core/payment`, WebSocket auth |
| 6 | 3 | `core/penny` | 134 | `nang-cap-goi-penny.md` | Đã vá tenant/public rate-limit; suite rerun pass; sandbox/key binding/prompt tests còn mở | `core/ai`, `core/message`, `spokes/facebook` |
| 7 | 3 | `core/routing` | 54 | `nang-cap-goi-routing.md` | Locks/tenant/constraints đã vá; 143 test từng pass; migration preflight còn mở | `core/message`, `core/tenant`, SLA/auto-assign |
| 8 | 4 | `spokes/facebook` | 91 | `KE_HOACH_NANG_CAP_FACEBOOK.md` | Suite hiện tại pass; legacy P0/P1 text còn cần reconcile với implementation claims | `core/penny`, `core/message`, OAuth/webhook |
| 9 | 5 | `core/training` | 49 | `nang-cap-goi-training.md` | Chưa audit; kế hoạch đã tạo | `shared/storage`, `core/tenant` |

### 2.2 Nhóm gộp file kế hoạch chung (gói nhỏ hoặc gắn chặt nhau)

| # | Tầng | Cụm gói gộp | Tổng file | File kế hoạch | Trạng thái | Lý do gộp & trọng tâm |
|---|---|---|---|---|---|---|
| 10 | 0 | `config` (43) + `shared` (79) + `core/grpc` (3) | 125 | `nang-cap-goi-ha-tang.md` | Config/shared suites và `GrpcResilienceConfigTest` pass; deployment/caller regression còn mở | Nền chung: security, CORS/WS, datasource/tx, exception handling, upload, gRPC |
| 11 | 1 | `core/user` (21) + `core/membership` (30) + `core/license` (16) + `core/config` (20) | 87 | `nang-cap-goi-user-membership-license.md` | Bốn package suites pass lượt chuẩn hóa; tenant/identity cross regression và license nonce còn mở | User/member authorization, ownership transfer, activation, config scopes |
| 12 | 3–5 | **Cụm kênh & phụ trợ:** `spokes/minio` (23), `core/webchat` (12), `spokes/webchat` (1), `spokes/pennybot` (6), `spokes/marketplace` (6), `spokes/social` (5), `core/presence` (3), `core/ai` (17), `core/app` (30), `core/analytics` (26), `core/notification` (5), `core/cache` (4), `core/metrics` (7), `core/logging` (4) | 149 | `nang-cap-goi-kenh-tich-hop.md` + `nang-cap-goi-phu-tro.md` | Webchat 23 test (16 core + 7 adapter) và marketplace 3 test pass `2026-12-24`; AI 15 test từng pass; các gói cùng cụm còn lại chưa audit | Public API, storage safety, tenant scope, cache namespace, metrics/log redaction |

> **Kiểm tra độ phủ:** Toàn bộ `30/30` gói backend được ánh xạ đúng một nhóm. Ma trận hiện hành có 14 file: payment dùng 2 tài liệu (transaction/phần còn lại), cụm #12 dùng 2 tài liệu. Nếu gộp cụm #12 thành một file thì còn 13 file.

---

## 3. Bốn mẫu lỗi ưu tiên quét ở mọi gói

Kinh nghiệm từ `simplepayment` và `tenant` cho thấy phần lớn lỗi lặp lại theo 4 mẫu sau — luôn quét 4 mẫu này trước khi đi vào logic riêng của gói:

1. **Cô lập multi-tenant & phân quyền:** endpoint chỉ kiểm tra `isAuthenticated()` hoặc role toàn cục thay vì membership/role trong đúng `tenantId`; thiếu lọc `is_deleted = false` hoặc `status = ACTIVE`.
2. **Stub / hardcode / bypass còn sót:** secret mặc định, token tĩnh, user ID placeholder (`0L`), endpoint dev/test chưa khóa profile/feature flag, trả thẳng JPA entity chứa credential/hash (`keyHash`, token).
3. **Cache & Transaction:** cache eviction lệch key (`userEmail` vs `userId`), thiếu evict khi đổi quyền/trạng thái (`user-roles`, `tenant-key-info`), sai `transactionManager` giữa các Hub, thiếu `@TransactionalEventListener(AFTER_COMMIT)` hoặc transactional outbox, thiếu khóa chống race condition.
4. **Input / Upload / Error handling:** upload chỉ check MIME/extension chưa check magic bytes, thiếu validate biên (`page < 0`, `size <= 0`, `amount <= 0`), nuốt `InsufficientPermissionException` thành `400`/`500`, log dữ liệu nhạy cảm.

---

## 4. Quy tắc vá an toàn để tránh lỗi cục bộ

1. **Ưu tiên vá nội bộ giữ nguyên contract trước** (sửa bug logic, cache key nội bộ, validate biên, bảo toàn audit/dữ liệu).
2. **Thay đổi phá contract bắt buộc sửa đồng bộ trong cùng 1 commit:**
   - Server + tất cả caller nội bộ + config/env (ví dụ: bỏ token cứng gRPC, bỏ default `INTERNAL_API_KEY`).
   - Backend siết `403`/`404`/fail-closed + xử lý phía frontend (ví dụ: `axios.js` dọn `activeTenantKey` cũ).
3. **Không đập đi chia lại thư mục giữa lúc vá bảo mật.** Chỉ tuân thủ dần 2 nguyên tắc kiến trúc:
   - `spokes/*` chỉ phụ thuộc `core/*`, không để `core/*` import ngược `spokes/*`.
   - Không mở rộng thêm trách nhiệm cross-hub vào `core/tenant`.
4. **Không tự tạo thêm gói mới** trước khi rà/vá xong **Tầng 0 và Tầng 1** và đối chiếu lại roadmap sản phẩm (`KE_HOACH_NANG_CAP.md`).
5. **Chạy test theo từng suite khi gặp giới hạn Testcontainers** (`too many clients already`): chạy riêng từng `--tests 'com.chatbot.<goi>.*'`, kèm các gói phụ thuộc trực tiếp, rồi chốt commit riêng theo đợt.
6. **Chú ý file chưa commit khác:** kiểm tra `git status` trước khi stage để không commit lẫn thay đổi của gói khác.

---

## 5. Mẫu chuẩn cho mỗi file `nang-cap-goi-<tên>.md`

Mỗi file kế hoạch mới nên gồm đúng 6 mục ngắn gọn:

```markdown
# Kế hoạch sửa lỗi và hoàn thiện gói `<tên>`

> Phạm vi: `<đường dẫn>` (`<số file>` file)
> Ngày lập: `YYYY-MM-DD`
> Điểm chạm chéo: `<các gói/config/frontend bị ảnh hưởng>`

## 1. Tóm tắt điều hành
(3–5 dòng nêu rủi ro lớn nhất và điều kiện bắt buộc trước production.)

## 2. Danh sách lỗi chi tiết
### 2.1 Critical (`C-01`, ...)
### 2.2 High (`H-01`, ...)
### 2.3 Medium (`M-01`, ...)
### 2.4 Stub / chưa hoàn thiện (bảng tổng hợp)
*(Mỗi lỗi ghi rõ: Vị trí file + dòng, Hiện trạng, Tác động, Cách sửa.)*

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn
- Nhóm CÓ nguy cơ gãy runtime nếu sửa đơn lẻ (phải sửa đồng bộ)
- Nhóm thay đổi hành vi nhẹ có chủ đích
- Nhóm an toàn tuyệt đối

## 4. Kế hoạch hoàn thiện theo đợt
- [ ] Đợt 1 (P0 — An toàn cao, ít rủi ro gãy app)
- [ ] Đợt 2 (P1 — Đồng bộ config/caller/frontend)
- [ ] Đợt 3 (P2 — Dọn stub, hiệu năng, tài liệu)

## 5. Kế hoạch kiểm thử & lệnh xác minh
(Unit/contract/integration + lệnh `./gradlew test --tests '...'` cụ thể.)

## 6. Tiêu chí hoàn thành (Definition of Done)
```

---

## 6. Checklist trước khi đóng một gói

- [ ] Đã cập nhật đúng trạng thái từng mục `- [x]` trong file kế hoạch của gói.
- [ ] Đã kiểm tra không còn secret/token/endpoint bypass cứng trong source chính (`backend/src/main/`, `frontend/src/`).
- [ ] Đã chạy test của gói vừa vá **và** test của các gói phụ thuộc trực tiếp.
- [ ] `git diff --check` sạch; không commit lẫn file của gói khác.
- [ ] Đã cập nhật trạng thái gói tương ứng trong `ra-xoat-tung-goi.md`.
