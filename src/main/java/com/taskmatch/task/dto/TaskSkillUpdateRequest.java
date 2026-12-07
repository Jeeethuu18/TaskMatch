package com.taskmatch.task.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class TaskSkillUpdateRequest {

    @NotNull(message = "Minimum proficiency is required")
    @Min(value = 1, message = "Minimum proficiency must be at least 1")
    @Max(value = 5, message = "Minimum proficiency must be at most 5")
    private Integer minimumProficiency;

    public TaskSkillUpdateRequest() {
    }

    public TaskSkillUpdateRequest(Integer minimumProficiency) {
        this.minimumProficiency = minimumProficiency;
    }

    public Integer getMinimumProficiency() {
        return minimumProficiency;
    }

    public void setMinimumProficiency(Integer minimumProficiency) {
        this.minimumProficiency = minimumProficiency;
    }
}
