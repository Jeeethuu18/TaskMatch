package com.taskmatch.task.service;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.dto.TaskSkillResponse;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TaskSkillService {

    private final TaskRepository taskRepository;
    private final SkillRepository skillRepository;
    private final TaskSkillRepository taskSkillRepository;

    public TaskSkillService(TaskRepository taskRepository,
                            SkillRepository skillRepository,
                            TaskSkillRepository taskSkillRepository) {
        this.taskRepository = taskRepository;
        this.skillRepository = skillRepository;
        this.taskSkillRepository = taskSkillRepository;
    }

    @Transactional
    public TaskSkillResponse addTaskSkill(Long taskId, Long skillId, Integer minimumProficiency) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (skillId == null) {
            throw new IllegalArgumentException("Skill ID must not be null");
        }
        validateProficiency(minimumProficiency);

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));

        Skill skill = skillRepository.findById(skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found with ID: " + skillId));

        if (taskSkillRepository.existsByTaskIdAndSkillId(taskId, skillId)) {
            throw new IllegalStateException("Skill is already required for this task");
        }

        TaskSkill taskSkill = new TaskSkill(task, skill, minimumProficiency);
        TaskSkill saved = taskSkillRepository.save(taskSkill);
        return TaskSkillResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<TaskSkillResponse> getSkillsByTask(Long taskId) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (!taskRepository.existsById(taskId)) {
            throw new ResourceNotFoundException("Task not found with ID: " + taskId);
        }
        return taskSkillRepository.findByTaskId(taskId).stream()
                .map(TaskSkillResponse::from)
                .toList();
    }

    @Transactional
    public TaskSkillResponse updateTaskSkill(Long taskId, Long skillId, Integer minimumProficiency) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (skillId == null) {
            throw new IllegalArgumentException("Skill ID must not be null");
        }
        validateProficiency(minimumProficiency);

        if (!taskRepository.existsById(taskId)) {
            throw new ResourceNotFoundException("Task not found with ID: " + taskId);
        }

        TaskSkill taskSkill = taskSkillRepository.findByTaskIdAndSkillId(taskId, skillId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Required skill not found for task ID: " + taskId + " and skill ID: " + skillId
                ));

        taskSkill.setMinimumProficiency(minimumProficiency);
        TaskSkill updated = taskSkillRepository.save(taskSkill);
        return TaskSkillResponse.from(updated);
    }

    @Transactional
    public void removeTaskSkill(Long taskId, Long skillId) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (skillId == null) {
            throw new IllegalArgumentException("Skill ID must not be null");
        }

        if (!taskRepository.existsById(taskId)) {
            throw new ResourceNotFoundException("Task not found with ID: " + taskId);
        }

        TaskSkill taskSkill = taskSkillRepository.findByTaskIdAndSkillId(taskId, skillId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Required skill not found for task ID: " + taskId + " and skill ID: " + skillId
                ));

        taskSkillRepository.delete(taskSkill);
    }

    private void validateProficiency(Integer proficiency) {
        if (proficiency == null || proficiency < 1 || proficiency > 5) {
            throw new IllegalArgumentException("Minimum proficiency must be between 1 and 5");
        }
    }
}
