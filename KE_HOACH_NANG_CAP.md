# Kế hoạch nâng cấp chatbot-saas-v2.1

**Ngày cập nhật:** 19/12/2026
**Phiên bản:** 2.0
**Mục tiêu sản phẩm:** Unified Inbox + CRM-lite + AI cho doanh nghiệp nhỏ Việt Nam.
**Nguồn chuẩn code:** `KE_HOACH_THONG_NHAT_MODEL_DTO.md`

Tài liệu này là kế hoạch triển khai chi tiết. Mọi thay đổi mới phải tuân theo cấu trúc và convention đã hoàn tất trong bước chuẩn hóa Model–DTO; không thêm entity trực tiếp vào API, không dùng `Map` thay request/response có contract cố định và không bỏ tenant/permission guard.

---

## 1. Trạng thái nền tảng cần kế thừa

Các khả năng hiện có có thể tái sử dụng:

- Web chat widget, polling tin nhắn, public key và allowed domains đã có.
- Facebook webhook, webhook payload, Facebook connection và token health đã có.
- Conversation, message, takeover, agent, presence và WebSocket đã có.
- Customer profile, feedback, timeline, customer note đã có.
- Penny Bot, response template, custom logic và knowledge base đã có.
- Tenant context, tenant role, package limit và audit có sẵn.
- `ApiResponse<T>`, validation Jakarta, mapper, record DTO và `X-Tenant-Key` đang là convention hiện hành.

Trước mỗi epic, dev phải đối chiếu implementation thực tế với kế hoạch này. Không tạo song song một kiến trúc mới nếu đã có abstraction tương ứng.

---

## 2. Quy tắc bắt buộc cho mọi tính năng mới

### 2.1 Ranh giới backend

- Entity chỉ nằm trong `model/` hoặc package persistence.
- Request input khai báo `*Request`, ưu tiên Java record và `@Valid`.
- Response public khai báo `*Response`, không trả entity hoặc `Map<String, Object>`.
- Mapper không đặt trong controller. Request → entity và entity → response đi qua mapper/service boundary rõ ràng.
- Payload integration provider đặt trong `payload/` hoặc `dto` contract riêng.
- Dynamic JSON chỉ dùng `Map<String, Object>` khi schema thực sự mở và không thể kiểm soát.
- Không log secret, full payload nhạy cảm, stack trace chứa credential hoặc exception message từ provider.
- Public response không expose password, hash, app secret, access token hoặc raw webhook verification token.
- Không ghi `Map` operation vào controller chỉ để tránh tạo DTO nếu dữ liệu là contract có cấu trúc.

### 2.2 Tenant và authorization

- Mọi mutation/query tenant-scoped đọc `TenantContext.getTenantId()`.
- Entity tenant-scoped kế thừa `BaseTenantEntity` hoặc có tenantId rõ ràng.
- Repository query bắt buộc có tenant filter hoặc verify tenant bằng service.
- `OWNER`/`EDITOR` được phép thay đổi dữ liệu vận hành.
- `VIEWER` chỉ được đọc.
- `OWNER` là quyền bắt buộc cho owner transfer, xóa tenant/resource, thanh toán và cấu hình nhạy cảm.
- Guard nằm trước side effect, không chỉ ẩn nút trên frontend.

### 2.3 Contract và compatibility

- Mỗi JSON field, enum, timestamp, nullable và HTTP status phải được test.
- Tránh đổi tên field hiện hành không cần thiết.
- Thêm field mới bằng backward-compatible default.
- Partial update dùng `Update*Request` và presence semantically; không bind entity trực tiếp.
- Với cấu trúc nested động, dùng typed nested DTO khi các field đã biết; giữ `Map` riêng cho metadata/config mở.
- Frontend sử dụng Axios client đã unwrap `ApiResponse.data`, nhưng có fallback test để tương thích response cũ nếu cần rollout.

---

## 3. Cấu trúc package mẫu

```text
backend/src/main/java/com/chatbot/core/<feature>/
├── controller/
├── dto/
│   ├── Create<Feature>Request.java
│   ├── Update<Feature>Request.java
│   ├── <Feature>Response.java
│   └── <Feature>FilterRequest.java
├── mapper/
│   └── <Feature>Mapper.java
├── model/
│   └── <Feature>.java
├── repository/
├── service/
└── exception/
```

Package mới phải dùng tên domain thực, không đặt DTO chung trong `shared` trừ khi nhiều domain thực sự dùng DTO đó.

