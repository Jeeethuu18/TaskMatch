package com.taskmatch.project;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.dto.ProjectMembershipCreateRequest;
import com.taskmatch.project.dto.ProjectMembershipResponse;
import com.taskmatch.project.dto.ProjectMembershipUpdateRequest;
import com.taskmatch.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProjectMembershipService {

    private static final Logger log = LoggerFactory.getLogger(ProjectMembershipService.class);

    private final ProjectMembershipRepository projectMembershipRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;

    public ProjectMembershipService(ProjectMembershipRepository projectMembershipRepository,
                                    ProjectRepository projectRepository,
                                    UserRepository userRepository) {
        this.projectMembershipRepository = projectMembershipRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public ProjectMembershipResponse addMember(Long projectId, ProjectMembershipCreateRequest request) {
        if (projectId == null) {
            throw new IllegalArgumentException("Project ID must not be null");
        }
        if (request == null) {
            throw new IllegalArgumentException("Membership request must not be null");
        }
        if (request.getEmployeeId() == null) {
            throw new IllegalArgumentException("Employee ID must not be null");
        }
        if (request.getMembershipRole() == null) {
            throw new IllegalArgumentException("Membership role must not be null");
        }

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));

        if (project.getStatus() == ProjectStatus.COMPLETED || project.getStatus() == ProjectStatus.CANCELLED) {
            throw new IllegalStateException("Cannot add members to a completed or cancelled project");
        }

        User employee = userRepository.findById(request.getEmployeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with id: " + request.getEmployeeId()));

        if (employee.getRole() != Role.EMPLOYEE) {
            throw new IllegalArgumentException("User must have EMPLOYEE role to be added as a project member");
        }

        if (projectMembershipRepository.existsByProjectIdAndEmployeeId(projectId, request.getEmployeeId())) {
            throw new IllegalStateException("Employee is already a member of this project");
        }

        ProjectMembership membership = new ProjectMembership(project, employee, request.getMembershipRole());
        ProjectMembership saved = projectMembershipRepository.save(membership);
        log.info("Added member to project: projectId={}, employeeId={}, role={}", projectId, request.getEmployeeId(), request.getMembershipRole());
        return ProjectMembershipResponse.from(saved);
    }

    @Transactional
    public ProjectMembershipResponse updateMemberRole(Long membershipId, ProjectMembershipUpdateRequest request) {
        return updateMemberRole(null, membershipId, request);
    }

    @Transactional
    public ProjectMembershipResponse updateMemberRole(Long projectId, Long membershipId, ProjectMembershipUpdateRequest request) {
        if (membershipId == null) {
            throw new IllegalArgumentException("Membership ID must not be null");
        }
        if (request == null || request.getMembershipRole() == null) {
            throw new IllegalArgumentException("Membership role must not be null");
        }

        ProjectMembership membership = projectMembershipRepository.findById(membershipId)
                .orElseThrow(() -> new ResourceNotFoundException("Project membership not found with id: " + membershipId));

        if (projectId != null && (membership.getProject() == null || !membership.getProject().getId().equals(projectId))) {
            throw new ResourceNotFoundException("Project membership not found with id: " + membershipId + " for project id: " + projectId);
        }

        Project project = membership.getProject();
        if (project != null && (project.getStatus() == ProjectStatus.COMPLETED || project.getStatus() == ProjectStatus.CANCELLED)) {
            throw new IllegalStateException("Cannot update membership on a completed or cancelled project");
        }

        User employee = membership.getEmployee();
        if (employee != null && employee.getRole() != Role.EMPLOYEE) {
            throw new IllegalArgumentException("User must have EMPLOYEE role");
        }

        membership.setMembershipRole(request.getMembershipRole());
        ProjectMembership updated = projectMembershipRepository.save(membership);
        log.info("Updated project member role: membershipId={}, newRole={}", membershipId, request.getMembershipRole());
        return ProjectMembershipResponse.from(updated);
    }

    @Transactional
    public void removeMember(Long membershipId) {
        removeMember(null, membershipId);
    }

    @Transactional
    public void removeMember(Long projectId, Long membershipId) {
        if (membershipId == null) {
            throw new IllegalArgumentException("Membership ID must not be null");
        }

        ProjectMembership membership = projectMembershipRepository.findById(membershipId)
                .orElseThrow(() -> new ResourceNotFoundException("Project membership not found with id: " + membershipId));

        if (projectId != null && (membership.getProject() == null || !membership.getProject().getId().equals(projectId))) {
            throw new ResourceNotFoundException("Project membership not found with id: " + membershipId + " for project id: " + projectId);
        }

        Project project = membership.getProject();
        if (project != null && (project.getStatus() == ProjectStatus.COMPLETED || project.getStatus() == ProjectStatus.CANCELLED)) {
            throw new IllegalStateException("Cannot remove member from a completed or cancelled project");
        }

        projectMembershipRepository.delete(membership);
        log.info("Removed project member: membershipId={}", membershipId);
    }

    @Transactional(readOnly = true)
    public List<ProjectMembershipResponse> getProjectMembers(Long projectId) {
        if (projectId == null) {
            throw new IllegalArgumentException("Project ID must not be null");
        }
        if (!projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with id: " + projectId);
        }
        return projectMembershipRepository.findByProjectIdWithEmployee(projectId).stream()
                .map(ProjectMembershipResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProjectMembershipResponse> getEmployeeProjects(Long employeeId) {
        if (employeeId == null) {
            throw new IllegalArgumentException("Employee ID must not be null");
        }
        if (!userRepository.existsById(employeeId)) {
            throw new ResourceNotFoundException("Employee not found with id: " + employeeId);
        }
        return projectMembershipRepository.findByEmployeeIdWithProjectAndManager(employeeId).stream()
                .map(ProjectMembershipResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProjectMembershipResponse getMembershipById(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("Membership ID must not be null");
        }
        ProjectMembership membership = projectMembershipRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project membership not found with id: " + id));
        return ProjectMembershipResponse.from(membership);
    }
}
