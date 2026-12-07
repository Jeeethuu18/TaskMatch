package com.taskmatch.user;

import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class UserProfileRepositoryTest {

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private UserRepository userRepository;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @BeforeEach
    void setUp() {
        userProfileRepository.deleteAll();
        userSkillRepository.deleteAll();
        userRepository.deleteAll();
    }

    private User createUser(String email) {
        User user = new User(email, "hashedPassword123", Role.CANDIDATE);
        return userRepository.saveAndFlush(user);
    }

    @Test
    @DisplayName("Should persist UserProfile successfully with default null fields and populated timestamps")
    void shouldPersistUserProfileSuccessfully() {
        User user = createUser("profile.user@example.com");

        UserProfile profile = new UserProfile(user);
        UserProfile saved = userProfileRepository.saveAndFlush(profile);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getUser().getId()).isEqualTo(user.getId());
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getFirstName()).isNull();
        assertThat(saved.getLastName()).isNull();
        assertThat(saved.getPhone()).isNull();
        assertThat(saved.getLocation()).isNull();
        assertThat(saved.getBio()).isNull();
        assertThat(saved.getYearsOfExperience()).isNull();
        assertThat(saved.getCurrentJobTitle()).isNull();
        assertThat(saved.getEducation()).isNull();

        Optional<UserProfile> retrieved = userProfileRepository.findById(saved.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getUser().getEmail()).isEqualTo("profile.user@example.com");
    }

    @Test
    @DisplayName("Should retrieve profile by user ID")
    void shouldFindByUserId() {
        User user = createUser("findbyuser@example.com");
        UserProfile profile = new UserProfile(user);
        profile.updateBasicInfo("Jane", "Doe", "+1234567890", "San Francisco, CA", "Software engineer");
        userProfileRepository.saveAndFlush(profile);

        Optional<UserProfile> found = userProfileRepository.findByUserId(user.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getFirstName()).isEqualTo("Jane");
        assertThat(found.get().getLastName()).isEqualTo("Doe");
        assertThat(found.get().getLocation()).isEqualTo("San Francisco, CA");

        Optional<UserProfile> notFound = userProfileRepository.findByUserId(9999L);
        assertThat(notFound).isEmpty();
    }

    @Test
    @DisplayName("Should check if profile exists by user ID")
    void shouldCheckExistsByUserId() {
        User user = createUser("existscheck@example.com");
        UserProfile profile = new UserProfile(user);
        userProfileRepository.saveAndFlush(profile);

        assertThat(userProfileRepository.existsByUserId(user.getId())).isTrue();
        assertThat(userProfileRepository.existsByUserId(8888L)).isFalse();
    }

    @Test
    @DisplayName("Should enforce unique constraint on user_id so a user cannot have two profiles")
    void shouldEnforceUniqueConstraintOnUserId() {
        User user = createUser("singleprofile@example.com");

        UserProfile profile1 = new UserProfile(user);
        userProfileRepository.saveAndFlush(profile1);

        UserProfile profile2 = new UserProfile(user);
        assertThatThrownBy(() -> userProfileRepository.saveAndFlush(profile2))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Should update basic profile information correctly")
    void shouldUpdateBasicInfo() {
        User user = createUser("basicinfo@example.com");
        UserProfile profile = new UserProfile(user);
        userProfileRepository.saveAndFlush(profile);

        profile.updateBasicInfo("Alice", "Smith", "+15551234567", "New York, NY", "Passionate full-stack developer");
        UserProfile updated = userProfileRepository.saveAndFlush(profile);

        assertThat(updated.getFirstName()).isEqualTo("Alice");
        assertThat(updated.getLastName()).isEqualTo("Smith");
        assertThat(updated.getPhone()).isEqualTo("+15551234567");
        assertThat(updated.getLocation()).isEqualTo("New York, NY");
        assertThat(updated.getBio()).isEqualTo("Passionate full-stack developer");
    }

    @Test
    @DisplayName("Should update professional profile information correctly")
    void shouldUpdateProfessionalInfo() {
        User user = createUser("proinfo@example.com");
        UserProfile profile = new UserProfile(user);
        userProfileRepository.saveAndFlush(profile);

        profile.updateProfessionalInfo(5, "Senior Backend Engineer", "B.S. in Computer Science");
        UserProfile updated = userProfileRepository.saveAndFlush(profile);

        assertThat(updated.getYearsOfExperience()).isEqualTo(5);
        assertThat(updated.getCurrentJobTitle()).isEqualTo("Senior Backend Engineer");
        assertThat(updated.getEducation()).isEqualTo("B.S. in Computer Science");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 10, 40})
    @DisplayName("Should accept valid years of experience including 0")
    void shouldAcceptValidYearsOfExperience(int years) {
        User user = createUser("exp" + years + "@example.com");
        UserProfile profile = new UserProfile(user);
        profile.updateProfessionalInfo(years, "Engineer", "University");

        Set<ConstraintViolation<UserProfile>> violations = validator.validate(profile);
        assertThat(violations).isEmpty();

        UserProfile saved = userProfileRepository.saveAndFlush(profile);
        assertThat(saved.getYearsOfExperience()).isEqualTo(years);
    }

    @Test
    @DisplayName("Should reject negative years of experience via Bean Validation and mutation method")
    void shouldRejectNegativeYearsOfExperience() {
        User user = new User("negative.exp@example.com", "pass", Role.CANDIDATE);
        UserProfile profile = new UserProfile(user);

        // Verify mutation method rejects negative value
        assertThatThrownBy(() -> profile.updateProfessionalInfo(-1, "Title", "Edu"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Years of experience must be non-negative");

        // Verify Bean Validation rejects negative value directly
        try {
            java.lang.reflect.Field field = UserProfile.class.getDeclaredField("yearsOfExperience");
            field.setAccessible(true);
            field.set(profile, -5);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        Set<ConstraintViolation<UserProfile>> violations = validator.validate(profile);
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("yearsOfExperience"));
    }

    @Test
    @DisplayName("Should validate field length limits via Bean Validation")
    void shouldValidateFieldLengthLimits() {
        User user = new User("limits@example.com", "pass", Role.EMPLOYEE);
        UserProfile profile = new UserProfile(user);

        // firstName > 50
        profile.updateBasicInfo("A".repeat(51), "Valid", "123", "Location", "Bio");
        assertThat(validator.validate(profile)).anyMatch(v -> v.getPropertyPath().toString().equals("firstName"));

        // lastName > 50
        profile.updateBasicInfo("Valid", "B".repeat(51), "123", "Location", "Bio");
        assertThat(validator.validate(profile)).anyMatch(v -> v.getPropertyPath().toString().equals("lastName"));

        // phone > 20
        profile.updateBasicInfo("Valid", "Valid", "C".repeat(21), "Location", "Bio");
        assertThat(validator.validate(profile)).anyMatch(v -> v.getPropertyPath().toString().equals("phone"));

        // location > 150
        profile.updateBasicInfo("Valid", "Valid", "123", "D".repeat(151), "Bio");
        assertThat(validator.validate(profile)).anyMatch(v -> v.getPropertyPath().toString().equals("location"));

        // bio > 1000
        profile.updateBasicInfo("Valid", "Valid", "123", "Location", "E".repeat(1001));
        assertThat(validator.validate(profile)).anyMatch(v -> v.getPropertyPath().toString().equals("bio"));

        // currentJobTitle > 100
        profile.updateBasicInfo("Valid", "Valid", "123", "Location", "Valid bio");
        profile.updateProfessionalInfo(2, "F".repeat(101), "Valid edu");
        assertThat(validator.validate(profile)).anyMatch(v -> v.getPropertyPath().toString().equals("currentJobTitle"));

        // education > 200
        profile.updateProfessionalInfo(2, "Valid title", "G".repeat(201));
        assertThat(validator.validate(profile)).anyMatch(v -> v.getPropertyPath().toString().equals("education"));
    }

    @Test
    @DisplayName("Should reject null user association via Bean Validation")
    void shouldRejectNullUser() {
        UserProfile profile = new UserProfile(null);
        Set<ConstraintViolation<UserProfile>> violations = validator.validate(profile);
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("user"));
    }

    @Test
    @DisplayName("Should update profile and refresh updatedAt while preserving createdAt")
    void shouldUpdateProfileAndRefreshUpdatedAt() throws InterruptedException {
        User user = createUser("timestamp.check@example.com");
        UserProfile profile = new UserProfile(user);
        UserProfile saved = userProfileRepository.saveAndFlush(profile);

        LocalDateTime initialCreatedAt = saved.getCreatedAt();
        LocalDateTime initialUpdatedAt = saved.getUpdatedAt();

        Thread.sleep(20);
        saved.updateBasicInfo("Bob", "Marley", "555-1234", "Kingston", "Musician");
        UserProfile updated = userProfileRepository.saveAndFlush(saved);

        assertThat(updated.getCreatedAt()).isEqualTo(initialCreatedAt);
        assertThat(updated.getUpdatedAt()).isAfterOrEqualTo(initialUpdatedAt);
    }
}
