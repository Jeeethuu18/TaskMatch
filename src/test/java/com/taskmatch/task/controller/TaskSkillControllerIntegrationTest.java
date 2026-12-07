package com.taskmatch.task.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskService;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.dto.TaskSkillCreateRequest;
import com.taskmatch.task.dto.TaskSkillUpdateRequest;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class TaskSkillControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private TaskSkillRepository taskSkillRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private TaskService taskService;

    private Task testTask;
    private Skill testSkill1;
    private Skill testSkill2;

    @BeforeEach
    void setUp() {
        taskSkillRepository.deleteAll();
        taskRepository.deleteAll();
        userRepository.deleteAll();

        testTask = new Task(
                "Design Architecture",
                "Design system microservices and modules",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                15,
                LocalDate.now().plusDays(7)
        );
        testTask = taskRepository.saveAndFlush(testTask);

        testSkill1 = skillRepository.findByNameIgnoreCase("Java")
                .orElseGet(() -> skillRepository.saveAndFlush(new Skill("Java")));

        testSkill2 = skillRepository.findByNameIgnoreCase("Spring Boot")
                .orElseGet(() -> skillRepository.saveAndFlush(new Skill("Spring Boot")));
    }

    private String createToken(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        User saved = userRepository.saveAndFlush(user);
        return jwtService.generateToken(saved);
    }

    @Nested
    @DisplayName("CRUD Operations")
    class CrudTests {

        @Test
        @DisplayName("POST /api/tasks/{taskId}/skills should add skill successfully")
        void shouldAddSkillSuccessfully() throws Exception {
            String token = createToken("hr.skill@example.com", Role.MANAGER);
            TaskSkillCreateRequest request = new TaskSkillCreateRequest(testSkill1.getId(), 3);

            mockMvc.perform(post("/api/tasks/" + testTask.getId() + "/skills")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id", notNullValue()))
                    .andExpect(jsonPath("$.taskId", is(testTask.getId().intValue())))
                    .andExpect(jsonPath("$.skillId", is(testSkill1.getId().intValue())))
                    .andExpect(jsonPath("$.skillName", is("Java")))
                    .andExpect(jsonPath("$.minimumProficiency", is(3)));

            assertThat(taskSkillRepository.findByTaskId(testTask.getId())).hasSize(1);
        }

        @Test
        @DisplayName("GET /api/tasks/{taskId}/skills should return skills for authorized roles and block unauthorized")
        void shouldGetSkillsByTaskSuccessfully() throws Exception {
            User employee = new User("emp.skill@example.com", passwordEncoder.encode("Password123!"), Role.EMPLOYEE);
            employee = userRepository.saveAndFlush(employee);
            String token = jwtService.generateToken(employee);
            taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill1, 4));
            taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill2, 2));

            // Unassigned employee -> 403
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/skills")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());

            String mgrToken = createToken("mgr.skill.read@example.com", Role.MANAGER);
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/skills")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].minimumProficiency", notNullValue()))
                    .andExpect(jsonPath("$[1].minimumProficiency", notNullValue()));
        }

        @Test
        @DisplayName("PUT /api/tasks/{taskId}/skills/{skillId} should update minimum proficiency successfully")
        void shouldUpdateSkillSuccessfully() throws Exception {
            String token = createToken("mgr.skill@example.com", Role.MANAGER);
            taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill1, 2));

            TaskSkillUpdateRequest updateRequest = new TaskSkillUpdateRequest(5);

            mockMvc.perform(put("/api/tasks/" + testTask.getId() + "/skills/" + testSkill1.getId())
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(updateRequest)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.minimumProficiency", is(5)));

            TaskSkill updated = taskSkillRepository.findByTaskIdAndSkillId(testTask.getId(), testSkill1.getId()).orElseThrow();
            assertThat(updated.getMinimumProficiency()).isEqualTo(5);
        }

        @Test
        @DisplayName("DELETE /api/tasks/{taskId}/skills/{skillId} should remove skill successfully")
        void shouldRemoveSkillSuccessfully() throws Exception {
            String token = createToken("hr.delete.skill@example.com", Role.MANAGER);
            taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill1, 3));

            mockMvc.perform(delete("/api/tasks/" + testTask.getId() + "/skills/" + testSkill1.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNoContent());

            assertThat(taskSkillRepository.findByTaskIdAndSkillId(testTask.getId(), testSkill1.getId())).isEmpty();
        }
    }

    @Nested
    @DisplayName("Validation Tests")
    class ValidationTests {

        @Test
        @DisplayName("POST with null skill ID should return 400 Bad Request")
        void shouldRejectNullSkillId() throws Exception {
            String token = createToken("hr.val1@example.com", Role.MANAGER);
            TaskSkillCreateRequest request = new TaskSkillCreateRequest(null, 3);

            mockMvc.perform(post("/api/tasks/" + testTask.getId() + "/skills")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", notNullValue()));
        }

        @Test
        @DisplayName("POST with null minimum proficiency should return 400 Bad Request")
        void shouldRejectNullProficiency() throws Exception {
            String token = createToken("hr.val2@example.com", Role.MANAGER);
            TaskSkillCreateRequest request = new TaskSkillCreateRequest(testSkill1.getId(), null);

            mockMvc.perform(post("/api/tasks/" + testTask.getId() + "/skills")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", notNullValue()));
        }

        @Test
        @DisplayName("POST with proficiency < 1 should return 400 Bad Request")
        void shouldRejectProficiencyBelowOne() throws Exception {
            String token = createToken("hr.val3@example.com", Role.MANAGER);
            TaskSkillCreateRequest request = new TaskSkillCreateRequest(testSkill1.getId(), 0);

            mockMvc.perform(post("/api/tasks/" + testTask.getId() + "/skills")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", notNullValue()));
        }

        @Test
        @DisplayName("POST with proficiency > 5 should return 400 Bad Request")
        void shouldRejectProficiencyAboveFive() throws Exception {
            String token = createToken("hr.val4@example.com", Role.MANAGER);
            TaskSkillCreateRequest request = new TaskSkillCreateRequest(testSkill1.getId(), 6);

            mockMvc.perform(post("/api/tasks/" + testTask.getId() + "/skills")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", notNullValue()));
        }

        @Test
        @DisplayName("PUT with proficiency outside 1-5 should return 400 Bad Request")
        void shouldRejectInvalidProficiencyOnPut() throws Exception {
            String token = createToken("mgr.val5@example.com", Role.MANAGER);
            taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill1, 3));
            TaskSkillUpdateRequest updateRequest = new TaskSkillUpdateRequest(10);

            mockMvc.perform(put("/api/tasks/" + testTask.getId() + "/skills/" + testSkill1.getId())
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(updateRequest)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", notNullValue()));
        }
    }

    @Nested
    @DisplayName("Error Handling & Resource Tests")
    class ErrorHandlingTests {

        @Test
        @DisplayName("POST duplicate skill on task should return 409 Conflict")
        void shouldReturn409OnDuplicateSkill() throws Exception {
            String token = createToken("hr.dup@example.com", Role.MANAGER);
            taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill1, 3));

            TaskSkillCreateRequest request = new TaskSkillCreateRequest(testSkill1.getId(), 4);

            mockMvc.perform(post("/api/tasks/" + testTask.getId() + "/skills")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error", is("Skill is already required for this task")));
        }

        @Test
        @DisplayName("POST with non-existent task should return 404 Not Found")
        void shouldReturn404ForMissingTaskOnPost() throws Exception {
            String token = createToken("hr.notask@example.com", Role.MANAGER);
            TaskSkillCreateRequest request = new TaskSkillCreateRequest(testSkill1.getId(), 3);

            mockMvc.perform(post("/api/tasks/99999/skills")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Task not found with ID: 99999")));
        }

        @Test
        @DisplayName("POST with non-existent skill should return 404 Not Found")
        void shouldReturn404ForMissingSkillOnPost() throws Exception {
            String token = createToken("hr.noskill@example.com", Role.MANAGER);
            TaskSkillCreateRequest request = new TaskSkillCreateRequest(99999L, 3);

            mockMvc.perform(post("/api/tasks/" + testTask.getId() + "/skills")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Skill not found with ID: 99999")));
        }

        @Test
        @DisplayName("PUT with non-existent TaskSkill association should return 404 Not Found")
        void shouldReturn404ForMissingAssociationOnPut() throws Exception {
            String token = createToken("mgr.noassoc@example.com", Role.MANAGER);
            TaskSkillUpdateRequest updateRequest = new TaskSkillUpdateRequest(4);

            mockMvc.perform(put("/api/tasks/" + testTask.getId() + "/skills/" + testSkill2.getId())
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(updateRequest)))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Required skill not found for task ID: " + testTask.getId() + " and skill ID: " + testSkill2.getId())));
        }

        @Test
        @DisplayName("DELETE with non-existent TaskSkill association should return 404 Not Found")
        void shouldReturn404ForMissingAssociationOnDelete() throws Exception {
            String token = createToken("hr.noassocdel@example.com", Role.MANAGER);

            mockMvc.perform(delete("/api/tasks/" + testTask.getId() + "/skills/" + testSkill2.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Required skill not found for task ID: " + testTask.getId() + " and skill ID: " + testSkill2.getId())));
        }
    }

    @Nested
    @DisplayName("Security & Authorization Tests")
    class SecurityTests {

        @Test
        @DisplayName("Unauthenticated mutations should return 401 Unauthorized")
        void unauthenticatedMutationsReturn401() throws Exception {
            TaskSkillCreateRequest createRequest = new TaskSkillCreateRequest(testSkill1.getId(), 3);
            TaskSkillUpdateRequest updateRequest = new TaskSkillUpdateRequest(4);

            mockMvc.perform(post("/api/tasks/" + testTask.getId() + "/skills")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(createRequest)))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(put("/api/tasks/" + testTask.getId() + "/skills/" + testSkill1.getId())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(updateRequest)))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(delete("/api/tasks/" + testTask.getId() + "/skills/" + testSkill1.getId()))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("EMPLOYEE, CANDIDATE, and HR roles should receive 403 on mutations")
        void nonManagerialRolesReceive403OnMutations() throws Exception {
            TaskSkillCreateRequest createReq = new TaskSkillCreateRequest(testSkill1.getId(), 3);
            TaskSkillUpdateRequest updateReq = new TaskSkillUpdateRequest(4);

            for (Role role : List.of(Role.EMPLOYEE, Role.CANDIDATE, Role.HR)) {
                String token = createToken("forbid." + role.name().toLowerCase() + "@example.com", role);

                mockMvc.perform(post("/api/tasks/" + testTask.getId() + "/skills")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(createReq)))
                        .andExpect(status().isForbidden());

                mockMvc.perform(put("/api/tasks/" + testTask.getId() + "/skills/" + testSkill1.getId())
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(updateReq)))
                        .andExpect(status().isForbidden());

                mockMvc.perform(delete("/api/tasks/" + testTask.getId() + "/skills/" + testSkill1.getId())
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }

        @Test
        @DisplayName("MANAGER and ADMIN roles should successfully mutate TaskSkills")
        void hrAndManagerCanMutateTaskSkills() throws Exception {
            for (Role role : List.of(Role.MANAGER, Role.ADMIN)) {
                String token = createToken("allowed." + role.name().toLowerCase() + "@example.com", role);

                Task task = taskRepository.saveAndFlush(new Task("Role Test " + role.name(), "Desc", TaskStatus.TODO, TaskPriority.LOW, 2, null));
                TaskSkillCreateRequest createReq = new TaskSkillCreateRequest(testSkill1.getId(), 2);

                mockMvc.perform(post("/api/tasks/" + task.getId() + "/skills")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(createReq)))
                        .andExpect(status().isCreated());
            }
        }

        @Test
        @DisplayName("MANAGER and ADMIN can GET /api/tasks/{taskId}/skills; CANDIDATE, HR, unassigned EMPLOYEE get 403")
        void allAuthenticatedRolesCanGetTaskSkills() throws Exception {
            taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill1, 3));

            for (Role role : List.of(Role.MANAGER, Role.ADMIN)) {
                String token = createToken("getall." + role.name().toLowerCase() + "@example.com", role);

                mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/skills")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$", hasSize(1)));
            }
            for (Role unauthorized : List.of(Role.CANDIDATE, Role.HR, Role.EMPLOYEE)) {
                String token = createToken("forbid." + unauthorized.name().toLowerCase() + "@example.com", unauthorized);

                mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/skills")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }
    }

    @Nested
    @DisplayName("Task Deletion Integrity Regression Test")
    class TaskDeletionIntegrityTests {

        @Test
        @DisplayName("Deleting a task with TaskSkill records should clean up TaskSkills and preserve Skills")
        void shouldCleanUpTaskSkillsWhenTaskIsDeleted() throws Exception {
            String token = createToken("hr.cascade@example.com", Role.HR);

            Task task = taskRepository.saveAndFlush(new Task("Task To Delete", "D", TaskStatus.TODO, TaskPriority.LOW, 2, null));
            TaskSkill ts1 = taskSkillRepository.saveAndFlush(new TaskSkill(task, testSkill1, 3));
            TaskSkill ts2 = taskSkillRepository.saveAndFlush(new TaskSkill(task, testSkill2, 4));

            assertThat(taskSkillRepository.findByTaskId(task.getId())).hasSize(2);

            // Execute task deletion via TaskService
            taskService.deleteTask(task.getId());

            // TaskSkill records should be deleted
            assertThat(taskSkillRepository.findByTaskId(task.getId())).isEmpty();

            // Task should no longer exist
            assertThat(taskRepository.findById(task.getId())).isEmpty();

            // Skills themselves must still exist intact
            assertThat(skillRepository.findById(testSkill1.getId())).isPresent();
            assertThat(skillRepository.findById(testSkill2.getId())).isPresent();
        }
    }
}
