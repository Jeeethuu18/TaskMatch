package com.taskmatch.team;

import com.taskmatch.workload.AvailabilityStatus;
import com.taskmatch.workload.CapacityStatus;
import com.taskmatch.workload.EmployeeWorkloadCapacityService;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/**
 * Scoring and evaluation policy for workload-aware, skill-optimized team selection.
 * Balances skill coverage (60%), workload health (25%), and availability (15%),
 * and provides deterministic tie-breaking for team comparisons.
 */
@Component
public class TeamSelectionScoringPolicy {

    public static final double SKILL_COVERAGE_WEIGHT = 0.60;
    public static final double WORKLOAD_WEIGHT = 0.25;
    public static final double AVAILABILITY_WEIGHT = 0.15;

    public static final double SCORE_AVAILABLE = 100.0;
    public static final double SCORE_LIMITED = 60.0;
    public static final double SCORE_UNAVAILABLE = 20.0;
    public static final double SCORE_OVER_CAPACITY = 0.0;

    /**
     * Calculates the collective skill coverage percentage (0.0 - 100.0).
     * If there are no required skills, returns 100.0.
     */
    public double calculateSkillCoveragePercentage(int coveredSkillCount, int requiredSkillCount) {
        if (requiredSkillCount <= 0) {
            return 100.0;
        }
        double percentage = ((double) coveredSkillCount / requiredSkillCount) * 100.0;
        return EmployeeWorkloadCapacityService.roundToOneDecimal(percentage);
    }

    /**
     * Calculates an individual member's workload health score (0.0 - 100.0).
     * Rewards lower utilization and penalizes at-capacity / over-capacity.
     */
    public double calculateMemberWorkloadScore(double utilizationPercentage, CapacityStatus capacityStatus) {
        if (capacityStatus == CapacityStatus.OVER_CAPACITY || utilizationPercentage > 100.0) {
            return 0.0;
        }
        if (capacityStatus == CapacityStatus.AT_CAPACITY || utilizationPercentage >= 100.0) {
            return 20.0;
        }
        // Healthy range (0% - 99.9%): score decreases as utilization increases
        double score = Math.max(0.0, 100.0 - utilizationPercentage);
        return EmployeeWorkloadCapacityService.roundToOneDecimal(score);
    }

    /**
     * Calculates the collective workload health score for a team of members (0.0 - 100.0).
     */
    public double calculateTeamWorkloadScore(List<TeamSelectionMember> members) {
        if (members == null || members.isEmpty()) {
            return 0.0;
        }
        double totalMemberScore = 0.0;
        for (TeamSelectionMember member : members) {
            totalMemberScore += calculateMemberWorkloadScore(member.getUtilizationPercentage(), member.getCapacityStatus());
        }
        return EmployeeWorkloadCapacityService.roundToOneDecimal(totalMemberScore / members.size());
    }

    /**
     * Calculates an individual member's availability score based on the priority order:
     * AVAILABLE (100.0) > LIMITED (60.0) > UNAVAILABLE (20.0) > OVER_CAPACITY (0.0).
     */
    public double calculateMemberAvailabilityScore(AvailabilityStatus status) {
        if (status == null) {
            return SCORE_AVAILABLE;
        }
        return switch (status) {
            case AVAILABLE -> SCORE_AVAILABLE;
            case LIMITED -> SCORE_LIMITED;
            case UNAVAILABLE -> SCORE_UNAVAILABLE;
            case OVER_CAPACITY -> SCORE_OVER_CAPACITY;
        };
    }

    /**
     * Calculates the collective availability score for a team of members (0.0 - 100.0).
     */
    public double calculateTeamAvailabilityScore(List<TeamSelectionMember> members) {
        if (members == null || members.isEmpty()) {
            return 0.0;
        }
        double totalScore = 0.0;
        for (TeamSelectionMember member : members) {
            totalScore += calculateMemberAvailabilityScore(member.getAvailabilityStatus());
        }
        return EmployeeWorkloadCapacityService.roundToOneDecimal(totalScore / members.size());
    }

    /**
     * Computes the combined optimization score (0.0 - 100.0) using 60/25/15 weighting:
     * OptimizationScore = (0.60 * SkillCoverage) + (0.25 * WorkloadHealth) + (0.15 * Availability)
     */
    public double calculateOptimizationScore(double skillCoveragePercentage, double workloadScore, double availabilityScore) {
        double combined = (SKILL_COVERAGE_WEIGHT * skillCoveragePercentage)
                + (WORKLOAD_WEIGHT * workloadScore)
                + (AVAILABILITY_WEIGHT * availabilityScore);
        return EmployeeWorkloadCapacityService.roundToOneDecimal(combined);
    }

