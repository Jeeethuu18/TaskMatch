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
import com.taskmatch.task.dto.DeliveryRiskLevel;
import com.taskmatch.task.dto.PortfolioDeliveryHealthSummaryResponse;
import com.taskmatch.task.dto.TaskAssigneeStatusDto;
import com.taskmatch.task.dto.TaskDeliveryRiskFactor;
import com.taskmatch.task.dto.TaskDeliveryRiskResponse;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Service
public class TaskDeliveryRiskService {

    private final TaskRepository taskRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;
    private final TaskSkillRepository taskSkillRepository;
    private final UserRepository userRepository;
    private final UserSkillRepository userSkillRepository;

    private final Comparator<TaskDeliveryRiskResponse> taskRiskComparator = Comparator
            .comparing(TaskDeliveryRiskResponse::getRiskLevel)
            .thenComparing((TaskDeliveryRiskResponse r) -> r.getTaskPriority() != null ? r.getTaskPriority().ordinal() : -1, Comparator.reverseOrder())
            .thenComparing(TaskDeliveryRiskResponse::getTaskDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(TaskDeliveryRiskResponse::getEstimatedHours, Comparator.reverseOrder())
            .thenComparing(TaskDeliveryRiskResponse::getTaskId, Comparator.nullsLast(Comparator.naturalOrder()));

    private final Comparator<TaskAssigneeStatusDto> assigneeComparator = Comparator
            .comparing(TaskAssigneeStatusDto::isOverloaded, Comparator.reverseOrder())
            .thenComparing(TaskAssigneeStatusDto::isFullyQualified)
            .thenComparing(TaskAssigneeStatusDto::getEmployeeId, Comparator.nullsLast(Comparator.naturalOrder()));

    public TaskDeliveryRiskService(TaskRepository taskRepository,
                                   TaskAssignmentRepository taskAssignmentRepository,
                                   TaskSkillRepository taskSkillRepository,
                                   UserRepository userRepository,
                                   UserSkillRepository userSkillRepository) {
        this.taskRepository = taskRepository;
        this.taskAssignmentRepository = taskAssignmentRepository;
        this.taskSkillRepository = taskSkillRepository;
        this.userRepository = userRepository;
        this.userSkillRepository = userSkillRepository;
    }

    @Transactional(readOnly = true)
    public List<TaskDeliveryRiskResponse> getDeliveryRisk(DeliveryRiskLevel riskLevelFilter,
                                                          TaskPriority priorityFilter,
                                                          Boolean assignedFilter,
                                                          int capacityThreshold) {
        return getDeliveryRisk(null, riskLevelFilter, priorityFilter, assignedFilter, capacityThreshold, 3);
    }

    @Transactional(readOnly = true)
    public List<TaskDeliveryRiskResponse> getDeliveryRisk(DeliveryRiskLevel riskLevelFilter,
                                                          TaskPriority priorityFilter,
                                                          Boolean assignedFilter,
                                                          int capacityThreshold,
                                                          int imminentDueDays) {
        return getDeliveryRisk(null, riskLevelFilter, priorityFilter, assignedFilter, capacityThreshold, imminentDueDays);
    }

    @Transactional(readOnly = true)
    public List<TaskDeliveryRiskResponse> getDeliveryRisk(Long managerId,
                                                          DeliveryRiskLevel riskLevelFilter,
                                                          TaskPriority priorityFilter,
                                                          Boolean assignedFilter,
                                                          int capacityThreshold,
                                                          int imminentDueDays) {
        if (capacityThreshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }
        if (imminentDueDays < 1) {
            throw new IllegalArgumentException("Imminent due days must be at least 1");
        }

        List<TaskDeliveryRiskResponse> responses = evaluateAllActiveTasks(managerId, capacityThreshold, imminentDueDays);

        return responses.stream()
                .filter(r -> riskLevelFilter == null || r.getRiskLevel() == riskLevelFilter)
                .filter(r -> priorityFilter == null || r.getTaskPriority() == priorityFilter)
                .filter(r -> assignedFilter == null || r.isAssigned() == assignedFilter)
                .sorted(taskRiskComparator)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PortfolioDeliveryHealthSummaryResponse getDeliveryRiskSummary(int capacityThreshold, int imminentDueDays) {
        return getDeliveryRiskSummary(null, capacityThreshold, imminentDueDays);
    }

    @Transactional(readOnly = true)
    public PortfolioDeliveryHealthSummaryResponse getDeliveryRiskSummary(Long managerId, int capacityThreshold, int imminentDueDays) {
        if (capacityThreshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }
        if (imminentDueDays < 1) {
            throw new IllegalArgumentException("Imminent due days must be at least 1");
        }

        List<TaskDeliveryRiskResponse> evaluatedTasks = evaluateAllActiveTasks(managerId, capacityThreshold, imminentDueDays);

        int totalActiveTasks = evaluatedTasks.size();
        int criticalRiskTasksCount = (int) evaluatedTasks.stream().filter(r -> r.getRiskLevel() == DeliveryRiskLevel.CRITICAL).count();
        int highRiskTasksCount = (int) evaluatedTasks.stream().filter(r -> r.getRiskLevel() == DeliveryRiskLevel.HIGH).count();
        int mediumRiskTasksCount = (int) evaluatedTasks.stream().filter(r -> r.getRiskLevel() == DeliveryRiskLevel.MEDIUM).count();
        int lowRiskTasksCount = (int) evaluatedTasks.stream().filter(r -> r.getRiskLevel() == DeliveryRiskLevel.LOW).count();

        double healthIndexScore = 100.0;
        if (totalActiveTasks > 0) {
            double raw = ((double) (lowRiskTasksCount + mediumRiskTasksCount) / totalActiveTasks) * 100.0;
            healthIndexScore = BigDecimal.valueOf(raw).setScale(2, RoundingMode.HALF_UP).doubleValue();
        }

        int overdueTasksCount = (int) evaluatedTasks.stream()
                .filter(r -> r.getRiskFactors().contains(TaskDeliveryRiskFactor.TASK_OVERDUE))
                .count();

        int unassignedAtRiskTasksCount = (int) evaluatedTasks.stream()
                .filter(r -> !r.isAssigned() && (
                        r.getRiskLevel() == DeliveryRiskLevel.CRITICAL
                                || r.getRiskLevel() == DeliveryRiskLevel.HIGH
                                || r.getRiskFactors().stream().anyMatch(f -> f.name().startsWith("UNASSIGNED_"))
                ))
                .count();

        int overloadedAssigneeTasksCount = (int) evaluatedTasks.stream()
                .filter(r -> r.getRiskFactors().contains(TaskDeliveryRiskFactor.ASSIGNEE_OVERLOADED))
                .count();

        int skillMismatchedTasksCount = (int) evaluatedTasks.stream()
                .filter(r -> r.getRiskFactors().contains(TaskDeliveryRiskFactor.ASSIGNEE_SKILL_DEFICIENT))
                .count();

        return new PortfolioDeliveryHealthSummaryResponse(
                totalActiveTasks,
                criticalRiskTasksCount,
                highRiskTasksCount,
                mediumRiskTasksCount,
                lowRiskTasksCount,
                healthIndexScore,
                overdueTasksCount,
                unassignedAtRiskTasksCount,
                overloadedAssigneeTasksCount,
                skillMismatchedTasksCount
        );
    }

    @Transactional(readOnly = true)
    public TaskDeliveryRiskResponse getTaskDeliveryRisk(Long taskId, int capacityThreshold, int imminentDueDays) {
        return getTaskDeliveryRisk(null, taskId, capacityThreshold, imminentDueDays);
    }

    @Transactional(readOnly = true)
    public TaskDeliveryRiskResponse getTaskDeliveryRisk(Long managerId, Long taskId, int capacityThreshold, int imminentDueDays) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (capacityThreshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }
        if (imminentDueDays < 1) {
            throw new IllegalArgumentException("Imminent due days must be at least 1");
        }

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));

