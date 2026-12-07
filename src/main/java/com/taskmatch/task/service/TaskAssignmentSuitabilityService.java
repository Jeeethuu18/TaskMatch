package com.taskmatch.task.service;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.dto.AssignmentSuitabilityStatus;
import com.taskmatch.task.dto.EmployeeTaskSuitabilityResponse;
import com.taskmatch.task.dto.TaskAssignmentSuitabilityResponse;
import com.taskmatch.task.dto.TaskSkillMatchResponse;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TaskAssignmentSuitabilityService {

    private final TaskRepository taskRepository;
    private final TaskSkillRepository taskSkillRepository;
    private final UserRepository userRepository;
    private final UserSkillRepository userSkillRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;
    private final TaskSkillMatchService taskSkillMatchService;

    public TaskAssignmentSuitabilityService(TaskRepository taskRepository,
                                           TaskSkillRepository taskSkillRepository,
                                           UserRepository userRepository,
                                           UserSkillRepository userSkillRepository,
                                           TaskAssignmentRepository taskAssignmentRepository,
                                           TaskSkillMatchService taskSkillMatchService) {
        this.taskRepository = taskRepository;
        this.taskSkillRepository = taskSkillRepository;
        this.userRepository = userRepository;
        this.userSkillRepository = userSkillRepository;
        this.taskAssignmentRepository = taskAssignmentRepository;
        this.taskSkillMatchService = taskSkillMatchService;
    }

    @Transactional(readOnly = true)
    public TaskAssignmentSuitabilityResponse assessSuitability(Long taskId, Long employeeId, int capacityThreshold) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (employeeId == null) {
            throw new IllegalArgumentException("Employee ID must not be null");
        }
        if (capacityThreshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));

        User employee = userRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + employeeId));

        if (employee.getRole() != Role.EMPLOYEE) {
            throw new IllegalArgumentException("User must have EMPLOYEE role");
        }

        TaskSkillMatchResponse match = taskSkillMatchService.assessMatch(taskId, employeeId);

        List<TaskAssignment> assignments = taskAssignmentRepository.findByEmployeeIdInWithTask(Collections.singleton(employeeId));

        int currentActiveTasks = 0;
        int currentActiveHours = 0;
        boolean alreadyAssigned = false;

        for (TaskAssignment assignment : assignments) {
            if (assignment.getTask().getId().equals(task.getId())) {
                alreadyAssigned = true;
            }
            TaskStatus status = assignment.getTask().getStatus();
            if (status == TaskStatus.TODO || status == TaskStatus.IN_PROGRESS) {
                currentActiveTasks++;
                Integer hours = assignment.getTask().getEstimatedHours();
                currentActiveHours += (hours != null ? hours : 0);
            }
        }

        int taskEstimatedHours = task.getEstimatedHours() != null ? task.getEstimatedHours() : 0;
        boolean targetTaskIsActive = (task.getStatus() == TaskStatus.TODO || task.getStatus() == TaskStatus.IN_PROGRESS);

        int projectedActiveHours = (alreadyAssigned && targetTaskIsActive)
                ? currentActiveHours
                : currentActiveHours + taskEstimatedHours;

        boolean currentlyOverloaded = currentActiveHours > capacityThreshold;
        boolean projectedOverloaded = projectedActiveHours > capacityThreshold;
        int remainingCapacityHours = Math.max(0, capacityThreshold - currentActiveHours);

        AssignmentSuitabilityStatus suitabilityStatus;
        if (alreadyAssigned) {
            suitabilityStatus = AssignmentSuitabilityStatus.ALREADY_ASSIGNED;
        } else if (match.isFullyQualified() && !projectedOverloaded) {
            suitabilityStatus = AssignmentSuitabilityStatus.SUITABLE;
        } else if (match.isFullyQualified() && projectedOverloaded) {
            suitabilityStatus = AssignmentSuitabilityStatus.CAPACITY_CONSTRAINED;
        } else if (!match.isFullyQualified() && !projectedOverloaded) {
            suitabilityStatus = AssignmentSuitabilityStatus.SKILL_DEFICIENT;
        } else {
            suitabilityStatus = AssignmentSuitabilityStatus.UNSUITABLE;
        }

        return new TaskAssignmentSuitabilityResponse(
                task.getId(),
                task.getTitle(),
                taskEstimatedHours,
                employee.getId(),
                employee.getEmail(),
                alreadyAssigned,
                match.getTotalRequiredSkills(),
                match.getMatchedSkillsCount(),
                match.getDeficientSkillsCount(),
                match.getMissingSkillsCount(),
                match.getMatchPercentage(),
                match.isFullyQualified(),
                match.getSkillBreakdowns(),
                capacityThreshold,
                currentActiveTasks,
                currentActiveHours,
                currentlyOverloaded,
                projectedActiveHours,
                projectedOverloaded,
                remainingCapacityHours,
                suitabilityStatus
        );
    }

    @Transactional(readOnly = true)
    public List<TaskAssignmentSuitabilityResponse> assessCandidateSuitability(Long taskId,
                                                                             int capacityThreshold,
                                                                             Boolean availableOnly,
                                                                             Boolean fullyQualifiedOnly,
                                                                             Double minMatchPercentage) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (capacityThreshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }
        if (minMatchPercentage != null && (minMatchPercentage < 0.0 || minMatchPercentage > 100.0)) {
            throw new IllegalArgumentException("Minimum match percentage must be between 0.0 and 100.0");
        }

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));

        List<TaskSkill> taskSkills = taskSkillRepository.findByTaskId(taskId);
        List<User> employees = userRepository.findByRole(Role.EMPLOYEE);

        if (employees.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> employeeIds = employees.stream().map(User::getId).toList();

        List<UserSkill> allUserSkills = userSkillRepository.findByUserIdIn(employeeIds);
        Map<Long, List<UserSkill>> skillsByEmployeeId = allUserSkills.stream()
                .collect(Collectors.groupingBy(us -> us.getUser().getId()));

        List<TaskAssignment> allAssignments = taskAssignmentRepository.findByEmployeeIdInWithTask(employeeIds);
        Map<Long, List<TaskAssignment>> assignmentsByEmployeeId = allAssignments.stream()
                .collect(Collectors.groupingBy(ta -> ta.getEmployee().getId()));

        int taskEstimatedHours = task.getEstimatedHours() != null ? task.getEstimatedHours() : 0;
        boolean targetTaskIsActive = (task.getStatus() == TaskStatus.TODO || task.getStatus() == TaskStatus.IN_PROGRESS);

        List<TaskAssignmentSuitabilityResponse> responses = new ArrayList<>();

        for (User employee : employees) {
            List<UserSkill> empSkills = skillsByEmployeeId.getOrDefault(employee.getId(), Collections.emptyList());
            Map<Long, Integer> proficiencies = taskSkillMatchService.buildProficiencyMap(empSkills);
            TaskSkillMatchService.MatchCalculation calc = taskSkillMatchService.calculateMatch(taskSkills, proficiencies);

            List<TaskAssignment> empAssignments = assignmentsByEmployeeId.getOrDefault(employee.getId(), Collections.emptyList());
            int currentActiveTasks = 0;
            int currentActiveHours = 0;
            boolean alreadyAssigned = false;

            for (TaskAssignment assignment : empAssignments) {
                if (assignment.getTask().getId().equals(task.getId())) {
                    alreadyAssigned = true;
                }
                TaskStatus status = assignment.getTask().getStatus();
                if (status == TaskStatus.TODO || status == TaskStatus.IN_PROGRESS) {
                    currentActiveTasks++;
                    Integer hours = assignment.getTask().getEstimatedHours();
                    currentActiveHours += (hours != null ? hours : 0);
                }
            }

            int projectedActiveHours = (alreadyAssigned && targetTaskIsActive)
                    ? currentActiveHours
                    : currentActiveHours + taskEstimatedHours;

            boolean currentlyOverloaded = currentActiveHours > capacityThreshold;
            boolean projectedOverloaded = projectedActiveHours > capacityThreshold;
            int remainingCapacityHours = Math.max(0, capacityThreshold - currentActiveHours);

            AssignmentSuitabilityStatus suitabilityStatus;
            if (alreadyAssigned) {
                suitabilityStatus = AssignmentSuitabilityStatus.ALREADY_ASSIGNED;
            } else if (calc.fullyQualified && !projectedOverloaded) {
                suitabilityStatus = AssignmentSuitabilityStatus.SUITABLE;
            } else if (calc.fullyQualified && projectedOverloaded) {
                suitabilityStatus = AssignmentSuitabilityStatus.CAPACITY_CONSTRAINED;
            } else if (!calc.fullyQualified && !projectedOverloaded) {
                suitabilityStatus = AssignmentSuitabilityStatus.SKILL_DEFICIENT;
            } else {
                suitabilityStatus = AssignmentSuitabilityStatus.UNSUITABLE;
            }

            if (availableOnly != null && availableOnly) {
                if (projectedOverloaded || alreadyAssigned) {
                    continue;
                }
            }
            if (fullyQualifiedOnly != null && fullyQualifiedOnly) {
                if (!calc.fullyQualified) {
                    continue;
                }
            }
            if (minMatchPercentage != null) {
                if (calc.matchPercentage < minMatchPercentage) {
                    continue;
                }
            }

            responses.add(new TaskAssignmentSuitabilityResponse(
                    task.getId(),
                    task.getTitle(),
                    taskEstimatedHours,
                    employee.getId(),
                    employee.getEmail(),
                    alreadyAssigned,
                    calc.totalRequired,
                    calc.matchedCount,
                    calc.deficientCount,
                    calc.missingCount,
                    calc.matchPercentage,
                    calc.fullyQualified,
                    calc.breakdowns,
                    capacityThreshold,
                    currentActiveTasks,
                    currentActiveHours,
                    currentlyOverloaded,
                    projectedActiveHours,
                    projectedOverloaded,
                    remainingCapacityHours,
                    suitabilityStatus
            ));
        }

        Comparator<TaskAssignmentSuitabilityResponse> comparator = Comparator
                .comparing(TaskAssignmentSuitabilityResponse::getSuitabilityStatus)
                .thenComparing(Comparator.comparing(TaskAssignmentSuitabilityResponse::getMatchPercentage).reversed())
                .thenComparing(TaskAssignmentSuitabilityResponse::getProjectedActiveHours)
                .thenComparing(TaskAssignmentSuitabilityResponse::getEmployeeId);

        responses.sort(comparator);
        return responses;
    }

    @Transactional(readOnly = true)
    public List<EmployeeTaskSuitabilityResponse> assessEmployeeTaskSuitability(
            Long employeeId,
            int capacityThreshold,
            TaskStatus status,
            TaskPriority priority,
            Boolean unassignedOnly,
            Boolean fitsCapacityOnly,
            Boolean fullyQualifiedOnly,
            Double minMatchPercentage
    ) {
        if (employeeId == null) {
            throw new IllegalArgumentException("Employee ID must not be null");
        }
        if (capacityThreshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }
        if (minMatchPercentage != null && (minMatchPercentage < 0.0 || minMatchPercentage > 100.0)) {
            throw new IllegalArgumentException("Minimum match percentage must be between 0.0 and 100.0");
        }

        User employee = userRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + employeeId));

        if (employee.getRole() != Role.EMPLOYEE) {
            throw new IllegalArgumentException("User must have EMPLOYEE role");
        }

        // Fetch candidate tasks (default to open active backlog: TODO and IN_PROGRESS)
        List<Task> candidateTasks;
        if (status != null) {
            candidateTasks = new ArrayList<>(taskRepository.findByStatus(status));
        } else {
            List<Task> todoTasks = taskRepository.findByStatus(TaskStatus.TODO);
            List<Task> inProgressTasks = taskRepository.findByStatus(TaskStatus.IN_PROGRESS);
            candidateTasks = new ArrayList<>(todoTasks.size() + inProgressTasks.size());
            candidateTasks.addAll(todoTasks);
            candidateTasks.addAll(inProgressTasks);
        }

        if (priority != null) {
            candidateTasks = candidateTasks.stream()
                    .filter(t -> t.getPriority() == priority)
                    .collect(Collectors.toCollection(ArrayList::new));
        }

        if (candidateTasks.isEmpty()) {
            return Collections.emptyList();
        }

        // Fetch employee assignments to calculate current workload & already assigned task IDs
        List<TaskAssignment> employeeAssignments = taskAssignmentRepository.findByEmployeeIdInWithTask(Collections.singleton(employeeId));
        int currentActiveTasks = 0;
        int currentActiveHours = 0;
        Set<Long> employeeAssignedTaskIds = new HashSet<>();

        for (TaskAssignment assignment : employeeAssignments) {
            employeeAssignedTaskIds.add(assignment.getTask().getId());
            TaskStatus taskStatus = assignment.getTask().getStatus();
            if (taskStatus == TaskStatus.TODO || taskStatus == TaskStatus.IN_PROGRESS) {
                currentActiveTasks++;
                Integer hours = assignment.getTask().getEstimatedHours();
                currentActiveHours += (hours != null ? hours : 0);
            }
        }

        boolean currentlyOverloaded = currentActiveHours > capacityThreshold;
        int remainingCapacityHours = Math.max(0, capacityThreshold - currentActiveHours);

        // Fetch employee skills and build proficiency map
        List<UserSkill> employeeSkills = userSkillRepository.findByUserId(employeeId);
        Map<Long, Integer> employeeSkillProficiencies = taskSkillMatchService.buildProficiencyMap(employeeSkills);

        // Bulk fetch TaskSkills for candidate tasks
        List<Long> taskIds = candidateTasks.stream().map(Task::getId).toList();
        List<TaskSkill> allTaskSkills = taskSkillRepository.findByTaskIdIn(taskIds);
        Map<Long, List<TaskSkill>> taskSkillsByTaskId = allTaskSkills.stream()
                .collect(Collectors.groupingBy(ts -> ts.getTask().getId()));

        List<EmployeeTaskSuitabilityResponse> responses = new ArrayList<>();

        for (Task task : candidateTasks) {
            boolean alreadyAssigned = employeeAssignedTaskIds.contains(task.getId());

            // Filter unassignedOnly: exclude tasks where this employee is already assigned
            if (unassignedOnly != null && unassignedOnly && alreadyAssigned) {
                continue;
            }

            List<TaskSkill> taskSkills = taskSkillsByTaskId.getOrDefault(task.getId(), Collections.emptyList());
            TaskSkillMatchService.MatchCalculation calc = taskSkillMatchService.calculateMatch(taskSkills, employeeSkillProficiencies);

            int taskEstimatedHours = task.getEstimatedHours() != null ? task.getEstimatedHours() : 0;
            boolean targetTaskIsActive = (task.getStatus() == TaskStatus.TODO || task.getStatus() == TaskStatus.IN_PROGRESS);

            int projectedActiveHours = (alreadyAssigned && targetTaskIsActive)
                    ? currentActiveHours
                    : currentActiveHours + taskEstimatedHours;

            boolean projectedOverloaded = projectedActiveHours > capacityThreshold;

            AssignmentSuitabilityStatus suitabilityStatus;
            if (alreadyAssigned) {
                suitabilityStatus = AssignmentSuitabilityStatus.ALREADY_ASSIGNED;
            } else if (calc.fullyQualified && !projectedOverloaded) {
                suitabilityStatus = AssignmentSuitabilityStatus.SUITABLE;
            } else if (calc.fullyQualified && projectedOverloaded) {
                suitabilityStatus = AssignmentSuitabilityStatus.CAPACITY_CONSTRAINED;
            } else if (!calc.fullyQualified && !projectedOverloaded) {
                suitabilityStatus = AssignmentSuitabilityStatus.SKILL_DEFICIENT;
            } else {
                suitabilityStatus = AssignmentSuitabilityStatus.UNSUITABLE;
            }

            // Filter fitsCapacityOnly: include only tasks where projectedOverloaded == false
            if (fitsCapacityOnly != null && fitsCapacityOnly && projectedOverloaded) {
                continue;
            }

            // Filter fullyQualifiedOnly: include only fullyQualified tasks
            if (fullyQualifiedOnly != null && fullyQualifiedOnly && !calc.fullyQualified) {
                continue;
            }

            // Filter minMatchPercentage: include only tasks with matchPercentage >= minMatchPercentage
            if (minMatchPercentage != null && calc.matchPercentage < minMatchPercentage) {
                continue;
            }

            responses.add(new EmployeeTaskSuitabilityResponse(
                    task.getId(),
                    task.getTitle(),
                    task.getDescription(),
                    task.getStatus(),
                    task.getPriority(),
                    task.getDueDate(),
                    taskEstimatedHours,
                    employee.getId(),
                    employee.getEmail(),
                    alreadyAssigned,
                    calc.totalRequired,
                    calc.matchedCount,
                    calc.deficientCount,
                    calc.missingCount,
                    calc.matchPercentage,
                    calc.fullyQualified,
                    calc.breakdowns,
                    capacityThreshold,
                    currentActiveTasks,
                    currentActiveHours,
                    currentlyOverloaded,
                    projectedActiveHours,
                    projectedOverloaded,
                    remainingCapacityHours,
                    suitabilityStatus
            ));
        }

        // Deterministic 5-tier sort:
        // 1. suitabilityStatus (SUITABLE -> CAPACITY_CONSTRAINED -> SKILL_DEFICIENT -> UNSUITABLE -> ALREADY_ASSIGNED)
        // 2. priority (CRITICAL -> HIGH -> MEDIUM -> LOW, nulls last)
        // 3. dueDate (earliest first, nulls last)
        // 4. matchPercentage DESC
        // 5. taskId ASC
        Comparator<EmployeeTaskSuitabilityResponse> comparator = Comparator
                .comparing(EmployeeTaskSuitabilityResponse::getSuitabilityStatus)
                .thenComparing((EmployeeTaskSuitabilityResponse r) -> r.getTaskPriority() != null ? r.getTaskPriority().ordinal() : -1, Comparator.reverseOrder())
                .thenComparing(EmployeeTaskSuitabilityResponse::getTaskDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(Comparator.comparing(EmployeeTaskSuitabilityResponse::getMatchPercentage).reversed())
                .thenComparing(EmployeeTaskSuitabilityResponse::getTaskId);

        responses.sort(comparator);
        return responses;
    }
}
