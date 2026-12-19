package com.chatbot.shared.model;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

/**
 * Base class for entities using {@link Instant} audit timestamps
 * (timestamptz columns). For LocalDateTime-based entities use {@link BaseEntity}.
 */
@MappedSuperclass
@Getter
@Setter
public abstract class BaseInstantEntity {

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
