package com.taskmatch.analytics.dto;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable analytics representation of job postings and their publication lifecycle statuses.
 */
public class JobAnalytics {

    private final long totalJobs;
    private final long openJobs;
    private final long closedJobs;
    private final long draftJobs;
    private final Map<String, Long> countByStatus;

    public JobAnalytics(long totalJobs,
                        long openJobs,
                        long closedJobs,
                        long draftJobs,
                        Map<String, Long> countByStatus) {
        this.totalJobs = totalJobs;
        this.openJobs = openJobs;
        this.closedJobs = closedJobs;
        this.draftJobs = draftJobs;
        this.countByStatus = countByStatus != null ? Map.copyOf(countByStatus) : Collections.emptyMap();
    }

    public static JobAnalytics empty() {
        return new JobAnalytics(0, 0, 0, 0, Collections.emptyMap());
    }

    public long getTotalJobs() {
        return totalJobs;
    }

    public long getOpenJobs() {
        return openJobs;
    }

    public long getClosedJobs() {
        return closedJobs;
    }

    public long getDraftJobs() {
        return draftJobs;
    }

    public Map<String, Long> getCountByStatus() {
        return countByStatus;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof JobAnalytics that)) return false;
        return totalJobs == that.totalJobs
                && openJobs == that.openJobs
                && closedJobs == that.closedJobs
                && draftJobs == that.draftJobs
                && Objects.equals(countByStatus, that.countByStatus);
    }

    @Override
    public int hashCode() {
        return Objects.hash(totalJobs, openJobs, closedJobs, draftJobs, countByStatus);
    }

    @Override
    public String toString() {
        return "JobAnalytics{" +
                "totalJobs=" + totalJobs +
                ", openJobs=" + openJobs +
                ", closedJobs=" + closedJobs +
                ", draftJobs=" + draftJobs +
                ", countByStatus=" + countByStatus +
                '}';
    }
}
