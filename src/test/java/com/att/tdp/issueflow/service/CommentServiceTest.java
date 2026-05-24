package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.dto.request.CreateCommentRequest;
import com.att.tdp.issueflow.dto.request.UpdateCommentRequest;
import com.att.tdp.issueflow.dto.response.CommentResponse;
import com.att.tdp.issueflow.entity.Comment;
import com.att.tdp.issueflow.entity.Project;
import com.att.tdp.issueflow.entity.Ticket;
import com.att.tdp.issueflow.entity.User;
import com.att.tdp.issueflow.entity.enums.ActorType;
import com.att.tdp.issueflow.entity.enums.AuditAction;
import com.att.tdp.issueflow.entity.enums.TicketPriority;
import com.att.tdp.issueflow.entity.enums.TicketStatus;
import com.att.tdp.issueflow.entity.enums.TicketType;
import com.att.tdp.issueflow.entity.enums.UserRole;
import com.att.tdp.issueflow.exception.ResourceNotFoundException;
import com.att.tdp.issueflow.repository.CommentMentionRepository;
import com.att.tdp.issueflow.repository.CommentRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    @Mock private CommentRepository commentRepository;
    @Mock private CommentMentionRepository commentMentionRepository;
    @Mock private TicketRepository ticketRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuditLogService auditLogService;

    @InjectMocks private CommentService commentService;

    private User author;
    private Ticket ticket;

    @BeforeEach
    void setUp() {
        User owner = User.builder().username("admin").role(UserRole.ADMIN).build();
        owner.setId(1L);

        author = User.builder().username("dev").role(UserRole.DEVELOPER).build();
        author.setId(2L);

        Project project = Project.builder().name("P").owner(owner).build();
        project.setId(10L);

        ticket = Ticket.builder()
                .title("Bug")
                .status(TicketStatus.TODO)
                .priority(TicketPriority.LOW)
                .type(TicketType.BUG)
                .project(project)
                .build();
        ticket.setId(20L);
    }

    @Test
    void addComment_toValidTicket_returnsResponse() {
        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(author));
        when(ticketRepository.findByIdAndDeletedFalse(20L)).thenReturn(Optional.of(ticket));
        when(userRepository.findById(2L)).thenReturn(Optional.of(author));
        when(commentMentionRepository.findByComment_Id(any())).thenReturn(Collections.emptyList());
        when(commentRepository.save(any())).thenAnswer(inv -> {
            Comment c = inv.getArgument(0);
            c.setId(100L);
            return c;
        });

        CommentResponse res = commentService.addComment(20L,
                new CreateCommentRequest(2L, "Looks good"), "dev");

        assertThat(res.getId()).isEqualTo(100L);
        assertThat(res.getContent()).isEqualTo("Looks good");
        verify(auditLogService).log(eq(AuditAction.CREATE), eq("COMMENT"), eq(100L), eq(author), eq(ActorType.USER));
    }

    @Test
    void addComment_toDeletedTicket_throwsNotFound() {
        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(author));
        when(ticketRepository.findByIdAndDeletedFalse(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> commentService.addComment(99L,
                new CreateCommentRequest(2L, "Hello"), "dev"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void addComment_withMention_persistsCommentMention() {
        User mentioned = User.builder().username("alice").role(UserRole.DEVELOPER).build();
        mentioned.setId(3L);

        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(author));
        when(ticketRepository.findByIdAndDeletedFalse(20L)).thenReturn(Optional.of(ticket));
        when(userRepository.findById(2L)).thenReturn(Optional.of(author));
        when(userRepository.findByUsernameIgnoreCase("alice")).thenReturn(Optional.of(mentioned));
        when(commentMentionRepository.findByComment_Id(any())).thenReturn(Collections.emptyList());
        when(commentRepository.save(any())).thenAnswer(inv -> {
            Comment c = inv.getArgument(0);
            c.setId(101L);
            return c;
        });

        commentService.addComment(20L,
                new CreateCommentRequest(2L, "Hi @alice, please review"), "dev");

        // One CommentMention row should have been saved for alice
        verify(commentMentionRepository).save(any());
    }

    @Test
    void addComment_withUnknownMention_skipsSilently() {
        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(author));
        when(ticketRepository.findByIdAndDeletedFalse(20L)).thenReturn(Optional.of(ticket));
        when(userRepository.findById(2L)).thenReturn(Optional.of(author));
        when(userRepository.findByUsernameIgnoreCase("ghost")).thenReturn(Optional.empty());
        when(commentMentionRepository.findByComment_Id(any())).thenReturn(Collections.emptyList());
        when(commentRepository.save(any())).thenAnswer(inv -> {
            Comment c = inv.getArgument(0);
            c.setId(102L);
            return c;
        });

        commentService.addComment(20L,
                new CreateCommentRequest(2L, "Hey @ghost, are you there?"), "dev");

        // No CommentMention should be saved for an unknown username
        verify(commentMentionRepository, never()).save(any());
    }

    @Test
    void updateComment_reprocessesMentions() {
        User mentioned = User.builder().username("bob").role(UserRole.DEVELOPER).build();
        mentioned.setId(4L);

        Comment existing = Comment.builder()
                .ticket(ticket).author(author).content("Old content").build();
        existing.setId(200L);

        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(author));
        when(commentRepository.findById(200L)).thenReturn(Optional.of(existing));
        when(userRepository.findByUsernameIgnoreCase("bob")).thenReturn(Optional.of(mentioned));
        when(commentMentionRepository.findByComment_Id(200L)).thenReturn(Collections.emptyList());
        when(commentRepository.save(any())).thenReturn(existing);

        commentService.updateComment(200L, new UpdateCommentRequest("New content @bob"), "dev");

        // Old mentions wiped, new mention for bob saved
        verify(commentMentionRepository).deleteByComment_Id(200L);
        verify(commentMentionRepository).save(any());
    }

    @Test
    void updateComment_concurrentEdit_throwsOptimisticLock() {
        Comment existing = Comment.builder()
                .ticket(ticket).author(author).content("Content").build();
        existing.setId(201L);

        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(author));
        when(commentRepository.findById(201L)).thenReturn(Optional.of(existing));
        when(commentRepository.save(any()))
                .thenThrow(new ObjectOptimisticLockingFailureException(Comment.class, 201L));

        assertThatThrownBy(() ->
                commentService.updateComment(201L, new UpdateCommentRequest("Edit"), "dev"))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    @Test
    void deleteComment_removesMentionsAndComment() {
        Comment existing = Comment.builder()
                .ticket(ticket).author(author).content("To delete").build();
        existing.setId(300L);

        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(author));
        when(commentRepository.findById(300L)).thenReturn(Optional.of(existing));

        commentService.deleteComment(300L, "dev");

        verify(commentMentionRepository).deleteByComment_Id(300L);
        verify(commentRepository).delete(existing);
        verify(auditLogService).log(eq(AuditAction.DELETE), eq("COMMENT"), eq(300L), eq(author), eq(ActorType.USER));
    }
}
