package com.att.tdp.issueflow.entity;

import com.att.tdp.issueflow.entity.enums.ActorType;
import com.att.tdp.issueflow.entity.enums.AuditAction;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/**
 * Append-only audit trail for every state-changing action in the system.
 * Records are never updated or deleted — only inserted.
 *
 * actor = USER  → action was triggered by a human via the API (performedBy is set)
 * actor = SYSTEM → action was triggered by the scheduler (performedBy is null)
 *
 * entityType: the domain object that changed, e.g. "TICKET", "PROJECT", "COMMENT"
 * entityId:   the ID of that object
 */
@Entity
@Table(name = "audit_logs")
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AuditAction action;

    // Name of the domain type being acted on, e.g. "TICKET", "PROJECT"
    @Column(nullable = false)
    private String entityType;

    @Column(nullable = false)
    private Long entityId;

    // Null when actor = SYSTEM (scheduler has no associated user)
    @ManyToOne
    @JoinColumn(name = "performed_by")
    private User performedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ActorType actor;

    // Auto-filled by Hibernate on insert — no need to set manually
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant timestamp;
}