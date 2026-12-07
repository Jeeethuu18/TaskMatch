package com.taskmatch.team;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserProfileRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import com.taskmatch.workload.AvailabilityStatus;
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
 * Service providing read-only evaluation of prospective project team formations.
 *
 * <p>Orchestrates project employee memberships, user profiles, skill proficiencies,
 * workload, and availability without persistent database modifications.</p>
 */
@Service
@Transactional(readOnly = true)
public class TeamFormationService {

    private final ProjectRepository projectRepository;
    private final ProjectMembershipRepository projectMembershipRepository;
    private final SkillRepository skillRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final EmployeeWorkloadCapacityService workloadCapacityService;

    @Autowired
    public TeamFormationService(
            ProjectRepository projectRepository,
            ProjectMembershipRepository projectMembershipRepository,
            SkillRepository skillRepository,
            UserProfileRepository userProfileRepository,
            UserSkillRepository userSkillRepository,
            EmployeeWorkloadCapacityService workloadCapacityService) {
        this.projectRepository = Objects.requireNonNull(projectRepository, "projectRepository cannot be null");
        this.projectMembershipRepository = Objects.requireNonNull(projectMembershipRepository, "projectMembershipRepository cannot be null");
        this.skillRepository = Objects.requireNonNull(skillRepository, "skillRepository cannot be null");
        this.userProfileRepository = Objects.requireNonNull(userProfileRepository, "userProfileRepository cannot be null");
        this.userSkillRepository = Objects.requireNonNull(userSkillRepository, "userSkillRepository cannot be null");
        this.workloadCapacityService = Objects.requireNonNull(workloadCapacityService, "workloadCapacityService cannot be null");
    }

    /**
     * Evaluates potential team formations against project requirements, skills, experience, and workload.
     *
     * @param request team formation evaluation requirements
     * @return evaluation result containing eligible candidates and aggregate team metrics
     */
    public TeamFormationEvaluation evaluateTeamFormation(TeamFormationRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Team formation request cannot be null");
        }
        request.validate();

        Long projectId = request.getProjectId();
        if (projectId == null || projectId <= 0) {
            throw new IllegalArgumentException("Project ID must be positive: " + projectId);
        }

        if (!projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with ID: " + projectId);
        }

        Set<Long> requiredSkillIds = request.getRequiredSkillIds();
        if (requiredSkillIds != null && !requiredSkillIds.isEmpty()) {
            for (Long skillId : requiredSkillIds) {
                if (skillId == null) {
                    throw new ResourceNotFoundException("Skill not found with ID: null");
                }
            }
            Set<Long> foundSkillIds = skillRepository.findAllById(requiredSkillIds).stream()
                    .map(Skill::getId)
                    .collect(Collectors.toSet());
            for (Long skillId : requiredSkillIds) {
                if (!foundSkillIds.contains(skillId)) {
                    throw new ResourceNotFoundException("Skill not found with ID: " + skillId);
                }
            }
        }

        List<ProjectMembership> allMemberships = projectMembershipRepository.findByProjectIdWithEmployee(projectId);
        List<ProjectMembership> employeeMemberships = allMemberships.stream()
                .filter(pm -> pm.getEmployee() != null && pm.getEmployee().getRole() == Role.EMPLOYEE)
                .toList();

        if (employeeMemberships.isEmpty()) {
            int requestedSize = request.getRequestedTeamSize() != null ? request.getRequestedTeamSize() : 0;
            int reqSkillCount = requiredSkillIds != null ? requiredSkillIds.size() : 0;
            double coverage = reqSkillCount == 0 ? 100.0 : 0.0;
            return new TeamFormationEvaluation(
                    projectId,
                    0,
                    requestedSize,
                    false,
                    reqSkillCount,
                    0,
                    coverage,
                    0.0,
                    0.0,
                    Collections.emptyList()
            );
        }

        Set<Long> employeeIds = employeeMemberships.stream()
                .map(pm -> pm.getEmployee().getId())
                .collect(Collectors.toSet());

        Map<Long, ProjectMembership> membershipMap = employeeMemberships.stream()
                .collect(Collectors.toMap(pm -> pm.getEmployee().getId(), pm -> pm, (a, b) -> a));

        List<UserProfile> profiles = userProfileRepository.findByUserIdIn(employeeIds);
        Map<Long, UserProfile> profileMap = profiles.stream()
                .filter(p -> p.getUser() != null)
                .collect(Collectors.toMap(p -> p.getUser().getId(), p -> p, (a, b) -> a));

        List<UserSkill> userSkills = userSkillRepository.findByUserIdIn(employeeIds);
        Map<Long, List<UserSkill>> skillsByEmpId = userSkills.stream()
                .filter(us -> us.getUser() != null)
                .collect(Collectors.groupingBy(us -> us.getUser().getId()));

        List<User> eligibleEmployees = employeeMemberships.stream()
                .map(ProjectMembership::getEmployee)
                .toList();
        List<EmployeeWorkloadCapacity> workloads = workloadCapacityService.getWorkloadCapacityForLoadedEmployees(eligibleEmployees);
        Map<Long, EmployeeWorkloadCapacity> workloadMap = workloads.stream()
                .collect(Collectors.toMap(EmployeeWorkloadCapacity::getEmployeeId, w -> w));

        Set<Long> teamCoveredSkills = new HashSet<>();
        List<TeamFormationCandidate> candidates = new ArrayList<>();

