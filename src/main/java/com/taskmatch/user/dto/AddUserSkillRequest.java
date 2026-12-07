package com.taskmatch.user.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class AddUserSkillRequest {

    @NotNull(message = "Skill ID is required")
    private Long skillId;

    @Min(value = 1, message = "Proficiency must be between 1 and 5")
    @Max(value = 5, message = "Proficiency must be between 1 and 5")
    private Integer proficiency = 1;

    public AddUserSkillRequest() {
    }

    public AddUserSkillRequest(Long skillId) {
        this.skillId = skillId;
        this.proficiency = 1;
    }

    public AddUserSkillRequest(Long skillId, Integer proficiency) {
        this.skillId = skillId;
        this.proficiency = (proficiency != null) ? proficiency : 1;
    }

    public Long getSkillId() {
        return skillId;
    }

    public void setSkillId(Long skillId) {
        this.skillId = skillId;
    }

    public Integer getProficiency() {
        return proficiency != null ? proficiency : 1;
    }

    public void setProficiency(Integer proficiency) {
        this.proficiency = (proficiency != null) ? proficiency : 1;
    }
}
