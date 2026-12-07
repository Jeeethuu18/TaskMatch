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
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeamCompositionServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMembershipRepository projectMembershipRepository;

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskSkillRepository taskSkillRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private EmployeeWorkloadCapacityService workloadCapacityService;

    @Mock
    private EmployeeAvailabilityService availabilityService;

    private TeamCompositionService service;

    private Project testProject;
    private User manager;
    private User emp1;
    private User emp2;
    private User emp3;
    private Skill skillJava;
    private Skill skillSpring;
    private Skill skillDocker;

    @BeforeEach
    void setUp() {
        service = new TeamCompositionService(
                projectRepository,
                projectMembershipRepository,
                skillRepository,
                taskRepository,
                taskSkillRepository,
                userProfileRepository,
                userSkillRepository,
                workloadCapacityService,
                availabilityService
        );

        manager = new User("manager@taskmatch.com", "pass", Role.MANAGER);
        ReflectionTestUtils.setField(manager, "id", 1L);

        emp1 = new User("emp1@taskmatch.com", "pass", Role.EMPLOYEE);
        ReflectionTestUtils.setField(emp1, "id", 101L);

        emp2 = new User("emp2@taskmatch.com", "pass", Role.EMPLOYEE);
        ReflectionTestUtils.setField(emp2, "id", 102L);

        emp3 = new User("emp3@taskmatch.com", "pass", Role.EMPLOYEE);
        ReflectionTestUtils.setField(emp3, "id", 103L);

        testProject = new Project("Platform Engine", "Core infrastructure", manager);
        ReflectionTestUtils.setField(testProject, "id", 10L);

        skillJava = new Skill("Java");
        ReflectionTestUtils.setField(skillJava, "id", 201L);

        skillSpring = new Skill("Spring Boot");
        ReflectionTestUtils.setField(skillSpring, "id", 202L);

        skillDocker = new Skill("Docker");
        ReflectionTestUtils.setField(skillDocker, "id", 203L);
    }

    private ProjectMembership createMembership(User user, ProjectMembershipRole role) {
        ProjectMembership pm = new ProjectMembership(testProject, user, role);
        ReflectionTestUtils.setField(pm, "id", user.getId() + 1000L);
        return pm;
    }

    private UserSkill createUserSkill(User user, Skill skill, int proficiency) {
        UserSkill us = new UserSkill(user, skill, proficiency);
        ReflectionTestUtils.setField(us, "id", user.getId() * 100 + skill.getId());
        return us;
    }

    // ==========================================
    // A. Request Validation Tests
    // ==========================================

    @Test
    @DisplayName("A1. Null request throws IllegalArgumentException")
    void testNullRequestThrows() {
        assertThatThrownBy(() -> service.evaluateComposition(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Team composition request cannot be null");
    }

    @Test
    @DisplayName("A2. Null or empty proposed employee IDs throws IllegalArgumentException")
    void testEmptyProposedEmployeeIdsThrows() {
        TeamCompositionRequest req1 = new TeamCompositionRequest(10L, null);
        assertThatThrownBy(() -> service.evaluateComposition(req1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Proposed employee IDs must not be null or empty");

        TeamCompositionRequest req2 = new TeamCompositionRequest(10L, Collections.emptyList());
        assertThatThrownBy(() -> service.evaluateComposition(req2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Proposed employee IDs must not be null or empty");
    }

    @Test
    @DisplayName("A3. Duplicate employee IDs in proposed team throws IllegalArgumentException")
    void testDuplicateEmployeeIdsThrows() {
        TeamCompositionRequest req = new TeamCompositionRequest(10L, List.of(101L, 102L, 101L));
        assertThatThrownBy(() -> service.evaluateComposition(req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Proposed employee IDs must not contain duplicates");
    }

    @Test
    @DisplayName("A4. Non-positive employee ID throws IllegalArgumentException")
    void testNonPositiveEmployeeIdThrows() {
        TeamCompositionRequest req1 = new TeamCompositionRequest(10L, List.of(101L, 0L));
        assertThatThrownBy(() -> service.evaluateComposition(req1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Employee ID must be positive: 0");

        TeamCompositionRequest req2 = new TeamCompositionRequest(10L, List.of(-5L, 102L));
        assertThatThrownBy(() -> service.evaluateComposition(req2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Employee ID must be positive: -5");
    }

    @Test
    @DisplayName("A5. Non-positive project ID throws IllegalArgumentException")
    void testNonPositiveProjectIdThrows() {
        TeamCompositionRequest req1 = new TeamCompositionRequest(0L, List.of(101L));
        assertThatThrownBy(() -> service.evaluateComposition(req1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Project ID must be positive");

        TeamCompositionRequest req2 = new TeamCompositionRequest(-2L, List.of(101L));
        assertThatThrownBy(() -> service.evaluateComposition(req2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Project ID must be positive");
    }

    @Test
    @DisplayName("A6. Non-positive requested team size throws IllegalArgumentException")
    void testNonPositiveRequestedTeamSizeThrows() {
        TeamCompositionRequest req = new TeamCompositionRequest(10L, List.of(101L), 0);
        assertThatThrownBy(() -> service.evaluateComposition(req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Requested team size must be positive");
    }

    @Test
    @DisplayName("A7. Out-of-bounds skill proficiency (<1 or >5) throws IllegalArgumentException")
    void testInvalidSkillProficiencyThrows() {
        TeamCompositionRequest req1 = new TeamCompositionRequest(
                10L, List.of(101L), 1, Set.of(201L), Map.of(201L, 6)
        );
        assertThatThrownBy(() -> service.evaluateComposition(req1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Skill proficiency must be between 1 and 5: 6");

        TeamCompositionRequest req2 = new TeamCompositionRequest(
                10L, List.of(101L), 1, Set.of(201L), Map.of(201L, 0)
        );
        assertThatThrownBy(() -> service.evaluateComposition(req2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Skill proficiency must be between 1 and 5: 0");
    }

    @Test
    @DisplayName("A8. Nonexistent project throws ResourceNotFoundException")
    void testNonexistentProjectThrows() {
        when(projectRepository.existsById(999L)).thenReturn(false);

        TeamCompositionRequest req = new TeamCompositionRequest(999L, List.of(101L));
        assertThatThrownBy(() -> service.evaluateComposition(req))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Project not found with ID: 999");
    }

    @Test
    @DisplayName("A9. Nonexistent skill in requirements throws ResourceNotFoundException")
    void testNonexistentSkillThrows() {
        when(projectRepository.existsById(10L)).thenReturn(true);
        when(skillRepository.findById(888L)).thenReturn(Optional.empty());

        TeamCompositionRequest req = new TeamCompositionRequest(
                10L, List.of(101L), 1, Set.of(888L), Map.of(888L, 3)
        );
        assertThatThrownBy(() -> service.evaluateComposition(req))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Skill not found with ID: 888");
    }

    // ==========================================
    // B. Team Eligibility Tests
    // ==========================================

    @Test
    @DisplayName("B1. Active employee members are accepted into eligible team")
    void testActiveEmployeeMembersAccepted() {
        when(projectRepository.existsById(10L)).thenReturn(true);
        when(skillRepository.findById(201L)).thenReturn(Optional.of(skillJava));

        ProjectMembership pm1 = createMembership(emp1, ProjectMembershipRole.CONTRIBUTOR);
        ProjectMembership pm2 = createMembership(emp2, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(10L)).thenReturn(List.of(pm1, pm2));
        when(userSkillRepository.findByUserIdInWithSkill(anyCollection())).thenReturn(Collections.emptyList());
        when(workloadCapacityService.getWorkloadCapacityForEmployees(anySet())).thenReturn(Collections.emptyList());
        when(userProfileRepository.findByUserIdIn(anyCollection())).thenReturn(Collections.emptyList());

        TeamCompositionRequest req = new TeamCompositionRequest(
                10L, List.of(101L, 102L), 2, Set.of(201L), Map.of(201L, 3)
        );

        TeamCompositionEvaluation eval = service.evaluateComposition(req);

        assertThat(eval.getProposedTeamSize()).isEqualTo(2);
        assertThat(eval.getEligibleTeamSize()).isEqualTo(2);
        assertThat(eval.getEligibleEmployeeIds()).containsExactly(101L, 102L);
        assertThat(eval.getIneligibleEmployeeIds()).isEmpty();
        assertThat(eval.isTeamSizeSatisfied()).isTrue();
    }

    @Test
    @DisplayName("B2. Manager, non-member, and non-employee roles are excluded from eligible team")
    void testNonEmployeesAndNonMembersExcluded() {
        when(projectRepository.existsById(10L)).thenReturn(true);
        when(skillRepository.findById(201L)).thenReturn(Optional.of(skillJava));

        User hrUser = new User("hr@taskmatch.com", "pass", Role.HR);
        ReflectionTestUtils.setField(hrUser, "id", 2L);

        User adminUser = new User("admin@taskmatch.com", "pass", Role.ADMIN);
        ReflectionTestUtils.setField(adminUser, "id", 3L);

        ProjectMembership pmEmp1 = createMembership(emp1, ProjectMembershipRole.CONTRIBUTOR);
        ProjectMembership pmMgr = createMembership(manager, ProjectMembershipRole.LEAD);
        ProjectMembership pmHr = createMembership(hrUser, ProjectMembershipRole.CONTRIBUTOR);
        ProjectMembership pmAdmin = createMembership(adminUser, ProjectMembershipRole.CONTRIBUTOR);

        when(projectMembershipRepository.findByProjectIdWithEmployee(10L))
                .thenReturn(List.of(pmEmp1, pmMgr, pmHr, pmAdmin));
        when(userSkillRepository.findByUserIdInWithSkill(anyCollection())).thenReturn(Collections.emptyList());
        when(workloadCapacityService.getWorkloadCapacityForEmployees(anySet())).thenReturn(Collections.emptyList());
        when(userProfileRepository.findByUserIdIn(anyCollection())).thenReturn(Collections.emptyList());

        // Proposed: emp1 (eligible), manager (ineligible role), hr (ineligible role),
        // admin (ineligible role), 999L (non-member)
        TeamCompositionRequest req = new TeamCompositionRequest(
                10L, List.of(101L, 1L, 2L, 3L, 999L), 5, Set.of(201L), Map.of(201L, 3)
        );

        TeamCompositionEvaluation eval = service.evaluateComposition(req);

        assertThat(eval.getProposedTeamSize()).isEqualTo(5);
        assertThat(eval.getEligibleTeamSize()).isEqualTo(1);
        assertThat(eval.getEligibleEmployeeIds()).containsExactly(101L);
        assertThat(eval.getIneligibleEmployeeIds()).containsExactly(1L, 2L, 3L, 999L);
        assertThat(eval.isTeamSizeSatisfied()).isFalse();
        assertThat(eval.getCompositionStatus()).isEqualTo(TeamCompositionStatus.INSUFFICIENT_TEAM_SIZE);
    }

    // ==========================================
    // C. Skill Matching & Coverage Tests
    // ==========================================

    @Test
    @DisplayName("C1. Exact and above proficiency count as match; below does not match")
    void testProficiencyThresholdMatching() {
        when(projectRepository.existsById(10L)).thenReturn(true);
        when(skillRepository.findById(201L)).thenReturn(Optional.of(skillJava));

        ProjectMembership pm1 = createMembership(emp1, ProjectMembershipRole.CONTRIBUTOR);
        ProjectMembership pm2 = createMembership(emp2, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(10L)).thenReturn(List.of(pm1, pm2));

        // Required: Java >= 3
        // emp1: Java = 3 (exact match)
        // emp2: Java = 2 (deficient - does not match)
        UserSkill us1 = createUserSkill(emp1, skillJava, 3);
        UserSkill us2 = createUserSkill(emp2, skillJava, 2);
        when(userSkillRepository.findByUserIdInWithSkill(anyCollection())).thenReturn(List.of(us1, us2));
        when(workloadCapacityService.getWorkloadCapacityForEmployees(anySet())).thenReturn(Collections.emptyList());
        when(userProfileRepository.findByUserIdIn(anyCollection())).thenReturn(Collections.emptyList());

        TeamCompositionRequest req = new TeamCompositionRequest(
                10L, List.of(101L, 102L), 2, Set.of(201L), Map.of(201L, 3)
        );

        TeamCompositionEvaluation eval = service.evaluateComposition(req);

        assertThat(eval.getRequiredSkillCount()).isEqualTo(1);
        assertThat(eval.getCoveredSkillCount()).isEqualTo(1);
        assertThat(eval.getMissingSkillCount()).isEqualTo(0);
        assertThat(eval.getSkillCoveragePercentage()).isEqualTo(100.0);
        assertThat(eval.getCoveredSkills()).containsExactly("Java");
        assertThat(eval.getMissingSkills()).isEmpty();

        SkillContribution contrib = eval.getSkillContributions().getFirst();
        assertThat(contrib.isCovered()).isTrue();
        assertThat(contrib.getContributingEmployeeIds()).containsExactly(101L);
    }

    @Test
    @DisplayName("C2. Complementary skills across employees form complete team coverage")
    void testComplementarySkillCoverageAcrossTeam() {
        when(projectRepository.existsById(10L)).thenReturn(true);
        when(skillRepository.findById(201L)).thenReturn(Optional.of(skillJava));
        when(skillRepository.findById(202L)).thenReturn(Optional.of(skillSpring));
        when(skillRepository.findById(203L)).thenReturn(Optional.of(skillDocker));

        ProjectMembership pm1 = createMembership(emp1, ProjectMembershipRole.CONTRIBUTOR);
        ProjectMembership pm2 = createMembership(emp2, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(10L)).thenReturn(List.of(pm1, pm2));

        // Required: Java (3), Spring Boot (3), Docker (3)
        // emp1: Java (4), Spring Boot (3) -> covers Java, Spring
        // emp2: Docker (5) -> covers Docker
        UserSkill us1 = createUserSkill(emp1, skillJava, 4);
        UserSkill us2 = createUserSkill(emp1, skillSpring, 3);
        UserSkill us3 = createUserSkill(emp2, skillDocker, 5);
        when(userSkillRepository.findByUserIdInWithSkill(anyCollection())).thenReturn(List.of(us1, us2, us3));
        when(workloadCapacityService.getWorkloadCapacityForEmployees(anySet())).thenReturn(Collections.emptyList());
        when(userProfileRepository.findByUserIdIn(anyCollection())).thenReturn(Collections.emptyList());

        TeamCompositionRequest req = new TeamCompositionRequest(
                10L, List.of(101L, 102L), 2,
                Set.of(201L, 202L, 203L),
                Map.of(201L, 3, 202L, 3, 203L, 3)
        );

        TeamCompositionEvaluation eval = service.evaluateComposition(req);

        assertThat(eval.getRequiredSkillCount()).isEqualTo(3);
        assertThat(eval.getCoveredSkillCount()).isEqualTo(3);
        assertThat(eval.getMissingSkillCount()).isEqualTo(0);
        assertThat(eval.getSkillCoveragePercentage()).isEqualTo(100.0);
        assertThat(eval.getCoveredSkills()).containsExactly("Docker", "Java", "Spring Boot");
        assertThat(eval.getMissingSkills()).isEmpty();
        assertThat(eval.getCompositionStatus()).isEqualTo(TeamCompositionStatus.COMPLETE);

        Map<String, List<Long>> contributorsBySkill = eval.getSkillContributions().stream()
                .collect(java.util.stream.Collectors.toMap(SkillContribution::getSkillName, SkillContribution::getContributingEmployeeIds));

        assertThat(contributorsBySkill.get("Java")).containsExactly(101L);
        assertThat(contributorsBySkill.get("Spring Boot")).containsExactly(101L);
        assertThat(contributorsBySkill.get("Docker")).containsExactly(102L);
    }

    @Test
    @DisplayName("C3. Duplicate coverage preserves multiple contributors without double-counting")
    void testMultipleContributorsForSameSkill() {
        when(projectRepository.existsById(10L)).thenReturn(true);
        when(skillRepository.findById(201L)).thenReturn(Optional.of(skillJava));

        ProjectMembership pm1 = createMembership(emp1, ProjectMembershipRole.CONTRIBUTOR);
        ProjectMembership pm2 = createMembership(emp2, ProjectMembershipRole.CONTRIBUTOR);
        ProjectMembership pm3 = createMembership(emp3, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(10L)).thenReturn(List.of(pm1, pm2, pm3));

        // Both emp1 (4) and emp3 (5) cover Java >= 3
        UserSkill us1 = createUserSkill(emp1, skillJava, 4);
        UserSkill us3 = createUserSkill(emp3, skillJava, 5);
        when(userSkillRepository.findByUserIdInWithSkill(anyCollection())).thenReturn(List.of(us1, us3));
        when(workloadCapacityService.getWorkloadCapacityForEmployees(anySet())).thenReturn(Collections.emptyList());
        when(userProfileRepository.findByUserIdIn(anyCollection())).thenReturn(Collections.emptyList());

        TeamCompositionRequest req = new TeamCompositionRequest(
                10L, List.of(101L, 102L, 103L), 3, Set.of(201L), Map.of(201L, 3)
        );

        TeamCompositionEvaluation eval = service.evaluateComposition(req);

        assertThat(eval.getRequiredSkillCount()).isEqualTo(1);
        assertThat(eval.getCoveredSkillCount()).isEqualTo(1);
        assertThat(eval.getSkillCoveragePercentage()).isEqualTo(100.0);

        SkillContribution contrib = eval.getSkillContributions().getFirst();
        assertThat(contrib.getContributingEmployeeIds()).containsExactly(101L, 103L);
    }

    @Test
    @DisplayName("C4. Partial coverage with missing skills correctly computes missing count and percentage")
    void testPartialSkillCoverage() {
        when(projectRepository.existsById(10L)).thenReturn(true);
        when(skillRepository.findById(201L)).thenReturn(Optional.of(skillJava));
        when(skillRepository.findById(202L)).thenReturn(Optional.of(skillSpring));
        when(skillRepository.findById(203L)).thenReturn(Optional.of(skillDocker));

        ProjectMembership pm1 = createMembership(emp1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(10L)).thenReturn(List.of(pm1));

        // Only Java covered (1 of 3 = 33.3%)
        UserSkill us1 = createUserSkill(emp1, skillJava, 4);
        when(userSkillRepository.findByUserIdInWithSkill(anyCollection())).thenReturn(List.of(us1));
        when(workloadCapacityService.getWorkloadCapacityForEmployees(anySet())).thenReturn(Collections.emptyList());
        when(userProfileRepository.findByUserIdIn(anyCollection())).thenReturn(Collections.emptyList());

        TeamCompositionRequest req = new TeamCompositionRequest(
                10L, List.of(101L), 1,
                Set.of(201L, 202L, 203L),
                Map.of(201L, 3, 202L, 3, 203L, 3)
        );

        TeamCompositionEvaluation eval = service.evaluateComposition(req);

        assertThat(eval.getRequiredSkillCount()).isEqualTo(3);
        assertThat(eval.getCoveredSkillCount()).isEqualTo(1);
        assertThat(eval.getMissingSkillCount()).isEqualTo(2);
        assertThat(eval.getSkillCoveragePercentage()).isEqualTo(33.3);
        assertThat(eval.getCoveredSkills()).containsExactly("Java");
        assertThat(eval.getMissingSkills()).containsExactly("Docker", "Spring Boot");
        assertThat(eval.getCompositionStatus()).isEqualTo(TeamCompositionStatus.PARTIAL_SKILL_COVERAGE);
    }

    @Test
    @DisplayName("C5. Zero required skills handles division-by-zero safely and yields EMPTY_REQUIREMENTS")
    void testZeroRequiredSkillsSafeHandling() {
        when(projectRepository.existsById(10L)).thenReturn(true);

        ProjectMembership pm1 = createMembership(emp1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(10L)).thenReturn(List.of(pm1));
        when(taskRepository.findByProjectId(10L)).thenReturn(Collections.emptyList());
        when(userSkillRepository.findByUserIdInWithSkill(anyCollection())).thenReturn(Collections.emptyList());
        when(workloadCapacityService.getWorkloadCapacityForEmployees(anySet())).thenReturn(Collections.emptyList());
        when(userProfileRepository.findByUserIdIn(anyCollection())).thenReturn(Collections.emptyList());

        // No explicit skills provided and project has no tasks
        TeamCompositionRequest req = new TeamCompositionRequest(10L, List.of(101L), 1);

        TeamCompositionEvaluation eval = service.evaluateComposition(req);

        assertThat(eval.getRequiredSkillCount()).isEqualTo(0);
        assertThat(eval.getCoveredSkillCount()).isEqualTo(0);
        assertThat(eval.getMissingSkillCount()).isEqualTo(0);
        assertThat(eval.getSkillCoveragePercentage()).isEqualTo(100.0);
        assertThat(eval.getCoveredSkills()).isEmpty();
        assertThat(eval.getMissingSkills()).isEmpty();
        assertThat(eval.getCompositionStatus()).isEqualTo(TeamCompositionStatus.EMPTY_REQUIREMENTS);
    }

    @Test
    @DisplayName("C6. 0% coverage when no members meet any required proficiency")
    void testZeroPercentCoverage() {
        when(projectRepository.existsById(10L)).thenReturn(true);
        when(skillRepository.findById(201L)).thenReturn(Optional.of(skillJava));
        when(skillRepository.findById(202L)).thenReturn(Optional.of(skillSpring));

        ProjectMembership pm1 = createMembership(emp1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(10L)).thenReturn(List.of(pm1));

        // emp1 has Docker, but required are Java and Spring Boot
        UserSkill us1 = createUserSkill(emp1, skillDocker, 5);
        when(userSkillRepository.findByUserIdInWithSkill(anyCollection())).thenReturn(List.of(us1));
        when(workloadCapacityService.getWorkloadCapacityForEmployees(anySet())).thenReturn(Collections.emptyList());
        when(userProfileRepository.findByUserIdIn(anyCollection())).thenReturn(Collections.emptyList());

        TeamCompositionRequest req = new TeamCompositionRequest(
                10L, List.of(101L), 1, Set.of(201L, 202L), Map.of(201L, 3, 202L, 3)
        );

        TeamCompositionEvaluation eval = service.evaluateComposition(req);

        assertThat(eval.getRequiredSkillCount()).isEqualTo(2);
        assertThat(eval.getCoveredSkillCount()).isEqualTo(0);
        assertThat(eval.getMissingSkillCount()).isEqualTo(2);
        assertThat(eval.getSkillCoveragePercentage()).isEqualTo(0.0);
        assertThat(eval.getCoveredSkills()).isEmpty();
        assertThat(eval.getMissingSkills()).containsExactly("Java", "Spring Boot");
        assertThat(eval.getCompositionStatus()).isEqualTo(TeamCompositionStatus.PARTIAL_SKILL_COVERAGE);
    }

    // ==========================================
    // D. Derivation of Skills from Project Tasks
    // ==========================================

    @Test
    @DisplayName("D1. Derive required skills from project tasks when request skills are omitted")
    void testDeriveRequiredSkillsFromProjectTasks() {
        when(projectRepository.existsById(10L)).thenReturn(true);

        Task task1 = new Task("Task 1", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 20, null, testProject);
        ReflectionTestUtils.setField(task1, "id", 501L);

        Task task2 = new Task("Task 2", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, 15, null, testProject);
        ReflectionTestUtils.setField(task2, "id", 502L);

        when(taskRepository.findByProjectId(10L)).thenReturn(List.of(task1, task2));

        TaskSkill ts1 = new TaskSkill(task1, skillJava, 3);
        ReflectionTestUtils.setField(ts1, "id", 601L);

        TaskSkill ts2 = new TaskSkill(task2, skillJava, 4); // higher proficiency wins
        ReflectionTestUtils.setField(ts2, "id", 602L);

        TaskSkill ts3 = new TaskSkill(task2, skillDocker, 2);
        ReflectionTestUtils.setField(ts3, "id", 603L);

        when(taskSkillRepository.findByTaskIdInWithSkill(List.of(501L, 502L)))
                .thenReturn(List.of(ts1, ts2, ts3));

        ProjectMembership pm1 = createMembership(emp1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(10L)).thenReturn(List.of(pm1));

        // emp1 has Java 4 (meets max(3,4)=4) and Docker 2 (meets 2)
        UserSkill us1 = createUserSkill(emp1, skillJava, 4);
        UserSkill us2 = createUserSkill(emp1, skillDocker, 2);
        when(userSkillRepository.findByUserIdInWithSkill(anyCollection())).thenReturn(List.of(us1, us2));
        when(workloadCapacityService.getWorkloadCapacityForEmployees(anySet())).thenReturn(Collections.emptyList());
        when(userProfileRepository.findByUserIdIn(anyCollection())).thenReturn(Collections.emptyList());

        TeamCompositionRequest req = new TeamCompositionRequest(10L, List.of(101L), 1);

        TeamCompositionEvaluation eval = service.evaluateComposition(req);

        assertThat(eval.getRequiredSkillCount()).isEqualTo(2); // Java and Docker
        assertThat(eval.getCoveredSkillCount()).isEqualTo(2);
        assertThat(eval.getSkillCoveragePercentage()).isEqualTo(100.0);
        assertThat(eval.getCompositionStatus()).isEqualTo(TeamCompositionStatus.COMPLETE);

        SkillContribution javaContrib = eval.getSkillContributions().stream()
                .filter(sc -> sc.getSkillName().equals("Java"))
                .findFirst().orElseThrow();
        assertThat(javaContrib.getRequiredProficiency()).isEqualTo(4); // max proficiency preserved
    }

    // ==========================================
    // E. Team Size and Workload Context Tests
    // ==========================================

    @Test
    @DisplayName("E1. Insufficient team size triggers INSUFFICIENT_TEAM_SIZE status")
    void testInsufficientTeamSizeStatus() {
        when(projectRepository.existsById(10L)).thenReturn(true);
        when(skillRepository.findById(201L)).thenReturn(Optional.of(skillJava));

        ProjectMembership pm1 = createMembership(emp1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(10L)).thenReturn(List.of(pm1));

        UserSkill us1 = createUserSkill(emp1, skillJava, 5);
        when(userSkillRepository.findByUserIdInWithSkill(anyCollection())).thenReturn(List.of(us1));
        when(workloadCapacityService.getWorkloadCapacityForEmployees(anySet())).thenReturn(Collections.emptyList());
        when(userProfileRepository.findByUserIdIn(anyCollection())).thenReturn(Collections.emptyList());

        // All skills covered, but requested size is 3 while proposed/eligible size is 1
        TeamCompositionRequest req = new TeamCompositionRequest(
                10L, List.of(101L), 3, Set.of(201L), Map.of(201L, 3)
        );

        TeamCompositionEvaluation eval = service.evaluateComposition(req);

        assertThat(eval.getEligibleTeamSize()).isEqualTo(1);
        assertThat(eval.getRequestedTeamSize()).isEqualTo(3);
        assertThat(eval.isTeamSizeSatisfied()).isFalse();
        assertThat(eval.getCoveredSkillCount()).isEqualTo(1);
        assertThat(eval.getCompositionStatus()).isEqualTo(TeamCompositionStatus.INSUFFICIENT_TEAM_SIZE);
        assertThat(eval.getSummary()).contains("INSUFFICIENT_TEAM_SIZE");
    }

    @Test
    @DisplayName("E2. Workload and availability context accurately populated for members")
    void testWorkloadAndAvailabilityContextPopulated() {
        when(projectRepository.existsById(10L)).thenReturn(true);
        when(skillRepository.findById(201L)).thenReturn(Optional.of(skillJava));

        ProjectMembership pm1 = createMembership(emp1, ProjectMembershipRole.CONTRIBUTOR);
        when(projectMembershipRepository.findByProjectIdWithEmployee(10L)).thenReturn(List.of(pm1));

        UserSkill us1 = createUserSkill(emp1, skillJava, 4);
        when(userSkillRepository.findByUserIdInWithSkill(anyCollection())).thenReturn(List.of(us1));

        EmployeeWorkloadCapacity workload = new EmployeeWorkloadCapacity(
                101L, 2, 35.0, 40.0, 5.0, 87.5,
                35.0, 87.5, CapacityStatus.NEAR_CAPACITY
        );
        when(workloadCapacityService.getWorkloadCapacityForEmployees(anySet()))
                .thenReturn(List.of(workload));

        UserProfile profile = new UserProfile(emp1);
        profile.updateBasicInfo("Alice", "Smith", null, null, null);
        when(userProfileRepository.findByUserIdIn(anyCollection())).thenReturn(List.of(profile));

        TeamCompositionRequest req = new TeamCompositionRequest(
                10L, List.of(101L), 1, Set.of(201L), Map.of(201L, 3)
        );

        TeamCompositionEvaluation eval = service.evaluateComposition(req);

        assertThat(eval.getTeamMembers()).hasSize(1);
        TeamCompositionMemberContext memberCtx = eval.getTeamMembers().getFirst();

        assertThat(memberCtx.getEmployeeId()).isEqualTo(101L);
        assertThat(memberCtx.getEmail()).isEqualTo("emp1@taskmatch.com");
        assertThat(memberCtx.getFirstName()).isEqualTo("Alice");
        assertThat(memberCtx.getLastName()).isEqualTo("Smith");
        assertThat(memberCtx.getWorkloadHours()).isEqualTo(35.0);
        assertThat(memberCtx.getCapacityHours()).isEqualTo(40.0);
        assertThat(memberCtx.getAvailableCapacityHours()).isEqualTo(5.0);
        assertThat(memberCtx.getUtilizationPercentage()).isEqualTo(87.5);
        assertThat(memberCtx.getCapacityStatus()).isEqualTo(CapacityStatus.NEAR_CAPACITY);
        assertThat(memberCtx.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.LIMITED);
        assertThat(memberCtx.isAvailable()).isTrue();
        assertThat(memberCtx.getContributedSkillIds()).containsExactly(201L);
    }

    // ==========================================
    // F. DTO Contract Tests (equals, hashCode, toString)
    // ==========================================

    @Test
    @DisplayName("F1. SkillContribution equals, hashCode, and toString contracts")
    void testSkillContributionContracts() {
        SkillContribution c1 = new SkillContribution(201L, "Java", 3, true, List.of(101L));
        SkillContribution c2 = new SkillContribution(201L, "Java", 3, true, List.of(101L));
        SkillContribution c3 = new SkillContribution(202L, "Spring", 3, false, Collections.emptyList());

        assertThat(c1).isEqualTo(c2);
        assertThat(c1.hashCode()).isEqualTo(c2.hashCode());
        assertThat(c1).isNotEqualTo(c3);
        assertThat(c1.toString()).contains("Java", "201");
    }

    @Test
    @DisplayName("F2. TeamCompositionMemberContext equals, hashCode, and toString contracts")
    void testMemberContextContracts() {
        TeamCompositionMemberContext m1 = new TeamCompositionMemberContext(
                101L, "e@t.com", "F", "L", CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE,
                20.0, 40.0, 20.0, 50.0, true, List.of(201L)
        );
        TeamCompositionMemberContext m2 = new TeamCompositionMemberContext(
                101L, "e@t.com", "F", "L", CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE,
                20.0, 40.0, 20.0, 50.0, true, List.of(201L)
        );
        TeamCompositionMemberContext m3 = new TeamCompositionMemberContext(
                102L, "e2@t.com", "F2", "L2", CapacityStatus.OVER_CAPACITY, AvailabilityStatus.OVER_CAPACITY,
                45.0, 40.0, 0.0, 112.5, false, Collections.emptyList()
        );

        assertThat(m1).isEqualTo(m2);
        assertThat(m1.hashCode()).isEqualTo(m2.hashCode());
        assertThat(m1).isNotEqualTo(m3);
        assertThat(m1.toString()).contains("101", "e@t.com");
    }

    @Test
    @DisplayName("F3. TeamCompositionRequest and Evaluation contracts")
    void testRequestAndEvaluationContracts() {
        TeamCompositionRequest r1 = new TeamCompositionRequest(10L, List.of(101L), 1);
        TeamCompositionRequest r2 = new TeamCompositionRequest(10L, List.of(101L), 1);
        assertThat(r1).isEqualTo(r2);
        assertThat(r1.hashCode()).isEqualTo(r2.hashCode());
        assertThat(r1.toString()).contains("10", "101");

        TeamCompositionEvaluation e1 = new TeamCompositionEvaluation(
                10L, 1, 1, 1, true, 1, 1, 0, 100.0, TeamCompositionStatus.COMPLETE,
                List.of("Java"), Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                List.of(101L), List.of(101L), Collections.emptyList(), "Summary"
        );
        TeamCompositionEvaluation e2 = new TeamCompositionEvaluation(
                10L, 1, 1, 1, true, 1, 1, 0, 100.0, TeamCompositionStatus.COMPLETE,
                List.of("Java"), Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                List.of(101L), List.of(101L), Collections.emptyList(), "Summary"
        );

        assertThat(e1).isEqualTo(e2);
        assertThat(e1.hashCode()).isEqualTo(e2.hashCode());
        assertThat(e1.toString()).contains("10", "COMPLETE");
    }
}
