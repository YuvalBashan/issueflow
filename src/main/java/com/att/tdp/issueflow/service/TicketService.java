package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.dto.request.CreateTicketRequest;
import com.att.tdp.issueflow.dto.request.UpdateTicketRequest;
import com.att.tdp.issueflow.dto.response.ImportResultResponse;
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
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
public class TicketService {

    private final TicketRepository ticketRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final DependencyRepository dependencyRepository;
    private final AuditLogService auditLogService;

    public TicketService(TicketRepository ticketRepository,
                         ProjectRepository projectRepository,
                         UserRepository userRepository,
                         DependencyRepository dependencyRepository,
                         AuditLogService auditLogService) {
        this.ticketRepository = ticketRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.dependencyRepository = dependencyRepository;
        this.auditLogService = auditLogService;
    }

    public TicketResponse createTicket(CreateTicketRequest request, String authenticatedUsername) {
        User actor = loadUser(authenticatedUsername);
        Project project = loadProject(request.getProjectId());

        User assignee;
        boolean autoAssigned = false;
        if (request.getAssigneeId() != null) {
            assignee = userRepository.findById(request.getAssigneeId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Assignee not found with id: " + request.getAssigneeId()));
        } else {
            assignee = autoAssign(project);
            autoAssigned = assignee != null;
        }

        Ticket ticket = Ticket.builder()
                .title(request.getTitle())
                .description(request.getDescription())
                .status(request.getStatus())
                .priority(request.getPriority())
                .type(request.getType())
                .project(project)
                .assignee(assignee)
                .dueDate(request.getDueDate())
                .build();

        ticket = ticketRepository.save(ticket);
        auditLogService.log(AuditAction.CREATE, "TICKET", ticket.getId(), actor, ActorType.USER);
        if (autoAssigned) {
            // System-initiated: no human actor, separate audit entry to record assignment
            auditLogService.log(AuditAction.AUTO_ASSIGN, "TICKET", ticket.getId(), null, ActorType.SYSTEM);
        }
        return toResponse(ticket);
    }

    @Transactional(readOnly = true)
    public TicketResponse getTicket(Long id) {
        return toResponse(loadTicket(id));
    }

    @Transactional(readOnly = true)
    public List<TicketResponse> getAllTickets(Long projectId) {
        return ticketRepository.findByProjectIdAndDeletedFalse(projectId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public void updateTicket(Long id, UpdateTicketRequest request, String authenticatedUsername) {
        User actor = loadUser(authenticatedUsername);
        Ticket ticket = loadTicket(id);

        // DONE is a terminal state — no further updates allowed
        if (ticket.getStatus() == TicketStatus.DONE) {
            throw new BusinessRuleException("Cannot update a ticket that is already DONE");
        }

        if (request.getTitle() != null) ticket.setTitle(request.getTitle());
        if (request.getDescription() != null) ticket.setDescription(request.getDescription());
        if (request.getPriority() != null) {
            ticket.setPriority(request.getPriority());
            // Reset so the scheduler re-evaluates from the new priority on the next cycle
            ticket.setOverdue(false);
        }
        if (request.getDueDate() != null) ticket.setDueDate(request.getDueDate());

        if (request.getAssigneeId() != null) {
            User assignee = userRepository.findById(request.getAssigneeId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Assignee not found with id: " + request.getAssigneeId()));
            ticket.setAssignee(assignee);
        }

        if (request.getStatus() != null && request.getStatus() != ticket.getStatus()) {
            // Ordinal enforces the forward-only lifecycle: TODO(0) → IN_PROGRESS(1) → IN_REVIEW(2) → DONE(3)
            if (request.getStatus().ordinal() < ticket.getStatus().ordinal()) {
                throw new InvalidStatusTransitionException(ticket.getStatus(), request.getStatus());
            }
            if (request.getStatus() == TicketStatus.DONE &&
                    dependencyRepository.existsByBlockedTicket_IdAndBlockerTicket_StatusNot(id, TicketStatus.DONE)) {
                throw new BusinessRuleException("Ticket has unresolved blockers");
            }
            ticket.setStatus(request.getStatus());
        }

        ticketRepository.save(ticket);
        auditLogService.log(AuditAction.UPDATE, "TICKET", id, actor, ActorType.USER);
    }

    public void deleteTicket(Long id, String authenticatedUsername) {
        User actor = loadUser(authenticatedUsername);
        Ticket ticket = loadTicket(id);

        ticket.setDeleted(true);
        ticketRepository.save(ticket);
        auditLogService.log(AuditAction.DELETE, "TICKET", id, actor, ActorType.USER);
    }

    @Transactional(readOnly = true)
    public List<TicketResponse> getDeletedTickets(Long projectId, String authenticatedUsername) {
        assertAdmin(loadUser(authenticatedUsername));
        return ticketRepository.findByProjectIdAndDeletedTrue(projectId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public void restoreTicket(Long id, String authenticatedUsername) {
        User actor = loadUser(authenticatedUsername);
        assertAdmin(actor);

        // Use findById directly — loadTicket filters out deleted records,
        // but restore only makes sense on a deleted ticket
        Ticket ticket = ticketRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + id));

        ticket.setDeleted(false);
        ticketRepository.save(ticket);
        auditLogService.log(AuditAction.RESTORE, "TICKET", id, actor, ActorType.USER);
    }

    public byte[] exportTickets(Long projectId, String authenticatedUsername) {
        User actor = loadUser(authenticatedUsername);
        loadProject(projectId);

        List<Ticket> tickets = ticketRepository.findByProjectIdAndDeletedFalse(projectId);
        StringWriter sw = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(sw, CSVFormat.DEFAULT.builder()
                .setHeader("id", "title", "description", "status", "priority", "type", "assigneeId")
                .build())) {
            for (Ticket t : tickets) {
                printer.printRecord(
                        t.getId(),
                        t.getTitle(),
                        t.getDescription() != null ? t.getDescription() : "",
                        t.getStatus(),
                        t.getPriority(),
                        t.getType(),
                        t.getAssignee() != null ? t.getAssignee().getId() : "");
            }
        } catch (IOException e) {
            throw new BusinessRuleException("Failed to generate CSV export");
        }

        auditLogService.log(AuditAction.EXPORT, "PROJECT", projectId, actor, ActorType.USER);
        return sw.toString().getBytes(StandardCharsets.UTF_8);
    }

    public ImportResultResponse importTickets(Long projectId, MultipartFile file,
                                              String authenticatedUsername) {
        User actor = loadUser(authenticatedUsername);
        Project project = loadProject(projectId);

        int created = 0;
        int failed = 0;
        List<String> errors = new ArrayList<>();

        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreSurroundingSpaces(true)
                .build();

        try (Reader reader = new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8);
             CSVParser parser = format.parse(reader)) {

            int rowNum = 1; // 1 = header row; data rows start at 2
            for (CSVRecord record : parser) {
                rowNum++;
                try {
                    String title = record.get("title");
                    if (title == null || title.isBlank()) {
                        throw new IllegalArgumentException("title is empty");
                    }

                    TicketStatus status = parseEnum(TicketStatus.class, record.get("status"), "status");
                    TicketPriority priority = parseEnum(TicketPriority.class, record.get("priority"), "priority");
                    TicketType type = parseEnum(TicketType.class, record.get("type"), "type");

                    String description = record.isMapped("description") ? record.get("description") : null;

                    User assignee = null;
                    if (record.isMapped("assigneeId")) {
                        String assigneeIdStr = record.get("assigneeId");
                        if (assigneeIdStr != null && !assigneeIdStr.isBlank()) {
                            try {
                                assignee = userRepository.findById(Long.parseLong(assigneeIdStr.trim()))
                                        .orElse(null);
                            } catch (NumberFormatException ignored) {
                                // fall through to auto-assign
                            }
                        }
                    }
                    if (assignee == null) {
                        assignee = autoAssign(project);
                    }

                    Ticket ticket = ticketRepository.save(Ticket.builder()
                            .title(title)
                            .description(description)
                            .status(status)
                            .priority(priority)
                            .type(type)
                            .project(project)
                            .assignee(assignee)
                            .build());

                    auditLogService.log(AuditAction.IMPORT, "TICKET", ticket.getId(), actor, ActorType.USER);
                    created++;
                } catch (IllegalArgumentException e) {
                    errors.add("Row " + rowNum + ": " + e.getMessage());
                    failed++;
                }
            }
        } catch (IOException e) {
            throw new BusinessRuleException("Failed to read CSV file");
        }

        return new ImportResultResponse(created, failed, errors);
    }

    // --- helpers ---

    private void assertAdmin(User user) {
        if (user.getRole() != UserRole.ADMIN) {
            throw new BusinessRuleException("Only ADMIN users can perform this action");
        }
    }

    private User loadUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }

    private Project loadProject(Long id) {
        return projectRepository.findById(id)
                .filter(p -> !p.isDeleted())
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + id));
    }

    private <E extends Enum<E>> E parseEnum(Class<E> enumClass, String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is empty");
        }
        try {
            return Enum.valueOf(enumClass, value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("invalid " + fieldName + " '" + value.trim() + "'");
        }
    }

    private Ticket loadTicket(Long id) {
        return ticketRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + id));
    }

    // Finds the DEVELOPER with the fewest non-DONE, non-deleted tickets in this project.
    // Tie-break: lowest id (oldest registrant). Returns null if no developers exist.
    private User autoAssign(Project project) {
        List<User> developers = userRepository.findByRole(UserRole.DEVELOPER);
        if (developers.isEmpty()) return null;

        Comparator<User> byWorkload = Comparator.comparingLong((User dev) ->
                ticketRepository.countByAssigneeIdAndProjectIdAndStatusNotAndDeletedFalse(
                        dev.getId(), project.getId(), TicketStatus.DONE));

        return developers.stream()
                .min(byWorkload.thenComparingLong(User::getId))
                .orElse(null);
    }

    private TicketResponse toResponse(Ticket ticket) {
        boolean overdue = ticket.getDueDate() != null
                && ticket.getDueDate().isBefore(Instant.now())
                && ticket.getStatus() != TicketStatus.DONE;

        return TicketResponse.builder()
                .id(ticket.getId())
                .title(ticket.getTitle())
                .description(ticket.getDescription())
                .status(ticket.getStatus())
                .priority(ticket.getPriority())
                .type(ticket.getType())
                .projectId(ticket.getProject().getId())
                .assigneeId(ticket.getAssignee() != null ? ticket.getAssignee().getId() : null)
                .dueDate(ticket.getDueDate())
                .isOverdue(overdue)
                .build();
    }
}
