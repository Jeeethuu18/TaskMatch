package com.taskmatch.task.service;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.dto.TaskSkillResponse;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class TaskSkillServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private TaskSkillRepository taskSkillRepository;

    @InjectMocks
    private TaskSkillService taskSkillService;

    private Task sampleTask;
    private Skill sampleSkill;

    @BeforeEach
    void setUp() {
        sampleTask = new Task("Task 1", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 5, LocalDate.now());
        sampleTask.setId(10L);

        sampleSkill = new Skill("Java 21");
        sampleSkill.setId(20L);
    }

    @Test
    @DisplayName("addTaskSkill should successfully add a skill requirement")
    void shouldAddSkillSuccessfully() {
        when(taskRepository.findById(10L)).thenReturn(Optional.of(sampleTask));
        when(skillRepository.findById(20L)).thenReturn(Optional.of(sampleSkill));
        when(taskSkillRepository.existsByTaskIdAndSkillId(10L, 20L)).thenReturn(false);

        TaskSkill savedSkill = new TaskSkill(sampleTask, sampleSkill, 3);
        savedSkill.setId(1L);
        when(taskSkillRepository.save(any(TaskSkill.class))).thenReturn(savedSkill);

        TaskSkillResponse response = taskSkillService.addTaskSkill(10L, 20L, 3);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getTaskId()).isEqualTo(10L);
        assertThat(response.getSkillId()).isEqualTo(20L);
        assertThat(response.getSkillName()).isEqualTo("Java 21");
        assertThat(response.getMinimumProficiency()).isEqualTo(3);
        verify(taskSkillRepository).save(any(TaskSkill.class));
    }

    @Test
    @DisplayName("addTaskSkill should throw ResourceNotFoundException when Task not found")
    void shouldThrowWhenTaskNotFoundOnAdd() {
        when(taskRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskSkillService.addTaskSkill(999L, 20L, 3))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Task not found with ID: 999");

        verify(taskSkillRepository, never()).save(any());
    }

    @Test
    @DisplayName("addTaskSkill should throw ResourceNotFoundException when Skill not found")
    void shouldThrowWhenSkillNotFoundOnAdd() {
        when(taskRepository.findById(10L)).thenReturn(Optional.of(sampleTask));
        when(skillRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskSkillService.addTaskSkill(10L, 999L, 3))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Skill not found with ID: 999");

        verify(taskSkillRepository, never()).save(any());
    }

    @Test
    @DisplayName("addTaskSkill should throw IllegalStateException when skill is duplicate for task")
    void shouldThrowWhenDuplicateSkillOnAdd() {
        when(taskRepository.findById(10L)).thenReturn(Optional.of(sampleTask));
        when(skillRepository.findById(20L)).thenReturn(Optional.of(sampleSkill));
        when(taskSkillRepository.existsByTaskIdAndSkillId(10L, 20L)).thenReturn(true);

        assertThatThrownBy(() -> taskSkillService.addTaskSkill(10L, 20L, 3))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Skill is already required for this task");

        verify(taskSkillRepository, never()).save(any());
    }

    @Test
    @DisplayName("addTaskSkill should throw IllegalArgumentException when proficiency is below 1")
    void shouldThrowWhenProficiencyBelow1OnAdd() {
        assertThatThrownBy(() -> taskSkillService.addTaskSkill(10L, 20L, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Minimum proficiency must be between 1 and 5");
    }

    @Test
    @DisplayName("addTaskSkill should throw IllegalArgumentException when proficiency is above 5")
    void shouldThrowWhenProficiencyAbove5OnAdd() {
        assertThatThrownBy(() -> taskSkillService.addTaskSkill(10L, 20L, 6))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Minimum proficiency must be between 1 and 5");
    }

    @Test
    @DisplayName("addTaskSkill should throw IllegalArgumentException when proficiency is null")
    void shouldThrowWhenProficiencyNullOnAdd() {
        assertThatThrownBy(() -> taskSkillService.addTaskSkill(10L, 20L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Minimum proficiency must be between 1 and 5");
    }

    @Test
    @DisplayName("getSkillsByTask should return list of skills for task")
    void shouldGetSkillsByTaskSuccessfully() {
        when(taskRepository.existsById(10L)).thenReturn(true);

        TaskSkill ts1 = new TaskSkill(sampleTask, sampleSkill, 3);
        ts1.setId(101L);
        Skill skill2 = new Skill("SQL");
        skill2.setId(21L);
        TaskSkill ts2 = new TaskSkill(sampleTask, skill2, 4);
        ts2.setId(102L);

        when(taskSkillRepository.findByTaskId(10L)).thenReturn(List.of(ts1, ts2));

        List<TaskSkillResponse> responses = taskSkillService.getSkillsByTask(10L);

        assertThat(responses).hasSize(2);
        assertThat(responses).extracting(TaskSkillResponse::getSkillName)
                .containsExactly("Java 21", "SQL");
    }

    @Test
    @DisplayName("getSkillsByTask should return empty list when task has no required skills")
    void shouldReturnEmptyListWhenNoSkills() {
        when(taskRepository.existsById(10L)).thenReturn(true);
        when(taskSkillRepository.findByTaskId(10L)).thenReturn(List.of());

        List<TaskSkillResponse> responses = taskSkillService.getSkillsByTask(10L);

        assertThat(responses).isEmpty();
    }

    @Test
    @DisplayName("getSkillsByTask should throw ResourceNotFoundException when task not found")
    void shouldThrowWhenTaskNotFoundOnGet() {
        when(taskRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> taskSkillService.getSkillsByTask(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Task not found with ID: 999");
    }

    @Test
    @DisplayName("updateTaskSkill should successfully update minimum proficiency")
    void shouldUpdateTaskSkillSuccessfully() {
        when(taskRepository.existsById(10L)).thenReturn(true);

        TaskSkill existing = new TaskSkill(sampleTask, sampleSkill, 2);
        existing.setId(1L);
        when(taskSkillRepository.findByTaskIdAndSkillId(10L, 20L)).thenReturn(Optional.of(existing));
        when(taskSkillRepository.save(existing)).thenReturn(existing);

        TaskSkillResponse response = taskSkillService.updateTaskSkill(10L, 20L, 5);

        assertThat(response).isNotNull();
        assertThat(response.getMinimumProficiency()).isEqualTo(5);
        verify(taskSkillRepository).save(existing);
    }

    @Test
    @DisplayName("updateTaskSkill should throw ResourceNotFoundException when task not found")
    void shouldThrowWhenTaskNotFoundOnUpdate() {
        when(taskRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> taskSkillService.updateTaskSkill(999L, 20L, 3))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Task not found with ID: 999");
    }

    @Test
    @DisplayName("updateTaskSkill should throw ResourceNotFoundException when task skill association not found")
    void shouldThrowWhenAssociationNotFoundOnUpdate() {
        when(taskRepository.existsById(10L)).thenReturn(true);
        when(taskSkillRepository.findByTaskIdAndSkillId(10L, 20L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskSkillService.updateTaskSkill(10L, 20L, 3))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Required skill not found for task ID: 10 and skill ID: 20");
    }

    @Test
    @DisplayName("updateTaskSkill should throw IllegalArgumentException when proficiency is invalid")
    void shouldThrowWhenProficiencyInvalidOnUpdate() {
        assertThatThrownBy(() -> taskSkillService.updateTaskSkill(10L, 20L, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Minimum proficiency must be between 1 and 5");
    }

    @Test
    @DisplayName("removeTaskSkill should successfully remove skill requirement")
    void shouldRemoveTaskSkillSuccessfully() {
        when(taskRepository.existsById(10L)).thenReturn(true);

        TaskSkill existing = new TaskSkill(sampleTask, sampleSkill, 2);
        existing.setId(1L);
        when(taskSkillRepository.findByTaskIdAndSkillId(10L, 20L)).thenReturn(Optional.of(existing));

        taskSkillService.removeTaskSkill(10L, 20L);

        verify(taskSkillRepository).delete(existing);
    }

    @Test
    @DisplayName("removeTaskSkill should throw ResourceNotFoundException when task not found")
    void shouldThrowWhenTaskNotFoundOnRemove() {
        when(taskRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> taskSkillService.removeTaskSkill(999L, 20L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Task not found with ID: 999");
    }

    @Test
    @DisplayName("removeTaskSkill should throw ResourceNotFoundException when association not found")
    void shouldThrowWhenAssociationNotFoundOnRemove() {
        when(taskRepository.existsById(10L)).thenReturn(true);
        when(taskSkillRepository.findByTaskIdAndSkillId(10L, 20L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskSkillService.removeTaskSkill(10L, 20L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Required skill not found for task ID: 10 and skill ID: 20");
    }
}