---

## 4. Mẫu code chuẩn

### 4.1 Request DTO

```java
package com.chatbot.core.customer.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CreateCustomerTagRequest(
        @NotBlank(message = "name is required")
        @Size(max = 100)
        String name,

        @Size(max = 20)
        String color,

        Boolean isActive
) {
    public CreateCustomerTagRequest {
        if (isActive == null) {
            isActive = true;
        }
    }
}
```

### 4.2 Partial update DTO

```java
package com.chatbot.core.customer.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Size;

@JsonIgnoreProperties(ignoreUnknown = true)
public record UpdateCustomerTagRequest(
        @Size(max = 100) String name,
        @Size(max = 20) String color,
        Boolean isActive
) {}
```

Khi update cần phân biệt field thiếu và field `null`, dùng Jackson presence hoặc optional semantics ở service. Không dùng một `Update*Request` rồi gán thẳng mọi field.

### 4.3 Response DTO

```java
package com.chatbot.core.customer.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.chatbot.shared.utils.DateUtils;

import java.time.LocalDateTime;

public record CustomerTagResponse(
        Long id,
        String name,
        String color,
        boolean isActive,
        @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT,
                    timezone = DateUtils.API_TIMEZONE)
        LocalDateTime createdAt
) {}
```

### 4.4 Mapper

```java
package com.chatbot.core.customer.mapper;

import com.chatbot.core.customer.dto.CustomerTagResponse;
import com.chatbot.core.customer.model.CustomerTag;
import org.springframework.stereotype.Component;

@Component
public class CustomerTagMapper {

    public CustomerTagResponse toResponse(CustomerTag tag) {
        if (tag == null) {
            return null;
        }

        return new CustomerTagResponse(
                tag.getId(),
                tag.getName(),
                tag.getColor(),
                Boolean.TRUE.equals(tag.getIsActive()),
                tag.getCreatedAt()
        );
    }
}
```

### 4.5 Controller

```java
@RestController
@RequestMapping("/api/customer/tags")
@RequiredArgsConstructor
public class CustomerTagController {

    private final CustomerTagService customerTagService;
    private final CustomerTagMapper customerTagMapper;
    private final TenantPermissionValidator permissionValidator;

    @PostMapping
    public ResponseEntity<ApiResponse<CustomerTagResponse>> create(
            @Valid @RequestBody CreateCustomerTagRequest request) {
        requireOwnerOrEditor();

        Long tenantId = TenantContext.getTenantId();
        CustomerTag created = customerTagService.create(request, tenantId);
        return ResponseEntity.ok(
                ApiResponse.success(customerTagMapper.toResponse(created)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<CustomerTagResponse>>> list() {
        Long tenantId = TenantContext.getTenantId();
        List<CustomerTagResponse> result =
                customerTagService.list(tenantId).stream()
                        .map(customerTagMapper::toResponse)
                        .toList();
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    private void requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null
                || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(
                    ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner or editor can manage customer tags");
        }
    }
}
```

Controller chỉ điều phối: validate, tenant context, permission, mapper và service. Không chứa chuyển đổi entity phức tạp hoặc truy vấn repository trực tiếp.

### 4.6 Model tenant-scoped

```java
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(
    name = "customer_tags",
    indexes = {
        @Index(name = "idx_customer_tags_tenant", columnList = "tenant_id"),
        @Index(name = "idx_customer_tags_name", columnList = "tenant_id,name")
    },
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_customer_tags_tenant_name",
                          columnNames = {"tenant_id", "name"})
    }
)
public class CustomerTag extends BaseTenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 20)
    private String color;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Override
    public Long getId() {
        return id;
    }
}
```

### 4.7 Repository

```java
public interface CustomerTagRepository extends JpaRepository<CustomerTag, Long> {

    List<CustomerTag> findByTenantIdAndIsDeletedFalseOrderByNameAsc(Long tenantId);

    Optional<CustomerTag> findByIdAndTenantIdAndIsDeletedFalse(
            Long id, Long tenantId);

    boolean existsByTenantIdAndNameIgnoreCaseAndIsDeletedFalse(
            Long tenantId, String name);
}
```

### 4.8 Frontend API

```javascript
import axiosInstance from '@/plugins/axios'
import { createUnwrappingApiClient } from './responseUtils'

const axios = createUnwrappingApiClient(axiosInstance)

export const customerTagApi = {
  list() {
    return axios.get('/customer/tags')
  },

  create(data) {
    return axios.post('/customer/tags', data)
  },

  update(id, data) {
    return axios.put(`/customer/tags/${id}`, data)
  },

  delete(id) {
    return axios.delete(`/customer/tags/${id}`)
  }
}
```

