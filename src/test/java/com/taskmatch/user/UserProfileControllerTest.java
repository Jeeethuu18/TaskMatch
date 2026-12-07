package com.taskmatch.user;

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
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UserProfileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        userProfileRepository.deleteAll();
        userSkillRepository.deleteAll();
        userRepository.deleteAll();
    }

    private String createTestUserAndToken(String email) {
        User user = new User(email, passwordEncoder.encode("SecurePassword123!"), Role.CANDIDATE);
        User saved = userRepository.saveAndFlush(user);
        return jwtService.generateToken(saved);
    }

    @Test
    @DisplayName("GET /api/profile without token should return 401 Unauthorized")
    void getProfileUnauthenticatedReturns401() throws Exception {
        mockMvc.perform(get("/api/profile"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/profile for nonexistent profile should return 404 Not Found")
    void getProfileNotFoundReturns404() throws Exception {
        String token = createTestUserAndToken("noprofile@example.com");

        mockMvc.perform(get("/api/profile")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Profile not found for user ID: " + userRepository.findByEmail("noprofile@example.com").get().getId()));
    }

    @Test
    @DisplayName("POST /api/profile should create a new profile and return 201 Created without credentials")
    void createProfileSucceeds() throws Exception {
        String token = createTestUserAndToken("createprofile@example.com");

        mockMvc.perform(post("/api/profile")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.userId").isNumber())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    @DisplayName("POST /api/profile when profile already exists should return 409 Conflict")
    void createProfileDuplicateReturns409() throws Exception {
        String token = createTestUserAndToken("duplicateprofile@example.com");

        mockMvc.perform(post("/api/profile")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/profile")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("User already has a profile with user ID: " + userRepository.findByEmail("duplicateprofile@example.com").get().getId()));
    }

    @Test
    @DisplayName("GET /api/profile should return own profile based on SecurityContext")
    void getProfileReturnsOwnProfile() throws Exception {
        String token1 = createTestUserAndToken("user1@example.com");
        String token2 = createTestUserAndToken("user2@example.com");

        // Create profile for user 1
        mockMvc.perform(post("/api/profile")
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isCreated());

        // User 1 gets own profile
        mockMvc.perform(get("/api/profile")
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(userRepository.findByEmail("user1@example.com").get().getId()))
                .andExpect(jsonPath("$.password").doesNotExist());

        // User 2 does not have profile yet -> 404
        mockMvc.perform(get("/api/profile")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("PUT /api/profile/basic should update basic profile info")
    void updateBasicProfileInfoSucceeds() throws Exception {
        String token = createTestUserAndToken("updatebasic@example.com");

        mockMvc.perform(post("/api/profile")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());

        String updateBody = """
                {
                    "firstName": "John",
                    "lastName": "Doe",
                    "phone": "+1-555-1234",
                    "location": "San Francisco, CA",
                    "bio": "Experienced engineer"
                }
                """;

        mockMvc.perform(put("/api/profile/basic")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("John"))
                .andExpect(jsonPath("$.lastName").value("Doe"))
                .andExpect(jsonPath("$.phone").value("+1-555-1234"))
                .andExpect(jsonPath("$.location").value("San Francisco, CA"))
                .andExpect(jsonPath("$.bio").value("Experienced engineer"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    @DisplayName("PUT /api/profile/professional should update professional info")
    void updateProfessionalProfileInfoSucceeds() throws Exception {
        String token = createTestUserAndToken("updatepro@example.com");

        mockMvc.perform(post("/api/profile")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());

        String updateBody = """
                {
                    "yearsOfExperience": 5,
                    "currentJobTitle": "Lead Backend Developer",
                    "education": "BS in Computer Science"
                }
                """;

        mockMvc.perform(put("/api/profile/professional")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.yearsOfExperience").value(5))
                .andExpect(jsonPath("$.currentJobTitle").value("Lead Backend Developer"))
                .andExpect(jsonPath("$.education").value("BS in Computer Science"));
    }

    @Test
    @DisplayName("PUT /api/profile/professional with negative years of experience should return 400 Bad Request")
    void updateProfessionalInfoNegativeExperienceReturns400() throws Exception {
        String token = createTestUserAndToken("negativeexp@example.com");

        mockMvc.perform(post("/api/profile")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());

        String invalidBody = """
                {
                    "yearsOfExperience": -1,
                    "currentJobTitle": "Developer",
                    "education": "University"
                }
                """;

        mockMvc.perform(put("/api/profile/professional")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("PUT /api/profile/basic with field length violation should return 400 Bad Request")
    void updateBasicInfoOverLengthReturns400() throws Exception {
        String token = createTestUserAndToken("overlength@example.com");

        mockMvc.perform(post("/api/profile")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());

        String invalidBody = """
                {
                    "firstName": "%s",
                    "lastName": "Doe"
                }
                """.formatted("A".repeat(51));

        mockMvc.perform(put("/api/profile/basic")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest());
    }
}
