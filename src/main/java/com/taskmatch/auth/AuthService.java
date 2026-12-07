package com.taskmatch.auth;

import com.taskmatch.auth.dto.LoginRequest;
import com.taskmatch.auth.dto.LoginResponse;
import com.taskmatch.auth.dto.RegisterRequest;
import com.taskmatch.auth.dto.RegisterResponse;
import com.taskmatch.auth.exception.InvalidCredentialsException;
import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.User;
import com.taskmatch.exception.EmailAlreadyExistsException;
import com.taskmatch.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        if (request.getRole() == com.taskmatch.entity.Role.ADMIN) {
            log.warn("Registration rejected: cannot register with ADMIN role");
            throw new IllegalArgumentException("Registration with ADMIN role is not permitted");
        }

        if (userRepository.existsByEmail(request.getEmail())) {
            log.warn("Registration rejected: email already registered");
            throw new EmailAlreadyExistsException("Email is already registered: " + request.getEmail());
        }

        String encodedPassword = passwordEncoder.encode(request.getPassword());
        User user = new User(request.getEmail(), encodedPassword, request.getRole());
        User savedUser = userRepository.save(user);

        log.info("User registered successfully: userId={}, role={}", savedUser.getId(), savedUser.getRole());
        return new RegisterResponse(savedUser.getId(), savedUser.getEmail(), savedUser.getRole());
    }

    @Transactional(readOnly = true)
    public LoginResponse login(String email, String rawPassword) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> {
                    log.warn("Authentication failed: user not found");
                    return new InvalidCredentialsException();
                });

        if (!user.isEnabled()) {
            log.warn("Authentication rejected: account is disabled for userId={}", user.getId());
            throw new InvalidCredentialsException("Account is disabled. Please contact an administrator.");
        }

        if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
            log.warn("Authentication failed: invalid password for userId={}", user.getId());
            throw new InvalidCredentialsException();
        }

        String token = jwtService.generateToken(user);
        log.info("User authenticated successfully: userId={}, role={}", user.getId(), user.getRole());
        return new LoginResponse(user.getId(), user.getEmail(), user.getRole(), "Login successful", token);
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        return login(request.getEmail(), request.getPassword());
    }
}
