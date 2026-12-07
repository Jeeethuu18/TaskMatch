package com.taskmatch.analytics.dto;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable analytics representation of candidate job applications and recruitment pipeline stages.
 */
public class ApplicationAnalytics {

    private final long totalApplications;
    private final long appliedCount;
    private final long underReviewCount;
    private final long shortlistedCount;
    private final long rejectedCount;
    private final long acceptedCount;
    private final long withdrawnCount;
    private final Map<String, Long> countByStatus;
    private final double averageApplicationsPerJob;

    public ApplicationAnalytics(long totalApplications,
                                long appliedCount,
                                long underReviewCount,
                                long shortlistedCount,
                                long rejectedCount,
                                long acceptedCount,
                                long withdrawnCount,
                                Map<String, Long> countByStatus,
                                double averageApplicationsPerJob) {
        this.totalApplications = totalApplications;
        this.appliedCount = appliedCount;
        this.underReviewCount = underReviewCount;
        this.shortlistedCount = shortlistedCount;
        this.rejectedCount = rejectedCount;
        this.acceptedCount = acceptedCount;
        this.withdrawnCount = withdrawnCount;
        this.countByStatus = countByStatus != null ? Map.copyOf(countByStatus) : Collections.emptyMap();
        this.averageApplicationsPerJob = averageApplicationsPerJob;
    }

    public static ApplicationAnalytics empty() {
        return new ApplicationAnalytics(0, 0, 0, 0, 0, 0, 0, Collections.emptyMap(), 0.0);
    }

    public long getTotalApplications() {
        return totalApplications;
    }

    public long getAppliedCount() {
        return appliedCount;
    }

    public long getUnderReviewCount() {
        return underReviewCount;
    }

    public long getShortlistedCount() {
        return shortlistedCount;
    }

    public long getRejectedCount() {
        return rejectedCount;
    }

    public long getAcceptedCount() {
        return acceptedCount;
    }

    public long getWithdrawnCount() {
        return withdrawnCount;
    }

    public Map<String, Long> getCountByStatus() {
        return countByStatus;
    }

    public double getAverageApplicationsPerJob() {
        return averageApplicationsPerJob;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ApplicationAnalytics that)) return false;
        return totalApplications == that.totalApplications
                && appliedCount == that.appliedCount
                && underReviewCount == that.underReviewCount
                && shortlistedCount == that.shortlistedCount
                && rejectedCount == that.rejectedCount
                && acceptedCount == that.acceptedCount
                && withdrawnCount == that.withdrawnCount
                && Double.compare(that.averageApplicationsPerJob, averageApplicationsPerJob) == 0
                && Objects.equals(countByStatus, that.countByStatus);
    }

    @Override
    public int hashCode() {
        return Objects.hash(totalApplications, appliedCount, underReviewCount, shortlistedCount,
                rejectedCount, acceptedCount, withdrawnCount, countByStatus, averageApplicationsPerJob);
    }

    @Override
    public String toString() {
        return "ApplicationAnalytics{" +
                "totalApplications=" + totalApplications +
                ", appliedCount=" + appliedCount +
                ", underReviewCount=" + underReviewCount +
                ", shortlistedCount=" + shortlistedCount +
                ", rejectedCount=" + rejectedCount +
                ", acceptedCount=" + acceptedCount +
                ", withdrawnCount=" + withdrawnCount +
                ", countByStatus=" + countByStatus +
                ", averageApplicationsPerJob=" + averageApplicationsPerJob +
                '}';
    }
}
