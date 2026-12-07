package com.taskmatch.team;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.project.ProjectMembershipRole;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserProfileRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import com.taskmatch.workload.AvailabilityStatus;
import com.taskmatch.workload.CapacityStatus;
import com.taskmatch.workload.EmployeeWorkloadCapacity;
import com.taskmatch.workload.EmployeeWorkloadCapacityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeamFormationServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMembershipRepository projectMembershipRepository;

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private EmployeeWorkloadCapacityService workloadCapacityService;

    private TeamFormationService teamFormationService;

    private Project testProject;
    private User employee1;
    private User employee2;
    private User managerUser;
    private Skill skillJava;
    private Skill skillSpring;
    private Skill skillDocker;

    @BeforeEach
    void setUp() {
        teamFormationService = new TeamFormationService(
                projectRepository,
                projectMembershipRepository,
                skillRepository,
                userProfileRepository,
                userSkillRepository,
                workloadCapacityService
        );

        managerUser = new User("manager@taskmatch.com", "secret", Role.MANAGER);
        managerUser.setId(1L);

        testProject = new Project("Alpha Project", "Key deliverables", managerUser);
        testProject.setId(100L);

        employee1 = new User("emp1@taskmatch.com", "secret", Role.EMPLOYEE);
        employee1.setId(10L);

        employee2 = new User("emp2@taskmatch.com", "secret", Role.EMPLOYEE);
        employee2.setId(20L);

        skillJava = new Skill("Java");
        skillJava.setId(101L);

        skillSpring = new Skill("Spring");
        skillSpring.setId(102L);

        skillDocker = new Skill("Docker");
        skillDocker.setId(103L);
    }

    @Test
    @DisplayName("1. Valid project evaluation returns expected TeamFormationEvaluation")
    void testValidProjectEvaluation() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        when(skillRepository.findAllById(Set.of(101L))).thenReturn(List.of(skillJava));

        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        UserProfile profile = new UserProfile(employee1);
        profile.updateBasicInfo("John", "Doe", null, null, null);
        profile.updateProfessionalInfo(5, "Senior Dev", null);
        when(userProfileRepository.findByUserIdIn(Set.of(10L))).thenReturn(List.of(profile));

        UserSkill us = new UserSkill(employee1, skillJava, 4);
        when(userSkillRepository.findByUserIdIn(Set.of(10L))).thenReturn(List.of(us));

        EmployeeWorkloadCapacity w = new EmployeeWorkloadCapacity(
                10L, 2, 20.0, 40.0, 20.0, 50.0, 20.0, 50.0, CapacityStatus.AVAILABLE
        );
        when(workloadCapacityService.getWorkloadCapacityForLoadedEmployees(anyCollection())).thenReturn(List.of(w));

        TeamFormationRequest req = new TeamFormationRequest(
                100L, Set.of(101L), Map.of(101L, 3), 3.0, 1
        );

        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        assertThat(eval.getProjectId()).isEqualTo(100L);
        assertThat(eval.getEligibleCandidateCount()).isEqualTo(1);
        assertThat(eval.isSufficientCandidates()).isTrue();
        assertThat(eval.getRequiredSkillCount()).isEqualTo(1);
        assertThat(eval.getCoveredSkillCount()).isEqualTo(1);
        assertThat(eval.getSkillCoveragePercentage()).isEqualTo(100.0);
        assertThat(eval.getAverageCandidateExperience()).isEqualTo(5.0);
        assertThat(eval.getAverageCandidateUtilization()).isEqualTo(50.0);
        assertThat(eval.getCandidates()).hasSize(1);

        TeamFormationCandidate candidate = eval.getCandidates().get(0);
        assertThat(candidate.getEmployeeId()).isEqualTo(10L);
        assertThat(candidate.getFirstName()).isEqualTo("John");
        assertThat(candidate.getLastName()).isEqualTo("Doe");
        assertThat(candidate.getYearsOfExperience()).isEqualTo(5.0);
        assertThat(candidate.isExperienceSatisfied()).isTrue();
        assertThat(candidate.getMatchedSkillCount()).isEqualTo(1);
        assertThat(candidate.getSkillCoveragePercentage()).isEqualTo(100.0);
        assertThat(candidate.isAvailable()).isTrue();
        assertThat(candidate.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.AVAILABLE);
    }

    @Test
    @DisplayName("2. Nonexistent project throws ResourceNotFoundException (404)")
    void testNonexistentProjectThrows404() {
        when(projectRepository.existsById(999L)).thenReturn(false);

        TeamFormationRequest req = new TeamFormationRequest(
                999L, Set.of(), Map.of(), null, null
        );

        assertThatThrownBy(() -> teamFormationService.evaluateTeamFormation(req))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Project not found with ID: 999");
    }

    @Test
    @DisplayName("3. Project with no active members returns safe empty evaluation")
    void testNoActiveMembersReturnsEmptyEvaluation() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(Collections.emptyList());

        TeamFormationRequest req = new TeamFormationRequest(
                100L, Set.of(), Map.of(), null, 2
        );

        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        assertThat(eval.getEligibleCandidateCount()).isEqualTo(0);
        assertThat(eval.isSufficientCandidates()).isFalse();
        assertThat(eval.getCandidates()).isEmpty();
        assertThat(eval.getAverageCandidateExperience()).isEqualTo(0.0);
        assertThat(eval.getAverageCandidateUtilization()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("4. Employee-only candidate pool properly filters candidates")
    void testEmployeeOnlyCandidatePool() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pmEmp = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pmEmp));

        when(userProfileRepository.findByUserIdIn(Set.of(10L))).thenReturn(Collections.emptyList());
        when(userSkillRepository.findByUserIdIn(Set.of(10L))).thenReturn(Collections.emptyList());
        when(workloadCapacityService.getWorkloadCapacityForLoadedEmployees(anyCollection())).thenReturn(Collections.emptyList());

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), null, null);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        assertThat(eval.getEligibleCandidateCount()).isEqualTo(1);
        assertThat(eval.getCandidates().get(0).getEmployeeId()).isEqualTo(10L);
    }

    @Test
    @DisplayName("5. Non-employee members (e.g. MANAGER) excluded from candidate pool")
    void testNonEmployeeMembershipExclusion() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pmEmp = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        ProjectMembership pmMgr = new ProjectMembership(testProject, managerUser, ProjectMembershipRole.LEAD);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pmEmp, pmMgr));

        when(userProfileRepository.findByUserIdIn(Set.of(10L))).thenReturn(Collections.emptyList());
        when(userSkillRepository.findByUserIdIn(Set.of(10L))).thenReturn(Collections.emptyList());
        when(workloadCapacityService.getWorkloadCapacityForLoadedEmployees(anyCollection())).thenReturn(Collections.emptyList());

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), null, null);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        assertThat(eval.getEligibleCandidateCount()).isEqualTo(1);
        assertThat(eval.getCandidates().get(0).getEmployeeId()).isEqualTo(10L);
    }

    @Test
    @DisplayName("6. Required skill matching correctly identifies matched skills")
    void testRequiredSkillMatching() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        when(skillRepository.findAllById(Set.of(101L, 102L))).thenReturn(List.of(skillJava, skillSpring));

        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        UserSkill us1 = new UserSkill(employee1, skillJava, 4);
        UserSkill us2 = new UserSkill(employee1, skillSpring, 3);
        when(userSkillRepository.findByUserIdIn(Set.of(10L))).thenReturn(List.of(us1, us2));

        TeamFormationRequest req = new TeamFormationRequest(
                100L, Set.of(101L, 102L), Map.of(101L, 3, 102L, 3), null, null
        );

        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        TeamFormationCandidate c = eval.getCandidates().get(0);
        assertThat(c.getRequiredSkillCount()).isEqualTo(2);
        assertThat(c.getMatchedSkillCount()).isEqualTo(2);
        assertThat(c.getSkillCoveragePercentage()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("7. Missing skill correctly handled in candidate metrics")
    void testMissingSkill() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        when(skillRepository.findAllById(Set.of(101L, 103L))).thenReturn(List.of(skillJava, skillDocker));

        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        // Employee only has Java, missing Docker
        UserSkill us1 = new UserSkill(employee1, skillJava, 4);
        when(userSkillRepository.findByUserIdIn(Set.of(10L))).thenReturn(List.of(us1));

        TeamFormationRequest req = new TeamFormationRequest(
                100L, Set.of(101L, 103L), Map.of(), null, null
        );

        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        TeamFormationCandidate c = eval.getCandidates().get(0);
        assertThat(c.getRequiredSkillCount()).isEqualTo(2);
        assertThat(c.getMatchedSkillCount()).isEqualTo(1);
        assertThat(c.getSkillCoveragePercentage()).isEqualTo(50.0);
    }

    @Test
    @DisplayName("8. Partial proficiency: candidate below required proficiency is not counted as full match")
    void testPartialProficiency() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        when(skillRepository.findAllById(Set.of(101L))).thenReturn(List.of(skillJava));

        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        // Required proficiency is 4, candidate only has 2
        UserSkill us1 = new UserSkill(employee1, skillJava, 2);
        when(userSkillRepository.findByUserIdIn(Set.of(10L))).thenReturn(List.of(us1));

        TeamFormationRequest req = new TeamFormationRequest(
                100L, Set.of(101L), Map.of(101L, 4), null, null
        );

        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        TeamFormationCandidate c = eval.getCandidates().get(0);
        assertThat(c.getMatchedSkillCount()).isEqualTo(0);
        assertThat(c.getSkillCoveragePercentage()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("9. Full proficiency: candidate at or above required proficiency counts as full match")
    void testFullProficiency() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        when(skillRepository.findAllById(Set.of(101L))).thenReturn(List.of(skillJava));

        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        // Required 3, candidate has 5
        UserSkill us1 = new UserSkill(employee1, skillJava, 5);
        when(userSkillRepository.findByUserIdIn(Set.of(10L))).thenReturn(List.of(us1));

        TeamFormationRequest req = new TeamFormationRequest(
                100L, Set.of(101L), Map.of(101L, 3), null, null
        );

        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        TeamFormationCandidate c = eval.getCandidates().get(0);
        assertThat(c.getMatchedSkillCount()).isEqualTo(1);
        assertThat(c.getSkillCoveragePercentage()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("10. No required skills specified yields 100% skill coverage")
    void testNoRequiredSkills() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), null, null);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        assertThat(eval.getRequiredSkillCount()).isEqualTo(0);
        assertThat(eval.getCoveredSkillCount()).isEqualTo(0);
        assertThat(eval.getSkillCoveragePercentage()).isEqualTo(100.0);
        assertThat(eval.getCandidates().get(0).getSkillCoveragePercentage()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("11. Skill coverage calculation across team candidates")
    void testTeamSkillCoverageCalculation() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        when(skillRepository.findAllById(Set.of(101L, 102L))).thenReturn(List.of(skillJava, skillSpring));

        ProjectMembership pm1 = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        ProjectMembership pm2 = new ProjectMembership(testProject, employee2, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm1, pm2));

        // emp1 has Java, emp2 has Spring -> team covers both (100%)
        UserSkill us1 = new UserSkill(employee1, skillJava, 4);
        UserSkill us2 = new UserSkill(employee2, skillSpring, 4);
        when(userSkillRepository.findByUserIdIn(Set.of(10L, 20L))).thenReturn(List.of(us1, us2));

        TeamFormationRequest req = new TeamFormationRequest(
                100L, Set.of(101L, 102L), Map.of(), null, 2
        );

        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        assertThat(eval.getRequiredSkillCount()).isEqualTo(2);
        assertThat(eval.getCoveredSkillCount()).isEqualTo(2);
        assertThat(eval.getSkillCoveragePercentage()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("12. Duplicate required skills in request are deduplicated by Set")
    void testDuplicateRequiredSkills() {
        TeamFormationRequest req = new TeamFormationRequest(100L, new java.util.HashSet<>(List.of(101L, 101L)), Map.of(), null, null);
        assertThat(req.getRequiredSkillIds()).hasSize(1);
    }

    @Test
    @DisplayName("13. Minimum experience satisfied marks candidate experienceSatisfied true")
    void testMinimumExperienceSatisfied() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        UserProfile profile = new UserProfile(employee1);
        profile.updateProfessionalInfo(5, "Senior", null);
        when(userProfileRepository.findByUserIdIn(Set.of(10L))).thenReturn(List.of(profile));

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), 4.0, null);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        assertThat(eval.getCandidates().get(0).isExperienceSatisfied()).isTrue();
    }

    @Test
    @DisplayName("14. Minimum experience not satisfied marks candidate experienceSatisfied false")
    void testMinimumExperienceNotSatisfied() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        UserProfile profile = new UserProfile(employee1);
        profile.updateProfessionalInfo(2, "Junior", null);
        when(userProfileRepository.findByUserIdIn(Set.of(10L))).thenReturn(List.of(profile));

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), 5.0, null);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        assertThat(eval.getCandidates().get(0).isExperienceSatisfied()).isFalse();
    }

    @Test
    @DisplayName("15. Missing/zero experience handled safely")
    void testMissingExperienceHandledSafely() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        when(userProfileRepository.findByUserIdIn(Set.of(10L))).thenReturn(Collections.emptyList());

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), 2.0, null);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        TeamFormationCandidate c = eval.getCandidates().get(0);
        assertThat(c.getYearsOfExperience()).isEqualTo(0.0);
        assertThat(c.isExperienceSatisfied()).isFalse();
    }

    @Test
    @DisplayName("16. Workload integration reflects active workload, capacity, and utilization")
    void testWorkloadIntegration() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        EmployeeWorkloadCapacity w = new EmployeeWorkloadCapacity(
                10L, 3, 30.0, 40.0, 10.0, 75.0, 30.0, 75.0, CapacityStatus.NEAR_CAPACITY
        );
        when(workloadCapacityService.getWorkloadCapacityForLoadedEmployees(anyCollection())).thenReturn(List.of(w));

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), null, null);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        TeamFormationCandidate c = eval.getCandidates().get(0);
        assertThat(c.getWorkloadHours()).isEqualTo(30.0);
        assertThat(c.getCapacityHours()).isEqualTo(40.0);
        assertThat(c.getAvailableCapacityHours()).isEqualTo(10.0);
        assertThat(c.getUtilizationPercentage()).isEqualTo(75.0);
    }

    @Test
    @DisplayName("17. Availability integration derives correct availability status")
    void testAvailabilityIntegration() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        EmployeeWorkloadCapacity w = new EmployeeWorkloadCapacity(
                10L, 1, 10.0, 40.0, 30.0, 25.0, 10.0, 25.0, CapacityStatus.AVAILABLE
        );
        when(workloadCapacityService.getWorkloadCapacityForLoadedEmployees(anyCollection())).thenReturn(List.of(w));

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), null, null);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        TeamFormationCandidate c = eval.getCandidates().get(0);
        assertThat(c.isAvailable()).isTrue();
        assertThat(c.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.AVAILABLE);
    }

    @Test
    @DisplayName("18. Unavailable employee (100% capacity) represented correctly in candidate list")
    void testUnavailableEmployeeRepresentedCorrectly() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        EmployeeWorkloadCapacity w = new EmployeeWorkloadCapacity(
                10L, 4, 40.0, 40.0, 0.0, 100.0, 40.0, 100.0, CapacityStatus.AT_CAPACITY
        );
        when(workloadCapacityService.getWorkloadCapacityForLoadedEmployees(anyCollection())).thenReturn(List.of(w));

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), null, null);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        TeamFormationCandidate c = eval.getCandidates().get(0);
        assertThat(c.isAvailable()).isFalse();
        assertThat(c.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.UNAVAILABLE);
    }

    @Test
    @DisplayName("19. Project membership role is properly exposed on candidate")
    void testProjectMembershipRoleExposed() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.LEAD);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), null, null);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        TeamFormationCandidate c = eval.getCandidates().get(0);
        assertThat(c.isProjectMember()).isTrue();
        assertThat(c.getMembershipRole()).isEqualTo("LEAD");
    }

    @Test
    @DisplayName("20. Requested team size properly recorded in evaluation")
    void testRequestedTeamSize() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), null, 4);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        assertThat(eval.getRequestedTeamSize()).isEqualTo(4);
    }

    @Test
    @DisplayName("21. Insufficient candidate count marks sufficientCandidates as false")
    void testInsufficientCandidateCount() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), null, 5);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        assertThat(eval.getEligibleCandidateCount()).isEqualTo(1);
        assertThat(eval.getRequestedTeamSize()).isEqualTo(5);
        assertThat(eval.isSufficientCandidates()).isFalse();
    }

    @Test
    @DisplayName("22. Sufficient candidate count marks sufficientCandidates as true")
    void testSufficientCandidateCount() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pm1 = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        ProjectMembership pm2 = new ProjectMembership(testProject, employee2, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm1, pm2));

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), null, 2);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        assertThat(eval.getEligibleCandidateCount()).isEqualTo(2);
        assertThat(eval.getRequestedTeamSize()).isEqualTo(2);
        assertThat(eval.isSufficientCandidates()).isTrue();
    }

    @Test
    @DisplayName("23. Deterministic candidate ordering: sorted by employeeId ASC")
    void testDeterministicCandidateOrdering() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        // Add in reverse order
        ProjectMembership pm2 = new ProjectMembership(testProject, employee2, ProjectMembershipRole.CONTRIBUTOR);
        ProjectMembership pm1 = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm2, pm1));

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), null, null);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        assertThat(eval.getCandidates()).hasSize(2);
        assertThat(eval.getCandidates().get(0).getEmployeeId()).isEqualTo(10L);
        assertThat(eval.getCandidates().get(1).getEmployeeId()).isEqualTo(20L);
    }

    @Test
    @DisplayName("24. Average candidate experience calculated accurately")
    void testAverageCandidateExperience() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pm1 = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        ProjectMembership pm2 = new ProjectMembership(testProject, employee2, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm1, pm2));

        UserProfile p1 = new UserProfile(employee1);
        p1.updateProfessionalInfo(6, null, null);
        UserProfile p2 = new UserProfile(employee2);
        p2.updateProfessionalInfo(2, null, null);
        when(userProfileRepository.findByUserIdIn(Set.of(10L, 20L))).thenReturn(List.of(p1, p2));

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), null, null);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        // (6 + 2) / 2 = 4.0
        assertThat(eval.getAverageCandidateExperience()).isEqualTo(4.0);
    }

    @Test
    @DisplayName("25. Average candidate utilization calculated accurately")
    void testAverageCandidateUtilization() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pm1 = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        ProjectMembership pm2 = new ProjectMembership(testProject, employee2, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm1, pm2));

        EmployeeWorkloadCapacity w1 = new EmployeeWorkloadCapacity(
                10L, 1, 10.0, 40.0, 30.0, 25.0, 10.0, 25.0, CapacityStatus.AVAILABLE
        );
        EmployeeWorkloadCapacity w2 = new EmployeeWorkloadCapacity(
                20L, 3, 30.0, 40.0, 10.0, 75.0, 30.0, 75.0, CapacityStatus.NEAR_CAPACITY
        );
        when(workloadCapacityService.getWorkloadCapacityForLoadedEmployees(anyCollection())).thenReturn(List.of(w1, w2));

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), null, null);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        // (25.0 + 75.0) / 2 = 50.0
        assertThat(eval.getAverageCandidateUtilization()).isEqualTo(50.0);
    }

    @Test
    @DisplayName("26. Zero candidate averages handled safely without NaN or divide-by-zero")
    void testZeroCandidateAveragesHandledSafely() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(Collections.emptyList());

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), null, null);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        assertThat(eval.getAverageCandidateExperience()).isEqualTo(0.0);
        assertThat(eval.getAverageCandidateUtilization()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("27. Invalid proficiency values rejected with IllegalArgumentException")
    void testInvalidProficiencyRejected() {
        TeamFormationRequest req1 = new TeamFormationRequest(
                100L, Set.of(101L), Map.of(101L, 6), null, null
        );
        assertThatThrownBy(() -> teamFormationService.evaluateTeamFormation(req1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Skill proficiency must be between 1 and 5");
        assertThatThrownBy(req1::validate)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Skill proficiency must be between 1 and 5");

        TeamFormationRequest req2 = new TeamFormationRequest(
                100L, Set.of(101L), Map.of(101L, 0), null, null
        );
        assertThatThrownBy(() -> teamFormationService.evaluateTeamFormation(req2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Skill proficiency must be between 1 and 5");
        assertThatThrownBy(req2::validate)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Skill proficiency must be between 1 and 5");
    }

    @Test
    @DisplayName("28. Negative minimum experience rejected with IllegalArgumentException")
    void testNegativeMinimumExperienceRejected() {
        TeamFormationRequest req = new TeamFormationRequest(
                100L, Set.of(), Map.of(), -1.0, null
        );
        assertThatThrownBy(() -> teamFormationService.evaluateTeamFormation(req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Minimum experience years must be non-negative");
        assertThatThrownBy(req::validate)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Minimum experience years must be non-negative");
    }

    @Test
    @DisplayName("29. Invalid requested team size rejected with IllegalArgumentException")
    void testInvalidRequestedTeamSizeRejected() {
        TeamFormationRequest req1 = new TeamFormationRequest(
                100L, Set.of(), Map.of(), null, 0
        );
        assertThatThrownBy(() -> teamFormationService.evaluateTeamFormation(req1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Requested team size must be positive");
        assertThatThrownBy(req1::validate)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Requested team size must be positive");

        TeamFormationRequest req2 = new TeamFormationRequest(
                100L, Set.of(), Map.of(), null, -3
        );
        assertThatThrownBy(() -> teamFormationService.evaluateTeamFormation(req2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Requested team size must be positive");
        assertThatThrownBy(req2::validate)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Requested team size must be positive");
    }

    @Test
    @DisplayName("30. Null request rejected with IllegalArgumentException")
    void testNullRequestRejected() {
        assertThatThrownBy(() -> teamFormationService.evaluateTeamFormation(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Team formation request cannot be null");
    }

    @Test
    @DisplayName("31. Bounded/bulk query behavior: invokes batch repositories")
    void testBoundedBulkQueryBehavior() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pm1 = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        ProjectMembership pm2 = new ProjectMembership(testProject, employee2, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm1, pm2));

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), null, null);
        teamFormationService.evaluateTeamFormation(req);

        verify(userProfileRepository).findByUserIdIn(Set.of(10L, 20L));
        verify(userSkillRepository).findByUserIdIn(Set.of(10L, 20L));
        verify(workloadCapacityService).getWorkloadCapacityForLoadedEmployees(List.of(employee1, employee2));
    }

    @Test
    @DisplayName("32. Duplicate skill records for same user don't inflate coverage")
    void testDuplicateSkillRecordsDoNotInflateCoverage() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        when(skillRepository.findAllById(Set.of(101L))).thenReturn(List.of(skillJava));

        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        // Two records for the same skill 101L with different proficiencies
        UserSkill us1 = new UserSkill(employee1, skillJava, 3);
        UserSkill us2 = new UserSkill(employee1, skillJava, 4);
        when(userSkillRepository.findByUserIdIn(Set.of(10L))).thenReturn(List.of(us1, us2));

        TeamFormationRequest req = new TeamFormationRequest(
                100L, Set.of(101L), Map.of(101L, 4), null, null
        );

        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        TeamFormationCandidate c = eval.getCandidates().get(0);
        assertThat(c.getSkillCount()).isEqualTo(1); // deduplicated
        assertThat(c.getMatchedSkillCount()).isEqualTo(1);
        assertThat(c.getSkillCoveragePercentage()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("33. Extra skills do not inflate required skill coverage")
    void testExtraSkillsDoNotInflateCoverage() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        when(skillRepository.findAllById(Set.of(101L))).thenReturn(List.of(skillJava));

        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        // Employee has Java, Spring, and Docker, but only Java is required
        UserSkill us1 = new UserSkill(employee1, skillJava, 4);
        UserSkill us2 = new UserSkill(employee1, skillSpring, 4);
        UserSkill us3 = new UserSkill(employee1, skillDocker, 4);
        when(userSkillRepository.findByUserIdIn(Set.of(10L))).thenReturn(List.of(us1, us2, us3));

        TeamFormationRequest req = new TeamFormationRequest(
                100L, Set.of(101L), Map.of(), null, null
        );

        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        TeamFormationCandidate c = eval.getCandidates().get(0);
        assertThat(c.getSkillCount()).isEqualTo(3);
        assertThat(c.getRequiredSkillCount()).isEqualTo(1);
        assertThat(c.getMatchedSkillCount()).isEqualTo(1);
        assertThat(c.getSkillCoveragePercentage()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("34. Candidate with exact 100% utilization represented as UNAVAILABLE")
    void testExact100PercentUtilization() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        EmployeeWorkloadCapacity w = new EmployeeWorkloadCapacity(
                10L, 4, 40.0, 40.0, 0.0, 100.0, 40.0, 100.0, CapacityStatus.AT_CAPACITY
        );
        when(workloadCapacityService.getWorkloadCapacityForLoadedEmployees(anyCollection())).thenReturn(List.of(w));

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), null, null);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        TeamFormationCandidate c = eval.getCandidates().get(0);
        assertThat(c.getUtilizationPercentage()).isEqualTo(100.0);
        assertThat(c.getAvailableCapacityHours()).isEqualTo(0.0);
        assertThat(c.isAvailable()).isFalse();
        assertThat(c.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.UNAVAILABLE);
    }

    @Test
    @DisplayName("35. Over-capacity candidate (>100%) represented as OVER_CAPACITY and unavailable")
    void testOverCapacityCandidate() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        EmployeeWorkloadCapacity w = new EmployeeWorkloadCapacity(
                10L, 5, 48.0, 40.0, 0.0, 120.0, 48.0, 120.0, CapacityStatus.OVER_CAPACITY
        );
        when(workloadCapacityService.getWorkloadCapacityForLoadedEmployees(anyCollection())).thenReturn(List.of(w));

        TeamFormationRequest req = new TeamFormationRequest(100L, Set.of(), Map.of(), null, null);
        TeamFormationEvaluation eval = teamFormationService.evaluateTeamFormation(req);

        TeamFormationCandidate c = eval.getCandidates().get(0);
        assertThat(c.getUtilizationPercentage()).isEqualTo(120.0);
        assertThat(c.isAvailable()).isFalse();
        assertThat(c.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.OVER_CAPACITY);
    }

    @Test
    @DisplayName("36. getEligibleCandidates convenience method returns candidates correctly")
    void testGetEligibleCandidatesConvenienceMethod() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        ProjectMembership pm = new ProjectMembership(testProject, employee1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm));

        List<TeamFormationCandidate> list = teamFormationService.getEligibleCandidates(100L);

        assertThat(list).hasSize(1);
        assertThat(list.get(0).getEmployeeId()).isEqualTo(10L);
    }

    @Test
    @DisplayName("37. Missing skill in SkillRepository throws ResourceNotFoundException (404)")
    void testMissingSkillInRepositoryThrows404() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        when(skillRepository.findAllById(Set.of(9999L))).thenReturn(Collections.emptyList());

        TeamFormationRequest req = new TeamFormationRequest(
                100L, Set.of(9999L), Map.of(), null, null
        );

        assertThatThrownBy(() -> teamFormationService.evaluateTeamFormation(req))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Skill not found with ID: 9999");
        verify(skillRepository, never()).existsById(any());
    }
}
