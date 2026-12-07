package com.taskmatch.auth.jwt;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtPropertiesTest {

    @Test
    @DisplayName("Should accept valid secret and expiration")
    void shouldAcceptValidSecretAndExpiration() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("valid-secret-key-at-least-32-characters-long");
        properties.setExpirationMs(3600000L);

        properties.validate();

        assertThat(properties.getSecret()).isEqualTo("valid-secret-key-at-least-32-characters-long");
        assertThat(properties.getExpirationMs()).isEqualTo(3600000L);
    }

    @Test
    @DisplayName("Should throw IllegalStateException when secret is null")
    void shouldThrowWhenSecretIsNull() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret(null);

        assertThatThrownBy(properties::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT secret");
    }

    @Test
    @DisplayName("Should throw IllegalStateException when secret is blank")
    void shouldThrowWhenSecretIsBlank() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("   ");

        assertThatThrownBy(properties::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT secret");
    }

    @Test
    @DisplayName("Should throw IllegalStateException when secret is shorter than 32 bytes")
    void shouldThrowWhenSecretIsTooShort() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("short-insecure-secret");

        assertThatThrownBy(properties::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 32 UTF-8 bytes");
    }
}
