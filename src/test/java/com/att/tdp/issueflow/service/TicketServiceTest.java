package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.dto.request.CreateTicketRequest;
import com.att.tdp.issueflow.dto.request.UpdateTicketRequest;
import com.att.tdp.issueflow.dto.response.TicketResponse;
import com.att.tdp.issueflow.entity.Project;
import com.att.tdp.issueflow.entity.Ticket;
import com.att.tdp.issueflow.entity.User;
import com.att.tdp.issueflow.entity.enums.ActorType;
import com.att.tdp.issueflow.entity.enums.AuditAction;
import com.att.tdp.issueflow.entity.enums.TicketPriority;
import com.att.tdp.issueflow.entity.enums.TicketStatus;
import com.att.tdp.issueflow.entity.enums.TicketType;
import com.att.tdp.issueflow.entity.enums.UserRole;
import com.att.tdp.issueflow.exception.BusinessRuleException;
import com.att.tdp.issueflow.exception.InvalidStatusTransitionException;
import com.att.tdp.issueflow.exception.ResourceNotFoundException;
import com.att.tdp.issueflow.repository.DependencyRepository;
import com.att.tdp.issueflow.repository.ProjectRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

    @Mock private TicketRepository ticketRepository;
    @Mock private ProjectRepository projectRepository;
    @Mock private UserRepository userRepository;
    @Mock private DependencyRepository dependencyRepository;
    @Mock private AuditLogService auditLogService;

    @InjectMocks private TicketService ticketService;

    private User developer;
    private User admin;
    private Project project;

    @BeforeEach
    void setUp() {
        developer = User.builder().username("dev").role(UserRole.DEVELOPER).build();
        developer.setId(1L);

        admin = User.builder().username("admin").role(UserRole.ADMIN).build();
        admin.setId(2L);

        project = Project.builder().name("TestProject").owner(admin).build();
        project.setId(10L);
    }

    @Test
    void createTicket_shouldAutoAssign() {
        // Two developers: dev has 0 open tickets, busyDev has 3 — dev should be picked
        User busyDev = User.builder().username("busyDev").role(UserRole.DEVELOPER).build();
        busyDev.setId(3L);

        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(developer));
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project));
        when(userRepository.findByRole(UserRole.DEVELOPER)).thenReturn(List.of(developer, busyDev));
        when(ticketRepository.countByAssigneeIdAndProjectIdAndStatusNotAndDeletedFalse(
                1L, 10L, TicketStatus.DONE)).thenReturn(0L);
        when(ticketRepository.countByAssigneeIdAndProjectIdAndStatusNotAndDeletedFalse(
                3L, 10L, TicketStatus.DONE)).thenReturn(3L);
        when(ticketRepository.save(any())).thenAnswer(inv -> {
            Ticket t = inv.getArgument(0);
            t.setId(100L);
            return t;
        });

        CreateTicketRequest req = new CreateTicketRequest(
                "Fix bug", null, TicketStatus.TODO, TicketPriority.LOW, TicketType.BUG, 10L, null, null);

        TicketResponse res = ticketService.createTicket(req, "dev");

        assertThat(res.getAssigneeId()).isEqualTo(1L);
        verify(auditLogService).log(eq(AuditAction.AUTO_ASSIGN), eq("TICKET"), any(), eq(null), eq(ActorType.SYSTEM));
    }

    @Test
    void createTicket_withExplicitAssignee() {
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project));
        when(userRepository.findById(1L)).thenReturn(Optional.of(developer));
        when(ticketRepository.save(any())).thenAnswer(inv -> {
            Ticket t = inv.getArgument(0);
            t.setId(101L);
            return t;
        });

        CreateTicketRequest req = new CreateTicketRequest(
                "Add feature", null, TicketStatus.TODO, TicketPriority.MEDIUM, TicketType.FEATURE, 10L, 1L, null);

        TicketResponse res = ticketService.createTicket(req, "admin");

        assertThat(res.getAssigneeId()).isEqualTo(1L);
        verify(auditLogService).log(eq(AuditAction.CREATE), eq("TICKET"), any(), eq(admin), eq(ActorType.USER));
    }

    @Test
    void getTicket_shouldReturnResponse() {
        Ticket ticket = Ticket.builder()
                .title("Sample")
                .status(TicketStatus.TODO)
                .priority(TicketPriority.LOW)
                .type(TicketType.FEATURE)
                .project(project)
                .build();
        ticket.setId(50L);

        when(ticketRepository.findByIdAndDeletedFalse(50L)).thenReturn(Optional.of(ticket));

        TicketResponse res = ticketService.getTicket(50L);

        assertThat(res.getId()).isEqualTo(50L);
        assertThat(res.getTitle()).isEqualTo("Sample");
    }

    @Test
    void getTicket_deletedTicket_throwsNotFound() {
        when(ticketRepository.findByIdAndDeletedFalse(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ticketService.getTicket(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateTicket_validForwardTransition() {
        Ticket ticket = Ticket.builder()
                .title("Old title")
                .status(TicketStatus.TODO)
                .priority(TicketPriority.LOW)
                .type(TicketType.FEATURE)
                .project(project)
                .build();
        ticket.setId(60L);

        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(developer));
        when(ticketRepository.findByIdAndDeletedFalse(60L)).thenReturn(Optional.of(ticket));
        when(ticketRepository.save(any())).thenReturn(ticket);

        UpdateTicketRequest req = new UpdateTicketRequest(null, null, TicketStatus.IN_PROGRESS, null, null, null);
        ticketService.updateTicket(60L, req, "dev");

        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.IN_PROGRESS);
        verify(auditLogService).log(eq(AuditAction.UPDATE), eq("TICKET"), eq(60L), eq(developer), eq(ActorType.USER));
    }

    @Test
    void updateTicket_backwardTransition_throws() {
        Ticket ticket = Ticket.builder()
                .title("Ticket")
                .status(TicketStatus.IN_PROGRESS)
                .priority(TicketPriority.LOW)
                .type(TicketType.FEATURE)
                .project(project)
                .build();
        ticket.setId(61L);

        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(developer));
        when(ticketRepository.findByIdAndDeletedFalse(61L)).thenReturn(Optional.of(ticket));

        UpdateTicketRequest req = new UpdateTicketRequest(null, null, TicketStatus.TODO, null, null, null);

        assertThatThrownBy(() -> ticketService.updateTicket(61L, req, "dev"))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    @Test
    void updateTicket_doneTicket_throws() {
        Ticket ticket = Ticket.builder()
                .title("Done ticket")
                .status(TicketStatus.DONE)
                .priority(TicketPriority.LOW)
                .type(TicketType.FEATURE)
                .project(project)
                .build();
        ticket.setId(62L);

        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(developer));
        when(ticketRepository.findByIdAndDeletedFalse(62L)).thenReturn(Optional.of(ticket));

        UpdateTicketRequest req = new UpdateTicketRequest("New title", null, null, null, null, null);

        assertThatThrownBy(() -> ticketService.updateTicket(62L, req, "dev"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("DONE");
    }

    @Test
    void updateTicket_toDone_withUnresolvedBlockers_throws() {
        Ticket ticket = Ticket.builder()
                .title("Blocked ticket")
                .status(TicketStatus.IN_PROGRESS)
                .priority(TicketPriority.LOW)
                .type(TicketType.FEATURE)
                .project(project)
                .build();
        ticket.setId(63L);

        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(developer));
        when(ticketRepository.findByIdAndDeletedFalse(63L)).thenReturn(Optional.of(ticket));
        when(dependencyRepository.existsByBlockedTicket_IdAndBlockerTicket_StatusNot(63L, TicketStatus.DONE))
                .thenReturn(true);

        UpdateTicketRequest req = new UpdateTicketRequest(null, null, TicketStatus.DONE, null, null, null);

        assertThatThrownBy(() -> ticketService.updateTicket(63L, req, "dev"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("unresolved blockers");
    }

    @Test
    void updateTicket_toDone_allBlockersDone_succeeds() {
        Ticket ticket = Ticket.builder()
                .title("Ready")
                .status(TicketStatus.IN_REVIEW)
                .priority(TicketPriority.LOW)
                .type(TicketType.BUG)
                .project(project)
                .build();
        ticket.setId(64L);

        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(developer));
        when(ticketRepository.findByIdAndDeletedFalse(64L)).thenReturn(Optional.of(ticket));
        when(dependencyRepository.existsByBlockedTicket_IdAndBlockerTicket_StatusNot(64L, TicketStatus.DONE))
                .thenReturn(false);
        when(ticketRepository.save(any())).thenReturn(ticket);

        UpdateTicketRequest req = new UpdateTicketRequest(null, null, TicketStatus.DONE, null, null, null);
        ticketService.updateTicket(64L, req, "dev");

        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.DONE);
    }

    @Test
    void deleteTicket_shouldSoftDeleteAndAudit() {
        Ticket ticket = Ticket.builder()
                .title("To delete")
                .status(TicketStatus.TODO)
                .priority(TicketPriority.LOW)
                .type(TicketType.BUG)
                .project(project)
                .build();
        ticket.setId(70L);

        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(developer));
        when(ticketRepository.findByIdAndDeletedFalse(70L)).thenReturn(Optional.of(ticket));
        when(ticketRepository.save(any())).thenReturn(ticket);

        ticketService.deleteTicket(70L, "dev");

        assertThat(ticket.isDeleted()).isTrue();
        verify(auditLogService).log(eq(AuditAction.DELETE), eq("TICKET"), eq(70L), eq(developer), eq(ActorType.USER));
    }

    @Test
    void restoreTicket_adminOnly_shouldClearDeletedFlag() {
        Ticket deleted = Ticket.builder()
                .title("Deleted")
                .status(TicketStatus.TODO)
                .priority(TicketPriority.LOW)
                .type(TicketType.BUG)
                .project(project)
                .build();
        deleted.setId(71L);
        deleted.setDeleted(true);

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(ticketRepository.findById(71L)).thenReturn(Optional.of(deleted));
        when(ticketRepository.save(any())).thenReturn(deleted);

        ticketService.restoreTicket(71L, "admin");

        assertThat(deleted.isDeleted()).isFalse();
        verify(auditLogService).log(eq(AuditAction.RESTORE), eq("TICKET"), eq(71L), eq(admin), eq(ActorType.USER));
    }

    @Test
    void restoreTicket_nonAdmin_throws() {
        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(developer));

        assertThatThrownBy(() -> ticketService.restoreTicket(71L, "dev"))
                .isInstanceOf(BusinessRuleException.class);
    }
}
