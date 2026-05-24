package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.dto.request.AddDependencyRequest;
import com.att.tdp.issueflow.entity.Project;
import com.att.tdp.issueflow.entity.Ticket;
import com.att.tdp.issueflow.entity.User;
import com.att.tdp.issueflow.entity.enums.TicketPriority;
import com.att.tdp.issueflow.entity.enums.TicketStatus;
import com.att.tdp.issueflow.entity.enums.TicketType;
import com.att.tdp.issueflow.entity.enums.UserRole;
import com.att.tdp.issueflow.exception.BusinessRuleException;
import com.att.tdp.issueflow.exception.ResourceNotFoundException;
import com.att.tdp.issueflow.repository.DependencyRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DependencyServiceTest {

    @Mock private DependencyRepository dependencyRepository;
    @Mock private TicketRepository ticketRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuditLogService auditLogService;

    @InjectMocks private DependencyService dependencyService;

    private User actor;
    private Project project;
    private Ticket ticketA;
    private Ticket ticketB;

    @BeforeEach
    void setUp() {
        actor = User.builder().username("dev").role(UserRole.DEVELOPER).build();
        actor.setId(1L);

        User owner = User.builder().username("admin").role(UserRole.ADMIN).build();
        owner.setId(2L);

        project = Project.builder().name("P").owner(owner).build();
        project.setId(10L);

        ticketA = Ticket.builder()
                .title("A").status(TicketStatus.TODO).priority(TicketPriority.LOW)
                .type(TicketType.BUG).project(project).build();
        ticketA.setId(1L);

        ticketB = Ticket.builder()
                .title("B").status(TicketStatus.TODO).priority(TicketPriority.LOW)
                .type(TicketType.BUG).project(project).build();
        ticketB.setId(2L);
    }

    @Test
    void addDependency_happy_savesDependency() {
        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(actor));
        when(ticketRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(ticketA));
        when(ticketRepository.findByIdAndDeletedFalse(2L)).thenReturn(Optional.of(ticketB));
        when(dependencyRepository.existsByBlockedTicket_IdAndBlockerTicket_Id(1L, 2L)).thenReturn(false);
        when(dependencyRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        dependencyService.addDependency(1L, new AddDependencyRequest(2L), "dev");

        verify(dependencyRepository).save(any());
    }

    @Test
    void addDependency_selfDependency_throws() {
        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(actor));

        assertThatThrownBy(() -> dependencyService.addDependency(1L, new AddDependencyRequest(1L), "dev"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("cannot block itself");
    }

    @Test
    void addDependency_crossProject_throws() {
        Project otherProject = Project.builder().name("Other").owner(actor).build();
        otherProject.setId(20L);

        Ticket ticketOther = Ticket.builder()
                .title("Other").status(TicketStatus.TODO).priority(TicketPriority.LOW)
                .type(TicketType.BUG).project(otherProject).build();
        ticketOther.setId(3L);

        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(actor));
        when(ticketRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(ticketA));
        when(ticketRepository.findByIdAndDeletedFalse(3L)).thenReturn(Optional.of(ticketOther));

        assertThatThrownBy(() -> dependencyService.addDependency(1L, new AddDependencyRequest(3L), "dev"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("same project");
    }

    @Test
    void addDependency_duplicate_throws() {
        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(actor));
        when(ticketRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(ticketA));
        when(ticketRepository.findByIdAndDeletedFalse(2L)).thenReturn(Optional.of(ticketB));
        when(dependencyRepository.existsByBlockedTicket_IdAndBlockerTicket_Id(1L, 2L)).thenReturn(true);

        assertThatThrownBy(() -> dependencyService.addDependency(1L, new AddDependencyRequest(2L), "dev"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void removeDependency_happy_deletesDependency() {
        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(actor));
        when(dependencyRepository.existsByBlockedTicket_IdAndBlockerTicket_Id(1L, 2L)).thenReturn(true);

        dependencyService.removeDependency(1L, 2L, "dev");

        verify(dependencyRepository).deleteByBlockedTicket_IdAndBlockerTicket_Id(1L, 2L);
    }

    @Test
    void removeDependency_notFound_throws() {
        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(actor));
        when(dependencyRepository.existsByBlockedTicket_IdAndBlockerTicket_Id(1L, 2L)).thenReturn(false);

        assertThatThrownBy(() -> dependencyService.removeDependency(1L, 2L, "dev"))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(dependencyRepository, never()).deleteByBlockedTicket_IdAndBlockerTicket_Id(any(), any());
    }
}
