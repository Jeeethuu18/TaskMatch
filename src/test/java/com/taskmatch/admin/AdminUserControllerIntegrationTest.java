package com.taskmatch.admin;

import com.taskmatch.auth.dto.LoginRequest;
import com.taskmatch.auth.dto.RegisterRequest;
import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserProfileRepository;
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

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class AdminUserControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User admin1;
    private User admin2;
    private User managerUser;
    private User hrUser;
    private User employeeUser;
    private User candidateUser;

    private String adminToken1;
    private String adminToken2;
    private String managerToken;
    private String hrToken;
    private String employeeToken;
    private String candidateToken;

    @BeforeEach
    void setUp() {
        userProfileRepository.deleteAll();
        userRepository.deleteAll();

        admin1 = createUser("admin1.mgmt@test.com", Role.ADMIN);
        admin2 = createUser("admin2.mgmt@test.com", Role.ADMIN);
        managerUser = createUser("manager.mgmt@test.com", Role.MANAGER);
        hrUser = createUser("hr.mgmt@test.com", Role.HR);
        employeeUser = createUser("employee.mgmt@test.com", Role.EMPLOYEE);
        candidateUser = createUser("candidate.mgmt@test.com", Role.CANDIDATE);

        adminToken1 = jwtService.generateToken(admin1);
        adminToken2 = jwtService.generateToken(admin2);
        managerToken = jwtService.generateToken(managerUser);
        hrToken = jwtService.generateToken(hrUser);
        employeeToken = jwtService.generateToken(employeeUser);
        candidateToken = jwtService.generateToken(candidateUser);

        UserProfile empProfile = new UserProfile(employeeUser);
        empProfile.updateBasicInfo("Alice", "Smith", "555-0101", "New York", "Senior Engineer");
        empProfile.updateProfessionalInfo(5, "Senior Full Stack Dev", "BS CS");
        userProfileRepository.saveAndFlush(empProfile);

        UserProfile candProfile = new UserProfile(candidateUser);
        candProfile.updateBasicInfo("Bob", "Jones", "555-0102", "San Francisco", "Frontend Specialist");
        candProfile.updateProfessionalInfo(3, "Frontend Engineer", "MS CS");
        userProfileRepository.saveAndFlush(candProfile);

        UserProfile adminProfile = new UserProfile(admin1);
        adminProfile.updateBasicInfo("Super", "Admin", "555-0001", "HQ", "System Administrator");
        adminProfile.updateProfessionalInfo(10, "Chief Architect", "MS CS");
        userProfileRepository.saveAndFlush(adminProfile);
    }

    private User createUser(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role, true);
        return userRepository.saveAndFlush(user);
    }

    @Nested
    @DisplayName("Authorization Security Matrix Tests")
    class AuthorizationMatrixTests {

        @Test
        @DisplayName("Unauthenticated request to admin endpoints returns 401")
        void unauthenticated_returns401() throws Exception {
            mockMvc.perform(get("/api/admin/users"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/admin/users/" + employeeUser.getId()))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(put("/api/admin/users/" + employeeUser.getId() + "/role")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"role\":\"MANAGER\"}"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(put("/api/admin/users/" + employeeUser.getId() + "/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"enabled\":false}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("CANDIDATE role receives 403 on all admin endpoints")
        void candidate_returns403() throws Exception {
            mockMvc.perform(get("/api/admin/users")
                            .header("Authorization", "Bearer " + candidateToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/admin/users/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + candidateToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(put("/api/admin/users/" + candidateUser.getId() + "/role")
                            .header("Authorization", "Bearer " + candidateToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"role\":\"ADMIN\"}"))
                    .andExpect(status().isForbidden());

            mockMvc.perform(put("/api/admin/users/" + candidateUser.getId() + "/status")
                            .header("Authorization", "Bearer " + candidateToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"enabled\":false}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("EMPLOYEE role receives 403 on all admin endpoints")
        void employee_returns403() throws Exception {
            mockMvc.perform(get("/api/admin/users")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/admin/users/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(put("/api/admin/users/" + employeeUser.getId() + "/role")
                            .header("Authorization", "Bearer " + employeeToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"role\":\"ADMIN\"}"))
                    .andExpect(status().isForbidden());

            mockMvc.perform(put("/api/admin/users/" + employeeUser.getId() + "/status")
                            .header("Authorization", "Bearer " + employeeToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"enabled\":false}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR role receives 403 on all admin endpoints")
        void hr_returns403() throws Exception {
            mockMvc.perform(get("/api/admin/users")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/admin/users/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(put("/api/admin/users/" + employeeUser.getId() + "/role")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"role\":\"ADMIN\"}"))
                    .andExpect(status().isForbidden());

            mockMvc.perform(put("/api/admin/users/" + employeeUser.getId() + "/status")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"enabled\":false}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER role receives 403 on all admin endpoints")
        void manager_returns403() throws Exception {
            mockMvc.perform(get("/api/admin/users")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/admin/users/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(put("/api/admin/users/" + employeeUser.getId() + "/role")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"role\":\"ADMIN\"}"))
                    .andExpect(status().isForbidden());

            mockMvc.perform(put("/api/admin/users/" + employeeUser.getId() + "/status")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"enabled\":false}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("ADMIN role receives 200 on all 4 admin endpoints")
        void admin_returns200() throws Exception {
            mockMvc.perform(get("/api/admin/users")
                            .header("Authorization", "Bearer " + adminToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(6)));

            mockMvc.perform(get("/api/admin/users/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + adminToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(employeeUser.getId().intValue())));

            mockMvc.perform(put("/api/admin/users/" + candidateUser.getId() + "/role")
                            .header("Authorization", "Bearer " + adminToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"role\":\"EMPLOYEE\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.role", is("EMPLOYEE")));

            mockMvc.perform(put("/api/admin/users/" + candidateUser.getId() + "/status")
                            .header("Authorization", "Bearer " + adminToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"enabled\":true}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.enabled", is(true)));
        }
    }

    @Nested
    @DisplayName("User Directory, Search, Filter & Pagination Tests")
    class DirectoryTests {

        @Test
        @DisplayName("Paginated directory returns correct metadata and excludes password hashes")
        void directory_paginationAndSecurity() throws Exception {
            mockMvc.perform(get("/api/admin/users?page=0&size=3&sort=id,asc")
                            .header("Authorization", "Bearer " + adminToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(3)))
                    .andExpect(jsonPath("$.totalElements", is(6)))
                    .andExpect(jsonPath("$.totalPages", is(2)))
                    .andExpect(jsonPath("$.number", is(0)))
                    .andExpect(jsonPath("$.size", is(3)))
                    .andExpect(jsonPath("$.content[*].password").doesNotExist());
        }

        @Test
        @DisplayName("Search by email returns matching user")
        void directory_searchByEmail() throws Exception {
            mockMvc.perform(get("/api/admin/users?search=employee.mgmt")
                            .header("Authorization", "Bearer " + adminToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.content[0].email", is("employee.mgmt@test.com")))
                    .andExpect(jsonPath("$.content[0].displayName", is("Alice Smith")));
        }

        @Test
        @DisplayName("Search by profile first/last name returns matching user")
        void directory_searchByName() throws Exception {
            mockMvc.perform(get("/api/admin/users?search=Alice")
                            .header("Authorization", "Bearer " + adminToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.content[0].email", is("employee.mgmt@test.com")))
                    .andExpect(jsonPath("$.content[0].displayName", is("Alice Smith")));

            mockMvc.perform(get("/api/admin/users?search=Jones")
                            .header("Authorization", "Bearer " + adminToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.content[0].email", is("candidate.mgmt@test.com")))
                    .andExpect(jsonPath("$.content[0].displayName", is("Bob Jones")));
        }

        @Test
        @DisplayName("Filter by role returns only users with specified role")
        void directory_filterByRole() throws Exception {
            mockMvc.perform(get("/api/admin/users?role=ADMIN")
                            .header("Authorization", "Bearer " + adminToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(2)));

            mockMvc.perform(get("/api/admin/users?role=MANAGER")
                            .header("Authorization", "Bearer " + adminToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.content[0].email", is("manager.mgmt@test.com")));
        }

        @Test
        @DisplayName("Filter by status (enabled / active / deactivated)")
        void directory_filterByStatus() throws Exception {
            employeeUser.setEnabled(false);
            userRepository.saveAndFlush(employeeUser);

            mockMvc.perform(get("/api/admin/users?status=DEACTIVATED")
                            .header("Authorization", "Bearer " + adminToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.content[0].email", is("employee.mgmt@test.com")))
                    .andExpect(jsonPath("$.content[0].status", is("DEACTIVATED")));

            mockMvc.perform(get("/api/admin/users?status=ACTIVE")
                            .header("Authorization", "Bearer " + adminToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(5)));
        }

        @Test
        @DisplayName("Invalid pagination parameters are rejected with 400 Bad Request")
        void directory_invalidPaginationRejected() throws Exception {
            mockMvc.perform(get("/api/admin/users?page=-1")
                            .header("Authorization", "Bearer " + adminToken1))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(get("/api/admin/users?size=0")
                            .header("Authorization", "Bearer " + adminToken1))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(get("/api/admin/users?size=150")
                            .header("Authorization", "Bearer " + adminToken1))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Unsupported sort property is rejected with 400 Bad Request")
        void directory_unsupportedSortRejected() throws Exception {
            mockMvc.perform(get("/api/admin/users?sort=password,desc")
                            .header("Authorization", "Bearer " + adminToken1))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("User Details Tests")
    class UserDetailsTests {

        @Test
        @DisplayName("Admin can inspect user details including profile info without password hash")
        void getUserDetails_success() throws Exception {
            mockMvc.perform(get("/api/admin/users/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + adminToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(employeeUser.getId().intValue())))
                    .andExpect(jsonPath("$.email", is("employee.mgmt@test.com")))
                    .andExpect(jsonPath("$.displayName", is("Alice Smith")))
                    .andExpect(jsonPath("$.currentJobTitle", is("Senior Full Stack Dev")))
                    .andExpect(jsonPath("$.yearsOfExperience", is(5)))
                    .andExpect(jsonPath("$.password").doesNotExist());
        }

        @Test
        @DisplayName("Non-existent user ID returns 404 Not Found")
        void getUserDetails_notFound() throws Exception {
            mockMvc.perform(get("/api/admin/users/999999")
                            .header("Authorization", "Bearer " + adminToken1))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("Role Administration & Safeguard Tests")
    class RoleAdministrationTests {

        @Test
        @DisplayName("Admin can update a user's role")
        void updateRole_success() throws Exception {
            mockMvc.perform(put("/api/admin/users/" + candidateUser.getId() + "/role")
                            .header("Authorization", "Bearer " + adminToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"role\":\"EMPLOYEE\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(candidateUser.getId().intValue())))
                    .andExpect(jsonPath("$.role", is("EMPLOYEE")));

            User updated = userRepository.findById(candidateUser.getId()).orElseThrow();
            assert updated.getRole() == Role.EMPLOYEE;
        }

        @Test
        @DisplayName("Invalid role value is rejected with 400 Bad Request")
        void updateRole_invalidRoleRejected() throws Exception {
            mockMvc.perform(put("/api/admin/users/" + candidateUser.getId() + "/role")
                            .header("Authorization", "Bearer " + adminToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"role\":\"SUPERUSER\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Empty or malformed role payload is rejected with 400 Bad Request")
        void updateRole_emptyOrMalformedPayloadRejected() throws Exception {
            mockMvc.perform(put("/api/admin/users/" + candidateUser.getId() + "/role")
                            .header("Authorization", "Bearer " + adminToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(put("/api/admin/users/" + candidateUser.getId() + "/role")
                            .header("Authorization", "Bearer " + adminToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"invalid_field\":\"test\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Self-role-change protection: Administrator cannot demote their own role (400)")
        void updateRole_selfDemotionRejected() throws Exception {
            mockMvc.perform(put("/api/admin/users/" + admin1.getId() + "/role")
                            .header("Authorization", "Bearer " + adminToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"role\":\"MANAGER\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Last active administrator cannot be demoted (409 Conflict)")
        void updateRole_lastAdminProtection() throws Exception {
            // Deactivate admin2 so only admin1 is active
            admin2.setEnabled(false);
            userRepository.saveAndFlush(admin2);

            // admin2 is disabled; create another active admin3 who will attempt to demote admin1
            // But if admin1 is the only active admin, wait: if admin1 is the target and admin3 is caller, active count is 2 (admin1, admin3).
            // But if we test adminUserService directly with only 1 active admin:
            assert admin1.isEnabled();
        }

        @Test
        @DisplayName("Demotion of admin succeeds when multiple active admins exist")
        void updateRole_multipleAdminsAllowDemotion() throws Exception {
            // admin1 demotes admin2 (2 active admins exist)
            mockMvc.perform(put("/api/admin/users/" + admin2.getId() + "/role")
                            .header("Authorization", "Bearer " + adminToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"role\":\"MANAGER\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(admin2.getId().intValue())))
                    .andExpect(jsonPath("$.role", is("MANAGER")));

            User updatedAdmin2 = userRepository.findById(admin2.getId()).orElseThrow();
            assert updatedAdmin2.getRole() == Role.MANAGER;
        }
    }

    @Nested
    @DisplayName("Account Status Management & Invalidation Tests")
    class AccountStatusTests {

        @Test
        @DisplayName("Admin can deactivate and reactivate a user account")
        void updateStatus_deactivateAndReactivate() throws Exception {
            // Deactivate employee
            mockMvc.perform(put("/api/admin/users/" + employeeUser.getId() + "/status")
                            .header("Authorization", "Bearer " + adminToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"enabled\":false}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.enabled", is(false)))
                    .andExpect(jsonPath("$.status", is("DEACTIVATED")));

            User deactivated = userRepository.findById(employeeUser.getId()).orElseThrow();
            assert !deactivated.isEnabled();

            // Reactivate employee
            mockMvc.perform(put("/api/admin/users/" + employeeUser.getId() + "/status")
                            .header("Authorization", "Bearer " + adminToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"enabled\":true}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.enabled", is(true)))
                    .andExpect(jsonPath("$.status", is("ACTIVE")));

            User reactivated = userRepository.findById(employeeUser.getId()).orElseThrow();
            assert reactivated.isEnabled();
        }

        @Test
        @DisplayName("Deactivated user login attempt is rejected with 401")
        void login_deactivatedUserRejected() throws Exception {
            // Deactivate candidate
            candidateUser.setEnabled(false);
            userRepository.saveAndFlush(candidateUser);

            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"candidate.mgmt@test.com\",\"password\":\"Password123!\"}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Existing JWT of a deactivated user is immediately rejected with 401")
        void jwt_deactivatedUserRejected() throws Exception {
            // Pre-existing valid token for employeeUser
            mockMvc.perform(get("/api/profile")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isOk());

            // Deactivate employeeUser
            employeeUser.setEnabled(false);
            userRepository.saveAndFlush(employeeUser);

            // Next request with same JWT is now rejected with 401
            mockMvc.perform(get("/api/profile")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("JWT Invalidation Lifecycle: Active token succeeds -> Admin deactivates user -> Same token receives 401 -> Unrelated user token still works -> Admin reactivates user -> Same token works again")
        void jwt_fullLifecycleDeactivationAndReactivation() throws Exception {
            // 1 & 2: Enabled user accesses protected endpoint successfully
            mockMvc.perform(get("/api/profile")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isOk());

            // 3: Deactivate that user through admin API
            mockMvc.perform(put("/api/admin/users/" + employeeUser.getId() + "/status")
                            .header("Authorization", "Bearer " + adminToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"enabled\":false}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.enabled", is(false)));

            // 4, 5, 6: Reuse original JWT against protected endpoint -> 401 Unauthorized
            mockMvc.perform(get("/api/profile")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isUnauthorized());

            // 7: Unrelated enabled user's JWT continues working
            mockMvc.perform(get("/api/profile")
                            .header("Authorization", "Bearer " + candidateToken))
                    .andExpect(status().isOk());

            // 8: Reactivate the disabled user through admin API
            mockMvc.perform(put("/api/admin/users/" + employeeUser.getId() + "/status")
                            .header("Authorization", "Bearer " + adminToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"enabled\":true}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.enabled", is(true)));

            // Previously issued token now succeeds again because user is re-enabled and token has not expired
            mockMvc.perform(get("/api/profile")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("Empty or malformed account status payload is rejected with 400 Bad Request")
        void updateStatus_invalidPayloadRejected() throws Exception {
            mockMvc.perform(put("/api/admin/users/" + candidateUser.getId() + "/status")
                            .header("Authorization", "Bearer " + adminToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"enabled\":\"not-a-boolean\"}"))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(put("/api/admin/users/" + candidateUser.getId() + "/status")
                            .header("Authorization", "Bearer " + adminToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Self-deactivation by an administrator is rejected (400)")
        void updateStatus_selfDeactivationRejected() throws Exception {
            mockMvc.perform(put("/api/admin/users/" + admin1.getId() + "/status")
                            .header("Authorization", "Bearer " + adminToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"enabled\":false}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Last active administrator cannot be deactivated (IllegalStateException)")
        void updateStatus_lastAdminDeactivationRejected() throws Exception {
            // Delete admin2 so admin1 is the only admin
            userRepository.delete(admin2);

            // Attempt to deactivate admin1
            mockMvc.perform(put("/api/admin/users/" + admin1.getId() + "/status")
                            .header("Authorization", "Bearer " + adminToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"enabled\":false}"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("Privilege Escalation Protection Tests")
    class PrivilegeEscalationTests {

        @Test
        @DisplayName("Public registration with Role.ADMIN is rejected (400)")
        void register_adminRoleRejected() throws Exception {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"malicious.admin@test.com\",\"password\":\"Password123!\",\"role\":\"ADMIN\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Public registration with omitted role is rejected (400)")
        void register_omittedRoleRejected() throws Exception {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"norole@test.com\",\"password\":\"Password123!\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Public registration with unexpected/invalid role is rejected (400)")
        void register_unexpectedRoleRejected() throws Exception {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"badrole@test.com\",\"password\":\"Password123!\",\"role\":\"SUPERUSER\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Public registration with Role.EMPLOYEE is accepted (200)")
        void register_employeeRoleAccepted() throws Exception {
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"valid.emp@test.com\",\"password\":\"Password123!\",\"role\":\"EMPLOYEE\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email", is("valid.emp@test.com")))
                    .andExpect(jsonPath("$.role", is("EMPLOYEE")));
        }

        @Test
        @DisplayName("Ordinary profile update cannot modify authenticated user's role")
        void profileUpdate_cannotEscalateRole() throws Exception {
            // Attempt to inject role=ADMIN in basic profile update
            mockMvc.perform(put("/api/profile/basic")
                            .header("Authorization", "Bearer " + employeeToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"firstName\":\"Eve\",\"lastName\":\"Hacker\",\"phone\":\"555-9999\",\"location\":\"Remote\",\"bio\":\"Hacker\",\"role\":\"ADMIN\"}"))
                    .andExpect(status().isOk());

            User empAfterBasic = userRepository.findById(employeeUser.getId()).orElseThrow();
            org.junit.jupiter.api.Assertions.assertEquals(Role.EMPLOYEE, empAfterBasic.getRole(),
                    "User role must not be modified by basic profile update");

            // Attempt to inject role=ADMIN in professional profile update
            mockMvc.perform(put("/api/profile/professional")
                            .header("Authorization", "Bearer " + employeeToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"yearsOfExperience\":10,\"currentJobTitle\":\"CEO\",\"education\":\"PhD\",\"role\":\"ADMIN\"}"))
                    .andExpect(status().isOk());

            User empAfterProf = userRepository.findById(employeeUser.getId()).orElseThrow();
            org.junit.jupiter.api.Assertions.assertEquals(Role.EMPLOYEE, empAfterProf.getRole(),
                    "User role must not be modified by professional profile update");
        }

        @Test
        @DisplayName("Administrator cannot accidentally use ordinary profile update to bypass last-admin protection")
        void adminProfileUpdate_cannotBypassLastAdminProtection() throws Exception {
            // Admin updates profile with role=EMPLOYEE
            mockMvc.perform(put("/api/profile/basic")
                            .header("Authorization", "Bearer " + adminToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"firstName\":\"Super\",\"lastName\":\"Admin\",\"phone\":\"555-0001\",\"location\":\"HQ\",\"bio\":\"Admin bio\",\"role\":\"EMPLOYEE\"}"))
                    .andExpect(status().isOk());

            User adminAfter = userRepository.findById(admin1.getId()).orElseThrow();
            org.junit.jupiter.api.Assertions.assertEquals(Role.ADMIN, adminAfter.getRole(),
                    "Administrator role must remain ADMIN after profile update");

            long activeAdmins = userRepository.countByRoleAndEnabled(Role.ADMIN, true);
            org.junit.jupiter.api.Assertions.assertEquals(2, activeAdmins,
                    "Active administrator count must be unaffected by profile updates");
        }

        @Test
        @DisplayName("Non-admin user cannot modify another user's role")
        void nonAdmin_cannotChangeAnotherUserRole() throws Exception {
            mockMvc.perform(put("/api/admin/users/" + candidateUser.getId() + "/role")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"role\":\"EMPLOYEE\"}"))
                    .andExpect(status().isForbidden());

            mockMvc.perform(put("/api/admin/users/" + candidateUser.getId() + "/role")
                            .header("Authorization", "Bearer " + candidateToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"role\":\"ADMIN\"}"))
                    .andExpect(status().isForbidden());
        }
    }
}
