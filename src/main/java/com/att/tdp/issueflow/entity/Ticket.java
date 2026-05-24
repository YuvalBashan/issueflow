package com.att.tdp.issueflow.entity;

import com.att.tdp.issueflow.entity.enums.TicketPriority;
import com.att.tdp.issueflow.entity.enums.TicketStatus;
import com.att.tdp.issueflow.entity.enums.TicketType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/**
 * Core work item in the system. Each ticket belongs to exactly one project.
 *
 * Status lifecycle: TODO → IN_PROGRESS → IN_REVIEW → DONE (forward only).
 * A DONE ticket cannot be updated.
 *
 * Optimistic locking (@Version): if two users try to update the same ticket
 * simultaneously, the second one gets an OptimisticLockException — preventing
 * silent data overwrites without expensive DB-level row locks.
 *
 * isOverdue: persisted flag set by the auto-escalation scheduler when priority
 * reaches CRITICAL. Cleared when a user manually changes the priority.
 *
 * Soft delete: same pattern as Project — deleted=true hides from normal queries.
 */
@Entity
@Table(name = "tickets")
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder


public class Ticket extends BaseEntity {

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TicketStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TicketPriority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TicketType type;

    @ManyToOne(optional = false)
    @JoinColumn(name = "project_id")
    private Project project;

    // Nullable — ticket may start unassigned; auto-assignment fills this in
    @ManyToOne
    @JoinColumn(name = "assignee_id")
    private User assignee;

    // Nullable — not every ticket has a deadline
    private Instant dueDate;

    // Set by scheduler when priority reaches CRITICAL and ticket is still overdue.
    // Cleared when user manually changes priority via PATCH /tickets/{id}.
    @Column(nullable = false)
    @Builder.Default
    private boolean isOverdue = false;

    // Soft delete — same pattern as Project
    @Column(nullable = false)
    @Builder.Default
    private boolean deleted = false;

    // Optimistic locking — JPA increments this on every UPDATE.
    // If two transactions read version=5 and both try to update,
    // the second one fails with OptimisticLockException.
    @Version
    private Long version;

    // Set once at insert, never updated
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}