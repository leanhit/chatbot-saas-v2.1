# Kế hoạch sửa lỗi và hoàn thiện `core/penny`

> Phạm vi: `backend/src/main/java/com/chatbot/core/penny/**` (134 file).
> Ngày lập: `2026-12-24`
> Điểm chạm chéo: `core/ai`, `core/message`, `spokes/facebook`, public chat API và LLM providers.

## 1. Tóm tắt điều hành

Bot/knowledge operations, public rate limiting, API-key comparison, prompt lookup và metrics đã được tenant-harden.
Package suite và production compile pass theo lần xác minh trước.
Sandbox, public key binding và prompt injection còn mở; đây chưa phải kết luận production-safe.

## 2. Danh sách lỗi chi tiết

### 2.1 Critical

Bot CRUD trước đây có thể chạm dữ liệu chéo tenant; đã chuyển CRUD tenant-first. Public resolver chỉ được dùng sau API-key validation theo thiết kế đã ghi.

### 2.2 High

| Vấn đề | Vị trí | Trạng thái |
|---|---|---|
| Knowledge article get/update/delete/reembed thiếu tenant filter | KnowledgeBaseController/repository | Thêm lookup theo article + bot + tenant. |
| Public chat tin forwarding header và Redis limiter fail-open | Public chat endpoint/PennyRateLimiter | Dùng remote address; limiter fail-closed. |
| Public API-key fallback dùng so sánh thường | Public auth path | Đổi sang `MessageDigest.isEqual`. |

### 2.3 Medium

- Prompt builder load bot không tenant-scoped; đã dùng TenantContext và tenant repository.
- Metrics bot trước đây thiếu tenant scope; đã dùng tenant hiện tại.

### 2.4 Stub / chưa hoàn thiện

- Flow sandbox chưa được chứng minh an toàn cho custom logic.
- API key cần binding rõ bot/tenant tại mọi public path.
- Prompt/system prompt injection cần test theo provider.

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

- Public resolver có thể thiết lập TenantContext; mọi exception path phải clear context và key validation phải xảy ra trước LLM processing.
- Tenant-first repository behavior cần regression với webchat/Facebook/public adapters.
- Thay đổi sandbox/API-key contract có thể ảnh hưởng bot integrations; giữ contract cho tới khi caller đồng bộ.

## 4. Kế hoạch hoàn thiện theo đợt

- [x] Đợt 1 (P0) — Tenant CRUD/KB scope, public rate limit, constant-time key compare.
- [x] Đợt 2 (P1) — Prompt/metrics tenant scope.
- [ ] Đợt 3 (P2) — Sandbox audit, key binding, injection tests và context cleanup regression.

## 5. Kế hoạch kiểm thử & lệnh xác minh

- [x] Rerun `cd backend && ./gradlew test --tests 'com.chatbot.core.penny.*'` pass trong lượt chuẩn hóa.
- Production compile và `git diff --check` pass theo ghi nhận trước đó.
- Rerun độc lập suite để regression với webchat tenant-scoped bot routing.

## 6. Tiêu chí hoàn thành (Definition of Done)

- [x] Package tests và compile pass theo lần kiểm trước.
- [ ] Public API key binding/context cleanup và sandbox risks được giải quyết.
- [ ] Provider injection tests và cross-package regression pass.