Frontend chỉ sử dụng DTO shape hiện hành. Không tự đoán `response.data.data` ngoài wrapper chung.

---

## 5. Phase 1 — Unified Inbox và kênh truy cập

### 5.1 Mục tiêu

- Web chat và Facebook xuất hiện trong cùng một conversation.
- Agent lọc theo kênh, trạng thái, người phụ trách.
- Thêm Instagram/Zalo bằng adapter thay vì copy logic Facebook.
- Không làm vỡ public webchat, Facebook webhook và takeover hiện có.

### 5.2 Epic 1.1: Channel abstraction

#### Mô hình thống nhất

```text
ChannelAdapter
├── normalizeInbound(payload)
├── normalizeOutbound(request)
├── verifyWebhook(request)
├── sendMessage(request)
└── fetchConversationIdentity(request)
```

Adapter mẫu:

```java
public interface ChannelAdapter {
    ChannelType getChannelType();

    InboundChannelMessage normalizeInbound(Object payload);

    OutboundChannelMessage normalizeOutbound(SendChannelMessageRequest request);

    void sendMessage(OutboundChannelMessage message);
}
```

Không thay trực tiếp `FacebookWebhookService` thành một controller map lớn. Tách provider payload và normalize về một canonical DTO nội bộ.

#### Task

- [x] Thêm enum `ChannelType`: `FACEBOOK`, `WEB`, `INSTAGRAM`, `ZALO`.
- [x] Thêm `InboundChannelMessage`, `OutboundChannelMessage`, `SendChannelMessageRequest`.
- [x] Adapter cho Facebook.
- [x] Adapter cho Web chat.
- [x] Tách route webhook/provider khỏi business conversation logic.
- [x] Mapper canonical message/conversation.
- [x] Contract test mỗi adapter.
- [x] Route gửi tin nhắn qua `ChannelMessengerRouter`.

#### Definition of done

- Facebook gửi tin nhắn không cần nhánh logic đặc thù ngoài adapter.
- Web chat visitor và Facebook customer đều được lưu vào `Conversation` thống nhất.
- Không đổi JSON webhook của Facebook.
- Tenant và connection ownership được validate trước mỗi outbound message.

### 5.3 Epic 1.2: Web chat production readiness

Các khả năng đã có nhưng chưa đủ cho production:

- Widget JS nhúng/popup.
- CORS origin allowlist theo `allowedDomains`.
- HMAC hoặc signed public session nếu cần chống spam/forgery.
- Idempotency theo `clientMessageId`.
- Rate limit visitor.
- Polling fallback vẫn bảo toàn thứ tự và no-gap.
- Badge unread, takeover và bot handoff.
- Session expiry và reconnect.
- Xóa/anonymize visitor PII theo retention policy.

#### Request mẫu

```java
public record CreateWebWidgetRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 2000) String welcomeMessage,
        @Size(max = 50) String botId,
        @Size(max = 1000) List<@NotBlank String> allowedDomains,
        Boolean isActive
) {}
```

#### Task

- [x] Hoàn thiện widget config allowlist.
- [x] Thêm idempotency record theo tenant/connection/clientMessageId.
- [x] Tách public endpoint khỏi authenticated management endpoint.
- [x] Test cross-origin và domain allowlist.
- [x] Test bot takeover handoff.
- [x] Test incremental polling không trùng tin.
- [x] Thêm consent banner và retention option.

### 5.4 Epic 1.3: Instagram DM

- [ ] Thêm subscription Instagram trong cùng Meta integration.
- [ ] Normalize webhook payload thành canonical message.
- [ ] Gửi outbound qua Instagram Graph API.
- [ ] Token health/masking theo chuẩn Facebook.
- [ ] Không log page/user token hoặc webhook message.
- [ ] Test signed webhook và reject payload sai signature.
- [ ] Test tenant/page ownership.

### 5.5 Epic 1.4: Zalo OA

- [ ] Chốt tenant có Zalo OA xác thực.
- [ ] Thêm Zalo credentials lưu encrypted; không public response.
- [ ] Thêm Zalo webhook verification và signature validation.
- [ ] Thêm Zalo inbound/outbound adapter.
- [ ] Thêm Zalo token refresh/expiry.
- [ ] Thêm DLQ/retry khi Zalo trả lỗi tạm thời.
- [ ] Test secret masking và no-credential logs.

