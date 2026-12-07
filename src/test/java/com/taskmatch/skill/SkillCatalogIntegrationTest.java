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

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SkillCatalogIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private SkillCatalogInitializer initializer;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private String userToken;

    @BeforeEach
    void setUp() {
        User user = new User("catalog_user_" + System.currentTimeMillis() + "@taskmatch.com",
                passwordEncoder.encode("Password123!"), Role.EMPLOYEE);
        User savedUser = userRepository.saveAndFlush(user);
        userToken = jwtService.generateToken(savedUser);
    }

    @Test
    @DisplayName("Catalog initialization persists canonical skills with database-generated IDs")
    void shouldPersistCanonicalSkillsWithDatabaseGeneratedIds() {
        initializer.initializeCatalog();

        Optional<Skill> javaSkill = skillRepository.findByNameIgnoreCase("Java");
        assertThat(javaSkill).isPresent();
        assertThat(javaSkill.get().getId()).isNotNull().isPositive();
        assertThat(javaSkill.get().getCreatedAt()).isNotNull();

        Optional<Skill> springBootSkill = skillRepository.findByNameIgnoreCase("Spring Boot");
        assertThat(springBootSkill).isPresent();
        assertThat(springBootSkill.get().getId()).isNotNull().isPositive();

        Optional<Skill> postgresSkill = skillRepository.findByNameIgnoreCase("PostgreSQL");
        assertThat(postgresSkill).isPresent();
        assertThat(postgresSkill.get().getId()).isNotNull().isPositive();

        Optional<Skill> reactSkill = skillRepository.findByNameIgnoreCase("React");
        assertThat(reactSkill).isPresent();
        assertThat(reactSkill.get().getId()).isNotNull().isPositive();

        assertThat(skillRepository.count()).isGreaterThanOrEqualTo(65);
    }

    @Test
    @DisplayName("GET /api/skills retrieves populated catalog including database IDs")
    void shouldRetrievePopulatedSkillsViaRestEndpoint() throws Exception {
        initializer.initializeCatalog();

        mockMvc.perform(get("/api/skills")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItem("Java")))
                .andExpect(jsonPath("$[*].name", hasItem("Spring Boot")))
                .andExpect(jsonPath("$[*].name", hasItem("PostgreSQL")))
                .andExpect(jsonPath("$[*].name", hasItem("React")))
                .andExpect(jsonPath("$[*].name", hasItem("Docker")))
                .andExpect(jsonPath("$[*].name", hasItem("Machine Learning")));
    }

    @Test
    @DisplayName("Database-level idempotency: subsequent run produces zero new records and preserves IDs")
    void shouldBeIdempotentAgainstDatabase() {
        initializer.initializeCatalog();
        Long initialCount = skillRepository.count();

        Optional<Skill> javaBefore = skillRepository.findByNameIgnoreCase("Java");
        assertThat(javaBefore).isPresent();
        Long javaIdBefore = javaBefore.get().getId();

        // Second run
        SkillCatalogInitializer.InitializationResult secondResult = initializer.initializeCatalog();
        assertThat(secondResult.created()).isZero();
        assertThat(skillRepository.count()).isEqualTo(initialCount);

        Optional<Skill> javaAfter = skillRepository.findByNameIgnoreCase("Java");
        assertThat(javaAfter).isPresent();
        assertThat(javaAfter.get().getId()).isEqualTo(javaIdBefore);
    }

    @Test
    @DisplayName("Preserves existing pre-populated skills and custom records")
    void shouldPreserveExistingCustomSkillsInDatabase() {
        Skill customSkill = skillRepository.findByNameIgnoreCase("CustomUniqueSkill")
                .orElseGet(() -> skillRepository.saveAndFlush(new Skill("CustomUniqueSkill")));
        Long customSkillId = customSkill.getId();

        initializer.initializeCatalog();

        Optional<Skill> customAfter = skillRepository.findById(customSkillId);
        assertThat(customAfter).isPresent();
        assertThat(customAfter.get().getName()).isEqualTo("CustomUniqueSkill");
        assertThat(customAfter.get().getId()).isEqualTo(customSkillId);
    }
}
