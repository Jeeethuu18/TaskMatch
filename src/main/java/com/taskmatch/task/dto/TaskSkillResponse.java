package com.taskmatch.task.dto;

import com.taskmatch.task.entity.TaskSkill;

import java.time.LocalDateTime;

public class TaskSkillResponse {

    private Long id;
    private Long taskId;
    private Long skillId;
    private String skillName;
    private Integer minimumProficiency;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public TaskSkillResponse() {
    }

    public TaskSkillResponse(Long id, Long taskId, Long skillId, String skillName,
                             Integer minimumProficiency, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.taskId = taskId;
        this.skillId = skillId;
        this.skillName = skillName;
        this.minimumProficiency = minimumProficiency;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static TaskSkillResponse from(TaskSkill taskSkill) {
        if (taskSkill == null) {
            return null;
        }
        return new TaskSkillResponse(
                taskSkill.getId(),
                taskSkill.getTask() != null ? taskSkill.getTask().getId() : null,
                taskSkill.getSkill() != null ? taskSkill.getSkill().getId() : null,
                taskSkill.getSkill() != null ? taskSkill.getSkill().getName() : null,
                taskSkill.getMinimumProficiency(),
                taskSkill.getCreatedAt(),
                taskSkill.getUpdatedAt()
        );
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public Long getSkillId() {
        return skillId;
    }

    public void setSkillId(Long skillId) {
        this.skillId = skillId;
    }

    public String getSkillName() {
        return skillName;
    }

    public void setSkillName(String skillName) {
        this.skillName = skillName;
    }

    public Integer getMinimumProficiency() {
        return minimumProficiency;
    }

    public void setMinimumProficiency(Integer minimumProficiency) {
        this.minimumProficiency = minimumProficiency;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
