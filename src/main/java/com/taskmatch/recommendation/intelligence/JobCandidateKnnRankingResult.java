package com.taskmatch.recommendation.intelligence;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable result returned by {@link JobCandidateKnnRecommendationService}.
 * Encapsulates job ID, requested K, total evaluated candidate count before K truncation,
 * similarity metric name, and the ranked candidate list.
 */
public final class JobCandidateKnnRankingResult {

    private final Long jobId;
    private final int requestedK;
    private final int totalEvaluated;
    private final String metricName;
    private final List<JobCandidateKnnRecommendation> rankedCandidates;

    public JobCandidateKnnRankingResult(
            Long jobId,
            int requestedK,
            int totalEvaluated,
            String metricName,
            List<JobCandidateKnnRecommendation> rankedCandidates) {
        this.jobId = Objects.requireNonNull(jobId, "jobId cannot be null");
        if (requestedK <= 0) {
            throw new IllegalArgumentException("requestedK must be positive: " + requestedK);
        }
        if (totalEvaluated < 0) {
            throw new IllegalArgumentException("totalEvaluated cannot be negative: " + totalEvaluated);
        }
        if (metricName == null || metricName.isBlank()) {
            throw new IllegalArgumentException("metricName cannot be null or blank");
        }
        this.requestedK = requestedK;
        this.totalEvaluated = totalEvaluated;
        this.metricName = metricName;
        this.rankedCandidates = rankedCandidates != null ? List.copyOf(rankedCandidates) : Collections.emptyList();
    }

    public Long getJobId() {
        return jobId;
    }

    public int getRequestedK() {
        return requestedK;
    }

    public int getTotalEvaluated() {
        return totalEvaluated;
    }

    public String getMetricName() {
        return metricName;
    }

    public List<JobCandidateKnnRecommendation> getRankedCandidates() {
        return rankedCandidates;
    }

    public int size() {
        return rankedCandidates.size();
    }

    public boolean isEmpty() {
        return rankedCandidates.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof JobCandidateKnnRankingResult that)) return false;
        return requestedK == that.requestedK &&
                totalEvaluated == that.totalEvaluated &&
                Objects.equals(jobId, that.jobId) &&
                Objects.equals(metricName, that.metricName) &&
                Objects.equals(rankedCandidates, that.rankedCandidates);
    }

    @Override
    public int hashCode() {
        return Objects.hash(jobId, requestedK, totalEvaluated, metricName, rankedCandidates);
    }

    @Override
    public String toString() {
        return "JobCandidateKnnRankingResult{" +
                "jobId=" + jobId +
                ", requestedK=" + requestedK +
                ", totalEvaluated=" + totalEvaluated +
                ", metricName='" + metricName + '\'' +
                ", rankedCount=" + rankedCandidates.size() +
                '}';
    }
}
