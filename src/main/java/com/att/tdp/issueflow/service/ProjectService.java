package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.dto.request.CreateProjectRequest;
import com.att.tdp.issueflow.dto.request.UpdateProjectRequest;
import com.att.tdp.issueflow.dto.response.ProjectResponse;
import com.att.tdp.issueflow.dto.response.WorkloadResponse;
import com.att.tdp.issueflow.entity.AuditLog;
import com.att.tdp.issueflow.entity.Project;
import com.att.tdp.issueflow.entity.User;
import com.att.tdp.issueflow.entity.enums.ActorType;
import com.att.tdp.issueflow.entity.enums.AuditAction;
import com.att.tdp.issueflow.entity.enums.TicketStatus;
import com.att.tdp.issueflow.entity.enums.UserRole;
import com.att.tdp.issueflow.exception.BusinessRuleException;
import com.att.tdp.issueflow.exception.ResourceNotFoundException;
import com.att.tdp.issueflow.repository.AuditLogRepository;
import com.att.tdp.issueflow.repository.ProjectRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final TicketRepository ticketRepository;
    private final AuditLogRepository auditLogRepository;

    public ProjectService(ProjectRepository projectRepository,
                          UserRepository userRepository,
                          TicketRepository ticketRepository,
                          AuditLogRepository auditLogRepository) {
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.ticketRepository = ticketRepository;
        this.auditLogRepository = auditLogRepository;
    }

    public ProjectResponse createProject(CreateProjectRequest request, String authenticatedUsername) {
        User actor = loadAuthenticatedUser(authenticatedUsername);

        // The owner is specified by the caller — may differ from the authenticated user
        User owner = userRepository.findById(request.getOwnerId())
                .orElseThrow(() -> new ResourceNotFoundException("Owner not found with id: " + request.getOwnerId()));

        Project project = Project.builder()
                .name(request.getName())
                .description(request.getDescription())
                .owner(owner)
                .build();

        project = projectRepository.save(project);
        audit(AuditAction.CREATE, project.getId(), actor);
        return toResponse(project);
    }

    @Transactional(readOnly = true)
    public ProjectResponse getProject(Long id) {
        return toResponse(loadProject(id));
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> getAllProjects() {
        return projectRepository.findByDeletedFalse()
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    // readOnly = true because even though we check the role, we write nothing here
    @Transactional(readOnly = true)
    public List<ProjectResponse> getDeletedProjects(String authenticatedUsername) {
        assertAdmin(loadAuthenticatedUser(authenticatedUsername));
        return projectRepository.findByDeletedTrue()
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public void updateProject(Long id, UpdateProjectRequest request, String authenticatedUsername) {
        User actor = loadAuthenticatedUser(authenticatedUsername);
        Project project = loadProject(id);

        // Partial update — only apply fields the caller actually sent (non-null)
        if (request.getName() != null) {
            project.setName(request.getName());
        }
        if (request.getDescription() != null) {
            project.setDescription(request.getDescription());
        }

        projectRepository.save(project);
        audit(AuditAction.UPDATE, id, actor);
    }

    public void deleteProject(Long id, String authenticatedUsername) {
        User actor = loadAuthenticatedUser(authenticatedUsername);
        Project project = loadProject(id);

        project.setDeleted(true);
        projectRepository.save(project);
        audit(AuditAction.DELETE, id, actor);
    }

    public void restoreProject(Long id, String authenticatedUsername) {
        User actor = loadAuthenticatedUser(authenticatedUsername);
        assertAdmin(actor);

        // Use findById directly — loadProject filters out deleted records,
        // but restore only makes sense on a deleted project
        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + id));

        project.setDeleted(false);
        projectRepository.save(project);
        audit(AuditAction.RESTORE, id, actor);
    }

    @Transactional(readOnly = true)
    public List<WorkloadResponse> getWorkload(Long projectId) {
        loadProject(projectId);

        return userRepository.findByRole(UserRole.DEVELOPER)
                .stream()
                .map(dev -> WorkloadResponse.builder()
                        .userId(dev.getId())
                        .username(dev.getUsername())
                        .openTicketCount(ticketRepository
                                .countByAssigneeIdAndProjectIdAndStatusNotAndDeletedFalse(
                                        dev.getId(), projectId, TicketStatus.DONE))
                        .build())
                .sorted(Comparator.comparingLong(WorkloadResponse::getOpenTicketCount))
                .collect(Collectors.toList());
    }

    // --- helpers ---

    // We resolve username → User entity in the service, not in the controller,
    // so every method has a real User for audit logs and role checks.
    private User loadAuthenticatedUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found: " + username));
    }

    // Manual role check per the spec — @PreAuthorize is intentionally avoided so
    // the rule is visible in the service layer, not hidden in an annotation.
    private void assertAdmin(User user) {
        if (user.getRole() != UserRole.ADMIN) {
            throw new BusinessRuleException("Only ADMIN users can perform this action");
        }
    }

    private void audit(AuditAction action, Long entityId, User actor) {
        auditLogRepository.save(AuditLog.builder()
                .action(action)
                .entityType("PROJECT")
                .entityId(entityId)
                .performedBy(actor)
                .actor(ActorType.USER)
                .build());
    }

    // Filters out soft-deleted projects for all normal operations.
    // restoreProject intentionally bypasses this by calling findById directly.
    private Project loadProject(Long id) {
        return projectRepository.findById(id)
                .filter(p -> !p.isDeleted())
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + id));
    }

    private ProjectResponse toResponse(Project project) {
        return ProjectResponse.builder()
                .id(project.getId())
                .name(project.getName())
                .description(project.getDescription())
                .ownerId(project.getOwner().getId())
                .build();
    }
}
