package com.taskmatch.auth;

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
import org.springframework.context.ApplicationContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("prod")
@Transactional
class AuthTestControllerProdDisabledIntegrationTest {

    @Autowired
    private ApplicationContext applicationContext;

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

    private String tokenFor(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("SecurePassword123!"), role);
        return jwtService.generateToken(userRepository.save(user));
    }

    @Test
    @DisplayName("AuthTestController bean is excluded when prod profile is active")
    void authTestControllerBeanNotLoadedInProd() {
        assertThat(applicationContext.getBeansOfType(AuthTestController.class)).isEmpty();
    }

    @Test
    @DisplayName("/api/test/* returns 401 unauthenticated and 404 even for matching role in prod")
    void testEndpointsUnavailableInProd() throws Exception {
        mockMvc.perform(get("/api/test/candidate"))
                .andExpect(status().isUnauthorized());

        String candidateToken = tokenFor("cand-prod-check@test.com", Role.CANDIDATE);
        mockMvc.perform(get("/api/test/candidate")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isNotFound());

        String adminToken = tokenFor("admin-prod-check@test.com", Role.ADMIN);
        mockMvc.perform(get("/api/test/admin")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }
}
