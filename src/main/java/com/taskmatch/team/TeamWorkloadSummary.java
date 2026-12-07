package com.taskmatch.team;

import java.util.Objects;

/**
 * Immutable aggregated workload and capacity metrics for a selected project team.
 */
public class TeamWorkloadSummary {

    private final double totalWorkloadHours;
    private final double totalCapacityHours;
    private final double totalAvailableCapacityHours;
    private final double averageUtilizationPercentage;
    private final double maximumUtilizationPercentage;
    private final int overCapacityMemberCount;
    private final int unavailableMemberCount;

    public TeamWorkloadSummary(double totalWorkloadHours,
                               double totalCapacityHours,
                               double totalAvailableCapacityHours,
                               double averageUtilizationPercentage,
                               double maximumUtilizationPercentage,
                               int overCapacityMemberCount,
                               int unavailableMemberCount) {
        this.totalWorkloadHours = totalWorkloadHours;
        this.totalCapacityHours = totalCapacityHours;
        this.totalAvailableCapacityHours = totalAvailableCapacityHours;
        this.averageUtilizationPercentage = averageUtilizationPercentage;
        this.maximumUtilizationPercentage = maximumUtilizationPercentage;
        this.overCapacityMemberCount = overCapacityMemberCount;
        this.unavailableMemberCount = unavailableMemberCount;
    }

    public static TeamWorkloadSummary empty() {
        return new TeamWorkloadSummary(0.0, 0.0, 0.0, 0.0, 0.0, 0, 0);
    }

    public double getTotalWorkloadHours() {
        return totalWorkloadHours;
    }

    public double getTotalCapacityHours() {
        return totalCapacityHours;
    }

    public double getTotalAvailableCapacityHours() {
        return totalAvailableCapacityHours;
    }

    public double getAverageUtilizationPercentage() {
        return averageUtilizationPercentage;
    }

    public double getMaximumUtilizationPercentage() {
        return maximumUtilizationPercentage;
    }

    public int getOverCapacityMemberCount() {
        return overCapacityMemberCount;
    }

    public int getUnavailableMemberCount() {
        return unavailableMemberCount;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TeamWorkloadSummary that)) return false;
        return Double.compare(that.totalWorkloadHours, totalWorkloadHours) == 0
                && Double.compare(that.totalCapacityHours, totalCapacityHours) == 0
                && Double.compare(that.totalAvailableCapacityHours, totalAvailableCapacityHours) == 0
                && Double.compare(that.averageUtilizationPercentage, averageUtilizationPercentage) == 0
                && Double.compare(that.maximumUtilizationPercentage, maximumUtilizationPercentage) == 0
                && overCapacityMemberCount == that.overCapacityMemberCount
                && unavailableMemberCount == that.unavailableMemberCount;
    }

    @Override
    public int hashCode() {
        return Objects.hash(totalWorkloadHours, totalCapacityHours, totalAvailableCapacityHours,
                averageUtilizationPercentage, maximumUtilizationPercentage, overCapacityMemberCount, unavailableMemberCount);
    }

    @Override
    public String toString() {
        return "TeamWorkloadSummary{" +
                "totalWorkloadHours=" + totalWorkloadHours +
                ", totalCapacityHours=" + totalCapacityHours +
                ", totalAvailableCapacityHours=" + totalAvailableCapacityHours +
                ", averageUtilizationPercentage=" + averageUtilizationPercentage +
                ", maximumUtilizationPercentage=" + maximumUtilizationPercentage +
                ", overCapacityMemberCount=" + overCapacityMemberCount +
                ", unavailableMemberCount=" + unavailableMemberCount +
                '}';
    }
}
