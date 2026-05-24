package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.dto.response.ImportResultResponse;
import com.att.tdp.issueflow.entity.Project;
import com.att.tdp.issueflow.entity.Ticket;
import com.att.tdp.issueflow.entity.User;
import com.att.tdp.issueflow.entity.enums.TicketPriority;
import com.att.tdp.issueflow.entity.enums.TicketStatus;
import com.att.tdp.issueflow.entity.enums.TicketType;
import com.att.tdp.issueflow.entity.enums.UserRole;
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
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CsvImportExportTest {

    @Mock private TicketRepository ticketRepository;
    @Mock private ProjectRepository projectRepository;
    @Mock private UserRepository userRepository;
    @Mock private DependencyRepository dependencyRepository;
    @Mock private AuditLogService auditLogService;

    @InjectMocks private TicketService ticketService;

    private User admin;
    private User developer;
    private Project project;

    @BeforeEach
    void setUp() {
        admin = User.builder().username("admin").role(UserRole.ADMIN).build();
        admin.setId(1L);

        developer = User.builder().username("dev").role(UserRole.DEVELOPER).build();
        developer.setId(2L);

        project = Project.builder().name("P").owner(admin).build();
        project.setId(10L);
    }

    @Test
    void exportTickets_producesValidCsvWithHeaderAndRows() {
        Ticket ticket = Ticket.builder()
                .title("Bug Fix").description("A bug")
                .status(TicketStatus.TODO).priority(TicketPriority.HIGH)
                .type(TicketType.BUG).project(project).assignee(developer)
                .build();
        ticket.setId(50L);

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project));
        when(ticketRepository.findByProjectIdAndDeletedFalse(10L)).thenReturn(List.of(ticket));

        byte[] csv = ticketService.exportTickets(10L, "admin");
        String content = new String(csv, StandardCharsets.UTF_8);

        assertThat(content).contains("id,title,description,status,priority,type,assigneeId");
        assertThat(content).contains("Bug Fix");
        assertThat(content).contains("TODO");
        assertThat(content).contains("HIGH");
    }

    @Test
    void importTickets_validRow_createsTicket() {
        String csv = "title,status,priority,type,assigneeId\nValid Ticket,TODO,LOW,BUG,2\n";
        MockMultipartFile file = new MockMultipartFile("file", "tickets.csv", "text/csv",
                csv.getBytes(StandardCharsets.UTF_8));

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project));
        when(userRepository.findById(2L)).thenReturn(Optional.of(developer));
        when(ticketRepository.save(any())).thenAnswer(inv -> {
            Ticket t = inv.getArgument(0);
            t.setId(200L);
            return t;
        });

        ImportResultResponse result = ticketService.importTickets(10L, file, "admin");

        assertThat(result.getCreated()).isEqualTo(1);
        assertThat(result.getFailed()).isEqualTo(0);
        assertThat(result.getErrors()).isEmpty();
    }

    @Test
    void importTickets_invalidStatusRow_countedAsFailed() {
        String csv = "title,status,priority,type,assigneeId\nBad Ticket,INVALID_STATUS,LOW,BUG,2\n";
        MockMultipartFile file = new MockMultipartFile("file", "tickets.csv", "text/csv",
                csv.getBytes(StandardCharsets.UTF_8));

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project));

        ImportResultResponse result = ticketService.importTickets(10L, file, "admin");

        assertThat(result.getCreated()).isEqualTo(0);
        assertThat(result.getFailed()).isEqualTo(1);
        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0)).contains("Row 2").contains("INVALID_STATUS");
    }

    @Test
    void importTickets_blankTitleRow_countedAsFailed() {
        String csv = "title,status,priority,type,assigneeId\n,TODO,LOW,BUG,2\n";
        MockMultipartFile file = new MockMultipartFile("file", "tickets.csv", "text/csv",
                csv.getBytes(StandardCharsets.UTF_8));

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project));

        ImportResultResponse result = ticketService.importTickets(10L, file, "admin");

        assertThat(result.getCreated()).isEqualTo(0);
        assertThat(result.getFailed()).isEqualTo(1);
        assertThat(result.getErrors().get(0)).contains("Row 2").contains("title");
    }

    @Test
    void importTickets_mixedRows_createdPlusFailedEqualsTotalRows() {
        String csv = "title,status,priority,type,assigneeId\n" +
                     "Good,TODO,LOW,BUG,2\n" +
                     ",TODO,LOW,BUG,2\n" +
                     "Bad,NOT_A_STATUS,LOW,BUG,2\n";
        MockMultipartFile file = new MockMultipartFile("file", "tickets.csv", "text/csv",
                csv.getBytes(StandardCharsets.UTF_8));

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project));
        when(userRepository.findById(2L)).thenReturn(Optional.of(developer));
        when(ticketRepository.save(any())).thenAnswer(inv -> {
            Ticket t = inv.getArgument(0);
            t.setId(300L);
            return t;
        });

        ImportResultResponse result = ticketService.importTickets(10L, file, "admin");

        assertThat(result.getCreated()).isEqualTo(1);
        assertThat(result.getFailed()).isEqualTo(2);
        assertThat(result.getCreated() + result.getFailed()).isEqualTo(3);
        verify(ticketRepository, times(1)).save(any());
    }
}
