package com.taskmatch.skill;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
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
class SkillRepositoryTest {

    @Autowired
    private SkillRepository skillRepository;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @BeforeEach
    void setUp() {
        skillRepository.deleteAll();
        skillRepository.flush();
    }

    @Test
    @DisplayName("Should persist skill successfully and populate ID and timestamps")
    void shouldPersistSkillSuccessfully() {
        Skill skill = new Skill("Java");

        Skill savedSkill = skillRepository.saveAndFlush(skill);

        assertThat(savedSkill.getId()).isNotNull();
        assertThat(savedSkill.getName()).isEqualTo("Java");
        assertThat(savedSkill.getCreatedAt()).isNotNull();
        assertThat(savedSkill.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should retrieve a persisted skill by ID")
    void shouldRetrieveSkillById() {
        Skill skill = skillRepository.saveAndFlush(new Skill("Kotlin"));

        Optional<Skill> retrieved = skillRepository.findById(skill.getId());

        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getName()).isEqualTo("Kotlin");
        assertThat(retrieved.get().getId()).isEqualTo(skill.getId());
    }

    @Test
    @DisplayName("Should find skill by name case-insensitively")
    void shouldFindByNameIgnoreCase() {
        skillRepository.saveAndFlush(new Skill("Spring Boot"));

        Optional<Skill> exactMatch = skillRepository.findByNameIgnoreCase("Spring Boot");
        Optional<Skill> lowerMatch = skillRepository.findByNameIgnoreCase("spring boot");
        Optional<Skill> upperMatch = skillRepository.findByNameIgnoreCase("SPRING BOOT");
        Optional<Skill> mixedMatch = skillRepository.findByNameIgnoreCase("sPrInG bOoT");
        Optional<Skill> nonExistent = skillRepository.findByNameIgnoreCase("NonExistent");

        assertThat(exactMatch).isPresent();
        assertThat(lowerMatch).isPresent();
        assertThat(upperMatch).isPresent();
        assertThat(mixedMatch).isPresent();
        assertThat(exactMatch.get().getName()).isEqualTo("Spring Boot");
        assertThat(lowerMatch.get().getName()).isEqualTo("Spring Boot");
        assertThat(nonExistent).isEmpty();
    }

    @Test
    @DisplayName("Should verify existsByNameIgnoreCase works case-insensitively")
    void shouldVerifyExistsByNameIgnoreCase() {
        skillRepository.saveAndFlush(new Skill("PostgreSQL"));

        assertThat(skillRepository.existsByNameIgnoreCase("PostgreSQL")).isTrue();
        assertThat(skillRepository.existsByNameIgnoreCase("postgresql")).isTrue();
        assertThat(skillRepository.existsByNameIgnoreCase("POSTGRESQL")).isTrue();
        assertThat(skillRepository.existsByNameIgnoreCase("MySQL")).isFalse();
    }

    @Test
    @DisplayName("Should enforce database unique constraint on duplicate skill name")
    void shouldEnforceUniqueConstraintOnDuplicateSkillName() {
        skillRepository.saveAndFlush(new Skill("Docker"));

        Skill duplicate = new Skill("Docker");
        assertThatThrownBy(() -> skillRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Should update skill name and refresh updatedAt timestamp")
    void shouldUpdateSkillAndRefreshUpdatedAt() throws InterruptedException {
        Skill skill = skillRepository.saveAndFlush(new Skill("Python"));
        LocalDateTime initialCreatedAt = skill.getCreatedAt();
        LocalDateTime initialUpdatedAt = skill.getUpdatedAt();

        Thread.sleep(20);
        skill.setName("Python 3");
        Skill updatedSkill = skillRepository.saveAndFlush(skill);

        assertThat(updatedSkill.getName()).isEqualTo("Python 3");
        assertThat(updatedSkill.getCreatedAt()).isEqualTo(initialCreatedAt);
        assertThat(updatedSkill.getUpdatedAt()).isAfterOrEqualTo(initialUpdatedAt);
    }

    @Test
    @DisplayName("Should validate that skill name cannot be null, blank, or exceed max length")
    void shouldValidateSkillNameConstraints() {
        Skill blankSkill = new Skill("");
        Set<ConstraintViolation<Skill>> blankViolations = validator.validate(blankSkill);
        assertThat(blankViolations).isNotEmpty();
        assertThat(blankViolations).anyMatch(v -> v.getPropertyPath().toString().equals("name"));

        Skill whitespaceSkill = new Skill("   ");
        Set<ConstraintViolation<Skill>> whitespaceViolations = validator.validate(whitespaceSkill);
        assertThat(whitespaceViolations).isNotEmpty();

        Skill nullSkill = new Skill(null);
        Set<ConstraintViolation<Skill>> nullViolations = validator.validate(nullSkill);
        assertThat(nullViolations).isNotEmpty();

        Skill longSkill = new Skill("A".repeat(101));
        Set<ConstraintViolation<Skill>> longViolations = validator.validate(longSkill);
        assertThat(longViolations).isNotEmpty();

        Skill validSkill = new Skill("Rust");
        Set<ConstraintViolation<Skill>> validViolations = validator.validate(validSkill);
        assertThat(validViolations).isEmpty();
    }
}
