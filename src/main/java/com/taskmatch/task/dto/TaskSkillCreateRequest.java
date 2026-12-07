package com.taskmatch.task.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class TaskSkillCreateRequest {

    @NotNull(message = "Skill ID is required")
    private Long skillId;

    @NotNull(message = "Minimum proficiency is required")
    @Min(value = 1, message = "Minimum proficiency must be at least 1")
    @Max(value = 5, message = "Minimum proficiency must be at most 5")
    private Integer minimumProficiency;

    public TaskSkillCreateRequest() {
    }

    public TaskSkillCreateRequest(Long skillId, Integer minimumProficiency) {
        this.skillId = skillId;
        this.minimumProficiency = minimumProficiency;
    }

    public Long getSkillId() {
        return skillId;
    }

    public void setSkillId(Long skillId) {
        this.skillId = skillId;
    }

    public Integer getMinimumProficiency() {
        return minimumProficiency;
    }

    public void setMinimumProficiency(Integer minimumProficiency) {
        this.minimumProficiency = minimumProficiency;
    }
}
