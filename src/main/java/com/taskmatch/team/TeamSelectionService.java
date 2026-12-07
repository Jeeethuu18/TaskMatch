package com.taskmatch.team;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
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
 * Read-only orchestrator service selecting and optimizing project teams.
 * Coordinates project eligibility, skill requirement resolution, workload and availability analysis,
 * and delegates selection to an explainable deterministic optimization strategy.
 */
@Service
@Transactional(readOnly = true)
public class TeamSelectionService {

    private final ProjectRepository projectRepository;
    private final ProjectMembershipRepository projectMembershipRepository;
    private final SkillRepository skillRepository;
    private final TaskRepository taskRepository;
    private final TaskSkillRepository taskSkillRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final EmployeeWorkloadCapacityService workloadCapacityService;
    private final TeamSelectionStrategy teamSelectionStrategy;

    @Autowired
    public TeamSelectionService(ProjectRepository projectRepository,
                                ProjectMembershipRepository projectMembershipRepository,
                                SkillRepository skillRepository,
                                TaskRepository taskRepository,
                                TaskSkillRepository taskSkillRepository,
                                UserProfileRepository userProfileRepository,
                                UserSkillRepository userSkillRepository,
                                EmployeeWorkloadCapacityService workloadCapacityService,
                                TeamSelectionStrategy teamSelectionStrategy) {
        this.projectRepository = Objects.requireNonNull(projectRepository, "projectRepository cannot be null");
        this.projectMembershipRepository = Objects.requireNonNull(projectMembershipRepository, "projectMembershipRepository cannot be null");
        this.skillRepository = Objects.requireNonNull(skillRepository, "skillRepository cannot be null");
        this.taskRepository = Objects.requireNonNull(taskRepository, "taskRepository cannot be null");
        this.taskSkillRepository = Objects.requireNonNull(taskSkillRepository, "taskSkillRepository cannot be null");
        this.userProfileRepository = Objects.requireNonNull(userProfileRepository, "userProfileRepository cannot be null");
        this.userSkillRepository = Objects.requireNonNull(userSkillRepository, "userSkillRepository cannot be null");
        this.workloadCapacityService = Objects.requireNonNull(workloadCapacityService, "workloadCapacityService cannot be null");
        this.teamSelectionStrategy = Objects.requireNonNull(teamSelectionStrategy, "teamSelectionStrategy cannot be null");
    }

    /**
     * Selects an optimal team of employees for the specified project matching the requested criteria.
     *
     * @param request selection criteria and constraints
     * @return optimized team selection result
     */
    public TeamSelectionResult selectTeam(TeamSelectionRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Team selection request cannot be null");
        }
        request.validate();

        Long projectId = request.getProjectId();
        if (projectId == null || projectId <= 0) {
            throw new IllegalArgumentException("Project ID must be positive: " + projectId);
        }

        if (!projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with ID: " + projectId);
        }

        // 1. Resolve project-required skills and proficiencies
        Map<Long, Skill> requiredSkillsMap = new HashMap<>();
        Map<Long, Integer> requiredProficienciesMap = new HashMap<>();