        for (ProjectMembership pm : employeeMemberships) {
            User emp = pm.getEmployee();
            Long empId = emp.getId();

            UserProfile profile = profileMap.get(empId);
            String firstName = profile != null ? profile.getFirstName() : null;
            String lastName = profile != null ? profile.getLastName() : null;
            double experience = (profile != null && profile.getYearsOfExperience() != null)
                    ? profile.getYearsOfExperience().doubleValue()
                    : 0.0;
            boolean expSatisfied = (request.getMinimumExperienceYears() == null || experience >= request.getMinimumExperienceYears());

            List<UserSkill> empSkills = skillsByEmpId.getOrDefault(empId, Collections.emptyList());
            Map<Long, Integer> empProficiencies = new HashMap<>();
            for (UserSkill us : empSkills) {
                if (us.getSkill() != null && us.getSkill().getId() != null) {
                    empProficiencies.merge(us.getSkill().getId(), us.getProficiency(), Math::max);
                }
            }
            int totalSkillCount = empProficiencies.size();
            double avgProficiency = totalSkillCount > 0
                    ? EmployeeWorkloadCapacityService.roundToOneDecimal(empProficiencies.values().stream().mapToInt(Integer::intValue).average().orElse(0.0))
                    : 0.0;

            int requiredSkillCount = requiredSkillIds != null ? requiredSkillIds.size() : 0;
            int matchedSkillCount = 0;
            double candidateCoverage;

            if (requiredSkillCount == 0) {
                candidateCoverage = 100.0;
            } else {
                for (Long reqSkillId : requiredSkillIds) {
                    int reqProf = request.getRequiredSkillProficiencies().getOrDefault(reqSkillId, 1);
                    Integer empProf = empProficiencies.get(reqSkillId);
                    if (empProf != null && empProf >= reqProf) {
                        matchedSkillCount++;
                        teamCoveredSkills.add(reqSkillId);
                    }
                }
                candidateCoverage = EmployeeWorkloadCapacityService.roundToOneDecimal(
                        ((double) matchedSkillCount / requiredSkillCount) * 100.0
                );
            }

            EmployeeWorkloadCapacity workload = workloadMap.get(empId);
            double workloadHours = workload != null ? workload.getActiveWorkloadHours() : 0.0;
            double capacityHours = workload != null ? workload.getCapacityHours() : EmployeeWorkloadCapacityService.DEFAULT_WEEKLY_CAPACITY_HOURS;
            double availableCapacityHours = workload != null ? workload.getAvailableCapacityHours() : capacityHours;
            double utilizationPercentage = workload != null ? workload.getUtilizationPercentage() : 0.0;
            boolean available = availableCapacityHours > 0.0;
            AvailabilityStatus availabilityStatus = EmployeeAvailabilityService.determineAvailabilityStatus(utilizationPercentage, capacityHours);

            String roleName = pm.getMembershipRole() != null ? pm.getMembershipRole().name() : "MEMBER";

            candidates.add(new TeamFormationCandidate(
                    empId,
                    emp.getEmail(),
                    firstName,
                    lastName,
                    experience,
                    expSatisfied,
                    totalSkillCount,
                    avgProficiency,
                    requiredSkillCount,
                    matchedSkillCount,
                    candidateCoverage,
                    workloadHours,
                    capacityHours,
                    availableCapacityHours,
                    utilizationPercentage,
                    available,
                    availabilityStatus,
                    true,
                    roleName
            ));
        }

        candidates.sort(Comparator.comparing(TeamFormationCandidate::getEmployeeId));

        int eligibleCandidateCount = candidates.size();
        int requestedTeamSize = request.getRequestedTeamSize() != null
                ? request.getRequestedTeamSize()
                : eligibleCandidateCount;
        boolean sufficientCandidates = eligibleCandidateCount >= requestedTeamSize;

        int reqSkillCount = requiredSkillIds != null ? requiredSkillIds.size() : 0;
        int coveredSkillCount = teamCoveredSkills.size();
        double teamSkillCoverage = reqSkillCount == 0
                ? 100.0
                : EmployeeWorkloadCapacityService.roundToOneDecimal(((double) coveredSkillCount / reqSkillCount) * 100.0);

        double averageCandidateExperience = eligibleCandidateCount > 0
                ? EmployeeWorkloadCapacityService.roundToOneDecimal(candidates.stream().mapToDouble(TeamFormationCandidate::getYearsOfExperience).average().orElse(0.0))
                : 0.0;

        double averageCandidateUtilization = eligibleCandidateCount > 0
                ? EmployeeWorkloadCapacityService.roundToOneDecimal(candidates.stream().mapToDouble(TeamFormationCandidate::getUtilizationPercentage).average().orElse(0.0))
                : 0.0;

        return new TeamFormationEvaluation(
                projectId,
                eligibleCandidateCount,
                requestedTeamSize,
                sufficientCandidates,
                reqSkillCount,
                coveredSkillCount,
                teamSkillCoverage,
                averageCandidateExperience,
                averageCandidateUtilization,
                candidates
        );
    }

    /**
     * Retrieves eligible team candidates for a project with baseline skill and workload metrics.
     *
     * @param projectId unique identifier of the project
     * @return sorted list of eligible candidate snapshots
     */
    public List<TeamFormationCandidate> getEligibleCandidates(Long projectId) {
        TeamFormationRequest request = new TeamFormationRequest(
                projectId,
                Collections.emptySet(),
                Collections.emptyMap(),
                null,
                null
        );
        return evaluateTeamFormation(request).getCandidates();
    }
}
