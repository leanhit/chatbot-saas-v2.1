package com.chatbot.core.user.model;

import com.chatbot.core.user.profile.UserProfile;
import com.chatbot.core.identity.model.SystemRole;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import com.chatbot.shared.utils.DateUtils;
import com.chatbot.shared.model.BaseEntity;

/**
 * System User Entity - Mở rộng từ Auth để quản lý user system
 * Chứa thông tin authentication và basic user info
 */
@Entity
@Table(name = "users")
@EntityListeners(UserEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(unique = true, nullable = false)
    private String email;
    
    @Column(nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(name = "system_role", nullable = false, length = 50)
    private com.chatbot.core.identity.model.SystemRole systemRole;

    @Builder.Default
    @Column(name = "is_active", nullable = false, columnDefinition = "boolean default true")
    private Boolean isActive = true;

    // --- 2FA (TOTP) ---
    @Column(name = "totp_secret", length = 64)
    private String totpSecret;

    @Builder.Default
    @Column(name = "totp_enabled", nullable = false, columnDefinition = "boolean default false")
    private Boolean totpEnabled = false;

    

    // --- relationships ---
    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private UserProfile profile;

    // --- Optimistic Locking Version ---
    @Version
    @Column(name = "version")
    private Long version;

    // --- Simple Payment Balance ---
    @Builder.Default
    @Column(name = "balance", nullable = false, precision = 15, scale = 2)
    private java.math.BigDecimal balance = java.math.BigDecimal.ZERO;




}
