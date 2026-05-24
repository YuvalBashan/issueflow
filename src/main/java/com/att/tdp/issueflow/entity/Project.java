package com.att.tdp.issueflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * Represents a top-level container that groups related tickets together.
 *
 * Soft delete: deleted=true hides the project from normal queries.
 * Only ADMIN users can restore a soft-deleted project via POST /projects/{id}/restore.
 * Hard delete is not exposed through the API.
 *
 * owner is a ManyToOne (many projects can have the same owner).
 * We store only the FK (owner_id) — no back-reference List<Project> on User
 * to avoid N+1 query problems.
 */

@Entity
@Table(name = "projects")
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder


public class Project extends BaseEntity {

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    // FK to the user who owns this project
    @ManyToOne(optional = false)
    @JoinColumn(name = "owner_id")
    private User owner;

    // Soft delete — deleted projects are hidden from normal queries but restorable by ADMIN
    @Column(nullable = false)
    @Builder.Default
    private boolean deleted = false;
}