### 5.6 Epic 1.5: Unified inbox UI

- [x] Thêm filter `channel`, `status`, `assignee`, `unread`, `SLA`.
- [x] Tab/list dùng một conversation DTO thống nhất.
- [x] Badge channel không phụ thuộc Facebook-specific shape.
- [x] Agent list và current user role gate.
- [x] Hand-off bot/agent theo endpoint takeover hiện có.
- [ ] Realtime WebSocket subscribe theo tenant/conversation.

---

## 6. Phase 2 — CRM-lite

### 6.1 Epic 2.1: Tag và ghi chú khách hàng

Tận dụng `CustomerProfile`, `CustomerNote`, feedback và tags hiện có. Không thêm trường CRM mới vào entity bằng raw map nếu contract đã biết.

#### DTO mẫu

```java
public record AssignCustomerTagRequest(
        @NotNull Long customerProfileId,
        @NotEmpty Set<Long> tagIds
) {}

public record CustomerTagResponse(
        Long id,
        String name,
        String color,
        boolean isActive
) {}
```

#### Task

- [x] Entity `CustomerTag` và relation.
- [x] Request/response/mapper cho tag.
- [x] CRUD tag tenant-scoped.
- [x] Assign/unassign bulk tag.
- [x] Ghi chú dùng DTO hiện có với author server-side thay vì client tùy ý.
- [x] Filter customer theo tag/status/tier/last contact.
- [x] Migration Flyway theo đúng database hub.

### 6.2 Epic 2.2: Pipeline/customer stage

Stage đề xuất:

```text
NEW -> CONTACTED -> QUALIFIED -> NEGOTIATION -> WON -> LOST
```

```java
public enum CustomerPipelineStage {
    NEW,
    CONTACTED,
    QUALIFIED,
    NEGOTIATION,
    WON,
    LOST
}

public record UpdateCustomerStageRequest(
        @NotNull CustomerPipelineStage stage,
        @NotNull @PositiveOrZero Long expectedVersion,
        @Size(max = 1000) String reason
) {}
```

#### Task

- [x] Lưu stage trong customer model.
- [x] Audit chuyển stage.
- [x] Board Kanban frontend.
- [x] Kéo-thả gọi `PATCH` với DTO và optimistic version.
- [x] Kiểm tra OWNER/EDITOR.
- [x] Index theo tenant/stage/updatedAt.
- [x] Test race update và stale ownership.

### 6.3 Epic 2.3: Follow-up task

```java
public enum FollowUpStatus {
    OPEN,
    COMPLETED,
    CANCELLED
}

public record CreateFollowUpRequest(
        @NotNull Long customerProfileId,
        @NotNull LocalDateTime dueAt,
        @NotBlank @Size(max = 300) String title,
        @Size(max = 2000) String note,
        Long assignedAgentId
) {}

public record UpdateFollowUpRequest(
        @Size(max = 300) String title,
        @Size(max = 2000) String note,
        LocalDateTime dueAt,
        Long assignedAgentId,
        FollowUpStatus status
) {}
```

#### Task

- [x] Entity follow-up tenant-scoped (`FollowUp`, `follow_ups`, migration V4).
- [x] CRUD và complete/cancel (`/api/follow-ups`, active-member mutations, audit log).
- [x] Notification in-app (`FollowUpReminderService` → `NotificationWebSocketHandler`).
- [x] Hiển thị trong customer detail (tab Follow-up); inbox chưa làm.
- [x] Scheduler gửi reminder; không gửi trùng (`claimReminder` conditional update, cron `followup.reminder.cron`).
- [x] Timezone và timestamp contract test (UTC `LocalDateTime`, `FollowUpReminderServiceTest`).

### 6.4 Epic 2.4: Quick reply

Backend có response template; cần tái cấu trúc thành tenant quick reply chính thống thay tạo model khác:

- [x] Chuẩn hóa response template DTO thay `Map` nếu contract cố định (`QuickReplyResponse` cho search; endpoint cũ giữ Map để tương thích).
- [x] Thêm shortcut, category, scope, active status (migration message V3; `isActive` có sẵn).
- [x] Search/filter theo bot/category/language (`GET .../templates/search?q=&category=&language=&scope=`).
- [x] UI insert template vào composer (quick reply picker trong `Chat.vue`).
- [x] Không cho editor thay đổi bot ngoài tenant (`requireBotAccess` kiểm `PennyBot.tenantId` trên mọi endpoint).
- [x] Variable render typed (`validateTypedVariables` + `POST .../render` không tăng usageCount).

