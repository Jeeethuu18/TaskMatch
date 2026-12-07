package com.taskmatch.team;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Request payload containing the criteria for evaluating potential project team formations.
 */
public class TeamFormationRequest {

    private Long projectId;
    private Set<Long> requiredSkillIds;
    private Map<Long, Integer> requiredSkillProficiencies;
    private Double minimumExperienceYears;
    private Integer requestedTeamSize;

    public TeamFormationRequest() {
        this.requiredSkillIds = new HashSet<>();
        this.requiredSkillProficiencies = Collections.emptyMap();
    }

    @JsonCreator
    public TeamFormationRequest(
            @JsonProperty("projectId") Long projectId,
            @JsonProperty("requiredSkillIds") Set<Long> requiredSkillIds,
            @JsonProperty("requiredSkillProficiencies") Map<Long, Integer> requiredSkillProficiencies,
            @JsonProperty("minimumExperienceYears") Double minimumExperienceYears,
            @JsonProperty("requestedTeamSize") Integer requestedTeamSize) {
        this.projectId = projectId;
        this.requiredSkillIds = requiredSkillIds != null ? new HashSet<>(requiredSkillIds) : new HashSet<>();
        this.requiredSkillProficiencies = requiredSkillProficiencies != null ? Map.copyOf(requiredSkillProficiencies) : Collections.emptyMap();
        this.minimumExperienceYears = minimumExperienceYears;
        this.requestedTeamSize = requestedTeamSize;
    }

    public void validate() {
        if (requestedTeamSize != null && requestedTeamSize <= 0) {
            throw new IllegalArgumentException("Requested team size must be positive: " + requestedTeamSize);
        }
        if (minimumExperienceYears != null && minimumExperienceYears < 0.0) {
            throw new IllegalArgumentException("Minimum experience years must be non-negative: " + minimumExperienceYears);
        }
        if (requiredSkillProficiencies != null) {
            for (Map.Entry<Long, Integer> entry : requiredSkillProficiencies.entrySet()) {
                Integer prof = entry.getValue();
                if (prof == null || prof < 1 || prof > 5) {
                    throw new IllegalArgumentException("Skill proficiency must be between 1 and 5: " + prof);
                }
            }
        }
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public Set<Long> getRequiredSkillIds() {
        return requiredSkillIds != null ? Collections.unmodifiableSet(requiredSkillIds) : Collections.emptySet();
    }

    public void setRequiredSkillIds(Set<Long> requiredSkillIds) {
        this.requiredSkillIds = requiredSkillIds != null ? new HashSet<>(requiredSkillIds) : new HashSet<>();
    }

    public Map<Long, Integer> getRequiredSkillProficiencies() {
        return requiredSkillProficiencies != null ? Collections.unmodifiableMap(requiredSkillProficiencies) : Collections.emptyMap();
    }

    public void setRequiredSkillProficiencies(Map<Long, Integer> requiredSkillProficiencies) {
        this.requiredSkillProficiencies = requiredSkillProficiencies != null ? Map.copyOf(requiredSkillProficiencies) : Collections.emptyMap();
    }

    public Double getMinimumExperienceYears() {
        return minimumExperienceYears;
    }

    public void setMinimumExperienceYears(Double minimumExperienceYears) {
        this.minimumExperienceYears = minimumExperienceYears;
    }

    public Integer getRequestedTeamSize() {
        return requestedTeamSize;
    }

    public void setRequestedTeamSize(Integer requestedTeamSize) {
        this.requestedTeamSize = requestedTeamSize;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TeamFormationRequest that)) return false;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(requiredSkillIds, that.requiredSkillIds)
                && Objects.equals(requiredSkillProficiencies, that.requiredSkillProficiencies)
                && Objects.equals(minimumExperienceYears, that.minimumExperienceYears)
                && Objects.equals(requestedTeamSize, that.requestedTeamSize);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, requiredSkillIds, requiredSkillProficiencies, minimumExperienceYears, requestedTeamSize);
    }

    @Override
    public String toString() {
        return "TeamFormationRequest{" +
                "projectId=" + projectId +
                ", requiredSkillIds=" + requiredSkillIds +
                ", requiredSkillProficiencies=" + requiredSkillProficiencies +
                ", minimumExperienceYears=" + minimumExperienceYears +
                ", requestedTeamSize=" + requestedTeamSize +
                '}';
    }
}
