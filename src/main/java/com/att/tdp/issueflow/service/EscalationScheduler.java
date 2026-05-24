package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.entity.Ticket;
import com.att.tdp.issueflow.entity.enums.ActorType;
import com.att.tdp.issueflow.entity.enums.AuditAction;
import com.att.tdp.issueflow.entity.enums.TicketStatus;
import com.att.tdp.issueflow.repository.TicketRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

// Background job — runs every 60 seconds to bump the priority of overdue tickets.
// Uses actor = SYSTEM in audit logs because no human triggered these changes.
@Component
public class EscalationScheduler {

    private final TicketRepository ticketRepository;
    private final AuditLogService auditLogService;

    public EscalationScheduler(TicketRepository ticketRepository, AuditLogService auditLogService) {
        this.ticketRepository = ticketRepository;
        this.auditLogService = auditLogService;
    }

    @Scheduled(fixedRate = 60_000)
    @Transactional
    public void escalateOverdueTickets() {
        List<Ticket> overdue = ticketRepository
                .findByDueDateBeforeAndStatusNotAndDeletedFalse(Instant.now(), TicketStatus.DONE);

        for (Ticket ticket : overdue) {
            // next() stays at CRITICAL if already at max — so re-runs are safe (idempotent cap)
            ticket.setPriority(ticket.getPriority().next());
            ticket.setOverdue(true);
            ticketRepository.save(ticket);
            auditLogService.log(AuditAction.ESCALATE, "TICKET", ticket.getId(), null, ActorType.SYSTEM);
        }
    }
}
