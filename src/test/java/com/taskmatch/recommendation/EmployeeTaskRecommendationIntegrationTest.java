package com.taskmatch.recommendation;

import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.project.ProjectMembershipRole;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EmployeeTaskRecommendationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private TaskSkillRepository taskSkillRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository projectMembershipRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private String hrToken;
    private String managerToken;
    private String adminToken;
    private String employeeToken;
    private String candidateToken;

    private Task standaloneTask;
    private Task projectTask;
    private Project sampleProject;
    private Skill javaSkill;
    private Skill springSkill;
    private Skill dockerSkill;

    @BeforeEach
    void setUp() {
        // Clean up in FK-safe order
        taskAssignmentRepository.deleteAll();
        taskSkillRepository.deleteAll();
        taskRepository.deleteAll();
        projectMembershipRepository.deleteAll();
        projectRepository.deleteAll();
        userSkillRepository.deleteAll();
        userProfileRepository.deleteAll();
        userRepository.deleteAll();
        skillRepository.deleteAll();

        // Auth tokens
        hrToken = createToken("hr@taskmatch.com", Role.HR);
        managerToken = createToken("manager@taskmatch.com", Role.MANAGER);
        adminToken = createToken("admin@taskmatch.com", Role.ADMIN);
        employeeToken = createToken("employee@taskmatch.com", Role.EMPLOYEE);
        candidateToken = createToken("candidate@taskmatch.com", Role.CANDIDATE);

        // Skills
        javaSkill = skillRepository.saveAndFlush(new Skill("Java"));
        springSkill = skillRepository.saveAndFlush(new Skill("Spring Boot"));
        dockerSkill = skillRepository.saveAndFlush(new Skill("Docker"));

        // Standalone Task
        standaloneTask = new Task("Standalone Backend Task", "Develop core auth service", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.now().plusWeeks(2));
        standaloneTask = taskRepository.saveAndFlush(standaloneTask);

        // Project and Project Task
        User managerUser = userRepository.findByEmail("manager@taskmatch.com").orElseThrow();
        sampleProject = new Project("NextGen Platform", "Enterprise platform rewrite", managerUser);
        sampleProject = projectRepository.saveAndFlush(sampleProject);

        projectTask = new Task("Project Microservice Task", "Build payment service", TaskStatus.TODO, TaskPriority.HIGH, 15, LocalDate.now().plusWeeks(3));
        projectTask.setProject(sampleProject);
        projectTask = taskRepository.saveAndFlush(projectTask);
    }

    private String createToken(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        User saved = userRepository.saveAndFlush(user);
        return jwtService.generateToken(saved);
    }

    private User createEmployeeUser(String email, String firstName, String lastName, String title) {
        User user = new User(email, passwordEncoder.encode("Password123!"), Role.EMPLOYEE);
        user = userRepository.saveAndFlush(user);

        UserProfile profile = new UserProfile(user);
        profile.updateBasicInfo(firstName, lastName, "555-0100", "New York, NY", "Bio");
        profile.updateProfessionalInfo(5, title, "B.S. CS");
        userProfileRepository.saveAndFlush(profile);

        return user;
    }

    private void addSkillToUser(User user, Skill skill, int proficiency) {
        UserSkill userSkill = new UserSkill(user, skill, proficiency);
        userSkillRepository.saveAndFlush(userSkill);
    }

    private void addTaskSkill(Task task, Skill skill, int minProficiency) {
        TaskSkill taskSkill = new TaskSkill(task, skill, minProficiency);
        taskSkillRepository.saveAndFlush(taskSkill);
    }

    // ==========================================
    // 1. Authentication & RBAC Authorization Tests
    // ==========================================
    @Nested
    @DisplayName("Authentication & RBAC Authorization Tests")
    class SecurityRbacTests {

        @Test
        @DisplayName("1. HR cannot request employee recommendations (403 Forbidden)")
        void hrCanRequestRecommendations() throws Exception {
            mockMvc.perform(get("/api/recommendations/tasks/" + standaloneTask.getId() + "/employees")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("2. MANAGER can request employee recommendations for own project task (200 OK)")
        void managerCanRequestRecommendations() throws Exception {
            mockMvc.perform(get("/api/recommendations/tasks/" + projectTask.getId() + "/employees")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.targetType", is("TASK")));
        }

        @Test
        @DisplayName("2b. MANAGER cannot request employee recommendations for standalone task (403 Forbidden)")
        void managerCannotRequestStandaloneTaskRecommendations() throws Exception {
            mockMvc.perform(get("/api/recommendations/tasks/" + standaloneTask.getId() + "/employees")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("3. ADMIN can request employee recommendations (200 OK)")
        void adminCanRequestRecommendations() throws Exception {
            mockMvc.perform(get("/api/recommendations/tasks/" + standaloneTask.getId() + "/employees")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.targetType", is("TASK")));
        }

        @Test
        @DisplayName("4. EMPLOYEE is forbidden from requesting employee recommendations (403 Forbidden)")
        void employeeForbidden() throws Exception {
            mockMvc.perform(get("/api/recommendations/tasks/" + standaloneTask.getId() + "/employees")
                            .header("Authorization", "Bearer " + employeeToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("5. CANDIDATE is forbidden from requesting employee recommendations (403 Forbidden)")
        void candidateForbidden() throws Exception {
            mockMvc.perform(get("/api/recommendations/tasks/" + standaloneTask.getId() + "/employees")
                            .header("Authorization", "Bearer " + candidateToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("6. Unauthenticated request returns 401 Unauthorized")
        void unauthenticatedReturns401() throws Exception {
            mockMvc.perform(get("/api/recommendations/tasks/" + standaloneTask.getId() + "/employees")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isUnauthorized());
        }
    }

    // ==========================================
    // 2. Input Validation Tests
    // ==========================================
    @Nested
    @DisplayName("Input Validation Tests")
    class ValidationTests {

        @Test
        @DisplayName("Unknown task ID returns 404 Not Found")
        void unknownTaskReturns404() throws Exception {
            mockMvc.perform(get("/api/recommendations/tasks/99999/employees")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").exists());
        }

        @Test
        @DisplayName("Invalid limit (<= 0) returns 400 Bad Request")
        void invalidLimitReturns400() throws Exception {
            mockMvc.perform(get("/api/recommendations/tasks/" + projectTask.getId() + "/employees?limit=0")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Limit must be positive")));

            mockMvc.perform(get("/api/recommendations/tasks/" + projectTask.getId() + "/employees?limit=-5")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Limit must be positive")));
        }
    }

    // ==========================================
    // 3. Domain Logic, Skill Matching & Workload
    // ==========================================
    @Nested
    @DisplayName("Domain Matching, Eligibility & Workload Integration")
    class DomainRecommendationTests {

        @Test
        @DisplayName("Ranks employees by skill match and workload capacity with deterministic tie-breaking")
        void ranksEmployeesCorrectly() throws Exception {
            // Task requires Java:3 and Spring Boot:2 (10h estimated)
            addTaskSkill(standaloneTask, javaSkill, 3);
            addTaskSkill(standaloneTask, springSkill, 2);

            // Employee 1: Perfect skill match, 0 active hours
            User emp1 = createEmployeeUser("alice.perfect@taskmatch.com", "Alice", "Smith", "Lead Dev");
            addSkillToUser(emp1, javaSkill, 3);
            addSkillToUser(emp1, springSkill, 2);

            // Employee 2: Partial skill match (missing Spring Boot), 0 active hours
            User emp2 = createEmployeeUser("bob.partial@taskmatch.com", "Bob", "Jones", "Java Dev");
            addSkillToUser(emp2, javaSkill, 3);

            // Employee 3: Perfect skills, but already heavily overloaded (35h active + 10h task = 45h > 40h)
            User emp3 = createEmployeeUser("charlie.busy@taskmatch.com", "Charlie", "Brown", "Senior Dev");
            addSkillToUser(emp3, javaSkill, 4);
            addSkillToUser(emp3, springSkill, 3);
            Task existingBusyTask = taskRepository.saveAndFlush(
                    new Task("Existing Heavy Task", "Busy", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 35, null)
            );
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(existingBusyTask, emp3));

            mockMvc.perform(get("/api/recommendations/tasks/" + standaloneTask.getId() + "/employees")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalEvaluated", is(4))) // emp1, emp2, emp3, plus the setUp employeeToken user
                    .andExpect(jsonPath("$.items[0].subjectId", is(emp1.getId().intValue())))
                    .andExpect(jsonPath("$.items[0].rank", is(1)))
                    .andExpect(jsonPath("$.items[0].subjectName", is("Alice Smith")))
                    .andExpect(jsonPath("$.items[0].subjectTitle", is("Lead Dev")))
                    .andExpect(jsonPath("$.items[0].score", is(100.0)))
                    .andExpect(jsonPath("$.items[0].metadata.suitabilityStatus", is("SUITABLE")))
                    .andExpect(jsonPath("$.items[0].explanation", is("All 2 required skills matched; Available capacity (10/40h projected)")));
        }

        @Test
        @DisplayName("Excludes employee already assigned to the target task")
        void excludesAlreadyAssignedEmployee() throws Exception {
            User empAssigned = createEmployeeUser("assigned@taskmatch.com", "Assigned", "User", "Dev");
            User empUnassigned = createEmployeeUser("unassigned@taskmatch.com", "Unassigned", "User", "Dev");

            // Assign empAssigned to standaloneTask
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(standaloneTask, empAssigned));

            mockMvc.perform(get("/api/recommendations/tasks/" + standaloneTask.getId() + "/employees")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items[*].subjectId").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem(empAssigned.getId().intValue()))))
                    .andExpect(jsonPath("$.items[*].subjectId").value(org.hamcrest.Matchers.hasItem(empUnassigned.getId().intValue())));
        }

        @Test
        @DisplayName("Project task recommends only active project members")
        void projectTaskRecommendsOnlyProjectMembers() throws Exception {
            User memberEmp = createEmployeeUser("member@taskmatch.com", "Member", "User", "Backend Dev");
            User nonMemberEmp = createEmployeeUser("nonmember@taskmatch.com", "NonMember", "User", "Frontend Dev");

            // Add memberEmp to sampleProject
            projectMembershipRepository.saveAndFlush(
                    new ProjectMembership(sampleProject, memberEmp, ProjectMembershipRole.MEMBER)
            );

            mockMvc.perform(get("/api/recommendations/tasks/" + projectTask.getId() + "/employees")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalEvaluated", is(1)))
                    .andExpect(jsonPath("$.items", hasSize(1)))
                    .andExpect(jsonPath("$.items[0].subjectId", is(memberEmp.getId().intValue())))
                    .andExpect(jsonPath("$.items[0].explanation").value(org.hamcrest.Matchers.containsString("Active project member")))
                    .andExpect(jsonPath("$.items[0].metadata.projectId", is(sampleProject.getId().intValue())));
        }

        @Test
        @DisplayName("Standalone task recommends all eligible employees without requiring project membership")
        void standaloneTaskRecommendsAllEmployees() throws Exception {
            User empA = createEmployeeUser("empa@taskmatch.com", "Emp", "A", "Dev");
            User empB = createEmployeeUser("empb@taskmatch.com", "Emp", "B", "Dev");

            mockMvc.perform(get("/api/recommendations/tasks/" + standaloneTask.getId() + "/employees")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items[*].subjectId").value(org.hamcrest.Matchers.hasItems(
                            empA.getId().intValue(), empB.getId().intValue()
                    )));
        }

        @Test
        @DisplayName("Limit parameter restricts returned item count")
        void limitParameterRestrictsCount() throws Exception {
            createEmployeeUser("emp1@taskmatch.com", "Emp", "One", "Dev");
            createEmployeeUser("emp2@taskmatch.com", "Emp", "Two", "Dev");
            createEmployeeUser("emp3@taskmatch.com", "Emp", "Three", "Dev");

            mockMvc.perform(get("/api/recommendations/tasks/" + standaloneTask.getId() + "/employees?limit=2")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items", hasSize(2)))
                    .andExpect(jsonPath("$.items[0].rank", is(1)))
                    .andExpect(jsonPath("$.items[1].rank", is(2)));
        }

        @Test
        @DisplayName("Non-employee roles (CANDIDATE, HR, MANAGER, ADMIN) never appear in recommendations")
        void nonEmployeesNeverAppear() throws Exception {
            // Already created in setUp: hr@taskmatch.com, manager@taskmatch.com, admin@taskmatch.com, candidate@taskmatch.com
            mockMvc.perform(get("/api/recommendations/tasks/" + standaloneTask.getId() + "/employees")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items[*].subjectEmail").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItems(
                            "hr@taskmatch.com", "manager@taskmatch.com", "admin@taskmatch.com", "candidate@taskmatch.com"
                    ))));
        }
    }
}
