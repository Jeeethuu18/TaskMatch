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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Database-backed security integration tests verifying candidate-facing recommended jobs
 * on GET /api/recommendations/jobs/my.
 *
 * <p>Validates the complete seven-role authorization matrix, authenticated candidate identity enforcement,
 * cross-candidate data isolation, strict exclusion of draft/closed jobs, edge-case resilience,
 * limit validation, and database non-mutation guarantees.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class CandidateJobRecommendationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private RecommendationHistoryRepository recommendationHistoryRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    // Tokens
    private String tokenCandidateA;
    private String tokenCandidateB;
    private String tokenCandidateNoSkills;
    private String tokenEmployee;
    private String tokenHr;
    private String tokenManager;
    private String tokenAdmin;

    // Entities
    private User candidateA;
    private User candidateB;
    private User candidateNoSkills;
    private Skill javaSkill;
    private Skill springSkill;
    private Skill pythonSkill;
    private Skill dockerSkill;

    private Job jobJavaOpen;
    private Job jobPythonOpen;
    private Job jobGeneralOpen;
    private Job jobJavaDraft;
    private Job jobJavaClosed;

    @BeforeEach
    void setUp() {
        recommendationHistoryRepository.deleteAll();
        jobRepository.deleteAll();
        userSkillRepository.deleteAll();
        userProfileRepository.deleteAll();
        userRepository.deleteAll();
        skillRepository.deleteAll();

        // 1. Create Skills
        javaSkill = skillRepository.saveAndFlush(new Skill("Java"));
        springSkill = skillRepository.saveAndFlush(new Skill("Spring Boot"));
        pythonSkill = skillRepository.saveAndFlush(new Skill("Python"));
        dockerSkill = skillRepository.saveAndFlush(new Skill("Docker"));

        // 2. Create Candidate A (Java + Spring Boot, 4 years experience)
        candidateA = createCandidateWithProfile("cand.a@taskmatch.com", "Alice", "Candidate", 4);
        userSkillRepository.saveAndFlush(new UserSkill(candidateA, javaSkill, 3));
        userSkillRepository.saveAndFlush(new UserSkill(candidateA, springSkill, 2));
        tokenCandidateA = jwtService.generateToken(candidateA);

        // 3. Create Candidate B (Python, 2 years experience)
        candidateB = createCandidateWithProfile("cand.b@taskmatch.com", "Bob", "Candidate", 2);
        userSkillRepository.saveAndFlush(new UserSkill(candidateB, pythonSkill, 3));
        tokenCandidateB = jwtService.generateToken(candidateB);

        // 4. Create Candidate with no profile and no skills
        candidateNoSkills = new User("cand.empty@taskmatch.com", passwordEncoder.encode("Secret123!"), Role.CANDIDATE);
        candidateNoSkills = userRepository.saveAndFlush(candidateNoSkills);
        tokenCandidateNoSkills = jwtService.generateToken(candidateNoSkills);

        // 5. Create Other Roles
        User employee = createRoleUser("employee.sec@taskmatch.com", Role.EMPLOYEE);
        User hr = createRoleUser("hr.sec@taskmatch.com", Role.HR);
        User manager = createRoleUser("manager.sec@taskmatch.com", Role.MANAGER);
        User admin = createRoleUser("admin.sec@taskmatch.com", Role.ADMIN);

        tokenEmployee = jwtService.generateToken(employee);
        tokenHr = jwtService.generateToken(hr);
        tokenManager = jwtService.generateToken(manager);
        tokenAdmin = jwtService.generateToken(admin);

        // 6. Create Jobs
        jobJavaOpen = jobRepository.saveAndFlush(new Job(
                "Java Backend Engineer",
                "Requires Java and Spring Boot development.",
                "Remote",
                EmploymentType.FULL_TIME,
                JobStatus.OPEN
        ));

        jobPythonOpen = jobRepository.saveAndFlush(new Job(
                "Python Data Engineer",
                "Requires Python pipeline development.",
                "Remote",
                EmploymentType.FULL_TIME,
                JobStatus.OPEN
        ));

        jobGeneralOpen = jobRepository.saveAndFlush(new Job(
                "General Operations Analyst",
                "Operations coordination without specialized tech skills.",
                "New York, NY",
                EmploymentType.CONTRACT,
                JobStatus.OPEN
        ));

        jobJavaDraft = jobRepository.saveAndFlush(new Job(
                "Draft Senior Architect",
                "Unpublished requisition requiring Java.",
                "Remote",
                EmploymentType.FULL_TIME,
                JobStatus.DRAFT
        ));

        jobJavaClosed = jobRepository.saveAndFlush(new Job(
                "Closed Java Position",
                "Expired requisition requiring Java.",
                "Remote",
                EmploymentType.FULL_TIME,
                JobStatus.CLOSED
        ));
    }

    private User createCandidateWithProfile(String email, String first, String last, int yearsExp) {
        User user = new User(email, passwordEncoder.encode("Secret123!"), Role.CANDIDATE);
        user = userRepository.saveAndFlush(user);

        UserProfile profile = new UserProfile(user);
        profile.updateBasicInfo(first, last, null, "Remote", null);
        profile.updateProfessionalInfo(yearsExp, "Software Engineer", null);
        userProfileRepository.saveAndFlush(profile);

        return user;
    }

    private User createRoleUser(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Secret123!"), role);
        return userRepository.saveAndFlush(user);
    }

    @Nested
    @DisplayName("1. Seven-Role Authorization Matrix Tests")
    class AuthorizationMatrixTests {

        @Test
        @DisplayName("Anonymous caller (no token) receives 401 Unauthorized")
        void anonymousReceives401() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status", is(401)));
        }

        @Test
        @DisplayName("CANDIDATE caller receives 200 OK")
        void candidateReceives200() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .header("Authorization", "Bearer " + tokenCandidateA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.candidateId", is(candidateA.getId().intValue())))
                    .andExpect(jsonPath("$.strategy", is("CANDIDATE_JOB_MATCH")));
        }

        @Test
        @DisplayName("EMPLOYEE caller receives 403 Forbidden")
        void employeeReceives403() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .header("Authorization", "Bearer " + tokenEmployee)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status", is(403)));
        }

        @Test
        @DisplayName("HR caller receives 403 Forbidden")
        void hrReceives403() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .header("Authorization", "Bearer " + tokenHr)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status", is(403)));
        }

        @Test
        @DisplayName("MANAGER caller receives 403 Forbidden")
        void managerReceives403() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .header("Authorization", "Bearer " + tokenManager)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status", is(403)));
        }

        @Test
        @DisplayName("ADMIN caller receives 403 Forbidden (must not receive recommendations based on admin profile)")
        void adminReceives403() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .header("Authorization", "Bearer " + tokenAdmin)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status", is(403)));
        }

        @Test
        @DisplayName("Tampered / malformed token receives 401 Unauthorized")
        void malformedTokenReceives401() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .header("Authorization", "Bearer invalid.tampered.token")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Disabled CANDIDATE user receives 401 Unauthorized")
        void disabledCandidateReceives401() throws Exception {
            User disabledCandidate = new User("disabled.cand@taskmatch.com", passwordEncoder.encode("Secret123!"), Role.CANDIDATE);
            disabledCandidate.setEnabled(false);
            disabledCandidate = userRepository.saveAndFlush(disabledCandidate);
            String disabledToken = jwtService.generateToken(disabledCandidate);

            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .header("Authorization", "Bearer " + disabledToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("2. Personalization & Cross-Candidate Data Isolation Tests")
    class DataIsolationTests {

        @Test
        @DisplayName("Candidate A recommendations match Candidate A's skills (Java #1) and omit fake 100% on zero-requirement job")
        void candidateARecommendations() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .header("Authorization", "Bearer " + tokenCandidateA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.candidateId", is(candidateA.getId().intValue())))
                    .andExpect(jsonPath("$.recommendations[0].jobId", is(jobJavaOpen.getId().intValue())))
                    .andExpect(jsonPath("$.recommendations[0].score", is(100.0)))
                    .andExpect(jsonPath("$.recommendations[0].assessmentStatus", is("ASSESSED")))
                    .andExpect(jsonPath("$.recommendations[0].candidateExperience", is(4)))
                    .andExpect(jsonPath("$.recommendations[0].skillCoverage", is("COMPLETE")))
                    .andExpect(jsonPath("$.recommendations[0].matchedSkills", hasSize(2)))
                    .andExpect(jsonPath("$.recommendations[0].explanation", is("Matched 2 of 2 required skills.")))
                    .andExpect(jsonPath("$.recommendations[2].jobId", is(jobGeneralOpen.getId().intValue())))
                    .andExpect(jsonPath("$.recommendations[2].assessmentStatus", is("INSUFFICIENT_REQUIREMENTS")))
                    .andExpect(jsonPath("$.recommendations[2].score").doesNotExist());
        }

        @Test
        @DisplayName("Candidate B recommendations match Candidate B's skills (Python #1)")
        void candidateBRecommendations() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .header("Authorization", "Bearer " + tokenCandidateB)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.candidateId", is(candidateB.getId().intValue())))
                    .andExpect(jsonPath("$.recommendations[0].jobId", is(jobPythonOpen.getId().intValue())))
                    .andExpect(jsonPath("$.recommendations[0].score", is(100.0)))
                    .andExpect(jsonPath("$.recommendations[0].assessmentStatus", is("ASSESSED")))
                    .andExpect(jsonPath("$.recommendations[0].skillCoverage", is("COMPLETE")))
                    .andExpect(jsonPath("$.recommendations[0].matchedSkills", hasSize(1)));
        }

        @Test
        @DisplayName("Punctuation-containing catalog skills (C++, .NET) extract and score end-to-end")
        void punctuationSkillsExtractAndMatchEndToEnd() throws Exception {
            Skill cppSkill = skillRepository.saveAndFlush(new Skill("C++"));
            Skill netSkill = skillRepository.saveAndFlush(new Skill(".NET"));
            userSkillRepository.saveAndFlush(new UserSkill(candidateA, cppSkill, 4));
            userSkillRepository.saveAndFlush(new UserSkill(candidateA, netSkill, 3));

            Job cppNetJob = jobRepository.saveAndFlush(new Job(
                    "Systems Developer (C++/.NET)",
                    "Build native services in C++ and .NET.",
                    "Remote",
                    EmploymentType.FULL_TIME,
                    JobStatus.OPEN
            ));

            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .header("Authorization", "Bearer " + tokenCandidateA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.recommendations[?(@.jobId == " + cppNetJob.getId() + ")].score",
                            org.hamcrest.Matchers.contains(100.0)))
                    .andExpect(jsonPath("$.recommendations[?(@.jobId == " + cppNetJob.getId() + ")].assessmentStatus",
                            org.hamcrest.Matchers.contains("ASSESSED")))
                    .andExpect(jsonPath("$.recommendations[?(@.jobId == " + cppNetJob.getId() + ")].matchedSkills[*]",
                            org.hamcrest.Matchers.hasItems("C++", ".NET")));
        }

        @Test
        @DisplayName("Parameter tampering immunity: client-supplied candidateId in query param is ignored")
        void clientSuppliedCandidateIdIgnored() throws Exception {
            // Candidate A passes candidateId=candidateB.id in query string
            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .param("candidateId", candidateB.getId().toString())
                            .header("Authorization", "Bearer " + tokenCandidateA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    // Must still evaluate Candidate A!
                    .andExpect(jsonPath("$.candidateId", is(candidateA.getId().intValue())))
                    .andExpect(jsonPath("$.recommendations[0].jobId", is(jobJavaOpen.getId().intValue())));
        }
    }

    @Nested
    @DisplayName("3. Job Status Filtering & Exclusion Tests")
    class JobStatusFilteringTests {

        @Test
        @DisplayName("Strictly OPEN jobs are returned; DRAFT and CLOSED jobs are NEVER returned")
        void draftAndClosedJobsExcluded() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .header("Authorization", "Bearer " + tokenCandidateA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalEvaluated", is(3))) // 3 open jobs
                    .andExpect(jsonPath("$.recommendations", hasSize(3)))
                    .andExpect(jsonPath("$.recommendations[*].jobId", not(containsString(jobJavaDraft.getId().toString()))))
                    .andExpect(jsonPath("$.recommendations[*].jobId", not(containsString(jobJavaClosed.getId().toString()))));
        }
    }

    @Nested
    @DisplayName("4. Edge Cases & Missing Profile Resilience Tests")
    class EdgeCaseResilienceTests {

        @Test
        @DisplayName("Candidate with no profile and no skills ranks assessed jobs ahead of unassessed jobs without NPE")
        void candidateWithNoSkills() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .header("Authorization", "Bearer " + tokenCandidateNoSkills)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.candidateId", is(candidateNoSkills.getId().intValue())))
                    .andExpect(jsonPath("$.totalEvaluated", is(3)))
                    // Assessed jobs (0.0%) rank ahead of unassessed zero-skill job
                    .andExpect(jsonPath("$.recommendations[0].jobId", is(jobJavaOpen.getId().intValue())))
                    .andExpect(jsonPath("$.recommendations[0].assessmentStatus", is("ASSESSED")))
                    .andExpect(jsonPath("$.recommendations[0].score", is(0.0)))
                    .andExpect(jsonPath("$.recommendations[1].jobId", is(jobPythonOpen.getId().intValue())))
                    .andExpect(jsonPath("$.recommendations[1].assessmentStatus", is("ASSESSED")))
                    .andExpect(jsonPath("$.recommendations[1].score", is(0.0)))
                    // Zero-requirement general job remains visible at the end as INSUFFICIENT_REQUIREMENTS
                    .andExpect(jsonPath("$.recommendations[2].jobId", is(jobGeneralOpen.getId().intValue())))
                    .andExpect(jsonPath("$.recommendations[2].assessmentStatus", is("INSUFFICIENT_REQUIREMENTS")))
                    .andExpect(jsonPath("$.recommendations[2].score").doesNotExist())
                    .andExpect(jsonPath("$.recommendations[2].explanation",
                            is("No recognized skill or experience requirements are available to calculate a match.")));
        }

        @Test
        @DisplayName("Zero open jobs returns valid empty recommendation collection")
        void zeroOpenJobsReturnsEmpty() throws Exception {
            jobRepository.deleteAll();

            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .header("Authorization", "Bearer " + tokenCandidateA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalEvaluated", is(0)))
                    .andExpect(jsonPath("$.returnedCount", is(0)))
                    .andExpect(jsonPath("$.recommendations", hasSize(0)));
        }
    }

    @Nested
    @DisplayName("5. Parameter Validation Tests")
    class ParameterValidationTests {

        @Test
        @DisplayName("Valid limit=1 restricts returned recommendations to 1")
        void validLimitRestrictsResults() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .param("limit", "1")
                            .header("Authorization", "Bearer " + tokenCandidateA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalEvaluated", is(3)))
                    .andExpect(jsonPath("$.returnedCount", is(1)))
                    .andExpect(jsonPath("$.recommendations", hasSize(1)));
        }

        @Test
        @DisplayName("Invalid limit=0 returns 400 Bad Request")
        void limitZeroReturns400() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .param("limit", "0")
                            .header("Authorization", "Bearer " + tokenCandidateA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status", is(400)))
                    .andExpect(jsonPath("$.error", containsString("Limit must be between 1 and 50")));
        }

        @Test
        @DisplayName("Invalid limit=51 returns 400 Bad Request")
        void limit51Returns400() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .param("limit", "51")
                            .header("Authorization", "Bearer " + tokenCandidateA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status", is(400)))
                    .andExpect(jsonPath("$.error", containsString("Limit must be between 1 and 50")));
        }
    }

    @Nested
    @DisplayName("6. Non-Mutation Guarantee Tests")
    class NonMutationTests {

        @Test
        @DisplayName("Generating candidate recommendations causes zero database mutations or history writes")
        void generatingRecommendationsCausesNoMutations() throws Exception {
            long initialUserCount = userRepository.count();
            long initialJobCount = jobRepository.count();
            long initialHistoryCount = recommendationHistoryRepository.count();

            mockMvc.perform(get("/api/recommendations/jobs/my")
                            .header("Authorization", "Bearer " + tokenCandidateA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk());

            assertThat(userRepository.count()).isEqualTo(initialUserCount);
            assertThat(jobRepository.count()).isEqualTo(initialJobCount);
            assertThat(recommendationHistoryRepository.count()).isEqualTo(initialHistoryCount);
        }
    }
}
