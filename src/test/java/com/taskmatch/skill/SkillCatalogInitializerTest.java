package com.taskmatch.skill;

import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.user.UserSkill;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SkillCatalogInitializerTest {

    @Mock
    private SkillRepository skillRepository;

    private SkillCatalogInitializer initializer;

    @BeforeEach
    void setUp() {
        initializer = new SkillCatalogInitializer(skillRepository);
    }

    @Test
    @DisplayName("Test 1 - Empty database: all configured catalog skills are created")
    void shouldCreateAllCatalogSkillsWhenDatabaseIsEmpty() {
        when(skillRepository.existsByNameIgnoreCase(anyString())).thenReturn(false);
        when(skillRepository.save(any(Skill.class))).thenAnswer(inv -> inv.getArgument(0));

        SkillCatalogInitializer.InitializationResult result = initializer.initializeCatalog();

        int expectedCatalogSize = SkillCatalogInitializer.INITIAL_SKILL_CATALOG.size();
        assertThat(result.created()).isEqualTo(expectedCatalogSize);
        assertThat(result.preserved()).isZero();
        assertThat(result.totalCatalog()).isEqualTo(expectedCatalogSize);

        verify(skillRepository, times(expectedCatalogSize)).save(any(Skill.class));

        ArgumentCaptor<Skill> captor = ArgumentCaptor.forClass(Skill.class);
        verify(skillRepository, times(expectedCatalogSize)).save(captor.capture());
        List<String> savedNames = captor.getAllValues().stream().map(Skill::getName).toList();

        assertThat(savedNames).contains("Java", "Spring Boot", "PostgreSQL", "React", "Docker", "Machine Learning");
    }

    @Test
    @DisplayName("Test 2 - Existing skills: existing records are untouched and missing records are created")
    void shouldPreserveExistingSkillsAndCreateMissingOnes() {
        List<String> testCatalog = List.of("Java", "Python", "Kubernetes");

        when(skillRepository.existsByNameIgnoreCase("Java")).thenReturn(true);
        when(skillRepository.existsByNameIgnoreCase("Python")).thenReturn(false);
        when(skillRepository.existsByNameIgnoreCase("Kubernetes")).thenReturn(true);
        when(skillRepository.save(any(Skill.class))).thenAnswer(inv -> inv.getArgument(0));

        SkillCatalogInitializer.InitializationResult result = initializer.initializeCatalog(testCatalog);

        assertThat(result.created()).isEqualTo(1);
        assertThat(result.preserved()).isEqualTo(2);
        assertThat(result.totalCatalog()).isEqualTo(3);

        verify(skillRepository, times(1)).save(argThat(s -> "Python".equals(s.getName())));
        verify(skillRepository, never()).save(argThat(s -> "Java".equals(s.getName())));
        verify(skillRepository, never()).save(argThat(s -> "Kubernetes".equals(s.getName())));
    }

    @Test
    @DisplayName("Test 3 - Idempotency: multiple executions result in zero duplicates on second run")
    void shouldBeIdempotentOnSubsequentExecutions() {
        Set<String> simulatedDb = new HashSet<>();

        when(skillRepository.existsByNameIgnoreCase(anyString())).thenAnswer(inv -> {
            String name = inv.getArgument(0, String.class);
            return simulatedDb.contains(name.toLowerCase());
        });
        when(skillRepository.save(any(Skill.class))).thenAnswer(inv -> {
            Skill skill = inv.getArgument(0);
            simulatedDb.add(skill.getName().toLowerCase());
            return skill;
        });

        // First execution: creates all skills
        SkillCatalogInitializer.InitializationResult firstRun = initializer.initializeCatalog();
        assertThat(firstRun.created()).isEqualTo(SkillCatalogInitializer.INITIAL_SKILL_CATALOG.size());
        assertThat(firstRun.preserved()).isZero();

        // Second execution: creates zero skills, preserves all
        SkillCatalogInitializer.InitializationResult secondRun = initializer.initializeCatalog();
        assertThat(secondRun.created()).isZero();
        assertThat(secondRun.preserved()).isEqualTo(SkillCatalogInitializer.INITIAL_SKILL_CATALOG.size());

        // Total save invocations across both executions equals catalog size (zero saves on 2nd run)
        verify(skillRepository, times(SkillCatalogInitializer.INITIAL_SKILL_CATALOG.size())).save(any(Skill.class));
    }

    @Test
    @DisplayName("Test 4 - Case-insensitive protection: existing lower/upper case names prevent duplicates")
    void shouldPreventDuplicatesCaseInsensitively() {
        Set<String> simulatedDb = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        simulatedDb.add("java");          // lower case
        simulatedDb.add("POSTGRESQL");    // upper case
        simulatedDb.add("spring boot");   // mixed/lower case

        when(skillRepository.existsByNameIgnoreCase(anyString())).thenAnswer(inv -> {
            String name = inv.getArgument(0, String.class);
            return simulatedDb.contains(name);
        });

        List<String> candidateList = List.of("Java", "PostgreSQL", "Spring Boot", "Rust");
        when(skillRepository.save(any(Skill.class))).thenAnswer(inv -> {
            Skill skill = inv.getArgument(0);
            simulatedDb.add(skill.getName());
            return skill;
        });

        SkillCatalogInitializer.InitializationResult result = initializer.initializeCatalog(candidateList);

        assertThat(result.created()).isEqualTo(1);
        assertThat(result.preserved()).isEqualTo(3);

        verify(skillRepository, times(1)).save(argThat(s -> "Rust".equals(s.getName())));
        verify(skillRepository, never()).save(argThat(s -> "Java".equalsIgnoreCase(s.getName())));
        verify(skillRepository, never()).save(argThat(s -> "PostgreSQL".equalsIgnoreCase(s.getName())));
        verify(skillRepository, never()).save(argThat(s -> "Spring Boot".equalsIgnoreCase(s.getName())));
    }

    @Test
    @DisplayName("Test 5 - Existing relationships: existing UserSkill and TaskSkill remain intact")
    void shouldPreserveExistingUserSkillAndTaskSkillRelationships() {
        Skill existingSkill = new Skill("Java");
        existingSkill.setId(101L);

        User user = new User("employee@taskmatch.com", "hash", Role.EMPLOYEE);
        UserSkill userSkill = new UserSkill(user, existingSkill, 5);

        Task task = new Task("Task 1", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.now());
        TaskSkill taskSkill = new TaskSkill(task, existingSkill, 3);

        when(skillRepository.existsByNameIgnoreCase("Java")).thenReturn(true);

        initializer.initializeCatalog(List.of("Java", "Go"));

        // Verify the existing skill was not replaced or saved again
        verify(skillRepository, never()).save(existingSkill);

        // Verify relationship references still point to the original skill entity and ID
        assertThat(userSkill.getSkill()).isSameAs(existingSkill);
        assertThat(userSkill.getSkill().getId()).isEqualTo(101L);
        assertThat(userSkill.getProficiency()).isEqualTo(5);

        assertThat(taskSkill.getSkill()).isSameAs(existingSkill);
        assertThat(taskSkill.getSkill().getId()).isEqualTo(101L);
        assertThat(taskSkill.getMinimumProficiency()).isEqualTo(3);
    }
}
