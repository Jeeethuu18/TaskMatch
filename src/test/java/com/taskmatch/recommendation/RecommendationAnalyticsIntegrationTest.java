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
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RecommendationAnalyticsIntegrationTest {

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

    private User candidateUser;
    private User employeeUser;
    private Job testJob;
    private Task testTask;
    private Skill javaSkill;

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
        managerToken = createToken("manager@taskmatch.com", Role.MANAGER);
        adminToken = createToken("admin@taskmatch.com", Role.ADMIN);

        candidateUser = createCandidate("candidate@taskmatch.com", "Alice", 4);
        candidateToken = jwtService.generateToken(candidateUser);

        employeeUser = createEmployee("employee@taskmatch.com", "Bob");
        employeeToken = jwtService.generateToken(employeeUser);

        javaSkill = skillRepository.saveAndFlush(new Skill("Java"));

        testJob = jobRepository.saveAndFlush(new Job(
                "Lead Java Engineer",
                "Backend engineering",
                "Remote",
                EmploymentType.FULL_TIME,
                JobStatus.OPEN
        ));

        testTask = taskRepository.saveAndFlush(new Task(
                "API Optimization",
                "Optimize critical endpoints",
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

    private RecommendationHistory createHistoryRecord(
            String strategy,
            RecommendationTargetType targetType,
            Long targetId,
            RecommendationSubjectType subjectType,
            Long subjectId,
            int rank,
            double score,
            RecommendationFeedbackStatus status,
            LocalDateTime generatedAt
    ) {
        RecommendationHistory record = new RecommendationHistory(
                strategy, targetType, targetId, subjectType, subjectId, rank, score, "Explanation", generatedAt
        );
        record.setFeedbackStatus(status);
        return historyRepository.saveAndFlush(record);
    }

    @Nested
    @DisplayName("Overall Recommendation Analytics")
    class OverallAnalyticsTests {

        @Test
        @DisplayName("1. Returns accurate volume, feedback counts, rates, score/rank statistics, and strategy breakdowns")
        void overallAnalyticsAccuracy() throws Exception {
            LocalDateTime now = LocalDateTime.now();

            // S1: CANDIDATE_JOB_MATCH
            createHistoryRecord("CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, testJob.getId(), RecommendationSubjectType.CANDIDATE, candidateUser.getId(), 1, 95.0, RecommendationFeedbackStatus.ACCEPTED, now.minusHours(2));
            createHistoryRecord("CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, testJob.getId(), RecommendationSubjectType.CANDIDATE, candidateUser.getId() + 10, 2, 75.0, RecommendationFeedbackStatus.REJECTED, now.minusHours(1));

            // S2: EMPLOYEE_TASK_MATCH
            createHistoryRecord("EMPLOYEE_TASK_MATCH", RecommendationTargetType.TASK, testTask.getId(), RecommendationSubjectType.EMPLOYEE, employeeUser.getId(), 1, 85.0, RecommendationFeedbackStatus.IGNORED, now.minusMinutes(30));
            createHistoryRecord("EMPLOYEE_TASK_MATCH", RecommendationTargetType.TASK, testTask.getId(), RecommendationSubjectType.EMPLOYEE, employeeUser.getId() + 10, 3, 65.0, RecommendationFeedbackStatus.NONE, now);

            // Total: 4 records
            // NONE: 1, ACCEPTED: 1, REJECTED: 1, IGNORED: 1
            // Evaluated: 3
            // Feedback Coverage Rate: 3 / 4 = 75.0%
            // Acceptance Rate: 1 / 3 = 33.3%
            // Rejection Rate: 1 / 3 = 33.3%
            // Ignored Rate: 1 / 3 = 33.3%
            // Average Score: (95 + 75 + 85 + 65) / 4 = 320 / 4 = 80.0
            // Min Score: 65.0, Max Score: 95.0
            // Average Rank: (1 + 2 + 1 + 3) / 4 = 7 / 4 = 1.8 (rounded 1.75 -> 1.8)
            // Min Rank: 1, Max Rank: 3
            // Average Rank Accepted: 1.0
            // Average Rank Rejected: 2.0

            mockMvc.perform(get("/api/recommendations/analytics")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalRecommendations", is(4)))
                    .andExpect(jsonPath("$.feedbackCounts.NONE", is(1)))
                    .andExpect(jsonPath("$.feedbackCounts.ACCEPTED", is(1)))
                    .andExpect(jsonPath("$.feedbackCounts.REJECTED", is(1)))
                    .andExpect(jsonPath("$.feedbackCounts.IGNORED", is(1)))
                    .andExpect(jsonPath("$.feedbackCoverageRate", is(75.0)))
                    .andExpect(jsonPath("$.acceptanceRate", is(33.3)))
                    .andExpect(jsonPath("$.rejectionRate", is(33.3)))
                    .andExpect(jsonPath("$.ignoredRate", is(33.3)))
                    .andExpect(jsonPath("$.averageScore", is(80.0)))
                    .andExpect(jsonPath("$.minimumScore", is(65.0)))
                    .andExpect(jsonPath("$.maximumScore", is(95.0)))
                    .andExpect(jsonPath("$.averageRank", is(1.8)))
                    .andExpect(jsonPath("$.minimumRank", is(1)))
                    .andExpect(jsonPath("$.maximumRank", is(3)))
                    .andExpect(jsonPath("$.averageRankAccepted", is(1.0)))
                    .andExpect(jsonPath("$.averageRankRejected", is(2.0)))
                    // byStrategy alphabetical order
                    .andExpect(jsonPath("$.byStrategy", hasSize(2)))
                    .andExpect(jsonPath("$.byStrategy[0].strategyName", is("CANDIDATE_JOB_MATCH")))
                    .andExpect(jsonPath("$.byStrategy[0].totalRecommendations", is(2)))
                    .andExpect(jsonPath("$.byStrategy[0].acceptanceRate", is(50.0)))
                    .andExpect(jsonPath("$.byStrategy[1].strategyName", is("EMPLOYEE_TASK_MATCH")))
                    .andExpect(jsonPath("$.byStrategy[1].totalRecommendations", is(2)))
                    // score bands & rank bands
                    .andExpect(jsonPath("$.byScoreBand", hasSize(5)))
                    .andExpect(jsonPath("$.byRankBand", hasSize(5)));
        }

        @Test
        @DisplayName("2. Strategy endpoint returns strategy-level summaries matching overall results")
        void strategyEndpointReturnsSummaries() throws Exception {
            LocalDateTime now = LocalDateTime.now();
            createHistoryRecord("CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, testJob.getId(), RecommendationSubjectType.CANDIDATE, candidateUser.getId(), 1, 90.0, RecommendationFeedbackStatus.ACCEPTED, now);
            createHistoryRecord("EMPLOYEE_TASK_MATCH", RecommendationTargetType.TASK, testTask.getId(), RecommendationSubjectType.EMPLOYEE, employeeUser.getId(), 1, 80.0, RecommendationFeedbackStatus.NONE, now);

            mockMvc.perform(get("/api/recommendations/analytics/strategies")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].strategyName", is("CANDIDATE_JOB_MATCH")))
                    .andExpect(jsonPath("$[0].totalRecommendations", is(1)))
                    .andExpect(jsonPath("$[0].acceptanceRate", is(100.0)))
                    .andExpect(jsonPath("$[1].strategyName", is("EMPLOYEE_TASK_MATCH")))
                    .andExpect(jsonPath("$[1].totalRecommendations", is(1)))
                    .andExpect(jsonPath("$[1].acceptanceRate", is(0.0)));
        }
    }

    @Nested
    @DisplayName("Filter & Date Range Tests")
    class FilteringTests {

        @Test
        @DisplayName("3. Filter by strategy, target, subject, feedback status, and date range")
        void filteringAnalytics() throws Exception {
            LocalDateTime t1 = LocalDateTime.now().minusDays(3);
            LocalDateTime t2 = LocalDateTime.now().minusDays(1);

            createHistoryRecord("CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, testJob.getId(), RecommendationSubjectType.CANDIDATE, candidateUser.getId(), 1, 95.0, RecommendationFeedbackStatus.ACCEPTED, t1);
            createHistoryRecord("EMPLOYEE_TASK_MATCH", RecommendationTargetType.TASK, testTask.getId(), RecommendationSubjectType.EMPLOYEE, employeeUser.getId(), 2, 85.0, RecommendationFeedbackStatus.REJECTED, t2);

            // Filter by strategy
            mockMvc.perform(get("/api/recommendations/analytics")
                            .header("Authorization", "Bearer " + hrToken)
                            .param("strategy", "CANDIDATE_JOB_MATCH"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalRecommendations", is(1)))
                    .andExpect(jsonPath("$.byStrategy", hasSize(1)))
                    .andExpect(jsonPath("$.byStrategy[0].strategyName", is("CANDIDATE_JOB_MATCH")));

            // Filter by targetType
            mockMvc.perform(get("/api/recommendations/analytics")
                            .header("Authorization", "Bearer " + hrToken)
                            .param("targetType", "TASK"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalRecommendations", is(1)))
                    .andExpect(jsonPath("$.byStrategy[0].strategyName", is("EMPLOYEE_TASK_MATCH")));

            // Filter by feedbackStatus
            mockMvc.perform(get("/api/recommendations/analytics")
                            .header("Authorization", "Bearer " + hrToken)
                            .param("feedbackStatus", "ACCEPTED"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalRecommendations", is(1)))
                    .andExpect(jsonPath("$.acceptanceRate", is(100.0)));

            // Filter by date range (inclusive from, exclusive to)
            mockMvc.perform(get("/api/recommendations/analytics")
                            .header("Authorization", "Bearer " + hrToken)
                            .param("generatedFrom", t1.minusHours(1).toString())
                            .param("generatedTo", t1.plusHours(1).toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalRecommendations", is(1)))
                    .andExpect(jsonPath("$.byStrategy[0].strategyName", is("CANDIDATE_JOB_MATCH")));
        }

        @Test
        @DisplayName("4. Non-matching filter returns valid zero-count analytics response")
        void nonMatchingFilterReturnsZeroResponse() throws Exception {
            createHistoryRecord("CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, testJob.getId(), RecommendationSubjectType.CANDIDATE, candidateUser.getId(), 1, 95.0, RecommendationFeedbackStatus.ACCEPTED, LocalDateTime.now());

            mockMvc.perform(get("/api/recommendations/analytics")
                            .header("Authorization", "Bearer " + hrToken)
                            .param("strategy", "NON_EXISTENT_STRATEGY"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalRecommendations", is(0)))
                    .andExpect(jsonPath("$.feedbackCoverageRate", is(0.0)))
                    .andExpect(jsonPath("$.acceptanceRate", is(0.0)))
                    .andExpect(jsonPath("$.byStrategy", hasSize(0)));
        }

        @Test
        @DisplayName("5. Invalid date filter (generatedFrom after generatedTo) returns 400 Bad Request")
        void invalidDateFilterReturns400() throws Exception {
            LocalDateTime from = LocalDateTime.now();
            LocalDateTime to = LocalDateTime.now().minusDays(5);

            mockMvc.perform(get("/api/recommendations/analytics")
                            .header("Authorization", "Bearer " + hrToken)
                            .param("generatedFrom", from.toString())
                            .param("generatedTo", to.toString()))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("Security & RBAC Tests")
    class SecurityRbacTests {

        @Test
        @DisplayName("6. HR, MANAGER, ADMIN allowed (200); EMPLOYEE and CANDIDATE forbidden (403); Unauth (401)")
        void rbacAccessControl() throws Exception {
            mockMvc.perform(get("/api/recommendations/analytics")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/recommendations/analytics")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/recommendations/analytics")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/recommendations/analytics")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/recommendations/analytics")
                            .header("Authorization", "Bearer " + candidateToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/recommendations/analytics"))
                    .andExpect(status().isUnauthorized());

            // Strategy endpoint RBAC
            mockMvc.perform(get("/api/recommendations/analytics/strategies")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/recommendations/analytics/strategies")
                            .header("Authorization", "Bearer " + candidateToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/recommendations/analytics/strategies"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("Immutability & Domain Decoupling")
    class ImmutabilityTests {

        @Test
        @DisplayName("7. Analytics metrics remain completely stable when live domain entities change")
        void analyticsStabilityAfterDomainChanges() throws Exception {
            createHistoryRecord("CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, testJob.getId(), RecommendationSubjectType.CANDIDATE, candidateUser.getId(), 1, 95.0, RecommendationFeedbackStatus.ACCEPTED, LocalDateTime.now());

            // Check initial analytics
            mockMvc.perform(get("/api/recommendations/analytics")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalRecommendations", is(1)))
                    .andExpect(jsonPath("$.averageScore", is(95.0)));

            // Mutate job title, delete candidate skills, change task status
            testJob.setTitle("Completely New Title");
            jobRepository.saveAndFlush(testJob);
            userSkillRepository.deleteAll();

            // Re-check analytics - must remain identical
            mockMvc.perform(get("/api/recommendations/analytics")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalRecommendations", is(1)))
                    .andExpect(jsonPath("$.averageScore", is(95.0)));
        }
    }
}
