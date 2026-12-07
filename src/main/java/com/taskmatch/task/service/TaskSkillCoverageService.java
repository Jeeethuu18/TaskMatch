package com.taskmatch.task.service;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.dto.BlockingSkillDto;
import com.taskmatch.task.dto.SkillCoverageDetailResponse;
import com.taskmatch.task.dto.SkillCoverageResponse;
import com.taskmatch.task.dto.SkillCoverageStatus;
import com.taskmatch.task.dto.SkillCoverageSummaryResponse;
import com.taskmatch.task.dto.SkillDemandingTaskDto;
import com.taskmatch.task.dto.SkillSupplyingEmployeeDto;
import com.taskmatch.task.dto.UnstaffableTaskResponse;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TaskSkillCoverageService {

    private final TaskRepository taskRepository;
    private final TaskSkillRepository taskSkillRepository;
    private final SkillRepository skillRepository;
    private final UserRepository userRepository;
    private final UserSkillRepository userSkillRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;

    public TaskSkillCoverageService(TaskRepository taskRepository,
                                    TaskSkillRepository taskSkillRepository,
                                    SkillRepository skillRepository,
                                    UserRepository userRepository,
                                    UserSkillRepository userSkillRepository,
                                    TaskAssignmentRepository taskAssignmentRepository) {
        this.taskRepository = taskRepository;
        this.taskSkillRepository = taskSkillRepository;
        this.skillRepository = skillRepository;
        this.userRepository = userRepository;
        this.userSkillRepository = userSkillRepository;
        this.taskAssignmentRepository = taskAssignmentRepository;
    }

    @Transactional(readOnly = true)
    public List<SkillCoverageResponse> getSkillCoverage(int capacityThreshold, SkillCoverageStatus coverageStatusFilter) {
        if (capacityThreshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }

        WorkforceCoverageContext context = buildWorkforceCoverageContext(capacityThreshold);

        List<SkillCoverageResponse> responses = new ArrayList<>();
        for (Map.Entry<Long, List<TaskSkill>> entry : context.taskSkillsBySkillId.entrySet()) {
            Long skillId = entry.getKey();
            List<TaskSkill> demandsForSkill = entry.getValue();
            Skill skill = demandsForSkill.get(0).getSkill();

            SkillCoverageResponse response = calculateSkillCoverage(skill, demandsForSkill, context, capacityThreshold);

            if (coverageStatusFilter == null || response.getCoverageStatus() == coverageStatusFilter) {
                responses.add(response);
            }
        }

        Comparator<SkillCoverageResponse> coverageComparator = Comparator
                .comparing(SkillCoverageResponse::getCoverageStatus)
                .thenComparing(Comparator.comparing(SkillCoverageResponse::getDemandedTaskCount).reversed())
                .thenComparing(Comparator.comparing(SkillCoverageResponse::getDemandedEstimatedHours).reversed())
                .thenComparing(SkillCoverageResponse::getSkillName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(SkillCoverageResponse::getSkillId);

        responses.sort(coverageComparator);
        return responses;
    }

    @Transactional(readOnly = true)
    public SkillCoverageSummaryResponse getSkillCoverageSummary(int capacityThreshold) {
        if (capacityThreshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }

        WorkforceCoverageContext context = buildWorkforceCoverageContext(capacityThreshold);

        int totalActiveTasks = context.activeTasks.size();

        Set<Long> tasksWithSkills = context.activeTaskSkills.stream()
                .map(ts -> ts.getTask().getId())
                .collect(Collectors.toSet());
        int totalActiveTasksWithSkills = tasksWithSkills.size();

        int fullyCoveredCount = 0;
        int capacityConstrainedCount = 0;
        int skillDeficientCount = 0;
        int uncoveredCount = 0;

        for (Map.Entry<Long, List<TaskSkill>> entry : context.taskSkillsBySkillId.entrySet()) {
            Long skillId = entry.getKey();
            List<TaskSkill> demandsForSkill = entry.getValue();
            Skill skill = demandsForSkill.get(0).getSkill();

            SkillCoverageResponse response = calculateSkillCoverage(skill, demandsForSkill, context, capacityThreshold);
            switch (response.getCoverageStatus()) {
                case FULL_COVERAGE -> fullyCoveredCount++;
                case CAPACITY_CONSTRAINED -> capacityConstrainedCount++;
                case SKILL_DEFICIENT -> skillDeficientCount++;
                case UNCOVERED -> uncoveredCount++;
            }
        }

        int totalUniqueSkillsDemanded = context.taskSkillsBySkillId.size();

        // Calculate unstaffable tasks count
        int unstaffableTasksCount = 0;
        for (Task task : context.activeTasks) {
            List<TaskSkill> reqs = context.taskSkillsByTaskId.getOrDefault(task.getId(), Collections.emptyList());
            if (reqs.isEmpty()) {
                continue;
            }
            boolean isUnstaffable = false;
            for (TaskSkill ts : reqs) {
                Long sId = ts.getSkill().getId();
                int minProf = ts.getMinimumProficiency();
                List<UserSkill> supplying = context.userSkillsBySkillId.getOrDefault(sId, Collections.emptyList());
                boolean hasQualifiedSupplier = supplying.stream().anyMatch(us -> us.getProficiency() >= minProf);
                if (!hasQualifiedSupplier) {
                    isUnstaffable = true;
                    break;
                }
            }
            if (isUnstaffable) {
                unstaffableTasksCount++;
            }
        }

        double unstaffableTasksPercentage = 0.0;
        if (totalActiveTasks > 0) {
            double rawPercentage = ((double) unstaffableTasksCount / totalActiveTasks) * 100.0;
            unstaffableTasksPercentage = BigDecimal.valueOf(rawPercentage)
                    .setScale(2, RoundingMode.HALF_UP)
                    .doubleValue();
        }

        return new SkillCoverageSummaryResponse(
                totalActiveTasks,
                totalActiveTasksWithSkills,
                totalUniqueSkillsDemanded,
                fullyCoveredCount,
                capacityConstrainedCount,
                skillDeficientCount,
                uncoveredCount,
                unstaffableTasksCount,
                unstaffableTasksPercentage
        );
    }

    @Transactional(readOnly = true)
    public SkillCoverageDetailResponse getSkillCoverageDetail(Long skillId, int capacityThreshold) {
        if (skillId == null) {
            throw new IllegalArgumentException("Skill ID must not be null");
        }
        if (capacityThreshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }

        Skill skill = skillRepository.findById(skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found with ID: " + skillId));

        WorkforceCoverageContext context = buildWorkforceCoverageContext(capacityThreshold);

        List<TaskSkill> demandsForSkill = context.taskSkillsBySkillId.getOrDefault(skillId, Collections.emptyList());

        List<SkillDemandingTaskDto> demandingTasks = new ArrayList<>();
        if (!demandsForSkill.isEmpty()) {
            for (TaskSkill ts : demandsForSkill) {
                Task t = ts.getTask();
                boolean currentlyAssigned = context.assignedActiveTaskIds.contains(t.getId());
                demandingTasks.add(new SkillDemandingTaskDto(
                        t.getId(),
                        t.getTitle(),
                        t.getStatus(),
                        t.getPriority(),
                        t.getDueDate(),
                        t.getEstimatedHours() != null ? t.getEstimatedHours() : 0,
                        ts.getMinimumProficiency(),
                        currentlyAssigned
                ));
            }

            Comparator<SkillDemandingTaskDto> taskComparator = Comparator
                    .comparing((SkillDemandingTaskDto dto) -> dto.getTaskPriority() != null ? dto.getTaskPriority().ordinal() : -1, Comparator.reverseOrder())
                    .thenComparing(SkillDemandingTaskDto::getTaskDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(SkillDemandingTaskDto::getTaskId);

            demandingTasks.sort(taskComparator);
        }

        List<UserSkill> supplyingUserSkills = context.userSkillsBySkillId.getOrDefault(skillId, Collections.emptyList());
        List<SkillSupplyingEmployeeDto> supplyingEmployees = new ArrayList<>();

        for (UserSkill us : supplyingUserSkills) {
            User emp = us.getUser();
            int prof = us.getProficiency();
            boolean meetsRequirement = !demandsForSkill.isEmpty()
                    && demandsForSkill.stream().anyMatch(ts -> prof >= ts.getMinimumProficiency());

            int activeHours = context.empActiveHours.getOrDefault(emp.getId(), 0);
            int remainingCapacity = Math.max(0, capacityThreshold - activeHours);
            boolean overloaded = activeHours > capacityThreshold;

            supplyingEmployees.add(new SkillSupplyingEmployeeDto(
                    emp.getId(),
                    emp.getEmail(),
                    prof,
                    meetsRequirement,
                    activeHours,
                    remainingCapacity,
                    overloaded
            ));
        }

        Comparator<SkillSupplyingEmployeeDto> empComparator = Comparator
                .comparing(SkillSupplyingEmployeeDto::isMeetsRequirement, Comparator.reverseOrder())
                .thenComparing(SkillSupplyingEmployeeDto::getProficiency, Comparator.reverseOrder())
                .thenComparing(SkillSupplyingEmployeeDto::isCurrentlyOverloaded)
                .thenComparing(SkillSupplyingEmployeeDto::getRemainingCapacityHours, Comparator.reverseOrder())
                .thenComparing(SkillSupplyingEmployeeDto::getEmployeeId);

        supplyingEmployees.sort(empComparator);

        SkillCoverageResponse baseCoverage = calculateSkillCoverage(skill, demandsForSkill, context, capacityThreshold);

        return new SkillCoverageDetailResponse(
                skill.getId(),
                skill.getName(),
                baseCoverage.getDemandedTaskCount(),
                baseCoverage.getDemandedEstimatedHours(),
                baseCoverage.getMinProficiencyDemanded(),
                baseCoverage.getMaxProficiencyDemanded(),
                baseCoverage.getTotalSkilledEmployeesCount(),
                baseCoverage.getQualifiedEmployeesCount(),
                baseCoverage.getAvailableQualifiedEmployeesCount(),
                baseCoverage.getTotalAvailableCapacityHours(),
                baseCoverage.getCoverageStatus(),
                demandingTasks,
                supplyingEmployees
        );
    }

    @Transactional(readOnly = true)
    public List<UnstaffableTaskResponse> getUnstaffableTasks(TaskPriority priorityFilter) {
        WorkforceCoverageContext context = buildWorkforceCoverageContext(40);

        List<UnstaffableTaskResponse> unstaffableTasks = new ArrayList<>();

        for (Task task : context.activeTasks) {
            if (priorityFilter != null && task.getPriority() != priorityFilter) {
                continue;
            }

            List<TaskSkill> taskReqs = context.taskSkillsByTaskId.getOrDefault(task.getId(), Collections.emptyList());
            if (taskReqs.isEmpty()) {
                continue;
            }

            List<BlockingSkillDto> blockingSkills = new ArrayList<>();
            for (TaskSkill ts : taskReqs) {
                Long skillId = ts.getSkill().getId();
                int minProf = ts.getMinimumProficiency();

                List<UserSkill> suppliers = context.userSkillsBySkillId.getOrDefault(skillId, Collections.emptyList());
                boolean hasQualifiedSupplier = suppliers.stream().anyMatch(us -> us.getProficiency() >= minProf);

                if (!hasQualifiedSupplier) {
                    SkillCoverageStatus blockReason = suppliers.isEmpty()
                            ? SkillCoverageStatus.UNCOVERED
                            : SkillCoverageStatus.SKILL_DEFICIENT;

                    int highestProficiency = suppliers.stream()
                            .mapToInt(UserSkill::getProficiency)
                            .max()
                            .orElse(0);

                    blockingSkills.add(new BlockingSkillDto(
                            skillId,
                            ts.getSkill().getName(),
                            minProf,
                            blockReason,
                            highestProficiency
                    ));
                }
            }

            if (!blockingSkills.isEmpty()) {
                blockingSkills.sort(Comparator
                        .comparing(BlockingSkillDto::getBlockReason)
                        .thenComparing(BlockingSkillDto::getSkillName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(BlockingSkillDto::getSkillId));

                boolean assigned = context.assignedActiveTaskIds.contains(task.getId());
                unstaffableTasks.add(new UnstaffableTaskResponse(
                        task.getId(),
                        task.getTitle(),
                        task.getStatus(),
                        task.getPriority(),
                        task.getDueDate(),
                        task.getEstimatedHours() != null ? task.getEstimatedHours() : 0,
                        assigned,
                        blockingSkills
                ));
            }
        }

        Comparator<UnstaffableTaskResponse> unstaffableComparator = Comparator
                .comparing((UnstaffableTaskResponse r) -> r.getTaskPriority() != null ? r.getTaskPriority().ordinal() : -1, Comparator.reverseOrder())
                .thenComparing(UnstaffableTaskResponse::getTaskDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(Comparator.comparing(UnstaffableTaskResponse::getEstimatedHours).reversed())
                .thenComparing(UnstaffableTaskResponse::getTaskId);

        unstaffableTasks.sort(unstaffableComparator);
        return unstaffableTasks;
    }

    private SkillCoverageResponse calculateSkillCoverage(Skill skill,
                                                          List<TaskSkill> demandsForSkill,
                                                          WorkforceCoverageContext context,
                                                          int capacityThreshold) {
        if (demandsForSkill.isEmpty()) {
            List<UserSkill> suppliers = context.userSkillsBySkillId.getOrDefault(skill.getId(), Collections.emptyList());
            int skilledCount = suppliers.size();
            SkillCoverageStatus status = (skilledCount == 0)
                    ? SkillCoverageStatus.UNCOVERED
                    : SkillCoverageStatus.SKILL_DEFICIENT;

            return new SkillCoverageResponse(
                    skill.getId(),
                    skill.getName(),
                    0,
                    0,
                    0,
                    0,
                    skilledCount,
                    0,
                    0,
                    0,
                    status
            );
        }

        Map<Long, Task> demandingTasksMap = new HashMap<>();
        for (TaskSkill ts : demandsForSkill) {
            demandingTasksMap.put(ts.getTask().getId(), ts.getTask());
        }
        int demandedTaskCount = demandingTasksMap.size();
        int demandedEstimatedHours = demandingTasksMap.values().stream()
                .mapToInt(t -> t.getEstimatedHours() != null ? t.getEstimatedHours() : 0)
                .sum();

        int minProf = demandsForSkill.stream().mapToInt(TaskSkill::getMinimumProficiency).min().orElse(0);
        int maxProf = demandsForSkill.stream().mapToInt(TaskSkill::getMinimumProficiency).max().orElse(0);

        List<UserSkill> supplyingUserSkills = context.userSkillsBySkillId.getOrDefault(skill.getId(), Collections.emptyList());

        int totalSkilledEmployeesCount = supplyingUserSkills.size();
        Set<Long> qualifiedEmployeeIds = new HashSet<>();
        Set<Long> availableQualifiedEmployeeIds = new HashSet<>();
        int totalAvailableCapacityHours = 0;

        for (UserSkill us : supplyingUserSkills) {
            User emp = us.getUser();
            int prof = us.getProficiency();

            boolean qualifies = demandsForSkill.stream().anyMatch(ts -> prof >= ts.getMinimumProficiency());
            if (qualifies) {
                qualifiedEmployeeIds.add(emp.getId());
                int activeHours = context.empActiveHours.getOrDefault(emp.getId(), 0);
                if (activeHours <= capacityThreshold) {
                    availableQualifiedEmployeeIds.add(emp.getId());
                }
                totalAvailableCapacityHours += Math.max(0, capacityThreshold - activeHours);
            }
        }

        int qualifiedEmployeesCount = qualifiedEmployeeIds.size();
        int availableQualifiedEmployeesCount = availableQualifiedEmployeeIds.size();

        SkillCoverageStatus coverageStatus;
        if (totalSkilledEmployeesCount == 0) {
            coverageStatus = SkillCoverageStatus.UNCOVERED;
        } else if (qualifiedEmployeesCount == 0) {
            coverageStatus = SkillCoverageStatus.SKILL_DEFICIENT;
        } else if (availableQualifiedEmployeesCount == 0) {
            coverageStatus = SkillCoverageStatus.CAPACITY_CONSTRAINED;
        } else {
            coverageStatus = SkillCoverageStatus.FULL_COVERAGE;
        }

        return new SkillCoverageResponse(
                skill.getId(),
                skill.getName(),
                demandedTaskCount,
                demandedEstimatedHours,
                minProf,
                maxProf,
                totalSkilledEmployeesCount,
                qualifiedEmployeesCount,
                availableQualifiedEmployeesCount,
                totalAvailableCapacityHours,
                coverageStatus
        );
    }

    private WorkforceCoverageContext buildWorkforceCoverageContext(int capacityThreshold) {
        List<Task> todoTasks = taskRepository.findByStatus(TaskStatus.TODO);
        List<Task> inProgressTasks = taskRepository.findByStatus(TaskStatus.IN_PROGRESS);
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
        Set<Long> assignedActiveTaskIds = activeTaskAssignments.stream()
                .map(ta -> ta.getTask().getId())
                .collect(Collectors.toSet());

        List<TaskSkill> activeTaskSkills = activeTaskIds.isEmpty()
                ? Collections.emptyList()
                : taskSkillRepository.findByTaskIdIn(activeTaskIds);

        Map<Long, List<TaskSkill>> taskSkillsBySkillId = activeTaskSkills.stream()
                .collect(Collectors.groupingBy(ts -> ts.getSkill().getId()));

        Map<Long, List<TaskSkill>> taskSkillsByTaskId = activeTaskSkills.stream()
                .collect(Collectors.groupingBy(ts -> ts.getTask().getId()));

        List<UserSkill> employeeSkills = employeeIds.isEmpty()
                ? Collections.emptyList()
                : userSkillRepository.findByUserIdIn(employeeIds);

        Map<Long, List<UserSkill>> userSkillsBySkillId = employeeSkills.stream()
                .collect(Collectors.groupingBy(us -> us.getSkill().getId()));

        return new WorkforceCoverageContext(
                activeTasks,
                employees,
                empActiveHours,
                assignedActiveTaskIds,
                activeTaskSkills,
                taskSkillsBySkillId,
                taskSkillsByTaskId,
                userSkillsBySkillId
        );
    }

    private static class WorkforceCoverageContext {
        final List<Task> activeTasks;
        final List<User> employees;
        final Map<Long, Integer> empActiveHours;
        final Set<Long> assignedActiveTaskIds;
        final List<TaskSkill> activeTaskSkills;
        final Map<Long, List<TaskSkill>> taskSkillsBySkillId;
        final Map<Long, List<TaskSkill>> taskSkillsByTaskId;
        final Map<Long, List<UserSkill>> userSkillsBySkillId;

        WorkforceCoverageContext(List<Task> activeTasks,
                                 List<User> employees,
                                 Map<Long, Integer> empActiveHours,
                                 Set<Long> assignedActiveTaskIds,
                                 List<TaskSkill> activeTaskSkills,
                                 Map<Long, List<TaskSkill>> taskSkillsBySkillId,
                                 Map<Long, List<TaskSkill>> taskSkillsByTaskId,
                                 Map<Long, List<UserSkill>> userSkillsBySkillId) {
            this.activeTasks = activeTasks;
            this.employees = employees;
            this.empActiveHours = empActiveHours;
            this.assignedActiveTaskIds = assignedActiveTaskIds;
            this.activeTaskSkills = activeTaskSkills;
            this.taskSkillsBySkillId = taskSkillsBySkillId;
            this.taskSkillsByTaskId = taskSkillsByTaskId;
            this.userSkillsBySkillId = userSkillsBySkillId;
        }
    }
}
