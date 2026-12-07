package com.taskmatch.user.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class UpdateUserSkillRequest {

    @NotNull(message = "Proficiency is required")
    @Min(value = 1, message = "Proficiency must be between 1 and 5")
    @Max(value = 5, message = "Proficiency must be between 1 and 5")
    private Integer proficiency;

    public UpdateUserSkillRequest() {
    }

    public UpdateUserSkillRequest(Integer proficiency) {
        this.proficiency = proficiency;
    }

    public Integer getProficiency() {
        return proficiency;
    }

    public void setProficiency(Integer proficiency) {
        this.proficiency = proficiency;
    }
}
