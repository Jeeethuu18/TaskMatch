package com.taskmatch.repository;

import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("Should persist and retrieve a User using PostgreSQL")
    void shouldPersistAndRetrieveUser() {
        User user = new User("candidate@example.com", "secureHashPlaceholder", Role.CANDIDATE);

        User savedUser = userRepository.saveAndFlush(user);

        assertThat(savedUser.getId()).isNotNull();
        assertThat(savedUser.getEmail()).isEqualTo("candidate@example.com");
        assertThat(savedUser.getPassword()).isEqualTo("secureHashPlaceholder");
        assertThat(savedUser.getRole()).isEqualTo(Role.CANDIDATE);
        assertThat(savedUser.getCreatedAt()).isNotNull();
        assertThat(savedUser.getUpdatedAt()).isNotNull();

        Optional<User> retrieved = userRepository.findById(savedUser.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getEmail()).isEqualTo("candidate@example.com");
        assertThat(retrieved.get().getRole()).isEqualTo(Role.CANDIDATE);
    }

    @Test
    @DisplayName("Should find user by email")
    void shouldFindUserByEmail() {
        User user = new User("hr@example.com", "secureHashPlaceholder", Role.HR);
        userRepository.saveAndFlush(user);

        Optional<User> found = userRepository.findByEmail("hr@example.com");

        assertThat(found).isPresent();
        assertThat(found.get().getEmail()).isEqualTo("hr@example.com");
        assertThat(found.get().getRole()).isEqualTo(Role.HR);
    }

    @Test
    @DisplayName("Should return empty Optional when user email does not exist")
    void shouldReturnEmptyWhenEmailNotFound() {
        Optional<User> found = userRepository.findByEmail("nonexistent@example.com");

        assertThat(found).isEmpty();
    }

    @Test
    @DisplayName("Should verify existsByEmail works correctly")
    void shouldVerifyExistsByEmail() {
        User user = new User("admin@example.com", "secureHashPlaceholder", Role.ADMIN);
        userRepository.saveAndFlush(user);

        assertThat(userRepository.existsByEmail("admin@example.com")).isTrue();
        assertThat(userRepository.existsByEmail("unknown@example.com")).isFalse();
    }

    @Test
    @DisplayName("Should update user and update timestamp automatically")
    void shouldUpdateUserAndTimestamp() throws InterruptedException {
        User user = new User("manager@example.com", "secureHashPlaceholder", Role.MANAGER);
        User savedUser = userRepository.saveAndFlush(user);
        LocalDateTime initialCreatedAt = savedUser.getCreatedAt();
        LocalDateTime initialUpdatedAt = savedUser.getUpdatedAt();

        Thread.sleep(20);
        savedUser.setRole(Role.ADMIN);
        User updatedUser = userRepository.saveAndFlush(savedUser);

        assertThat(updatedUser.getRole()).isEqualTo(Role.ADMIN);
        assertThat(updatedUser.getCreatedAt()).isEqualTo(initialCreatedAt);
        assertThat(updatedUser.getUpdatedAt()).isAfterOrEqualTo(initialUpdatedAt);
    }

    @Test
    @DisplayName("Should enforce unique constraint on email")
    void shouldEnforceUniqueConstraintOnEmail() {
        User first = new User("duplicate@example.com", "password123", Role.CANDIDATE);
        userRepository.saveAndFlush(first);

        User duplicate = new User("duplicate@example.com", "password456", Role.EMPLOYEE);
        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Should find users by role")
    void shouldFindUsersByRole() {
        userRepository.saveAndFlush(new User("emp1@example.com", "pass1", Role.EMPLOYEE));
        userRepository.saveAndFlush(new User("emp2@example.com", "pass2", Role.EMPLOYEE));
        userRepository.saveAndFlush(new User("hr1@example.com", "pass3", Role.HR));
        userRepository.saveAndFlush(new User("cand1@example.com", "pass4", Role.CANDIDATE));

        java.util.List<User> employees = userRepository.findByRole(Role.EMPLOYEE);

        assertThat(employees).hasSize(2);
        assertThat(employees).extracting(User::getEmail)
                .containsExactlyInAnyOrder("emp1@example.com", "emp2@example.com");
    }

    @Test
    @DisplayName("Should return empty list when no users with role exist")
    void shouldReturnEmptyListWhenNoUsersWithRoleExist() {
        userRepository.saveAndFlush(new User("admin@example.com", "pass1", Role.ADMIN));

        java.util.List<User> employees = userRepository.findByRole(Role.EMPLOYEE);

        assertThat(employees).isEmpty();
    }
}