        Set<Long> explicitSkillIds = request.getRequiredSkillIds();
        if (explicitSkillIds != null && !explicitSkillIds.isEmpty()) {
            for (Long skillId : explicitSkillIds) {
                if (skillId == null || skillId <= 0) {
                    throw new IllegalArgumentException("Skill ID must be positive: " + skillId);
                }
            }
            Map<Long, Skill> foundSkillsById = new HashMap<>();
            for (Skill skill : skillRepository.findAllById(explicitSkillIds)) {
                if (skill != null && skill.getId() != null) {
                    foundSkillsById.put(skill.getId(), skill);
                }
            }
            for (Long skillId : explicitSkillIds) {
                Skill skill = foundSkillsById.get(skillId);
                if (skill == null) {
                    throw new ResourceNotFoundException("Skill not found with ID: " + skillId);
                }
                requiredSkillsMap.put(skill.getId(), skill);
                requiredProficienciesMap.put(skill.getId(), request.getRequiredSkillProficiencies().getOrDefault(skill.getId(), 1));
            }
        } else {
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

        // 2. Load eligible employees (project members with Role.EMPLOYEE)
        List<ProjectMembership> memberships = projectMembershipRepository.findByProjectIdWithEmployee(projectId);
        List<ProjectMembership> eligibleMembers = memberships.stream()
                .filter(pm -> pm.getEmployee() != null && pm.getEmployee().getRole() == Role.EMPLOYEE)
                .toList();

        int requestedSize = request.getRequestedTeamSize();

        if (eligibleMembers.isEmpty()) {
            return TeamSelectionResult.noEligibleEmployees(
                    projectId,
                    requestedSize,
                    "No eligible employee candidates found for project with ID: " + projectId
            );
        }

        if (eligibleMembers.size() < requestedSize) {
            return TeamSelectionResult.insufficientCandidates(
                    projectId,
                    requestedSize,
                    eligibleMembers.size(),
                    String.format("Insufficient candidates: project has %d eligible employee(s), but requested team size is %d.",
                            eligibleMembers.size(), requestedSize)
            );
        }

        // 3. Bulk load skills, workload, and profiles for eligible employees
        List<Long> eligibleEmployeeIds = eligibleMembers.stream()
                .map(pm -> pm.getEmployee().getId())
                .sorted()
                .toList();
        Set<Long> eligibleEmployeeIdSet = new HashSet<>(eligibleEmployeeIds);

        Map<Long, Map<Long, Integer>> empSkillProficiencies = new HashMap<>();
        List<UserSkill> userSkills = userSkillRepository.findByUserIdInWithSkill(eligibleEmployeeIds);
        for (UserSkill us : userSkills) {
            if (us.getUser() != null && us.getSkill() != null) {
                Long uId = us.getUser().getId();
                Long sId = us.getSkill().getId();
                empSkillProficiencies.computeIfAbsent(uId, k -> new HashMap<>())
                        .merge(sId, us.getProficiency(), Math::max);
            }
        }

        List<User> eligibleEmployees = eligibleMembers.stream()
                .map(ProjectMembership::getEmployee)
                .toList();
        List<EmployeeWorkloadCapacity> workloads = workloadCapacityService.getWorkloadCapacityForLoadedEmployees(eligibleEmployees);
        Map<Long, EmployeeWorkloadCapacity> workloadMap = workloads.stream()
                .collect(Collectors.toMap(EmployeeWorkloadCapacity::getEmployeeId, w -> w, (a, b) -> a));

        List<UserProfile> profiles = userProfileRepository.findByUserIdIn(eligibleEmployeeIdSet);
        Map<Long, UserProfile> profileMap = profiles.stream()
                .filter(p -> p.getUser() != null)
                .collect(Collectors.toMap(p -> p.getUser().getId(), p -> p, (a, b) -> a));

        // 4. Construct candidate pool with precomputed contributed skills
        List<TeamSelectionMember> candidatePool = new ArrayList<>();
        for (ProjectMembership pm : eligibleMembers) {
            Long empId = pm.getEmployee().getId();
            UserProfile prof = profileMap.get(empId);
            String firstName = prof != null ? prof.getFirstName() : null;
            String lastName = prof != null ? prof.getLastName() : null;

            EmployeeWorkloadCapacity wl = workloadMap.get(empId);
            double wlHours = wl != null ? wl.getActiveWorkloadHours() : 0.0;
            double capHours = wl != null ? wl.getCapacityHours() : EmployeeWorkloadCapacityService.DEFAULT_WEEKLY_CAPACITY_HOURS;
            double availCap = wl != null ? wl.getAvailableCapacityHours() : capHours;
            double util = wl != null ? wl.getUtilizationPercentage() : 0.0;
            CapacityStatus capStatus = wl != null ? wl.getCapacityStatus() : CapacityStatus.AVAILABLE;
            AvailabilityStatus availStatus = EmployeeAvailabilityService.determineAvailabilityStatus(util, capHours);

            List<Long> contributedSkills = new ArrayList<>();
            Map<Long, Integer> userProfMap = empSkillProficiencies.getOrDefault(empId, Collections.emptyMap());
            for (Map.Entry<Long, Integer> entry : requiredProficienciesMap.entrySet()) {
                Long reqSkillId = entry.getKey();
                int minProf = entry.getValue();
                Integer empProf = userProfMap.get(reqSkillId);
                if (empProf != null && empProf >= minProf) {
                    contributedSkills.add(reqSkillId);
                }
            }
            Collections.sort(contributedSkills);

            candidatePool.add(new TeamSelectionMember(
                    empId,
                    firstName,
                    lastName,
                    wlHours,
                    capHours,
                    availCap,
                    util,
                    capStatus,
                    availStatus,
                    contributedSkills
            ));
        }

        // 5. Select optimal team via deterministic strategy
        ScoredCandidateTeam optimalTeam = teamSelectionStrategy.selectTeam(
                candidatePool,
                requiredSkillsMap.keySet(),
                requestedSize,
                request.getMaximumCandidatesToEvaluate()
        );

        // 6. Build skill contributions and identify missing skills
        List<SkillContribution> skillContributions = new ArrayList<>();
        List<String> coveredSkillNames = new ArrayList<>();
        List<String> missingSkillNames = new ArrayList<>();

        List<TeamSelectionMember> selectedMembers = new ArrayList<>(optimalTeam.getMembers());
        selectedMembers.sort(Comparator.comparing(TeamSelectionMember::getEmployeeId));

        List<Skill> sortedSkills = new ArrayList<>(requiredSkillsMap.values());
        sortedSkills.sort(Comparator.comparing(Skill::getId));

        for (Skill skill : sortedSkills) {
            Long sId = skill.getId();
            int reqProf = requiredProficienciesMap.getOrDefault(sId, 1);
            List<Long> contributingEmpIds = new ArrayList<>();

            for (TeamSelectionMember member : selectedMembers) {
                if (member.getContributedSkillIds().contains(sId)) {
                    contributingEmpIds.add(member.getEmployeeId());
                }
            }
            Collections.sort(contributingEmpIds);

            boolean covered = !contributingEmpIds.isEmpty();
            if (covered) {
                coveredSkillNames.add(skill.getName());
            } else {
                missingSkillNames.add(skill.getName());
            }

            skillContributions.add(new SkillContribution(sId, skill.getName(), reqProf, covered, contributingEmpIds));
        }

        Collections.sort(coveredSkillNames);
        Collections.sort(missingSkillNames);

        int requiredSkillCount = requiredSkillsMap.size();
        int coveredSkillCount = coveredSkillNames.size();
        int missingSkillCount = missingSkillNames.size();

        TeamSelectionStatus status = requiredSkillCount == 0
                ? TeamSelectionStatus.EMPTY_REQUIREMENTS
                : TeamSelectionStatus.SELECTED;

        String explanation = generateExplanation(
                status,
                selectedMembers.size(),
                requestedSize,
                optimalTeam.getOptimizationScore(),
                optimalTeam.getSkillCoveragePercentage(),
                coveredSkillCount,
                requiredSkillCount,
                optimalTeam.getWorkloadSummary(),
                optimalTeam.getAvailabilitySummary(),
                optimalTeam.getEvaluatedTeamCount()
        );

        return new TeamSelectionResult(
                projectId,
                requestedSize,
                selectedMembers.size(),
                status,
                optimalTeam.getOptimizationScore(),
                optimalTeam.getSkillCoveragePercentage(),
                coveredSkillCount,
                requiredSkillCount,
                missingSkillCount,
                missingSkillNames,
                selectedMembers,
                skillContributions,
                optimalTeam.getWorkloadSummary(),
                optimalTeam.getAvailabilitySummary(),
                optimalTeam.getEvaluatedTeamCount(),
                explanation
        );
    }

