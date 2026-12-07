package com.taskmatch.team;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserProfileRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import com.taskmatch.workload.AvailabilityStatus;
import com.taskmatch.workload.CapacityStatus;
import com.taskmatch.workload.EmployeeAvailabilityService;
import com.taskmatch.workload.EmployeeWorkloadCapacity;
import com.taskmatch.workload.EmployeeWorkloadCapacityService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Read-only analytical service evaluating team-level composition, collective skill coverage,
 * missing project requirements, complementary skill contributions, and workload/availability context.
 */
@Service
@Transactional(readOnly = true)
public class TeamCompositionService {

    private final ProjectRepository projectRepository;
    private final ProjectMembershipRepository projectMembershipRepository;
    private final SkillRepository skillRepository;
    private final TaskRepository taskRepository;
    private final TaskSkillRepository taskSkillRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final EmployeeWorkloadCapacityService workloadCapacityService;
    private final EmployeeAvailabilityService availabilityService;

    @Autowired
    public TeamCompositionService(ProjectRepository projectRepository,
                                  ProjectMembershipRepository projectMembershipRepository,
                                  SkillRepository skillRepository,
                                  TaskRepository taskRepository,
                                  TaskSkillRepository taskSkillRepository,
                                  UserProfileRepository userProfileRepository,
                                  UserSkillRepository userSkillRepository,
                                  EmployeeWorkloadCapacityService workloadCapacityService,
                                  EmployeeAvailabilityService availabilityService) {
        this.projectRepository = Objects.requireNonNull(projectRepository, "projectRepository cannot be null");
        this.projectMembershipRepository = Objects.requireNonNull(projectMembershipRepository, "projectMembershipRepository cannot be null");
        this.skillRepository = Objects.requireNonNull(skillRepository, "skillRepository cannot be null");
        this.taskRepository = Objects.requireNonNull(taskRepository, "taskRepository cannot be null");
        this.taskSkillRepository = Objects.requireNonNull(taskSkillRepository, "taskSkillRepository cannot be null");
        this.userProfileRepository = Objects.requireNonNull(userProfileRepository, "userProfileRepository cannot be null");
        this.userSkillRepository = Objects.requireNonNull(userSkillRepository, "userSkillRepository cannot be null");
        this.workloadCapacityService = Objects.requireNonNull(workloadCapacityService, "workloadCapacityService cannot be null");
        this.availabilityService = Objects.requireNonNull(availabilityService, "availabilityService cannot be null");
    }

    /**
     * Evaluates the collective composition and skill coverage of a proposed team of employees for a project.
     *
     * @param request proposed team composition criteria
     * @return immutable evaluation result detailing skill coverage, missing skills, contributions, and workload context
     */
    public TeamCompositionEvaluation evaluateComposition(TeamCompositionRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Team composition request cannot be null");
        }
        request.validate();

        Long projectId = request.getProjectId();
        if (projectId == null || projectId <= 0) {
            throw new IllegalArgumentException("Project ID must be positive: " + projectId);
        }

        if (!projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with ID: " + projectId);
        }

        // 1. Resolve project-required skills
        Map<Long, Skill> requiredSkillsMap = new HashMap<>();
        Map<Long, Integer> requiredProficienciesMap = new HashMap<>();

        Set<Long> reqSkillIds = request.getRequiredSkillIds();
        if (reqSkillIds != null && !reqSkillIds.isEmpty()) {
            for (Long skillId : reqSkillIds) {
                if (skillId == null || skillId <= 0) {
                    throw new IllegalArgumentException("Skill ID must be positive: " + skillId);
                }
                Skill skill = skillRepository.findById(skillId)
                        .orElseThrow(() -> new ResourceNotFoundException("Skill not found with ID: " + skillId));
                requiredSkillsMap.put(skill.getId(), skill);
                requiredProficienciesMap.put(skill.getId(), request.getRequiredSkillProficiencies().getOrDefault(skill.getId(), 1));
            }
        } else {
            // Derive required skills from project tasks' TaskSkills
            List<Task> tasks = taskRepository.findByProjectId(projectId);
            if (tasks != null && !tasks.isEmpty()) {
                List<Long> taskIds = tasks.stream().map(Task::getId).toList();
                List<TaskSkill> taskSkills = taskSkillRepository.findByTaskIdInWithSkill(taskIds);
                for (TaskSkill ts : taskSkills) {
                    if (ts.getSkill() != null) {
                        Skill s = ts.getSkill();
                        requiredSkillsMap.put(s.getId(), s);
                        requiredProficienciesMap.merge(s.getId(), ts.getMinimumProficiency(), Math::max);
                    }
                }
            }
        }

