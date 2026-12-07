package com.taskmatch.task.dto;

import java.util.Objects;

public class TaskSkillMatchDetailResponse {

    private Long skillId;
    private String skillName;
    private Integer requiredProficiency;
    private Integer employeeProficiency;
    private SkillMatchStatus status;
    private Integer proficiencyGap;

    public TaskSkillMatchDetailResponse() {
    }

    public TaskSkillMatchDetailResponse(Long skillId,
                                        String skillName,
                                        Integer requiredProficiency,
                                        Integer employeeProficiency,
                                        SkillMatchStatus status,
                                        Integer proficiencyGap) {
        this.skillId = skillId;
        this.skillName = skillName;
        this.requiredProficiency = requiredProficiency;
        this.employeeProficiency = employeeProficiency;
        this.status = status;
        this.proficiencyGap = proficiencyGap;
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

    public Integer getRequiredProficiency() {
        return requiredProficiency;
    }

    public void setRequiredProficiency(Integer requiredProficiency) {
        this.requiredProficiency = requiredProficiency;
    }

    public Integer getEmployeeProficiency() {
        return employeeProficiency;
    }

    public void setEmployeeProficiency(Integer employeeProficiency) {
        this.employeeProficiency = employeeProficiency;
    }

    public SkillMatchStatus getStatus() {
        return status;
    }

    public void setStatus(SkillMatchStatus status) {
        this.status = status;
    }

    public Integer getProficiencyGap() {
        return proficiencyGap;
    }

    public void setProficiencyGap(Integer proficiencyGap) {
        this.proficiencyGap = proficiencyGap;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TaskSkillMatchDetailResponse that = (TaskSkillMatchDetailResponse) o;
        return Objects.equals(skillId, that.skillId) &&
                Objects.equals(skillName, that.skillName) &&
                Objects.equals(requiredProficiency, that.requiredProficiency) &&
                Objects.equals(employeeProficiency, that.employeeProficiency) &&
                status == that.status &&
                Objects.equals(proficiencyGap, that.proficiencyGap);
    }

    @Override
    public int hashCode() {
        return Objects.hash(skillId, skillName, requiredProficiency, employeeProficiency, status, proficiencyGap);
    }

    @Override
    public String toString() {
        return "TaskSkillMatchDetailResponse{" +
                "skillId=" + skillId +
                ", skillName='" + skillName + '\'' +
                ", requiredProficiency=" + requiredProficiency +
                ", employeeProficiency=" + employeeProficiency +
                ", status=" + status +
                ", proficiencyGap=" + proficiencyGap +
                '}';
    }
}
