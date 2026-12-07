package com.taskmatch.auth;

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
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RoleAuthorizationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
    }

    private String createTokenForRole(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("SecurePassword123!"), role);
        User savedUser = userRepository.save(user);
        return jwtService.generateToken(savedUser);
    }

    @Nested
    @DisplayName("Candidate Access Tests")
    class CandidateAccessTests {

        @Test
        @DisplayName("CANDIDATE should access candidate endpoint with 200")
        void candidateCanAccessCandidateEndpoint() throws Exception {
            String token = createTokenForRole("candidate@test.com", Role.CANDIDATE);

            mockMvc.perform(get("/api/test/candidate")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").value("Candidate endpoint"))
                    .andExpect(jsonPath("$.role").value("CANDIDATE"));
        }

        @Test
        @DisplayName("CANDIDATE should receive 403 on employee, hr, manager, and admin endpoints")
        void candidateDeniedAccessToOtherRoleEndpoints() throws Exception {
            String token = createTokenForRole("candidate@test.com", Role.CANDIDATE);

            mockMvc.perform(get("/api/test/employee")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/test/hr")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/test/manager")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/test/admin")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Employee Access Tests")
    class EmployeeAccessTests {

        @Test
        @DisplayName("EMPLOYEE should access employee endpoint with 200")
        void employeeCanAccessEmployeeEndpoint() throws Exception {
            String token = createTokenForRole("employee@test.com", Role.EMPLOYEE);

            mockMvc.perform(get("/api/test/employee")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").value("Employee endpoint"))
                    .andExpect(jsonPath("$.role").value("EMPLOYEE"));
        }

        @Test
        @DisplayName("EMPLOYEE should receive 403 on candidate, hr, manager, and admin endpoints")
        void employeeDeniedAccessToOtherRoleEndpoints() throws Exception {
            String token = createTokenForRole("employee@test.com", Role.EMPLOYEE);

            mockMvc.perform(get("/api/test/candidate")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/test/hr")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/test/manager")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/test/admin")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("HR Access Tests")
    class HrAccessTests {

        @Test
        @DisplayName("HR should access hr endpoint with 200")
        void hrCanAccessHrEndpoint() throws Exception {
            String token = createTokenForRole("hr@test.com", Role.HR);

            mockMvc.perform(get("/api/test/hr")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").value("HR endpoint"))
                    .andExpect(jsonPath("$.role").value("HR"));
        }

        @Test
        @DisplayName("HR should receive 403 on candidate, employee, manager, and admin endpoints")
        void hrDeniedAccessToOtherRoleEndpoints() throws Exception {
            String token = createTokenForRole("hr@test.com", Role.HR);

            mockMvc.perform(get("/api/test/candidate")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/test/employee")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/test/manager")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/test/admin")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Manager Access Tests")
    class ManagerAccessTests {

        @Test
        @DisplayName("MANAGER should access manager endpoint with 200")
        void managerCanAccessManagerEndpoint() throws Exception {
            String token = createTokenForRole("manager@test.com", Role.MANAGER);

            mockMvc.perform(get("/api/test/manager")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").value("Manager endpoint"))
                    .andExpect(jsonPath("$.role").value("MANAGER"));
        }

        @Test
        @DisplayName("MANAGER should receive 403 on candidate, employee, hr, and admin endpoints")
        void managerDeniedAccessToOtherRoleEndpoints() throws Exception {
            String token = createTokenForRole("manager@test.com", Role.MANAGER);

            mockMvc.perform(get("/api/test/candidate")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/test/employee")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/test/hr")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/test/admin")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Admin Access Tests")
    class AdminAccessTests {

        @Test
        @DisplayName("ADMIN should access admin endpoint with 200")
        void adminCanAccessAdminEndpoint() throws Exception {
            String token = createTokenForRole("admin@test.com", Role.ADMIN);

            mockMvc.perform(get("/api/test/admin")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").value("Admin endpoint"))
                    .andExpect(jsonPath("$.role").value("ADMIN"));
        }

        @Test
        @DisplayName("ADMIN should receive 403 on candidate, employee, hr, and manager endpoints")
        void adminDeniedAccessToOtherRoleEndpoints() throws Exception {
            String token = createTokenForRole("admin@test.com", Role.ADMIN);

            mockMvc.perform(get("/api/test/candidate")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/test/employee")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/test/hr")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/test/manager")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Unauthenticated Access Tests")
    class UnauthenticatedAccessTests {

        @Test
        @DisplayName("Unauthenticated request to /api/test/candidate must return 401")
        void unauthenticatedCandidateEndpointReturns401() throws Exception {
            mockMvc.perform(get("/api/test/candidate"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated request to /api/test/employee must return 401")
        void unauthenticatedEmployeeEndpointReturns401() throws Exception {
            mockMvc.perform(get("/api/test/employee"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated request to /api/test/hr must return 401")
        void unauthenticatedHrEndpointReturns401() throws Exception {
            mockMvc.perform(get("/api/test/hr"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated request to /api/test/manager must return 401")
        void unauthenticatedManagerEndpointReturns401() throws Exception {
            mockMvc.perform(get("/api/test/manager"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated request to /api/test/admin must return 401")
        void unauthenticatedAdminEndpointReturns401() throws Exception {
            mockMvc.perform(get("/api/test/admin"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("/api/auth/me Access For All Roles")
    class AuthMeAccessTests {

        @Test
        @DisplayName("CANDIDATE can access /api/auth/me and receive 200")
        void candidateCanAccessMe() throws Exception {
            String token = createTokenForRole("me.candidate@test.com", Role.CANDIDATE);

            mockMvc.perform(get("/api/auth/me")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("me.candidate@test.com"))
                    .andExpect(jsonPath("$.role").value("CANDIDATE"));
        }

        @Test
        @DisplayName("EMPLOYEE can access /api/auth/me and receive 200")
        void employeeCanAccessMe() throws Exception {
            String token = createTokenForRole("me.employee@test.com", Role.EMPLOYEE);

            mockMvc.perform(get("/api/auth/me")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("me.employee@test.com"))
                    .andExpect(jsonPath("$.role").value("EMPLOYEE"));
        }

        @Test
        @DisplayName("HR can access /api/auth/me and receive 200")
        void hrCanAccessMe() throws Exception {
            String token = createTokenForRole("me.hr@test.com", Role.HR);

            mockMvc.perform(get("/api/auth/me")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("me.hr@test.com"))
                    .andExpect(jsonPath("$.role").value("HR"));
        }

        @Test
        @DisplayName("MANAGER can access /api/auth/me and receive 200")
        void managerCanAccessMe() throws Exception {
            String token = createTokenForRole("me.manager@test.com", Role.MANAGER);

            mockMvc.perform(get("/api/auth/me")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("me.manager@test.com"))
                    .andExpect(jsonPath("$.role").value("MANAGER"));
        }

        @Test
        @DisplayName("ADMIN can access /api/auth/me and receive 200")
        void adminCanAccessMe() throws Exception {
            String token = createTokenForRole("me.admin@test.com", Role.ADMIN);

            mockMvc.perform(get("/api/auth/me")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("me.admin@test.com"))
                    .andExpect(jsonPath("$.role").value("ADMIN"));
        }
    }

    @Nested
    @DisplayName("Public Endpoints Integrity")
    class PublicEndpointsIntegrityTests {

        @Test
        @DisplayName("Health endpoint /api/health remains publicly accessible without token")
        void healthEndpointRemainsPublic() throws Exception {
            mockMvc.perform(get("/api/health"))
                    .andExpect(status().isOk())
                    .andExpect(content().string("TaskMatch API is running!"));
        }

        @Test
        @DisplayName("Registration /api/auth/register remains publicly accessible")
        void registerEndpointRemainsPublic() throws Exception {
            String request = """
                    {
                        "email": "public.reg@test.com",
                        "password": "Password123!",
                        "role": "EMPLOYEE"
                    }
                    """;

            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(request))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("public.reg@test.com"))
                    .andExpect(jsonPath("$.role").value("EMPLOYEE"));
        }

        @Test
        @DisplayName("Login /api/auth/login remains publicly accessible and issues JWT")
        void loginEndpointRemainsPublic() throws Exception {
            createTokenForRole("login.public@test.com", Role.ADMIN);

            String request = """
                    {
                        "email": "login.public@test.com",
                        "password": "SecurePassword123!"
                    }
                    """;

            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(request))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.token").isString())
                    .andExpect(jsonPath("$.role").value("ADMIN"));
        }
    }
}