        // 2. Load project memberships and partition proposed employees into eligible vs ineligible
        List<ProjectMembership> allMemberships = projectMembershipRepository.findByProjectIdWithEmployee(projectId);
        Map<Long, ProjectMembership> memberMap = allMemberships.stream()
                .filter(pm -> pm.getEmployee() != null)
                .collect(Collectors.toMap(pm -> pm.getEmployee().getId(), pm -> pm, (a, b) -> a));

        List<ProjectMembership> eligibleEmployees = new ArrayList<>();
        List<Long> eligibleEmployeeIds = new ArrayList<>();
        List<Long> ineligibleEmployeeIds = new ArrayList<>();

        for (Long empId : request.getProposedEmployeeIds()) {
            ProjectMembership pm = memberMap.get(empId);
            if (pm != null && pm.getEmployee().getRole() == Role.EMPLOYEE) {
                eligibleEmployees.add(pm);
                eligibleEmployeeIds.add(empId);
            } else {
                ineligibleEmployeeIds.add(empId);
            }
        }

        Collections.sort(eligibleEmployeeIds);
        Collections.sort(ineligibleEmployeeIds);

        int proposedTeamSize = request.getProposedEmployeeIds().size();
        int eligibleTeamSize = eligibleEmployees.size();
        int targetTeamSize = request.getRequestedTeamSize() != null
                ? request.getRequestedTeamSize()
                : proposedTeamSize;
        boolean teamSizeSatisfied = (eligibleTeamSize >= targetTeamSize);

        // 3. Bulk load user skills for eligible employees
        Map<Long, Map<Long, Integer>> empSkillProficiencies = new HashMap<>();
        if (!eligibleEmployeeIds.isEmpty()) {
            List<UserSkill> userSkills = userSkillRepository.findByUserIdInWithSkill(eligibleEmployeeIds);
            for (UserSkill us : userSkills) {
                if (us.getUser() != null && us.getSkill() != null) {
                    Long uId = us.getUser().getId();
                    Long sId = us.getSkill().getId();
                    empSkillProficiencies.computeIfAbsent(uId, k -> new HashMap<>())
                            .merge(sId, us.getProficiency(), Math::max);
                }
            }
        }

        // 4. Calculate skill coverage, missing skills, and complementary contributions
        int requiredSkillCount = requiredSkillsMap.size();
        int coveredSkillCount = 0;
        List<String> coveredSkills = new ArrayList<>();
        List<String> missingSkills = new ArrayList<>();
        List<SkillContribution> skillContributions = new ArrayList<>();
        Map<Long, List<Long>> empToContributedSkills = new HashMap<>();
        for (Long empId : eligibleEmployeeIds) {
            empToContributedSkills.put(empId, new ArrayList<>());
        }

        List<Skill> sortedRequiredSkills = new ArrayList<>(requiredSkillsMap.values());
        sortedRequiredSkills.sort(Comparator.comparing(Skill::getId));

        for (Skill skill : sortedRequiredSkills) {
            Long skillId = skill.getId();
            int reqProf = requiredProficienciesMap.getOrDefault(skillId, 1);
            List<Long> contributingIds = new ArrayList<>();

            for (Long empId : eligibleEmployeeIds) {
                Integer empProf = empSkillProficiencies.getOrDefault(empId, Collections.emptyMap()).get(skillId);
                if (empProf != null && empProf >= reqProf) {
                    contributingIds.add(empId);
                    empToContributedSkills.get(empId).add(skillId);
                }
            }

            Collections.sort(contributingIds);

            if (!contributingIds.isEmpty()) {
                coveredSkillCount++;
                coveredSkills.add(skill.getName());
                skillContributions.add(new SkillContribution(skillId, skill.getName(), reqProf, true, contributingIds));
            } else {
                missingSkills.add(skill.getName());
                skillContributions.add(new SkillContribution(skillId, skill.getName(), reqProf, false, Collections.emptyList()));
            }
        }

        Collections.sort(coveredSkills);
        Collections.sort(missingSkills);
        int missingSkillCount = requiredSkillCount - coveredSkillCount;

        double skillCoveragePercentage = requiredSkillCount == 0
                ? 100.0
                : EmployeeWorkloadCapacityService.roundToOneDecimal(((double) coveredSkillCount / requiredSkillCount) * 100.0);

