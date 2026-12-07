package com.taskmatch.team;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable result representation of a workload-aware, skill-optimized team selection execution.
 */
public class TeamSelectionResult {

    private final Long projectId;
    private final int requestedTeamSize;
    private final int selectedTeamSize;
    private final TeamSelectionStatus selectionStatus;
    private final double optimizationScore;
    private final double skillCoveragePercentage;
    private final int coveredSkillCount;
    private final int requiredSkillCount;
    private final int missingSkillCount;
    private final List<String> missingSkills;
    private final List<TeamSelectionMember> selectedEmployees;
    private final List<SkillContribution> skillContributions;
    private final TeamWorkloadSummary workloadSummary;
    private final TeamAvailabilitySummary availabilitySummary;
    private final int evaluatedTeamCount;
    private final String explanation;

    public TeamSelectionResult(Long projectId,
                               int requestedTeamSize,
                               int selectedTeamSize,
                               TeamSelectionStatus selectionStatus,
                               double optimizationScore,
                               double skillCoveragePercentage,
                               int coveredSkillCount,
                               int requiredSkillCount,
                               int missingSkillCount,
                               List<String> missingSkills,
                               List<TeamSelectionMember> selectedEmployees,
                               List<SkillContribution> skillContributions,
                               TeamWorkloadSummary workloadSummary,
                               TeamAvailabilitySummary availabilitySummary,
                               int evaluatedTeamCount,
                               String explanation) {
        this.projectId = projectId;
        this.requestedTeamSize = requestedTeamSize;
        this.selectedTeamSize = selectedTeamSize;
        this.selectionStatus = Objects.requireNonNull(selectionStatus, "selectionStatus cannot be null");
        this.optimizationScore = optimizationScore;
        this.skillCoveragePercentage = skillCoveragePercentage;
        this.coveredSkillCount = coveredSkillCount;
        this.requiredSkillCount = requiredSkillCount;
        this.missingSkillCount = missingSkillCount;
        this.missingSkills = missingSkills != null ? List.copyOf(missingSkills) : Collections.emptyList();
        this.selectedEmployees = selectedEmployees != null ? List.copyOf(selectedEmployees) : Collections.emptyList();
        this.skillContributions = skillContributions != null ? List.copyOf(skillContributions) : Collections.emptyList();
        this.workloadSummary = workloadSummary != null ? workloadSummary : TeamWorkloadSummary.empty();
        this.availabilitySummary = availabilitySummary != null ? availabilitySummary : TeamAvailabilitySummary.empty();
        this.evaluatedTeamCount = evaluatedTeamCount;
        this.explanation = explanation != null ? explanation : "";
    }

    public static TeamSelectionResult noEligibleEmployees(Long projectId, int requestedTeamSize, String explanation) {
        return new TeamSelectionResult(
                projectId,
                requestedTeamSize,
                0,
                TeamSelectionStatus.NO_ELIGIBLE_EMPLOYEES,
                0.0,
                0.0,
                0,
                0,
                0,
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                TeamWorkloadSummary.empty(),
                TeamAvailabilitySummary.empty(),
                0,
                explanation
        );
    }

    public static TeamSelectionResult insufficientCandidates(Long projectId, int requestedTeamSize, int availableCount, String explanation) {
        return new TeamSelectionResult(
                projectId,
                requestedTeamSize,
                0,
                TeamSelectionStatus.INSUFFICIENT_CANDIDATES,
                0.0,
                0.0,
                0,
                0,
                0,
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                TeamWorkloadSummary.empty(),
                TeamAvailabilitySummary.empty(),
                0,
                explanation
        );
    }

    public Long getProjectId() {
        return projectId;
    }

    public int getRequestedTeamSize() {
        return requestedTeamSize;
    }

    public int getSelectedTeamSize() {
        return selectedTeamSize;
    }

    public TeamSelectionStatus getSelectionStatus() {
        return selectionStatus;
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

    public int getRequiredSkillCount() {
        return requiredSkillCount;
    }

    public int getMissingSkillCount() {
        return missingSkillCount;
    }

    public List<String> getMissingSkills() {
        return missingSkills;
    }

    public List<TeamSelectionMember> getSelectedEmployees() {
        return selectedEmployees;
    }

    public List<SkillContribution> getSkillContributions() {
        return skillContributions;
    }

    public TeamWorkloadSummary getWorkloadSummary() {
        return workloadSummary;
    }

    public TeamAvailabilitySummary getAvailabilitySummary() {
        return availabilitySummary;
    }

    public int getEvaluatedTeamCount() {
        return evaluatedTeamCount;
    }

    public String getExplanation() {
        return explanation;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TeamSelectionResult that)) return false;
        return requestedTeamSize == that.requestedTeamSize
                && selectedTeamSize == that.selectedTeamSize
                && Double.compare(that.optimizationScore, optimizationScore) == 0
                && Double.compare(that.skillCoveragePercentage, skillCoveragePercentage) == 0
                && coveredSkillCount == that.coveredSkillCount
                && requiredSkillCount == that.requiredSkillCount
                && missingSkillCount == that.missingSkillCount
                && evaluatedTeamCount == that.evaluatedTeamCount
                && Objects.equals(projectId, that.projectId)
                && selectionStatus == that.selectionStatus
                && Objects.equals(missingSkills, that.missingSkills)
                && Objects.equals(selectedEmployees, that.selectedEmployees)
                && Objects.equals(skillContributions, that.skillContributions)
                && Objects.equals(workloadSummary, that.workloadSummary)
                && Objects.equals(availabilitySummary, that.availabilitySummary)
                && Objects.equals(explanation, that.explanation);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, requestedTeamSize, selectedTeamSize, selectionStatus,
                optimizationScore, skillCoveragePercentage, coveredSkillCount, requiredSkillCount,
                missingSkillCount, missingSkills, selectedEmployees, skillContributions,
                workloadSummary, availabilitySummary, evaluatedTeamCount, explanation);
    }

    @Override
    public String toString() {
        return "TeamSelectionResult{" +
                "projectId=" + projectId +
                ", requestedTeamSize=" + requestedTeamSize +
                ", selectedTeamSize=" + selectedTeamSize +
                ", selectionStatus=" + selectionStatus +
                ", optimizationScore=" + optimizationScore +
                ", skillCoveragePercentage=" + skillCoveragePercentage +
                ", coveredSkillCount=" + coveredSkillCount +
                ", requiredSkillCount=" + requiredSkillCount +
                ", missingSkillCount=" + missingSkillCount +
                ", missingSkills=" + missingSkills +
                ", selectedEmployees=" + selectedEmployees +
                ", skillContributions=" + skillContributions +
                ", workloadSummary=" + workloadSummary +
                ", availabilitySummary=" + availabilitySummary +
                ", evaluatedTeamCount=" + evaluatedTeamCount +
                ", explanation='" + explanation + '\'' +
                '}';
    }
}
