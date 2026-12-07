package com.taskmatch.team;

import java.util.Objects;

/**
 * Immutable aggregated availability metrics for a selected project team.
 */
public class TeamAvailabilitySummary {

    private final int availableMemberCount;
    private final int limitedMemberCount;
    private final int unavailableMemberCount;
    private final int overCapacityMemberCount;
    private final double availabilityScore;

    public TeamAvailabilitySummary(int availableMemberCount,
                                   int limitedMemberCount,
                                   int unavailableMemberCount,
                                   int overCapacityMemberCount,
                                   double availabilityScore) {
        this.availableMemberCount = availableMemberCount;
        this.limitedMemberCount = limitedMemberCount;
        this.unavailableMemberCount = unavailableMemberCount;
        this.overCapacityMemberCount = overCapacityMemberCount;
        this.availabilityScore = availabilityScore;
    }

    public static TeamAvailabilitySummary empty() {
        return new TeamAvailabilitySummary(0, 0, 0, 0, 0.0);
    }

    public int getAvailableMemberCount() {
        return availableMemberCount;
    }

    public int getLimitedMemberCount() {
        return limitedMemberCount;
    }

    public int getUnavailableMemberCount() {
        return unavailableMemberCount;
    }

    public int getOverCapacityMemberCount() {
        return overCapacityMemberCount;
    }

    public double getAvailabilityScore() {
        return availabilityScore;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TeamAvailabilitySummary that)) return false;
        return availableMemberCount == that.availableMemberCount
                && limitedMemberCount == that.limitedMemberCount
                && unavailableMemberCount == that.unavailableMemberCount
                && overCapacityMemberCount == that.overCapacityMemberCount
                && Double.compare(that.availabilityScore, availabilityScore) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(availableMemberCount, limitedMemberCount, unavailableMemberCount,
                overCapacityMemberCount, availabilityScore);
    }

    @Override
    public String toString() {
        return "TeamAvailabilitySummary{" +
                "availableMemberCount=" + availableMemberCount +
                ", limitedMemberCount=" + limitedMemberCount +
                ", unavailableMemberCount=" + unavailableMemberCount +
                ", overCapacityMemberCount=" + overCapacityMemberCount +
                ", availabilityScore=" + availabilityScore +
                '}';
    }
}
