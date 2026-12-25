# Kế hoạch sửa lỗi và hoàn thiện `core/penny`

> Phạm vi: `backend/src/main/java/com/chatbot/core/penny/**` (134 file).
> Ngày cập nhật: `2026-12-25`
> Điểm chạm chéo: `core/ai`, `core/message`, `spokes/facebook`, public chat API và LLM providers.

## 1. Tóm tắt điều hành

Đã hoàn tất Đợt 1, Đợt 2 và Đợt 3 của `core/penny`:
- Khóa cô lập multi-tenant trên `PennyBotController`, `BotRuleController`, `BotRuleManager` và `CustomLogicController` (không còn dùng `getBotForPublic` ở đường authenticated; toàn bộ CRUD/test/export/import đều xác minh `isActiveMember`/`isOwnerOrEditor` và `botId` thuộc `tenantId`).
- Vá public API key binding & khôi phục `TenantContext` (`resolveValidPublicKeyTenantId` chạy **trước** khi chạm `TenantContext`, khôi phục `previousTenantId` trong `finally`).
- Đóng rủi ro SSRF/SpEL/regex trong `BotRuleManager` và `BotRule`; xác nhận `FlowSandboxService` là pure graph traversal không thực thi mã tùy ý.
- Vá prompt-injection & rò rỉ dữ liệu ở tầng LLM (`SystemPromptBuilderService`, `OpenAiLlmProvider`, `ClaudeLlmProvider`, `GeminiLlmProvider`, `OllamaLlmProvider`), đồng thời chuyển Gemini API key từ query string sang header `x-goog-api-key`.

## 2. Danh sách lỗi chi tiết

### 2.1 Critical

| Vấn đề | Vị trí | Trạng thái |
|---|---|---|
| Bot CRUD / `getBotById` / `chatWithBot` dùng `getBotForPublic` (bỏ qua `TenantContext` hiện tại và ghi đè context sang tenant của bot) | `PennyBotController.java` | **ĐÃ VÁ (`2026-12-25`)**: chuyển sang `pennyBotManager.getBot(botUuid)`. |
| `chatWithBotPublic` gọi `getBot()` trước khi xác minh API key, chưa đối chiếu `key.tenantId == bot.tenantId`, và `finally` gọi `TenantContext.clear()` làm mất context trước đó | `PennyBotController.java`, `PennyBotApiKeyService.java` | **ĐÃ VÁ (`2026-12-25`)**: thêm `resolveValidPublicKeyTenantId()`, xác minh key trước khi gọi `getBotForPublic()`, kiểm tra khớp `tenantId` và khôi phục `previousTenantId` trong `finally`. |
| `CustomLogicController` thiếu kiểm tra `isActiveMember` trên read/test/export/validate/diff/changelog và không kiểm tra `botId` thuộc `tenantId` trên **toàn bộ** endpoint (cross-tenant IDOR) | `CustomLogicController.java` | **ĐÃ VÁ (`2026-12-25`)**: thêm `requireTenantAndActiveMember(botUuid)` & `requireOwnerOrEditor(botUuid)` kiểm tra `pennyBotRepository.findByIdAndTenantId`, chuyển OVERWRITE/MERGE sang `deleteRuleForBot`/`updateRuleForBot`. |
| `BotRuleController` thiếu kiểm tra `botId` thuộc `tenantId` trên `createRule`, `updateRule`, `deleteRule`, `importRulesFromCSV`; `BotRuleManager.updateRule`/`deleteRule` chỉ lookup theo `ruleId` | `BotRuleController.java`, `BotRuleManager.java`, `BotRuleRepository.java` | **ĐÃ VÁ (`2026-12-25`)**: thêm `findByIdAndBotId`, `updateRuleForBot`, `deleteRuleForBot`, và `validateBotBelongsToTenant` trên mọi thao tác ghi. |

### 2.2 High

