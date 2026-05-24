package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.dto.request.CreateCommentRequest;
import com.att.tdp.issueflow.dto.request.UpdateCommentRequest;
import com.att.tdp.issueflow.dto.response.CommentResponse;
import com.att.tdp.issueflow.dto.response.MentionPageResponse;
import com.att.tdp.issueflow.entity.Comment;
import com.att.tdp.issueflow.entity.CommentMention;
import com.att.tdp.issueflow.entity.Ticket;
import com.att.tdp.issueflow.entity.User;
import com.att.tdp.issueflow.entity.enums.ActorType;
import com.att.tdp.issueflow.entity.enums.AuditAction;
import com.att.tdp.issueflow.exception.ResourceNotFoundException;
import com.att.tdp.issueflow.repository.CommentMentionRepository;
import com.att.tdp.issueflow.repository.CommentRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@Transactional
public class CommentService {

    private static final Pattern MENTION_PATTERN = Pattern.compile("@(\\w+)");

    private final CommentRepository commentRepository;
    private final CommentMentionRepository commentMentionRepository;
    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public CommentService(CommentRepository commentRepository,
                          CommentMentionRepository commentMentionRepository,
                          TicketRepository ticketRepository,
                          UserRepository userRepository,
                          AuditLogService auditLogService) {
        this.commentRepository = commentRepository;
        this.commentMentionRepository = commentMentionRepository;
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    public CommentResponse addComment(Long ticketId, CreateCommentRequest request, String authenticatedUsername) {
        User actor = loadUser(authenticatedUsername);

        Ticket ticket = ticketRepository.findByIdAndDeletedFalse(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + ticketId));

        User author = userRepository.findById(request.getAuthorId())
                .orElseThrow(() -> new ResourceNotFoundException("Author not found with id: " + request.getAuthorId()));

        Comment comment = Comment.builder()
                .ticket(ticket)
                .author(author)
                .content(request.getContent())
                .build();

        comment = commentRepository.save(comment);
        processMentions(comment);
        auditLogService.log(AuditAction.CREATE, "COMMENT", comment.getId(), actor, ActorType.USER);
        return toResponse(comment);
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> getComments(Long ticketId) {
        ticketRepository.findByIdAndDeletedFalse(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + ticketId));

        return commentRepository.findByTicketIdOrderByCreatedAtAsc(ticketId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public CommentResponse updateComment(Long commentId, UpdateCommentRequest request, String authenticatedUsername) {
        User actor = loadUser(authenticatedUsername);

        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found with id: " + commentId));

        comment.setContent(request.getContent());
        // save() may throw ObjectOptimisticLockingFailureException if another request
        // updated this comment concurrently — GlobalExceptionHandler maps that to 409
        comment = commentRepository.save(comment);

        // Re-process mentions: drop the old set and rebuild from the new content
        commentMentionRepository.deleteByComment_Id(commentId);
        processMentions(comment);

        auditLogService.log(AuditAction.UPDATE, "COMMENT", commentId, actor, ActorType.USER);
        return toResponse(comment);
    }

    public void deleteComment(Long commentId, String authenticatedUsername) {
        User actor = loadUser(authenticatedUsername);

        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found with id: " + commentId));

        // FK: comment_mentions.comment_id → comments.id — must delete mentions first
        commentMentionRepository.deleteByComment_Id(commentId);
        commentRepository.delete(comment);
        auditLogService.log(AuditAction.DELETE, "COMMENT", commentId, actor, ActorType.USER);
    }

    @Transactional(readOnly = true)
    public MentionPageResponse getMentions(Long userId, int page, int pageSize) {
        userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        Page<CommentMention> mentionPage = commentMentionRepository
                .findByMentionedUser_Id(userId,
                        PageRequest.of(page, pageSize, Sort.by(Sort.Direction.DESC, "comment.createdAt")));

        List<CommentResponse> data = mentionPage.getContent()
                .stream()
                .map(m -> toResponse(m.getComment()))
                .collect(Collectors.toList());

        return MentionPageResponse.builder()
                .data(data)
                .total(mentionPage.getTotalElements())
                .page(page)
                .build();
    }

    // --- helpers ---

    private User loadUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }

    // Scans content for @username tokens and persists one CommentMention per resolved user.
    // Duplicate mentions of the same user in one comment are deduplicated before insert.
    // Unresolved usernames are silently skipped.
    private void processMentions(Comment comment) {
        Set<String> seen = new HashSet<>();
        Matcher matcher = MENTION_PATTERN.matcher(comment.getContent());
        while (matcher.find()) {
            String username = matcher.group(1);
            if (seen.add(username.toLowerCase())) {
                userRepository.findByUsernameIgnoreCase(username).ifPresent(user ->
                        commentMentionRepository.save(CommentMention.builder()
                                .comment(comment)
                                .mentionedUser(user)
                                .build())
                );
            }
        }
    }

    private CommentResponse toResponse(Comment comment) {
        List<CommentResponse.MentionedUserSummary> mentions =
                commentMentionRepository.findByComment_Id(comment.getId())
                        .stream()
                        .map(m -> CommentResponse.MentionedUserSummary.builder()
                                .id(m.getMentionedUser().getId())
                                .username(m.getMentionedUser().getUsername())
                                .fullName(m.getMentionedUser().getFullName())
                                .build())
                        .collect(Collectors.toList());

        return CommentResponse.builder()
                .id(comment.getId())
                .ticketId(comment.getTicket().getId())
                .authorId(comment.getAuthor().getId())
                .content(comment.getContent())
                .createdAt(comment.getCreatedAt())
                .updatedAt(comment.getUpdatedAt())
                .mentionedUsers(mentions)
                .build();
    }
}
