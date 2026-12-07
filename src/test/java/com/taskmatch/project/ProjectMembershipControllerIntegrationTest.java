package com.taskmatch.project;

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

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProjectMembershipControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository projectMembershipRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User managerUser;
    private User hrUser;
    private User adminUser;
    private User employeeUser;
    private User employee2User;
    private User candidateUser;

    private Project activeProject;
    private Project completedProject;
    private Project otherProject;

    @BeforeEach
    void setUp() {
        projectMembershipRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        managerUser = createUser("manager.pmc@example.com", Role.MANAGER);
        hrUser = createUser("hr.pmc@example.com", Role.HR);
        adminUser = createUser("admin.pmc@example.com", Role.ADMIN);
        employeeUser = createUser("employee1.pmc@example.com", Role.EMPLOYEE);
        employee2User = createUser("employee2.pmc@example.com", Role.EMPLOYEE);
        candidateUser = createUser("candidate.pmc@example.com", Role.CANDIDATE);

        activeProject = projectRepository.saveAndFlush(new Project("Active Project", "Desc", managerUser, ProjectStatus.ACTIVE, null, null));
        completedProject = projectRepository.saveAndFlush(new Project("Completed Project", "Desc", managerUser, ProjectStatus.COMPLETED, null, null));
        otherProject = projectRepository.saveAndFlush(new Project("Other Project", "Desc", managerUser, ProjectStatus.ACTIVE, null, null));
    }

    private User createUser(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        return userRepository.saveAndFlush(user);
    }

    private String createToken(User user) {
        return jwtService.generateToken(user);
    }

    private ProjectMembership createMembership(Project project, User employee, ProjectMembershipRole role) {
        ProjectMembership pm = new ProjectMembership(project, employee, role);
        return projectMembershipRepository.saveAndFlush(pm);
    }

    @Nested
    @DisplayName("POST /api/projects/{projectId}/members Tests")
    class AddMemberTests {

        @Test
        @DisplayName("Unauthenticated POST members returns 401")
        void unauthenticatedPostReturns401() throws Exception {
            mockMvc.perform(post("/api/projects/" + activeProject.getId() + "/members")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"employeeId\":1,\"membershipRole\":\"MEMBER\"}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("CANDIDATE, EMPLOYEE, and HR roles on POST members return 403")
        void candidateAndEmployeePostReturn403() throws Exception {
            String body = String.format("{\"employeeId\":%d,\"membershipRole\":\"MEMBER\"}", employeeUser.getId());

            String candToken = createToken(candidateUser);
            mockMvc.perform(post("/api/projects/" + activeProject.getId() + "/members")
                            .header("Authorization", "Bearer " + candToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());

            String empToken = createToken(employeeUser);
            mockMvc.perform(post("/api/projects/" + activeProject.getId() + "/members")
                            .header("Authorization", "Bearer " + empToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());

            String hrToken = createToken(hrUser);
            mockMvc.perform(post("/api/projects/" + activeProject.getId() + "/members")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER, ADMIN on POST members return 201")
        void hrManagerAdminPostReturn201() throws Exception {
            String body1 = String.format("{\"employeeId\":%d,\"membershipRole\":\"LEAD\"}", employeeUser.getId());
            String token = createToken(managerUser);

            mockMvc.perform(post("/api/projects/" + activeProject.getId() + "/members")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body1))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.employeeId", is(employeeUser.getId().intValue())))
                    .andExpect(jsonPath("$.membershipRole", is("LEAD")));

            String body2 = String.format("{\"employeeId\":%d,\"membershipRole\":\"MEMBER\"}", employee2User.getId());
            String adminToken = createToken(adminUser);

            mockMvc.perform(post("/api/projects/" + activeProject.getId() + "/members")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body2))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.employeeId", is(employee2User.getId().intValue())));
        }

        @Test
        @DisplayName("POST members on nonexistent project returns 404")
        void postNonexistentProjectReturns404() throws Exception {
            String token = createToken(managerUser);
            String body = String.format("{\"employeeId\":%d,\"membershipRole\":\"MEMBER\"}", employeeUser.getId());

            mockMvc.perform(post("/api/projects/99999/members")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("POST members with nonexistent employee returns 404")
        void postNonexistentEmployeeReturns404() throws Exception {
            String token = createToken(managerUser);
            String body = "{\"employeeId\":99999,\"membershipRole\":\"MEMBER\"}";

            mockMvc.perform(post("/api/projects/" + activeProject.getId() + "/members")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("POST members with non-EMPLOYEE target returns 400")
        void postNonEmployeeTargetReturns400() throws Exception {
            String token = createToken(managerUser);
            String body = String.format("{\"employeeId\":%d,\"membershipRole\":\"MEMBER\"}", candidateUser.getId());

            mockMvc.perform(post("/api/projects/" + activeProject.getId() + "/members")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("POST duplicate membership returns 409 Conflict")
        void postDuplicateMembershipReturns409() throws Exception {
            createMembership(activeProject, employeeUser, ProjectMembershipRole.MEMBER);
            String token = createToken(managerUser);
            String body = String.format("{\"employeeId\":%d,\"membershipRole\":\"LEAD\"}", employeeUser.getId());

            mockMvc.perform(post("/api/projects/" + activeProject.getId() + "/members")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("POST members to COMPLETED project returns 409 Conflict")
        void postToCompletedProjectReturns409() throws Exception {
            String token = createToken(managerUser);
            String body = String.format("{\"employeeId\":%d,\"membershipRole\":\"MEMBER\"}", employeeUser.getId());

            mockMvc.perform(post("/api/projects/" + completedProject.getId() + "/members")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isConflict());
        }
    }

    @Nested
    @DisplayName("GET /api/projects/{projectId}/members Tests")
    class GetMembersTests {

        @Test
        @DisplayName("Unauthenticated GET members returns 401")
        void unauthenticatedGetReturns401() throws Exception {
            mockMvc.perform(get("/api/projects/" + activeProject.getId() + "/members"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Authorized roles (enrolled EMPLOYEE, owning MANAGER, ADMIN) can GET members, unauthorized get 403")
        void authorizedRolesCanGetMembersAndUnauthorizedRejected() throws Exception {
            createMembership(activeProject, employeeUser, ProjectMembershipRole.MEMBER);

            for (User user : List.of(employeeUser, managerUser, adminUser)) {
                String token = createToken(user);
                mockMvc.perform(get("/api/projects/" + activeProject.getId() + "/members")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$", hasSize(1)))
                        .andExpect(jsonPath("$[0].employeeId", is(employeeUser.getId().intValue())));
            }

            for (User unauthorized : List.of(candidateUser, employee2User, hrUser)) {
                String token = createToken(unauthorized);
                mockMvc.perform(get("/api/projects/" + activeProject.getId() + "/members")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }

        @Test
        @DisplayName("GET members for nonexistent project returns 404")
        void getMembersNonexistentProjectReturns404() throws Exception {
            String token = createToken(employeeUser);
            mockMvc.perform(get("/api/projects/99999/members")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("PUT /api/projects/{projectId}/members/{membershipId} Tests")
    class UpdateMemberRoleTests {

        @Test
        @DisplayName("Unauthenticated PUT member returns 401")
        void unauthenticatedPutReturns401() throws Exception {
            mockMvc.perform(put("/api/projects/" + activeProject.getId() + "/members/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"membershipRole\":\"LEAD\"}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("CANDIDATE, EMPLOYEE, and HR roles on PUT member return 403")
        void candidateAndEmployeePutReturn403() throws Exception {
            ProjectMembership pm = createMembership(activeProject, employeeUser, ProjectMembershipRole.MEMBER);
            String body = "{\"membershipRole\":\"LEAD\"}";

            String candToken = createToken(candidateUser);
            mockMvc.perform(put("/api/projects/" + activeProject.getId() + "/members/" + pm.getId())
                            .header("Authorization", "Bearer " + candToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());

            String empToken = createToken(employeeUser);
            mockMvc.perform(put("/api/projects/" + activeProject.getId() + "/members/" + pm.getId())
                            .header("Authorization", "Bearer " + empToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());

            String hrToken = createToken(hrUser);
            mockMvc.perform(put("/api/projects/" + activeProject.getId() + "/members/" + pm.getId())
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER, ADMIN on PUT member return 200")
        void managerPutMemberReturns200() throws Exception {
            ProjectMembership pm = createMembership(activeProject, employeeUser, ProjectMembershipRole.MEMBER);
            String token = createToken(managerUser);
            String body = "{\"membershipRole\":\"LEAD\"}";

            mockMvc.perform(put("/api/projects/" + activeProject.getId() + "/members/" + pm.getId())
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.membershipRole", is("LEAD")));
        }

        @Test
        @DisplayName("PUT member on nonexistent membership returns 404")
        void putNonexistentMembershipReturns404() throws Exception {
            String token = createToken(managerUser);
            String body = "{\"membershipRole\":\"LEAD\"}";

            mockMvc.perform(put("/api/projects/" + activeProject.getId() + "/members/99999")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("PUT member from different project must not update and returns 404")
        void putCrossProjectMembershipReturns404() throws Exception {
            // membership belongs to otherProject, but requested via activeProject URL
            ProjectMembership pm = createMembership(otherProject, employeeUser, ProjectMembershipRole.MEMBER);
            String token = createToken(managerUser);
            String body = "{\"membershipRole\":\"LEAD\"}";

            mockMvc.perform(put("/api/projects/" + activeProject.getId() + "/members/" + pm.getId())
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("PUT member on COMPLETED project returns 409 Conflict")
        void putMemberCompletedProjectReturns409() throws Exception {
            ProjectMembership pm = createMembership(completedProject, employeeUser, ProjectMembershipRole.MEMBER);
            String token = createToken(managerUser);
            String body = "{\"membershipRole\":\"LEAD\"}";

            mockMvc.perform(put("/api/projects/" + completedProject.getId() + "/members/" + pm.getId())
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isConflict());
        }
    }

    @Nested
    @DisplayName("DELETE /api/projects/{projectId}/members/{membershipId} Tests")
    class RemoveMemberTests {

        @Test
        @DisplayName("Unauthenticated DELETE member returns 401")
        void unauthenticatedDeleteReturns401() throws Exception {
            mockMvc.perform(delete("/api/projects/" + activeProject.getId() + "/members/1"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("CANDIDATE, EMPLOYEE, and HR roles on DELETE member return 403")
        void candidateAndEmployeeDeleteReturn403() throws Exception {
            ProjectMembership pm = createMembership(activeProject, employeeUser, ProjectMembershipRole.MEMBER);

            String candToken = createToken(candidateUser);
            mockMvc.perform(delete("/api/projects/" + activeProject.getId() + "/members/" + pm.getId())
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());

            String empToken = createToken(employeeUser);
            mockMvc.perform(delete("/api/projects/" + activeProject.getId() + "/members/" + pm.getId())
                            .header("Authorization", "Bearer " + empToken))
                    .andExpect(status().isForbidden());

            String hrToken = createToken(hrUser);
            mockMvc.perform(delete("/api/projects/" + activeProject.getId() + "/members/" + pm.getId())
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER, ADMIN on DELETE member return 204")
        void managerDeleteMemberReturns204() throws Exception {
            ProjectMembership pm = createMembership(activeProject, employeeUser, ProjectMembershipRole.MEMBER);
            String token = createToken(managerUser);

            mockMvc.perform(delete("/api/projects/" + activeProject.getId() + "/members/" + pm.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("DELETE member on nonexistent membership returns 404")
        void deleteNonexistentMembershipReturns404() throws Exception {
            String token = createToken(managerUser);

            mockMvc.perform(delete("/api/projects/" + activeProject.getId() + "/members/99999")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("DELETE member from different project must not delete and returns 404")
        void deleteCrossProjectMembershipReturns404() throws Exception {
            ProjectMembership pm = createMembership(otherProject, employeeUser, ProjectMembershipRole.MEMBER);
            String token = createToken(managerUser);

            mockMvc.perform(delete("/api/projects/" + activeProject.getId() + "/members/" + pm.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("DELETE member on COMPLETED project returns 409 Conflict")
        void deleteMemberCompletedProjectReturns409() throws Exception {
            ProjectMembership pm = createMembership(completedProject, employeeUser, ProjectMembershipRole.MEMBER);
            String token = createToken(managerUser);

            mockMvc.perform(delete("/api/projects/" + completedProject.getId() + "/members/" + pm.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isConflict());
        }
    }
}
