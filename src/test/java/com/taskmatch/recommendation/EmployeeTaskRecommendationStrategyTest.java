package com.taskmatch.recommendation;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.project.ProjectMembershipRole;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserProfileRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmployeeTaskRecommendationStrategyTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProjectMembershipRepository projectMembershipRepository;

    @Mock
    private TaskAssignmentRepository taskAssignmentRepository;

    @Mock
    private TaskSkillRepository taskSkillRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    private EmployeeTaskRecommendationStrategy strategy;

    private Task standaloneTask;
    private Task projectTask;
    private Project sampleProject;
    private Skill javaSkill;
    private Skill springSkill;
    private Skill dockerSkill;

    @BeforeEach
    void setUp() {
        strategy = new EmployeeTaskRecommendationStrategy(
                taskRepository,
                userRepository,
                projectMembershipRepository,
                taskAssignmentRepository,
                taskSkillRepository,
                userSkillRepository,
                userProfileRepository
        );

        sampleProject = new Project("Core Banking Project", "Core transformation", null);
        sampleProject.setId(10L);

        standaloneTask = new Task("Refactor Auth Module", "Improve JWT token rotation", TaskStatus.TODO, TaskPriority.HIGH, 10, null);
        standaloneTask.setId(100L);

        projectTask = new Task("Build Payment API", "Implement payment processing", TaskStatus.TODO, TaskPriority.HIGH, 15, null);
        projectTask.setId(200L);
        projectTask.setProject(sampleProject);

        javaSkill = new Skill("Java");
        javaSkill.setId(1L);

        springSkill = new Skill("Spring Boot");
        springSkill.setId(2L);

        dockerSkill = new Skill("Docker");
        dockerSkill.setId(3L);
    }

    private java.time.LocalDate LocalDateNow() {
        return java.time.LocalDate.now();
    }

    private User createEmployee(Long id, String email) {
        User user = new User(email, "hashedPassword", Role.EMPLOYEE);
        user.setId(id);
        return user;
    }

    private User createUser(Long id, String email, Role role) {
        User user = new User(email, "hashedPassword", role);
        user.setId(id);
        return user;
    }

    private TaskSkill createTaskSkill(Task task, Skill skill, int minProficiency) {
        TaskSkill ts = new TaskSkill(task, skill, minProficiency);
        ts.setId(task.getId() * 10 + skill.getId());
        return ts;
    }

    private UserSkill createUserSkill(User user, Skill skill, int proficiency) {
        UserSkill us = new UserSkill(user, skill, proficiency);
        us.setId(user.getId() * 10 + skill.getId());
        return us;
    }

    private TaskAssignment createAssignment(Task task, User employee) {
        TaskAssignment ta = new TaskAssignment(task, employee);
        ta.setId(task.getId() * 100 + employee.getId());
        return ta;
    }

    private ProjectMembership createMembership(Project project, User employee) {
        ProjectMembership pm = new ProjectMembership(project, employee, ProjectMembershipRole.MEMBER);
        pm.setId(project.getId() * 100 + employee.getId());
        return pm;
    }

    private UserProfile createProfile(User user, String firstName, String lastName, String jobTitle) {
        UserProfile profile = new UserProfile(user);
        profile.setId(user.getId());
        profile.updateBasicInfo(firstName, lastName, null, null, null);
        profile.updateProfessionalInfo(5, jobTitle, null);
        return profile;
    }

    // ==========================================
    // 1. Strategy Identification & Support
    // ==========================================
    @Nested
    @DisplayName("Strategy Support & Metadata")
    class StrategySupportTests {

        @Test
        @DisplayName("Strategy name is EMPLOYEE_TASK_MATCH and order is 1")
        void strategyMetadata() {
            assertThat(strategy.getName()).isEqualTo("EMPLOYEE_TASK_MATCH");
            assertThat(strategy.getOrder()).isEqualTo(1);
        }

        @Test
        @DisplayName("supports returns true for TASK target and EMPLOYEE subject")
        void supportsTaskAndEmployee() {
            RecommendationRequest request = new RecommendationRequest(
                    RecommendationTargetType.TASK, 100L, RecommendationSubjectType.EMPLOYEE
            );
            assertThat(strategy.supports(request)).isTrue();
        }

        @Test
        @DisplayName("supports returns false for null request or invalid target/subject combinations")
        void supportsRejectsInvalid() {
            assertThat(strategy.supports(null)).isFalse();
            assertThat(strategy.supports(new RecommendationRequest())).isFalse();

            // JOB + CANDIDATE
            assertThat(strategy.supports(new RecommendationRequest(
                    RecommendationTargetType.JOB, 10L, RecommendationSubjectType.CANDIDATE
            ))).isFalse();

            // TASK + CANDIDATE
            assertThat(strategy.supports(new RecommendationRequest(
                    RecommendationTargetType.TASK, 10L, RecommendationSubjectType.CANDIDATE
            ))).isFalse();

            // JOB + EMPLOYEE
            assertThat(strategy.supports(new RecommendationRequest(
                    RecommendationTargetType.JOB, 10L, RecommendationSubjectType.EMPLOYEE
            ))).isFalse();

            // PROJECT + EMPLOYEE
            assertThat(strategy.supports(new RecommendationRequest(
                    RecommendationTargetType.PROJECT, 10L, RecommendationSubjectType.EMPLOYEE
            ))).isFalse();
        }

        @Test
        @DisplayName("recommend throws IllegalArgumentException when request is unsupported")
        void recommendUnsupportedThrows() {
            RecommendationRequest unsupported = new RecommendationRequest(
                    RecommendationTargetType.JOB, 10L, RecommendationSubjectType.CANDIDATE
            );
            assertThatThrownBy(() -> strategy.recommend(unsupported))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("EmployeeTaskRecommendationStrategy does not support");
        }

        @Test
        @DisplayName("recommend throws ResourceNotFoundException when task does not exist")
        void taskNotFoundThrows() {
            when(taskRepository.findById(999L)).thenReturn(Optional.empty());

            RecommendationRequest request = new RecommendationRequest(
                    RecommendationTargetType.TASK, 999L, RecommendationSubjectType.EMPLOYEE
            );

            assertThatThrownBy(() -> strategy.recommend(request))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Task not found with ID: 999");
        }
    }

    // ==========================================
    // 2. Eligibility & Role Filtering
    // ==========================================
    @Nested
    @DisplayName("Eligibility & Role Filtering")
    class EligibilityTests {

        @Test
        @DisplayName("Only users with Role.EMPLOYEE are eligible; non-employees are excluded")
        void onlyEmployeesEligible() {
            User emp1 = createEmployee(1L, "emp1@taskmatch.com");
            User emp2 = createEmployee(2L, "emp2@taskmatch.com");

            when(taskRepository.findById(100L)).thenReturn(Optional.of(standaloneTask));
            // Only emp1 and emp2 returned by findByRole(Role.EMPLOYEE)
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(emp1, emp2));
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(userSkillRepository.findByUserIdIn(anyCollection())).thenReturn(Collections.emptyList());
            when(taskAssignmentRepository.findByEmployeeIdInWithTask(anyCollection())).thenReturn(Collections.emptyList());

            RecommendationRequest request = new RecommendationRequest(
                    RecommendationTargetType.TASK, 100L, RecommendationSubjectType.EMPLOYEE
            );

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getTotalEvaluated()).isEqualTo(2);
            assertThat(result.getItems()).hasSize(2);
            assertThat(result.getItems())
                    .allMatch(item -> item.getSubjectType() == RecommendationSubjectType.EMPLOYEE);
        }

        @Test
        @DisplayName("Already actively assigned employee to target task is excluded")
        void alreadyAssignedEmployeeExcluded() {
            User emp1 = createEmployee(1L, "emp1@taskmatch.com");
            User emp2 = createEmployee(2L, "emp2@taskmatch.com");

            when(taskRepository.findById(100L)).thenReturn(Optional.of(standaloneTask));
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(emp1, emp2));

            // emp1 is already assigned to standaloneTask (100L)
            TaskAssignment existing = createAssignment(standaloneTask, emp1);
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(List.of(existing));

            when(taskSkillRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(userSkillRepository.findByUserIdIn(List.of(2L))).thenReturn(Collections.emptyList());
            when(taskAssignmentRepository.findByEmployeeIdInWithTask(List.of(2L))).thenReturn(Collections.emptyList());

            RecommendationRequest request = new RecommendationRequest(
                    RecommendationTargetType.TASK, 100L, RecommendationSubjectType.EMPLOYEE
            );

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getTotalEvaluated()).isEqualTo(1);
            assertThat(result.getItems()).hasSize(1);
            assertThat(result.getItems().get(0).getSubjectId()).isEqualTo(2L);
        }

        @Test
        @DisplayName("Project task requires active project membership; non-members are excluded")
        void projectTaskRequiresMembership() {
            User memberEmp = createEmployee(1L, "member@taskmatch.com");
            User nonMemberEmp = createEmployee(2L, "nonmember@taskmatch.com");

            when(taskRepository.findById(200L)).thenReturn(Optional.of(projectTask));

            // Project has only memberEmp as member
            ProjectMembership membership = createMembership(sampleProject, memberEmp);
            when(projectMembershipRepository.findByProjectIdWithEmployee(10L)).thenReturn(List.of(membership));

            when(taskAssignmentRepository.findByTaskId(200L)).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskId(200L)).thenReturn(Collections.emptyList());
            when(userSkillRepository.findByUserIdIn(List.of(1L))).thenReturn(Collections.emptyList());
            when(taskAssignmentRepository.findByEmployeeIdInWithTask(List.of(1L))).thenReturn(Collections.emptyList());

            RecommendationRequest request = new RecommendationRequest(
                    RecommendationTargetType.TASK, 200L, RecommendationSubjectType.EMPLOYEE
            );

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getTotalEvaluated()).isEqualTo(1);
            assertThat(result.getItems()).hasSize(1);
            assertThat(result.getItems().get(0).getSubjectId()).isEqualTo(1L);
            assertThat(result.getItems().get(0).getExplanation()).contains("Active project member");
            assertThat(result.getItems().get(0).getMetadata()).containsEntry("projectId", 10L);
        }

        @Test
        @DisplayName("Empty candidate pool returns empty RecommendationResult with totalEvaluated = 0")
        void emptyCandidatesReturnsEmptyResult() {
            when(taskRepository.findById(100L)).thenReturn(Optional.of(standaloneTask));
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(Collections.emptyList());
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());

            RecommendationRequest request = new RecommendationRequest(
                    RecommendationTargetType.TASK, 100L, RecommendationSubjectType.EMPLOYEE
            );

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getTotalEvaluated()).isEqualTo(0);
            assertThat(result.getItems()).isEmpty();
            assertThat(result.getStrategyName()).isEqualTo("EMPLOYEE_TASK_MATCH");
        }
    }

    // ==========================================
    // 3. Skill Matching & Proficiency
    // ==========================================
    @Nested
    @DisplayName("Skill Matching & Proficiency")
    class SkillMatchingTests {

        @Test
        @DisplayName("Full proficiency match yields 100% skill score")
        void fullProficiencyMatch() {
            User emp = createEmployee(1L, "alice@taskmatch.com");
            TaskSkill reqJava = createTaskSkill(standaloneTask, javaSkill, 3);
            TaskSkill reqSpring = createTaskSkill(standaloneTask, springSkill, 2);

            UserSkill empJava = createUserSkill(emp, javaSkill, 3);
            UserSkill empSpring = createUserSkill(emp, springSkill, 4); // higher than required

            when(taskRepository.findById(100L)).thenReturn(Optional.of(standaloneTask));
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(emp));
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(List.of(reqJava, reqSpring));
            when(userSkillRepository.findByUserIdIn(List.of(1L))).thenReturn(List.of(empJava, empSpring));
            when(taskAssignmentRepository.findByEmployeeIdInWithTask(List.of(1L))).thenReturn(Collections.emptyList());

            RecommendationResult result = strategy.recommend(new RecommendationRequest(
                    RecommendationTargetType.TASK, 100L, RecommendationSubjectType.EMPLOYEE
            ));

            assertThat(result.getItems()).hasSize(1);
            RecommendationItem item = result.getItems().get(0);
            assertThat(item.getMetadata().get("skillScore")).isEqualTo(100.0);
            assertThat(item.getMetadata().get("matchedSkillsCount")).isEqualTo(2);
            assertThat(item.getMetadata().get("deficientSkillsCount")).isEqualTo(0);
            assertThat(item.getMetadata().get("missingSkillsCount")).isEqualTo(0);
            assertThat(item.getExplanation()).contains("All 2 required skills matched");
        }

        @Test
        @DisplayName("Partial proficiency match awards proportional credit")
        void partialProficiencyMatch() {
            User emp = createEmployee(1L, "bob@taskmatch.com");
            // Requires Java at proficiency 4
            TaskSkill reqJava = createTaskSkill(standaloneTask, javaSkill, 4);

            // Employee has Java at proficiency 2 (2/4 = 50% skill score)
            UserSkill empJava = createUserSkill(emp, javaSkill, 2);

            when(taskRepository.findById(100L)).thenReturn(Optional.of(standaloneTask));
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(emp));
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(List.of(reqJava));
            when(userSkillRepository.findByUserIdIn(List.of(1L))).thenReturn(List.of(empJava));
            when(taskAssignmentRepository.findByEmployeeIdInWithTask(List.of(1L))).thenReturn(Collections.emptyList());

            RecommendationResult result = strategy.recommend(new RecommendationRequest(
                    RecommendationTargetType.TASK, 100L, RecommendationSubjectType.EMPLOYEE
            ));

            RecommendationItem item = result.getItems().get(0);
            // 2/4 * 100 = 50.0 skill score
            assertThat(item.getMetadata().get("skillScore")).isEqualTo(50.0);
            assertThat(item.getMetadata().get("deficientSkillsCount")).isEqualTo(1);
            assertThat(item.getMetadata().get("missingSkillsCount")).isEqualTo(0);
            assertThat(item.getExplanation()).contains("Deficient: Java (2/4)");
        }

        @Test
        @DisplayName("Missing skill provides zero credit for that skill")
        void missingSkillZeroCredit() {
            User emp = createEmployee(1L, "carol@taskmatch.com");
            TaskSkill reqJava = createTaskSkill(standaloneTask, javaSkill, 3);
            TaskSkill reqDocker = createTaskSkill(standaloneTask, dockerSkill, 2);

            // Employee only has Java
            UserSkill empJava = createUserSkill(emp, javaSkill, 3);

            when(taskRepository.findById(100L)).thenReturn(Optional.of(standaloneTask));
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(emp));
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(List.of(reqJava, reqDocker));
            when(userSkillRepository.findByUserIdIn(List.of(1L))).thenReturn(List.of(empJava));
            when(taskAssignmentRepository.findByEmployeeIdInWithTask(List.of(1L))).thenReturn(Collections.emptyList());

            RecommendationResult result = strategy.recommend(new RecommendationRequest(
                    RecommendationTargetType.TASK, 100L, RecommendationSubjectType.EMPLOYEE
            ));

            RecommendationItem item = result.getItems().get(0);
            // 1 matched (1.0), 1 missing (0.0) -> (1.0/2) * 100 = 50.0
            assertThat(item.getMetadata().get("skillScore")).isEqualTo(50.0);
            assertThat(item.getMetadata().get("missingSkillsCount")).isEqualTo(1);
            assertThat(item.getExplanation()).contains("Missing: Docker");
        }

        @Test
        @DisplayName("Extra irrelevant employee skills do not artificially inflate skill score")
        void extraSkillsDoNotInflateScore() {
            User empWithExtra = createEmployee(1L, "extra@taskmatch.com");
            User empWithoutExtra = createEmployee(2L, "normal@taskmatch.com");

            TaskSkill reqJava = createTaskSkill(standaloneTask, javaSkill, 3);

            // Both have required Java:3
            UserSkill user1Java = createUserSkill(empWithExtra, javaSkill, 3);
            UserSkill user1Docker = createUserSkill(empWithExtra, dockerSkill, 5); // extra irrelevant
            UserSkill user1Spring = createUserSkill(empWithExtra, springSkill, 5); // extra irrelevant

            UserSkill user2Java = createUserSkill(empWithoutExtra, javaSkill, 3);

            when(taskRepository.findById(100L)).thenReturn(Optional.of(standaloneTask));
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(empWithExtra, empWithoutExtra));
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(List.of(reqJava));
            when(userSkillRepository.findByUserIdIn(List.of(1L, 2L))).thenReturn(List.of(user1Java, user1Docker, user1Spring, user2Java));
            when(taskAssignmentRepository.findByEmployeeIdInWithTask(List.of(1L, 2L))).thenReturn(Collections.emptyList());

            RecommendationResult result = strategy.recommend(new RecommendationRequest(
                    RecommendationTargetType.TASK, 100L, RecommendationSubjectType.EMPLOYEE
            ));

            RecommendationItem item1 = result.getItems().stream().filter(i -> i.getSubjectId().equals(1L)).findFirst().orElseThrow();
            RecommendationItem item2 = result.getItems().stream().filter(i -> i.getSubjectId().equals(2L)).findFirst().orElseThrow();

            assertThat(item1.getMetadata().get("skillScore")).isEqualTo(100.0);
            assertThat(item2.getMetadata().get("skillScore")).isEqualTo(100.0);
            // Neither score exceeds 100.0, both identical skill score
            assertThat(item1.getScore()).isEqualTo(item2.getScore());
        }

        @Test
        @DisplayName("Empty/zero-skill task yields 100.0 skill score per Stage 6 semantics")
        void zeroSkillTaskYields100SkillScore() {
            User emp = createEmployee(1L, "emp@taskmatch.com");

            when(taskRepository.findById(100L)).thenReturn(Optional.of(standaloneTask));
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(emp));
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(userSkillRepository.findByUserIdIn(List.of(1L))).thenReturn(Collections.emptyList());
            when(taskAssignmentRepository.findByEmployeeIdInWithTask(List.of(1L))).thenReturn(Collections.emptyList());

            RecommendationResult result = strategy.recommend(new RecommendationRequest(
                    RecommendationTargetType.TASK, 100L, RecommendationSubjectType.EMPLOYEE
            ));

            RecommendationItem item = result.getItems().get(0);
            assertThat(item.getMetadata().get("skillScore")).isEqualTo(100.0);
            assertThat(item.getMetadata().get("totalRequiredSkills")).isEqualTo(0);
            assertThat(item.getExplanation()).contains("No specific skills required for this task");
        }
    }

    // ==========================================
    // 4. Workload, Capacity & Suitability
    // ==========================================
    @Nested
    @DisplayName("Workload & Capacity Integration")
    class WorkloadAndCapacityTests {

        @Test
        @DisplayName("Employee with available capacity scores higher on capacity than overloaded employee")
        void availableCapacityScoresHigherThanOverloaded() {
            User empAvailable = createEmployee(1L, "available@taskmatch.com");
            User empOverloaded = createEmployee(2L, "overloaded@taskmatch.com");

            TaskSkill reqJava = createTaskSkill(standaloneTask, javaSkill, 3);
            UserSkill skill1 = createUserSkill(empAvailable, javaSkill, 3);
            UserSkill skill2 = createUserSkill(empOverloaded, javaSkill, 3);

            // empAvailable has 0 active tasks (10h projected for standaloneTask with 40h threshold)
            // empOverloaded has an existing 35h active task (35 + 10 = 45h projected -> overloaded)
            Task busyTask = new Task("Busy Task", "Ongoing", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 35, null);
            busyTask.setId(500L);
            TaskAssignment busyAssignment = createAssignment(busyTask, empOverloaded);

            when(taskRepository.findById(100L)).thenReturn(Optional.of(standaloneTask));
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(empAvailable, empOverloaded));
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(List.of(reqJava));
            when(userSkillRepository.findByUserIdIn(List.of(1L, 2L))).thenReturn(List.of(skill1, skill2));
            when(taskAssignmentRepository.findByEmployeeIdInWithTask(List.of(1L, 2L))).thenReturn(List.of(busyAssignment));

            RecommendationResult result = strategy.recommend(new RecommendationRequest(
                    RecommendationTargetType.TASK, 100L, RecommendationSubjectType.EMPLOYEE
            ));

            RecommendationItem itemAvailable = result.getItems().stream().filter(i -> i.getSubjectId().equals(1L)).findFirst().orElseThrow();
            RecommendationItem itemOverloaded = result.getItems().stream().filter(i -> i.getSubjectId().equals(2L)).findFirst().orElseThrow();

            // Both have 100% skill score
            assertThat(itemAvailable.getMetadata().get("skillScore")).isEqualTo(100.0);
            assertThat(itemOverloaded.getMetadata().get("skillScore")).isEqualTo(100.0);

            // Available employee has higher capacity score and higher overall score
            double capAvailable = (double) itemAvailable.getMetadata().get("capacityScore");
            double capOverloaded = (double) itemOverloaded.getMetadata().get("capacityScore");
            assertThat(capAvailable).isGreaterThan(capOverloaded);
            assertThat(itemAvailable.getScore()).isGreaterThan(itemOverloaded.getScore());

            // Rank 1 is the available employee
            assertThat(itemAvailable.getRank()).isEqualTo(1);
            assertThat(itemOverloaded.getRank()).isEqualTo(2);

            // Suitability status check
            assertThat(itemAvailable.getMetadata().get("suitabilityStatus")).isEqualTo("SUITABLE");
            assertThat(itemOverloaded.getMetadata().get("suitabilityStatus")).isEqualTo("CAPACITY_CONSTRAINED");
        }

        @Test
        @DisplayName("Completed or cancelled tasks do not count towards active workload")
        void nonActiveTasksDoNotCountTowardWorkload() {
            User emp = createEmployee(1L, "emp@taskmatch.com");

            Task doneTask = new Task("Done Task", "Completed", TaskStatus.COMPLETED, TaskPriority.LOW, 30, null);
            doneTask.setId(600L);
            TaskAssignment doneAssignment = createAssignment(doneTask, emp);

            when(taskRepository.findById(100L)).thenReturn(Optional.of(standaloneTask));
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(emp));
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(userSkillRepository.findByUserIdIn(List.of(1L))).thenReturn(Collections.emptyList());
            when(taskAssignmentRepository.findByEmployeeIdInWithTask(List.of(1L))).thenReturn(List.of(doneAssignment));

            RecommendationResult result = strategy.recommend(new RecommendationRequest(
                    RecommendationTargetType.TASK, 100L, RecommendationSubjectType.EMPLOYEE
            ));

            RecommendationItem item = result.getItems().get(0);
            assertThat(item.getMetadata().get("currentActiveTasks")).isEqualTo(0);
            assertThat(item.getMetadata().get("currentActiveHours")).isEqualTo(0);
            assertThat(item.getMetadata().get("projectedActiveHours")).isEqualTo(10);
            assertThat(item.getMetadata().get("projectedOverloaded")).isEqualTo(false);
        }
    }

    // ==========================================
    // 5. Deterministic Scoring, Tie-Breaking & Bounds
    // ==========================================
    @Nested
    @DisplayName("Deterministic Scoring, Tie-Breaking & Bounds")
    class ScoringAndRankingTests {

        @Test
        @DisplayName("Identical scores are tie-broken by ascending subjectId")
        void identicalScoresTieBrokenBySubjectIdAsc() {
            User emp3 = createEmployee(3L, "emp3@taskmatch.com");
            User emp1 = createEmployee(1L, "emp1@taskmatch.com");
            User emp2 = createEmployee(2L, "emp2@taskmatch.com");

            // Provide them out of order
            when(taskRepository.findById(100L)).thenReturn(Optional.of(standaloneTask));
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(emp3, emp1, emp2));
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(userSkillRepository.findByUserIdIn(anyCollection())).thenReturn(Collections.emptyList());
            when(taskAssignmentRepository.findByEmployeeIdInWithTask(anyCollection())).thenReturn(Collections.emptyList());

            RecommendationResult result = strategy.recommend(new RecommendationRequest(
                    RecommendationTargetType.TASK, 100L, RecommendationSubjectType.EMPLOYEE
            ));

            List<RecommendationItem> items = result.getItems();
            assertThat(items).hasSize(3);
            assertThat(items.get(0).getSubjectId()).isEqualTo(1L);
            assertThat(items.get(0).getRank()).isEqualTo(1);
            assertThat(items.get(1).getSubjectId()).isEqualTo(2L);
            assertThat(items.get(1).getRank()).isEqualTo(2);
            assertThat(items.get(2).getSubjectId()).isEqualTo(3L);
            assertThat(items.get(2).getRank()).isEqualTo(3);
        }

        @Test
        @DisplayName("Score is strictly bounded between 0.0 and 100.0")
        void scoreStrictlyBounded() {
            User emp = createEmployee(1L, "emp@taskmatch.com");

            when(taskRepository.findById(100L)).thenReturn(Optional.of(standaloneTask));
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(emp));
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(userSkillRepository.findByUserIdIn(List.of(1L))).thenReturn(Collections.emptyList());
            when(taskAssignmentRepository.findByEmployeeIdInWithTask(List.of(1L))).thenReturn(Collections.emptyList());

            RecommendationResult result = strategy.recommend(new RecommendationRequest(
                    RecommendationTargetType.TASK, 100L, RecommendationSubjectType.EMPLOYEE
            ));

            for (RecommendationItem item : result.getItems()) {
                assertThat(item.getScore()).isBetween(0.0, 100.0);
            }
        }

        @Test
        @DisplayName("Limit parameter truncates items list while totalEvaluated retains full count")
        void limitRespected() {
            List<User> employees = new ArrayList<>();
            for (long i = 1; i <= 15; i++) {
                employees.add(createEmployee(i, "emp" + i + "@taskmatch.com"));
            }

            when(taskRepository.findById(100L)).thenReturn(Optional.of(standaloneTask));
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(employees);
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(userSkillRepository.findByUserIdIn(anyCollection())).thenReturn(Collections.emptyList());
            when(taskAssignmentRepository.findByEmployeeIdInWithTask(anyCollection())).thenReturn(Collections.emptyList());

            RecommendationRequest request = new RecommendationRequest(
                    RecommendationTargetType.TASK, 100L, RecommendationSubjectType.EMPLOYEE, 5
            );

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getTotalEvaluated()).isEqualTo(15);
            assertThat(result.getItems()).hasSize(5);
            assertThat(result.getItems().get(0).getRank()).isEqualTo(1);
            assertThat(result.getItems().get(4).getRank()).isEqualTo(5);
        }
    }

    // ==========================================
    // 6. Profiles, Explanations & Metadata
    // ==========================================
    @Nested
    @DisplayName("Profiles, Explanations & Metadata")
    class ProfileAndMetadataTests {

        @Test
        @DisplayName("UserProfile populates subjectName and subjectTitle on RecommendationItem")
        void userProfilePopulatesNameAndTitle() {
            User emp = createEmployee(1L, "diana@taskmatch.com");
            UserProfile profile = createProfile(emp, "Diana", "Prince", "Senior Backend Engineer");

            when(taskRepository.findById(100L)).thenReturn(Optional.of(standaloneTask));
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(emp));
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(userSkillRepository.findByUserIdIn(List.of(1L))).thenReturn(Collections.emptyList());
            when(taskAssignmentRepository.findByEmployeeIdInWithTask(List.of(1L))).thenReturn(Collections.emptyList());
            when(userProfileRepository.findByUserIdIn(List.of(1L))).thenReturn(List.of(profile));

            RecommendationResult result = strategy.recommend(new RecommendationRequest(
                    RecommendationTargetType.TASK, 100L, RecommendationSubjectType.EMPLOYEE
            ));

            RecommendationItem item = result.getItems().get(0);
            assertThat(item.getSubjectName()).isEqualTo("Diana Prince");
            assertThat(item.getSubjectTitle()).isEqualTo("Senior Backend Engineer");
            assertThat(item.getSubjectEmail()).isEqualTo("diana@taskmatch.com");
        }

        @Test
        @DisplayName("Metadata contains all required Stage 6 suitability fields")
        void metadataContainsSuitabilityFields() {
            User emp = createEmployee(1L, "emp@taskmatch.com");
            TaskSkill reqJava = createTaskSkill(standaloneTask, javaSkill, 3);
            UserSkill empJava = createUserSkill(emp, javaSkill, 3);

            when(taskRepository.findById(100L)).thenReturn(Optional.of(standaloneTask));
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(emp));
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(List.of(reqJava));
            when(userSkillRepository.findByUserIdIn(List.of(1L))).thenReturn(List.of(empJava));
            when(taskAssignmentRepository.findByEmployeeIdInWithTask(List.of(1L))).thenReturn(Collections.emptyList());

            RecommendationResult result = strategy.recommend(new RecommendationRequest(
                    RecommendationTargetType.TASK, 100L, RecommendationSubjectType.EMPLOYEE
            ));

            Map<String, Object> meta = result.getItems().get(0).getMetadata();
            assertThat(meta).containsKey("skillScore");
            assertThat(meta).containsKey("capacityScore");
            assertThat(meta).containsKey("totalRequiredSkills");
            assertThat(meta).containsKey("matchedSkillsCount");
            assertThat(meta).containsKey("deficientSkillsCount");
            assertThat(meta).containsKey("missingSkillsCount");
            assertThat(meta).containsKey("suitabilityStatus");
            assertThat(meta).containsKey("fullyQualified");
            assertThat(meta).containsKey("currentActiveTasks");
            assertThat(meta).containsKey("currentActiveHours");
            assertThat(meta).containsKey("projectedActiveHours");
            assertThat(meta).containsKey("capacityThreshold");
            assertThat(meta).containsKey("projectedOverloaded");
            assertThat(meta).containsKey("remainingCapacityHours");
        }
    }
}
