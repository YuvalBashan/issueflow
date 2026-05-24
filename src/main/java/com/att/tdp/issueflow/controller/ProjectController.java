package com.att.tdp.issueflow.controller;

import com.att.tdp.issueflow.dto.request.CreateProjectRequest;
import com.att.tdp.issueflow.dto.request.UpdateProjectRequest;
import com.att.tdp.issueflow.dto.response.ProjectResponse;
import com.att.tdp.issueflow.dto.response.WorkloadResponse;
import com.att.tdp.issueflow.service.ProjectService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/projects")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    // Returns 200 OK (not 201 Created) — per README spec.
    @PostMapping
    public ResponseEntity<ProjectResponse> createProject(@Valid @RequestBody CreateProjectRequest request) {
        return ResponseEntity.ok(projectService.createProject(request, currentUsername()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProjectResponse> getProject(@PathVariable Long id) {
        return ResponseEntity.ok(projectService.getProject(id));
    }

    @GetMapping
    public ResponseEntity<List<ProjectResponse>> getAllProjects() {
        return ResponseEntity.ok(projectService.getAllProjects());
    }

    // /deleted must be declared before /{id} — otherwise Spring MVC would try to
    // resolve "deleted" as a Long path variable and fail with a type mismatch error.
    @GetMapping("/deleted")
    public ResponseEntity<List<ProjectResponse>> getDeletedProjects() {
        return ResponseEntity.ok(projectService.getDeletedProjects(currentUsername()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Void> updateProject(@PathVariable Long id,
                                              @Valid @RequestBody UpdateProjectRequest request) {
        projectService.updateProject(id, request, currentUsername());
        return ResponseEntity.ok().build();
    }

    // Returns 200 OK with empty body — per README spec (no 204 No Content).
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProject(@PathVariable Long id) {
        projectService.deleteProject(id, currentUsername());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}/workload")
    public ResponseEntity<List<WorkloadResponse>> getWorkload(@PathVariable Long id) {
        return ResponseEntity.ok(projectService.getWorkload(id));
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<Void> restoreProject(@PathVariable Long id) {
        projectService.restoreProject(id, currentUsername());
        return ResponseEntity.ok().build();
    }

    // Extracted into a helper so every handler is one line and the SecurityContext
    // boilerplate lives in exactly one place in this class.
    private String currentUsername() {
        return ((UserDetails) SecurityContextHolder.getContext()
                .getAuthentication().getPrincipal()).getUsername();
    }
}