### 6.5 Epic 2.5: CRM report

- [x] Conversation count theo channel/status (`GET /api/crm-reports/overview`).
- [x] Lead conversion theo stage (`GET /api/crm-reports/lead-conversion`, snapshot pipeline stage + won/qualified rate).
- [x] First response time và resolution time (`GET /api/crm-reports/response-times`, agent/bot/resolution).
- [x] Agent workload và leaderboard (`GET /api/crm-reports/agent-workload`, sort resolved desc).
- [x] Export CSV (`GET /api/crm-reports/export.csv`, sync cap 10k dòng; async job để phase sau nếu volume lớn).
- [x] Period validation (from/to bắt buộc, from<=to, max 366 ngày → 400); aggregate endpoints không cần pagination.

### 6.6 Epic 2.6: Import/export khách hàng

- [x] Header allowlist và reject unknown column (`CustomerImportService.HEADER_ALLOWLIST`).
- [x] Validation từng row; trả row error có dòng/cột (`ImportRowError(row, column, message)`).
- [x] Không execute bulk mutation trước khi validate toàn bộ (all-or-nothing khi có lỗi).
- [x] Excel/CSV size limit (≤5MB, ≤5000 dòng; CSV parser + POI xlsx).
- [x] Tenant isolate (mọi profile gắn `tenantId` từ context; duplicate check theo tenant).
- [x] Dry-run preview (`POST /api/customer/import/preview`).
- [x] Audit number imported/failed/skipped (`CUSTOMER_IMPORT` audit log + `ImportResultResponse`).

---

## 7. Phase 3 — AI và monetization

### 7.1 Epic 3.1: Penny Bot context/RAG

- [x] Tenant-scoped knowledge index (`penny_knowledge_chunks` tenantId+botId+documentId, pgvector HNSW).
- [x] Chunking và embedding có tenantId + documentId (`DocumentProcessingService`, `TextChunkerService`, `EmbeddingService`).
- [x] Retrieval filter tenant trước rerank (SQL `WHERE bot_id AND tenant_id` trong `PennyKnowledgeChunkRepository`; chưa có rerank stage).
- [x] Không dùng kết quả embedding cross-tenant (mọi query đều filter tenantId; `getDocument` trả null khi khác tenant).
- [x] Prompt không log full user message và secret (truncate 50 chars trong `PennyBotProviderService`/`GptProviderService`; API key không log).
- [x] AI usage log tenant/bot/request type/token/cost (`AiUsageLog` + `AiUsageLogService` async, hook `GptProviderService`/`PennyBotProviderService`, migration `message/V4`).
- [x] Trả response DTO thay map nếu contract biết (provider webhook response giữ Map để tương thích `ChatbotProviderService`; search trả `ChunkSource` record).
- [x] Circuit breaker và fallback botpress/Penny (`LlmRoutingService` CB + provider fallback; `@CircuitBreaker`/`@Retry` trên `GptProviderService`; `EmbeddingService` CB + cache fallback).
- [x] Citation/source trả về UI (`GET /penny/knowledge-base/search` → `ChunkSource` documentName/page/chunkIndex; snippet prompt có `[Document: name]`; test-search panel trong `KnowledgeBaseList.vue`).
- [x] Index rebuild job idempotent (`KnowledgeIndexRebuildService` chỉ re-embed chunks `embedding IS NULL`; `POST /penny/knowledge-base/rebuild-embeddings`, `GET /missing-embeddings`).

### 7.2 Epic 3.2: AI gợi ý trả lời

```java
public record GenerateSuggestionRequest(
        @NotNull Long conversationId,
        @Size(max = 20) String tone,
        @Size(max = 20) String language
) {}

public record SuggestionResponse(
        Long id,
        Long conversationId,
        String text,
        String model,
        boolean accepted,
        LocalDateTime createdAt
) {}
```

- [x] Input chỉ conversationId trong tenant (`findByIdAndTenantId`; DTO `GenerateSuggestionRequest` + tone/language).
- [x] Context gồm tin nhắn mới nhất + customer facts được phép (10 tin gần nhất + customer name/tier; không gửi PII nhạy cảm).
- [x] Không gửi PII/token không cần (chỉ name/tier + message text; không token/secret).
- [x] Suggestion không tự gửi vào channel (display-only, agent accept/reject thủ công).
- [x] Accept/reject event đi analytics (`AnalyticsAggregationService` đếm aiSuggestions accepted/rejected theo ngày).
- [x] Timeout/rate limit theo package (`AiSuggestionRateLimiter` Redis per-tenant `ai.suggestion.rate-limit.per-minute`, fail-open; LLM timeout qua provider config).

