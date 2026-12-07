package com.taskmatch.project;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.config.OwnershipSecurityHelper;
import com.taskmatch.project.dto.ProjectMembershipCreateRequest;
import com.taskmatch.project.dto.ProjectMembershipResponse;
import com.taskmatch.project.dto.ProjectMembershipUpdateRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/projects/{projectId}/members")
public class ProjectMembershipController {

    private final ProjectMembershipService projectMembershipService;
    private final OwnershipSecurityHelper securityHelper;

    @Autowired
    public ProjectMembershipController(
            ProjectMembershipService projectMembershipService,
            OwnershipSecurityHelper securityHelper
    ) {
        this.projectMembershipService = Objects.requireNonNull(projectMembershipService, "projectMembershipService must not be null");
        this.securityHelper = Objects.requireNonNull(securityHelper, "securityHelper must not be null");
    }

    @PostMapping
    public ResponseEntity<ProjectMembershipResponse> addMember(
            @PathVariable Long projectId,
            @Valid @RequestBody ProjectMembershipCreateRequest request,
            Authentication authentication
    ) {
        securityHelper.requireProjectManageAccess(projectId, authentication);
        ProjectMembershipResponse response = projectMembershipService.addMember(projectId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<ProjectMembershipResponse>> getProjectMembers(
            @PathVariable Long projectId,
            Authentication authentication
    ) {
        securityHelper.requireProjectReadAccess(projectId, authentication);
        List<ProjectMembershipResponse> members = projectMembershipService.getProjectMembers(projectId);
        return ResponseEntity.ok(members);
    }

    @GetMapping("/{membershipId}")
    public ResponseEntity<ProjectMembershipResponse> getMembershipById(
            @PathVariable Long projectId,
            @PathVariable Long membershipId,
            Authentication authentication
    ) {
        securityHelper.requireProjectReadAccess(projectId, authentication);
        ProjectMembershipResponse response = projectMembershipService.getMembershipById(membershipId);
        if (!response.getProjectId().equals(projectId)) {
            throw new ResourceNotFoundException("Project membership not found with id: " + membershipId + " for project id: " + projectId);
        }
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{membershipId}")
    public ResponseEntity<ProjectMembershipResponse> updateMemberRole(
            @PathVariable Long projectId,
            @PathVariable Long membershipId,
            @Valid @RequestBody ProjectMembershipUpdateRequest request,
            Authentication authentication
    ) {
        securityHelper.requireProjectManageAccess(projectId, authentication);
        ProjectMembershipResponse response = projectMembershipService.updateMemberRole(projectId, membershipId, request);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{membershipId}")
    public ResponseEntity<Void> removeMember(
            @PathVariable Long projectId,
            @PathVariable Long membershipId,
            Authentication authentication
    ) {
        securityHelper.requireProjectManageAccess(projectId, authentication);
        projectMembershipService.removeMember(projectId, membershipId);
        return ResponseEntity.noContent().build();
    }
}
