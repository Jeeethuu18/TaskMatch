package com.taskmatch.task.service;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.dto.EmployeeTaskMatchResponse;
import com.taskmatch.task.dto.SkillMatchStatus;
import com.taskmatch.task.dto.TaskSkillMatchDetailResponse;
import com.taskmatch.task.dto.TaskSkillMatchResponse;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TaskSkillMatchService {

    private static final List<TaskStatus> OPEN_TASK_STATUSES = List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS);

    private final TaskRepository taskRepository;
    private final TaskSkillRepository taskSkillRepository;
    private final UserRepository userRepository;
    private final UserSkillRepository userSkillRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;

    public TaskSkillMatchService(TaskRepository taskRepository,
                                 TaskSkillRepository taskSkillRepository,
                                 UserRepository userRepository,
                                 UserSkillRepository userSkillRepository,
                                 TaskAssignmentRepository taskAssignmentRepository) {
        this.taskRepository = taskRepository;
        this.taskSkillRepository = taskSkillRepository;
        this.userRepository = userRepository;
        this.userSkillRepository = userSkillRepository;
        this.taskAssignmentRepository = taskAssignmentRepository;
    }

    @Transactional(readOnly = true)
    public TaskSkillMatchResponse assessMatch(Long taskId, Long employeeId) {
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

        if (employee.getRole() != Role.EMPLOYEE) {
            throw new IllegalArgumentException("User must have EMPLOYEE role");
        }

        List<TaskSkill> taskSkills = taskSkillRepository.findByTaskId(taskId);
        List<UserSkill> userSkills = userSkillRepository.findByUserId(employeeId);

        Map<Long, Integer> employeeSkillProficiencies = buildProficiencyMap(userSkills);
        return computeTaskMatch(task, employee, taskSkills, employeeSkillProficiencies);
    }

    @Transactional(readOnly = true)
    public List<TaskSkillMatchResponse> findMatchingEmployees(Long taskId,
                                                             Double minMatchPercentage,
                                                             Boolean fullyQualifiedOnly) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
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

        List<TaskSkillMatchResponse> matches = new ArrayList<>();
        for (User employee : employees) {
            List<UserSkill> empSkills = skillsByEmployeeId.getOrDefault(employee.getId(), Collections.emptyList());
            Map<Long, Integer> empProficiencies = buildProficiencyMap(empSkills);
            TaskSkillMatchResponse match = computeTaskMatch(task, employee, taskSkills, empProficiencies);

            if (fullyQualifiedOnly != null && fullyQualifiedOnly && !match.isFullyQualified()) {
                continue;
            }
            if (minMatchPercentage != null && match.getMatchPercentage() < minMatchPercentage) {
                continue;
            }
            matches.add(match);
        }

        matches.sort(
                Comparator.comparing(TaskSkillMatchResponse::getMatchPercentage).reversed()
                        .thenComparing(Comparator.comparing(TaskSkillMatchResponse::getMatchedSkillsCount).reversed())
                        .thenComparing(TaskSkillMatchResponse::getEmployeeId)
        );

        return matches;
    }

    @Transactional(readOnly = true)
    public List<EmployeeTaskMatchResponse> findMatchingTasksForEmployee(Long employeeId,
                                                                       TaskStatus status,
                                                                       TaskPriority priority,
                                                                       Boolean unassignedOnly,
                                                                       Double minMatchPercentage,
                                                                       Boolean fullyQualifiedOnly) {
        return findMatchingTasksForEmployee(employeeId, null, status, priority, unassignedOnly, minMatchPercentage, fullyQualifiedOnly);
    }

    @Transactional(readOnly = true)
    public List<EmployeeTaskMatchResponse> findMatchingTasksForEmployee(Long employeeId,
                                                                       Long managerId,
                                                                       TaskStatus status,
                                                                       TaskPriority priority,
                                                                       Boolean unassignedOnly,
                                                                       Double minMatchPercentage,
                                                                       Boolean fullyQualifiedOnly) {
        if (employeeId == null) {
            throw new IllegalArgumentException("Employee ID must not be null");
        }
        if (minMatchPercentage != null && (minMatchPercentage < 0.0 || minMatchPercentage > 100.0)) {
            throw new IllegalArgumentException("Minimum match percentage must be between 0.0 and 100.0");
        }

        User employee = userRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + employeeId));

        if (employee.getRole() != Role.EMPLOYEE) {
            throw new IllegalArgumentException("User must have EMPLOYEE role");
        }

        // 1. Fetch candidate tasks (default to open/backlog tasks: TODO, IN_PROGRESS)
        // If managerId is specified, scope tasks strictly to projects managed by that manager.
        List<Task> candidateTasks;
        if (managerId != null) {
            if (status != null) {
                candidateTasks = taskRepository.findByProjectManagerIdAndStatus(managerId, status);
            } else {
                candidateTasks = taskRepository.findByProjectManagerIdAndStatusIn(managerId, OPEN_TASK_STATUSES);
            }
        } else {
            if (status != null) {
                candidateTasks = taskRepository.findByStatus(status);
            } else {
                candidateTasks = taskRepository.findByStatusIn(OPEN_TASK_STATUSES);
            }
        }

        if (priority != null) {
            candidateTasks = candidateTasks.stream()
                    .filter(t -> t.getPriority() == priority)
                    .toList();
        }

        if (candidateTasks.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> taskIds = candidateTasks.stream().map(Task::getId).toList();

        // 2. Fetch assignment status for candidate tasks
        List<TaskAssignment> assignments = taskAssignmentRepository.findByTaskIdIn(taskIds);
        Set<Long> assignedTaskIds = assignments.stream()
                .map(a -> a.getTask().getId())
                .collect(Collectors.toSet());

        // 3. Filter unassigned tasks if requested
        if (unassignedOnly != null && unassignedOnly) {
            candidateTasks = candidateTasks.stream()
                    .filter(t -> !assignedTaskIds.contains(t.getId()))
                    .toList();
            if (candidateTasks.isEmpty()) {
                return Collections.emptyList();
            }
            taskIds = candidateTasks.stream().map(Task::getId).toList();
        }

        // 4. Fetch employee skills
        List<UserSkill> userSkills = userSkillRepository.findByUserId(employeeId);
        Map<Long, Integer> employeeSkillProficiencies = buildProficiencyMap(userSkills);

        // 5. Bulk fetch TaskSkills with associated Skill entities for candidate tasks
        List<TaskSkill> allTaskSkills = taskSkillRepository.findByTaskIdInWithSkill(taskIds);
        Map<Long, List<TaskSkill>> taskSkillsByTaskId = allTaskSkills.stream()
                .collect(Collectors.groupingBy(ts -> ts.getTask().getId()));

        // 6. Compute matches
        List<EmployeeTaskMatchResponse> matches = new ArrayList<>();
        for (Task task : candidateTasks) {
            List<TaskSkill> taskSkills = taskSkillsByTaskId.getOrDefault(task.getId(), Collections.emptyList());
            boolean assigned = assignedTaskIds.contains(task.getId());

            EmployeeTaskMatchResponse match = computeEmployeeTaskMatch(
                    task,
                    employee,
                    assigned,
                    taskSkills,
                    employeeSkillProficiencies
            );

            if (fullyQualifiedOnly != null && fullyQualifiedOnly && !match.isFullyQualified()) {
                continue;
            }
            if (minMatchPercentage != null && match.getMatchPercentage() < minMatchPercentage) {
                continue;
            }
            matches.add(match);
        }

        // 7. Deterministic 4-tier sort: matchPercentage DESC -> priority DESC -> dueDate ASC (nulls last) -> taskId ASC
        Comparator<EmployeeTaskMatchResponse> comparator = Comparator
                .comparing(EmployeeTaskMatchResponse::getMatchPercentage).reversed()
                .thenComparing((EmployeeTaskMatchResponse r) -> r.getPriority() != null ? r.getPriority().ordinal() : -1, Comparator.reverseOrder())
                .thenComparing(EmployeeTaskMatchResponse::getDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(EmployeeTaskMatchResponse::getTaskId);

        matches.sort(comparator);
        return matches;
    }

    Map<Long, Integer> buildProficiencyMap(Collection<UserSkill> userSkills) {
        Map<Long, Integer> map = new HashMap<>();
        if (userSkills != null) {
            for (UserSkill us : userSkills) {
                map.put(us.getSkill().getId(), us.getProficiency());
            }
        }
        return map;
    }

    MatchCalculation calculateMatch(List<TaskSkill> taskSkills,
                                    Map<Long, Integer> employeeSkillProficiencies) {
        int totalRequired = taskSkills.size();
        if (totalRequired == 0) {
            return new MatchCalculation(0, 0, 0, 0, 100.0, true, Collections.emptyList());
        }

        int matchedCount = 0;
        int deficientCount = 0;
        int missingCount = 0;
        List<TaskSkillMatchDetailResponse> breakdowns = new ArrayList<>();

        for (TaskSkill ts : taskSkills) {
            Long skillId = ts.getSkill().getId();
            String skillName = ts.getSkill().getName();
            int requiredProficiency = ts.getMinimumProficiency();
            Integer empProficiency = employeeSkillProficiencies.get(skillId);

            SkillMatchStatus status;
            int gap;

            if (empProficiency == null) {
                status = SkillMatchStatus.MISSING;
                gap = requiredProficiency;
                missingCount++;
            } else if (empProficiency >= requiredProficiency) {
                status = SkillMatchStatus.MATCHED;
                gap = 0;
                matchedCount++;
            } else {
                status = SkillMatchStatus.DEFICIENT;
                gap = requiredProficiency - empProficiency;
                deficientCount++;
            }

            breakdowns.add(new TaskSkillMatchDetailResponse(
                    skillId,
                    skillName,
                    requiredProficiency,
                    empProficiency,
                    status,
                    gap
            ));
        }

        breakdowns.sort(Comparator.comparing(TaskSkillMatchDetailResponse::getSkillId));

        double rawPercentage = ((double) matchedCount / totalRequired) * 100.0;
        double matchPercentage = Math.round(rawPercentage * 10.0) / 10.0;
        boolean fullyQualified = (matchedCount == totalRequired);

        return new MatchCalculation(
                totalRequired,
                matchedCount,
                deficientCount,
                missingCount,
                matchPercentage,
                fullyQualified,
                breakdowns
        );
    }

    private TaskSkillMatchResponse computeTaskMatch(Task task,
                                                    User employee,
                                                    List<TaskSkill> taskSkills,
                                                    Map<Long, Integer> employeeSkillProficiencies) {
        MatchCalculation calc = calculateMatch(taskSkills, employeeSkillProficiencies);
        return new TaskSkillMatchResponse(
                task.getId(),
                task.getTitle(),
                employee.getId(),
                employee.getEmail(),
                calc.totalRequired,
                calc.matchedCount,
                calc.deficientCount,
                calc.missingCount,
                calc.matchPercentage,
                calc.fullyQualified,
                calc.breakdowns
        );
    }

    private EmployeeTaskMatchResponse computeEmployeeTaskMatch(Task task,
                                                              User employee,
                                                              boolean assigned,
                                                              List<TaskSkill> taskSkills,
                                                              Map<Long, Integer> employeeSkillProficiencies) {
        MatchCalculation calc = calculateMatch(taskSkills, employeeSkillProficiencies);
        return new EmployeeTaskMatchResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority(),
                task.getDueDate(),
                task.getEstimatedHours(),
                assigned,
                employee.getId(),
                employee.getEmail(),
                calc.totalRequired,
                calc.matchedCount,
                calc.deficientCount,
                calc.missingCount,
                calc.matchPercentage,
                calc.fullyQualified,
                calc.breakdowns
        );
    }

    static class MatchCalculation {
        final int totalRequired;
        final int matchedCount;
        final int deficientCount;
        final int missingCount;
        final double matchPercentage;
        final boolean fullyQualified;
        final List<TaskSkillMatchDetailResponse> breakdowns;

        MatchCalculation(int totalRequired,
                         int matchedCount,
                         int deficientCount,
                         int missingCount,
                         double matchPercentage,
                         boolean fullyQualified,
                         List<TaskSkillMatchDetailResponse> breakdowns) {
            this.totalRequired = totalRequired;
            this.matchedCount = matchedCount;
            this.deficientCount = deficientCount;
            this.missingCount = missingCount;
            this.matchPercentage = matchPercentage;
            this.fullyQualified = fullyQualified;
            this.breakdowns = breakdowns;
        }
    }
}
