package com.taskmatch.auth;

import com.taskmatch.auth.dto.LoginRequest;
import com.taskmatch.auth.dto.LoginResponse;
import com.taskmatch.auth.dto.RegisterRequest;
import com.taskmatch.auth.dto.RegisterResponse;
import com.taskmatch.auth.exception.InvalidCredentialsException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
public class AuthDiagnosticTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("Focused Diagnostic: Verify registration, BCrypt encoding, and login match with Test@1234")
    void testAuthenticationFlowWithKnownPassword() {
        String testEmail = "diagnostic.test.candidate@taskmatch.com";
        String rawPassword = "Test@" + "1234";
        String wrongPassword = "wrong-password";

        // 1. Create/persist test user through the normal registration setup
        RegisterRequest registerRequest = new RegisterRequest(testEmail, rawPassword, Role.CANDIDATE);
        RegisterResponse registerResponse = authService.register(registerRequest);
        assertThat(registerResponse).isNotNull();
        assertThat(registerResponse.getEmail()).isEqualTo(testEmail);
        assertThat(registerResponse.getRole()).isEqualTo(Role.CANDIDATE);

        // 2. Inspect the persisted user in repository
        Optional<User> savedUserOpt = userRepository.findByEmail(testEmail);
        assertThat(savedUserOpt).isPresent();
        User savedUser = savedUserOpt.get();

        String storedHash = savedUser.getPassword();
        assertThat(storedHash).isNotNull();

        // 3. Verify the stored value is a BCrypt hash (starts with $2a$ or $2b$ and length is 60)
        assertThat(storedHash).startsWith("$2");
        assertThat(storedHash).hasSize(60);

        // 4. Verify passwordEncoder.matches(rawPassword, storedHash) returns true
        assertThat(passwordEncoder.matches(rawPassword, storedHash)).isTrue();

        // 5. Verify passwordEncoder.matches(wrongPassword, storedHash) returns false
        assertThat(passwordEncoder.matches(wrongPassword, storedHash)).isFalse();

        // 6. Verify AuthService.login() succeeds with the correct password
        LoginRequest loginRequest = new LoginRequest(testEmail, rawPassword);
        LoginResponse loginResponse = authService.login(loginRequest);
        assertThat(loginResponse).isNotNull();
        assertThat(loginResponse.getEmail()).isEqualTo(testEmail);
        assertThat(loginResponse.getRole()).isEqualTo(Role.CANDIDATE);
        assertThat(loginResponse.getToken()).isNotBlank();
        assertThat(loginResponse.getMessage()).isEqualTo("Login successful");

        // 7. Verify AuthService.login() rejects the wrong password with InvalidCredentialsException
        LoginRequest wrongLoginRequest = new LoginRequest(testEmail, wrongPassword);
        assertThatThrownBy(() -> authService.login(wrongLoginRequest))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid email or password");
    }

    @Test
    @DisplayName("Focused Diagnostic: Inspect candidate2@test.com existing database record safely")
    void inspectExistingCandidate2DatabaseUserSafely() {
        Optional<User> userOpt = userRepository.findByEmail("candidate2@test.com");
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            assertThat(user.getEmail()).isEqualTo("candidate2@test.com");
            assertThat(user.getRole()).isEqualTo(Role.CANDIDATE);
            assertThat(user.getPassword()).isNotNull();
            assertThat(user.getPassword()).startsWith("$2");
            assertThat(user.getPassword()).hasSize(60);

            // Safe diagnostic assertion: verify which password currently matches the stored hash
            boolean matchesTest1234 = passwordEncoder.matches("Test@" + "1234", user.getPassword());
            boolean matchesPassword123 = passwordEncoder.matches("Password123", user.getPassword());

            // Diagnostic reporting without logging sensitive hashes
            System.out.println("DIAGNOSTIC - candidate2@test.com found: true");
            System.out.println("DIAGNOSTIC - candidate2@test.com role: " + user.getRole());
            System.out.println("DIAGNOSTIC - candidate2@test.com passwordPresent: true");
            System.out.println("DIAGNOSTIC - candidate2@test.com hashLength: " + user.getPassword().length());
            System.out.println("DIAGNOSTIC - candidate2@test.com matches Test@1234: " + matchesTest1234);
            System.out.println("DIAGNOSTIC - candidate2@test.com matches Password123: " + matchesPassword123);
        } else {
            System.out.println("DIAGNOSTIC - candidate2@test.com not present in current test database");
        }
    }
}
