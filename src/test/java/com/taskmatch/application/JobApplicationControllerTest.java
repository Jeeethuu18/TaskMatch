package com.taskmatch.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskmatch.application.dto.ApplyJobRequest;
import com.taskmatch.application.dto.UpdateApplicationStatusRequest;
import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.job.EmploymentType;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.job.JobStatus;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.user.UserProfileRepository;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class JobApplicationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired(required = false)
    private UserSkillRepository userSkillRepository;

    @Autowired(required = false)
    private UserProfileRepository userProfileRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        jobApplicationRepository.deleteAll();
        if (userProfileRepository != null) {
            userProfileRepository.deleteAll();
        }
        if (userSkillRepository != null) {
            userSkillRepository.deleteAll();
        }
        jobRepository.deleteAll();
        userRepository.deleteAll();
    }

    private User createUser(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        return userRepository.saveAndFlush(user);
    }

    private String createToken(User user) {
        return jwtService.generateToken(user);
    }

    private Job createJob(String title) {
        Job job = new Job(title, "Description for " + title, "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN);
        return jobRepository.saveAndFlush(job);
    }

    private JobApplication createApplication(User user, Job job, ApplicationStatus status) {
        JobApplication application = new JobApplication(user, job, status);
        return jobApplicationRepository.saveAndFlush(application);
    }

    @Nested
    @DisplayName("Authentication Tests")
    class AuthenticationTests {

        @Test
        @DisplayName("1. apply_unauthenticated_returns401")
        void apply_unauthenticated_returns401() throws Exception {
            ApplyJobRequest request = new ApplyJobRequest(100L);
            mockMvc.perform(post("/api/applications")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("2. myApplications_unauthenticated_returns401")
        void myApplications_unauthenticated_returns401() throws Exception {
            mockMvc.perform(get("/api/applications/my"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("3. getApplication_unauthenticated_returns401")
        void getApplication_unauthenticated_returns401() throws Exception {
            mockMvc.perform(get("/api/applications/1"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("Candidate Operations Tests")
    class CandidateOperationsTests {

        @Test
        @DisplayName("4. candidateCanApply_returns201")
        void candidateCanApply_returns201() throws Exception {
            User candidate = createUser("candidate.apply@example.com", Role.CANDIDATE);
            String token = createToken(candidate);
            Job job = createJob("Senior Java Developer");

            ApplyJobRequest request = new ApplyJobRequest(job.getId());

            mockMvc.perform(post("/api/applications")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id", notNullValue()))
                    .andExpect(jsonPath("$.userId", is(candidate.getId().intValue())))
                    .andExpect(jsonPath("$.jobId", is(job.getId().intValue())))
                    .andExpect(jsonPath("$.jobTitle", is("Senior Java Developer")))
                    .andExpect(jsonPath("$.status", is("APPLIED")))
                    .andExpect(jsonPath("$.appliedAt", notNullValue()));
        }

        @Test
        @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
        @DisplayName("5. candidateCanGetMyApplications_returns200")
        void candidateCanGetMyApplications_returns200() throws Exception {
            User candidate = createUser("candidate.list@example.com", Role.CANDIDATE);
            String token = createToken(candidate);
            Job job1 = createJob("Job 1");
            Job job2 = createJob("Job 2");

            createApplication(candidate, job1, ApplicationStatus.APPLIED);
            createApplication(candidate, job2, ApplicationStatus.UNDER_REVIEW);

            mockMvc.perform(get("/api/applications/my")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].jobTitle", notNullValue()))
                    .andExpect(jsonPath("$[1].jobTitle", notNullValue()));
        }

        @Test
        @DisplayName("6. candidateCanGetMyApplicationForJob_returns200")
        void candidateCanGetMyApplicationForJob_returns200() throws Exception {
            User candidate = createUser("candidate.job@example.com", Role.CANDIDATE);
            String token = createToken(candidate);
            Job job = createJob("Unique Job");

            createApplication(candidate, job, ApplicationStatus.APPLIED);

            mockMvc.perform(get("/api/applications/my/job/" + job.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.jobId", is(job.getId().intValue())))
                    .andExpect(jsonPath("$.userId", is(candidate.getId().intValue())));
        }

        @Test
        @DisplayName("7. candidateCanWithdrawOwnApplication_returns200")
        void candidateCanWithdrawOwnApplication_returns200() throws Exception {
            User candidate = createUser("candidate.withdraw@example.com", Role.CANDIDATE);
            String token = createToken(candidate);
            Job job = createJob("Job to Withdraw");

            JobApplication application = createApplication(candidate, job, ApplicationStatus.APPLIED);

            mockMvc.perform(put("/api/applications/" + application.getId() + "/withdraw")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(application.getId().intValue())))
                    .andExpect(jsonPath("$.status", is("WITHDRAWN")));
        }
    }

    @Nested
    @DisplayName("Candidate Role Restrictions")
    class CandidateRoleRestrictions {

        @Test
        @DisplayName("8. employeeCannotApply_returns403")
        void employeeCannotApply_returns403() throws Exception {
            User employee = createUser("emp@example.com", Role.EMPLOYEE);
            String token = createToken(employee);
            Job job = createJob("Dev");

            mockMvc.perform(post("/api/applications")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new ApplyJobRequest(job.getId()))))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("9. hrCannotApply_returns403")
        void hrCannotApply_returns403() throws Exception {
            User hr = createUser("hr@example.com", Role.HR);
            String token = createToken(hr);
            Job job = createJob("Dev");

            mockMvc.perform(post("/api/applications")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new ApplyJobRequest(job.getId()))))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("10. managerCannotApply_returns403")
        void managerCannotApply_returns403() throws Exception {
            User manager = createUser("mgr@example.com", Role.MANAGER);
            String token = createToken(manager);
            Job job = createJob("Dev");

            mockMvc.perform(post("/api/applications")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new ApplyJobRequest(job.getId()))))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("11. adminCannotApply_returns403")
        void adminCannotApply_returns403() throws Exception {
            User admin = createUser("admin@example.com", Role.ADMIN);
            String token = createToken(admin);
            Job job = createJob("Dev");

            mockMvc.perform(post("/api/applications")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new ApplyJobRequest(job.getId()))))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Review Access Tests")
    class ReviewAccessTests {

        @Test
        @DisplayName("12. hrCanGetApplication_returns200")
        void hrCanGetApplication_returns200() throws Exception {
            User candidate = createUser("cand12@example.com", Role.CANDIDATE);
            User hr = createUser("hr12@example.com", Role.HR);
            Job job = createJob("Engineer");
            JobApplication app = createApplication(candidate, job, ApplicationStatus.APPLIED);

            mockMvc.perform(get("/api/applications/" + app.getId())
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(app.getId().intValue())));
        }

        @Test
        @DisplayName("13. managerCannotGetApplication_returns403")
        void managerCannotGetApplication_returns403() throws Exception {
            User candidate = createUser("cand13@example.com", Role.CANDIDATE);
            User manager = createUser("mgr13@example.com", Role.MANAGER);
            Job job = createJob("Engineer");
            JobApplication app = createApplication(candidate, job, ApplicationStatus.APPLIED);

            mockMvc.perform(get("/api/applications/" + app.getId())
                            .header("Authorization", "Bearer " + createToken(manager)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("14. adminCanGetApplication_returns200")
        void adminCanGetApplication_returns200() throws Exception {
            User candidate = createUser("cand14@example.com", Role.CANDIDATE);
            User admin = createUser("admin14@example.com", Role.ADMIN);
            Job job = createJob("Engineer");
            JobApplication app = createApplication(candidate, job, ApplicationStatus.APPLIED);

            mockMvc.perform(get("/api/applications/" + app.getId())
                            .header("Authorization", "Bearer " + createToken(admin)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(app.getId().intValue())));
        }

        @Test
        @DisplayName("15. candidateCannotGetApplicationById_returns403")
        void candidateCannotGetApplicationById_returns403() throws Exception {
            User candidate = createUser("cand15@example.com", Role.CANDIDATE);
            Job job = createJob("Engineer");
            JobApplication app = createApplication(candidate, job, ApplicationStatus.APPLIED);

            mockMvc.perform(get("/api/applications/" + app.getId())
                            .header("Authorization", "Bearer " + createToken(candidate)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("16. employeeCannotGetApplicationById_returns403")
        void employeeCannotGetApplicationById_returns403() throws Exception {
            User candidate = createUser("cand16@example.com", Role.CANDIDATE);
            User employee = createUser("emp16@example.com", Role.EMPLOYEE);
            Job job = createJob("Engineer");
            JobApplication app = createApplication(candidate, job, ApplicationStatus.APPLIED);

            mockMvc.perform(get("/api/applications/" + app.getId())
                            .header("Authorization", "Bearer " + createToken(employee)))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Job Application Listing Tests")
    class JobApplicationListingTests {

        @Test
        @DisplayName("17. hrCanGetApplicationsByJob_returns200")
        void hrCanGetApplicationsByJob_returns200() throws Exception {
            User hr = createUser("hr17@example.com", Role.HR);
            User candidate = createUser("cand17@example.com", Role.CANDIDATE);
            Job job = createJob("Job 17");
            createApplication(candidate, job, ApplicationStatus.APPLIED);

            mockMvc.perform(get("/api/applications/job/" + job.getId())
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)));
        }

        @Test
        @DisplayName("18. managerCannotGetApplicationsByJob_returns403")
        void managerCannotGetApplicationsByJob_returns403() throws Exception {
            User manager = createUser("mgr18@example.com", Role.MANAGER);
            User candidate = createUser("cand18@example.com", Role.CANDIDATE);
            Job job = createJob("Job 18");
            createApplication(candidate, job, ApplicationStatus.APPLIED);

            mockMvc.perform(get("/api/applications/job/" + job.getId())
                            .header("Authorization", "Bearer " + createToken(manager)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("19. adminCanGetApplicationsByJob_returns200")
        void adminCanGetApplicationsByJob_returns200() throws Exception {
            User admin = createUser("admin19@example.com", Role.ADMIN);
            User candidate = createUser("cand19@example.com", Role.CANDIDATE);
            Job job = createJob("Job 19");
            createApplication(candidate, job, ApplicationStatus.APPLIED);

            mockMvc.perform(get("/api/applications/job/" + job.getId())
                            .header("Authorization", "Bearer " + createToken(admin)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)));
        }
    }

    @Nested
    @DisplayName("Status Listing Tests")
    class StatusListingTests {

        @Test
        @DisplayName("20. hrCanGetApplicationsByStatus_returns200")
        void hrCanGetApplicationsByStatus_returns200() throws Exception {
            User hr = createUser("hr20@example.com", Role.HR);
            User candidate = createUser("cand20@example.com", Role.CANDIDATE);
            Job job = createJob("Job 20");
            createApplication(candidate, job, ApplicationStatus.APPLIED);

            mockMvc.perform(get("/api/applications/status/APPLIED")
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)));
        }

        @Test
        @DisplayName("21. managerCannotGetApplicationsByStatus_returns403")
        void managerCannotGetApplicationsByStatus_returns403() throws Exception {
            User manager = createUser("mgr21@example.com", Role.MANAGER);
            User candidate = createUser("cand21@example.com", Role.CANDIDATE);
            Job job = createJob("Job 21");
            createApplication(candidate, job, ApplicationStatus.APPLIED);

            mockMvc.perform(get("/api/applications/status/APPLIED")
                            .header("Authorization", "Bearer " + createToken(manager)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("22. adminCanGetApplicationsByStatus_returns200")
        void adminCanGetApplicationsByStatus_returns200() throws Exception {
            User admin = createUser("admin22@example.com", Role.ADMIN);
            User candidate = createUser("cand22@example.com", Role.CANDIDATE);
            Job job = createJob("Job 22");
            createApplication(candidate, job, ApplicationStatus.APPLIED);

            mockMvc.perform(get("/api/applications/status/APPLIED")
                            .header("Authorization", "Bearer " + createToken(admin)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)));
        }

        @Test
        @DisplayName("23. invalidStatus_returns400")
        void invalidStatus_returns400() throws Exception {
            User hr = createUser("hr23@example.com", Role.HR);

            mockMvc.perform(get("/api/applications/status/INVALID_STATUS")
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("Status Updates Tests")
    class StatusUpdatesTests {

        @Test
        @DisplayName("24. hrCanUpdateApplicationStatus_returns200")
        void hrCanUpdateApplicationStatus_returns200() throws Exception {
            User hr = createUser("hr24@example.com", Role.HR);
            User candidate = createUser("cand24@example.com", Role.CANDIDATE);
            Job job = createJob("Job 24");
            JobApplication app = createApplication(candidate, job, ApplicationStatus.APPLIED);

            UpdateApplicationStatusRequest request = new UpdateApplicationStatusRequest(ApplicationStatus.UNDER_REVIEW);

            mockMvc.perform(put("/api/applications/" + app.getId() + "/status")
                            .header("Authorization", "Bearer " + createToken(hr))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("UNDER_REVIEW")));
        }

        @Test
        @DisplayName("25. managerCannotUpdateApplicationStatus_returns403")
        void managerCannotUpdateApplicationStatus_returns403() throws Exception {
            User manager = createUser("mgr25@example.com", Role.MANAGER);
            User candidate = createUser("cand25@example.com", Role.CANDIDATE);
            Job job = createJob("Job 25");
            JobApplication app = createApplication(candidate, job, ApplicationStatus.APPLIED);

            UpdateApplicationStatusRequest request = new UpdateApplicationStatusRequest(ApplicationStatus.UNDER_REVIEW);

            mockMvc.perform(put("/api/applications/" + app.getId() + "/status")
                            .header("Authorization", "Bearer " + createToken(manager))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("26. adminCanUpdateApplicationStatus_returns200")
        void adminCanUpdateApplicationStatus_returns200() throws Exception {
            User admin = createUser("admin26@example.com", Role.ADMIN);
            User candidate = createUser("cand26@example.com", Role.CANDIDATE);
            Job job = createJob("Job 26");
            JobApplication app = createApplication(candidate, job, ApplicationStatus.APPLIED);

            UpdateApplicationStatusRequest request = new UpdateApplicationStatusRequest(ApplicationStatus.UNDER_REVIEW);

            mockMvc.perform(put("/api/applications/" + app.getId() + "/status")
                            .header("Authorization", "Bearer " + createToken(admin))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("27. candidateCannotUpdateApplicationStatus_returns403")
        void candidateCannotUpdateApplicationStatus_returns403() throws Exception {
            User candidate = createUser("cand27@example.com", Role.CANDIDATE);
            Job job = createJob("Job 27");
            JobApplication app = createApplication(candidate, job, ApplicationStatus.APPLIED);

            UpdateApplicationStatusRequest request = new UpdateApplicationStatusRequest(ApplicationStatus.UNDER_REVIEW);

            mockMvc.perform(put("/api/applications/" + app.getId() + "/status")
                            .header("Authorization", "Bearer " + createToken(candidate))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("28. employeeCannotUpdateApplicationStatus_returns403")
        void employeeCannotUpdateApplicationStatus_returns403() throws Exception {
            User employee = createUser("emp28@example.com", Role.EMPLOYEE);
            User candidate = createUser("cand28@example.com", Role.CANDIDATE);
            Job job = createJob("Job 28");
            JobApplication app = createApplication(candidate, job, ApplicationStatus.APPLIED);

            UpdateApplicationStatusRequest request = new UpdateApplicationStatusRequest(ApplicationStatus.UNDER_REVIEW);

            mockMvc.perform(put("/api/applications/" + app.getId() + "/status")
                            .header("Authorization", "Bearer " + createToken(employee))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("29. invalidStatusTransition_returns409")
        void invalidStatusTransition_returns409() throws Exception {
            User hr = createUser("hr29@example.com", Role.HR);
            User candidate = createUser("cand29@example.com", Role.CANDIDATE);
            Job job = createJob("Job 29");
            JobApplication app = createApplication(candidate, job, ApplicationStatus.APPLIED);

            // APPLIED -> ACCEPTED is invalid
            UpdateApplicationStatusRequest request = new UpdateApplicationStatusRequest(ApplicationStatus.ACCEPTED);

            mockMvc.perform(put("/api/applications/" + app.getId() + "/status")
                            .header("Authorization", "Bearer " + createToken(hr))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isConflict());
        }
    }

    @Nested
    @DisplayName("Validation and Error Handling Tests")
    class ValidationAndErrorHandlingTests {

        @Test
        @DisplayName("30. applyWithNullJobId_returns400")
        void applyWithNullJobId_returns400() throws Exception {
            User candidate = createUser("cand30@example.com", Role.CANDIDATE);

            mockMvc.perform(post("/api/applications")
                            .header("Authorization", "Bearer " + createToken(candidate))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"jobId\": null}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("31. updateStatusWithNullStatus_returns400")
        void updateStatusWithNullStatus_returns400() throws Exception {
            User hr = createUser("hr31@example.com", Role.HR);
            User candidate = createUser("cand31@example.com", Role.CANDIDATE);
            Job job = createJob("Job 31");
            JobApplication app = createApplication(candidate, job, ApplicationStatus.APPLIED);

            mockMvc.perform(put("/api/applications/" + app.getId() + "/status")
                            .header("Authorization", "Bearer " + createToken(hr))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\": null}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("32. duplicateApplication_returns409")
        void duplicateApplication_returns409() throws Exception {
            User candidate = createUser("cand32@example.com", Role.CANDIDATE);
            String token = createToken(candidate);
            Job job = createJob("Job 32");

            createApplication(candidate, job, ApplicationStatus.APPLIED);

            mockMvc.perform(post("/api/applications")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new ApplyJobRequest(job.getId()))))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("33. nonexistentJob_returns404")
        void nonexistentJob_returns404() throws Exception {
            User candidate = createUser("cand33@example.com", Role.CANDIDATE);

            mockMvc.perform(post("/api/applications")
                            .header("Authorization", "Bearer " + createToken(candidate))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new ApplyJobRequest(999999L))))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("34. nonexistentApplication_returns404")
        void nonexistentApplication_returns404() throws Exception {
            User hr = createUser("hr34@example.com", Role.HR);

            mockMvc.perform(get("/api/applications/999999")
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("Ownership and Security Tests")
    class OwnershipAndSecurityTests {

        @Test
        @DisplayName("35. candidateCannotWithdrawAnotherUsersApplication_returns403")
        void candidateCannotWithdrawAnotherUsersApplication_returns403() throws Exception {
            User candidateA = createUser("candA@example.com", Role.CANDIDATE);
            User candidateB = createUser("candB@example.com", Role.CANDIDATE);
            Job job = createJob("Job Ownership");

            JobApplication applicationA = createApplication(candidateA, job, ApplicationStatus.APPLIED);

            mockMvc.perform(put("/api/applications/" + applicationA.getId() + "/withdraw")
                            .header("Authorization", "Bearer " + createToken(candidateB)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("36. candidateCannotAccessAnotherUsersApplicationThroughMyEndpoint")
        void candidateCannotAccessAnotherUsersApplicationThroughMyEndpoint() throws Exception {
            User candidateA = createUser("candA36@example.com", Role.CANDIDATE);
            User candidateB = createUser("candB36@example.com", Role.CANDIDATE);
            Job job = createJob("Job 36");

            createApplication(candidateA, job, ApplicationStatus.APPLIED);

            // candidateB queries /my/job/{jobId} -> 404 because candidateB never applied
            mockMvc.perform(get("/api/applications/my/job/" + job.getId())
                            .header("Authorization", "Bearer " + createToken(candidateB)))
                    .andExpect(status().isNotFound());
        }

        @Test
        @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
        @DisplayName("36b. candidateMyApplications_isolationAndJobTitle_withoutSession")
        void candidateMyApplications_isolationAndJobTitle_withoutSession() throws Exception {
            User candidate1 = createUser("candidate1@test.com", Role.CANDIDATE);
            User candidate2 = createUser("candidate2@test.com", Role.CANDIDATE);
            Job job1 = createJob("Java Backend Developer");
            Job job2 = createJob("Frontend React Engineer");

            createApplication(candidate1, job1, ApplicationStatus.APPLIED);
            createApplication(candidate2, job2, ApplicationStatus.APPLIED);

            // Candidate 1 gets only candidate 1's applications
            mockMvc.perform(get("/api/applications/my")
                            .header("Authorization", "Bearer " + createToken(candidate1)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].userId", is(candidate1.getId().intValue())))
                    .andExpect(jsonPath("$[0].jobId", is(job1.getId().intValue())))
                    .andExpect(jsonPath("$[0].jobTitle", is("Java Backend Developer")))
                    .andExpect(jsonPath("$[0].status", is("APPLIED")));

            // Candidate 2 gets only candidate 2's applications
            mockMvc.perform(get("/api/applications/my")
                            .header("Authorization", "Bearer " + createToken(candidate2)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].userId", is(candidate2.getId().intValue())))
                    .andExpect(jsonPath("$[0].jobId", is(job2.getId().intValue())))
                    .andExpect(jsonPath("$[0].jobTitle", is("Frontend React Engineer")))
                    .andExpect(jsonPath("$[0].status", is("APPLIED")));
        }
    }

    @Nested
    @DisplayName("Data Hygiene Tests")
    class DataHygieneTests {

        @Test
        @DisplayName("37. applicationResponseContainsExpectedFields")
        void applicationResponseContainsExpectedFields() throws Exception {
            User candidate = createUser("cand37@example.com", Role.CANDIDATE);
            Job job = createJob("Architect");
            JobApplication app = createApplication(candidate, job, ApplicationStatus.APPLIED);

            User hr = createUser("hr37@example.com", Role.HR);

            mockMvc.perform(get("/api/applications/" + app.getId())
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(app.getId().intValue())))
                    .andExpect(jsonPath("$.userId", is(candidate.getId().intValue())))
                    .andExpect(jsonPath("$.jobId", is(job.getId().intValue())))
                    .andExpect(jsonPath("$.jobTitle", is("Architect")))
                    .andExpect(jsonPath("$.status", is("APPLIED")))
                    .andExpect(jsonPath("$.appliedAt", notNullValue()))
                    .andExpect(jsonPath("$.updatedAt", notNullValue()));
        }

        @Test
        @DisplayName("38. applicationResponseDoesNotExposeCredentials")
        void applicationResponseDoesNotExposeCredentials() throws Exception {
            User candidate = createUser("cand38@example.com", Role.CANDIDATE);
            Job job = createJob("Security Engineer");
            JobApplication app = createApplication(candidate, job, ApplicationStatus.APPLIED);

            User hr = createUser("hr38@example.com", Role.HR);

            MvcResult result = mockMvc.perform(get("/api/applications/" + app.getId())
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isOk())
                    .andReturn();

            String responseBody = result.getResponse().getContentAsString();

            assertFalse(responseBody.toLowerCase().contains("password"));
            assertFalse(responseBody.toLowerCase().contains("hash"));
            assertFalse(responseBody.contains("Password123!"));
        }
    }

    @Nested
    @DisplayName("Stage 6.4 Workflow Refinement and Job Preservation Tests")
    class WorkflowRefinementAndJobPreservationTests {

        @Test
        @DisplayName("Preserves parent Job status as OPEN across entire acceptance workflow")
        void shouldPreserveParentJobStatusAsOpenAcrossEntireApplicationWorkflow() throws Exception {
            User candidate = createUser("cand.lifecycle@example.com", Role.CANDIDATE);
            User hr = createUser("hr.lifecycle@example.com", Role.HR);
            Job job = createJob("Lifecycle Job");

            // Verify initial job status in DB
            assertThat(jobRepository.findById(job.getId()).orElseThrow().getStatus()).isEqualTo(JobStatus.OPEN);

            // Step 1: Candidate applies
            MvcResult applyResult = mockMvc.perform(post("/api/applications")
                            .header("Authorization", "Bearer " + createToken(candidate))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new ApplyJobRequest(job.getId()))))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status", is("APPLIED")))
                    .andReturn();

            Long applicationId = objectMapper.readTree(applyResult.getResponse().getContentAsString()).get("id").asLong();
            assertThat(jobRepository.findById(job.getId()).orElseThrow().getStatus()).isEqualTo(JobStatus.OPEN);

            // Step 2: Move to UNDER_REVIEW
            mockMvc.perform(put("/api/applications/" + applicationId + "/status")
                            .header("Authorization", "Bearer " + createToken(hr))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new UpdateApplicationStatusRequest(ApplicationStatus.UNDER_REVIEW))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("UNDER_REVIEW")));

            assertThat(jobRepository.findById(job.getId()).orElseThrow().getStatus()).isEqualTo(JobStatus.OPEN);

            // Step 3: Move to SHORTLISTED
            mockMvc.perform(put("/api/applications/" + applicationId + "/status")
                            .header("Authorization", "Bearer " + createToken(hr))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new UpdateApplicationStatusRequest(ApplicationStatus.SHORTLISTED))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("SHORTLISTED")));

            assertThat(jobRepository.findById(job.getId()).orElseThrow().getStatus()).isEqualTo(JobStatus.OPEN);

            // Step 4: Move to ACCEPTED
            mockMvc.perform(put("/api/applications/" + applicationId + "/status")
                            .header("Authorization", "Bearer " + createToken(hr))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new UpdateApplicationStatusRequest(ApplicationStatus.ACCEPTED))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("ACCEPTED")));

            // Parent Job must STILL be OPEN
            assertThat(jobRepository.findById(job.getId()).orElseThrow().getStatus()).isEqualTo(JobStatus.OPEN);
        }

        @Test
        @DisplayName("Preserves parent Job status as OPEN across rejection and withdrawal workflows")
        void shouldPreserveParentJobStatusAsOpenAcrossRejectionAndWithdrawalWorkflows() throws Exception {
            User candidate1 = createUser("cand1.rejection@example.com", Role.CANDIDATE);
            User candidate2 = createUser("cand2.withdrawal@example.com", Role.CANDIDATE);
            User hr = createUser("hr.rejection@example.com", Role.HR);
            Job job = createJob("Rejection/Withdrawal Job");

            // Candidate 1 applies
            MvcResult app1Result = mockMvc.perform(post("/api/applications")
                            .header("Authorization", "Bearer " + createToken(candidate1))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new ApplyJobRequest(job.getId()))))
                    .andExpect(status().isCreated())
                    .andReturn();
            Long app1Id = objectMapper.readTree(app1Result.getResponse().getContentAsString()).get("id").asLong();

            // HR moves to UNDER_REVIEW then REJECTED
            mockMvc.perform(put("/api/applications/" + app1Id + "/status")
                            .header("Authorization", "Bearer " + createToken(hr))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new UpdateApplicationStatusRequest(ApplicationStatus.UNDER_REVIEW))))
                    .andExpect(status().isOk());

            mockMvc.perform(put("/api/applications/" + app1Id + "/status")
                            .header("Authorization", "Bearer " + createToken(hr))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new UpdateApplicationStatusRequest(ApplicationStatus.REJECTED))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("REJECTED")));

            assertThat(jobRepository.findById(job.getId()).orElseThrow().getStatus()).isEqualTo(JobStatus.OPEN);

            // Candidate 2 applies and withdraws
            MvcResult app2Result = mockMvc.perform(post("/api/applications")
                            .header("Authorization", "Bearer " + createToken(candidate2))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new ApplyJobRequest(job.getId()))))
                    .andExpect(status().isCreated())
                    .andReturn();
            Long app2Id = objectMapper.readTree(app2Result.getResponse().getContentAsString()).get("id").asLong();

            mockMvc.perform(put("/api/applications/" + app2Id + "/withdraw")
                            .header("Authorization", "Bearer " + createToken(candidate2)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("WITHDRAWN")));

            // Parent Job must STILL be OPEN
            assertThat(jobRepository.findById(job.getId()).orElseThrow().getStatus()).isEqualTo(JobStatus.OPEN);
        }

        @Test
        @DisplayName("Candidate can withdraw application from UNDER_REVIEW and SHORTLISTED")
        void candidateCanWithdrawFromUnderReviewAndShortlisted() throws Exception {
            User candidate = createUser("cand.multiwithdraw@example.com", Role.CANDIDATE);
            String token = createToken(candidate);
            Job job1 = createJob("Job 1 UnderReview");
            Job job2 = createJob("Job 2 Shortlisted");

            JobApplication app1 = createApplication(candidate, job1, ApplicationStatus.UNDER_REVIEW);
            JobApplication app2 = createApplication(candidate, job2, ApplicationStatus.SHORTLISTED);

            mockMvc.perform(put("/api/applications/" + app1.getId() + "/withdraw")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("WITHDRAWN")));

            mockMvc.perform(put("/api/applications/" + app2.getId() + "/withdraw")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("WITHDRAWN")));
        }

        @Test
        @DisplayName("Candidate can withdraw already WITHDRAWN application as harmless idempotent transition")
        void candidateCanWithdrawAlreadyWithdrawnApplication() throws Exception {
            User candidate = createUser("cand.idempotent@example.com", Role.CANDIDATE);
            String token = createToken(candidate);
            Job job = createJob("Idempotent Withdraw Job");

            JobApplication app = createApplication(candidate, job, ApplicationStatus.WITHDRAWN);

            mockMvc.perform(put("/api/applications/" + app.getId() + "/withdraw")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("WITHDRAWN")));
        }

        @Test
        @DisplayName("Candidate cannot withdraw REJECTED or ACCEPTED application (terminal states return 409)")
        void candidateCannotWithdrawTerminalApplications() throws Exception {
            User candidate = createUser("cand.terminal@example.com", Role.CANDIDATE);
            String token = createToken(candidate);
            Job job1 = createJob("Job 1 Rejected");
            Job job2 = createJob("Job 2 Accepted");

            JobApplication rejectedApp = createApplication(candidate, job1, ApplicationStatus.REJECTED);
            JobApplication acceptedApp = createApplication(candidate, job2, ApplicationStatus.ACCEPTED);

            mockMvc.perform(put("/api/applications/" + rejectedApp.getId() + "/withdraw")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isConflict());

            mockMvc.perform(put("/api/applications/" + acceptedApp.getId() + "/withdraw")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("HR can update status to same status harmlessly and idempotently (returns 200)")
        void hrCanUpdateStatusIdempotently() throws Exception {
            User hr = createUser("hr.idempotent@example.com", Role.HR);
            User candidate = createUser("cand.hridempotent@example.com", Role.CANDIDATE);
            String hrToken = createToken(hr);
            Job job = createJob("Job Idempotent HR");

            JobApplication app = createApplication(candidate, job, ApplicationStatus.UNDER_REVIEW);

            // UNDER_REVIEW -> UNDER_REVIEW
            mockMvc.perform(put("/api/applications/" + app.getId() + "/status")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new UpdateApplicationStatusRequest(ApplicationStatus.UNDER_REVIEW))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("UNDER_REVIEW")));
        }
    }

    @Nested
    @DisplayName("Stage 6.5 Pagination and Filtering Tests")
    class PaginationAndFilteringTests {

        @Test
        @DisplayName("HR can get paginated applications by job with metadata (returns 200)")
        void hrCanGetPaginatedApplicationsByJob() throws Exception {
            User hr = createUser("hr.pagejob@example.com", Role.HR);
            User cand1 = createUser("c1.pagejob@example.com", Role.CANDIDATE);
            User cand2 = createUser("c2.pagejob@example.com", Role.CANDIDATE);
            User cand3 = createUser("c3.pagejob@example.com", Role.CANDIDATE);
            String hrToken = createToken(hr);
            Job job = createJob("Pagination Job");

            createApplication(cand1, job, ApplicationStatus.APPLIED);
            createApplication(cand2, job, ApplicationStatus.UNDER_REVIEW);
            createApplication(cand3, job, ApplicationStatus.SHORTLISTED);

            mockMvc.perform(get("/api/applications/job/" + job.getId())
                            .param("page", "0")
                            .param("size", "2")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(2)))
                    .andExpect(jsonPath("$.totalElements", is(3)))
                    .andExpect(jsonPath("$.totalPages", is(2)))
                    .andExpect(jsonPath("$.number", is(0)))
                    .andExpect(jsonPath("$.size", is(2)));
        }

        @Test
        @DisplayName("Admin can get paginated applications by job (returns 200), Manager gets 403")
        void adminCanGetPaginatedApplicationsByJob() throws Exception {
            User manager = createUser("mgr.pagejob@example.com", Role.MANAGER);
            User admin = createUser("adm.pagejob@example.com", Role.ADMIN);
            User cand = createUser("c.pagejob2@example.com", Role.CANDIDATE);
            Job job = createJob("Job Manager Admin Page");
            createApplication(cand, job, ApplicationStatus.APPLIED);

            mockMvc.perform(get("/api/applications/job/" + job.getId())
                            .param("page", "0")
                            .param("size", "10")
                            .header("Authorization", "Bearer " + createToken(manager)))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/applications/job/" + job.getId())
                            .param("page", "0")
                            .param("size", "10")
                            .header("Authorization", "Bearer " + createToken(admin)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.totalElements", is(1)));
        }

        @Test
        @DisplayName("Candidate and Employee cannot get paginated applications by job (returns 403)")
        void candidateAndEmployeeCannotGetPaginatedApplicationsByJob() throws Exception {
            User candidate = createUser("cand.pagejob.forbid@example.com", Role.CANDIDATE);
            User employee = createUser("emp.pagejob.forbid@example.com", Role.EMPLOYEE);
            Job job = createJob("Job Forbidden");

            mockMvc.perform(get("/api/applications/job/" + job.getId())
                            .param("page", "0")
                            .param("size", "10")
                            .header("Authorization", "Bearer " + createToken(candidate)))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/applications/job/" + job.getId())
                            .param("page", "0")
                            .param("size", "10")
                            .header("Authorization", "Bearer " + createToken(employee)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR can get paginated applications by status with metadata (returns 200)")
        void hrCanGetPaginatedApplicationsByStatus() throws Exception {
            User hr = createUser("hr.pagestat@example.com", Role.HR);
            User cand1 = createUser("c1.pagestat@example.com", Role.CANDIDATE);
            User cand2 = createUser("c2.pagestat@example.com", Role.CANDIDATE);
            User cand3 = createUser("c3.pagestat@example.com", Role.CANDIDATE);
            String hrToken = createToken(hr);
            Job job = createJob("Status Pagination Job");

            createApplication(cand1, job, ApplicationStatus.SHORTLISTED);
            createApplication(cand2, job, ApplicationStatus.SHORTLISTED);
            createApplication(cand3, job, ApplicationStatus.SHORTLISTED);

            mockMvc.perform(get("/api/applications/status/SHORTLISTED")
                            .param("page", "0")
                            .param("size", "2")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(2)))
                    .andExpect(jsonPath("$.totalElements", is(3)))
                    .andExpect(jsonPath("$.totalPages", is(2)))
                    .andExpect(jsonPath("$.number", is(0)))
                    .andExpect(jsonPath("$.size", is(2)))
                    .andExpect(jsonPath("$.content[0].status", is("SHORTLISTED")))
                    .andExpect(jsonPath("$.content[1].status", is("SHORTLISTED")));
        }

        @Test
        @DisplayName("Admin can get paginated applications by status (returns 200), Manager gets 403")
        void adminCanGetPaginatedApplicationsByStatus() throws Exception {
            User manager = createUser("mgr.pagestat@example.com", Role.MANAGER);
            User admin = createUser("adm.pagestat@example.com", Role.ADMIN);
            User cand = createUser("c.pagestat2@example.com", Role.CANDIDATE);
            Job job = createJob("Job Manager Admin Stat");
            createApplication(cand, job, ApplicationStatus.APPLIED);

            mockMvc.perform(get("/api/applications/status/APPLIED")
                            .param("page", "0")
                            .param("size", "10")
                            .header("Authorization", "Bearer " + createToken(manager)))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/applications/status/APPLIED")
                            .param("page", "0")
                            .param("size", "10")
                            .header("Authorization", "Bearer " + createToken(admin)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(1)));
        }

        @Test
        @DisplayName("Candidate and Employee cannot get paginated applications by status (returns 403)")
        void candidateAndEmployeeCannotGetPaginatedApplicationsByStatus() throws Exception {
            User candidate = createUser("cand.pagestat.forbid@example.com", Role.CANDIDATE);
            User employee = createUser("emp.pagestat.forbid@example.com", Role.EMPLOYEE);

            mockMvc.perform(get("/api/applications/status/APPLIED")
                            .param("page", "0")
                            .param("size", "10")
                            .header("Authorization", "Bearer " + createToken(candidate)))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/applications/status/APPLIED")
                            .param("page", "0")
                            .param("size", "10")
                            .header("Authorization", "Bearer " + createToken(employee)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("When only page is provided, defaults size to 20 and returns paginated response")
        void whenOnlyPageProvided_usesDefaultSize() throws Exception {
            User hr = createUser("hr.pageonly@example.com", Role.HR);
            User cand = createUser("c.pageonly@example.com", Role.CANDIDATE);
            Job job = createJob("Page Only Job");
            createApplication(cand, job, ApplicationStatus.APPLIED);

            mockMvc.perform(get("/api/applications/job/" + job.getId())
                            .param("page", "0")
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.size", is(20)))
                    .andExpect(jsonPath("$.number", is(0)));
        }

        @Test
        @DisplayName("When only size is provided, defaults page to 0 and returns paginated response")
        void whenOnlySizeProvided_usesDefaultPage() throws Exception {
            User hr = createUser("hr.sizeonly@example.com", Role.HR);
            User cand = createUser("c.sizeonly@example.com", Role.CANDIDATE);
            Job job = createJob("Size Only Job");
            createApplication(cand, job, ApplicationStatus.APPLIED);

            mockMvc.perform(get("/api/applications/job/" + job.getId())
                            .param("size", "5")
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.size", is(5)))
                    .andExpect(jsonPath("$.number", is(0)));
        }

        @Test
        @DisplayName("When neither page nor size is provided, returns unpaginated List (backward compatibility)")
        void whenNeitherPageNorSizeProvided_returnsUnpaginatedList() throws Exception {
            User hr = createUser("hr.unpaged@example.com", Role.HR);
            User cand = createUser("c.unpaged@example.com", Role.CANDIDATE);
            Job job = createJob("Unpaged Job");
            createApplication(cand, job, ApplicationStatus.APPLIED);

            // Job endpoint returns top-level array
            mockMvc.perform(get("/api/applications/job/" + job.getId())
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].jobId", is(job.getId().intValue())));

            // Status endpoint returns top-level array
            mockMvc.perform(get("/api/applications/status/APPLIED")
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].status", is("APPLIED")));
        }

        @Test
        @DisplayName("Paginated query supports custom sort order")
        void paginatedQuerySupportsCustomSort() throws Exception {
            User hr = createUser("hr.sort@example.com", Role.HR);
            User cand1 = createUser("c1.sort@example.com", Role.CANDIDATE);
            User cand2 = createUser("c2.sort@example.com", Role.CANDIDATE);
            Job job = createJob("Sort Job");
            JobApplication app1 = createApplication(cand1, job, ApplicationStatus.APPLIED);
            JobApplication app2 = createApplication(cand2, job, ApplicationStatus.APPLIED);

            mockMvc.perform(get("/api/applications/job/" + job.getId())
                            .param("page", "0")
                            .param("size", "10")
                            .param("sort", "id,desc")
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(2)))
                    .andExpect(jsonPath("$.content[0].id", is(app2.getId().intValue())))
                    .andExpect(jsonPath("$.content[1].id", is(app1.getId().intValue())));
        }

        @Test
        @DisplayName("Validation: negative page returns 400 Bad Request")
        void negativePageReturns400() throws Exception {
            User hr = createUser("hr.negpage@example.com", Role.HR);
            Job job = createJob("Negative Page Job");

            mockMvc.perform(get("/api/applications/job/" + job.getId())
                            .param("page", "-1")
                            .param("size", "10")
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(get("/api/applications/status/APPLIED")
                            .param("page", "-1")
                            .param("size", "10")
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Validation: zero or negative size returns 400 Bad Request")
        void zeroOrNegativeSizeReturns400() throws Exception {
            User hr = createUser("hr.zerosize@example.com", Role.HR);
            Job job = createJob("Zero Size Job");

            mockMvc.perform(get("/api/applications/job/" + job.getId())
                            .param("page", "0")
                            .param("size", "0")
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(get("/api/applications/job/" + job.getId())
                            .param("page", "0")
                            .param("size", "-5")
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Validation: size exceeding 100 returns 400 Bad Request")
        void sizeExceeding100Returns400() throws Exception {
            User hr = createUser("hr.excessivesize@example.com", Role.HR);
            Job job = createJob("Excessive Size Job");

            mockMvc.perform(get("/api/applications/job/" + job.getId())
                            .param("page", "0")
                            .param("size", "101")
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(get("/api/applications/status/APPLIED")
                            .param("page", "0")
                            .param("size", "101")
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Validation: non-numeric page or size returns 400 Bad Request")
        void nonNumericPageOrSizeReturns400() throws Exception {
            User hr = createUser("hr.nonnumeric@example.com", Role.HR);
            Job job = createJob("Non Numeric Job");

            mockMvc.perform(get("/api/applications/job/" + job.getId())
                            .param("page", "abc")
                            .param("size", "10")
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(get("/api/applications/job/" + job.getId())
                            .param("page", "0")
                            .param("size", "xyz")
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Paginated query for non-existent job returns 404 Not Found")
        void paginatedQueryForNonExistentJobReturns404() throws Exception {
            User hr = createUser("hr.notfoundjob@example.com", Role.HR);

            mockMvc.perform(get("/api/applications/job/99999")
                            .param("page", "0")
                            .param("size", "10")
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isNotFound());
        }
    }
}
