package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.dto.response.AttachmentResponse;
import com.att.tdp.issueflow.entity.Attachment;
import com.att.tdp.issueflow.entity.Project;
import com.att.tdp.issueflow.entity.Ticket;
import com.att.tdp.issueflow.entity.User;
import com.att.tdp.issueflow.entity.enums.TicketPriority;
import com.att.tdp.issueflow.entity.enums.TicketStatus;
import com.att.tdp.issueflow.entity.enums.TicketType;
import com.att.tdp.issueflow.entity.enums.UserRole;
import com.att.tdp.issueflow.exception.BusinessRuleException;
import com.att.tdp.issueflow.repository.AttachmentRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AttachmentServiceTest {

    @Mock private AttachmentRepository attachmentRepository;
    @Mock private TicketRepository ticketRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuditLogService auditLogService;

    @InjectMocks private AttachmentService attachmentService;

    private User actor;
    private Ticket ticket;

    @BeforeEach
    void setUp() {
        actor = User.builder().username("dev").role(UserRole.DEVELOPER).build();
        actor.setId(1L);

        User owner = User.builder().username("admin").role(UserRole.ADMIN).build();
        owner.setId(2L);

        Project project = Project.builder().name("P").owner(owner).build();
        project.setId(10L);

        ticket = Ticket.builder()
                .title("Bug").status(TicketStatus.TODO).priority(TicketPriority.LOW)
                .type(TicketType.BUG).project(project).build();
        ticket.setId(20L);
    }

    @Test
    void upload_validPng_succeeds() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "screenshot.png", "image/png", new byte[]{1, 2, 3});

        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(actor));
        when(ticketRepository.findByIdAndDeletedFalse(20L)).thenReturn(Optional.of(ticket));
        when(attachmentRepository.save(any())).thenAnswer(inv -> {
            Attachment a = inv.getArgument(0);
            a.setId(100L);
            return a;
        });

        AttachmentResponse res = attachmentService.upload(20L, file, "dev");

        assertThat(res.getFilename()).isEqualTo("screenshot.png");
        assertThat(res.getContentType()).isEqualTo("image/png");
        assertThat(res.getFileSize()).isEqualTo(3L);
        verify(auditLogService).log(any(), any(), any(), any(), any());
    }

    @Test
    void upload_validPdf_succeeds() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "report.pdf", "application/pdf", new byte[]{10, 20});

        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(actor));
        when(ticketRepository.findByIdAndDeletedFalse(20L)).thenReturn(Optional.of(ticket));
        when(attachmentRepository.save(any())).thenAnswer(inv -> {
            Attachment a = inv.getArgument(0);
            a.setId(101L);
            return a;
        });

        AttachmentResponse res = attachmentService.upload(20L, file, "dev");

        assertThat(res.getContentType()).isEqualTo("application/pdf");
    }

    @Test
    void upload_invalidType_throws() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "anim.gif", "image/gif", new byte[]{1, 2, 3});

        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(actor));
        when(ticketRepository.findByIdAndDeletedFalse(20L)).thenReturn(Optional.of(ticket));

        assertThatThrownBy(() -> attachmentService.upload(20L, file, "dev"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Unsupported file type");
    }

    @Test
    void upload_oversizedFile_throws() {
        byte[] bigData = new byte[11 * 1024 * 1024]; // 11 MB > 10 MB limit
        MockMultipartFile file = new MockMultipartFile(
                "file", "huge.png", "image/png", bigData);

        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(actor));
        when(ticketRepository.findByIdAndDeletedFalse(20L)).thenReturn(Optional.of(ticket));

        assertThatThrownBy(() -> attachmentService.upload(20L, file, "dev"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("maximum allowed size");
    }
}
