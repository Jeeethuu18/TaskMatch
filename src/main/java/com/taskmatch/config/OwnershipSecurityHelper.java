package com.taskmatch.config;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Shared object-level and role-scoped authorization helper across domain controllers.
 * Ensures fail-closed verification under spring.jpa.open-in-view=false by resolving lazy
 * associations inside read-only transactions.
 */
@Component
public class OwnershipSecurityHelper {

    private final UserRepository userRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMembershipRepository projectMembershipRepository;
    private final TaskRepository taskRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;

    public OwnershipSecurityHelper(
            UserRepository userRepository,
            ProjectRepository projectRepository,
            ProjectMembershipRepository projectMembershipRepository,
            TaskRepository taskRepository,
            TaskAssignmentRepository taskAssignmentRepository
    ) {
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.projectRepository = Objects.requireNonNull(projectRepository, "projectRepository must not be null");
        this.projectMembershipRepository = Objects.requireNonNull(projectMembershipRepository, "projectMembershipRepository must not be null");
        this.taskRepository = Objects.requireNonNull(taskRepository, "taskRepository must not be null");
        this.taskAssignmentRepository = Objects.requireNonNull(taskAssignmentRepository, "taskAssignmentRepository must not be null");
    }

    /**
     * Resolves the active authenticated User entity from Spring Security's Authentication.
     */
    @Transactional(readOnly = true)
    public User requireAuthenticatedUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Authentication is required");
        }
        User resolved;
        Object principal = authentication.getPrincipal();
        if (principal instanceof User user) {
            resolved = user;
        } else {
            String email;
            if (principal instanceof UserDetails userDetails) {
                email = userDetails.getUsername();
            } else if (principal instanceof String emailStr) {
                email = emailStr;
            } else {
                email = authentication.getName();
            }
            if (email == null || email.isBlank() || "anonymousUser".equals(email)) {
                throw new AccessDeniedException("Authenticated user could not be determined");
            }
            resolved = userRepository.findByEmail(email)
                    .orElseThrow(() -> new AccessDeniedException("Authenticated user not found: " + email));
        }
        if (!resolved.isEnabled()) {
            throw new AccessDeniedException("Account is disabled");
        }
        return resolved;
    }

    /**
     * Ensures a MANAGER cannot create a project designated to a different manager.
     */
    @Transactional(readOnly = true)
    public void requireProjectCreationAccess(Long targetManagerId, Authentication authentication) {
        User user = requireAuthenticatedUser(authentication);
        if (user.getRole() == Role.ADMIN) {
            return;
        }
        if (user.getRole() == Role.MANAGER) {
            if (targetManagerId != null && !targetManagerId.equals(user.getId())) {
                throw new AccessDeniedException("Managers can only create projects assigned to themselves");
            }
            return;
        }
        throw new AccessDeniedException("Access denied: insufficient permissions to create projects");
    }

    /**
     * Verifies ADMIN global access or owning MANAGER access for a project.
     */
    @Transactional(readOnly = true)
    public Project requireProjectManageAccess(Long projectId, Authentication authentication) {
        if (projectId == null) {
            throw new IllegalArgumentException("Project ID must not be null");
        }
        User user = requireAuthenticatedUser(authentication);
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with ID: " + projectId));

        if (user.getRole() == Role.ADMIN) {
            return project;
        }
        if (user.getRole() == Role.MANAGER) {
            if (project.getManager() != null && project.getManager().getId().equals(user.getId())) {
                return project;
            }
            throw new AccessDeniedException("You are not authorized to manage this project");
        }
        throw new AccessDeniedException("Access denied: insufficient permissions to manage this project");
    }

    /**
     * Verifies project read visibility: ADMIN (global), MANAGER (project owner),
     * or EMPLOYEE (enrolled project member). Rejects CANDIDATE, HR, non-members, and other managers.
     */
    @Transactional(readOnly = true)
    public Project requireProjectReadAccess(Long projectId, Authentication authentication) {
        if (projectId == null) {
            throw new IllegalArgumentException("Project ID must not be null");
        }
        User user = requireAuthenticatedUser(authentication);
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with ID: " + projectId));

        if (user.getRole() == Role.ADMIN) {
            return project;
        }
        if (user.getRole() == Role.MANAGER) {
            if (project.getManager() != null && project.getManager().getId().equals(user.getId())) {
                return project;
            }
            throw new AccessDeniedException("You are not authorized to view this project");
        }
        if (user.getRole() == Role.EMPLOYEE) {
            if (projectMembershipRepository.existsByProjectIdAndEmployeeId(projectId, user.getId())) {
                return project;
            }
            throw new AccessDeniedException("You are not enrolled in this project");
        }
        throw new AccessDeniedException("Access denied: insufficient permissions to view this project");
    }

    /**
     * Verifies ADMIN global access or owning MANAGER access for a task.
     * Standalone tasks (project == null) are manageable by ADMIN and MANAGER;
     * project-linked tasks require the MANAGER to own the task's project.
     */
    @Transactional(readOnly = true)
    public Task requireTaskManageAccess(Long taskId, Authentication authentication) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        User user = requireAuthenticatedUser(authentication);
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));

        if (user.getRole() == Role.ADMIN) {
            return task;
        }
        if (user.getRole() == Role.MANAGER) {
            if (isTaskOwnedByOrStandaloneForManager(task, user.getId())) {
                return task;
            }
            throw new AccessDeniedException("You are not authorized to manage tasks in another manager's project");
        }
        throw new AccessDeniedException("Access denied: insufficient permissions to manage this task");
    }

    /**
     * Verifies task read visibility: ADMIN (global), MANAGER (project owner or standalone task),
     * or EMPLOYEE (assigned to the task or member of the task's project).
     */
    @Transactional(readOnly = true)
    public Task requireTaskReadAccess(Long taskId, Authentication authentication) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        User user = requireAuthenticatedUser(authentication);
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));

        if (user.getRole() == Role.ADMIN) {
            return task;
        }
        if (user.getRole() == Role.MANAGER) {
            if (isTaskOwnedByOrStandaloneForManager(task, user.getId())) {
                return task;
            }
            throw new AccessDeniedException("You are not authorized to view tasks in another manager's project");
        }
        if (user.getRole() == Role.EMPLOYEE) {
            if (taskAssignmentRepository.existsByTaskIdAndEmployeeId(taskId, user.getId())) {
                return task;
            }
            if (task.getProject() != null
                    && projectMembershipRepository.existsByProjectIdAndEmployeeId(task.getProject().getId(), user.getId())) {
                return task;
            }
            throw new AccessDeniedException("You are not authorized to view this task");
        }
        throw new AccessDeniedException("Access denied: insufficient permissions to view this task");
    }

    /**
     * Verifies read visibility for a specific task assignment record.
     */
    @Transactional(readOnly = true)
    public void requireTaskAssignmentReadAccess(Long assignmentId, Authentication authentication) {
        if (assignmentId == null) {
            throw new IllegalArgumentException("Assignment ID must not be null");
        }
        User user = requireAuthenticatedUser(authentication);
        TaskAssignment assignment = taskAssignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Task assignment not found with ID: " + assignmentId));

        if (user.getRole() == Role.ADMIN) {
            return;
        }
        if (user.getRole() == Role.MANAGER) {
            if (isTaskOwnedByOrStandaloneForManager(assignment.getTask(), user.getId())) {
                return;
            }
            throw new AccessDeniedException("You are not authorized to view assignments for another manager's project");
        }
        if (user.getRole() == Role.EMPLOYEE) {
            Long taskId = assignment.getTask().getId();
            if (assignment.getEmployee().getId().equals(user.getId())
                    || taskAssignmentRepository.existsByTaskIdAndEmployeeId(taskId, user.getId())
                    || (assignment.getTask().getProject() != null
                        && projectMembershipRepository.existsByProjectIdAndEmployeeId(
                            assignment.getTask().getProject().getId(), user.getId()))) {
                return;
            }
            throw new AccessDeniedException("You are not authorized to view this task assignment");
        }
        throw new AccessDeniedException("Access denied: insufficient permissions to view task assignments");
    }

    /**
     * Verifies read visibility for employee assignment listings.
     */
    @Transactional(readOnly = true)
    public User requireEmployeeAssignmentsReadAccess(Long employeeId, Authentication authentication) {
        if (employeeId == null) {
            throw new IllegalArgumentException("Employee ID must not be null");
        }
        User user = requireAuthenticatedUser(authentication);
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.MANAGER) {
            return user;
        }
        if (user.getRole() == Role.EMPLOYEE && user.getId().equals(employeeId)) {
            return user;
        }
        throw new AccessDeniedException("You are not authorized to view another employee's task assignments");
    }

    /**
     * Resolves the subset of task IDs from the given collection that are accessible to the given manager
     * (either owned project tasks or standalone tasks). Executed inside a single read-only transaction
     * so lazy project/manager proxies never fail under open-in-view=false.
     */
    @Transactional(readOnly = true)
    public Set<Long> resolveAccessibleTaskIdsForManager(Collection<Long> candidateTaskIds, Long managerId) {
        if (candidateTaskIds == null || candidateTaskIds.isEmpty() || managerId == null) {
            return Set.of();
        }
        Set<Long> accessibleIds = new HashSet<>();
        for (Task task : taskRepository.findAllById(candidateTaskIds)) {
            if (isTaskOwnedByOrStandaloneForManager(task, managerId)) {
                accessibleIds.add(task.getId());
            }
        }
        return accessibleIds;
    }

    private boolean isTaskOwnedByOrStandaloneForManager(Task task, Long managerId) {
        Project project = task.getProject();
        if (project == null) {
            return true;
        }
        return project.getManager() != null && project.getManager().getId().equals(managerId);
    }
}
