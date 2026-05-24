package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.entity.Project;
import com.att.tdp.issueflow.entity.Ticket;
import com.att.tdp.issueflow.entity.User;
import com.att.tdp.issueflow.entity.enums.ActorType;
import com.att.tdp.issueflow.entity.enums.AuditAction;
import com.att.tdp.issueflow.entity.enums.TicketPriority;
import com.att.tdp.issueflow.entity.enums.TicketStatus;
import com.att.tdp.issueflow.entity.enums.TicketType;
import com.att.tdp.issueflow.entity.enums.UserRole;
import com.att.tdp.issueflow.repository.TicketRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EscalationSchedulerTest {

    @Mock private TicketRepository ticketRepository;
    @Mock private AuditLogService auditLogService;

    @InjectMocks private EscalationScheduler escalationScheduler;

    private Project project;

    @BeforeEach
    void setUp() {
        User owner = User.builder().username("admin").role(UserRole.ADMIN).build();
        owner.setId(1L);
        project = Project.builder().name("P").owner(owner).build();
        project.setId(10L);
    }

    @Test
    void escalate_overdueTicketBelowCritical_bumpsPriority() {
        Ticket ticket = Ticket.builder()
                .title("Overdue low")
                .status(TicketStatus.IN_PROGRESS)
                .priority(TicketPriority.LOW)
                .type(TicketType.BUG)
                .project(project)
                .dueDate(Instant.now().minusSeconds(3600))
                .build();
        ticket.setId(1L);

        when(ticketRepository.findByDueDateBeforeAndStatusNotAndDeletedFalse(any(), eq(TicketStatus.DONE)))
                .thenReturn(List.of(ticket));
        when(ticketRepository.save(any())).thenReturn(ticket);

        escalationScheduler.escalateOverdueTickets();

        assertThat(ticket.getPriority()).isEqualTo(TicketPriority.MEDIUM);
    }

    @Test
    void escalate_overdueTicketAtCritical_staysAtCritical() {
        Ticket ticket = Ticket.builder()
                .title("Already critical")
                .status(TicketStatus.IN_PROGRESS)
                .priority(TicketPriority.CRITICAL)
                .type(TicketType.BUG)
                .project(project)
                .dueDate(Instant.now().minusSeconds(3600))
                .build();
        ticket.setId(2L);

        when(ticketRepository.findByDueDateBeforeAndStatusNotAndDeletedFalse(any(), eq(TicketStatus.DONE)))
                .thenReturn(List.of(ticket));
        when(ticketRepository.save(any())).thenReturn(ticket);

        escalationScheduler.escalateOverdueTickets();

        assertThat(ticket.getPriority()).isEqualTo(TicketPriority.CRITICAL);
    }

    @Test
    void escalate_setsIsOverdueTrueAndWritesSystemAuditLog() {
        Ticket ticket = Ticket.builder()
                .title("Overdue")
                .status(TicketStatus.TODO)
                .priority(TicketPriority.MEDIUM)
                .type(TicketType.FEATURE)
                .project(project)
                .dueDate(Instant.now().minusSeconds(3600))
                .build();
        ticket.setId(3L);

        when(ticketRepository.findByDueDateBeforeAndStatusNotAndDeletedFalse(any(), eq(TicketStatus.DONE)))
                .thenReturn(List.of(ticket));
        when(ticketRepository.save(any())).thenReturn(ticket);

        escalationScheduler.escalateOverdueTickets();

        assertThat(ticket.isOverdue()).isTrue();
        verify(auditLogService).log(eq(AuditAction.ESCALATE), eq("TICKET"), eq(3L), isNull(), eq(ActorType.SYSTEM));
    }

    @Test
    void escalate_noOverdueTickets_doesNothing() {
        when(ticketRepository.findByDueDateBeforeAndStatusNotAndDeletedFalse(any(), eq(TicketStatus.DONE)))
                .thenReturn(List.of());

        escalationScheduler.escalateOverdueTickets();

        verify(ticketRepository).findByDueDateBeforeAndStatusNotAndDeletedFalse(any(), eq(TicketStatus.DONE));
        // No save, no audit log
        verify(auditLogService, org.mockito.Mockito.never()).log(any(), any(), any(), any(), any());
    }
}