### 7.3 Epic 3.3: Chatbot builder

- [x] Graph node/edge typed.
- [x] Version draft/published.
- [x] Validation cycle, terminal node, required params.
- [x] Dry-run sandbox.
- [x] Audit publish/rollback.
- [x] Import/export JSON typed.
- [x] Không lưu Java class/script mà không sandbox.

### 7.4 Epic 3.4: Usage-based billing

- [x] Usage event append-only.
- [x] Meter theo tenant/conversation/message/AI token.
- [x] Idempotency key.
- [x] Aggregation daily/monthly.
- [x] Package limit trước expensive AI call.
- [x] Invoice/proration contract test.
- [x] Reconciliation worker đầy đủ và retry.

### 7.5 Epic 3.5: Marketplace chat

- [ ] Chỉ triển khai provider cụ thể sau khi có API chính thức.
- [x] Adapter foundation theo cặp ShopId/ChannelAccount.
- [x] OAuth and webhook token encrypted.
- [x] Product/order lookup không ra public API.
- [x] Secret rotation và revoke.

### 7.6 Validation hiện trạng (2026-12-19)

- [x] Backend full test suite: `./gradlew cleanTest test` pass.
- [x] Frontend production build: `npm run build` pass.
- [x] JPA repository wiring cho usage billing và chatbot flow.
- [x] Social channel account foundation cho Instagram/Zalo (tenant-scoped, encrypted credentials, rotate/revoke).
- [x] Frontend management page cho Instagram/Zalo account foundation.
- [ ] Instagram rollout có API/credentials chính thức.
- [ ] Zalo rollout có OA credentials sandbox/production.
- [x] Invoice/proration contract test.
- [x] Reconciliation retry và dead-letter/recovery đầy đủ.

---

## 8. Thứ tự triển khai đề xuất

### Sprint 1 — Contract hardening và web channel

1. Channel type/canonical payload.
2. Web widget idempotency/rate limit/domain.
3. Unified inbox filter.
4. Channel contract test.

### Sprint 2 — CRM foundation

1. Customer tag.
2. Customer stage.
3. Customer note hardening.
4. Follow-up task.

### Sprint 3 — CRM UX and reporting

1. Kanban.
2. Inbox quick reply.
3. Conversation response metrics.
4. Import/export Excel.

### Sprint 4 — AI guardrail

1. Usage events.
2. RAG tenant isolation.
3. AI suggestion.
4. Package limit.

### Sprint 5 — Scale channel

1. Instagram.
2. Zalo khi credentials/chính sách ổn.
3. Marketplace chat nếu API/rate limit cho phép.

---

## 9. Database/migration checklist

- [x] Migration Epic mới nằm đúng hub: `message`, `shared`, `spokes`.
- [ ] Mọi entity tenant có `tenant_id`.
- [ ] Composite index tenant_id + business key.
- [ ] Unique constraint bao gồm tenant khi dữ liệu không global.
- [ ] Không đặt `tenant_id` theo body request.
- [ ] Soft delete theo `is_deleted`.
- [x] Timestamp Epic mới dùng chuẩn `LocalDateTime`/UTC.
- [ ] Migration reversible khi có thể.
- [x] Không dùng `ddl-auto`; Epic mới dùng Flyway migration.

---

## 10. API checklist

Mỗi endpoint mới:

- [x] Epic mới có `@Valid` với request.
- [ ] Có `@JsonIgnoreProperties(ignoreUnknown = true)` nếu giữ compatibility.
- [x] Epic mới trả `ApiResponse<T>`.
- [x] Epic mới trả response DTO hoặc typed collection/page.
- [x] Epic mới không trả entity JPA.
- [x] Epic mới có tenant and role guard tương ứng.
- [ ] Có 400/401/403/404/409/429 contract test.
- [ ] Public endpoint có explicit rate limit.
- [ ] Không ghi secret trong log/controller/service.

---

## 11. Frontend checklist