        if (managerId != null) {
            if (task.getProject() == null || task.getProject().getManager() == null || !task.getProject().getManager().getId().equals(managerId)) {
                throw new AccessDeniedException("You are not authorized to view delivery risk for this task");
            }
        }

        if (task.getStatus() != TaskStatus.TODO && task.getStatus() != TaskStatus.IN_PROGRESS) {
            throw new IllegalArgumentException("Task is not active (status: " + task.getStatus() + "). Delivery risk evaluation only applies to TODO or IN_PROGRESS tasks.");
        }

        List<TaskDeliveryRiskResponse> all = evaluateAllActiveTasks(managerId, capacityThreshold, imminentDueDays);
        return all.stream()
                .filter(r -> r.getTaskId().equals(taskId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));
    }

    List<TaskDeliveryRiskResponse> evaluateAllActiveTasks(int capacityThreshold, int imminentDueDays) {
        return evaluateAllActiveTasks(null, capacityThreshold, imminentDueDays);
    }

    List<TaskDeliveryRiskResponse> evaluateAllActiveTasks(Long managerId, int capacityThreshold, int imminentDueDays) {
        WorkforceRiskEvaluationContext context = buildRiskEvaluationContext(capacityThreshold, managerId);
        if (context.activeTasks.isEmpty()) {
            return Collections.emptyList();
        }

        LocalDate today = LocalDate.now();
        List<TaskDeliveryRiskResponse> responses = new ArrayList<>(context.activeTasks.size());

        for (Task task : context.activeTasks) {
            TaskDeliveryRiskResponse response = evaluateTaskRisk(
                    task,
                    context.taskAssigneesMap.getOrDefault(task.getId(), Collections.emptyList()),
                    context.taskSkillsMap.getOrDefault(task.getId(), Collections.emptyList()),
                    context.allEmployees,
                    context.empActiveHours,
                    context.employeeProficiencyMap,
                    context.workforceProficienciesBySkill,
                    capacityThreshold,
                    imminentDueDays,
                    today
            );
            responses.add(response);
        }

        return responses;
    }

    WorkforceRiskEvaluationContext buildRiskEvaluationContext(int capacityThreshold) {
        return buildRiskEvaluationContext(capacityThreshold, null);
    }

    WorkforceRiskEvaluationContext buildRiskEvaluationContext(int capacityThreshold, Long managerId) {
        List<Task> todoTasks;
        List<Task> inProgressTasks;
        if (managerId != null) {
            todoTasks = taskRepository.findByProjectManagerIdAndStatus(managerId, TaskStatus.TODO);
            inProgressTasks = taskRepository.findByProjectManagerIdAndStatus(managerId, TaskStatus.IN_PROGRESS);
        } else {
            todoTasks = taskRepository.findByStatus(TaskStatus.TODO);
            inProgressTasks = taskRepository.findByStatus(TaskStatus.IN_PROGRESS);
        }
        List<Task> activeTasks = new ArrayList<>(todoTasks.size() + inProgressTasks.size());
        activeTasks.addAll(todoTasks);
        activeTasks.addAll(inProgressTasks);

        List<Long> activeTaskIds = activeTasks.stream().map(Task::getId).toList();

        List<User> employees = userRepository.findByRole(Role.EMPLOYEE);
        List<Long> employeeIds = employees.stream().map(User::getId).toList();

        List<TaskAssignment> employeeAssignments = employeeIds.isEmpty()
                ? Collections.emptyList()
                : taskAssignmentRepository.findByEmployeeIdInWithTask(employeeIds);

        Map<Long, Integer> empActiveHours = new HashMap<>();
        for (TaskAssignment ta : employeeAssignments) {
            Task t = ta.getTask();
            if (t.getStatus() == TaskStatus.TODO || t.getStatus() == TaskStatus.IN_PROGRESS) {
                empActiveHours.merge(ta.getEmployee().getId(), t.getEstimatedHours() != null ? t.getEstimatedHours() : 0, Integer::sum);
            }
        }

        List<TaskAssignment> activeTaskAssignments = activeTaskIds.isEmpty()
                ? Collections.emptyList()
                : taskAssignmentRepository.findByTaskIdIn(activeTaskIds);
        Map<Long, List<User>> taskAssigneesMap = new HashMap<>();
        for (TaskAssignment ta : activeTaskAssignments) {
            taskAssigneesMap.computeIfAbsent(ta.getTask().getId(), k -> new ArrayList<>()).add(ta.getEmployee());
        }

        List<TaskSkill> activeTaskSkills = activeTaskIds.isEmpty()
                ? Collections.emptyList()
                : taskSkillRepository.findByTaskIdIn(activeTaskIds);
        Map<Long, List<TaskSkill>> taskSkillsMap = activeTaskSkills.stream()
                .collect(Collectors.groupingBy(ts -> ts.getTask().getId()));

        List<UserSkill> employeeSkills = employeeIds.isEmpty()
                ? Collections.emptyList()
                : userSkillRepository.findByUserIdIn(employeeIds);

        Map<Long, Map<Long, Integer>> employeeProficiencyMap = new HashMap<>();
        Map<Long, List<Integer>> workforceProficienciesBySkill = new HashMap<>();

        for (UserSkill us : employeeSkills) {
            Long empId = us.getUser().getId();
            Long skillId = us.getSkill().getId();
            int prof = us.getProficiency();

            employeeProficiencyMap.computeIfAbsent(empId, k -> new HashMap<>()).put(skillId, prof);
            workforceProficienciesBySkill.computeIfAbsent(skillId, k -> new ArrayList<>()).add(prof);
        }

        return new WorkforceRiskEvaluationContext(
                activeTasks,
                employees,
                empActiveHours,
                taskAssigneesMap,
                taskSkillsMap,
                employeeProficiencyMap,
                workforceProficienciesBySkill
        );
    }

    TaskDeliveryRiskResponse evaluateTaskRisk(Task task,
                                              List<User> assignedUsers,
                                              List<TaskSkill> taskSkills,
                                              List<User> allEmployees,
                                                      Map<Long, Integer> empActiveHours,
                                                      Map<Long, Map<Long, Integer>> employeeProficiencyMap,
                                                      Map<Long, List<Integer>> workforceProficienciesBySkill,
                                                      int capacityThreshold,
                                                      int imminentDueDays,
                                                      LocalDate today) {
        boolean assigned = !assignedUsers.isEmpty();
        int taskEstimatedHours = task.getEstimatedHours() != null ? task.getEstimatedHours() : 0;
        LocalDate dueDate = task.getDueDate();

        Set<Long> assignedEmployeeIds = assignedUsers.stream().map(User::getId).collect(Collectors.toSet());

        List<TaskAssigneeStatusDto> assigneeDtos = new ArrayList<>();
        for (User user : assignedUsers) {
            int activeHours = empActiveHours.getOrDefault(user.getId(), 0);
            boolean overloaded = activeHours > capacityThreshold;

            int deficientCount = 0;
            Map<Long, Integer> profMap = employeeProficiencyMap.getOrDefault(user.getId(), Collections.emptyMap());
            for (TaskSkill ts : taskSkills) {
                int empProf = profMap.getOrDefault(ts.getSkill().getId(), 0);
                if (empProf < ts.getMinimumProficiency()) {
                    deficientCount++;
                }
            }

            boolean fullyQualified = (deficientCount == 0);
            assigneeDtos.add(new TaskAssigneeStatusDto(
                    user.getId(),
                    user.getEmail(),
                    activeHours,
                    overloaded,
                    fullyQualified,
                    deficientCount
            ));
        }
        assigneeDtos.sort(assigneeComparator);

        int suitableCandidateCount = 0;
        for (User emp : allEmployees) {
            if (assignedEmployeeIds.contains(emp.getId())) {
                continue;
            }

            int currentHours = empActiveHours.getOrDefault(emp.getId(), 0);
            if (currentHours + taskEstimatedHours > capacityThreshold) {
                continue;
            }

            boolean qualified = true;
            Map<Long, Integer> profMap = employeeProficiencyMap.getOrDefault(emp.getId(), Collections.emptyMap());
            for (TaskSkill ts : taskSkills) {
                int empProf = profMap.getOrDefault(ts.getSkill().getId(), 0);
                if (empProf < ts.getMinimumProficiency()) {
                    qualified = false;
                    break;
                }
            }

            if (qualified) {
                suitableCandidateCount++;
            }
        }

        Set<TaskDeliveryRiskFactor> factors = new TreeSet<>(Comparator.comparing(Enum::ordinal));

        boolean isOverdue = dueDate != null && dueDate.isBefore(today);
        if (isOverdue) {
            factors.add(TaskDeliveryRiskFactor.TASK_OVERDUE);
        }

        boolean isImminent = dueDate != null && !isOverdue && !dueDate.isAfter(today.plusDays(imminentDueDays));
        if (isImminent) {
            factors.add(TaskDeliveryRiskFactor.DEADLINE_IMMINENT);
        }

        if (!assigned) {
            boolean isUnstaffable = false;
            for (TaskSkill ts : taskSkills) {
                int minProf = ts.getMinimumProficiency();
                List<Integer> profs = workforceProficienciesBySkill.getOrDefault(ts.getSkill().getId(), Collections.emptyList());
                boolean hasQualified = profs.stream().anyMatch(p -> p >= minProf);
                if (!hasQualified) {
                    isUnstaffable = true;
                    break;
                }
            }
            if (isUnstaffable) {
                factors.add(TaskDeliveryRiskFactor.UNASSIGNED_UNSTAFFABLE);
            }

            if (suitableCandidateCount == 0) {
                factors.add(TaskDeliveryRiskFactor.UNASSIGNED_NO_SUITABLE_CANDIDATE);
            } else if (suitableCandidateCount == 1) {
                factors.add(TaskDeliveryRiskFactor.UNASSIGNED_SINGLE_POINT_OF_FAILURE);
            }

            if (task.getPriority() == TaskPriority.CRITICAL || task.getPriority() == TaskPriority.HIGH) {
                factors.add(TaskDeliveryRiskFactor.UNASSIGNED_HIGH_PRIORITY);
            }
        } else {
            if (assigneeDtos.stream().anyMatch(TaskAssigneeStatusDto::isOverloaded)) {
                factors.add(TaskDeliveryRiskFactor.ASSIGNEE_OVERLOADED);
            }

            if (assigneeDtos.stream().anyMatch(a -> !a.isFullyQualified())) {
                factors.add(TaskDeliveryRiskFactor.ASSIGNEE_SKILL_DEFICIENT);
            }

            if (assigneeDtos.stream().anyMatch(a -> !a.isOverloaded() && a.getCurrentActiveHours() >= (capacityThreshold - 5))) {
                factors.add(TaskDeliveryRiskFactor.ASSIGNEE_NEAR_CAPACITY);
            }
        }

        boolean hasOverdue = factors.contains(TaskDeliveryRiskFactor.TASK_OVERDUE);
        boolean hasImminentFactor = factors.contains(TaskDeliveryRiskFactor.DEADLINE_IMMINENT);
        boolean hasUnstaffable = factors.contains(TaskDeliveryRiskFactor.UNASSIGNED_UNSTAFFABLE);
        boolean hasNoCandidates = factors.contains(TaskDeliveryRiskFactor.UNASSIGNED_NO_SUITABLE_CANDIDATE);
        boolean hasSingleCandidate = factors.contains(TaskDeliveryRiskFactor.UNASSIGNED_SINGLE_POINT_OF_FAILURE);
        boolean hasUnassignedHighPriority = factors.contains(TaskDeliveryRiskFactor.UNASSIGNED_HIGH_PRIORITY);
        boolean hasAssigneeOverloaded = factors.contains(TaskDeliveryRiskFactor.ASSIGNEE_OVERLOADED);
        boolean hasAssigneeSkillDeficient = factors.contains(TaskDeliveryRiskFactor.ASSIGNEE_SKILL_DEFICIENT);
        boolean hasAssigneeNearCapacity = factors.contains(TaskDeliveryRiskFactor.ASSIGNEE_NEAR_CAPACITY);

        DeliveryRiskLevel riskLevel;

        boolean isCritical = hasOverdue
                || hasUnstaffable
                || (hasAssigneeOverloaded && hasAssigneeSkillDeficient)
                || (task.getPriority() == TaskPriority.CRITICAL && (hasAssigneeOverloaded || hasNoCandidates || hasImminentFactor));

        if (isCritical) {
            riskLevel = DeliveryRiskLevel.CRITICAL;
        } else {
            boolean isHigh = hasAssigneeSkillDeficient
                    || (hasImminentFactor && hasAssigneeOverloaded)
                    || hasNoCandidates
                    || hasUnassignedHighPriority
                    || (hasSingleCandidate && (task.getPriority() == TaskPriority.HIGH || task.getPriority() == TaskPriority.CRITICAL));

            if (isHigh) {
                riskLevel = DeliveryRiskLevel.HIGH;
            } else {
                boolean isMedium = hasAssigneeOverloaded
                        || hasImminentFactor
                        || hasSingleCandidate
                        || hasAssigneeNearCapacity
                        || (!assigned && suitableCandidateCount >= 2);

                if (isMedium) {
                    riskLevel = DeliveryRiskLevel.MEDIUM;
                } else {
                    riskLevel = DeliveryRiskLevel.LOW;
                }
            }
        }

        return new TaskDeliveryRiskResponse(
                task.getId(),
                task.getTitle(),
                task.getStatus(),
                task.getPriority(),
                dueDate,
                taskEstimatedHours,
                assigned,
                assigneeDtos,
                suitableCandidateCount,
                riskLevel,
                new ArrayList<>(factors)
        );
    }

    static double calculateHealthIndexScore(int totalActiveTasks, int lowRiskTasksCount, int mediumRiskTasksCount) {
        if (totalActiveTasks == 0) {
            return 100.0;
        }
        double raw = ((double) (lowRiskTasksCount + mediumRiskTasksCount) / totalActiveTasks) * 100.0;
        return BigDecimal.valueOf(raw).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    static class WorkforceRiskEvaluationContext {
        final List<Task> activeTasks;
        final List<User> allEmployees;
        final Map<Long, Integer> empActiveHours;
        final Map<Long, List<User>> taskAssigneesMap;
        final Map<Long, List<TaskSkill>> taskSkillsMap;
        final Map<Long, Map<Long, Integer>> employeeProficiencyMap;
        final Map<Long, List<Integer>> workforceProficienciesBySkill;

        WorkforceRiskEvaluationContext(List<Task> activeTasks,
                                       List<User> allEmployees,
                                       Map<Long, Integer> empActiveHours,
                                       Map<Long, List<User>> taskAssigneesMap,
                                       Map<Long, List<TaskSkill>> taskSkillsMap,
                                       Map<Long, Map<Long, Integer>> employeeProficiencyMap,
                                       Map<Long, List<Integer>> workforceProficienciesBySkill) {
            this.activeTasks = activeTasks;
            this.allEmployees = allEmployees;
            this.empActiveHours = empActiveHours;
            this.taskAssigneesMap = taskAssigneesMap;
            this.taskSkillsMap = taskSkillsMap;
            this.employeeProficiencyMap = employeeProficiencyMap;
            this.workforceProficienciesBySkill = workforceProficienciesBySkill;
        }
    }
}
