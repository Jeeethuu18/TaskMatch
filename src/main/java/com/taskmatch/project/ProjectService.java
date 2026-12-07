package com.taskmatch.project;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.dto.ManagerDashboardSummaryResponse;
import com.taskmatch.project.dto.ProjectCreateRequest;
import com.taskmatch.project.dto.ProjectResponse;
import com.taskmatch.project.dto.ProjectStatusUpdateRequest;
import com.taskmatch.project.dto.ProjectUpdateRequest;
import com.taskmatch.project.dto.ProjectOperationalMemberView;
import com.taskmatch.project.dto.ProjectOperationalTaskView;
import com.taskmatch.project.dto.ProjectOperationalViewResponse;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ProjectService {

    private static final Logger log = LoggerFactory.getLogger(ProjectService.class);

    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final ProjectMembershipRepository projectMembershipRepository;
    private final TaskRepository taskRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;

    public ProjectService(ProjectRepository projectRepository,
                          UserRepository userRepository,
                          ProjectMembershipRepository projectMembershipRepository) {
        this(projectRepository, userRepository, projectMembershipRepository, null, null);
    }

    public ProjectService(ProjectRepository projectRepository,
                          UserRepository userRepository,
                          ProjectMembershipRepository projectMembershipRepository,
                          TaskRepository taskRepository) {
        this(projectRepository, userRepository, projectMembershipRepository, taskRepository, null);
    }

    @Autowired
    public ProjectService(ProjectRepository projectRepository,
                          UserRepository userRepository,
                          ProjectMembershipRepository projectMembershipRepository,
                          @Autowired(required = false) TaskRepository taskRepository,
                          @Autowired(required = false) TaskAssignmentRepository taskAssignmentRepository) {
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.projectMembershipRepository = projectMembershipRepository;
        this.taskRepository = taskRepository;
        this.taskAssignmentRepository = taskAssignmentRepository;
    }

    @Transactional
    public ProjectResponse createProject(ProjectCreateRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Project request must not be null");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            throw new IllegalArgumentException("Project name must not be blank");
        }
        if (request.getName().length() > 150) {
            throw new IllegalArgumentException("Project name must not exceed 150 characters");
        }
        if (request.getManagerId() == null) {
            throw new IllegalArgumentException("Manager ID must not be null");
        }

        User manager = userRepository.findById(request.getManagerId())
                .orElseThrow(() -> new ResourceNotFoundException("Manager not found with id: " + request.getManagerId()));

        validateManagerRole(manager);
        validateDateRange(request.getStartDate(), request.getTargetEndDate());

        Project project = new Project(
                request.getName().trim(),
                request.getDescription(),
                manager,
                ProjectStatus.PLANNING,
                request.getStartDate(),
                request.getTargetEndDate()
        );

        Project saved = projectRepository.save(project);
        log.info("Created project: projectId={}, name={}, managerId={}", saved.getId(), saved.getName(), manager.getId());
        return ProjectResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public ProjectResponse getProjectById(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("Project ID must not be null");
        }
        Project project = projectRepository.findByIdWithManager(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + id));
        return ProjectResponse.from(project);
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> getAllProjects() {
        return projectRepository.findAllWithManager().stream()
                .map(ProjectResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> getProjectsByManager(Long managerId) {
        if (managerId == null) {
            throw new IllegalArgumentException("Manager ID must not be null");
        }
        return projectRepository.findByManagerIdWithManager(managerId).stream()
                .map(ProjectResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> getProjectsByStatus(ProjectStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Project status must not be null");
        }
        return projectRepository.findByStatusWithManager(status).stream()
                .map(ProjectResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> getProjectsByManagerAndStatus(Long managerId, ProjectStatus status) {
        if (managerId == null) {
            throw new IllegalArgumentException("Manager ID must not be null");
        }
        if (status == null) {
            return getProjectsByManager(managerId);
        }
        return projectRepository.findByManagerIdAndStatusWithManager(managerId, status).stream()
                .map(ProjectResponse::from)
                .toList();
    }

    @Transactional
    public ProjectResponse updateProject(Long id, ProjectUpdateRequest request) {
        if (id == null) {
            throw new IllegalArgumentException("Project ID must not be null");
        }
        if (request == null) {
            throw new IllegalArgumentException("Project update request must not be null");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            throw new IllegalArgumentException("Project name must not be blank");
        }
        if (request.getName().length() > 150) {
            throw new IllegalArgumentException("Project name must not exceed 150 characters");
        }
        if (request.getManagerId() == null) {
            throw new IllegalArgumentException("Manager ID must not be null");
        }

        Project project = projectRepository.findByIdWithManager(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + id));

        if (project.getStatus() == ProjectStatus.COMPLETED || project.getStatus() == ProjectStatus.CANCELLED) {
            throw new IllegalStateException("Cannot modify a completed or cancelled project");
        }

        User manager = userRepository.findById(request.getManagerId())
                .orElseThrow(() -> new ResourceNotFoundException("Manager not found with id: " + request.getManagerId()));

        validateManagerRole(manager);
        validateDateRange(request.getStartDate(), request.getTargetEndDate());

        project.setName(request.getName().trim());
        project.setDescription(request.getDescription());
        project.setManager(manager);
        project.setStartDate(request.getStartDate());
        project.setTargetEndDate(request.getTargetEndDate());

        Project updated = projectRepository.save(project);
        log.info("Updated project: projectId={}, name={}", updated.getId(), updated.getName());
        return ProjectResponse.from(updated);
    }

    @Transactional
    public ProjectResponse updateProjectStatus(Long id, ProjectStatusUpdateRequest request) {
        if (id == null) {
            throw new IllegalArgumentException("Project ID must not be null");
        }
        if (request == null || request.getStatus() == null) {
            throw new IllegalArgumentException("Project status must not be null");
        }

        Project project = projectRepository.findByIdWithManager(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + id));

        ProjectStatus current = project.getStatus();
        ProjectStatus target = request.getStatus();

        boolean validTransition = switch (current) {
            case PLANNING -> target == ProjectStatus.ACTIVE || target == ProjectStatus.CANCELLED;
            case ACTIVE -> target == ProjectStatus.ON_HOLD || target == ProjectStatus.COMPLETED || target == ProjectStatus.CANCELLED;
            case ON_HOLD -> target == ProjectStatus.ACTIVE || target == ProjectStatus.CANCELLED;
            case COMPLETED, CANCELLED -> false;
        };

        if (!validTransition) {
            throw new IllegalStateException("Invalid status transition from " + current + " to " + target);
        }

        project.setStatus(target);
        Project updated = projectRepository.save(project);
        log.info("Updated project status: projectId={}, status={}", updated.getId(), target);
        return ProjectResponse.from(updated);
    }

    @Transactional
    public void deleteProject(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("Project ID must not be null");
        }

        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + id));

        if (project.getStatus() == ProjectStatus.COMPLETED || project.getStatus() == ProjectStatus.CANCELLED) {
            throw new IllegalStateException("Cannot delete a completed or cancelled project");
        }

        if (taskRepository != null && taskRepository.existsByProjectId(id)) {
            throw new IllegalStateException("Cannot delete project with associated tasks");
        }

        List<ProjectMembership> memberships = projectMembershipRepository.findByProjectId(id);
        if (!memberships.isEmpty()) {
            projectMembershipRepository.deleteAll(memberships);
        }

        projectRepository.delete(project);
    }

    @Transactional(readOnly = true)
    public ProjectOperationalViewResponse getProjectOverview(Long projectId) {
        if (projectId == null) {
            throw new IllegalArgumentException("Project ID must not be null");
        }

        Project project = projectRepository.findByIdWithManager(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with ID: " + projectId));

        List<ProjectMembership> memberships = projectMembershipRepository.findByProjectIdWithEmployee(projectId);
        List<ProjectOperationalMemberView> memberViews = memberships.stream()
                .map(ProjectOperationalMemberView::from)
                .toList();

        List<Task> tasks = taskRepository != null ? taskRepository.findByProjectId(projectId) : List.of();

        Map<Long, List<TaskAssignment>> assignmentsByTaskId = new HashMap<>();
        if (!tasks.isEmpty() && taskAssignmentRepository != null) {
            List<Long> taskIds = tasks.stream().map(Task::getId).toList();
            List<TaskAssignment> assignments = taskAssignmentRepository.findByTaskIdInWithEmployeeAndTask(taskIds);
            for (TaskAssignment ta : assignments) {
                if (ta.getTask() != null && ta.getTask().getId() != null) {
                    assignmentsByTaskId.computeIfAbsent(ta.getTask().getId(), k -> new ArrayList<>()).add(ta);
                }
            }
        }

        List<ProjectOperationalTaskView> taskViews = tasks.stream()
                .map(task -> ProjectOperationalTaskView.from(task, assignmentsByTaskId.get(task.getId())))
                .toList();

        Long managerId = project.getManager() != null ? project.getManager().getId() : null;
        String managerEmail = project.getManager() != null ? project.getManager().getEmail() : null;

        return new ProjectOperationalViewResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getStatus(),
                managerId,
                managerEmail,
                project.getStartDate(),
                project.getTargetEndDate(),
                memberViews,
                taskViews
        );
    }

    @Transactional(readOnly = true)
    public ManagerDashboardSummaryResponse getManagerDashboardSummary(Long managerId) {
        if (managerId == null) {
            throw new IllegalArgumentException("Manager ID must not be null");
        }
        long totalProjects = projectRepository.countByManagerId(managerId);
        long activeProjects = projectRepository.countByManagerIdAndStatus(managerId, ProjectStatus.ACTIVE);
        long totalTasks = taskRepository != null ? taskRepository.countByProjectManagerId(managerId) : 0L;
        long openTasks = taskRepository != null ? taskRepository.countOpenTasksByProjectManagerId(managerId) : 0L;
        long completedTasks = taskRepository != null ? taskRepository.countByProjectManagerIdAndStatus(managerId, TaskStatus.COMPLETED) : 0L;
        long totalMembers = projectMembershipRepository.countDistinctEmployeesByProjectManagerId(managerId);

        return new ManagerDashboardSummaryResponse(
                totalProjects,
                activeProjects,
                totalTasks,
                openTasks,
                completedTasks,
                totalMembers
        );
    }

    private void validateManagerRole(User manager) {
        Role role = manager.getRole();
        if (role != Role.MANAGER && role != Role.HR && role != Role.ADMIN) {
            throw new IllegalArgumentException("User must have MANAGER, HR, or ADMIN role to be a project manager");
        }
    }

    private void validateDateRange(java.time.LocalDate startDate, java.time.LocalDate targetEndDate) {
        if (startDate != null && targetEndDate != null && targetEndDate.isBefore(startDate)) {
            throw new IllegalArgumentException("Target end date must be on or after start date");
        }
    }
}
