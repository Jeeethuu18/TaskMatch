package com.taskmatch.recommendation.readiness;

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

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RecommendationReadinessIntegrationTest {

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
        @DisplayName("HR can access readiness endpoint (200 OK)")
        void hrCanAccessReadiness() throws Exception {
            mockMvc.perform(get("/api/recommendations/readiness")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.strategyName", is("CANDIDATE_JOB_KNN")))
                    .andExpect(jsonPath("$.currentProductionStrategy", is("CANDIDATE_JOB_MATCH")));
        }

        @Test
        @DisplayName("MANAGER cannot access readiness endpoint (403 Forbidden)")
        void managerCanAccessReadiness() throws Exception {
            mockMvc.perform(get("/api/recommendations/readiness")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("ADMIN can access readiness endpoint (200 OK)")
        void adminCanAccessReadiness() throws Exception {
            mockMvc.perform(get("/api/recommendations/readiness")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.strategyName", is("CANDIDATE_JOB_KNN")))
                    .andExpect(jsonPath("$.currentProductionStrategy", is("CANDIDATE_JOB_MATCH")));
        }

        @Test
        @DisplayName("EMPLOYEE receives 403 Forbidden")
        void employeeReceives403Forbidden() throws Exception {
            mockMvc.perform(get("/api/recommendations/readiness")
                            .header("Authorization", "Bearer " + employeeToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("CANDIDATE receives 403 Forbidden")
        void candidateReceives403Forbidden() throws Exception {
            mockMvc.perform(get("/api/recommendations/readiness")
                            .header("Authorization", "Bearer " + candidateToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Unauthenticated request receives 401 Unauthorized")
        void unauthenticatedReceives401Unauthorized() throws Exception {
            mockMvc.perform(get("/api/recommendations/readiness")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("Validation and Error Handling Tests")
    class ValidationTests {

        @Test
        @DisplayName("Unsupported strategy returns 400 Bad Request")
        void unsupportedStrategyReturns400() throws Exception {
            mockMvc.perform(get("/api/recommendations/readiness?strategy=UNSUPPORTED_STRATEGY")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Unsupported recommendation strategy: UNSUPPORTED_STRATEGY")));
        }

        @Test
        @DisplayName("Nonexistent job returns 404 Not Found")
        void nonexistentJobReturns404() throws Exception {
            mockMvc.perform(get("/api/recommendations/readiness?jobId=999999")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Job not found with ID: 999999")));
        }

        @Test
        @DisplayName("Invalid limit returns 400 Bad Request")
        void invalidLimitReturns400() throws Exception {
            mockMvc.perform(get("/api/recommendations/readiness?limit=0")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Limit must be positive")));

            mockMvc.perform(get("/api/recommendations/readiness?limit=-10")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Limit must be positive")));
        }
    }

    @Nested
    @DisplayName("Readiness Governance and Evaluation Workflows")
    class ReadinessWorkflowTests {

        @Test
        @DisplayName("Empty candidate pool returns NOT_READY with INSUFFICIENT_EVALUATION_DATA")
        void emptyCandidatePoolReturnsInsufficientData() throws Exception {
            userSkillRepository.deleteAll();
            userProfileRepository.deleteAll();
            userRepository.deleteAll();

            String freshHrToken = createToken("fresh_hr@taskmatch.com", Role.HR);
            Job freshJob = jobRepository.saveAndFlush(
                    new Job("Job", "Desc", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN)
            );

            mockMvc.perform(get("/api/recommendations/readiness?jobId=" + freshJob.getId())
                            .header("Authorization", "Bearer " + freshHrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.strategyName", is("CANDIDATE_JOB_KNN")))
                    .andExpect(jsonPath("$.currentProductionStrategy", is("CANDIDATE_JOB_MATCH")))
                    .andExpect(jsonPath("$.readinessStatus", is("NOT_READY")))
                    .andExpect(jsonPath("$.decision", is("INSUFFICIENT_EVALUATION_DATA")))
                    .andExpect(jsonPath("$.evaluationSampleSize", is(0)))
                    .andExpect(jsonPath("$.evaluatedAt", notNullValue()));
        }

        @Test
        @DisplayName("Candidate pool with candidates evaluates criteria and preserves production strategy")
        void candidatePoolEvaluatesCriteriaAndPreservesProduction() throws Exception {
            userSkillRepository.deleteAll();
            userProfileRepository.deleteAll();
            userRepository.deleteAll();

            String freshHrToken = createToken("fresh_hr@taskmatch.com", Role.HR);
            Job freshJob = jobRepository.saveAndFlush(
                    new Job("Job", "Desc", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN)
            );

            // Seed 12 candidates
            for (int i = 1; i <= 12; i++) {
                User candidate = createCandidateUser(
                        "cand" + i + "@taskmatch.com", "First" + i, "Last" + i, 5, "New York, NY", "Java developer"
                );
                addSkillToUser(candidate, javaSkill, 4);
                addSkillToUser(candidate, springSkill, 3);
            }

            // Seed 6 feedback records for historical validation
            for (int i = 1; i <= 6; i++) {
                RecommendationHistory history = new RecommendationHistory(
                        "CANDIDATE_JOB_MATCH",
                        RecommendationTargetType.JOB,
                        freshJob.getId(),
                        RecommendationSubjectType.CANDIDATE,
                        (long) i,
                        i,
                        85.0,
                        "batch-" + i,
                        LocalDateTime.now().minusDays(i)
                );
                history.setFeedbackStatus(RecommendationFeedbackStatus.ACCEPTED);
                history.setFeedbackComment("Good candidate");
                history.setFeedbackAt(LocalDateTime.now().minusDays(i));
                recommendationHistoryRepository.saveAndFlush(history);
            }

            mockMvc.perform(get("/api/recommendations/readiness?jobId=" + freshJob.getId())
                            .header("Authorization", "Bearer " + freshHrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.strategyName", is("CANDIDATE_JOB_KNN")))
                    .andExpect(jsonPath("$.currentProductionStrategy", is("CANDIDATE_JOB_MATCH")))
                    .andExpect(jsonPath("$.evaluationSampleSize", is(12)))
                    .andExpect(jsonPath("$.feedbackSampleSize", is(6)))
                    .andExpect(jsonPath("$.evaluatedAt", notNullValue()));
        }

        @Test
        @DisplayName("Readiness endpoint never persists RecommendationHistory records")
        void readinessEndpointDoesNotPersistRecommendationHistory() throws Exception {
            long historyCountBefore = recommendationHistoryRepository.count();

            mockMvc.perform(get("/api/recommendations/readiness?jobId=" + testJob.getId())
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk());

            long historyCountAfter = recommendationHistoryRepository.count();
            assertThat(historyCountAfter).isEqualTo(historyCountBefore);
        }

        @Test
        @DisplayName("Production recommendation endpoint remains operational with CANDIDATE_JOB_MATCH")
        void productionRecommendationEndpointRemainsIntact() throws Exception {
            User c1 = createCandidateUser("prod1@taskmatch.com", "Prod", "One", 6, "New York, NY", "Expert");
            addSkillToUser(c1, javaSkill, 5);

            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.strategyName", is("CANDIDATE_JOB_MATCH")))
                    .andExpect(jsonPath("$.items", notNullValue()));
        }

        @Test
        @DisplayName("Experimental KNN recommendation endpoint remains intact")
        void experimentalKnnEndpointRemainsIntact() throws Exception {
            User c1 = createCandidateUser("knn1@taskmatch.com", "Knn", "One", 6, "New York, NY", "Expert");
            addSkillToUser(c1, javaSkill, 5);

            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/knn")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.metricName", is("COSINE")))
                    .andExpect(jsonPath("$.rankedCandidates", notNullValue()));
        }

        @Test
        @DisplayName("Evaluation comparison endpoint remains intact")
        void evaluationComparisonEndpointRemainsIntact() throws Exception {
            User c1 = createCandidateUser("eval1@taskmatch.com", "Eval", "One", 6, "New York, NY", "Expert");
            addSkillToUser(c1, javaSkill, 5);

            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/evaluation")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.existingStrategyName", is("CANDIDATE_JOB_MATCH")))
                    .andExpect(jsonPath("$.knnStrategyName", is("CANDIDATE_JOB_KNN")));
        }
    }
}
