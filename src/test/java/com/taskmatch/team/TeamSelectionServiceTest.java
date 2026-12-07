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
import com.taskmatch.workload.CapacityStatus;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeamSelectionServiceTest {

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

    private TeamSelectionScoringPolicy scoringPolicy;
    private DeterministicTeamSelectionStrategy selectionStrategy;
    private TeamSelectionService service;

    @BeforeEach
    void setUp() {
        scoringPolicy = new TeamSelectionScoringPolicy();
        selectionStrategy = new DeterministicTeamSelectionStrategy(scoringPolicy);
        service = new TeamSelectionService(
                projectRepository,
                projectMembershipRepository,
                skillRepository,
                taskRepository,
                taskSkillRepository,
                userProfileRepository,
                userSkillRepository,
                workloadCapacityService,
                selectionStrategy
        );
    }

    @Test
    @DisplayName("selectTeam throws IllegalArgumentException when request is null")
    void testSelectTeamNullRequest() {
        assertThatThrownBy(() -> service.selectTeam(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be null");
    }

    @Test
    @DisplayName("selectTeam throws IllegalArgumentException when projectId is non-positive or null")
    void testSelectTeamInvalidProjectId() {
        TeamSelectionRequest reqZero = new TeamSelectionRequest(0L, 3);
        assertThatThrownBy(() -> service.selectTeam(reqZero))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Project ID must be positive");

        TeamSelectionRequest reqNull = new TeamSelectionRequest(null, 3);
        assertThatThrownBy(() -> service.selectTeam(reqNull))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Project ID must be positive");
    }

    @Test
    @DisplayName("selectTeam throws IllegalArgumentException when team size is non-positive or exceeds maximum")
    void testSelectTeamInvalidTeamSize() {
        TeamSelectionRequest reqZero = new TeamSelectionRequest(1L, 0);
        assertThatThrownBy(() -> service.selectTeam(reqZero))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Requested team size must be positive");

        TeamSelectionRequest reqOver = new TeamSelectionRequest(1L, 101);
        assertThatThrownBy(() -> service.selectTeam(reqOver))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Requested team size exceeds maximum allowed");
    }

    @Test
    @DisplayName("selectTeam throws ResourceNotFoundException when project does not exist")
    void testSelectTeamProjectNotFound() {
        TeamSelectionRequest req = new TeamSelectionRequest(999L, 2);
        when(projectRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> service.selectTeam(req))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Project not found with ID: 999");
    }

    @Test
    @DisplayName("selectTeam throws ResourceNotFoundException when explicit skill does not exist")
    void testSelectTeamSkillNotFound() {
        TeamSelectionRequest req = new TeamSelectionRequest(1L, 2, Set.of(55L), Collections.emptyMap());
        when(projectRepository.existsById(1L)).thenReturn(true);
        when(skillRepository.findAllById(Set.of(55L))).thenReturn(Collections.emptyList());

        assertThatThrownBy(() -> service.selectTeam(req))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Skill not found with ID: 55");
        verify(skillRepository, never()).findById(any());
    }

    @Test
    @DisplayName("selectTeam returns NO_ELIGIBLE_EMPLOYEES when project has no employee members")
    void testSelectTeamNoEligibleEmployees() {
        TeamSelectionRequest req = new TeamSelectionRequest(1L, 2);
        when(projectRepository.existsById(1L)).thenReturn(true);
        when(taskRepository.findByProjectId(1L)).thenReturn(Collections.emptyList());
        when(projectMembershipRepository.findByProjectIdWithEmployee(1L)).thenReturn(Collections.emptyList());

        TeamSelectionResult result = service.selectTeam(req);

        assertThat(result.getSelectionStatus()).isEqualTo(TeamSelectionStatus.NO_ELIGIBLE_EMPLOYEES);
        assertThat(result.getSelectedTeamSize()).isEqualTo(0);
        assertThat(result.getSelectedEmployees()).isEmpty();
        assertThat(result.getExplanation()).contains("No eligible employee candidates found");
    }

    @Test
    @DisplayName("selectTeam filters out non-EMPLOYEE roles from consideration")
    void testSelectTeamFiltersOutNonEmployeeMembers() {
        TeamSelectionRequest req = new TeamSelectionRequest(1L, 2);
        when(projectRepository.existsById(1L)).thenReturn(true);
        when(taskRepository.findByProjectId(1L)).thenReturn(Collections.emptyList());

        Project project = createProject(1L, "Proj1");
        User hrUser = createUser(100L, Role.HR, "hr@test.com");
        User managerUser = createUser(101L, Role.MANAGER, "mgr@test.com");
        ProjectMembership pm1 = new ProjectMembership(project, hrUser, ProjectMembershipRole.MEMBER);
        ProjectMembership pm2 = new ProjectMembership(project, managerUser, ProjectMembershipRole.LEAD);

        when(projectMembershipRepository.findByProjectIdWithEmployee(1L)).thenReturn(List.of(pm1, pm2));

        TeamSelectionResult result = service.selectTeam(req);

        assertThat(result.getSelectionStatus()).isEqualTo(TeamSelectionStatus.NO_ELIGIBLE_EMPLOYEES);
    }

    @Test
    @DisplayName("selectTeam returns INSUFFICIENT_CANDIDATES when eligible pool is smaller than requested size")
    void testSelectTeamInsufficientCandidates() {
        TeamSelectionRequest req = new TeamSelectionRequest(1L, 3);
        when(projectRepository.existsById(1L)).thenReturn(true);
        when(taskRepository.findByProjectId(1L)).thenReturn(Collections.emptyList());

        Project project = createProject(1L, "Proj1");
        User emp1 = createUser(10L, Role.EMPLOYEE, "emp1@test.com");
        User emp2 = createUser(20L, Role.EMPLOYEE, "emp2@test.com");
        ProjectMembership pm1 = new ProjectMembership(project, emp1, ProjectMembershipRole.MEMBER);
        ProjectMembership pm2 = new ProjectMembership(project, emp2, ProjectMembershipRole.MEMBER);

        when(projectMembershipRepository.findByProjectIdWithEmployee(1L)).thenReturn(List.of(pm1, pm2));

        TeamSelectionResult result = service.selectTeam(req);

        assertThat(result.getSelectionStatus()).isEqualTo(TeamSelectionStatus.INSUFFICIENT_CANDIDATES);
        assertThat(result.getSelectedTeamSize()).isEqualTo(0);
        assertThat(result.getRequestedTeamSize()).isEqualTo(3);
        assertThat(result.getExplanation()).contains("Insufficient candidates");
    }

    @Test
    @DisplayName("selectTeam returns EMPTY_REQUIREMENTS when project has no skill requirements")
    void testSelectTeamEmptyRequirements() {
        TeamSelectionRequest req = new TeamSelectionRequest(1L, 2);
        when(projectRepository.existsById(1L)).thenReturn(true);
        when(taskRepository.findByProjectId(1L)).thenReturn(Collections.emptyList());

        Project project = createProject(1L, "Proj1");
        User emp1 = createUser(10L, Role.EMPLOYEE, "emp1@test.com");
        User emp2 = createUser(20L, Role.EMPLOYEE, "emp2@test.com");
        ProjectMembership pm1 = new ProjectMembership(project, emp1, ProjectMembershipRole.MEMBER);
        ProjectMembership pm2 = new ProjectMembership(project, emp2, ProjectMembershipRole.MEMBER);

        when(projectMembershipRepository.findByProjectIdWithEmployee(1L)).thenReturn(List.of(pm1, pm2));
        when(userSkillRepository.findByUserIdInWithSkill(anyCollection())).thenReturn(Collections.emptyList());
        when(workloadCapacityService.getWorkloadCapacityForLoadedEmployees(anyCollection())).thenReturn(List.of(
                createWorkload(10L, 0.0, 40.0, CapacityStatus.AVAILABLE),
                createWorkload(20L, 10.0, 40.0, CapacityStatus.AVAILABLE)
        ));
        when(userProfileRepository.findByUserIdIn(anySet())).thenReturn(Collections.emptyList());

        TeamSelectionResult result = service.selectTeam(req);

        assertThat(result.getSelectionStatus()).isEqualTo(TeamSelectionStatus.EMPTY_REQUIREMENTS);
        assertThat(result.getSelectedTeamSize()).isEqualTo(2);
        assertThat(result.getSkillCoveragePercentage()).isEqualTo(100.0);
        assertThat(result.getRequiredSkillCount()).isEqualTo(0);
        assertThat(result.getCoveredSkillCount()).isEqualTo(0);
        assertThat(result.getSelectedEmployees()).hasSize(2);
        assertThat(result.getExplanation()).contains("no skill requirements");
    }

    @Test
    @DisplayName("selectTeam derives skills from tasks when not specified in request")
    void testSelectTeamDerivesSkillsFromTasks() {
        TeamSelectionRequest req = new TeamSelectionRequest(1L, 1);
        when(projectRepository.existsById(1L)).thenReturn(true);

        Project project = createProject(1L, "Proj1");
        Task task1 = new Task("Task 1", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 10, null, project);
        ReflectionTestUtils.setField(task1, "id", 100L);
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(task1));

        Skill javaSkill = createSkill(5L, "Java");
        TaskSkill taskSkill = new TaskSkill(task1, javaSkill, 3);
        when(taskSkillRepository.findByTaskIdInWithSkill(List.of(100L))).thenReturn(List.of(taskSkill));

        User emp1 = createUser(10L, Role.EMPLOYEE, "emp1@test.com");
        ProjectMembership pm1 = new ProjectMembership(project, emp1, ProjectMembershipRole.MEMBER);
        when(projectMembershipRepository.findByProjectIdWithEmployee(1L)).thenReturn(List.of(pm1));

        UserSkill userSkill = new UserSkill(emp1, javaSkill, 4);
        when(userSkillRepository.findByUserIdInWithSkill(List.of(10L))).thenReturn(List.of(userSkill));
        when(workloadCapacityService.getWorkloadCapacityForLoadedEmployees(anyCollection())).thenReturn(List.of(
                createWorkload(10L, 0.0, 40.0, CapacityStatus.AVAILABLE)
        ));
        when(userProfileRepository.findByUserIdIn(anySet())).thenReturn(Collections.emptyList());

        TeamSelectionResult result = service.selectTeam(req);

        assertThat(result.getSelectionStatus()).isEqualTo(TeamSelectionStatus.SELECTED);
        assertThat(result.getRequiredSkillCount()).isEqualTo(1);
        assertThat(result.getCoveredSkillCount()).isEqualTo(1);
        assertThat(result.getSkillCoveragePercentage()).isEqualTo(100.0);
        assertThat(result.getSkillContributions()).hasSize(1);
        assertThat(result.getSkillContributions().get(0).getSkillName()).isEqualTo("Java");
        assertThat(result.getSkillContributions().get(0).isCovered()).isTrue();
    }

    @Test
    @DisplayName("selectTeam optimizes complementary skills and workload from candidate pool")
    void testSelectTeamOptimizesSkillsAndWorkload() {
        // Required skills: Java (id=1), Python (id=2), SQL (id=3)
        Skill java = createSkill(1L, "Java");
        Skill python = createSkill(2L, "Python");
        Skill sql = createSkill(3L, "SQL");

        TeamSelectionRequest req = new TeamSelectionRequest(1L, 2, Set.of(1L, 2L, 3L), Map.of(1L, 3, 2L, 3, 3L, 3));
        when(projectRepository.existsById(1L)).thenReturn(true);
        when(skillRepository.findAllById(Set.of(1L, 2L, 3L))).thenReturn(List.of(java, python, sql));

        Project project = createProject(1L, "Proj1");

        // Candidates:
        // C1 (emp10): Java(4), Python(4) - low workload (10h, util=25%)
        // C2 (emp20): SQL(4) - low workload (10h, util=25%)
        // C3 (emp30): No skills - low workload
        // C4 (emp40): Java(4), Python(4), SQL(4) - OVER_CAPACITY (util=120%)
        User emp10 = createUser(10L, Role.EMPLOYEE, "emp10@test.com");
        User emp20 = createUser(20L, Role.EMPLOYEE, "emp20@test.com");
        User emp30 = createUser(30L, Role.EMPLOYEE, "emp30@test.com");
        User emp40 = createUser(40L, Role.EMPLOYEE, "emp40@test.com");

        List<ProjectMembership> memberships = List.of(
                new ProjectMembership(project, emp10, ProjectMembershipRole.MEMBER),
                new ProjectMembership(project, emp20, ProjectMembershipRole.MEMBER),
                new ProjectMembership(project, emp30, ProjectMembershipRole.MEMBER),
                new ProjectMembership(project, emp40, ProjectMembershipRole.MEMBER)
        );
        when(projectMembershipRepository.findByProjectIdWithEmployee(1L)).thenReturn(memberships);

        List<UserSkill> userSkills = List.of(
                new UserSkill(emp10, java, 4),
                new UserSkill(emp10, python, 4),
                new UserSkill(emp20, sql, 4),
                new UserSkill(emp40, java, 4),
                new UserSkill(emp40, python, 4),
                new UserSkill(emp40, sql, 4)
        );
        when(userSkillRepository.findByUserIdInWithSkill(anyCollection())).thenReturn(userSkills);

        when(workloadCapacityService.getWorkloadCapacityForLoadedEmployees(anyCollection())).thenReturn(List.of(
                createWorkload(10L, 10.0, 40.0, CapacityStatus.AVAILABLE),
                createWorkload(20L, 10.0, 40.0, CapacityStatus.AVAILABLE),
                createWorkload(30L, 10.0, 40.0, CapacityStatus.AVAILABLE),
                createWorkload(40L, 48.0, 40.0, CapacityStatus.OVER_CAPACITY)
        ));

        UserProfile up1 = new UserProfile(emp10);
        up1.updateBasicInfo("Alice", "Smith", null, null, null);
        UserProfile up2 = new UserProfile(emp20);
        up2.updateBasicInfo("Bob", "Jones", null, null, null);
        when(userProfileRepository.findByUserIdIn(anySet())).thenReturn(List.of(up1, up2));

        TeamSelectionResult result = service.selectTeam(req);

        assertThat(result.getSelectionStatus()).isEqualTo(TeamSelectionStatus.SELECTED);
        assertThat(result.getSelectedTeamSize()).isEqualTo(2);
        // Team of 10 and 20 collectively covers Java, Python, and SQL with 100% skill coverage and healthy workload
        assertThat(result.getSkillCoveragePercentage()).isEqualTo(100.0);
        assertThat(result.getCoveredSkillCount()).isEqualTo(3);
        assertThat(result.getMissingSkillCount()).isEqualTo(0);

        List<Long> selectedIds = result.getSelectedEmployees().stream().map(TeamSelectionMember::getEmployeeId).toList();
        assertThat(selectedIds).containsExactly(10L, 20L);
    }

    @Test
    @DisplayName("selectTeam enforces minimum proficiency thresholds")
    void testSelectTeamEnforcesMinimumProficiencyThreshold() {
        Skill java = createSkill(1L, "Java");
        TeamSelectionRequest req = new TeamSelectionRequest(1L, 1, Set.of(1L), Map.of(1L, 4));
        when(projectRepository.existsById(1L)).thenReturn(true);
        when(skillRepository.findAllById(Set.of(1L))).thenReturn(List.of(java));

        Project project = createProject(1L, "Proj1");
        User emp10 = createUser(10L, Role.EMPLOYEE, "emp10@test.com");
        when(projectMembershipRepository.findByProjectIdWithEmployee(1L)).thenReturn(List.of(
                new ProjectMembership(project, emp10, ProjectMembershipRole.MEMBER)
        ));

        // Emp has proficiency 3, but required is 4 -> does NOT satisfy requirement
        when(userSkillRepository.findByUserIdInWithSkill(anyCollection())).thenReturn(List.of(
                new UserSkill(emp10, java, 3)
        ));
        when(workloadCapacityService.getWorkloadCapacityForLoadedEmployees(anyCollection())).thenReturn(List.of(
                createWorkload(10L, 0.0, 40.0, CapacityStatus.AVAILABLE)
        ));
        when(userProfileRepository.findByUserIdIn(anySet())).thenReturn(Collections.emptyList());

        TeamSelectionResult result = service.selectTeam(req);

        assertThat(result.getSelectionStatus()).isEqualTo(TeamSelectionStatus.SELECTED);
        assertThat(result.getSkillCoveragePercentage()).isEqualTo(0.0);
        assertThat(result.getCoveredSkillCount()).isEqualTo(0);
        assertThat(result.getMissingSkillCount()).isEqualTo(1);
        assertThat(result.getMissingSkills()).containsExactly("Java");
        assertThat(result.getSkillContributions().get(0).isCovered()).isFalse();
    }

    @Test
    @DisplayName("selectTeam merges maximum required proficiency when multiple tasks require same skill")
    void testSelectTeamTaskDerivedSkillsMergesMaxProficiency() {
        TeamSelectionRequest req = new TeamSelectionRequest(1L, 1);
        when(projectRepository.existsById(1L)).thenReturn(true);

        Project project = createProject(1L, "Proj1");
        Task task1 = new Task("Task 1", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 10, null, project);
        ReflectionTestUtils.setField(task1, "id", 100L);
        Task task2 = new Task("Task 2", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, 15, null, project);
        ReflectionTestUtils.setField(task2, "id", 101L);
        when(taskRepository.findByProjectId(1L)).thenReturn(List.of(task1, task2));

        Skill java = createSkill(5L, "Java");
        TaskSkill ts1 = new TaskSkill(task1, java, 2);
        TaskSkill ts2 = new TaskSkill(task2, java, 4);
        when(taskSkillRepository.findByTaskIdInWithSkill(List.of(100L, 101L))).thenReturn(List.of(ts1, ts2));

        User emp1 = createUser(10L, Role.EMPLOYEE, "emp1@test.com");
        when(projectMembershipRepository.findByProjectIdWithEmployee(1L)).thenReturn(List.of(
                new ProjectMembership(project, emp1, ProjectMembershipRole.MEMBER)
        ));

        // Emp has proficiency 3 -> does not meet the merged max proficiency 4
        when(userSkillRepository.findByUserIdInWithSkill(List.of(10L))).thenReturn(List.of(
                new UserSkill(emp1, java, 3)
        ));
        when(workloadCapacityService.getWorkloadCapacityForLoadedEmployees(anyCollection())).thenReturn(List.of(
                createWorkload(10L, 0.0, 40.0, CapacityStatus.AVAILABLE)
        ));
        when(userProfileRepository.findByUserIdIn(anySet())).thenReturn(Collections.emptyList());

        TeamSelectionResult result = service.selectTeam(req);

        assertThat(result.getSkillContributions().get(0).getRequiredProficiency()).isEqualTo(4);
        assertThat(result.getSkillContributions().get(0).isCovered()).isFalse();
    }

    @Test
    @DisplayName("selectTeam breaks ties by selecting candidate with higher available capacity")
    void testSelectTeamTieBreakingDeterministicCapacity() {
        Skill java = createSkill(1L, "Java");
        TeamSelectionRequest req = new TeamSelectionRequest(1L, 1, Set.of(1L), Map.of(1L, 3));
        when(projectRepository.existsById(1L)).thenReturn(true);
        when(skillRepository.findAllById(Set.of(1L))).thenReturn(List.of(java));

        Project project = createProject(1L, "Proj1");
        User emp1 = createUser(10L, Role.EMPLOYEE, "emp1@test.com");
        User emp2 = createUser(20L, Role.EMPLOYEE, "emp2@test.com");
        when(projectMembershipRepository.findByProjectIdWithEmployee(1L)).thenReturn(List.of(
                new ProjectMembership(project, emp1, ProjectMembershipRole.MEMBER),
                new ProjectMembership(project, emp2, ProjectMembershipRole.MEMBER)
        ));

        // Both have Java 4
        when(userSkillRepository.findByUserIdInWithSkill(anyCollection())).thenReturn(List.of(
                new UserSkill(emp1, java, 4),
                new UserSkill(emp2, java, 4)
        ));

        // emp1 has 30h available capacity (util 25%), emp2 has 10h available capacity (util 75%)
        when(workloadCapacityService.getWorkloadCapacityForLoadedEmployees(anyCollection())).thenReturn(List.of(
                createWorkload(10L, 10.0, 40.0, CapacityStatus.AVAILABLE),
                createWorkload(20L, 30.0, 40.0, CapacityStatus.NEAR_CAPACITY)
        ));
        when(userProfileRepository.findByUserIdIn(anySet())).thenReturn(Collections.emptyList());

        TeamSelectionResult result = service.selectTeam(req);

        assertThat(result.getSelectedEmployees()).hasSize(1);
        assertThat(result.getSelectedEmployees().get(0).getEmployeeId()).isEqualTo(10L);
    }

    private Project createProject(Long id, String name) {
        Project p = new Project(name, "Description", null);
        ReflectionTestUtils.setField(p, "id", id);
        return p;
    }

    private User createUser(Long id, Role role, String email) {
        User u = new User(email, "password", role);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    private Skill createSkill(Long id, String name) {
        Skill s = new Skill(name);
        ReflectionTestUtils.setField(s, "id", id);
        return s;
    }

    private EmployeeWorkloadCapacity createWorkload(Long empId, double hours, double cap, CapacityStatus status) {
        double avail = Math.max(0.0, cap - hours);
        double util = (hours / cap) * 100.0;
        return new EmployeeWorkloadCapacity(empId, 1, hours, cap, avail, util, hours, util, status);
    }
}