        // 5. Workload & availability context for eligible team members
        List<TeamCompositionMemberContext> memberContexts = new ArrayList<>();
        if (!eligibleEmployeeIds.isEmpty()) {
            Set<Long> empIdSet = new HashSet<>(eligibleEmployeeIds);
            List<EmployeeWorkloadCapacity> workloads = workloadCapacityService.getWorkloadCapacityForEmployees(empIdSet);
            Map<Long, EmployeeWorkloadCapacity> workloadMap = workloads.stream()
                    .collect(Collectors.toMap(EmployeeWorkloadCapacity::getEmployeeId, w -> w));

            List<UserProfile> profiles = userProfileRepository.findByUserIdIn(empIdSet);
            Map<Long, UserProfile> profileMap = profiles.stream()
                    .filter(p -> p.getUser() != null)
                    .collect(Collectors.toMap(p -> p.getUser().getId(), p -> p, (a, b) -> a));

            for (ProjectMembership pm : eligibleEmployees) {
                Long empId = pm.getEmployee().getId();
                UserProfile profile = profileMap.get(empId);
                String firstName = profile != null ? profile.getFirstName() : null;
                String lastName = profile != null ? profile.getLastName() : null;

                EmployeeWorkloadCapacity workload = workloadMap.get(empId);
                double workloadHours = workload != null ? workload.getActiveWorkloadHours() : 0.0;
                double capacityHours = workload != null ? workload.getCapacityHours() : EmployeeWorkloadCapacityService.DEFAULT_WEEKLY_CAPACITY_HOURS;
                double availableCapacityHours = workload != null ? workload.getAvailableCapacityHours() : capacityHours;
                double utilizationPercentage = workload != null ? workload.getUtilizationPercentage() : 0.0;
                boolean available = availableCapacityHours > 0.0;
                CapacityStatus capStatus = workload != null ? workload.getCapacityStatus() : CapacityStatus.AVAILABLE;
                AvailabilityStatus availStatus = EmployeeAvailabilityService.determineAvailabilityStatus(utilizationPercentage, capacityHours);

                List<Long> contributedSkills = empToContributedSkills.getOrDefault(empId, Collections.emptyList());
                Collections.sort(contributedSkills);

                memberContexts.add(new TeamCompositionMemberContext(
                        empId,
                        pm.getEmployee().getEmail(),
                        firstName,
                        lastName,
                        capStatus,
                        availStatus,
                        workloadHours,
                        capacityHours,
                        availableCapacityHours,
                        utilizationPercentage,
                        available,
                        contributedSkills
                ));
            }
            memberContexts.sort(Comparator.comparing(TeamCompositionMemberContext::getEmployeeId));
        }

        // 6. Composition status and deterministic summary
        TeamCompositionStatus compositionStatus;
        if (!teamSizeSatisfied) {
            statusCheck:
            compositionStatus = TeamCompositionStatus.INSUFFICIENT_TEAM_SIZE;
        } else if (requiredSkillCount == 0) {
            compositionStatus = TeamCompositionStatus.EMPTY_REQUIREMENTS;
        } else if (coveredSkillCount < requiredSkillCount) {
            compositionStatus = TeamCompositionStatus.PARTIAL_SKILL_COVERAGE;
        } else {
            compositionStatus = TeamCompositionStatus.COMPLETE;
        }

        String summary = generateSummary(
                compositionStatus,
                coveredSkillCount,
                requiredSkillCount,
                skillCoveragePercentage,
                eligibleTeamSize,
                targetTeamSize
        );

        return new TeamCompositionEvaluation(
                projectId,
                proposedTeamSize,
                eligibleTeamSize,
                request.getRequestedTeamSize(),
                teamSizeSatisfied,
                requiredSkillCount,
                coveredSkillCount,
                missingSkillCount,
                skillCoveragePercentage,
                compositionStatus,
                coveredSkills,
                missingSkills,
                skillContributions,
                memberContexts,
                request.getProposedEmployeeIds(),
                eligibleEmployeeIds,
                ineligibleEmployeeIds,
                summary
        );
    }

    private String generateSummary(TeamCompositionStatus status,
                                   int coveredSkillCount,
                                   int requiredSkillCount,
                                   double skillCoveragePercentage,
                                   int eligibleTeamSize,
                                   int targetTeamSize) {
        return switch (status) {
            case COMPLETE -> String.format(
                    "Team composition is COMPLETE: all %d required skill(s) covered (%.1f%%), team size %d of %d satisfied.",
                    requiredSkillCount, skillCoveragePercentage, eligibleTeamSize, targetTeamSize
            );
            case PARTIAL_SKILL_COVERAGE -> String.format(
                    "Team composition has PARTIAL_SKILL_COVERAGE: %d of %d required skill(s) covered (%.1f%%), %d missing, team size %d of %d satisfied.",
                    coveredSkillCount, requiredSkillCount, skillCoveragePercentage,
                    (requiredSkillCount - coveredSkillCount), eligibleTeamSize, targetTeamSize
            );
            case INSUFFICIENT_TEAM_SIZE -> String.format(
                    "Team composition has INSUFFICIENT_TEAM_SIZE: eligible team size %d does not meet requested size %d.",
                    eligibleTeamSize, targetTeamSize
            );
            case EMPTY_REQUIREMENTS -> String.format(
                    "Team composition has EMPTY_REQUIREMENTS: project has no required skills, team size %d of %d satisfied.",
                    eligibleTeamSize, targetTeamSize
            );
        };
    }
}
