package com.taskmatch.recommendation;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.dto.AssignmentSuitabilityStatus;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserProfileRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Strategy implementation for Employee-to-Task recommendation.
 *
 * <p>Given a target {@link Task}, evaluates eligible employees (strictly users with role {@code Role.EMPLOYEE})
 * respecting project membership constraints, existing assignment exclusions, required task skill matching with
 * proficiency coverage, and current workload/capacity suitability.</p>
 *
 * <p>Core scoring model:
 * <ul>
 *   <li>Skill match component: 70% weight (evaluates required skill coverage and proficiency)</li>
 *   <li>Workload / capacity component: 30% weight (evaluates projected hours against capacity threshold)</li>
 * </ul>
 * Results are bounded to [0.0, 100.0] and limit is strictly respected.
 * Ordering is deterministic (score descending, then subjectId ascending as tie-breaker).</p>
 */
@Component
@Order(1)
public class EmployeeTaskRecommendationStrategy implements RecommendationStrategy, Ordered {

    public static final String STRATEGY_NAME = "EMPLOYEE_TASK_MATCH";

    public static final double SKILL_WEIGHT = 0.70;
    public static final double WORKLOAD_WEIGHT = 0.30;
    public static final int DEFAULT_LIMIT = 10;
    public static final int DEFAULT_CAPACITY_THRESHOLD = 40;

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final ProjectMembershipRepository projectMembershipRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;
    private final TaskSkillRepository taskSkillRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserProfileRepository userProfileRepository;

