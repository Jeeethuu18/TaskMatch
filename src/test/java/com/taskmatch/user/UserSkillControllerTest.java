package com.taskmatch.user;

import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UserSkillControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        userProfileRepository.deleteAll();
        userSkillRepository.deleteAll();
        userRepository.deleteAll();
        skillRepository.deleteAll();
    }

    private String createTestUserAndToken(String email) {
        User user = new User(email, passwordEncoder.encode("SecurePass123!"), Role.EMPLOYEE);
        User saved = userRepository.saveAndFlush(user);
        return jwtService.generateToken(saved);
    }

    private Skill createTestSkill(String name) {
        Skill skill = new Skill(name);
        return skillRepository.saveAndFlush(skill);
    }

    @Test
    @DisplayName("GET /api/profile/skills without token should return 401 Unauthorized")
    void listSkillsUnauthenticatedReturns401() throws Exception {
        mockMvc.perform(get("/api/profile/skills"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /api/profile/skills should add skill to authenticated user's profile with 201 Created")
    void addSkillSucceeds() throws Exception {
        String token = createTestUserAndToken("addskill@example.com");
        Skill skill = createTestSkill("Java");

        String requestBody = """
                {
                    "skillId": %d,
                    "proficiency": 4
                }
                """.formatted(skill.getId());

        mockMvc.perform(post("/api/profile/skills")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.skillId").value(skill.getId()))
                .andExpect(jsonPath("$.skillName").value("Java"))
                .andExpect(jsonPath("$.proficiency").value(4));
    }

    @Test
    @DisplayName("POST /api/profile/skills with duplicate skill should return 409 Conflict")
    void addDuplicateSkillReturns409() throws Exception {
        String token = createTestUserAndToken("duplicateskill@example.com");
        Skill skill = createTestSkill("Python");

        String requestBody = """
                {
                    "skillId": %d,
                    "proficiency": 3
                }
                """.formatted(skill.getId());

        mockMvc.perform(post("/api/profile/skills")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/profile/skills")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("User already has skill with ID: " + skill.getId()));
    }

    @Test
    @DisplayName("POST /api/profile/skills with invalid proficiency should return 400 Bad Request")
    void addSkillInvalidProficiencyReturns400() throws Exception {
        String token = createTestUserAndToken("invalidprof@example.com");
        Skill skill = createTestSkill("Go");

        String requestBody = """
                {
                    "skillId": %d,
                    "proficiency": 6
                }
                """.formatted(skill.getId());

        mockMvc.perform(post("/api/profile/skills")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/profile/skills with nonexistent skill ID should return 404 Not Found")
    void addSkillNonexistentSkillReturns404() throws Exception {
        String token = createTestUserAndToken("noskill@example.com");

        String requestBody = """
                {
                    "skillId": 99999,
                    "proficiency": 3
                }
                """;

        mockMvc.perform(post("/api/profile/skills")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Skill not found with ID: 99999"));
    }

    @Test
    @DisplayName("GET /api/profile/skills should list all skills belonging to the authenticated user")
    void listSkillsBelongingToAuthenticatedUser() throws Exception {
        String token1 = createTestUserAndToken("user1.skills@example.com");
        String token2 = createTestUserAndToken("user2.skills@example.com");
        Skill java = createTestSkill("Java");
        Skill spring = createTestSkill("Spring Boot");

        // User 1 adds Java and Spring Boot
        mockMvc.perform(post("/api/profile/skills")
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillId\": %d, \"proficiency\": 5}".formatted(java.getId())))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/profile/skills")
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillId\": %d, \"proficiency\": 4}".formatted(spring.getId())))
                .andExpect(status().isCreated());

        // User 1 gets 2 skills
        mockMvc.perform(get("/api/profile/skills")
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // User 2 has 0 skills
        mockMvc.perform(get("/api/profile/skills")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @DisplayName("GET /api/profile/skills/{skillId} should retrieve specific user skill")
    void getUserSkillSpecific() throws Exception {
        String token = createTestUserAndToken("getoneskill@example.com");
        Skill skill = createTestSkill("PostgreSQL");

        mockMvc.perform(post("/api/profile/skills")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillId\": %d, \"proficiency\": 4}".formatted(skill.getId())))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/profile/skills/" + skill.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skillId").value(skill.getId()))
                .andExpect(jsonPath("$.skillName").value("PostgreSQL"))
                .andExpect(jsonPath("$.proficiency").value(4));
    }

    @Test
    @DisplayName("GET /api/profile/skills/{skillId} for unassociated skill should return 404 Not Found")
    void getUserSkillMissingReturns404() throws Exception {
        String token = createTestUserAndToken("missingskill@example.com");
        Skill skill = createTestSkill("Redis");

        mockMvc.perform(get("/api/profile/skills/" + skill.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("PUT /api/profile/skills/{skillId} should update proficiency for authenticated user")
    void updateSkillProficiencySucceeds() throws Exception {
        String token = createTestUserAndToken("updateskill@example.com");
        Skill skill = createTestSkill("Kubernetes");

        mockMvc.perform(post("/api/profile/skills")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillId\": %d, \"proficiency\": 2}".formatted(skill.getId())))
                .andExpect(status().isCreated());

        String updateBody = """
                {
                    "proficiency": 5
                }
                """;

        mockMvc.perform(put("/api/profile/skills/" + skill.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skillId").value(skill.getId()))
                .andExpect(jsonPath("$.proficiency").value(5));
    }

    @Test
    @DisplayName("DELETE /api/profile/skills/{skillId} should remove skill and return 204 No Content")
    void deleteSkillSucceeds() throws Exception {
        String token = createTestUserAndToken("deleteskill@example.com");
        Skill skill = createTestSkill("AWS");

        mockMvc.perform(post("/api/profile/skills")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillId\": %d, \"proficiency\": 3}".formatted(skill.getId())))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/profile/skills/" + skill.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Subsequent GET should return 404
        mockMvc.perform(get("/api/profile/skills/" + skill.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE /api/profile/skills/{skillId} on another user's skill should return 404 and not delete it")
    void cannotDeleteAnotherUsersSkill() throws Exception {
        String token1 = createTestUserAndToken("victim@example.com");
        String token2 = createTestUserAndToken("attacker@example.com");
        Skill skill = createTestSkill("Terraform");

        // User 1 adds skill
        mockMvc.perform(post("/api/profile/skills")
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillId\": %d, \"proficiency\": 4}".formatted(skill.getId())))
                .andExpect(status().isCreated());

        // User 2 attempts to delete that skill -> 404 because user 2 doesn't have it
        mockMvc.perform(delete("/api/profile/skills/" + skill.getId())
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());

        // User 1 still has the skill
        mockMvc.perform(get("/api/profile/skills/" + skill.getId())
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skillName").value("Terraform"));
    }
}
