package com.taskmatch.team;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable evaluation result representing the collective skill coverage and composition
 * of a proposed project team.
 */
public class TeamCompositionEvaluation {

    private final Long projectId;
    private final int proposedTeamSize;
    private final int eligibleTeamSize;
    private final Integer requestedTeamSize;
    private final boolean teamSizeSatisfied;
    private final int requiredSkillCount;
    private final int coveredSkillCount;
    private final int missingSkillCount;
    private final double skillCoveragePercentage;
    private final TeamCompositionStatus compositionStatus;
    private final List<String> coveredSkills;
    private final List<String> missingSkills;
    private final List<SkillContribution> skillContributions;
    private final List<TeamCompositionMemberContext> teamMembers;
    private final List<Long> proposedEmployeeIds;
    private final List<Long> eligibleEmployeeIds;
    private final List<Long> ineligibleEmployeeIds;
    private final String summary;

    public TeamCompositionEvaluation(Long projectId,
                                     int proposedTeamSize,
                                     int eligibleTeamSize,
                                     Integer requestedTeamSize,
                                     boolean teamSizeSatisfied,
                                     int requiredSkillCount,
                                     int coveredSkillCount,
                                     int missingSkillCount,
                                     double skillCoveragePercentage,
                                     TeamCompositionStatus compositionStatus,
                                     List<String> coveredSkills,
                                     List<String> missingSkills,
                                     List<SkillContribution> skillContributions,
                                     List<TeamCompositionMemberContext> teamMembers,
                                     List<Long> proposedEmployeeIds,
                                     List<Long> eligibleEmployeeIds,
                                     List<Long> ineligibleEmployeeIds,
                                     String summary) {
        this.projectId = Objects.requireNonNull(projectId, "projectId cannot be null");
        this.proposedTeamSize = proposedTeamSize;
        this.eligibleTeamSize = eligibleTeamSize;
        this.requestedTeamSize = requestedTeamSize;
        this.teamSizeSatisfied = teamSizeSatisfied;
        this.requiredSkillCount = requiredSkillCount;
        this.coveredSkillCount = coveredSkillCount;
        this.missingSkillCount = missingSkillCount;
        this.skillCoveragePercentage = skillCoveragePercentage;
        this.compositionStatus = Objects.requireNonNull(compositionStatus, "compositionStatus cannot be null");
        this.coveredSkills = coveredSkills != null ? List.copyOf(coveredSkills) : Collections.emptyList();
        this.missingSkills = missingSkills != null ? List.copyOf(missingSkills) : Collections.emptyList();
        this.skillContributions = skillContributions != null ? List.copyOf(skillContributions) : Collections.emptyList();
        this.teamMembers = teamMembers != null ? List.copyOf(teamMembers) : Collections.emptyList();
        this.proposedEmployeeIds = proposedEmployeeIds != null ? List.copyOf(proposedEmployeeIds) : Collections.emptyList();
        this.eligibleEmployeeIds = eligibleEmployeeIds != null ? List.copyOf(eligibleEmployeeIds) : Collections.emptyList();
        this.ineligibleEmployeeIds = ineligibleEmployeeIds != null ? List.copyOf(ineligibleEmployeeIds) : Collections.emptyList();
        this.summary = summary;
    }

    public Long getProjectId() {
        return projectId;
    }

    public int getProposedTeamSize() {
        return proposedTeamSize;
    }

    public int getEligibleTeamSize() {
        return eligibleTeamSize;
    }

    public Integer getRequestedTeamSize() {
        return requestedTeamSize;
    }

    public boolean isTeamSizeSatisfied() {
        return teamSizeSatisfied;
    }

    public int getRequiredSkillCount() {
        return requiredSkillCount;
    }

    public int getCoveredSkillCount() {
        return coveredSkillCount;
    }

    public int getMissingSkillCount() {
        return missingSkillCount;
    }

    public double getSkillCoveragePercentage() {
        return skillCoveragePercentage;
    }

    public TeamCompositionStatus getCompositionStatus() {
        return compositionStatus;
    }

    public List<String> getCoveredSkills() {
        return coveredSkills;
    }

    public List<String> getMissingSkills() {
        return missingSkills;
    }

    public List<SkillContribution> getSkillContributions() {
        return skillContributions;
    }

    public List<TeamCompositionMemberContext> getTeamMembers() {
        return teamMembers;
    }

    public List<Long> getProposedEmployeeIds() {
        return proposedEmployeeIds;
    }

    public List<Long> getEligibleEmployeeIds() {
        return eligibleEmployeeIds;
    }

    public List<Long> getIneligibleEmployeeIds() {
        return ineligibleEmployeeIds;
    }

    public String getSummary() {
        return summary;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TeamCompositionEvaluation that)) return false;
        return proposedTeamSize == that.proposedTeamSize
                && eligibleTeamSize == that.eligibleTeamSize
                && teamSizeSatisfied == that.teamSizeSatisfied
                && requiredSkillCount == that.requiredSkillCount
                && coveredSkillCount == that.coveredSkillCount
                && missingSkillCount == that.missingSkillCount
                && Double.compare(that.skillCoveragePercentage, skillCoveragePercentage) == 0
                && Objects.equals(projectId, that.projectId)
                && Objects.equals(requestedTeamSize, that.requestedTeamSize)
                && compositionStatus == that.compositionStatus
                && Objects.equals(coveredSkills, that.coveredSkills)
                && Objects.equals(missingSkills, that.missingSkills)
                && Objects.equals(skillContributions, that.skillContributions)
                && Objects.equals(teamMembers, that.teamMembers)
                && Objects.equals(proposedEmployeeIds, that.proposedEmployeeIds)
                && Objects.equals(eligibleEmployeeIds, that.eligibleEmployeeIds)
                && Objects.equals(ineligibleEmployeeIds, that.ineligibleEmployeeIds)
                && Objects.equals(summary, that.summary);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, proposedTeamSize, eligibleTeamSize, requestedTeamSize,
                teamSizeSatisfied, requiredSkillCount, coveredSkillCount, missingSkillCount,
                skillCoveragePercentage, compositionStatus, coveredSkills, missingSkills,
                skillContributions, teamMembers, proposedEmployeeIds, eligibleEmployeeIds,
                ineligibleEmployeeIds, summary);
    }

    @Override
    public String toString() {
        return "TeamCompositionEvaluation{" +
                "projectId=" + projectId +
                ", proposedTeamSize=" + proposedTeamSize +
                ", eligibleTeamSize=" + eligibleTeamSize +
                ", requestedTeamSize=" + requestedTeamSize +
                ", teamSizeSatisfied=" + teamSizeSatisfied +
                ", requiredSkillCount=" + requiredSkillCount +
                ", coveredSkillCount=" + coveredSkillCount +
                ", missingSkillCount=" + missingSkillCount +
                ", skillCoveragePercentage=" + skillCoveragePercentage +
                ", compositionStatus=" + compositionStatus +
                ", coveredSkills=" + coveredSkills +
                ", missingSkills=" + missingSkills +
                ", skillContributions=" + skillContributions +
                ", teamMembers=" + teamMembers +
                ", proposedEmployeeIds=" + proposedEmployeeIds +
                ", eligibleEmployeeIds=" + eligibleEmployeeIds +
                ", ineligibleEmployeeIds=" + ineligibleEmployeeIds +
                ", summary='" + summary + '\'' +
                '}';
    }
}
