package com.taskmatch.skill;

import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SkillControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private String userToken;
    private Skill savedSkill1;
    private Skill savedSkill2;

    @BeforeEach
    void setUp() {
        skillRepository.deleteAll();

        User user = new User("skill_user_" + System.currentTimeMillis() + "@taskmatch.com", passwordEncoder.encode("Password123!"), Role.CANDIDATE);
        User savedUser = userRepository.saveAndFlush(user);
        userToken = jwtService.generateToken(savedUser);

        savedSkill1 = skillRepository.saveAndFlush(new Skill("Java"));
        savedSkill2 = skillRepository.saveAndFlush(new Skill("Spring Boot"));
    }

    @Test
    @DisplayName("GET /api/skills without token should return 401 Unauthorized")
    void getAllSkillsUnauthenticatedReturns401() throws Exception {
        mockMvc.perform(get("/api/skills"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/skills with token should return 200 OK and list of available skills")
    void getAllSkillsAuthenticatedReturns200() throws Exception {
        mockMvc.perform(get("/api/skills")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name", is("Java")))
                .andExpect(jsonPath("$[1].name", is("Spring Boot")));
    }

    @Test
    @DisplayName("GET /api/skills/{id} should return 200 OK with skill details")
    void getSkillByIdSuccess() throws Exception {
        mockMvc.perform(get("/api/skills/" + savedSkill1.getId())
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(savedSkill1.getId().intValue())))
                .andExpect(jsonPath("$.name", is("Java")));
    }

    @Test
    @DisplayName("GET /api/skills/{id} for non-existent ID should return 404 Not Found")
    void getSkillByIdNotFound() throws Exception {
        mockMvc.perform(get("/api/skills/999999")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isNotFound());
    }
}