| Vấn đề | Vị trí | Trạng thái |
|---|---|---|
| Knowledge article get/update/delete/reembed thiếu tenant filter | `KnowledgeBaseController` / repository | **Đã vá đợt trước.** |
| Public chat tin forwarding header và Redis limiter fail-open | `PennyBotController`, `PennyRateLimiter` | **Đã vá đợt trước** (dùng `getRemoteAddr()`, fail-closed). |
| Public API-key fallback dùng so sánh thường | `PennyBotController.isValidPublicApiKey` | **Đã vá đợt trước** (`MessageDigest.isEqual`). |
| `BotRuleManager.processWebhookAction()` gọi HTTP POST tới URL tùy ý trong rule (rủi ro SSRF nội bộ/metadata) | `BotRuleManager.java` | **ĐÃ VÁ (`2026-12-25`)**: thêm `validateWebhookUrl()` chặn scheme ngoài `http/https`, loopback, link-local, site-local, any-local, multicast và IPv6 ULA (`fc00::/7`). |
| `OpenAi`/`Claude`/`Gemini`/`Ollama` provider cho phép role `system` hoặc role lạ trong `conversationHistory`, nối chuỗi raw prompt (Gemini/Ollama), lộ raw exception, và Gemini gửi API key qua query string `?key=` | `OpenAiLlmProvider.java`, `ClaudeLlmProvider.java`, `GeminiLlmProvider.java`, `OllamaLlmProvider.java` | **ĐÃ VÁ (`2026-12-25`)**: tách trường `system`/`systemInstruction` riêng, chỉ cho phép `user`/`assistant` (`model` với Gemini) trong history, ẩn raw `e.getMessage()`, chuyển Gemini key sang header `x-goog-api-key`. |
| `OllamaLlmProvider` ép kiểu `Map<String, Object>` sai cho `prompt_eval_count`/`eval_count` (thực tế là số — gây `ClassCastException`) | `OllamaLlmProvider.java` | **ĐÃ VÁ (`2026-12-25`)**: đọc trực tiếp qua `Number`. |

### 2.3 Medium

| Vấn đề | Vị trí | Trạng thái |
|---|---|---|
| Prompt builder load bot không tenant-scoped & metrics thiếu tenant scope | `SystemPromptBuilderService`, metrics | **Đã vá đợt trước.** |
| Nội dung RAG chưa trung hòa chuỗi phân tách `---` và các thẻ section giả mạo (`[RULES]`, `[SYSTEM]`, `[CUSTOM INSTRUCTIONS]`, `[ROLE & PERSONA]`) | `SystemPromptBuilderService.java` | **ĐÃ VÁ (`2026-12-25`)**: thêm `sanitizeUntrustedRagContext()`. |
| SpEL `SCRIPT` rule chưa giới hạn độ dài script / độ dài output | `BotRuleManager.java` | **ĐÃ VÁ (`2026-12-25`)**: giữ `SimpleEvaluationContext.forReadOnlyDataBinding()`, giới hạn script `500` ký tự và output `2.000` ký tự. |
| `BotRule.matchesTrigger()` có thể NPE khi `triggerValue == null` ở `KEYWORD`, lỗi syntax ở `REGEX`, hoặc regex quá dài | `BotRule.java` | **ĐÃ VÁ (`2026-12-25`)**: null-safe, giới hạn độ dài regex `200` ký tự và bắt `PatternSyntaxException`. |
| `FlowSandboxService` | `flow/service/FlowSandboxService.java` | **Đã xác minh (`2026-12-25`):** chỉ duyệt đồ thị tĩnh (`MAX_STEPS = 50`), không gọi script engine/HTTP/DB. |

### 2.4 Residual / lưu ý triển khai

