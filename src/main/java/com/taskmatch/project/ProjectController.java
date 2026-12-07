package com.taskmatch.project;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.config.OwnershipSecurityHelper;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.dto.ManagerDashboardSummaryResponse;
import com.taskmatch.project.dto.ProjectCreateRequest;
import com.taskmatch.project.dto.ProjectMembershipResponse;
import com.taskmatch.project.dto.ProjectOperationalViewResponse;
import com.taskmatch.project.dto.ProjectResponse;
import com.taskmatch.project.dto.ProjectStatusUpdateRequest;
import com.taskmatch.project.dto.ProjectUpdateRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;
    private final ProjectMembershipService projectMembershipService;
    private final OwnershipSecurityHelper securityHelper;

    @Autowired
    public ProjectController(ProjectService projectService,
                             ProjectMembershipService projectMembershipService,
                             OwnershipSecurityHelper securityHelper) {
        this.projectService = Objects.requireNonNull(projectService, "projectService must not be null");
        this.projectMembershipService = Objects.requireNonNull(projectMembershipService, "projectMembershipService must not be null");
        this.securityHelper = Objects.requireNonNull(securityHelper, "securityHelper must not be null");
    }

    @PostMapping
    public ResponseEntity<ProjectResponse> createProject(
            @Valid @RequestBody ProjectCreateRequest request,
            Authentication authentication
    ) {
        securityHelper.requireProjectCreationAccess(request.getManagerId(), authentication);
        ProjectResponse response = projectService.createProject(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<ProjectResponse>> getProjects(
            @RequestParam(required = false) Long managerId,
            @RequestParam(required = false) ProjectStatus status,
            Authentication authentication
    ) {
        User user = securityHelper.requireAuthenticatedUser(authentication);
        List<ProjectResponse> projects;

        if (user.getRole() == Role.ADMIN) {
            if (managerId != null && status != null) {
                projects = projectService.getProjectsByManagerAndStatus(managerId, status);
            } else if (managerId != null) {
                projects = projectService.getProjectsByManager(managerId);
            } else if (status != null) {
                projects = projectService.getProjectsByStatus(status);
            } else {
                projects = projectService.getAllProjects();
            }
        } else if (user.getRole() == Role.MANAGER) {
            if (managerId != null && !managerId.equals(user.getId())) {
                throw new AccessDeniedException("Access denied: you cannot view projects managed by another manager");
            }
            Long scopedManagerId = user.getId();
            if (status != null) {
                projects = projectService.getProjectsByManagerAndStatus(scopedManagerId, status);
            } else {
                projects = projectService.getProjectsByManager(scopedManagerId);
            }
        } else {
            throw new AccessDeniedException("Access denied: only MANAGER or ADMIN can access projects directory");
        }

        return ResponseEntity.ok(projects);
    }

    public ResponseEntity<List<ProjectResponse>> getProjects(
            Long managerId,
            ProjectStatus status
    ) {
        List<ProjectResponse> projects;
        if (managerId != null && status != null) {
            projects = projectService.getProjectsByManagerAndStatus(managerId, status);
        } else if (managerId != null) {
            projects = projectService.getProjectsByManager(managerId);
        } else if (status != null) {
            projects = projectService.getProjectsByStatus(status);
        } else {
            projects = projectService.getAllProjects();
        }
        return ResponseEntity.ok(projects);
    }

    @GetMapping("/my")
    public ResponseEntity<List<ProjectMembershipResponse>> getMyProjects(Authentication authentication) {
        User user = securityHelper.requireAuthenticatedUser(authentication);
        List<ProjectMembershipResponse> projects = projectMembershipService.getEmployeeProjects(user.getId());
        return ResponseEntity.ok(projects);
    }

    @GetMapping("/managed/summary")
    public ResponseEntity<ManagerDashboardSummaryResponse> getManagedSummary(Authentication authentication) {
        User user = securityHelper.requireAuthenticatedUser(authentication);
        ManagerDashboardSummaryResponse summary = projectService.getManagerDashboardSummary(user.getId());
        return ResponseEntity.ok(summary);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProjectResponse> getProjectById(
            @PathVariable Long id,
            Authentication authentication
    ) {
        securityHelper.requireProjectReadAccess(id, authentication);
        ProjectResponse response = projectService.getProjectById(id);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}/overview")
    public ResponseEntity<ProjectOperationalViewResponse> getProjectOverview(
            @PathVariable Long id,
            Authentication authentication
    ) {
        securityHelper.requireProjectManageAccess(id, authentication);
        ProjectOperationalViewResponse overview = projectService.getProjectOverview(id);
        return ResponseEntity.ok(overview);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProjectResponse> updateProject(
            @PathVariable Long id,
            @Valid @RequestBody ProjectUpdateRequest request,
            Authentication authentication
    ) {
        securityHelper.requireProjectManageAccess(id, authentication);
        ProjectResponse response = projectService.updateProject(id, request);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<ProjectResponse> updateProjectStatus(
            @PathVariable Long id,
            @Valid @RequestBody ProjectStatusUpdateRequest request,
            Authentication authentication
    ) {
        securityHelper.requireProjectManageAccess(id, authentication);
        ProjectResponse response = projectService.updateProjectStatus(id, request);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProject(
            @PathVariable Long id,
            Authentication authentication
    ) {
        securityHelper.requireProjectManageAccess(id, authentication);
        projectService.deleteProject(id);
        return ResponseEntity.noContent().build();
    }
}
