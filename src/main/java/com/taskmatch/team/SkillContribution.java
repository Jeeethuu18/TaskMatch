package com.taskmatch.team;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable DTO representing team-level contribution towards a project-required skill.
 * Identifies which team members collectively satisfy the required proficiency.
 */
public class SkillContribution {

    private final Long skillId;
    private final String skillName;
    private final Integer requiredProficiency;
    private final boolean covered;
    private final List<Long> contributingEmployeeIds;

    public SkillContribution(Long skillId,
                             String skillName,
                             Integer requiredProficiency,
                             boolean covered,
                             List<Long> contributingEmployeeIds) {
        this.skillId = Objects.requireNonNull(skillId, "skillId cannot be null");
        this.skillName = skillName != null ? skillName : "Unknown";
        this.requiredProficiency = requiredProficiency != null ? requiredProficiency : 1;
        this.covered = covered;
        this.contributingEmployeeIds = contributingEmployeeIds != null
                ? List.copyOf(contributingEmployeeIds)
                : Collections.emptyList();
    }

    public Long getSkillId() {
        return skillId;
    }

    public String getSkillName() {
        return skillName;
    }

    public Integer getRequiredProficiency() {
        return requiredProficiency;
    }

    public boolean isCovered() {
        return covered;
    }

    public List<Long> getContributingEmployeeIds() {
        return contributingEmployeeIds;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SkillContribution that)) return false;
        return covered == that.covered
                && Objects.equals(skillId, that.skillId)
                && Objects.equals(skillName, that.skillName)
                && Objects.equals(requiredProficiency, that.requiredProficiency)
                && Objects.equals(contributingEmployeeIds, that.contributingEmployeeIds);
    }

    @Override
    public int hashCode() {
        return Objects.hash(skillId, skillName, requiredProficiency, covered, contributingEmployeeIds);
    }

    @Override
    public String toString() {
        return "SkillContribution{" +
                "skillId=" + skillId +
                ", skillName='" + skillName + '\'' +
                ", requiredProficiency=" + requiredProficiency +
                ", covered=" + covered +
                ", contributingEmployeeIds=" + contributingEmployeeIds +
                '}';
    }
}