- [x] API Epic mới dùng `createUnwrappingApiClient` hoặc helper `unwrapApiResponse`.
- [x] Request/response Epic mới khớp DTO.
- [x] Epic mới không đọc secret thực từ response masked.
- [x] OWNER/EDITOR guard cho mutation Epic mới.
- [ ] OWNER guard cho delete/ownership/billing.
- [x] Loading/error/empty states cho Epic mới.
- [x] Polling/dedup realtime message.
- [x] Không lưu raw Facebook/Zalo credentials trong localStorage.
- [x] Production build pass.

---

## 12. Test matrix bắt buộc

### Backend

- [x] Mapper, request contract và DTO regression tests.
- [x] Request validation 400 trước service ở các endpoint mới.
- [x] Tenant isolation tạo, đọc, update, delete cho Epic CRM/AI/channel foundation.
- [x] Role owner/editor/viewer.
- [x] Duplicate and conflict.
- [x] Soft delete.
- [x] Public widget signature/rate limit.
- [x] Webhook signature và invalid payload foundation.
- [x] Facebook/social token masking.
- [ ] Kafka/RabbitMQ retry và DLQ toàn hệ thống.
- [x] Migration trên database hub tương ứng.

### Frontend

- [x] API envelope unwrap.
- [x] Role gate không cho mutation.
- [x] Edit masked token không gửi token rỗng.
- [x] Pagination/filter.
- [x] Dedup realtime/polling.
- [x] Production build.

### Runtime

- [ ] WebSocket reconnect và tenant isolation.
- [ ] gRPC protobuf contract compatibility.
- [x] Public webchat polling.
- [ ] Webhook end-to-end provider thực tế.
- [x] AI provider timeout/fallback.
- [x] Billing usage reconciliation.

---

## 13. Security checklist

- [x] Secret Epic mới encrypted at rest.
- [x] Public account response chỉ trả configuration flags, không trả secret.
- [ ] OAuth state chống CSRF (chờ OAuth flow provider chính thức).
- [x] Webhook signature foundation cho tenant/Facebook.
- [x] Origin allowlist webchat.
- [x] Rate limit public widget endpoint.
- [ ] Log no token/message/exception credential.
- [x] GDPR export/delete/anonymize tenant scoped.
- [x] File upload allowlist and size limit cho document, avatar và tenant logo.
- [x] Import CSV/Excel size/header/row validation.
- [x] Import CSV/Excel formula-injection guard.

---

## 14. Definition of done chung

Một tính năng chỉ được xem hoàn tất khi:

1. [x] Có request/response DTO và mapper.
2. [x] Có migration nếu thay schema.
3. [x] Có tenant scope và permission guard.
4. [x] Có contract/unit/MVC test.
5. [x] Không trả/lưu/log secret sai phạm vi trong Epic mới.
6. [x] Frontend consumer đã cập nhật.
7. [x] Backend và frontend build pass.
8. [ ] Có smoke test hoặc integration test provider thực tế.
9. [x] Không tạo DTO trùng hoặc Map cho contract cố định.
10. [ ] Rollback hoặc feature flag được ghi rõ cho rollout.

---

## 15. Feature flag và rollout

- Bật từng kênh theo tenant.
- Bật AI suggestion theo tenant/package.
- Bật CRM Kanban sau migration.
- [x] Feature flag cấu hình cho Instagram/Zalo/AI auto-send/Marketplace/CRM Kanban.
- [x] AI không auto-send mặc định (`feature.ai.auto-send=false`).
- Giữ endpoint cũ trong một release.
- Dual-run mapping backend cũ/mới nếu response shape thay đổi.
- Rollback theo feature flag trước khi rollback migration.
- Không rollback bằng cách đưa entity trực tiếp trở lại API.

---

## 16. Rủi ro và biện pháp

| Rủi ro | Biện pháp |
|---|---|
| Zalo/Meta đổi webhook/API | Adapter riêng, version payload, contract test, feature flag |
| Cross-tenant data leak | Tenant filter ở repository/query/service, integration test |
| Public widget spam | Rate limit, origin allowlist, visitor session, idempotency |
| AI chi phí cao | Usage meter, package limit, timeout, fallback |
| Response shape drift | DTO/mapper test, frontend unwrap helper |
| Migration hub sai database | Migration per hub, baseline check, integration build |
| Realtime duplicate/missing message | Idempotency, sinceId, WebSocket reconnect, dedup |
| Import dữ liệu bẩn | Dry-run, allowlist, row validation, size limit |
| Secret lộ log/response | Security audit, log tests, masked response |

---

## 17. KPI

