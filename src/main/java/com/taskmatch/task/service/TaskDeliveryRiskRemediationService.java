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
import com.taskmatch.task.dto.RemediationFeasibility;
import com.taskmatch.task.dto.RiskRemediationOptionDto;
import com.taskmatch.task.dto.RiskRemediationStrategy;
import com.taskmatch.task.dto.TaskDeliveryRiskFactor;
import com.taskmatch.task.dto.TaskDeliveryRiskResponse;
import com.taskmatch.task.dto.TaskRemediationSimulationResponse;
import com.taskmatch.task.dto.TaskRiskRemediationPlanResponse;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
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
import java.util.stream.Collectors;

@Service
public class TaskDeliveryRiskRemediationService {

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;
    private final TaskSkillRepository taskSkillRepository;
    private final UserSkillRepository userSkillRepository;
    private final TaskDeliveryRiskService taskDeliveryRiskService;

    private final Comparator<TaskRiskRemediationPlanResponse> planComparator = Comparator
            .comparing(TaskRiskRemediationPlanResponse::getCurrentRiskLevel)
            .thenComparing(TaskRiskRemediationPlanResponse::getFeasibility)
            .thenComparing((TaskRiskRemediationPlanResponse p) -> p.getPriority() != null ? p.getPriority().ordinal() : -1, Comparator.reverseOrder())
            .thenComparing(TaskRiskRemediationPlanResponse::getDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(TaskRiskRemediationPlanResponse::getTaskId, Comparator.nullsLast(Comparator.naturalOrder()));

    private final Comparator<RiskRemediationOptionDto> optionComparator = Comparator
            .comparing((RiskRemediationOptionDto o) -> o.getProjectedTaskRisk() != null ? o.getProjectedTaskRisk().ordinal() : -1, Comparator.reverseOrder())
            .thenComparing((RiskRemediationOptionDto o) -> o.getStrategy() != null ? o.getStrategy().ordinal() : 99)
            .thenComparing(RiskRemediationOptionDto::isEmployeeProjectedOverloaded)
            .thenComparing(RiskRemediationOptionDto::isEmployeeFullyQualified, Comparator.reverseOrder())
            .thenComparing(RiskRemediationOptionDto::getEmployeeProjectedHours)
            .thenComparing(RiskRemediationOptionDto::getRecommendedEmployeeId, Comparator.nullsLast(Comparator.naturalOrder()));

    public TaskDeliveryRiskRemediationService(TaskRepository taskRepository,
                                             UserRepository userRepository,
                                             TaskAssignmentRepository taskAssignmentRepository,
                                             TaskSkillRepository taskSkillRepository,
                                             UserSkillRepository userSkillRepository,
                                             TaskDeliveryRiskService taskDeliveryRiskService) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.taskAssignmentRepository = taskAssignmentRepository;
        this.taskSkillRepository = taskSkillRepository;
        this.userSkillRepository = userSkillRepository;
        this.taskDeliveryRiskService = taskDeliveryRiskService;
    }

