package com.taskmatch.recommendation;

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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class JobCandidateKnnRecommendationIntegrationTest {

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
    @DisplayName("Security and RBAC Authorization Tests")
    class SecurityRbacTests {

        @Test
        @DisplayName("HR can request KNN candidate recommendations (200 OK)")
        void hrCanRequestRecommendations() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/knn")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.jobId", is(testJob.getId().intValue())))
                    .andExpect(jsonPath("$.metricName", is("COSINE")));
        }

        @Test
        @DisplayName("MANAGER cannot request KNN candidate recommendations (403 Forbidden)")
        void managerCanRequestRecommendations() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/knn")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("ADMIN can request KNN candidate recommendations (200 OK)")
        void adminCanRequestRecommendations() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/knn")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.metricName", is("COSINE")));
        }

        @Test
        @DisplayName("EMPLOYEE receives 403 Forbidden")
        void employeeReceives403Forbidden() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/knn")
                            .header("Authorization", "Bearer " + employeeToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("CANDIDATE receives 403 Forbidden")
        void candidateReceives403Forbidden() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/knn")
                            .header("Authorization", "Bearer " + candidateToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Unauthenticated request receives 401 Unauthorized")
        void unauthenticatedReceives401Unauthorized() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/knn")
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
            mockMvc.perform(get("/api/recommendations/jobs/999999/candidates/knn")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Job not found with ID: 999999")));
        }

        @Test
        @DisplayName("Invalid limit returns 400 Bad Request")
        void invalidLimitReturns400() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/knn?limit=0")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Limit must be positive")));

            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/knn?limit=-5")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Limit must be positive")));
        }

        @Test
        @DisplayName("Negative minExperience returns 400 Bad Request")
        void negativeMinExperienceReturns400() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/knn?minExperience=-1")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Minimum experience must be non-negative")));
        }
    }

    @Nested
    @DisplayName("KNN Candidate Ranking Workflows")
    class KnnRankingWorkflowTests {

        @Test
        @DisplayName("Candidate-only filtering: non-candidate roles are never included in recommendations")
        void candidateOnlyFiltering() throws Exception {
            // In setUp, HR, MANAGER, ADMIN, EMPLOYEE, CANDIDATE exist.
            // Only the CANDIDATE user should be in rankedCandidates
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/knn")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalEvaluated", is(1)))
                    .andExpect(jsonPath("$.rankedCandidates", hasSize(1)));
        }

        @Test
        @DisplayName("Ranking order is correct based on cosine similarity to ideal target vector")
        void rankingOrderIsCorrect() throws Exception {
            // Candidate A: 5 years experience, Java (4), Spring Boot (3), New York, NY, bio with backend
            User candA = createCandidateUser("a@test.com", "Alice", "Smith", 5, "New York, NY", "Senior backend engineer");
            addSkillToUser(candA, javaSkill, 4);
            addSkillToUser(candA, springSkill, 3);

            // Candidate B: 2 years experience, Java (3), New York, NY, bio with frontend
            User candB = createCandidateUser("b@test.com", "Bob", "Jones", 2, "New York, NY", "Frontend developer");
            addSkillToUser(candB, javaSkill, 3);

            // Candidate C: 0 years experience, no skills, Chicago, IL, bio empty
            User candC = createCandidateUser("c@test.com", "Charlie", "Brown", 0, "Chicago, IL", "Beginner");

            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/knn")
                            .param("skills", "Java:3,Spring Boot:2")
                            .param("minExperience", "4")
                            .param("location", "New York, NY")
                            .param("keywords", "backend")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalEvaluated", is(4))) // A, B, C + candidate@taskmatch.com
                    .andExpect(jsonPath("$.rankedCandidates", hasSize(4)))
                    .andExpect(jsonPath("$.rankedCandidates[0].candidateId", is(candA.getId().intValue())))
                    .andExpect(jsonPath("$.rankedCandidates[0].rank", is(1)))
                    .andExpect(jsonPath("$.rankedCandidates[0].similarityScore", greaterThanOrEqualTo(90.0)))
                    .andExpect(jsonPath("$.rankedCandidates[0].skillCoverage", is(1.0)))
                    .andExpect(jsonPath("$.rankedCandidates[0].skillProficiency", is(1.0)))
                    .andExpect(jsonPath("$.rankedCandidates[0].experienceAlignment", is(1.0)))
                    .andExpect(jsonPath("$.rankedCandidates[0].locationAlignment", is(1.0)))
                    .andExpect(jsonPath("$.rankedCandidates[0].keywordAlignment", is(1.0)))
                    .andExpect(jsonPath("$.rankedCandidates[1].candidateId", is(candB.getId().intValue())))
                    .andExpect(jsonPath("$.rankedCandidates[1].rank", is(2)));
        }

        @Test
        @DisplayName("Limit parameter truncates ranked candidate list")
        void limitIsRespected() throws Exception {
            createCandidateUser("c1@test.com", "C1", "L1", 3, "New York, NY", "Dev 1");
            createCandidateUser("c2@test.com", "C2", "L2", 3, "New York, NY", "Dev 2");
            createCandidateUser("c3@test.com", "C3", "L3", 3, "New York, NY", "Dev 3");

            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/knn?limit=2")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.requestedK", is(2)))
                    .andExpect(jsonPath("$.totalEvaluated", is(4))) // 3 created + 1 from setUp
                    .andExpect(jsonPath("$.rankedCandidates", hasSize(2)));
        }

        @Test
        @DisplayName("Default limit is 10 when limit parameter is omitted")
        void defaultLimitIs10() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/knn")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.requestedK", is(10)));
        }

        @Test
        @DisplayName("Empty candidate pool returns 200 OK with empty list")
        void emptyCandidatePoolReturnsEmptyList() throws Exception {
            userSkillRepository.deleteAll();
            userProfileRepository.deleteAll();
            userRepository.deleteAll();

            String freshHrToken = createToken("fresh_hr@taskmatch.com", Role.HR);
            Job freshJob = jobRepository.saveAndFlush(new Job("New Job", "Desc", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN));

            mockMvc.perform(get("/api/recommendations/jobs/" + freshJob.getId() + "/candidates/knn")
                            .header("Authorization", "Bearer " + freshHrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalEvaluated", is(0)))
                    .andExpect(jsonPath("$.rankedCandidates", empty()));
        }
    }

    @Nested
    @DisplayName("Isolation and Non-Persistence Tests")
    class IsolationAndPersistenceTests {

        @Test
        @DisplayName("KNN recommendations do not persist records to RecommendationHistory")
        void knnRecommendationsDoNotPersistHistory() throws Exception {
            assertThat(recommendationHistoryRepository.count()).isEqualTo(0);

            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates/knn")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk());

            assertThat(recommendationHistoryRepository.count()).isEqualTo(0);
        }

        @Test
        @DisplayName("Default production recommendation endpoint continues functioning unchanged")
        void productionCandidateRecommendationsUnaffected() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/" + testJob.getId() + "/candidates")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.strategyName", is("CANDIDATE_JOB_MATCH")))
                    .andExpect(jsonPath("$.targetType", is("JOB")))
                    .andExpect(jsonPath("$.targetId", is(testJob.getId().intValue())));
        }
    }
}
