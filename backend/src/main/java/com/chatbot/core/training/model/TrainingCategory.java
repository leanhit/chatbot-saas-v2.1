package com.chatbot.core.training.model;

import com.chatbot.core.kernel.tenant.BaseTenantEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.EqualsAndHashCode;

/**
 * Training Category entity for organizing training materials
 */
@Getter
@Setter
@Entity
@Table(name = "training_categories")
@EqualsAndHashCode(callSuper = true)
public class TrainingCategory extends BaseTenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Override
    public Long getId() {
        return id;
    }
}
