package com.chatbot.core.membership.model;

import com.chatbot.core.tenant.model.Tenant;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import com.chatbot.shared.utils.DateUtils;
import com.chatbot.shared.model.BaseEntity;

@Entity
@Table(
    name = "tenant_members",
    uniqueConstraints = {
        @UniqueConstraint(columnNames = {"tenant_id", "user_id"})
    }
)
@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantMember extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Liên kết tới Tenant
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    // Application-level join: store userId instead of @ManyToOne relationship
    @Column(name = "user_id", nullable = false)
    private Long userId;

    // Vai trò trong Tenant (OWNER, ADMIN, MEMBER)
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 50)
    private TenantRole role;

    // Trạng thái thành viên (Thay thế hoàn toàn cho biến active cũ)
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private MembershipStatus status = MembershipStatus.PENDING;


    
    @Column(name = "joined_at")
    private LocalDateTime joinedAt;





    // Helper method để kiểm tra nhanh quyền truy cập
    public boolean isActiveMember() {
        return MembershipStatus.ACTIVE.equals(this.status);
    }
}