- Phase 1: ít nhất 1 tenant pilot chạy Facebook + web chat trong cùng inbox.
- Channel: 99.9% valid provider event được normalize hoặc đưa DLQ.
- First response: giảm đáng kể sau Unified Inbox.
- Phase 2: 3 tenant PRO dùng tag/follow-up/pipeline.
- CRM: 90% mutation truy cập qua người OWNER/EDITOR.
- Phase 3: pilot AI xử lý >60% tin nhắn phù hợp nhưng không auto-send khi chưa cho phép.
- Billing: 100% usage event reconciliation không trùng do idempotency.

---

## 18. Danh sách phần chưa hoàn tất

Các mục dưới đây là backlog còn lại, không tính phần đã triển khai nhưng chưa cần cập nhật checklist.

Kế hoạch chi tiết Facebook Messenger: [KE_HOACH_NANG_CAP_FACEBOOK.md](/home/ubuntu/ltanh/chatbot-saas/chatbot-saas-v2.1/KE_HOACH_NANG_CAP_FACEBOOK.md).

### 18.1 Provider/channel chưa có API hoặc credentials chính thức

- [ ] Instagram DM:
  - Đăng ký subscription Instagram trong cùng Meta integration.
  - Normalize webhook payload thành canonical message.
  - Gửi outbound qua Instagram Graph API.
  - Token health, expiry và masking theo chuẩn Facebook.
  - Không log page/user token hoặc webhook message.
  - Signed webhook/replay test và reject payload sai signature.
  - Test tenant/page ownership.
- [ ] Zalo OA:
  - Chốt tenant có Zalo OA xác thực.
  - Bổ sung credentials sandbox/production lưu encrypted.
  - Webhook verification và HMAC/signature validation.
  - Inbound/outbound adapter.
  - Token refresh/expiry.
  - DLQ/retry khi Zalo trả lỗi tạm thời.
  - Test secret masking và no-credential logs.
- [ ] Marketplace chat provider cụ thể:
  - Chỉ triển khai khi có API chính thức cho Shopee/Lazada/TikTok hoặc provider được chọn.
  - OAuth state/PKCE và callback flow.
  - Adapter theo cặp ShopId/ChannelAccount.
  - Webhook signature, replay protection và provider-specific DLQ.

### 18.2 Runtime, integration và test còn thiếu

- [ ] Realtime E2E:
  - WebSocket reconnect và replay/dedup theo tenant/conversation.
  - Test reconnect, connection loss và tenant isolation cho takeover/notification/presence.
- [ ] gRPC protobuf contract compatibility test.
- [ ] Webhook end-to-end với provider thật.
- [ ] Kafka/RabbitMQ retry và DLQ toàn hệ thống; thêm test retry, replay và discard.
- [ ] Contract test đầy đủ cho API mới: 400/401/403/404/409/429.
- [ ] Smoke test migration trên từng database hub tương ứng.
- [ ] Smoke test hoặc integration test cho Social/Marketplace credential flow.

### 18.3 Security và API hardening còn thiếu

- [ ] OAuth state chống CSRF cho các flow OAuth provider.
- [ ] Webhook signature/replay protection thống nhất theo provider.
- [ ] Central log/redaction audit để chắc chắn không log token, secret hoặc nội dung credential.
- [ ] Review OWNER guard cho mọi thao tác delete/ownership/billing.
- [ ] `@JsonIgnoreProperties(ignoreUnknown = true)` cho DTO cần backward compatibility.
- [ ] Migration reversible với rollback SQL/strategy rõ ràng.
- [ ] Hoàn thiện composite index, unique tenant-scoped constraint và soft-delete audit theo toàn hệ thống.

### 18.4 Feature rollout còn thiếu

- [ ] Feature flag framework/rollout dashboard theo từng tenant.
- [ ] Dual-run mapping backend cũ/mới trước khi tắt endpoint legacy.
- [ ] Rollback procedure và feature-flag kill switch cho từng kênh.
- [ ] End-to-end rollout test cho từng provider/channel.

## 19. Quyết định cần chốt

- [ ] Thứ tự rollout: web chat production → Instagram → Zalo.
- [ ] Zalo OA đã xác thực và credentials sandbox hay production?
- [ ] Auto-send AI có bật mặc định cho tenant pilot?
- [ ] Package billing giữ seat hay chuyển sang usage-based?
- [ ] Data retention cho visitor/customer/webchat logs?
- [ ] Giữ Botpress fallback hay tập trung Penny Bot?
- [ ] CRM export synchronous hay async cho tenant file lớn?
