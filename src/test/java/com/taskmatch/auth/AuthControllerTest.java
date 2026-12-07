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
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthControllerTest {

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

    @Test
    @DisplayName("Should successfully register a new user and return response without password")
    void shouldRegisterUserSuccessfully() throws Exception {
        String requestBody = """
                {
                    "email": "candidate.test@example.com",
                    "password": "RawSecretPassword123!",
                    "role": "CANDIDATE"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value("candidate.test@example.com"))
                .andExpect(jsonPath("$.role").value("CANDIDATE"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        Optional<User> savedUser = userRepository.findByEmail("candidate.test@example.com");
        assertThat(savedUser).isPresent();
        assertThat(savedUser.get().getEmail()).isEqualTo("candidate.test@example.com");
        assertThat(savedUser.get().getRole()).isEqualTo(Role.CANDIDATE);

        // Verify password is stored as BCrypt hash, never plaintext
        String storedPassword = savedUser.get().getPassword();
        assertThat(storedPassword).isNotEqualTo("RawSecretPassword123!");
        assertThat(storedPassword).startsWith("$2a$");
        assertThat(passwordEncoder.matches("RawSecretPassword123!", storedPassword)).isTrue();
    }

    @Test
    @DisplayName("Should reject registration when email already exists")
    void shouldRejectDuplicateEmail() throws Exception {
        String initialUser = """
                {
                    "email": "duplicate@example.com",
                    "password": "Password123!",
                    "role": "EMPLOYEE"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initialUser))
                .andExpect(status().isOk());

        String duplicateRequest = """
                {
                    "email": "duplicate@example.com",
                    "password": "DifferentPassword456!",
                    "role": "MANAGER"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicateRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Email is already registered: duplicate@example.com"));
    }

    @Test
    @DisplayName("Should reject registration when email is blank")
    void shouldRejectBlankEmail() throws Exception {
        String invalidRequest = """
                {
                    "email": "",
                    "password": "ValidPassword123!",
                    "role": "CANDIDATE"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should reject registration when email is invalid format")
    void shouldRejectInvalidEmailFormat() throws Exception {
        String invalidRequest = """
                {
                    "email": "not-a-valid-email",
                    "password": "ValidPassword123!",
                    "role": "CANDIDATE"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should reject registration when password is blank")
    void shouldRejectBlankPassword() throws Exception {
        String invalidRequest = """
                {
                    "email": "valid.user@example.com",
                    "password": "",
                    "role": "HR"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should reject registration when role is null or missing")
    void shouldRejectNullRole() throws Exception {
        String invalidRequest = """
                {
                    "email": "valid.user@example.com",
                    "password": "ValidPassword123!",
                    "role": null
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should successfully login with valid credentials, return LoginResponse with JWT, and verify claims")
    void shouldLoginSuccessfully() throws Exception {
        User user = new User("login.success@example.com", passwordEncoder.encode("MySecretPass123!"), Role.CANDIDATE);
        userRepository.save(user);

        String loginBody = """
                {
                    "email": "login.success@example.com",
                    "password": "MySecretPass123!"
                }
                """;

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value("login.success@example.com"))
                .andExpect(jsonPath("$.role").value("CANDIDATE"))
                .andExpect(jsonPath("$.message").value("Login successful"))
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        String responseContent = result.getResponse().getContentAsString();
        // Extract token from JSON response
        String token = responseContent.split("\"token\":\"")[1].split("\"")[0];
        assertThat(token).isNotBlank();
        assertThat(jwtService.extractEmail(token)).isEqualTo("login.success@example.com");
        assertThat(jwtService.extractRole(token)).isEqualTo("CANDIDATE");
        assertThat(jwtService.extractExpiration(token)).isAfter(new java.util.Date());
    }

    @Test
    @DisplayName("Should reject login with wrong password and return 401 with generic message and no token")
    void shouldRejectLoginWithWrongPassword() throws Exception {
        User user = new User("wrong.pass@example.com", passwordEncoder.encode("CorrectPassword123!"), Role.EMPLOYEE);
        userRepository.save(user);

        String loginBody = """
                {
                    "email": "wrong.pass@example.com",
                    "password": "WrongPassword123!"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"))
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    @DisplayName("Should reject login with unknown email and return 401 with identical generic message and no token")
    void shouldRejectLoginWithUnknownEmail() throws Exception {
        String loginBody = """
                {
                    "email": "unknown.user@example.com",
                    "password": "AnyPassword123!"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    @DisplayName("Should reject login when email is blank with 400")
    void shouldRejectLoginWhenEmailIsBlank() throws Exception {
        String loginBody = """
                {
                    "email": "",
                    "password": "Password123!"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should reject login when email format is invalid with 400")
    void shouldRejectLoginWhenEmailFormatIsInvalid() throws Exception {
        String loginBody = """
                {
                    "email": "invalid-email-format",
                    "password": "Password123!"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should reject login when password is blank with 400")
    void shouldRejectLoginWhenPasswordIsBlank() throws Exception {
        String loginBody = """
                {
                    "email": "valid@example.com",
                    "password": ""
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should reject GET /api/auth/me without authorization header with 401")
    void shouldRejectAccessToMeWithoutToken() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should allow GET /api/auth/me with valid JWT and return user identity")
    void shouldAllowAccessToMeWithValidJwt() throws Exception {
        User user = new User("me.user@example.com", passwordEncoder.encode("SecretPassword123!"), Role.MANAGER);
        User saved = userRepository.save(user);

        String token = jwtService.generateToken(saved);

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("me.user@example.com"))
                .andExpect(jsonPath("$.role").value("MANAGER"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    @DisplayName("Should reject GET /api/auth/me with malformed/invalid JWT with 401")
    void shouldRejectAccessToMeWithInvalidToken() throws Exception {
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer invalid.malformed.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should reject GET /api/auth/me with expired JWT with 401")
    void shouldRejectAccessToMeWithExpiredToken() throws Exception {
        String expiredToken = jwtService.buildToken(Map.of("role", "CANDIDATE"), "expired@example.com", -10000L);

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should reject GET /api/auth/me when Bearer prefix is missing with 401")
    void shouldRejectAccessToMeWithoutBearerPrefix() throws Exception {
        User user = new User("nobearer@example.com", passwordEncoder.encode("Password123!"), Role.EMPLOYEE);
        User saved = userRepository.save(user);
        String token = jwtService.generateToken(saved);

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", token))
                .andExpect(status().isUnauthorized());
    }
}
