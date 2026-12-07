package com.taskmatch.auth;

import com.taskmatch.auth.dto.LoginRequest;
import com.taskmatch.auth.dto.LoginResponse;
import com.taskmatch.auth.dto.RegisterRequest;
import com.taskmatch.auth.dto.RegisterResponse;
import com.taskmatch.auth.exception.InvalidCredentialsException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.exception.EmailAlreadyExistsException;
import com.taskmatch.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private com.taskmatch.auth.jwt.JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    private RegisterRequest request;

    @BeforeEach
    void setUp() {
        request = new RegisterRequest("test@example.com", "PlainPassword123", Role.CANDIDATE);
    }

    @Test
    @DisplayName("Should register new user and encode password")
    void shouldRegisterNewUserSuccessfully() {
        when(userRepository.existsByEmail("test@example.com")).thenReturn(false);
        when(passwordEncoder.encode("PlainPassword123")).thenReturn("$2a$10$hashedPasswordValue");

        User savedUser = new User("test@example.com", "$2a$10$hashedPasswordValue", Role.CANDIDATE);
        savedUser.setId(100L);
        when(userRepository.save(any(User.class))).thenReturn(savedUser);

        RegisterResponse response = authService.register(request);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(100L);
        assertThat(response.getEmail()).isEqualTo("test@example.com");
        assertThat(response.getRole()).isEqualTo(Role.CANDIDATE);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User capturedUser = userCaptor.getValue();
        assertThat(capturedUser.getEmail()).isEqualTo("test@example.com");
        assertThat(capturedUser.getPassword()).isEqualTo("$2a$10$hashedPasswordValue");
        assertThat(capturedUser.getRole()).isEqualTo(Role.CANDIDATE);
    }

    @Test
    @DisplayName("Should throw EmailAlreadyExistsException when email is already registered")
    void shouldThrowExceptionWhenEmailExists() {
        when(userRepository.existsByEmail("test@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(EmailAlreadyExistsException.class)
                .hasMessageContaining("Email is already registered: test@example.com");

        verify(passwordEncoder, never()).encode(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should successfully login user with correct credentials")
    void shouldLoginSuccessfully() {
        User user = new User("test@example.com", "$2a$10$hashedPasswordValue", Role.CANDIDATE);
        user.setId(100L);
        when(userRepository.findByEmail("test@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("PlainPassword123", "$2a$10$hashedPasswordValue")).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("mocked-jwt-token");

        LoginResponse response = authService.login(new LoginRequest("test@example.com", "PlainPassword123"));

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(100L);
        assertThat(response.getEmail()).isEqualTo("test@example.com");
        assertThat(response.getRole()).isEqualTo(Role.CANDIDATE);
        assertThat(response.getMessage()).isEqualTo("Login successful");
        assertThat(response.getToken()).isEqualTo("mocked-jwt-token");
        verify(passwordEncoder).matches("PlainPassword123", "$2a$10$hashedPasswordValue");
        verify(jwtService).generateToken(user);
    }

    @Test
    @DisplayName("Should throw InvalidCredentialsException when email is unknown")
    void shouldThrowExceptionWhenLoginEmailUnknown() {
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login("unknown@example.com", "anyPassword"))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid email or password");

        verify(passwordEncoder, never()).matches(any(), any());
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    @DisplayName("Should throw InvalidCredentialsException when password does not match")
    void shouldThrowExceptionWhenLoginPasswordIncorrect() {
        User user = new User("test@example.com", "$2a$10$hashedPasswordValue", Role.CANDIDATE);
        user.setId(100L);
        when(userRepository.findByEmail("test@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("WrongPassword", "$2a$10$hashedPasswordValue")).thenReturn(false);

        assertThatThrownBy(() -> authService.login("test@example.com", "WrongPassword"))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid email or password");

        verify(jwtService, never()).generateToken(any());
    }
}
