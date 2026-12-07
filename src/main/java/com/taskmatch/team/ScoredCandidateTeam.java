package com.taskmatch.team;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Internal representation of a candidate team evaluated during deterministic optimization.
 */
public class ScoredCandidateTeam {

    private final List<TeamSelectionMember> members;
    private final List<Long> sortedEmployeeIds;
    private final double optimizationScore;
    private final double skillCoveragePercentage;
    private final int coveredSkillCount;
    private final double workloadScore;
    private final double availabilityScore;
    private final TeamWorkloadSummary workloadSummary;
    private final TeamAvailabilitySummary availabilitySummary;
    private final int evaluatedTeamCount;

    public ScoredCandidateTeam(List<TeamSelectionMember> members,
                               double optimizationScore,
                               double skillCoveragePercentage,
                               int coveredSkillCount,
                               double workloadScore,
                               double availabilityScore,
                               TeamWorkloadSummary workloadSummary,
                               TeamAvailabilitySummary availabilitySummary) {
        this(members, optimizationScore, skillCoveragePercentage, coveredSkillCount,
                workloadScore, availabilityScore, workloadSummary, availabilitySummary, 1);
    }

    public ScoredCandidateTeam(List<TeamSelectionMember> members,
                               double optimizationScore,
                               double skillCoveragePercentage,
                               int coveredSkillCount,
                               double workloadScore,
                               double availabilityScore,
                               TeamWorkloadSummary workloadSummary,
                               TeamAvailabilitySummary availabilitySummary,
                               int evaluatedTeamCount) {
        this.members = members != null ? List.copyOf(members) : Collections.emptyList();
        this.sortedEmployeeIds = this.members.stream()
                .map(TeamSelectionMember::getEmployeeId)
                .sorted()
                .toList();
        this.optimizationScore = optimizationScore;
        this.skillCoveragePercentage = skillCoveragePercentage;
        this.coveredSkillCount = coveredSkillCount;
        this.workloadScore = workloadScore;
        this.availabilityScore = availabilityScore;
        this.workloadSummary = workloadSummary != null ? workloadSummary : TeamWorkloadSummary.empty();
        this.availabilitySummary = availabilitySummary != null ? availabilitySummary : TeamAvailabilitySummary.empty();
        this.evaluatedTeamCount = evaluatedTeamCount;
    }

    public int getEvaluatedTeamCount() {
        return evaluatedTeamCount;
    }

    public List<TeamSelectionMember> getMembers() {
        return members;
    }

    public List<Long> getSortedEmployeeIds() {
        return sortedEmployeeIds;
    }

    public double getOptimizationScore() {
        return optimizationScore;
    }

    public double getSkillCoveragePercentage() {
        return skillCoveragePercentage;
    }

    public int getCoveredSkillCount() {
        return coveredSkillCount;
    }

    public double getWorkloadScore() {
        return workloadScore;
    }

    public double getAvailabilityScore() {
        return availabilityScore;
    }

    public TeamWorkloadSummary getWorkloadSummary() {
        return workloadSummary;
    }

    public TeamAvailabilitySummary getAvailabilitySummary() {
        return availabilitySummary;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ScoredCandidateTeam that)) return false;
        return Double.compare(that.optimizationScore, optimizationScore) == 0
                && Double.compare(that.skillCoveragePercentage, skillCoveragePercentage) == 0
                && coveredSkillCount == that.coveredSkillCount
                && Double.compare(that.workloadScore, workloadScore) == 0
                && Double.compare(that.availabilityScore, availabilityScore) == 0
                && Objects.equals(members, that.members)
                && Objects.equals(sortedEmployeeIds, that.sortedEmployeeIds)
                && Objects.equals(workloadSummary, that.workloadSummary)
                && Objects.equals(availabilitySummary, that.availabilitySummary);
    }

    @Override
    public int hashCode() {
        return Objects.hash(members, sortedEmployeeIds, optimizationScore, skillCoveragePercentage,
                coveredSkillCount, workloadScore, availabilityScore, workloadSummary, availabilitySummary);
    }

    @Override
    public String toString() {
        return "ScoredCandidateTeam{" +
                "sortedEmployeeIds=" + sortedEmployeeIds +
                ", optimizationScore=" + optimizationScore +
                ", skillCoveragePercentage=" + skillCoveragePercentage +
                ", coveredSkillCount=" + coveredSkillCount +
                ", workloadScore=" + workloadScore +
                ", availabilityScore=" + availabilityScore +
                '}';
    }
}
