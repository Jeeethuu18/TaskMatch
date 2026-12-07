package com.taskmatch.team;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Request payload containing the proposed team members and criteria for evaluating
 * project team composition and skill coverage.
 */
public class TeamCompositionRequest {

    private Long projectId;
    private List<Long> proposedEmployeeIds;
    private Integer requestedTeamSize;
    private Set<Long> requiredSkillIds;
    private Map<Long, Integer> requiredSkillProficiencies;

    public TeamCompositionRequest() {
        this.proposedEmployeeIds = new ArrayList<>();
        this.requiredSkillIds = new HashSet<>();
        this.requiredSkillProficiencies = Collections.emptyMap();
    }

    public TeamCompositionRequest(Long projectId, List<Long> proposedEmployeeIds) {
        this(projectId, proposedEmployeeIds, null, null, null);
    }

    public TeamCompositionRequest(Long projectId, List<Long> proposedEmployeeIds, Integer requestedTeamSize) {
        this(projectId, proposedEmployeeIds, requestedTeamSize, null, null);
    }

    @JsonCreator
    public TeamCompositionRequest(
            @JsonProperty("projectId") Long projectId,
            @JsonProperty("proposedEmployeeIds") List<Long> proposedEmployeeIds,
            @JsonProperty("requestedTeamSize") Integer requestedTeamSize,
            @JsonProperty("requiredSkillIds") Set<Long> requiredSkillIds,
            @JsonProperty("requiredSkillProficiencies") Map<Long, Integer> requiredSkillProficiencies) {
        this.projectId = projectId;
        this.proposedEmployeeIds = proposedEmployeeIds != null ? new ArrayList<>(proposedEmployeeIds) : new ArrayList<>();
        this.requestedTeamSize = requestedTeamSize;
        this.requiredSkillIds = requiredSkillIds != null ? new HashSet<>(requiredSkillIds) : new HashSet<>();
        this.requiredSkillProficiencies = requiredSkillProficiencies != null ? Map.copyOf(requiredSkillProficiencies) : Collections.emptyMap();
    }

    /**
     * Validates that the request conforms to required format and business constraints.
     * Throws {@link IllegalArgumentException} if validation fails.
     */
    public void validate() {
        if (projectId != null && projectId <= 0) {
            throw new IllegalArgumentException("Project ID must be positive: " + projectId);
        }
        if (proposedEmployeeIds == null || proposedEmployeeIds.isEmpty()) {
            throw new IllegalArgumentException("Proposed employee IDs must not be null or empty");
        }
        Set<Long> seen = new HashSet<>();
        for (Long id : proposedEmployeeIds) {
            if (id == null || id <= 0) {
                throw new IllegalArgumentException("Employee ID must be positive: " + id);
            }
            if (!seen.add(id)) {
                throw new IllegalArgumentException("Proposed employee IDs must not contain duplicates: " + id);
            }
        }
        if (requestedTeamSize != null && requestedTeamSize <= 0) {
            throw new IllegalArgumentException("Requested team size must be positive: " + requestedTeamSize);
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

    public List<Long> getProposedEmployeeIds() {
        return proposedEmployeeIds != null ? Collections.unmodifiableList(proposedEmployeeIds) : Collections.emptyList();
    }

    public void setProposedEmployeeIds(List<Long> proposedEmployeeIds) {
        this.proposedEmployeeIds = proposedEmployeeIds != null ? new ArrayList<>(proposedEmployeeIds) : new ArrayList<>();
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

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TeamCompositionRequest that)) return false;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(proposedEmployeeIds, that.proposedEmployeeIds)
                && Objects.equals(requestedTeamSize, that.requestedTeamSize)
                && Objects.equals(requiredSkillIds, that.requiredSkillIds)
                && Objects.equals(requiredSkillProficiencies, that.requiredSkillProficiencies);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, proposedEmployeeIds, requestedTeamSize, requiredSkillIds, requiredSkillProficiencies);
    }

    @Override
    public String toString() {
        return "TeamCompositionRequest{" +
                "projectId=" + projectId +
                ", proposedEmployeeIds=" + proposedEmployeeIds +
                ", requestedTeamSize=" + requestedTeamSize +
                ", requiredSkillIds=" + requiredSkillIds +
                ", requiredSkillProficiencies=" + requiredSkillProficiencies +
                '}';
    }
}