    private String generateExplanation(TeamSelectionStatus status,
                                        int selectedSize,
                                        int requestedSize,
                                        double optimizationScore,
                                        double skillCoveragePercentage,
                                        int coveredSkillCount,
                                        int requiredSkillCount,
                                        TeamWorkloadSummary workloadSummary,
                                        TeamAvailabilitySummary availabilitySummary,
                                        int evaluatedCount) {
        if (status == TeamSelectionStatus.EMPTY_REQUIREMENTS) {
            return String.format(
                    "Optimized team of %d employee(s) selected with score %.1f. Project has no skill requirements. Team average utilization is %.1f%% with %.1f total available capacity hours (%d candidate combinations evaluated).",
                    selectedSize, optimizationScore, workloadSummary.getAverageUtilizationPercentage(),
                    workloadSummary.getTotalAvailableCapacityHours(), evaluatedCount
            );
        }
        return String.format(
                "Optimized team of %d employee(s) selected with score %.1f. Covered %d of %d required skills (%.1f%%). Team average utilization is %.1f%% with %.1f available capacity hours. Availability: %d available, %d limited, %d unavailable (%d candidate combinations evaluated).",
                selectedSize, optimizationScore, coveredSkillCount, requiredSkillCount, skillCoveragePercentage,
                workloadSummary.getAverageUtilizationPercentage(), workloadSummary.getTotalAvailableCapacityHours(),
                availabilitySummary.getAvailableMemberCount(), availabilitySummary.getLimitedMemberCount(),
                availabilitySummary.getUnavailableMemberCount(), evaluatedCount
        );
    }
}
