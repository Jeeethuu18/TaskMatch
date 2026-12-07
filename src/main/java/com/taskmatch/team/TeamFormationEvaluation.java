package com.taskmatch.team;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable evaluation response representing the suitability, aggregate skill coverage,
 * and capacity metrics of potential team members for a project.
 */
public final class TeamFormationEvaluation {

    private final Long projectId;
    private final int eligibleCandidateCount;
    private final int requestedTeamSize;
    private final boolean sufficientCandidates;
    private final int requiredSkillCount;
    private final int coveredSkillCount;
    private final double skillCoveragePercentage;
    private final double averageCandidateExperience;
    private final double averageCandidateUtilization;
    private final List<TeamFormationCandidate> candidates;

    public TeamFormationEvaluation(
            Long projectId,
            int eligibleCandidateCount,
            int requestedTeamSize,
            boolean sufficientCandidates,
            int requiredSkillCount,
            int coveredSkillCount,
            double skillCoveragePercentage,
            double averageCandidateExperience,
            double averageCandidateUtilization,
            List<TeamFormationCandidate> candidates) {
        this.projectId = Objects.requireNonNull(projectId, "projectId cannot be null");
        if (eligibleCandidateCount < 0) {
            throw new IllegalArgumentException("eligibleCandidateCount cannot be negative: " + eligibleCandidateCount);
        }
        if (requestedTeamSize < 0) {
            throw new IllegalArgumentException("requestedTeamSize cannot be negative: " + requestedTeamSize);
        }
        if (requiredSkillCount < 0) {
            throw new IllegalArgumentException("requiredSkillCount cannot be negative: " + requiredSkillCount);
        }
        if (coveredSkillCount < 0) {
            throw new IllegalArgumentException("coveredSkillCount cannot be negative: " + coveredSkillCount);
        }
        if (skillCoveragePercentage < 0.0) {
            throw new IllegalArgumentException("skillCoveragePercentage cannot be negative: " + skillCoveragePercentage);
        }
        if (averageCandidateExperience < 0.0) {
            throw new IllegalArgumentException("averageCandidateExperience cannot be negative: " + averageCandidateExperience);
        }
        if (averageCandidateUtilization < 0.0) {
            throw new IllegalArgumentException("averageCandidateUtilization cannot be negative: " + averageCandidateUtilization);
        }

        this.eligibleCandidateCount = eligibleCandidateCount;
        this.requestedTeamSize = requestedTeamSize;
        this.sufficientCandidates = sufficientCandidates;
        this.requiredSkillCount = requiredSkillCount;
        this.coveredSkillCount = coveredSkillCount;
        this.skillCoveragePercentage = skillCoveragePercentage;
        this.averageCandidateExperience = averageCandidateExperience;
        this.averageCandidateUtilization = averageCandidateUtilization;
        this.candidates = candidates != null ? List.copyOf(candidates) : Collections.emptyList();
    }

    public Long getProjectId() {
        return projectId;
    }

    public int getEligibleCandidateCount() {
        return eligibleCandidateCount;
    }

    public int getRequestedTeamSize() {
        return requestedTeamSize;
    }

    public boolean isSufficientCandidates() {
        return sufficientCandidates;
    }

    public int getRequiredSkillCount() {
        return requiredSkillCount;
    }

    public int getCoveredSkillCount() {
        return coveredSkillCount;
    }

    public double getSkillCoveragePercentage() {
        return skillCoveragePercentage;
    }

    public double getAverageCandidateExperience() {
        return averageCandidateExperience;
    }

    public double getAverageCandidateUtilization() {
        return averageCandidateUtilization;
    }

    public List<TeamFormationCandidate> getCandidates() {
        return candidates;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TeamFormationEvaluation that)) return false;
        return eligibleCandidateCount == that.eligibleCandidateCount
                && requestedTeamSize == that.requestedTeamSize
                && sufficientCandidates == that.sufficientCandidates
                && requiredSkillCount == that.requiredSkillCount
                && coveredSkillCount == that.coveredSkillCount
                && Double.compare(that.skillCoveragePercentage, skillCoveragePercentage) == 0
                && Double.compare(that.averageCandidateExperience, averageCandidateExperience) == 0
                && Double.compare(that.averageCandidateUtilization, averageCandidateUtilization) == 0
                && Objects.equals(projectId, that.projectId)
                && Objects.equals(candidates, that.candidates);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                projectId, eligibleCandidateCount, requestedTeamSize, sufficientCandidates,
                requiredSkillCount, coveredSkillCount, skillCoveragePercentage,
                averageCandidateExperience, averageCandidateUtilization, candidates
        );
    }

    @Override
    public String toString() {
        return "TeamFormationEvaluation{" +
                "projectId=" + projectId +
                ", eligibleCandidateCount=" + eligibleCandidateCount +
                ", requestedTeamSize=" + requestedTeamSize +
                ", sufficientCandidates=" + sufficientCandidates +
                ", requiredSkillCount=" + requiredSkillCount +
                ", coveredSkillCount=" + coveredSkillCount +
                ", skillCoveragePercentage=" + skillCoveragePercentage +
                ", averageCandidateExperience=" + averageCandidateExperience +
                ", averageCandidateUtilization=" + averageCandidateUtilization +
                ", candidates=" + candidates +
                '}';
    }
}
