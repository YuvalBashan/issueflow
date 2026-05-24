package com.att.tdp.issueflow.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * Models the "A is blocked by B" relationship between tickets.
 *
 * blockedTicket  = the ticket that cannot proceed (the :ticketId in the URL)
 * blockerTicket  = the ticket that is blocking it (the "blockedBy" in the request body)
 *
 * Business rule (enforced in service layer):
 * - Both tickets must belong to the same project.
 * - A ticket cannot transition to DONE if it has any unresolved blockers (blockerTicket.status != DONE).
 *
 * The unique constraint prevents adding the same dependency twice.
 */
@Entity
@Table(
        name = "dependencies",
        uniqueConstraints = @UniqueConstraint(columnNames = {"blocked_ticket_id", "blocker_ticket_id"})
)
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Dependency extends BaseEntity {

    @ManyToOne(optional = false)
    @JoinColumn(name = "blocked_ticket_id")
    private Ticket blockedTicket;

    @ManyToOne(optional = false)
    @JoinColumn(name = "blocker_ticket_id")
    private Ticket blockerTicket;
}