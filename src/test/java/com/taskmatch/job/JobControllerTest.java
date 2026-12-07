package com.taskmatch.job;

import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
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

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class JobControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jobRepository.deleteAll();
        userRepository.deleteAll();
    }

    private String createToken(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        User saved = userRepository.saveAndFlush(user);
        return jwtService.generateToken(saved);
    }

    private Job createJob(String title, JobStatus status, EmploymentType type, String location) {
        Job job = new Job(title, "Description for " + title, location, type, status);
        return jobRepository.saveAndFlush(job);
    }

    @Nested
    @DisplayName("Authentication Tests")
    class AuthenticationTests {

        @Test
        @DisplayName("Unauthenticated GET /api/jobs returns 401")
        void unauthenticatedGetAllReturns401() throws Exception {
            mockMvc.perform(get("/api/jobs"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated GET /api/jobs/{id} returns 401")
        void unauthenticatedGetByIdReturns401() throws Exception {
            mockMvc.perform(get("/api/jobs/1"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated POST /api/jobs returns 401")
        void unauthenticatedPostReturns401() throws Exception {
            String body = """
                    {
                        "title": "Engineer",
                        "description": "Desc",
                        "employmentType": "FULL_TIME",
                        "status": "OPEN"
                    }
                    """;
            mockMvc.perform(post("/api/jobs")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("Read Authorization Tests")
    class ReadAuthorizationTests {

        @Test
        @DisplayName("All authenticated roles can list jobs")
        void allRolesCanListJobs() throws Exception {
            createJob("Software Developer", JobStatus.OPEN, EmploymentType.FULL_TIME, "Remote");

            for (Role role : Role.values()) {
                String token = createToken("user." + role.name().toLowerCase() + "@example.com", role);

                mockMvc.perform(get("/api/jobs")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$", hasSize(1)))
                        .andExpect(jsonPath("$[0].title").value("Software Developer"));
            }
        }
    }

    @Nested
    @DisplayName("Write Authorization Tests")
    class WriteAuthorizationTests {

        @Test
        @DisplayName("HR and ADMIN can create jobs with 201")
        void hrAndAdminCanCreateJobs() throws Exception {
            String hrToken = createToken("hr.creator@example.com", Role.HR);
            String adminToken = createToken("admin.creator@example.com", Role.ADMIN);

            String body1 = """
                    {
                        "title": "HR Created Job",
                        "description": "Created by HR",
                        "location": "Boston, MA",
                        "employmentType": "FULL_TIME",
                        "status": "DRAFT"
                    }
                    """;

            mockMvc.perform(post("/api/jobs")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body1))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.title").value("HR Created Job"));

            String body2 = """
                    {
                        "title": "Admin Created Job",
                        "description": "Created by Admin",
                        "location": "Chicago, IL",
                        "employmentType": "CONTRACT",
                        "status": "OPEN"
                    }
                    """;

            mockMvc.perform(post("/api/jobs")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body2))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.title").value("Admin Created Job"));
        }

        @Test
        @DisplayName("CANDIDATE, EMPLOYEE, and MANAGER cannot create jobs and receive 403")
        void unauthorizedRolesCannotCreateJobs() throws Exception {
            Role[] unauthorizedRoles = {Role.CANDIDATE, Role.EMPLOYEE, Role.MANAGER};

            String body = """
                    {
                        "title": "Unauthorized Job",
                        "description": "Should fail",
                        "employmentType": "FULL_TIME",
                        "status": "OPEN"
                    }
                    """;

            for (Role role : unauthorizedRoles) {
                String token = createToken("unauth." + role.name().toLowerCase() + "@example.com", role);

                mockMvc.perform(post("/api/jobs")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                        .andExpect(status().isForbidden());
            }
        }

        @Test
        @DisplayName("CANDIDATE, EMPLOYEE, and MANAGER cannot update, open, or close jobs and receive 403")
        void unauthorizedRolesCannotModifyJobs() throws Exception {
            Job job = createJob("Editable Job", JobStatus.OPEN, EmploymentType.FULL_TIME, "Dallas, TX");

            Role[] unauthorizedRoles = {Role.CANDIDATE, Role.EMPLOYEE, Role.MANAGER};
            String updateBody = """
                    {
                        "title": "Modified Title",
                        "description": "Modified Description",
                        "location": "Dallas, TX",
                        "employmentType": "FULL_TIME",
                        "status": "OPEN"
                    }
                    """;

            for (Role role : unauthorizedRoles) {
                String token = createToken("modifier." + role.name().toLowerCase() + "@example.com", role);

                mockMvc.perform(put("/api/jobs/" + job.getId())
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(updateBody))
                        .andExpect(status().isForbidden());

                mockMvc.perform(put("/api/jobs/" + job.getId() + "/open")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());

                mockMvc.perform(put("/api/jobs/" + job.getId() + "/close")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }

        @Test
        @DisplayName("HR and ADMIN can update, open, and close jobs")
        void hrAndAdminCanModifyJobs() throws Exception {
            Job job = createJob("Transition Job", JobStatus.DRAFT, EmploymentType.FULL_TIME, "Remote");
            String hrToken = createToken("hr.updater@example.com", Role.HR);
            String adminToken = createToken("admin.updater@example.com", Role.ADMIN);

            // HR updates job
            String updateBody = """
                    {
                        "title": "Updated by HR",
                        "description": "New description",
                        "location": "Remote",
                        "employmentType": "PART_TIME",
                        "status": "DRAFT"
                    }
                    """;

            mockMvc.perform(put("/api/jobs/" + job.getId())
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.title").value("Updated by HR"));

            // Admin opens job
            mockMvc.perform(put("/api/jobs/" + job.getId() + "/open")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("OPEN"));

            // HR closes job
            mockMvc.perform(put("/api/jobs/" + job.getId() + "/close")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("CLOSED"));
        }
    }

    @Nested
    @DisplayName("CRUD and Retrieval Tests")
    class CrudAndRetrievalTests {

        @Test
        @DisplayName("GET /api/jobs/{id} returns 200 for existing job and 404 for missing job")
        void getJobByIdReturnsExpectedStatus() throws Exception {
            String token = createToken("reader@example.com", Role.CANDIDATE);
            Job job = createJob("Backend Dev", JobStatus.OPEN, EmploymentType.FULL_TIME, "Denver, CO");

            mockMvc.perform(get("/api/jobs/" + job.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(job.getId()))
                    .andExpect(jsonPath("$.title").value("Backend Dev"))
                    .andExpect(jsonPath("$.password").doesNotExist());

            mockMvc.perform(get("/api/jobs/99999")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value("Job not found with ID: 99999"));
        }
    }

    @Nested
    @DisplayName("Validation Tests")
    class ValidationTests {

        @Test
        @DisplayName("Reject invalid fields on POST /api/jobs with 400 Bad Request")
        void createJobValidationFailures() throws Exception {
            String hrToken = createToken("hr.val@example.com", Role.HR);

            // Blank title
            mockMvc.perform(post("/api/jobs")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "title": "",
                                        "description": "Desc",
                                        "employmentType": "FULL_TIME",
                                        "status": "OPEN"
                                    }
                                    """))
                    .andExpect(status().isBadRequest());

            // Over-length title (> 150)
            mockMvc.perform(post("/api/jobs")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "title": "%s",
                                        "description": "Desc",
                                        "employmentType": "FULL_TIME",
                                        "status": "OPEN"
                                    }
                                    """.formatted("A".repeat(151))))
                    .andExpect(status().isBadRequest());

            // Blank description
            mockMvc.perform(post("/api/jobs")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "title": "Valid Title",
                                        "description": "",
                                        "employmentType": "FULL_TIME",
                                        "status": "OPEN"
                                    }
                                    """))
                    .andExpect(status().isBadRequest());

            // Over-length location (> 150)
            mockMvc.perform(post("/api/jobs")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "title": "Valid Title",
                                        "description": "Valid Description",
                                        "location": "%s",
                                        "employmentType": "FULL_TIME",
                                        "status": "OPEN"
                                    }
                                    """.formatted("B".repeat(151))))
                    .andExpect(status().isBadRequest());

            // Null employmentType
            mockMvc.perform(post("/api/jobs")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "title": "Valid Title",
                                        "description": "Valid Description",
                                        "employmentType": null,
                                        "status": "OPEN"
                                    }
                                    """))
                    .andExpect(status().isBadRequest());

            // Null status
            mockMvc.perform(post("/api/jobs")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "title": "Valid Title",
                                        "description": "Valid Description",
                                        "employmentType": "FULL_TIME",
                                        "status": null
                                    }
                                    """))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("Filtering Tests")
    class FilteringTests {

        @Test
        @DisplayName("Filter by status, employmentType, location, and combined criteria")
        void filteringEndpointsWork() throws Exception {
            String token = createToken("filter.tester@example.com", Role.EMPLOYEE);
            createJob("Job 1", JobStatus.OPEN, EmploymentType.FULL_TIME, "Seattle, WA");
            createJob("Job 2", JobStatus.OPEN, EmploymentType.CONTRACT, "Seattle, WA");
            createJob("Job 3", JobStatus.CLOSED, EmploymentType.FULL_TIME, "Austin, TX");

            // GET /api/jobs/status/OPEN
            mockMvc.perform(get("/api/jobs/status/OPEN")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));

            // GET /api/jobs/employment-type/FULL_TIME
            mockMvc.perform(get("/api/jobs/employment-type/FULL_TIME")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));

            // GET /api/jobs/location/seattle, wa
            mockMvc.perform(get("/api/jobs/location/seattle, wa")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));

            // GET /api/jobs/filter?status=OPEN&employmentType=FULL_TIME
            mockMvc.perform(get("/api/jobs/filter?status=OPEN&employmentType=FULL_TIME")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].title").value("Job 1"));

            // GET /api/jobs/filter (no params) returns all jobs
            mockMvc.perform(get("/api/jobs/filter")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(3)));

            // Invalid enum in path or query param returns 400 Bad Request
            mockMvc.perform(get("/api/jobs/status/INVALID_STATUS")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(get("/api/jobs/employment-type/INVALID_TYPE")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(get("/api/jobs/filter?status=INVALID_STATUS")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("State Transition Tests")
    class StateTransitionTests {

        @Test
        @DisplayName("DRAFT to CLOSED returns 409 Conflict")
        void draftToClosedReturns409() throws Exception {
            Job job = createJob("Draft Job", JobStatus.DRAFT, EmploymentType.FULL_TIME, "Remote");
            String hrToken = createToken("hr.transition@example.com", Role.HR);

            // Attempt to close a draft job directly
            mockMvc.perform(put("/api/jobs/" + job.getId() + "/close")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error").value("Cannot transition job directly from DRAFT to CLOSED"));
        }
    }
}
