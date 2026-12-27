package com.chatbot.core.customer.model;

import com.chatbot.core.kernel.tenant.BaseTenantEntity;
import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;

/**
 * Customer tag tenant-scoped — nhãn phân loại khách hàng (CRM-lite).
 * Quan hệ N-N với CustomerProfile qua bảng customer_profile_tags.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "customer_tags")
@EqualsAndHashCode(callSuper = true)
public class CustomerTag extends BaseTenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    /** Mã màu hiển thị, vd: #FF5733 */
    @Column(length = 20)
    private String color;

    @Column(length = 500)
    private String description;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @ManyToMany(mappedBy = "customerTags", fetch = FetchType.LAZY)
    @Builder.Default
    private Set<CustomerProfile> customerProfiles = new HashSet<>();

    @Override
    public Long getId() {
        return id;
    }
}
