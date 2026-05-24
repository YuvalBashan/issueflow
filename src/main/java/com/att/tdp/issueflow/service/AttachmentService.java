package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.dto.response.AttachmentResponse;
import com.att.tdp.issueflow.entity.Attachment;
import com.att.tdp.issueflow.entity.Ticket;
import com.att.tdp.issueflow.entity.User;
import com.att.tdp.issueflow.entity.enums.ActorType;
import com.att.tdp.issueflow.entity.enums.AuditAction;
import com.att.tdp.issueflow.exception.BusinessRuleException;
import com.att.tdp.issueflow.exception.ResourceNotFoundException;
import com.att.tdp.issueflow.repository.AttachmentRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional
public class AttachmentService {

    private static final long MAX_SIZE = 10L * 1024 * 1024; // 10 MB
    private static final Set<String> ALLOWED_TYPES = Set.of(
            "image/png", "image/jpeg", "application/pdf", "text/plain");

    private final AttachmentRepository attachmentRepository;
    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public AttachmentService(AttachmentRepository attachmentRepository,
                             TicketRepository ticketRepository,
                             UserRepository userRepository,
                             AuditLogService auditLogService) {
        this.attachmentRepository = attachmentRepository;
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    public AttachmentResponse upload(Long ticketId, MultipartFile file, String authenticatedUsername) {
        User actor = loadUser(authenticatedUsername);
        Ticket ticket = loadTicket(ticketId);

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            throw new BusinessRuleException(
                    "Unsupported file type. Allowed: image/png, image/jpeg, application/pdf, text/plain");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BusinessRuleException("File exceeds the maximum allowed size of 10 MB");
        }

        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new BusinessRuleException("Failed to read uploaded file");
        }

        Attachment attachment = attachmentRepository.save(Attachment.builder()
                .ticket(ticket)
                .filename(file.getOriginalFilename())
                .contentType(contentType)
                .fileSize(file.getSize())
                .data(data)
                .build());

        auditLogService.log(AuditAction.CREATE, "ATTACHMENT", attachment.getId(), actor, ActorType.USER);
        return toResponse(attachment);
    }

    @Transactional(readOnly = true)
    public List<AttachmentResponse> listAttachments(Long ticketId) {
        loadTicket(ticketId);
        return attachmentRepository.findByTicket_Id(ticketId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    // Returns the entity so the controller can set Content-Type and Content-Disposition headers.
    @Transactional(readOnly = true)
    public Attachment download(Long ticketId, Long attachmentId) {
        loadTicket(ticketId);
        return attachmentRepository.findById(attachmentId)
                .filter(a -> a.getTicket().getId().equals(ticketId))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Attachment not found with id: " + attachmentId));
    }

    public void deleteAttachment(Long ticketId, Long attachmentId, String authenticatedUsername) {
        User actor = loadUser(authenticatedUsername);
        Attachment attachment = attachmentRepository.findById(attachmentId)
                .filter(a -> a.getTicket().getId().equals(ticketId))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Attachment not found with id: " + attachmentId));

        attachmentRepository.delete(attachment);
        auditLogService.log(AuditAction.DELETE, "ATTACHMENT", attachmentId, actor, ActorType.USER);
    }

    // --- helpers ---

    private User loadUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }

    private Ticket loadTicket(Long id) {
        return ticketRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + id));
    }

    private AttachmentResponse toResponse(Attachment attachment) {
        return AttachmentResponse.builder()
                .id(attachment.getId())
                .ticketId(attachment.getTicket().getId())
                .filename(attachment.getFilename())
                .contentType(attachment.getContentType())
                .fileSize(attachment.getFileSize())
                .uploadedAt(attachment.getUploadedAt())
                .build();
    }
}
