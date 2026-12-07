package com.taskmatch.user.dto;

import com.taskmatch.user.UserSkill;

import java.time.LocalDateTime;

public class UserSkillResponse {

    private Long id;
    private Long userId;
    private Long skillId;
    private String skillName;
    private Integer proficiency;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public UserSkillResponse() {
    }

    public UserSkillResponse(Long id, Long userId, Long skillId, String skillName,
                             Integer proficiency, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.userId = userId;
        this.skillId = skillId;
        this.skillName = skillName;
        this.proficiency = proficiency;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static UserSkillResponse from(UserSkill userSkill) {
        if (userSkill == null) {
            return null;
        }
        return new UserSkillResponse(
                userSkill.getId(),
                userSkill.getUser() != null ? userSkill.getUser().getId() : null,
                userSkill.getSkill() != null ? userSkill.getSkill().getId() : null,
                userSkill.getSkill() != null ? userSkill.getSkill().getName() : null,
                userSkill.getProficiency(),
                userSkill.getCreatedAt(),
                userSkill.getUpdatedAt()
        );
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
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

    public Integer getProficiency() {
        return proficiency;
    }

    public void setProficiency(Integer proficiency) {
        this.proficiency = proficiency;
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
