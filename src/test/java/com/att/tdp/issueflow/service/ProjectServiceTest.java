package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.dto.request.CreateProjectRequest;
import com.att.tdp.issueflow.dto.request.UpdateProjectRequest;
import com.att.tdp.issueflow.dto.response.ProjectResponse;
import com.att.tdp.issueflow.entity.Project;
import com.att.tdp.issueflow.entity.User;
import com.att.tdp.issueflow.entity.enums.AuditAction;
import com.att.tdp.issueflow.entity.enums.UserRole;
import com.att.tdp.issueflow.exception.BusinessRuleException;
import com.att.tdp.issueflow.exception.ResourceNotFoundException;
import com.att.tdp.issueflow.repository.AuditLogRepository;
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
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    @Mock private ProjectRepository projectRepository;
    @Mock private UserRepository userRepository;
    @Mock private TicketRepository ticketRepository;
    @Mock private AuditLogRepository auditLogRepository;

    @InjectMocks private ProjectService projectService;

    private User admin;
    private User developer;
    private Project project;

    @BeforeEach
    void setUp() {
        admin = User.builder().username("admin").role(UserRole.ADMIN).build();
        admin.setId(1L);

        developer = User.builder().username("dev").role(UserRole.DEVELOPER).build();
        developer.setId(2L);

        project = Project.builder().name("TestProject").description("desc").owner(admin).build();
        project.setId(10L);
    }

    @Test
    void createProject_shouldSaveAndReturnResponse() {
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(projectRepository.save(any())).thenAnswer(inv -> {
            Project p = inv.getArgument(0);
            p.setId(10L);
            return p;
        });

        ProjectResponse res = projectService.createProject(new CreateProjectRequest("MyProject", "desc", 1L), "admin");

        assertThat(res.getId()).isEqualTo(10L);
        assertThat(res.getName()).isEqualTo("MyProject");
        assertThat(res.getOwnerId()).isEqualTo(1L);
        verify(auditLogRepository).save(argThat(log -> log.getAction() == AuditAction.CREATE));
    }

    @Test
    void updateProject_shouldApplyNonNullFieldsOnly() {
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project));
        when(projectRepository.save(any())).thenReturn(project);

        // Only name is set — description should be unchanged
        projectService.updateProject(10L, new UpdateProjectRequest("NewName", null), "admin");

        assertThat(project.getName()).isEqualTo("NewName");
        assertThat(project.getDescription()).isEqualTo("desc");
        verify(auditLogRepository).save(argThat(log -> log.getAction() == AuditAction.UPDATE));
    }

    @Test
    void deleteProject_shouldSetDeletedTrue() {
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project));
        when(projectRepository.save(any())).thenReturn(project);

        projectService.deleteProject(10L, "admin");

        assertThat(project.isDeleted()).isTrue();
        verify(auditLogRepository).save(argThat(log -> log.getAction() == AuditAction.DELETE));
    }

    @Test
    void restoreProject_adminOnly_shouldClearDeletedFlag() {
        project.setDeleted(true);

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(projectRepository.findById(10L)).thenReturn(Optional.of(project));
        when(projectRepository.save(any())).thenReturn(project);

        projectService.restoreProject(10L, "admin");

        assertThat(project.isDeleted()).isFalse();
        verify(auditLogRepository).save(argThat(log -> log.getAction() == AuditAction.RESTORE));
    }

    @Test
    void restoreProject_nonAdmin_throws() {
        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(developer));

        assertThatThrownBy(() -> projectService.restoreProject(10L, "dev"))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void getDeletedProjects_nonAdmin_throws() {
        when(userRepository.findByUsername("dev")).thenReturn(Optional.of(developer));

        assertThatThrownBy(() -> projectService.getDeletedProjects("dev"))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void getDeletedProjects_admin_returnsDeletedList() {
        project.setDeleted(true);

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(projectRepository.findByDeletedTrue()).thenReturn(List.of(project));

        List<ProjectResponse> result = projectService.getDeletedProjects("admin");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("TestProject");
    }

    @Test
    void createProject_unknownOwner_throwsNotFound() {
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.createProject(new CreateProjectRequest("P", null, 99L), "admin"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
