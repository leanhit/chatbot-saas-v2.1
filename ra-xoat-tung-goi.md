# Bảng điều phối rà soát backend theo gói

> Cập nhật: `2026-12-25`
> Phạm vi: 30 package trong `backend/src/main/java/com/chatbot/`.
> Đây là bảng trạng thái tổng thể duy nhất; tình trạng test phải ghi rõ nếu là test cũ, package test hiện tại, hay regression chéo.

## Trạng thái theo 14 kế hoạch

| # | Phạm vi | Kế hoạch | Trạng thái và bằng chứng | Còn mở |
|---|---|---|---|---|
| 1 | `core/tenant` | [nang-cap-goi-tenant.md](./nang-cap-goi-tenant.md) | Đã vá; `core.tenant.*` pass lượt chuẩn hóa. Tenant/membership cross-suite từng pass khi chạy riêng. | Regression sau thay đổi mới và preflight migration nếu schema có duplicate. |
| 2 | `core/payment/transaction` | [nang-cap-simplepayment.md](./nang-cap-simplepayment.md) | `core.payment.*` + `PaymentSimulationAuthorizationTest` pass `2026-12-24` (33 suites, 130 tests, 0 lỗi/skip). | Bank adapter thật, external webhook consumer/dedup và rollout live. |
| 3 | `core/payment` phần còn lại | [nang-cap-goi-payment-con-lai.md](./nang-cap-goi-payment-con-lai.md) | Merchant/discount/invoice đã vá; `core.payment.*` pass `2026-12-24` (33 suites, 130 tests). | Cross-regression tenant/user/message, migration preflight, adapter thật. |
| 4 | `core/identity` | [nang-cap-goi-identity.md](./nang-cap-goi-identity.md) | Đã vá ownership check cho `logout-simple`/`logout-by-token` (`2026-12-25`); `core.identity.*` pass lại cùng `license`+`webchat`. | Distributed bootstrap lock & multi-session policy (khi scale ngang). |
| 5 | `core/user` + `core/membership` + `core/license` + `core/config` | [nang-cap-goi-user-membership-license.md](./nang-cap-goi-user-membership-license.md) | Bốn package suites pass riêng lượt trước; `core.license.*` pass lại `2026-12-25` sau khi thêm `jti` + single-use replay protection & fix NPE `redirectUrl`. | Đồng bộ TTL blacklist nếu activation token > 24h; regression chéo tenant/identity. |
| 6 | `core/customer` | [nang-cap-goi-customer.md](./nang-cap-goi-customer.md) | Tenant/CSV changes và package suite từng pass; follow-up test 4/4 sau agent lookup update. | Migration preflight và regression với tenant/message. |
| 7 | `core/message` | [nang-cap-goi-message.md](./nang-cap-goi-message.md) | Đã vá usage billing (`message/V11`, `UsageBillingService`, `MessageUsageService`), WebSocket takeover (`WebSocketAuthInterceptor`, `TakeoverWebSocketHandler`, `RedisTakeoverMessageListener`) và `AgentService`/`AgentController`; `core.message.*` + `RedisTakeoverMessageListenerTest` pass `2026-12-24` (29 suites, 120 tests, 0 lỗi/skip). | `MEMBER` assignment mapping và preflight migration `V11` trên DB cũ. |
| 8 | `core/penny` | [nang-cap-goi-penny.md](./nang-cap-goi-penny.md) | Đã hoàn tất Đợt 3 (`2026-12-25`): vá public key binding & khôi phục `TenantContext`, cô lập tenant trên `PennyBotController`/`BotRuleController`/`CustomLogicController`, SSRF/SpEL/regex trong `BotRuleManager`/`BotRule`, xác minh `FlowSandboxService`, và prompt-injection hardening trên 4 LLM providers + `SystemPromptBuilderService` (kèm sửa `ClassCastException` ở Ollama & chuyển Gemini key sang header). `core.penny.*` pass (69 suites, 289 tests); rerun `core.penny.rules.*` pass (23 suites, 73 tests); cross-regression `message` (28/119), `facebook` (47/146), `webchat`+`pennybot` (7/26) đều pass `2026-12-25`. | Regex backtracking timeout & egress firewall/redirect cho webhook rule ở deploy. |
| 9 | `core/routing` | [nang-cap-goi-routing.md](./nang-cap-goi-routing.md) | 143 test pass ở lần kiểm gần nhất; compile pass. | V9 duplicate-data preflight và regression với message. |
| 10 | `spokes/facebook` | [KE_HOACH_NANG_CAP_FACEBOOK.md](./KE_HOACH_NANG_CAP_FACEBOOK.md) | Đã đối chiếu P0/P1/P2 và vá wiring `FacebookWebhookController` (`rateLimiter`), `extractMid()` reaction, `isProductionProfile()` & `verifyWebhook()` constant-time; `spokes.facebook.*` pass `2026-12-24` (47 suites, 146 tests, 0 lỗi/skip). | Xác minh Alertmanager/Prometheus & secrets trên môi trường deploy thật. |
| 11 | `core/training` | [nang-cap-goi-training.md](./nang-cap-goi-training.md) | Đã audit & vá auth/tenant + residual (`issuedBy` lấy từ server, `TrainingUrlValidator` `http`/`https`/relative `/...`, `quizScore` `[0, 100]`); `core.training.*` + `core.cache.*` pass `2026-12-25` (7 suites, 38 tests, 0 lỗi/skip). | Server-side quiz grading (cần ngân hàng đáp án nếu đổi luồng tự học). |
| 12 | `config` + `shared` + `core/grpc` | [nang-cap-goi-ha-tang.md](./nang-cap-goi-ha-tang.md) | Đã đối chiếu code DoD (`2026-12-24`): CORS/WS/Hikari/Address/Upload/Encryption đạt; Redis dùng allowlist `RedisCacheTypeValidator` (giữ `DefaultTyping.EVERYTHING` cho record/DTO final). `config`/`shared` pass ở lượt chuẩn hóa trước; `marketplace` (3/3), `identity` (120/120), `webchat` (23/23), `payment` (130/130) pass `2026-12-24`; `GrpcResilienceConfigTest` pass (2 tests). | Xác nhận env & gRPC interceptors trên deployment thật; regression rộng tới callers còn mở. |
| 13 | `spokes/minio`, `core/webchat`, `spokes/webchat`, `spokes/pennybot`, `spokes/marketplace`, `spokes/social`, `core/presence` | [nang-cap-goi-kenh-tich-hop.md](./nang-cap-goi-kenh-tich-hop.md) | Đã rà đủ 7 package và vá Critical/High + `M-01` (webchat IP rate limit theo `trust-proxy-headers`, `2026-12-25`); `core.webchat.*` pass lại `2026-12-25`; `minio`/`pennybot`/`social`/`presence` pass `2026-12-25` (6 suites, 12 tests); `spokes.webchat` (7) & `marketplace` (3) pass `2026-12-24`. | Quyết định session binding widget (`M-02`), rà public bucket ảnh, error map Claude/GPT. |
| 14 | `core/ai`, `core/app`, `core/analytics`, `core/notification`, `core/cache`, `core/metrics`, `core/logging` | [nang-cap-goi-phu-tro.md](./nang-cap-goi-phu-tro.md) | Đã audit & vá đủ 7 package: `NotificationAckController`, `StructuredLoggingTest`, `CacheService`, `AppGrpcServerConfig`/`AppGrpcClient`/`AppServiceGrpcImpl` (auth interceptor + giữ TLS/tracing ở fallback + chặn spoof `userId` + ẩn raw error); xác minh `AiSuggestionController` khớp `AiAssistantPanel.vue`. Cụm pass `2026-12-25` (16 suites, 86 tests); rerun `app`+`ai` (7 suites, 22 tests); thêm `CacheServiceScanTest` (3/3 pass cùng `training` `2026-12-25`). | `AnalyticsController`/`ReportController` chỉ dựa vào role `@PreAuthorize`. |