- `BotRuleManager.validateWebhookUrl()` kiểm tra IP trước khi gọi `WebClient`, nhưng DNS rebinding hoặc redirect ở tầng `WebClient` dùng chung cần rà thêm ở cấu hình triển khai / egress firewall.
- `BotRule.matchesTrigger()` chưa có timeout backtracking (kiểu RE2) cho các biểu thức regex phức tạp ≤ 200 ký tự.
- `CustomLogicController` hiện gọi `requireTenantAndActiveMember` / `requireOwnerOrEditor` dựa vào `TenantContext`; các caller test nội bộ hoặc admin cross-tenant cần đi kèm `X-Tenant-Key` hợp lệ.
- Chưa chạy lại cross-package regression với `core/message`, `spokes/facebook`, `spokes/webchat` sau đợt vá này.

## 3. Đánh giá ảnh hưởng runtime & Thứ tự vá an toàn

- User không thuộc tenant hoặc truy cập `botId`/`ruleId` của tenant khác qua `PennyBotController`, `BotRuleController`, `CustomLogicController` sẽ nhận `403`/lỗi không tìm thấy thay vì thao tác chéo tenant.
- `BotRule` loại `WEBHOOK` trỏ tới localhost/private IP sẽ bị chặn an toàn và trả `errorResponse`.
- Gemini/Ollama/Claude/OpenAI bỏ qua các entry `system` hoặc role lạ trong `conversationHistory`; `GeminiLlmProvider` gửi key qua header `x-goog-api-key` theo chuẩn mới của Google Gemini API.
- Không thay đổi DB schema hay URL/DTO contract.

## 4. Kế hoạch hoàn thiện theo đợt

- [x] Đợt 1 (P0) — Tenant CRUD/KB scope, public rate limit, constant-time key compare.
- [x] Đợt 2 (P1) — Prompt/metrics tenant scope.
- [x] Đợt 3 (P2) — Sandbox audit (`FlowSandboxService`, SpEL, SSRF, regex), public API key binding & `TenantContext` restore, `CustomLogicController`/`BotRuleController` tenant isolation, và LLM provider prompt-injection hardening + unit tests.

## 5. Kế hoạch kiểm thử & lệnh xác minh

- [x] `cd backend && ./gradlew test --tests 'com.chatbot.core.penny.*' --no-daemon` — **pass `2026-12-25` (69 suites, 289 tests, 0 failures/errors/skipped)**, bao gồm `BotRuleSecurityTest`, `PennyBotControllerPublicSecurityTest`, `LlmProviderPromptSafetyTest`.
- [x] `cd backend && ./gradlew test --tests 'com.chatbot.core.penny.rules.*' --no-daemon` — **pass `2026-12-25` (23 suites, 73 tests, 0 failures/errors/skipped)** sau khi vá `CustomLogicController` + `CustomLogicControllerSecurityTest`.
- [x] `git diff --check` — **pass (sạch)**.
- [x] Cross-package regression sau đợt vá `2026-12-25` (tách từng suite): `core.message.*` (28 suites, 119 tests), `spokes.facebook.*` (47 suites, 146 tests), `core.webchat.*` + `spokes.webchat.*` + `spokes.pennybot.*` (7 suites, 26 tests) — tất cả **0 failures/errors/skipped**.
- Residual triển khai còn mở: kiểm tra egress firewall/redirect cho webhook rule và regex backtracking timeout.

## 6. Tiêu chí hoàn thành (Definition of Done)

- [x] Package tests và compile pass (`69 suites, 289 tests` + rerun `rules` `23 suites, 73 tests`, 0 lỗi/skip).
- [x] Public API key binding/context cleanup và sandbox/SSRF/SpEL/cross-tenant risks đã được rà và vá (`2026-12-25`).
- [x] Provider prompt-injection unit tests pass cho cả 4 LLM providers + `SystemPromptBuilderService`.
- [x] Cross-package regression (`penny` ↔ `message`/`facebook`/`webchat`/`pennybot`) pass (`2026-12-25`).
- [ ] Kiểm tra egress firewall/redirect cho webhook rule ở môi trường deploy (và cân nhắc regex timeout nếu cần).
