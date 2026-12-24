package com.chatbot.core.membership.model;

import com.chatbot.core.tenant.model.Tenant;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import com.chatbot.shared.utils.DateUtils;
import com.chatbot.shared.model.BaseEntity;

@Entity
@Table(name = "tenant_join_requests",
    uniqueConstraints = @UniqueConstraint(columnNames = {"tenant_id", "user_id"}))
@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantJoinRequest extends BaseEntity {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;
    
    // Application-level join: store userId instead of @ManyToOne relationship
    @Column(name = "user_id", nullable = false)
    private Long userId;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private MembershipStatus status = MembershipStatus.PENDING;
    
    
    

    

}
