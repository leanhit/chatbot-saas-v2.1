package com.chatbot.core.tenant.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.chatbot.shared.utils.DateUtils;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import com.chatbot.shared.model.BaseEntity;

/**
 * Tenant-configured outbound webhook endpoint for conversation events.
 * events = comma-separated event types, or "*" for all events.
 */
@Entity
@Table(name = "tenant_webhooks")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantWebhook extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "url", nullable = false, length = 2048)
    private String url;

    @Column(name = "secret")
    private String secret;

    @Column(name = "events", columnDefinition = "TEXT")
    private String events;

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "updated_by")
    private String updatedBy;



    public boolean subscribesTo(String eventType) {
        if (events == null || events.isBlank() || "*".equals(events.trim())) {
            return true;
        }
        for (String e : events.split(",")) {
            if (e.trim().equals(eventType)) {
                return true;
            }
        }
        return false;
    }
}
