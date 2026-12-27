package com.chatbot.core.kernel.tenant;

import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.Where;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Base entity for all tenant-scoped entities
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@MappedSuperclass
@Where(clause = "is_deleted = false")
public abstract class BaseTenantEntity {
    
    // Allow both Long and UUID IDs
    @Column(name = "tenant_key")
    private String tenantKey;
    
    // Add explicit tenantId field for database compatibility
    @Column(name = "tenant_id")
    private Long tenantId;
    
    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT, timezone = DateUtils.API_TIMEZONE)
    private LocalDateTime createdAt;
    
    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT, timezone = DateUtils.API_TIMEZONE)
    private LocalDateTime updatedAt;
    
    @Column(name = "created_by")
    private String createdBy;
    
    @Column(name = "updated_by")
    private String updatedBy;
    
    @Column(name = "is_deleted", nullable = false)
    private Boolean isDeleted = false;
    
    // Template methods for ID - to be implemented by concrete classes
    public abstract Object getId();
    
    // Tenant ID methods for compatibility
    public Long getTenantId() {
        return tenantId;
    }
    
    public void setTenantId(Long tenantId) {
        this.tenantId = tenantId;
    }
    
    @PrePersist
    protected void onCreate() {
        // Set tenant_key from context if null
        if (tenantKey == null) {
            tenantKey = TenantContext.getCurrentTenant();
        }
        
        // Set tenant_id from context — NEVER fallback to a hardcoded ID
        if (this.getTenantId() == null) {
            Long currentTenantId = TenantContext.getTenantId();
            if (currentTenantId != null) {
                this.setTenantId(currentTenantId);
            } else if (!allowsNullTenantScope()) {
                throw new IllegalStateException(
                    "TenantContext không được set — không thể tạo entity " +
                    this.getClass().getSimpleName() + " mà không có tenant scope.");
            }
        }
        
        if (createdBy == null) {
            createdBy = getCurrentUserId();
        }
        updatedBy = getCurrentUserId();
    }
    
    /**
     * Whether this entity type may be persisted without tenant scope (tenantId = null).
     * Override in entities that support global/shared rows (e.g. Category).
     */
    protected boolean allowsNullTenantScope() {
        return false;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedBy = getCurrentUserId();
    }
    
    private String getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated() && 
            !authentication.getName().equals("anonymousUser")) {
            return authentication.getName();
        }
        return "system";
    }
    
    /**
     * Soft delete method
     */
    public void softDelete() {
        this.isDeleted = true;
    }
    
    /**
     * Restore soft deleted entity
     */
    public void restore() {
        this.isDeleted = false;
    }
    
    /**
     * Check if entity is soft deleted
     */
    public boolean isDeleted() {
        return Boolean.TRUE.equals(isDeleted);
    }
}
