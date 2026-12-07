package com.taskmatch.task.repository;

import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.entity.TaskSkill;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
public class TaskSkillRepositoryTest {

    @Autowired
    private TaskSkillRepository taskSkillRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private SkillRepository skillRepository;

    private Task testTask;
    private Skill testSkill1;
    private Skill testSkill2;

    @BeforeEach
    void setUp() {
        taskSkillRepository.deleteAll();
        taskRepository.deleteAll();

        testTask = new Task(
                "Build API",
                "Build the backend REST API",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                10,
                LocalDate.now().plusDays(5)
        );
        testTask = taskRepository.saveAndFlush(testTask);

        testSkill1 = skillRepository.findByNameIgnoreCase("Java 21")
                .orElseGet(() -> skillRepository.saveAndFlush(new Skill("Java 21")));

        testSkill2 = skillRepository.findByNameIgnoreCase("PostgreSQL")
                .orElseGet(() -> skillRepository.saveAndFlush(new Skill("PostgreSQL")));
    }

    @Test
    @DisplayName("Should save and find TaskSkill by ID")
    void shouldSaveAndFindById() {
        TaskSkill taskSkill = new TaskSkill(testTask, testSkill1, 3);
        TaskSkill saved = taskSkillRepository.saveAndFlush(taskSkill);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();

        Optional<TaskSkill> found = taskSkillRepository.findById(saved.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getMinimumProficiency()).isEqualTo(3);
        assertThat(found.get().getTask().getId()).isEqualTo(testTask.getId());
        assertThat(found.get().getSkill().getId()).isEqualTo(testSkill1.getId());
    }

    @Test
    @DisplayName("Should find TaskSkills by Task ID")
    void shouldFindByTaskId() {
        TaskSkill ts1 = new TaskSkill(testTask, testSkill1, 4);
        TaskSkill ts2 = new TaskSkill(testTask, testSkill2, 2);
        taskSkillRepository.saveAndFlush(ts1);
        taskSkillRepository.saveAndFlush(ts2);

        List<TaskSkill> skills = taskSkillRepository.findByTaskId(testTask.getId());
        assertThat(skills).hasSize(2);
        assertThat(skills).extracting(ts -> ts.getSkill().getName())
                .containsExactlyInAnyOrder("Java 21", "PostgreSQL");
    }

    @Test
    @DisplayName("Should find TaskSkill by Task ID and Skill ID")
    void shouldFindByTaskIdAndSkillId() {
        TaskSkill ts = new TaskSkill(testTask, testSkill1, 5);
        taskSkillRepository.saveAndFlush(ts);

        Optional<TaskSkill> found = taskSkillRepository.findByTaskIdAndSkillId(testTask.getId(), testSkill1.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getMinimumProficiency()).isEqualTo(5);
    }

    @Test
    @DisplayName("Should return empty when TaskSkill not found by Task ID and Skill ID")
    void shouldReturnEmptyWhenNotFound() {
        Optional<TaskSkill> found = taskSkillRepository.findByTaskIdAndSkillId(testTask.getId(), 99999L);
        assertThat(found).isEmpty();
    }

    @Test
    @DisplayName("Should check existsByTaskIdAndSkillId correctly")
    void shouldCheckExistsByTaskIdAndSkillId() {
        TaskSkill ts = new TaskSkill(testTask, testSkill1, 3);
        taskSkillRepository.saveAndFlush(ts);

        assertThat(taskSkillRepository.existsByTaskIdAndSkillId(testTask.getId(), testSkill1.getId())).isTrue();
        assertThat(taskSkillRepository.existsByTaskIdAndSkillId(testTask.getId(), testSkill2.getId())).isFalse();
    }

    @Test
    @DisplayName("Should enforce unique constraint on (task_id, skill_id)")
    void shouldEnforceUniqueConstraint() {
        TaskSkill ts1 = new TaskSkill(testTask, testSkill1, 3);
        taskSkillRepository.saveAndFlush(ts1);

        TaskSkill ts2 = new TaskSkill(testTask, testSkill1, 4);
        assertThatThrownBy(() -> taskSkillRepository.saveAndFlush(ts2))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Should delete all TaskSkills by Task ID")
    void shouldDeleteByTaskId() {
        TaskSkill ts1 = new TaskSkill(testTask, testSkill1, 3);
        TaskSkill ts2 = new TaskSkill(testTask, testSkill2, 2);
        taskSkillRepository.saveAndFlush(ts1);
        taskSkillRepository.saveAndFlush(ts2);

        taskSkillRepository.deleteByTaskId(testTask.getId());
        taskSkillRepository.flush();

        List<TaskSkill> remaining = taskSkillRepository.findByTaskId(testTask.getId());
        assertThat(remaining).isEmpty();
    }

    @Test
    @DisplayName("Should find TaskSkills by a collection of Task IDs")
    void shouldFindByTaskIdIn() {
        Task task2 = new Task("Task 2", "Desc 2", TaskStatus.TODO, TaskPriority.MEDIUM, 4, LocalDate.now());
        task2 = taskRepository.saveAndFlush(task2);

        TaskSkill ts1 = taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill1, 3));
        TaskSkill ts2 = taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill2, 4));
        TaskSkill ts3 = taskSkillRepository.saveAndFlush(new TaskSkill(task2, testSkill1, 2));

        List<TaskSkill> result = taskSkillRepository.findByTaskIdIn(List.of(testTask.getId(), task2.getId()));
        assertThat(result).hasSize(3);

        List<TaskSkill> singleResult = taskSkillRepository.findByTaskIdIn(List.of(task2.getId()));
        assertThat(singleResult).hasSize(1);
        assertThat(singleResult.get(0).getId()).isEqualTo(ts3.getId());

        List<TaskSkill> emptyResult = taskSkillRepository.findByTaskIdIn(List.of());
        assertThat(emptyResult).isEmpty();
    }
}
