package com.chatbot.core.membership.model;

import com.chatbot.core.tenant.model.Tenant;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import com.chatbot.shared.model.BaseCreatedEntity;

// TenantInvitation.java
@Entity
@Table(name = "tenant_invitations")
@Getter
@Builder
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TenantInvitation extends BaseCreatedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;
    
    @Column(nullable = false)
    private String email;
    
    @Column(nullable = false, length = 50)
    @Enumerated(EnumType.STRING)
    private TenantRole role;
    
    @Column(nullable = false, unique = true)
    private String token;
    
    @Column(nullable = false, length = 50)
    @Enumerated(EnumType.STRING)
    private InvitationStatus status;
    
    
    @Column(name = "expires_at")
    private LocalDateTime expiresAt;
    
    // Application-level join: store invitedByUserId instead of @ManyToOne relationship
    @Column(name = "invited_by")
    private Long invitedByUserId;
}
