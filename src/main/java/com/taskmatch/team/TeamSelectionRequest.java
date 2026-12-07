package com.taskmatch.team;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Request payload containing criteria and constraints for automated, workload-aware team selection.
 */
public class TeamSelectionRequest {

    public static final int DEFAULT_MAX_CANDIDATES_TO_EVALUATE = 100;
    public static final int MAX_SUPPORTED_TEAM_SIZE = 100;

    private Long projectId;
    private Integer requestedTeamSize;
    private Set<Long> requiredSkillIds;
    private Map<Long, Integer> requiredSkillProficiencies;
    private Integer maximumCandidatesToEvaluate;

    public TeamSelectionRequest() {
        this.requiredSkillIds = new HashSet<>();
        this.requiredSkillProficiencies = Collections.emptyMap();
        this.maximumCandidatesToEvaluate = DEFAULT_MAX_CANDIDATES_TO_EVALUATE;
    }

    public TeamSelectionRequest(Long projectId, Integer requestedTeamSize) {
        this(projectId, requestedTeamSize, null, null, DEFAULT_MAX_CANDIDATES_TO_EVALUATE);
    }

    public TeamSelectionRequest(Long projectId, Integer requestedTeamSize, Set<Long> requiredSkillIds, Map<Long, Integer> requiredSkillProficiencies) {
        this(projectId, requestedTeamSize, requiredSkillIds, requiredSkillProficiencies, DEFAULT_MAX_CANDIDATES_TO_EVALUATE);
    }

    @JsonCreator
    public TeamSelectionRequest(
            @JsonProperty("projectId") Long projectId,
            @JsonProperty("requestedTeamSize") Integer requestedTeamSize,
            @JsonProperty("requiredSkillIds") Set<Long> requiredSkillIds,
            @JsonProperty("requiredSkillProficiencies") Map<Long, Integer> requiredSkillProficiencies,
            @JsonProperty("maximumCandidatesToEvaluate") Integer maximumCandidatesToEvaluate) {
        this.projectId = projectId;
        this.requestedTeamSize = requestedTeamSize;
        this.requiredSkillIds = requiredSkillIds != null ? new HashSet<>(requiredSkillIds) : new HashSet<>();
        this.requiredSkillProficiencies = requiredSkillProficiencies != null ? Map.copyOf(requiredSkillProficiencies) : Collections.emptyMap();
        this.maximumCandidatesToEvaluate = maximumCandidatesToEvaluate;
    }

    /**
     * Validates input criteria and constraints.
     * Throws {@link IllegalArgumentException} if any field violates required domain rules.
     */
    public void validate() {
        if (projectId != null && projectId <= 0) {
            throw new IllegalArgumentException("Project ID must be positive: " + projectId);
        }
        if (requestedTeamSize == null || requestedTeamSize <= 0) {
            throw new IllegalArgumentException("Requested team size must be positive: " + requestedTeamSize);
        }
        if (requestedTeamSize > MAX_SUPPORTED_TEAM_SIZE) {
            throw new IllegalArgumentException("Requested team size exceeds maximum allowed (" + MAX_SUPPORTED_TEAM_SIZE + "): " + requestedTeamSize);
        }
        if (requiredSkillIds != null) {
            for (Long sId : requiredSkillIds) {
                if (sId == null || sId <= 0) {
                    throw new IllegalArgumentException("Skill ID must be positive: " + sId);
                }
            }
        }
        if (requiredSkillProficiencies != null) {
            for (Map.Entry<Long, Integer> entry : requiredSkillProficiencies.entrySet()) {
                Integer prof = entry.getValue();
                if (prof == null || prof < 1 || prof > 5) {
                    throw new IllegalArgumentException("Skill proficiency must be between 1 and 5: " + prof);
                }
            }
        }
        if (maximumCandidatesToEvaluate != null && maximumCandidatesToEvaluate <= 0) {
            throw new IllegalArgumentException("Maximum candidates to evaluate must be positive: " + maximumCandidatesToEvaluate);
        }
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public Integer getRequestedTeamSize() {
        return requestedTeamSize;
    }

    public void setRequestedTeamSize(Integer requestedTeamSize) {
        this.requestedTeamSize = requestedTeamSize;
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

    public Integer getMaximumCandidatesToEvaluate() {
        return maximumCandidatesToEvaluate != null ? maximumCandidatesToEvaluate : DEFAULT_MAX_CANDIDATES_TO_EVALUATE;
    }

    public void setMaximumCandidatesToEvaluate(Integer maximumCandidatesToEvaluate) {
        this.maximumCandidatesToEvaluate = maximumCandidatesToEvaluate;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TeamSelectionRequest that)) return false;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(requestedTeamSize, that.requestedTeamSize)
                && Objects.equals(requiredSkillIds, that.requiredSkillIds)
                && Objects.equals(requiredSkillProficiencies, that.requiredSkillProficiencies)
                && Objects.equals(maximumCandidatesToEvaluate, that.maximumCandidatesToEvaluate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, requestedTeamSize, requiredSkillIds, requiredSkillProficiencies, maximumCandidatesToEvaluate);
    }

    @Override
    public String toString() {
        return "TeamSelectionRequest{" +
                "projectId=" + projectId +
                ", requestedTeamSize=" + requestedTeamSize +
                ", requiredSkillIds=" + requiredSkillIds +
                ", requiredSkillProficiencies=" + requiredSkillProficiencies +
                ", maximumCandidatesToEvaluate=" + maximumCandidatesToEvaluate +
                '}';
    }
}
