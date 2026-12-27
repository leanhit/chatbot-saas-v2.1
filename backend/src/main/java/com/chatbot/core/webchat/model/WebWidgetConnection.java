package com.chatbot.core.webchat.model;

import com.chatbot.core.kernel.tenant.BaseTenantEntity;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/**
 * Kết nối web chat widget của một tenant.
 * Mỗi widget nhúng trên website khách hàng tương ứng một connection,
 * định danh bằng publicKey (dùng trong URL widget, không cần auth).
 */
@Entity
@Table(name = "web_widget_connections")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(callSuper = true)
public class WebWidgetConnection extends BaseTenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Tên hiển thị trong dashboard (vd: "Widget trang chủ") */
    @Column(name = "name", nullable = false, length = 200)
    private String name;

    /** Key public nhúng vào website khách — không bí mật, dùng để định danh widget */
    @Column(name = "public_key", nullable = false, unique = true, length = 64)
    private String publicKey;

    /** Bot Penny xử lý tin nhắn (UUID dạng string, giống FacebookConnection.botId) */
    @Column(name = "bot_id")
    private String botId;

    /** Owner ID dùng khi routing/tạo conversation */
    @Column(name = "owner_id")
    private String ownerId;

    /** Domain được phép nhúng widget, phân cách bằng dấu phẩy. Null/rỗng = cho phép mọi domain (dev). */
    @Column(name = "allowed_domains", columnDefinition = "TEXT")
    private String allowedDomains;

    /** Tin nhắn chào hiển thị khi visitor mở widget */
    @Column(name = "welcome_message", length = 1000)
    private String welcomeMessage;

    @Column(name = "is_active")
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "is_enabled")
    @Builder.Default
    private Boolean isEnabled = true;

    @Override
    public UUID getId() {
        return id;
    }
}