    @Autowired
    public EmployeeTaskRecommendationStrategy(
            TaskRepository taskRepository,
            UserRepository userRepository,
            @Autowired(required = false) ProjectMembershipRepository projectMembershipRepository,
            TaskAssignmentRepository taskAssignmentRepository,
            TaskSkillRepository taskSkillRepository,
            UserSkillRepository userSkillRepository,
            @Autowired(required = false) UserProfileRepository userProfileRepository) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.projectMembershipRepository = projectMembershipRepository;
        this.taskAssignmentRepository = taskAssignmentRepository;
        this.taskSkillRepository = taskSkillRepository;
        this.userSkillRepository = userSkillRepository;
        this.userProfileRepository = userProfileRepository;
    }

    @Override
    public String getName() {
        return STRATEGY_NAME;
    }

    @Override
    public int getOrder() {
        return 1;
    }

    @Override
    public boolean supports(RecommendationRequest request) {
        if (request == null || request.getTargetType() == null || request.getSubjectType() == null) {
            return false;
        }
        return request.getTargetType() == RecommendationTargetType.TASK
                && request.getSubjectType() == RecommendationSubjectType.EMPLOYEE;
    }

    @Override
    @Transactional(readOnly = true)
    public RecommendationResult recommend(RecommendationRequest request) {
        if (!supports(request)) {
            throw new IllegalArgumentException("EmployeeTaskRecommendationStrategy does not support target: "
                    + (request != null ? request.getTargetType() : null)
                    + " with subject: " + (request != null ? request.getSubjectType() : null));
        }

        Task task = taskRepository.findById(request.getTargetId())
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + request.getTargetId()));

        // 1. Determine eligible employees based on task type (project task vs standalone task)
        List<User> eligibleEmployees = resolveEligibleEmployees(task);

        // 2. Exclude employees already assigned to the target task
        List<TaskAssignment> existingAssignments = taskAssignmentRepository.findByTaskId(task.getId());
        Set<Long> assignedEmployeeIds = existingAssignments.stream()
                .filter(a -> a.getEmployee() != null)
                .map(a -> a.getEmployee().getId())
                .collect(Collectors.toSet());

        List<User> candidateEmployees = eligibleEmployees.stream()
                .filter(e -> !assignedEmployeeIds.contains(e.getId()))
                .toList();

        int totalEvaluated = candidateEmployees.size();
        if (candidateEmployees.isEmpty()) {
            return new RecommendationResult(
                    request.getTargetType(),
                    request.getTargetId(),
                    request.getSubjectType(),
                    getName(),
                    Collections.emptyList(),
                    0,
                    LocalDateTime.now()
            );
        }

        // 3. Bulk fetch required data to avoid N+1 query patterns
        List<Long> employeeIds = candidateEmployees.stream().map(User::getId).toList();

        List<TaskSkill> taskSkills = taskSkillRepository.findByTaskId(task.getId());

        List<UserSkill> allUserSkills = userSkillRepository.findByUserIdIn(employeeIds);
        Map<Long, List<UserSkill>> skillsByEmployeeId = allUserSkills.stream()
                .collect(Collectors.groupingBy(us -> us.getUser().getId()));

        List<TaskAssignment> allAssignments = taskAssignmentRepository.findByEmployeeIdInWithTask(employeeIds);
        Map<Long, List<TaskAssignment>> assignmentsByEmployeeId = allAssignments.stream()
                .collect(Collectors.groupingBy(ta -> ta.getEmployee().getId()));

        Map<Long, UserProfile> profilesByUserId = new HashMap<>();
        if (userProfileRepository != null) {
            List<UserProfile> profiles = userProfileRepository.findByUserIdIn(employeeIds);
            for (UserProfile p : profiles) {
                if (p.getUser() != null) {
                    profilesByUserId.put(p.getUser().getId(), p);
                }
            }
        }

        int capacityThreshold = resolveCapacityThreshold(request);
        int taskEstimatedHours = task.getEstimatedHours() != null ? task.getEstimatedHours() : 0;

        // 4. Evaluate each eligible employee deterministically
        List<RecommendationItem> scoredItems = new ArrayList<>();
        for (User employee : candidateEmployees) {
            List<UserSkill> empSkills = skillsByEmployeeId.getOrDefault(employee.getId(), Collections.emptyList());
            List<TaskAssignment> empAssignments = assignmentsByEmployeeId.getOrDefault(employee.getId(), Collections.emptyList());
            UserProfile profile = profilesByUserId.get(employee.getId());

            RecommendationItem item = evaluateEmployee(
                    employee,
                    profile,
                    task,
                    taskSkills,
                    empSkills,
                    empAssignments,
                    capacityThreshold,
                    taskEstimatedHours
            );
            scoredItems.add(item);
        }

        // 5. Deterministic sorting: score DESC, tie-breaker: subjectId ASC
        Comparator<RecommendationItem> comparator = Comparator
                .comparing(RecommendationItem::getScore, Comparator.reverseOrder())
                .thenComparing(RecommendationItem::getSubjectId);

        scoredItems.sort(comparator);

        // 6. Assign 1-indexed ranks after final sorting
        for (int i = 0; i < scoredItems.size(); i++) {
            scoredItems.get(i).setRank(i + 1);
        }

        // 7. Apply limit
        int effectiveLimit = (request.getLimit() != null && request.getLimit() > 0)
                ? request.getLimit()
                : DEFAULT_LIMIT;

        List<RecommendationItem> limitedItems = scoredItems.stream()
                .limit(effectiveLimit)
                .toList();

        return new RecommendationResult(
                request.getTargetType(),
                request.getTargetId(),
                request.getSubjectType(),
                getName(),
                limitedItems,
                totalEvaluated,
                LocalDateTime.now()
        );
    }

    private List<User> resolveEligibleEmployees(Task task) {
        if (task.getProject() != null && task.getProject().getId() != null) {
            Long projectId = task.getProject().getId();
            if (projectMembershipRepository != null) {
                List<ProjectMembership> memberships = projectMembershipRepository.findByProjectIdWithEmployee(projectId);
                return memberships.stream()
                        .map(ProjectMembership::getEmployee)
                        .filter(emp -> emp != null && emp.getRole() == Role.EMPLOYEE)
                        .distinct()
                        .toList();
            } else {
                return Collections.emptyList();
            }
        } else {
            // Standalone task: all users with EMPLOYEE role are eligible
            return userRepository.findByRole(Role.EMPLOYEE);
        }
    }

    private RecommendationItem evaluateEmployee(
            User employee,
            UserProfile profile,
            Task task,
            List<TaskSkill> taskSkills,
            List<UserSkill> empSkills,
            List<TaskAssignment> empAssignments,
            int capacityThreshold,
            int taskEstimatedHours
    ) {
        // --- Skill evaluation ---
        int totalRequiredSkills = taskSkills.size();
        double skillScore;
        List<String> matchedSkills = new ArrayList<>();
        List<String> missingSkills = new ArrayList<>();
        List<String> deficientSkills = new ArrayList<>();

        if (totalRequiredSkills == 0) {
            skillScore = 100.0;
        } else {
            Map<Long, Integer> empSkillProficiencies = new HashMap<>();
            for (UserSkill us : empSkills) {
                if (us.getSkill() != null && us.getSkill().getId() != null) {
                    empSkillProficiencies.put(us.getSkill().getId(), us.getProficiency());
                }
            }

            double accumulatedProficiencyScore = 0.0;
            for (TaskSkill ts : taskSkills) {
                Long skillId = ts.getSkill() != null ? ts.getSkill().getId() : null;
                String skillName = (ts.getSkill() != null && ts.getSkill().getName() != null)
                        ? ts.getSkill().getName()
                        : "Skill#" + skillId;
                int reqProf = ts.getMinimumProficiency() != null ? ts.getMinimumProficiency() : 1;
                Integer empProf = skillId != null ? empSkillProficiencies.get(skillId) : null;

                if (empProf == null) {
                    missingSkills.add(skillName);
                } else if (empProf >= reqProf) {
                    matchedSkills.add(skillName);
                    accumulatedProficiencyScore += 1.0;
                } else {
                    deficientSkills.add(skillName + " (" + empProf + "/" + reqProf + ")");
                    accumulatedProficiencyScore += ((double) empProf / reqProf);
                }
            }

            double rawSkillScore = (accumulatedProficiencyScore / totalRequiredSkills) * 100.0;
            skillScore = Math.max(0.0, Math.min(100.0, rawSkillScore));
        }

        // --- Workload / Capacity evaluation ---
        int currentActiveTasks = 0;
        int currentActiveHours = 0;
        for (TaskAssignment assignment : empAssignments) {
            if (assignment.getTask() != null) {
                TaskStatus status = assignment.getTask().getStatus();
                if (status == TaskStatus.TODO || status == TaskStatus.IN_PROGRESS) {
                    currentActiveTasks++;
                    Integer hours = assignment.getTask().getEstimatedHours();
                    currentActiveHours += (hours != null ? hours : 0);
                }
            }
        }

        int projectedActiveHours = currentActiveHours + taskEstimatedHours;
        boolean currentlyOverloaded = currentActiveHours > capacityThreshold;
        boolean projectedOverloaded = projectedActiveHours > capacityThreshold;
        int remainingCapacityHours = Math.max(0, capacityThreshold - currentActiveHours);

        double capacityScore;
        if (!projectedOverloaded) {
            double currentLoadRatio = (double) currentActiveHours / capacityThreshold;
            capacityScore = 100.0 - (30.0 * Math.min(1.0, Math.max(0.0, currentLoadRatio)));
        } else {
            double overloadRatio = (double) (projectedActiveHours - capacityThreshold) / capacityThreshold;
            capacityScore = Math.max(0.0, 70.0 - (70.0 * overloadRatio));
        }
        capacityScore = Math.max(0.0, Math.min(100.0, capacityScore));

        // --- Suitability status determination ---
        boolean fullyQualified = (matchedSkills.size() == totalRequiredSkills);
        AssignmentSuitabilityStatus suitabilityStatus;
        if (fullyQualified && !projectedOverloaded) {
            suitabilityStatus = AssignmentSuitabilityStatus.SUITABLE;
        } else if (fullyQualified && projectedOverloaded) {
            suitabilityStatus = AssignmentSuitabilityStatus.CAPACITY_CONSTRAINED;
        } else if (!fullyQualified && !projectedOverloaded) {
            suitabilityStatus = AssignmentSuitabilityStatus.SKILL_DEFICIENT;
        } else {
            suitabilityStatus = AssignmentSuitabilityStatus.UNSUITABLE;
        }

        // --- Overall score aggregation ---
        double overallScore = (skillScore * SKILL_WEIGHT) + (capacityScore * WORKLOAD_WEIGHT);
        overallScore = Math.max(0.0, Math.min(100.0, overallScore));
        double boundedScore = Math.round(overallScore * 10.0) / 10.0;

        // --- Explanation generation ---
        String explanation = buildExplanation(
                totalRequiredSkills,
                matchedSkills,
                missingSkills,
                deficientSkills,
                projectedOverloaded,
                projectedActiveHours,
                capacityThreshold,
                task.getProject() != null
        );

        // --- Metadata construction ---
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("skillScore", Math.round(skillScore * 10.0) / 10.0);
        metadata.put("capacityScore", Math.round(capacityScore * 10.0) / 10.0);
        metadata.put("totalRequiredSkills", totalRequiredSkills);
        metadata.put("matchedSkillsCount", matchedSkills.size());
        metadata.put("deficientSkillsCount", deficientSkills.size());
        metadata.put("missingSkillsCount", missingSkills.size());
        metadata.put("matchedSkills", matchedSkills);
        metadata.put("missingSkills", missingSkills);
        metadata.put("deficientSkills", deficientSkills);
        metadata.put("suitabilityStatus", suitabilityStatus.name());
        metadata.put("fullyQualified", fullyQualified);
        metadata.put("currentActiveTasks", currentActiveTasks);
        metadata.put("currentActiveHours", currentActiveHours);
        metadata.put("projectedActiveHours", projectedActiveHours);
        metadata.put("capacityThreshold", capacityThreshold);
        metadata.put("currentlyOverloaded", currentlyOverloaded);
        metadata.put("projectedOverloaded", projectedOverloaded);
        metadata.put("remainingCapacityHours", remainingCapacityHours);

        if (task.getProject() != null && task.getProject().getId() != null) {
            metadata.put("projectId", task.getProject().getId());
            if (task.getProject().getName() != null) {
                metadata.put("projectName", task.getProject().getName());
            }
        }

        // Subject profile resolution
        String fullName = null;
        String jobTitle = null;
        if (profile != null) {
            String first = profile.getFirstName();
            String last = profile.getLastName();
            if (first != null && last != null) {
                fullName = (first + " " + last).trim();
            } else if (first != null) {
                fullName = first.trim();
            } else if (last != null) {
                fullName = last.trim();
            }
            jobTitle = profile.getCurrentJobTitle();
        }
        if (fullName == null || fullName.isBlank()) {
            fullName = employee.getEmail();
        }

        return new RecommendationItem(
                0, // rank assigned after sorting
                employee.getId(),
                RecommendationSubjectType.EMPLOYEE,
                boundedScore,
                employee.getEmail(),
                fullName,
                jobTitle,
                explanation,
                metadata
        );
    }

    private String buildExplanation(
            int totalRequiredSkills,
            List<String> matchedSkills,
            List<String> missingSkills,
            List<String> deficientSkills,
            boolean projectedOverloaded,
            int projectedActiveHours,
            int capacityThreshold,
            boolean isProjectTask
    ) {
        List<String> parts = new ArrayList<>();

        if (totalRequiredSkills == 0) {
            parts.add("No specific skills required for this task");
        } else if (matchedSkills.size() == totalRequiredSkills) {
            parts.add("All " + matchedSkills.size() + " required skills matched");
        } else {
            parts.add("Matched " + matchedSkills.size() + " of " + totalRequiredSkills + " required skills");
            if (!missingSkills.isEmpty()) {
                parts.add("Missing: " + String.join(", ", missingSkills));
            }
            if (!deficientSkills.isEmpty()) {
                parts.add("Deficient: " + String.join(", ", deficientSkills));
            }
        }

        if (!projectedOverloaded) {
            parts.add("Available capacity (" + projectedActiveHours + "/" + capacityThreshold + "h projected)");
        } else {
            parts.add("Capacity constrained (" + projectedActiveHours + "/" + capacityThreshold + "h projected)");
        }

        if (isProjectTask) {
            parts.add("Active project member");
        }

        return String.join("; ", parts);
    }

    private int resolveCapacityThreshold(RecommendationRequest request) {
        Object thresholdObj = request.getAttributes().get("capacityThreshold");
        if (thresholdObj instanceof Number num && num.intValue() > 0) {
            return num.intValue();
        }
        return DEFAULT_CAPACITY_THRESHOLD;
    }
}
