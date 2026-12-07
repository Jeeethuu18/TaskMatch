package com.taskmatch.task;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.notification.NotificationService;
import com.taskmatch.notification.NotificationType;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.project.ProjectMembershipRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TaskAssignmentService {

    private static final Logger log = LoggerFactory.getLogger(TaskAssignmentService.class);

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;
    private final ProjectMembershipRepository projectMembershipRepository;
    private final NotificationService notificationService;

    public TaskAssignmentService(TaskRepository taskRepository,
                                 UserRepository userRepository,
                                 TaskAssignmentRepository taskAssignmentRepository) {
        this(taskRepository, userRepository, taskAssignmentRepository, null, null);
    }

    public TaskAssignmentService(TaskRepository taskRepository,
                                 UserRepository userRepository,
                                 TaskAssignmentRepository taskAssignmentRepository,
                                 ProjectMembershipRepository projectMembershipRepository) {
        this(taskRepository, userRepository, taskAssignmentRepository, projectMembershipRepository, null);
    }

    @Autowired
    public TaskAssignmentService(TaskRepository taskRepository,
                                 UserRepository userRepository,
                                 TaskAssignmentRepository taskAssignmentRepository,
                                 @Autowired(required = false) ProjectMembershipRepository projectMembershipRepository,
                                 @Autowired(required = false) NotificationService notificationService) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.taskAssignmentRepository = taskAssignmentRepository;
        this.projectMembershipRepository = projectMembershipRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public TaskAssignment assignEmployeeToTask(Long taskId, Long employeeId) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (employeeId == null) {
            throw new IllegalArgumentException("Employee ID must not be null");
        }

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));

        User employee = userRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + employeeId));

        validateEmployeeCanBeAssignedToTask(task, employee);

        if (taskAssignmentRepository.existsByTaskIdAndEmployeeId(taskId, employeeId)) {
            throw new IllegalStateException("Employee is already assigned to this task");
        }

        TaskAssignment assignment = new TaskAssignment(task, employee);
        TaskAssignment savedAssignment = taskAssignmentRepository.save(assignment);
        log.info("Assigned task to employee: taskId={}, employeeId={}", taskId, employeeId);
        sendTaskAssignedNotification(task, employee);
        return savedAssignment;
    }

    private void sendTaskAssignedNotification(Task task, User employee) {
        if (notificationService == null) {
            return;
        }
        try {
            String projectName = (task.getProject() != null && task.getProject().getName() != null)
                    ? task.getProject().getName()
                    : "No Project";
            String title = "Task Assigned";
            String message = "You have been assigned to task: " + task.getTitle() + " (Project: " + projectName + ")";
            notificationService.createNotification(employee.getId(), NotificationType.TASK_ASSIGNED, title, message);
        } catch (Exception e) {
            log.error("Failed to create notification for task assignment: taskId={}, employeeId={}", task.getId(), employee.getId(), e);
        }
    }

    public void validateEmployeeCanBeAssignedToTask(Task task, User employee) {
        if (task == null) {
            throw new IllegalArgumentException("Task must not be null");
        }
        if (employee == null) {
            throw new IllegalArgumentException("Employee must not be null");
        }
        if (employee.getRole() != Role.EMPLOYEE) {
            throw new IllegalArgumentException("User must have EMPLOYEE role");
        }
        if (task.getProject() != null && task.getProject().getId() != null) {
            Long projectId = task.getProject().getId();
            if (projectMembershipRepository != null && !projectMembershipRepository.existsByProjectIdAndEmployeeId(projectId, employee.getId())) {
                throw new IllegalArgumentException("Employee must be a member of project: " + projectId + " to be assigned to this task");
            }
        }
    }

    @Transactional(readOnly = true)
    public TaskAssignment getAssignment(Long assignmentId) {
        if (assignmentId == null) {
            throw new IllegalArgumentException("Assignment ID must not be null");
        }
        return taskAssignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Task assignment not found with ID: " + assignmentId));
    }

    @Transactional(readOnly = true)
    public List<TaskAssignment> getAssignmentsByTask(Long taskId) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (!taskRepository.existsById(taskId)) {
            throw new ResourceNotFoundException("Task not found with ID: " + taskId);
        }
        return taskAssignmentRepository.findByTaskId(taskId);
    }

    @Transactional(readOnly = true)
    public List<TaskAssignment> getAssignmentsByEmployee(Long employeeId) {
        if (employeeId == null) {
            throw new IllegalArgumentException("Employee ID must not be null");
        }
        User employee = userRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + employeeId));

        if (employee.getRole() != Role.EMPLOYEE) {
            throw new IllegalArgumentException("User must have EMPLOYEE role");
        }

        return taskAssignmentRepository.findByEmployeeId(employeeId);
    }

    @Transactional(readOnly = true)
    public boolean isEmployeeAssignedToTask(Long taskId, Long employeeId) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (employeeId == null) {
            throw new IllegalArgumentException("Employee ID must not be null");
        }
        return taskAssignmentRepository.existsByTaskIdAndEmployeeId(taskId, employeeId);
    }

    @Transactional
    public TaskAssignment unassignEmployeeFromTask(Long taskId, Long employeeId) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (employeeId == null) {
            throw new IllegalArgumentException("Employee ID must not be null");
        }

        TaskAssignment assignment = taskAssignmentRepository.findByTaskIdAndEmployeeId(taskId, employeeId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Task assignment not found for task ID: " + taskId + " and employee ID: " + employeeId
                ));

        taskAssignmentRepository.delete(assignment);
        log.info("Unassigned task from employee: taskId={}, employeeId={}", taskId, employeeId);
        return assignment;
    }

    @Transactional(readOnly = true)
    public List<TaskAssignment> getAllAssignments() {
        return taskAssignmentRepository.findAll();
    }

    @Transactional(readOnly = true)
    public TaskAssignment getAssignmentByTaskAndEmployee(Long taskId, Long employeeId) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (employeeId == null) {
            throw new IllegalArgumentException("Employee ID must not be null");
        }
        return taskAssignmentRepository.findByTaskIdAndEmployeeId(taskId, employeeId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Task assignment not found for task ID: " + taskId + " and employee ID: " + employeeId
                ));
    }
}
