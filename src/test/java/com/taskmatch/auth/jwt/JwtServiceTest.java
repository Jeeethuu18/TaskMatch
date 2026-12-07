package com.taskmatch.auth.jwt;

import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private JwtService jwtService;
    private JwtProperties jwtProperties;

    @BeforeEach
    void setUp() {
        jwtProperties = new JwtProperties();
        jwtProperties.setSecret("404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970");
        jwtProperties.setExpirationMs(3600000L); // 1 hour
        jwtService = new JwtService(jwtProperties);
    }

    @Test
    @DisplayName("Should generate valid token with email as subject, role claim, and expiration")
    void shouldGenerateValidTokenWithSubjectAndRole() {
        User user = new User("jwt.user@example.com", "hash", Role.MANAGER);

        String token = jwtService.generateToken(user);

        assertThat(token).isNotBlank();
        assertThat(jwtService.extractEmail(token)).isEqualTo("jwt.user@example.com");
        assertThat(jwtService.extractRole(token)).isEqualTo("MANAGER");
        assertThat(jwtService.extractExpiration(token)).isAfter(new Date());
        assertThat(jwtService.isTokenValid(token, user)).isTrue();
        assertThat(jwtService.isTokenValid(token)).isTrue();
        assertThat(jwtService.isTokenExpired(token)).isFalse();
    }

    @Test
    @DisplayName("Should reject tampered token with invalid signature")
    void shouldRejectTamperedToken() {
        User user = new User("tamper@example.com", "hash", Role.CANDIDATE);
        String token = jwtService.generateToken(user);

        String tamperedToken = token.substring(0, token.length() - 5) + "abcde";

        assertThat(jwtService.isTokenValid(tamperedToken, user)).isFalse();
        assertThat(jwtService.isTokenValid(tamperedToken)).isFalse();
    }

    @Test
    @DisplayName("Should detect expired token")
    void shouldDetectExpiredToken() {
        String expiredToken = jwtService.buildToken(Map.of("role", "ADMIN"), "expired@example.com", -5000L);

        assertThat(jwtService.isTokenExpired(expiredToken)).isTrue();
        assertThat(jwtService.isTokenValid(expiredToken)).isFalse();
    }
}