## Regression đã chạy trong lượt chuẩn hóa

- **Chạy lại ngày `2026-12-24`–`2026-12-25` (tách từng suite):** `core.training.*` + `core.cache.*` (7 suites, 38 tests — `2026-12-25`), cross-regression `core.message.*` (28 suites, 119 tests — `2026-12-25`), `spokes.facebook.*` (47 suites, 146 tests — `2026-12-25`), `core.webchat.*` + `spokes.webchat.*` + `spokes.pennybot.*` (7 suites, 26 tests — `2026-12-25`), `core.penny.*` (69 suites, 289 tests — `2026-12-25`) + rerun `core.penny.rules.*` (23 suites, 73 tests — `2026-12-25`), `identity`+`license`+`webchat` (24 suites, 147 tests — `2026-12-25`), `app`+`ai` (7 suites, 22 tests — `2026-12-25`), `ai`/`app`/`analytics`/`notification`/`cache`/`metrics`/`logging` (16 suites, 86 tests), `minio`/`pennybot`/`social`/`presence` (6 suites, 12 tests), `core.message.*` + `RedisTakeoverMessageListenerTest` lượt trước (29 suites, 120 tests), `spokes.marketplace.*` (1 suite, 3 tests), `core.payment.*` + `PaymentSimulationAuthorizationTest` (33 suites, 130 tests) — tất cả **0 failures/errors/skipped**.
- **Bổ sung gRPC resilience:** `GrpcResilienceConfigTest` (2 tests) pass; xác nhận retry `UNAVAILABLE` tối đa 3 lần và không retry `INVALID_ARGUMENT`/`PERMISSION_DENIED`.
- **Pass riêng lượt chuẩn hóa trước:** `core.penny.*`, `core.user.*`, `core.membership.*`, `core.license.*`, `core.config.*`, `com.chatbot.config.*`, `com.chatbot.shared.*`, `core.tenant.*`.
- Message suite lần chạy đầu báo 7 test fail: fixtures đang stub global `findById`/idempotency APIs thay vì tenant-scoped APIs hiện dùng trong service. Sau khi cập nhật fixture và thêm test xác nhận cùng idempotency key ở tenant khác vẫn được chấp nhận, suite chạy lại pass. Đây là test-fixture drift được phát hiện trong regression; không có production-code change trong lượt sửa này.
- Các suite customer/routing/AI có kết quả pass từ những lần kiểm trước; không gộp kết quả lịch sử thành một tuyên bố full regression hiện tại.
- Không chạy toàn bộ Gradle suite cùng lúc do giới hạn kết nối Testcontainers/PostgreSQL.

## Thứ tự tiếp tục và điều kiện đóng

1. Hoàn tất regression chéo còn thiếu: `message` ↔ `payment`, `tenant` ↔ `identity/user/membership`, và webchat ↔ Penny/message.
2. Audit các package đang `Chưa audit` theo đúng 4 nhóm rủi ro trong [quy-tac-ra-xoat.md](./quy-tac-ra-xoat.md); không đánh dấu “đã vá” chỉ dựa trên compile.
3. Với migration unique/index, chạy preflight dữ liệu duplicate trước rollout; với public APIs, ghi rõ rate-limit/session/proxy assumptions.
4. Chỉ đóng package khi test package + direct dependencies pass, residual risk có owner/decision, và tài liệu DoD được cập nhật.

## Ghi chú kiến trúc cần giữ trong phạm vi

- Không refactor package boundaries lớn trong lúc vá bảo mật.
- Không thêm dependency mới theo hướng `core/*` import ngược `spokes/*`; giải quyết dần qua interface/event.
- Không mở rộng thêm trách nhiệm cross-hub vào `core/tenant`.
