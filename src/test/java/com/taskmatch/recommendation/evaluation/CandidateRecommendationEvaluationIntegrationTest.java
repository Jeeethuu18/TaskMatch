package com.taskmatch.recommendation.evaluation;

import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.job.EmploymentType;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.job.JobStatus;
import com.taskmatch.recommendation.RecommendationFeedbackStatus;
import com.taskmatch.recommendation.RecommendationHistory;
import com.taskmatch.recommendation.RecommendationHistoryRepository;
import com.taskmatch.recommendation.RecommendationSubjectType;
import com.taskmatch.recommendation.RecommendationTargetType;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserProfileRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import java.time.LocalDateTime;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CandidateRecommendationEvaluationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private RecommendationHistoryRepository recommendationHistoryRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private String hrToken;
    private String managerToken;
    private String adminToken;
    private String employeeToken;
    private String candidateToken;

    private Job testJob;
    private Skill javaSkill;
    private Skill springSkill;

    @BeforeEach
    void setUp() {
        recommendationHistoryRepository.deleteAll();
        userSkillRepository.deleteAll();
        userProfileRepository.deleteAll();
        jobRepository.deleteAll();
        userRepository.deleteAll();
        skillRepository.deleteAll();

        hrToken = createToken("hr@taskmatch.com", Role.HR);
        managerToken = createToken("manager@taskmatch.com", Role.MANAGER);
        adminToken = createToken("admin@taskmatch.com", Role.ADMIN);
        employeeToken = createToken("employee@taskmatch.com", Role.EMPLOYEE);
        candidateToken = createToken("candidate@taskmatch.com", Role.CANDIDATE);

        javaSkill = skillRepository.saveAndFlush(new Skill("Java"));
        springSkill = skillRepository.saveAndFlush(new Skill("Spring Boot"));

        testJob = new Job(
                "Senior Java Engineer",
                "Requires Java and Spring Boot experience",
                "New York, NY",
                EmploymentType.FULL_TIME,
                JobStatus.OPEN
        );
        testJob = jobRepository.saveAndFlush(testJob);
    }

    private String createToken(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        User saved = userRepository.saveAndFlush(user);
        return jwtService.generateToken(saved);
    }

    private User createCandidateUser(String email, String firstName, String lastName, int yearsExp, String location, String bio) {
        User user = new User(email, passwordEncoder.encode("Password123!"), Role.CANDIDATE);
        user = userRepository.saveAndFlush(user);

        UserProfile profile = new UserProfile(user);
        profile.updateBasicInfo(firstName, lastName, "555-0100", location, bio);
        profile.updateProfessionalInfo(yearsExp, "Software Engineer", "B.S. CS");
        userProfileRepository.saveAndFlush(profile);

        return user;
    }

    private void addSkillToUser(User user, Skill skill, int proficiency) {
        UserSkill userSkill = new UserSkill(user, skill, proficiency);
        userSkillRepository.saveAndFlush(userSkill);
    }

    @Nested
    @DisplayName("Security & RBAC Authorization Tests")
    class SecurityRbacTests {

        @Test
        @DisplayName("HR can access evaluation endpoint (200 OK)")
        void hrCanAccessEvaluation() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/evaluation")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.jobId", is(testJob.getId().intValue())))
                    .andExpect(jsonPath("$.existingStrategyName", is("CANDIDATE_JOB_MATCH")))
                    .andExpect(jsonPath("$.knnStrategyName", is("CANDIDATE_JOB_KNN")));
        }

        @Test
        @DisplayName("MANAGER cannot access evaluation endpoint (403 Forbidden)")
        void managerCanAccessEvaluation() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/evaluation")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("ADMIN can access evaluation endpoint (200 OK)")
        void adminCanAccessEvaluation() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/evaluation")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.jobId", is(testJob.getId().intValue())));
        }

        @Test
        @DisplayName("EMPLOYEE receives 403 Forbidden")
        void employeeReceives403Forbidden() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/evaluation")
                            .header("Authorization", "Bearer " + employeeToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("CANDIDATE receives 403 Forbidden")
        void candidateReceives403Forbidden() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/evaluation")
                            .header("Authorization", "Bearer " + candidateToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Unauthenticated request receives 401 Unauthorized")
        void unauthenticatedReceives401Unauthorized() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/evaluation")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("Validation and Error Handling Tests")
    class ValidationTests {

        @Test
        @DisplayName("Nonexistent job returns 404 Not Found")
        void nonexistentJobReturns404() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/999999/candidates/evaluation")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Job not found with ID: 999999")));
        }

        @Test
        @DisplayName("Invalid limit returns 400 Bad Request")
        void invalidLimitReturns400() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/evaluation?limit=0")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Limit must be positive")));

            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/evaluation?limit=-3")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Limit must be positive")));
        }
    }

    @Nested
    @DisplayName("Evaluation End-to-End Workflows")
    class EvaluationWorkflowTests {

        @Test
        @DisplayName("Empty candidate pool returns 200 with zeroed metrics")
        void emptyCandidatePool() throws Exception {
            userSkillRepository.deleteAll();
            userProfileRepository.deleteAll();
            userRepository.deleteAll();

            String freshHrToken = createToken("fresh_hr@taskmatch.com", Role.HR);
            Job freshJob = jobRepository.saveAndFlush(new Job("Job", "Desc", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN));

            mockMvc.perform(get("/api/recommendations/jobs/" + freshJob.getId() + "/candidates/evaluation")
                            .header("Authorization", "Bearer " + freshHrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalCandidatesEvaluated", is(0)))
                    .andExpect(jsonPath("$.topCandidateAgreement", is(false)))
                    .andExpect(jsonPath("$.overlapAtK", is(0)))
                    .andExpect(jsonPath("$.overlapRateAtK", is(0.0)))
                    .andExpect(jsonPath("$.comparisons", empty()));
        }

        @Test
        @DisplayName("Full evaluation comparison with multiple candidates")
        void fullEvaluationWorkflow() throws Exception {
            // Seed 3 candidates with varying profiles
            User candA = createCandidateUser("a@test.com", "Alice", "Smith", 5, "New York, NY", "Senior backend developer");
            addSkillToUser(candA, javaSkill, 4);
            addSkillToUser(candA, springSkill, 3);

            User candB = createCandidateUser("b@test.com", "Bob", "Jones", 2, "New York, NY", "Junior developer");
            addSkillToUser(candB, javaSkill, 2);

            User candC = createCandidateUser("c@test.com", "Charlie", "Brown", 0, "Chicago, IL", "Beginner");

            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/evaluation?limit=5")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.jobId", is(testJob.getId().intValue())))
                    .andExpect(jsonPath("$.requestedK", is(5)))
                    .andExpect(jsonPath("$.totalCandidatesEvaluated", greaterThanOrEqualTo(4))) // A, B, C + 1 from setUp
                    .andExpect(jsonPath("$.existingStrategyName", is("CANDIDATE_JOB_MATCH")))
                    .andExpect(jsonPath("$.knnStrategyName", is("CANDIDATE_JOB_KNN")))
                    .andExpect(jsonPath("$.overlapAtK", greaterThan(0)))
                    .andExpect(jsonPath("$.overlapRateAtK", greaterThan(0.0)))
                    .andExpect(jsonPath("$.existingAverageScore", greaterThan(0.0)))
                    .andExpect(jsonPath("$.knnAverageScore", greaterThan(0.0)))
                    .andExpect(jsonPath("$.comparisons", notNullValue()))
                    .andExpect(jsonPath("$.comparisons[0].candidateId", notNullValue()))
                    .andExpect(jsonPath("$.comparisons[0].existingRank", notNullValue()))
                    .andExpect(jsonPath("$.comparisons[0].knnRank", notNullValue()));
        }

        @Test
        @DisplayName("Default limit is 10 when limit parameter is omitted")
        void defaultLimitIs10() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/evaluation")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.requestedK", is(10)));
        }

        @Test
        @DisplayName("Evaluation with historical feedback records for CANDIDATE_JOB_MATCH")
        void evaluationWithHistoricalFeedback() throws Exception {
            User cand = createCandidateUser("feedback_cand@test.com", "Fed", "Back", 4, "New York, NY", "Bio");

            LocalDateTime now = java.time.LocalDateTime.now();
            RecommendationHistory history = new RecommendationHistory(
                    "CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, testJob.getId(),
                    RecommendationSubjectType.CANDIDATE, cand.getId(), 1, 95.0, "Great fit", now
            );
            history.setFeedbackStatus(RecommendationFeedbackStatus.ACCEPTED);
            history.setFeedbackComment("Hired");
            history.setFeedbackByUserId(99L);
            history.setFeedbackAt(now);
            recommendationHistoryRepository.saveAndFlush(history);

            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/evaluation")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.feedbackMetrics.evaluatedFeedbackCount", is(1)))
                    .andExpect(jsonPath("$.feedbackMetrics.acceptedCount", is(1)))
                    .andExpect(jsonPath("$.feedbackMetrics.rejectedCount", is(0)))
                    .andExpect(jsonPath("$.feedbackMetrics.acceptedTopKCount", is(1)))
                    .andExpect(jsonPath("$.feedbackMetrics.acceptedTopKRate", is(100.0)))
                    .andExpect(jsonPath("$.feedbackMetrics.averageAcceptedRank", is(1.0)));
        }
    }

    @Nested
    @DisplayName("Zero-Persistence & Non-Regression Tests")
    class ZeroPersistenceAndNonRegressionTests {

        @Test
        @DisplayName("Evaluation request does NOT persist any records to RecommendationHistory")
        void zeroPersistenceInRecommendationHistory() throws Exception {
            long countBefore = recommendationHistoryRepository.count();

            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/evaluation")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk());

            long countAfter = recommendationHistoryRepository.count();
            assertThat(countAfter).isEqualTo(countBefore);
        }

        @Test
        @DisplayName("Existing Stage 8.2 production recommendation endpoint remains unchanged")
        void productionCandidateRecommendationsUnaffected() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.strategyName", is("CANDIDATE_JOB_MATCH")))
                    .andExpect(jsonPath("$.targetType", is("JOB")))
                    .andExpect(jsonPath("$.targetId", is(testJob.getId().intValue())));
        }

        @Test
        @DisplayName("Existing Stage 8.8 KNN candidate recommendation endpoint remains unchanged")
        void knnCandidateRecommendationsUnaffected() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/knn")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.jobId", is(testJob.getId().intValue())))
                    .andExpect(jsonPath("$.metricName", is("COSINE")));
        }
    }
}
