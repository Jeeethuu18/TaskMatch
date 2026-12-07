package com.taskmatch.user;

import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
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
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class UserSkillRepositoryTest {

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private SkillRepository skillRepository;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @BeforeEach
    void setUp() {
        userProfileRepository.deleteAll();
        userSkillRepository.deleteAll();
        userRepository.deleteAll();
        skillRepository.deleteAll();
    }

    private User createUser(String email) {
        User user = new User(email, "hashedPassword123", Role.CANDIDATE);
        return userRepository.saveAndFlush(user);
    }

    private Skill createSkill(String name) {
        Skill skill = new Skill(name);
        return skillRepository.saveAndFlush(skill);
    }

    @Test
    @DisplayName("Should persist UserSkill successfully with valid references, proficiency, and timestamps")
    void shouldPersistUserSkillSuccessfully() {
        User user = createUser("candidate.persist@example.com");
        Skill skill = createSkill("Java");

        UserSkill userSkill = new UserSkill(user, skill, 4);
        UserSkill saved = userSkillRepository.saveAndFlush(userSkill);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getUser().getId()).isEqualTo(user.getId());
        assertThat(saved.getSkill().getId()).isEqualTo(skill.getId());
        assertThat(saved.getProficiency()).isEqualTo(4);
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();

        Optional<UserSkill> retrieved = userSkillRepository.findById(saved.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getUser().getEmail()).isEqualTo("candidate.persist@example.com");
        assertThat(retrieved.get().getSkill().getName()).isEqualTo("Java");
        assertThat(retrieved.get().getProficiency()).isEqualTo(4);
    }

    @Test
    @DisplayName("Should find all user skills by user ID")
    void shouldFindByUserId() {
        User user1 = createUser("user1@example.com");
        User user2 = createUser("user2@example.com");
        Skill java = createSkill("Java");
        Skill spring = createSkill("Spring Boot");

        userSkillRepository.saveAndFlush(new UserSkill(user1, java, 5));
        userSkillRepository.saveAndFlush(new UserSkill(user1, spring, 4));
        userSkillRepository.saveAndFlush(new UserSkill(user2, java, 3));

        List<UserSkill> user1Skills = userSkillRepository.findByUserId(user1.getId());
        assertThat(user1Skills).hasSize(2);
        assertThat(user1Skills).extracting(us -> us.getSkill().getName())
                .containsExactlyInAnyOrder("Java", "Spring Boot");

        List<UserSkill> user2Skills = userSkillRepository.findByUserId(user2.getId());
        assertThat(user2Skills).hasSize(1);
        assertThat(user2Skills.get(0).getSkill().getName()).isEqualTo("Java");
    }

    @Test
    @DisplayName("Should find all user skills by skill ID")
    void shouldFindBySkillId() {
        User user1 = createUser("developer1@example.com");
        User user2 = createUser("developer2@example.com");
        Skill postgres = createSkill("PostgreSQL");

        userSkillRepository.saveAndFlush(new UserSkill(user1, postgres, 4));
        userSkillRepository.saveAndFlush(new UserSkill(user2, postgres, 5));

        List<UserSkill> usersWithPostgres = userSkillRepository.findBySkillId(postgres.getId());
        assertThat(usersWithPostgres).hasSize(2);
        assertThat(usersWithPostgres).extracting(us -> us.getUser().getEmail())
                .containsExactlyInAnyOrder("developer1@example.com", "developer2@example.com");
    }

    @Test
    @DisplayName("Should find specific association by user ID and skill ID")
    void shouldFindByUserIdAndSkillId() {
        User user = createUser("specialist@example.com");
        Skill skill = createSkill("Docker");
        userSkillRepository.saveAndFlush(new UserSkill(user, skill, 3));

        Optional<UserSkill> found = userSkillRepository.findByUserIdAndSkillId(user.getId(), skill.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getProficiency()).isEqualTo(3);

        Optional<UserSkill> notFound = userSkillRepository.findByUserIdAndSkillId(user.getId(), 9999L);
        assertThat(notFound).isEmpty();
    }

    @Test
    @DisplayName("Should verify existsByUserIdAndSkillId returns correct boolean")
    void shouldVerifyExistsByUserIdAndSkillId() {
        User user = createUser("exists.check@example.com");
        Skill skill = createSkill("Kubernetes");
        userSkillRepository.saveAndFlush(new UserSkill(user, skill, 2));

        assertThat(userSkillRepository.existsByUserIdAndSkillId(user.getId(), skill.getId())).isTrue();
        assertThat(userSkillRepository.existsByUserIdAndSkillId(user.getId(), 8888L)).isFalse();
    }

    @Test
    @DisplayName("Should enforce composite unique constraint on (user_id, skill_id)")
    void shouldEnforceUniqueConstraintOnUserAndSkill() {
        User user = createUser("unique.constraint@example.com");
        Skill skill = createSkill("TypeScript");

        userSkillRepository.saveAndFlush(new UserSkill(user, skill, 3));

        UserSkill duplicate = new UserSkill(user, skill, 5);
        assertThatThrownBy(() -> userSkillRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    @DisplayName("Should accept valid proficiency values 1 through 5")
    void shouldAcceptValidProficiencyValues(int proficiency) {
        User user = createUser("prof" + proficiency + "@example.com");
        Skill skill = createSkill("Skill" + proficiency);

        UserSkill userSkill = new UserSkill(user, skill, proficiency);
        Set<ConstraintViolation<UserSkill>> violations = validator.validate(userSkill);
        assertThat(violations).isEmpty();

        UserSkill saved = userSkillRepository.saveAndFlush(userSkill);
        assertThat(saved.getProficiency()).isEqualTo(proficiency);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 6, -1, 10})
    @DisplayName("Should reject invalid proficiency values through Bean Validation")
    void shouldRejectInvalidProficiencyValues(int invalidProficiency) {
        User user = new User("invalid.prof@example.com", "pass", Role.EMPLOYEE);
        Skill skill = new Skill("TestSkill");

        UserSkill userSkill = new UserSkill(user, skill, invalidProficiency);
        Set<ConstraintViolation<UserSkill>> violations = validator.validate(userSkill);

        assertThat(violations).isNotEmpty();
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("proficiency"));
    }

    @Test
    @DisplayName("Should reject null user, skill, or proficiency through Bean Validation")
    void shouldRejectNullProperties() {
        User user = new User("valid@example.com", "pass", Role.CANDIDATE);
        Skill skill = new Skill("ValidSkill");

        UserSkill nullUser = new UserSkill(null, skill, 3);
        Set<ConstraintViolation<UserSkill>> userViolations = validator.validate(nullUser);
        assertThat(userViolations).anyMatch(v -> v.getPropertyPath().toString().equals("user"));

        UserSkill nullSkill = new UserSkill(user, null, 3);
        Set<ConstraintViolation<UserSkill>> skillViolations = validator.validate(nullSkill);
        assertThat(skillViolations).anyMatch(v -> v.getPropertyPath().toString().equals("skill"));

        UserSkill nullProficiency = new UserSkill(user, skill, null);
        Set<ConstraintViolation<UserSkill>> profViolations = validator.validate(nullProficiency);
        assertThat(profViolations).anyMatch(v -> v.getPropertyPath().toString().equals("proficiency"));
    }

    @Test
    @DisplayName("Should update proficiency and refresh updatedAt while preserving createdAt")
    void shouldUpdateProficiencyAndRefreshUpdatedAt() throws InterruptedException {
        User user = createUser("update.prof@example.com");
        Skill skill = createSkill("React");

        UserSkill userSkill = userSkillRepository.saveAndFlush(new UserSkill(user, skill, 2));
        LocalDateTime initialCreatedAt = userSkill.getCreatedAt();
        LocalDateTime initialUpdatedAt = userSkill.getUpdatedAt();

        Thread.sleep(20);
        userSkill.updateProficiency(5);
        UserSkill updated = userSkillRepository.saveAndFlush(userSkill);

        assertThat(updated.getProficiency()).isEqualTo(5);
        assertThat(updated.getCreatedAt()).isEqualTo(initialCreatedAt);
        assertThat(updated.getUpdatedAt()).isAfterOrEqualTo(initialUpdatedAt);
    }

    @Test
    @DisplayName("Should find user skills by a collection of user IDs")
    void shouldFindUserSkillsByUserIdIn() {
        User user1 = createUser("user1.bulk@example.com");
        User user2 = createUser("user2.bulk@example.com");
        User user3 = createUser("user3.bulk@example.com");

        Skill java = createSkill("Java-Bulk");
        Skill spring = createSkill("Spring-Bulk");

        userSkillRepository.saveAndFlush(new UserSkill(user1, java, 4));
        userSkillRepository.saveAndFlush(new UserSkill(user1, spring, 3));
        userSkillRepository.saveAndFlush(new UserSkill(user2, java, 5));
        userSkillRepository.saveAndFlush(new UserSkill(user3, spring, 2));

        List<UserSkill> skillsFor1And2 = userSkillRepository.findByUserIdIn(List.of(user1.getId(), user2.getId()));

        assertThat(skillsFor1And2).hasSize(3);
        assertThat(skillsFor1And2).allMatch(us -> us.getUser().getId().equals(user1.getId()) || us.getUser().getId().equals(user2.getId()));

        List<UserSkill> emptyForNoUsers = userSkillRepository.findByUserIdIn(List.of());
        assertThat(emptyForNoUsers).isEmpty();
    }
}