    @Transactional(readOnly = true)
    public List<TaskRiskRemediationPlanResponse> getRemediationPlans(DeliveryRiskLevel riskLevelFilter,
                                                                    RiskRemediationStrategy strategyFilter,
                                                                    int capacityThreshold,
                                                                    int imminentDueDays,
                                                                    int maxOptionsPerTask) {
        if (capacityThreshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }
        if (imminentDueDays < 1) {
            throw new IllegalArgumentException("Imminent due days must be at least 1");
        }
        if (maxOptionsPerTask < 1) {
            throw new IllegalArgumentException("Max options per task must be at least 1");
        }

        TaskDeliveryRiskService.WorkforceRiskEvaluationContext context = taskDeliveryRiskService.buildRiskEvaluationContext(capacityThreshold);
        if (context.activeTasks.isEmpty()) {
            return Collections.emptyList();
        }

        LocalDate today = LocalDate.now();
        List<TaskRiskRemediationPlanResponse> plans = new ArrayList<>();

        for (Task task : context.activeTasks) {
            TaskDeliveryRiskResponse riskResponse = taskDeliveryRiskService.evaluateTaskRisk(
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

            // Filter at-risk tasks
            if (riskLevelFilter != null) {
                if (riskResponse.getRiskLevel() != riskLevelFilter) {
                    continue;
                }
            } else {
                // Default: at-risk tasks only (CRITICAL, HIGH, MEDIUM)
                if (riskResponse.getRiskLevel() == DeliveryRiskLevel.LOW) {
                    continue;
                }
            }

            TaskRiskRemediationPlanResponse plan = buildPlanForTask(task, riskResponse, context, capacityThreshold, imminentDueDays, maxOptionsPerTask, today);

            if (strategyFilter != null && plan.getPrimaryStrategy() != strategyFilter) {
                continue;
            }

            plans.add(plan);
        }

        plans.sort(planComparator);
        return plans;
    }

    @Transactional(readOnly = true)
    public TaskRiskRemediationPlanResponse getTaskRemediationPlan(Long taskId,
                                                                 int capacityThreshold,
                                                                 int imminentDueDays,
                                                                 int maxOptionsPerTask) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (capacityThreshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }
        if (imminentDueDays < 1) {
            throw new IllegalArgumentException("Imminent due days must be at least 1");
        }
        if (maxOptionsPerTask < 1) {
            throw new IllegalArgumentException("Max options per task must be at least 1");
        }

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));

        if (task.getStatus() != TaskStatus.TODO && task.getStatus() != TaskStatus.IN_PROGRESS) {
            throw new IllegalArgumentException("Task is not active (status: " + task.getStatus() + "). Delivery risk remediation only applies to TODO or IN_PROGRESS tasks.");
        }

        TaskDeliveryRiskService.WorkforceRiskEvaluationContext context = taskDeliveryRiskService.buildRiskEvaluationContext(capacityThreshold);
        LocalDate today = LocalDate.now();

        TaskDeliveryRiskResponse riskResponse = taskDeliveryRiskService.evaluateTaskRisk(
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

        return buildPlanForTask(task, riskResponse, context, capacityThreshold, imminentDueDays, maxOptionsPerTask, today);
    }

    @Transactional(readOnly = true)
    public TaskRemediationSimulationResponse simulateStaffingRemediation(Long taskId,
                                                                        Long targetEmployeeId,
                                                                        Long sourceEmployeeId,
                                                                        int capacityThreshold,
                                                                        int imminentDueDays) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (targetEmployeeId == null) {
            throw new IllegalArgumentException("Target employee ID must not be null");
        }
        if (capacityThreshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }
        if (imminentDueDays < 1) {
            throw new IllegalArgumentException("Imminent due days must be at least 1");
        }

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));

        if (task.getStatus() != TaskStatus.TODO && task.getStatus() != TaskStatus.IN_PROGRESS) {
            throw new IllegalArgumentException("Task is not active (status: " + task.getStatus() + "). Delivery risk simulation only applies to TODO or IN_PROGRESS tasks.");
        }

        User targetEmployee = userRepository.findById(targetEmployeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Target employee not found with ID: " + targetEmployeeId));

        if (targetEmployee.getRole() != Role.EMPLOYEE) {
            throw new IllegalArgumentException("Target user must have EMPLOYEE role");
        }

        TaskDeliveryRiskService.WorkforceRiskEvaluationContext context = taskDeliveryRiskService.buildRiskEvaluationContext(capacityThreshold);
        List<User> currentAssignees = context.taskAssigneesMap.getOrDefault(task.getId(), Collections.emptyList());

        User sourceEmployee = null;
        if (sourceEmployeeId != null) {
            if (targetEmployeeId.equals(sourceEmployeeId)) {
                throw new IllegalArgumentException("Target employee cannot be the same as the source employee");
            }
            sourceEmployee = currentAssignees.stream()
                    .filter(u -> u.getId().equals(sourceEmployeeId))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Source employee with ID " + sourceEmployeeId + " is not currently assigned to task " + taskId));
        } else {
            // sourceEmployeeId omitted
            if (currentAssignees.size() == 1) {
                sourceEmployee = currentAssignees.get(0);
                if (targetEmployeeId.equals(sourceEmployee.getId())) {
                    throw new IllegalArgumentException("Target employee cannot be the same as the source employee");
                }
            } else if (currentAssignees.size() > 1) {
                throw new IllegalArgumentException("Task has multiple assignees; sourceEmployeeId must be specified explicitly");
            }
            // If currentAssignees is empty, sourceEmployee remains null (unassigned task)
        }

        LocalDate today = LocalDate.now();
        List<TaskSkill> taskSkills = context.taskSkillsMap.getOrDefault(task.getId(), Collections.emptyList());

        // Baseline task risk evaluation
        TaskDeliveryRiskResponse baselineTaskRisk = taskDeliveryRiskService.evaluateTaskRisk(
                task,
                currentAssignees,
                taskSkills,
                context.allEmployees,
                context.empActiveHours,
                context.employeeProficiencyMap,
                context.workforceProficienciesBySkill,
                capacityThreshold,
                imminentDueDays,
                today
        );

        int taskEstimatedHours = task.getEstimatedHours() != null ? task.getEstimatedHours() : 0;

        // Target employee metrics
        int targetBaselineHours = context.empActiveHours.getOrDefault(targetEmployeeId, 0);
        int targetSimulatedHours = targetBaselineHours + taskEstimatedHours;
        boolean targetSimulatedOverloaded = targetSimulatedHours > capacityThreshold;
        boolean targetSimulatedNearCapacity = !targetSimulatedOverloaded && targetSimulatedHours >= (capacityThreshold - 5);

        Map<Long, Integer> targetProfMap = context.employeeProficiencyMap.getOrDefault(targetEmployeeId, Collections.emptyMap());
        boolean targetFullyQualified = taskSkills.stream()
                .allMatch(ts -> targetProfMap.getOrDefault(ts.getSkill().getId(), 0) >= ts.getMinimumProficiency());

        // Source employee metrics
        Integer sourceBaselineHours = null;
        Integer sourceSimulatedHours = null;
        Boolean sourceOverloadRelieved = null;
        String sourceEmployeeEmail = null;

        if (sourceEmployee != null) {
            sourceEmployeeEmail = sourceEmployee.getEmail();
            sourceBaselineHours = context.empActiveHours.getOrDefault(sourceEmployee.getId(), 0);
            sourceSimulatedHours = Math.max(0, sourceBaselineHours - taskEstimatedHours);
            sourceOverloadRelieved = (sourceBaselineHours > capacityThreshold && sourceSimulatedHours <= capacityThreshold);
        }

        // Simulated assignees
        List<User> simulatedAssignees = new ArrayList<>(currentAssignees);
        if (sourceEmployee != null) {
            final Long sId = sourceEmployee.getId();
            simulatedAssignees.removeIf(u -> u.getId().equals(sId));
        }
        if (simulatedAssignees.stream().noneMatch(u -> u.getId().equals(targetEmployeeId))) {
            simulatedAssignees.add(targetEmployee);
        }

        // Simulated employee active hours
        Map<Long, Integer> simulatedEmpActiveHours = new HashMap<>(context.empActiveHours);
        simulatedEmpActiveHours.put(targetEmployeeId, targetSimulatedHours);
        if (sourceEmployee != null) {
            simulatedEmpActiveHours.put(sourceEmployee.getId(), sourceSimulatedHours);
        }

        // Simulated task risk
        TaskDeliveryRiskResponse simulatedTaskRisk = taskDeliveryRiskService.evaluateTaskRisk(
                task,
                simulatedAssignees,
                taskSkills,
                context.allEmployees,
                simulatedEmpActiveHours,
                context.employeeProficiencyMap,
                context.workforceProficienciesBySkill,
                capacityThreshold,
                imminentDueDays,
                today
        );

        DeliveryRiskLevel baselineRiskLevel = baselineTaskRisk.getRiskLevel();
        DeliveryRiskLevel simulatedRiskLevel = simulatedTaskRisk.getRiskLevel();
        boolean riskReduced = simulatedRiskLevel.ordinal() > baselineRiskLevel.ordinal();

        // Baseline portfolio health
        int baselineLowRisk = 0;
        int baselineMedRisk = 0;
        for (Task t : context.activeTasks) {
            TaskDeliveryRiskResponse r = taskDeliveryRiskService.evaluateTaskRisk(
                    t,
                    context.taskAssigneesMap.getOrDefault(t.getId(), Collections.emptyList()),
                    context.taskSkillsMap.getOrDefault(t.getId(), Collections.emptyList()),
                    context.allEmployees,
                    context.empActiveHours,
                    context.employeeProficiencyMap,
                    context.workforceProficienciesBySkill,
                    capacityThreshold,
                    imminentDueDays,
                    today
            );
            if (r.getRiskLevel() == DeliveryRiskLevel.LOW) {
                baselineLowRisk++;
            } else if (r.getRiskLevel() == DeliveryRiskLevel.MEDIUM) {
                baselineMedRisk++;
            }
        }
        double baselinePortfolioHealthScore = TaskDeliveryRiskService.calculateHealthIndexScore(context.activeTasks.size(), baselineLowRisk, baselineMedRisk);

        // Simulated portfolio health
        int simulatedLowRisk = 0;
        int simulatedMedRisk = 0;
        for (Task t : context.activeTasks) {
            if (t.getId().equals(task.getId())) {
                if (simulatedRiskLevel == DeliveryRiskLevel.LOW) {
                    simulatedLowRisk++;
                } else if (simulatedRiskLevel == DeliveryRiskLevel.MEDIUM) {
                    simulatedMedRisk++;
                }
            } else {
                TaskDeliveryRiskResponse r = taskDeliveryRiskService.evaluateTaskRisk(
                        t,
                        context.taskAssigneesMap.getOrDefault(t.getId(), Collections.emptyList()),
                        context.taskSkillsMap.getOrDefault(t.getId(), Collections.emptyList()),
                        context.allEmployees,
                        simulatedEmpActiveHours,
                        context.employeeProficiencyMap,
                        context.workforceProficienciesBySkill,
                        capacityThreshold,
                        imminentDueDays,
                        today
                );
                if (r.getRiskLevel() == DeliveryRiskLevel.LOW) {
                    simulatedLowRisk++;
                } else if (r.getRiskLevel() == DeliveryRiskLevel.MEDIUM) {
                    simulatedMedRisk++;
                }
            }
        }
        double simulatedPortfolioHealthScore = TaskDeliveryRiskService.calculateHealthIndexScore(context.activeTasks.size(), simulatedLowRisk, simulatedMedRisk);
        double portfolioHealthScoreDelta = BigDecimal.valueOf(simulatedPortfolioHealthScore - baselinePortfolioHealthScore)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();

        return new TaskRemediationSimulationResponse(
                task.getId(),
                task.getTitle(),
                taskEstimatedHours,
                baselineRiskLevel,
                baselineTaskRisk.getRiskFactors(),
                simulatedRiskLevel,
                simulatedTaskRisk.getRiskFactors(),
                riskReduced,
                targetEmployeeId,
                targetEmployee.getEmail(),
                targetBaselineHours,
                targetSimulatedHours,
                targetSimulatedOverloaded,
                targetSimulatedNearCapacity,
                targetFullyQualified,
                sourceEmployee != null ? sourceEmployee.getId() : null,
                sourceEmployeeEmail,
                sourceBaselineHours,
                sourceSimulatedHours,
                sourceOverloadRelieved,
                baselinePortfolioHealthScore,
                simulatedPortfolioHealthScore,
                portfolioHealthScoreDelta
        );
    }

    private TaskRiskRemediationPlanResponse buildPlanForTask(Task task,
                                                            TaskDeliveryRiskResponse riskResponse,
                                                            TaskDeliveryRiskService.WorkforceRiskEvaluationContext context,
                                                            int capacityThreshold,
                                                            int imminentDueDays,
                                                            int maxOptionsPerTask,
                                                            LocalDate today) {
        DeliveryRiskLevel currentRiskLevel = riskResponse.getRiskLevel();
        List<TaskDeliveryRiskFactor> factors = riskResponse.getRiskFactors();
        int taskHours = task.getEstimatedHours() != null ? task.getEstimatedHours() : 0;
        List<TaskSkill> taskSkills = context.taskSkillsMap.getOrDefault(task.getId(), Collections.emptyList());
        List<User> currentAssignees = context.taskAssigneesMap.getOrDefault(task.getId(), Collections.emptyList());
        Set<Long> assignedEmployeeIds = currentAssignees.stream().map(User::getId).collect(Collectors.toSet());

        if (currentRiskLevel == DeliveryRiskLevel.LOW) {
            return new TaskRiskRemediationPlanResponse(
                    task.getId(),
                    task.getTitle(),
                    task.getPriority(),
                    task.getStatus(),
                    task.getDueDate(),
                    taskHours,
                    riskResponse.isAssigned(),
                    currentRiskLevel,
                    factors,
                    null,
                    RemediationFeasibility.IMMEDIATE_ACTION_AVAILABLE,
                    DeliveryRiskLevel.LOW,
                    Collections.emptyList()
            );
        }

        List<RiskRemediationOptionDto> options = new ArrayList<>();

        boolean hasOverdue = factors.contains(TaskDeliveryRiskFactor.TASK_OVERDUE);
        boolean hasImminent = factors.contains(TaskDeliveryRiskFactor.DEADLINE_IMMINENT);
        boolean hasUnstaffable = factors.contains(TaskDeliveryRiskFactor.UNASSIGNED_UNSTAFFABLE);
        boolean hasNoCandidates = factors.contains(TaskDeliveryRiskFactor.UNASSIGNED_NO_SUITABLE_CANDIDATE);
        boolean hasSPOF = factors.contains(TaskDeliveryRiskFactor.UNASSIGNED_SINGLE_POINT_OF_FAILURE);
        boolean hasOverloaded = factors.contains(TaskDeliveryRiskFactor.ASSIGNEE_OVERLOADED);
        boolean hasSkillDeficient = factors.contains(TaskDeliveryRiskFactor.ASSIGNEE_SKILL_DEFICIENT);

        // 1. REASSIGN_TO_QUALIFIED_CANDIDATE or ASSIGN_AVAILABLE_CANDIDATE
        for (User emp : context.allEmployees) {
            if (assignedEmployeeIds.contains(emp.getId())) {
                continue;
            }

            int curHours = context.empActiveHours.getOrDefault(emp.getId(), 0);
            int projHours = curHours + taskHours;
            boolean projOverloaded = projHours > capacityThreshold;

            Map<Long, Integer> profMap = context.employeeProficiencyMap.getOrDefault(emp.getId(), Collections.emptyMap());
            int deficientCount = 0;
            for (TaskSkill ts : taskSkills) {
                if (profMap.getOrDefault(ts.getSkill().getId(), 0) < ts.getMinimumProficiency()) {
                    deficientCount++;
                }
            }
            boolean fullyQualified = (deficientCount == 0);

            if (fullyQualified && !projOverloaded) {
                RiskRemediationStrategy strat = riskResponse.isAssigned()
                        ? RiskRemediationStrategy.REASSIGN_TO_QUALIFIED_CANDIDATE
                        : RiskRemediationStrategy.ASSIGN_AVAILABLE_CANDIDATE;

                String desc = (strat == RiskRemediationStrategy.REASSIGN_TO_QUALIFIED_CANDIDATE)
                        ? "Reassign task to qualified and available employee " + emp.getEmail()
                        : "Assign task to qualified and available candidate " + emp.getEmail();

                DeliveryRiskLevel projTaskRisk;
                if (hasOverdue) {
                    projTaskRisk = DeliveryRiskLevel.CRITICAL;
                } else if (hasImminent || projHours >= (capacityThreshold - 5)) {
                    projTaskRisk = DeliveryRiskLevel.MEDIUM;
                } else {
                    projTaskRisk = DeliveryRiskLevel.LOW;
                }

                Double delta = calculateOptionHealthDelta(task, emp, currentAssignees, projTaskRisk, currentRiskLevel, context, capacityThreshold, imminentDueDays, today);

                options.add(new RiskRemediationOptionDto(
                        0,
                        strat,
                        desc,
                        emp.getId(),
                        emp.getEmail(),
                        curHours,
                        projHours,
                        false,
                        true,
                        0,
                        projTaskRisk,
                        delta
                ));
            }
        }

        // 2. CO_ASSIGN_SKILL_PARTNER (if assigned, deficient assignee, not overloaded)
        if (riskResponse.isAssigned() && hasSkillDeficient && !hasOverloaded) {
            Set<Long> deficientSkillIds = new HashSet<>();
            for (User assignee : currentAssignees) {
                Map<Long, Integer> profMap = context.employeeProficiencyMap.getOrDefault(assignee.getId(), Collections.emptyMap());
                for (TaskSkill ts : taskSkills) {
                    if (profMap.getOrDefault(ts.getSkill().getId(), 0) < ts.getMinimumProficiency()) {
                        deficientSkillIds.add(ts.getSkill().getId());
                    }
                }
            }

            for (User partner : context.allEmployees) {
                if (assignedEmployeeIds.contains(partner.getId())) {
                    continue;
                }
                int curHours = context.empActiveHours.getOrDefault(partner.getId(), 0);
                int projHours = curHours + taskHours;
                if (projHours > capacityThreshold) {
                    continue;
                }

                Map<Long, Integer> profMap = context.employeeProficiencyMap.getOrDefault(partner.getId(), Collections.emptyMap());
                boolean coversAllDeficiencies = deficientSkillIds.stream()
                        .allMatch(sId -> {
                            TaskSkill req = taskSkills.stream().filter(ts -> ts.getSkill().getId().equals(sId)).findFirst().orElse(null);
                            return req != null && profMap.getOrDefault(sId, 0) >= req.getMinimumProficiency();
                        });

                if (coversAllDeficiencies) {
                    DeliveryRiskLevel projTaskRisk = (hasOverdue) ? DeliveryRiskLevel.CRITICAL
                            : (hasImminent || projHours >= (capacityThreshold - 5)) ? DeliveryRiskLevel.MEDIUM
                            : DeliveryRiskLevel.LOW;

                    Double delta = calculateOptionHealthDelta(task, partner, Collections.emptyList(), projTaskRisk, currentRiskLevel, context, capacityThreshold, imminentDueDays, today);

                    options.add(new RiskRemediationOptionDto(
                            0,
                            RiskRemediationStrategy.CO_ASSIGN_SKILL_PARTNER,
                            "Co-assign skill partner " + partner.getEmail() + " to cover deficient skills",
                            partner.getId(),
                            partner.getEmail(),
                            curHours,
                            projHours,
                            false,
                            true,
                            0,
                            projTaskRisk,
                            delta
                    ));
                }
            }
        }

        // 3. CROSS_TRAIN_WORKFORCE_BUFFER (if unassigned SPOF)
        if (hasSPOF) {
            for (User emp : context.allEmployees) {
                if (assignedEmployeeIds.contains(emp.getId())) {
                    continue;
                }
                int curHours = context.empActiveHours.getOrDefault(emp.getId(), 0);
                int projHours = curHours + taskHours;
                if (projHours > capacityThreshold) {
                    continue;
                }

                Map<Long, Integer> profMap = context.employeeProficiencyMap.getOrDefault(emp.getId(), Collections.emptyMap());
                int deficitCount = 0;
                boolean isNearQualified = false;

                for (TaskSkill ts : taskSkills) {
                    int empProf = profMap.getOrDefault(ts.getSkill().getId(), 0);
                    int reqProf = ts.getMinimumProficiency();
                    if (empProf < reqProf) {
                        deficitCount++;
                        if (empProf == 0 || (reqProf - empProf == 1)) {
                            isNearQualified = true;
                        }
                    }
                }

                if (deficitCount == 1 && isNearQualified) {
                    DeliveryRiskLevel projTaskRisk = (hasOverdue) ? DeliveryRiskLevel.CRITICAL
                            : DeliveryRiskLevel.MEDIUM;

                    options.add(new RiskRemediationOptionDto(
                            0,
                            RiskRemediationStrategy.CROSS_TRAIN_WORKFORCE_BUFFER,
                            "Cross-train " + emp.getEmail() + " to establish a backup candidate and remove single point of failure",
                            emp.getId(),
                            emp.getEmail(),
                            curHours,
                            projHours,
                            false,
                            false,
                            1,
                            projTaskRisk,
                            0.0
                    ));
                }
            }
        }

        // 4. OFFLOAD_COMPETING_WORKLOAD (if unassigned, no suitable candidate due to capacity)
        if (hasNoCandidates && !hasUnstaffable) {
            User bestQualifiedOverloadedEmp = null;
            int minOverloadGap = Integer.MAX_VALUE;

            for (User emp : context.allEmployees) {
                Map<Long, Integer> profMap = context.employeeProficiencyMap.getOrDefault(emp.getId(), Collections.emptyMap());
                boolean qualified = taskSkills.stream()
                        .allMatch(ts -> profMap.getOrDefault(ts.getSkill().getId(), 0) >= ts.getMinimumProficiency());

                if (qualified) {
                    int curHours = context.empActiveHours.getOrDefault(emp.getId(), 0);
                    int overloadGap = (curHours + taskHours) - capacityThreshold;
                    if (overloadGap < minOverloadGap) {
                        minOverloadGap = overloadGap;
                        bestQualifiedOverloadedEmp = emp;
                    }
                }
            }

            if (bestQualifiedOverloadedEmp != null) {
                final Long empId = bestQualifiedOverloadedEmp.getId();
                // Find their smallest active task
                List<TaskAssignment> empAssignments = taskAssignmentRepository.findByEmployeeIdInWithTask(Collections.singletonList(empId));
                Task smallestTask = null;
                int minTaskHours = Integer.MAX_VALUE;
                for (TaskAssignment ta : empAssignments) {
                    Task t = ta.getTask();
                    if (t.getStatus() == TaskStatus.TODO || t.getStatus() == TaskStatus.IN_PROGRESS) {
                        int h = t.getEstimatedHours() != null ? t.getEstimatedHours() : 0;
                        if (h < minTaskHours) {
                            minTaskHours = h;
                            smallestTask = t;
                        }
                    }
                }

                int curHours = context.empActiveHours.getOrDefault(empId, 0);
                int projHours = curHours + taskHours;
                String desc = smallestTask != null
                        ? "Relieve " + bestQualifiedOverloadedEmp.getEmail() + " by offloading assigned task (ID: " + smallestTask.getId() + ", " + minTaskHours + "h) to free required capacity"
                        : "Relieve " + bestQualifiedOverloadedEmp.getEmail() + " by rebalancing workload to free required capacity";

                options.add(new RiskRemediationOptionDto(
                        0,
                        RiskRemediationStrategy.OFFLOAD_COMPETING_WORKLOAD,
                        desc,
                        empId,
                        bestQualifiedOverloadedEmp.getEmail(),
                        curHours,
                        projHours,
                        true,
                        true,
                        0,
                        DeliveryRiskLevel.MEDIUM,
                        0.0
                ));
            }
        }

        // 5. EXTEND_SCHEDULE_DEADLINE (if overdue or imminent and no low risk option)
        if (hasOverdue || hasImminent) {
            boolean hasLowOption = options.stream().anyMatch(o -> o.getProjectedTaskRisk() == DeliveryRiskLevel.LOW);
            if (!hasLowOption) {
                int daysBuffer = Math.max(imminentDueDays + 2, (taskHours + 7) / 8);
                DeliveryRiskLevel projected = DeliveryRiskLevel.LOW;
                if (!riskResponse.isAssigned()) {
                    projected = DeliveryRiskLevel.MEDIUM;
                } else if (hasSkillDeficient) {
                    projected = DeliveryRiskLevel.HIGH;
                }

                options.add(new RiskRemediationOptionDto(
                        0,
                        RiskRemediationStrategy.EXTEND_SCHEDULE_DEADLINE,
                        "Extend schedule deadline by " + daysBuffer + " days to recover delivery buffer",
                        null,
                        null,
                        0,
                        0,
                        false,
                        !hasSkillDeficient,
                        hasSkillDeficient ? 1 : 0,
                        projected,
                        0.0
                ));
            }
        }

        // 6. UNRESOLVABLE_CAPACITY_OR_SKILL (if unstaffable or empty options)
        if (hasUnstaffable || options.isEmpty()) {
            options.add(new RiskRemediationOptionDto(
                    0,
                    RiskRemediationStrategy.UNRESOLVABLE_CAPACITY_OR_SKILL,
                    "Task cannot be staffed with current workforce skills; external hiring or training required",
                    null,
                    null,
                    0,
                    0,
                    false,
                    false,
                    taskSkills.size(),
                    DeliveryRiskLevel.CRITICAL,
                    0.0
            ));
        }

        // Sort options deterministically
        options.sort(optionComparator);

        // Truncate to maxOptionsPerTask
        if (options.size() > maxOptionsPerTask) {
            options = new ArrayList<>(options.subList(0, maxOptionsPerTask));
        }

        // Set sequential rank
        for (int i = 0; i < options.size(); i++) {
            options.get(i).setOptionRank(i + 1);
        }

        RiskRemediationOptionDto topOption = options.get(0);
        RiskRemediationStrategy primaryStrategy = topOption.getStrategy();
        DeliveryRiskLevel projectedPostRisk = topOption.getProjectedTaskRisk();

        RemediationFeasibility feasibility;
        if (hasUnstaffable || primaryStrategy == RiskRemediationStrategy.UNRESOLVABLE_CAPACITY_OR_SKILL) {
            feasibility = RemediationFeasibility.UNFEASIBLE_WITHOUT_EXTERNAL_RESOURCES;
        } else if (primaryStrategy == RiskRemediationStrategy.CROSS_TRAIN_WORKFORCE_BUFFER) {
            feasibility = RemediationFeasibility.REQUIRES_UPSKILLING;
        } else if (primaryStrategy == RiskRemediationStrategy.OFFLOAD_COMPETING_WORKLOAD) {
            feasibility = RemediationFeasibility.REQUIRES_WORKLOAD_TRADE_OFF;
        } else {
            feasibility = RemediationFeasibility.IMMEDIATE_ACTION_AVAILABLE;
        }

        return new TaskRiskRemediationPlanResponse(
                task.getId(),
                task.getTitle(),
                task.getPriority(),
                task.getStatus(),
                task.getDueDate(),
                taskHours,
                riskResponse.isAssigned(),
                currentRiskLevel,
                factors,
                primaryStrategy,
                feasibility,
                projectedPostRisk,
                options
        );
    }

    private Double calculateOptionHealthDelta(Task task,
                                              User recommendedEmp,
                                              List<User> currentAssignees,
                                              DeliveryRiskLevel projectedTaskRisk,
                                              DeliveryRiskLevel currentRiskLevel,
                                              TaskDeliveryRiskService.WorkforceRiskEvaluationContext context,
                                              int capacityThreshold,
                                              int imminentDueDays,
                                              LocalDate today) {
        int totalTasks = context.activeTasks.size();
        if (totalTasks == 0) {
            return 0.0;
        }

        boolean currentIsLowOrMed = (currentRiskLevel == DeliveryRiskLevel.LOW || currentRiskLevel == DeliveryRiskLevel.MEDIUM);
        boolean projectedIsLowOrMed = (projectedTaskRisk == DeliveryRiskLevel.LOW || projectedTaskRisk == DeliveryRiskLevel.MEDIUM);

        int netHealthChange = 0;
        if (!currentIsLowOrMed && projectedIsLowOrMed) {
            netHealthChange = 1;
        } else if (currentIsLowOrMed && !projectedIsLowOrMed) {
            netHealthChange = -1;
        }

        if (netHealthChange == 0) {
            return 0.0;
        }

        double delta = ((double) netHealthChange / totalTasks) * 100.0;
        return BigDecimal.valueOf(delta).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