    /**
     * Builds an aggregated {@link TeamWorkloadSummary} from the team's selected members.
     */
    public TeamWorkloadSummary buildWorkloadSummary(List<TeamSelectionMember> members) {
        if (members == null || members.isEmpty()) {
            return TeamWorkloadSummary.empty();
        }

        double totalWorkload = 0.0;
        double totalCapacity = 0.0;
        double totalAvailableCapacity = 0.0;
        double totalUtilization = 0.0;
        double maxUtilization = 0.0;
        int overCapacityCount = 0;
        int unavailableCount = 0;

        for (TeamSelectionMember m : members) {
            totalWorkload += m.getWorkloadHours();
            totalCapacity += m.getCapacityHours();
            totalAvailableCapacity += m.getAvailableCapacityHours();
            totalUtilization += m.getUtilizationPercentage();
            if (m.getUtilizationPercentage() > maxUtilization) {
                maxUtilization = m.getUtilizationPercentage();
            }
            if (m.getCapacityStatus() == CapacityStatus.OVER_CAPACITY || m.getUtilizationPercentage() > 100.0) {
                overCapacityCount++;
            }
            if (m.getAvailabilityStatus() == AvailabilityStatus.UNAVAILABLE
                    || m.getAvailabilityStatus() == AvailabilityStatus.OVER_CAPACITY) {
                unavailableCount++;
            }
        }

        double avgUtilization = EmployeeWorkloadCapacityService.roundToOneDecimal(totalUtilization / members.size());
        totalWorkload = EmployeeWorkloadCapacityService.roundToOneDecimal(totalWorkload);
        totalCapacity = EmployeeWorkloadCapacityService.roundToOneDecimal(totalCapacity);
        totalAvailableCapacity = EmployeeWorkloadCapacityService.roundToOneDecimal(totalAvailableCapacity);
        maxUtilization = EmployeeWorkloadCapacityService.roundToOneDecimal(maxUtilization);

        return new TeamWorkloadSummary(
                totalWorkload,
                totalCapacity,
                totalAvailableCapacity,
                avgUtilization,
                maxUtilization,
                overCapacityCount,
                unavailableCount
        );
    }

    /**
     * Builds an aggregated {@link TeamAvailabilitySummary} from the team's selected members.
     */
    public TeamAvailabilitySummary buildAvailabilitySummary(List<TeamSelectionMember> members) {
        if (members == null || members.isEmpty()) {
            return TeamAvailabilitySummary.empty();
        }

        int availableCount = 0;
        int limitedCount = 0;
        int unavailableCount = 0;
        int overCapacityCount = 0;

        for (TeamSelectionMember m : members) {
            AvailabilityStatus status = m.getAvailabilityStatus() != null ? m.getAvailabilityStatus() : AvailabilityStatus.AVAILABLE;
            switch (status) {
                case AVAILABLE -> availableCount++;
                case LIMITED -> limitedCount++;
                case UNAVAILABLE -> unavailableCount++;
                case OVER_CAPACITY -> overCapacityCount++;
            }
        }

        double availabilityScore = calculateTeamAvailabilityScore(members);

        return new TeamAvailabilitySummary(
                availableCount,
                limitedCount,
                unavailableCount,
                overCapacityCount,
                availabilityScore
        );
    }

    /**
     * Deterministic team comparator enforcing the 6-tier precedence order:
     * 1. Higher combined optimization score
     * 2. Higher skill coverage percentage
     * 3. Higher total available capacity hours
     * 4. Lower average utilization percentage
     * 5. Higher availability score
     * 6. Lower maximum utilization percentage
     * 7. Lexicographically smaller sorted employee ID list
     */
    public Comparator<ScoredCandidateTeam> teamComparator() {
        return (t1, t2) -> {
            // 1. Combined optimization score (descending)
            int c = Double.compare(t2.getOptimizationScore(), t1.getOptimizationScore());
            if (c != 0) return c;

            // 2. Skill coverage percentage (descending)
            c = Double.compare(t2.getSkillCoveragePercentage(), t1.getSkillCoveragePercentage());
            if (c != 0) return c;

            // 3. Total available capacity hours (descending)
            c = Double.compare(t2.getWorkloadSummary().getTotalAvailableCapacityHours(),
                    t1.getWorkloadSummary().getTotalAvailableCapacityHours());
            if (c != 0) return c;

            // 4. Average utilization percentage (ascending)
            c = Double.compare(t1.getWorkloadSummary().getAverageUtilizationPercentage(),
                    t2.getWorkloadSummary().getAverageUtilizationPercentage());
            if (c != 0) return c;

            // 5. Availability score (descending)
            c = Double.compare(t2.getAvailabilitySummary().getAvailabilityScore(),
                    t1.getAvailabilitySummary().getAvailabilityScore());
            if (c != 0) return c;

            // 6. Maximum utilization percentage (ascending)
            c = Double.compare(t1.getWorkloadSummary().getMaximumUtilizationPercentage(),
                    t2.getWorkloadSummary().getMaximumUtilizationPercentage());
            if (c != 0) return c;

            // 7. Lexicographically smaller sorted employee ID list
            List<Long> ids1 = t1.getSortedEmployeeIds();
            List<Long> ids2 = t2.getSortedEmployeeIds();
            int minLen = Math.min(ids1.size(), ids2.size());
            for (int i = 0; i < minLen; i++) {
                int idComp = Long.compare(ids1.get(i), ids2.get(i));
                if (idComp != 0) return idComp;
            }
            return Integer.compare(ids1.size(), ids2.size());
        };
    }
}
