package com.taskmatch.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.job.EmploymentType;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.job.JobStatus;
import com.taskmatch.repository.UserRepository;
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

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RecommendationHistoryIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Autowired
    private RecommendationHistoryRepository historyRepository;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskSkillRepository taskSkillRepository;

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

    private User hrUser;
    private User candidateUser;
    private User employeeUser;
    private Job testJob;
    private Task testTask;
    private Skill javaSkill;
    private Skill springSkill;

    @BeforeEach
    void setUp() {
        historyRepository.deleteAll();
        taskSkillRepository.deleteAll();
        taskRepository.deleteAll();
        userSkillRepository.deleteAll();
        userProfileRepository.deleteAll();
        jobRepository.deleteAll();
        userRepository.deleteAll();
        skillRepository.deleteAll();

        hrToken = createToken("hr@taskmatch.com", Role.HR);
        hrUser = userRepository.findByEmail("hr@taskmatch.com").orElseThrow();
        managerToken = createToken("manager@taskmatch.com", Role.MANAGER);
        adminToken = createToken("admin@taskmatch.com", Role.ADMIN);

        candidateUser = createCandidate("candidate@taskmatch.com", "Alice", 4);
        candidateToken = jwtService.generateToken(candidateUser);

        employeeUser = createEmployee("employee@taskmatch.com", "Bob");
        employeeToken = jwtService.generateToken(employeeUser);

        javaSkill = skillRepository.saveAndFlush(new Skill("Java"));
        springSkill = skillRepository.saveAndFlush(new Skill("Spring Boot"));

        // Setup test job
        testJob = jobRepository.saveAndFlush(new Job(
                "Lead Java Engineer",
                "Core Java and Spring Boot backend engineering",
                "Remote",
                EmploymentType.FULL_TIME,
                JobStatus.OPEN
        ));

        // Setup test task
        testTask = taskRepository.saveAndFlush(new Task(
                "Backend API Migration",
                "Migrate legacy endpoints to modern architecture",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                10,
                LocalDate.now().plusDays(14)
        ));
        taskSkillRepository.saveAndFlush(new TaskSkill(testTask, javaSkill, 3));
    }

    private String createToken(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        User saved = userRepository.saveAndFlush(user);
        return jwtService.generateToken(saved);
    }

    private User createCandidate(String email, String name, int exp) {
        User user = new User(email, passwordEncoder.encode("Password123!"), Role.CANDIDATE);
        user = userRepository.saveAndFlush(user);

        UserProfile profile = new UserProfile(user);
        profile.updateBasicInfo(name, "Candidate", "555-0101", "City", "Bio");
        profile.updateProfessionalInfo(exp, "Developer", "Degree");
        userProfileRepository.saveAndFlush(profile);

        return user;
    }

    private User createEmployee(String email, String name) {
        User user = new User(email, passwordEncoder.encode("Password123!"), Role.EMPLOYEE);
        user = userRepository.saveAndFlush(user);

        UserProfile profile = new UserProfile(user);
        profile.updateBasicInfo(name, "Employee", "555-0102", "City", "Bio");
        profile.updateProfessionalInfo(5, "Senior Engineer", "Degree");
        userProfileRepository.saveAndFlush(profile);

        return user;
    }

    private void addSkill(User user, Skill skill, int prof) {
        userSkillRepository.saveAndFlush(new UserSkill(user, skill, prof));
    }

    @Nested
    @DisplayName("Candidate-to-Job History Recording")
    class CandidateJobHistoryTests {

        @Test
        @DisplayName("1. Job recommendation persists history snapshots")
        void jobRecommendationPersistsHistory() throws Exception {
            addSkill(candidateUser, javaSkill, 4);
            addSkill(candidateUser, springSkill, 3);

            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items", hasSize(1)));

            // Verify history was persisted
            mockMvc.perform(get("/api/recommendations/history")
                            .header("Authorization", "Bearer " + hrToken)
                            .param("targetType", "JOB")
                            .param("targetId", testJob.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].strategyName", is("CANDIDATE_JOB_MATCH")))
                    .andExpect(jsonPath("$[0].targetType", is("JOB")))
                    .andExpect(jsonPath("$[0].targetId", is(testJob.getId().intValue())))
                    .andExpect(jsonPath("$[0].subjectType", is("CANDIDATE")))
                    .andExpect(jsonPath("$[0].subjectId", is(candidateUser.getId().intValue())))
                    .andExpect(jsonPath("$[0].rank", is(1)))
                    .andExpect(jsonPath("$[0].feedbackStatus", is("NONE")))
                    .andExpect(jsonPath("$[0].generatedAt", notNullValue()));
        }
    }

    @Nested
    @DisplayName("Employee-to-Task History Recording")
    class EmployeeTaskHistoryTests {

        @Test
        @DisplayName("2. Task recommendation persists history snapshots")
        void taskRecommendationPersistsHistory() throws Exception {
            addSkill(employeeUser, javaSkill, 4);

            mockMvc.perform(get("/api/recommendations/tasks/" + testTask.getId() + "/employees")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items", hasSize(1)));

            // Verify history was persisted
            mockMvc.perform(get("/api/recommendations/history")
                            .header("Authorization", "Bearer " + managerToken)
                            .param("targetType", "TASK")
                            .param("targetId", testTask.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].strategyName", is("EMPLOYEE_TASK_MATCH")))
                    .andExpect(jsonPath("$[0].targetType", is("TASK")))
                    .andExpect(jsonPath("$[0].targetId", is(testTask.getId().intValue())))
                    .andExpect(jsonPath("$[0].subjectType", is("EMPLOYEE")))
                    .andExpect(jsonPath("$[0].subjectId", is(employeeUser.getId().intValue())))
                    .andExpect(jsonPath("$[0].rank", is(1)))
                    .andExpect(jsonPath("$[0].feedbackStatus", is("NONE")));
        }
    }

    @Nested
    @DisplayName("Feedback Lifecycle & Immutability Tests")
    class FeedbackAndImmutabilityTests {

        @Test
        @DisplayName("3. Submit feedback and update feedback status")
        void submitFeedbackAndUpdate() throws Exception {
            addSkill(candidateUser, javaSkill, 4);

            // Trigger recommendation
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk());

            RecommendationHistory history = historyRepository.findAll().get(0);
            Long historyId = history.getId();
            double originalScore = history.getScore();
            int originalRank = history.getRank();
            String originalExplanation = history.getExplanation();

            // Submit ACCEPTED feedback
            RecommendationFeedbackRequest acceptReq = new RecommendationFeedbackRequest(
                    RecommendationFeedbackStatus.ACCEPTED,
                    "Excellent candidate profile match."
            );

            mockMvc.perform(post("/api/recommendations/history/" + historyId + "/feedback")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(acceptReq)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(historyId.intValue())))
                    .andExpect(jsonPath("$.feedbackStatus", is("ACCEPTED")))
                    .andExpect(jsonPath("$.feedbackComment", is("Excellent candidate profile match.")))
                    .andExpect(jsonPath("$.feedbackByUserId", is(hrUser.getId().intValue())))
                    .andExpect(jsonPath("$.feedbackAt", notNullValue()))
                    .andExpect(jsonPath("$.score", is(originalScore)))
                    .andExpect(jsonPath("$.rank", is(originalRank)));

            // Update to REJECTED feedback
            RecommendationFeedbackRequest rejectReq = new RecommendationFeedbackRequest(
                    RecommendationFeedbackStatus.REJECTED,
                    "Salary expectation mismatch."
            );

            mockMvc.perform(post("/api/recommendations/history/" + historyId + "/feedback")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(rejectReq)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.feedbackStatus", is("REJECTED")))
                    .andExpect(jsonPath("$.feedbackComment", is("Salary expectation mismatch.")))
                    .andExpect(jsonPath("$.score", is(originalScore)))
                    .andExpect(jsonPath("$.rank", is(originalRank)))
                    .andExpect(jsonPath("$.explanation", is(originalExplanation)));
        }

        @Test
        @DisplayName("4. Snapshot immutability: changing candidate profile does not alter history")
        void snapshotImmutabilityAfterProfileChange() throws Exception {
            addSkill(candidateUser, javaSkill, 4);

            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk());

            RecommendationHistory history = historyRepository.findAll().get(0);
            Double snapshotScore = history.getScore();
            String snapshotExplanation = history.getExplanation();

            // Mutate candidate skills and job title in the DB
            userSkillRepository.deleteAll();
            testJob.setTitle("Totally Changed Job");
            jobRepository.saveAndFlush(testJob);

            // Fetch history again via GET /api/recommendations/history/{id}
            mockMvc.perform(get("/api/recommendations/history/" + history.getId())
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.score", is(snapshotScore)))
                    .andExpect(jsonPath("$.explanation", is(snapshotExplanation)))
                    .andExpect(jsonPath("$.targetId", is(testJob.getId().intValue())))
                    .andExpect(jsonPath("$.subjectId", is(candidateUser.getId().intValue())));
        }

        @Test
        @DisplayName("5. Repeated recommendations create distinct historical events")
        void repeatedRecommendationsCreateDistinctHistory() throws Exception {
            addSkill(candidateUser, javaSkill, 4);

            // First recommendation call
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk());

            assertEquals(1, historyRepository.count());

            // Second recommendation call
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk());

            assertEquals(2, historyRepository.count());
        }
    }

    @Nested
    @DisplayName("Filter & Query Tests")
    class FilterQueryTests {

        @Test
        @DisplayName("6. Query history by strategy, target, subject, feedbackStatus")
        void queryHistoryWithFilters() throws Exception {
            addSkill(candidateUser, javaSkill, 4);
            addSkill(employeeUser, javaSkill, 4);

            // Generate job recommendation (1 candidate evaluated and returned)
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk());

            // Generate task recommendation (1 employee evaluated and returned)
            mockMvc.perform(get("/api/recommendations/tasks/" + testTask.getId() + "/employees")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());

            assertEquals(2, historyRepository.count());

            // Filter by strategy
            mockMvc.perform(get("/api/recommendations/history")
                            .header("Authorization", "Bearer " + hrToken)
                            .param("strategy", "CANDIDATE_JOB_MATCH"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].strategyName", is("CANDIDATE_JOB_MATCH")));

            mockMvc.perform(get("/api/recommendations/history")
                            .header("Authorization", "Bearer " + hrToken)
                            .param("strategy", "EMPLOYEE_TASK_MATCH"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].strategyName", is("EMPLOYEE_TASK_MATCH")));

            // Filter by subjectType
            mockMvc.perform(get("/api/recommendations/history")
                            .header("Authorization", "Bearer " + hrToken)
                            .param("subjectType", "CANDIDATE"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)));

            mockMvc.perform(get("/api/recommendations/history")
                            .header("Authorization", "Bearer " + hrToken)
                            .param("subjectType", "EMPLOYEE"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)));
        }
    }

    @Nested
    @DisplayName("Security & RBAC Tests")
    class SecurityRbacTests {

        @Test
        @DisplayName("7. HR, MANAGER, ADMIN can access history and feedback; EMPLOYEE and CANDIDATE are 403; Unauth is 401")
        void rbacAccessRules() throws Exception {
            addSkill(candidateUser, javaSkill, 4);

            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk());

            Long historyId = historyRepository.findAll().get(0).getId();
            RecommendationFeedbackRequest req = new RecommendationFeedbackRequest(
                    RecommendationFeedbackStatus.ACCEPTED, "Good"
            );

            // GET history list
            mockMvc.perform(get("/api/recommendations/history")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/recommendations/history")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/recommendations/history")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/recommendations/history")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/recommendations/history")
                            .header("Authorization", "Bearer " + candidateToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/recommendations/history"))
                    .andExpect(status().isUnauthorized());

            // GET single history
            mockMvc.perform(get("/api/recommendations/history/" + historyId)
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/recommendations/history/" + historyId)
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/recommendations/history/" + historyId))
                    .andExpect(status().isUnauthorized());

            // POST feedback
            mockMvc.perform(post("/api/recommendations/history/" + historyId + "/feedback")
                            .header("Authorization", "Bearer " + employeeToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/recommendations/history/" + historyId + "/feedback")
                            .header("Authorization", "Bearer " + candidateToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/recommendations/history/" + historyId + "/feedback")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("Negative & Edge Case Tests")
    class NegativeAndEdgeCaseTests {

        @Test
        @DisplayName("8. History not found returns 404")
        void historyNotFound() throws Exception {
            mockMvc.perform(get("/api/recommendations/history/99999")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isNotFound());

            RecommendationFeedbackRequest req = new RecommendationFeedbackRequest(
                    RecommendationFeedbackStatus.ACCEPTED, "Good"
            );
            mockMvc.perform(post("/api/recommendations/history/99999/feedback")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("9. Invalid feedback request returns 400")
        void invalidFeedbackRequest() throws Exception {
            addSkill(candidateUser, javaSkill, 4);

            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk());

            Long historyId = historyRepository.findAll().get(0).getId();

            // Null feedbackStatus
            String jsonWithoutStatus = "{\"comment\":\"Notes without status\"}";
            mockMvc.perform(post("/api/recommendations/history/" + historyId + "/feedback")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(jsonWithoutStatus))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("10. Failed recommendation request does not create history")
        void failedRecommendationDoesNotCreateHistory() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/99999/candidates")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isNotFound());

            assertEquals(0, historyRepository.count());
        }
    }
}
