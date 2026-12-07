package com.taskmatch.recommendation.evaluation;

import java.util.Objects;

/**
 * Immutable model containing historical feedback metrics for the existing production strategy
 * (CANDIDATE_JOB_MATCH) derived from {@code RecommendationHistory}.
 *
 * <p>Clearly distinguished from live side-by-side algorithm comparison metrics.
 * Note that KNN is intentionally experimental and has no historical feedback records.</p>
 */
public final class CandidateRecommendationFeedbackMetrics {

    private final long evaluatedFeedbackCount;
    private final long acceptedCount;
    private final long rejectedCount;
    private final long acceptedTopKCount;
    private final double acceptedTopKRate;
    private final long rejectedTopKCount;
    private final double rejectedTopKRate;
    private final Double averageAcceptedRank;
    private final Double averageRejectedRank;
    private final String notes;

    public CandidateRecommendationFeedbackMetrics(
            long evaluatedFeedbackCount,
            long acceptedCount,
            long rejectedCount,
            long acceptedTopKCount,
            double acceptedTopKRate,
            long rejectedTopKCount,
            double rejectedTopKRate,
            Double averageAcceptedRank,
            Double averageRejectedRank,
            String notes) {
        if (evaluatedFeedbackCount < 0) {
            throw new IllegalArgumentException("evaluatedFeedbackCount cannot be negative: " + evaluatedFeedbackCount);
        }
        if (acceptedCount < 0) {
            throw new IllegalArgumentException("acceptedCount cannot be negative: " + acceptedCount);
        }
        if (rejectedCount < 0) {
            throw new IllegalArgumentException("rejectedCount cannot be negative: " + rejectedCount);
        }
        if (acceptedTopKCount < 0) {
            throw new IllegalArgumentException("acceptedTopKCount cannot be negative: " + acceptedTopKCount);
        }
        if (rejectedTopKCount < 0) {
            throw new IllegalArgumentException("rejectedTopKCount cannot be negative: " + rejectedTopKCount);
        }

        this.evaluatedFeedbackCount = evaluatedFeedbackCount;
        this.acceptedCount = acceptedCount;
        this.rejectedCount = rejectedCount;
        this.acceptedTopKCount = acceptedTopKCount;
        this.acceptedTopKRate = acceptedTopKRate;
        this.rejectedTopKCount = rejectedTopKCount;
        this.rejectedTopKRate = rejectedTopKRate;
        this.averageAcceptedRank = averageAcceptedRank;
        this.averageRejectedRank = averageRejectedRank;
        this.notes = notes != null ? notes : "";
    }

    public static CandidateRecommendationFeedbackMetrics empty() {
        return new CandidateRecommendationFeedbackMetrics(
                0, 0, 0, 0, 0.0, 0, 0.0, null, null,
                "No historical feedback recorded for CANDIDATE_JOB_MATCH; KNN is experimental with no historical feedback."
        );
    }

    public long getEvaluatedFeedbackCount() {
        return evaluatedFeedbackCount;
    }

    public long getAcceptedCount() {
        return acceptedCount;
    }

    public long getRejectedCount() {
        return rejectedCount;
    }

    public long getAcceptedTopKCount() {
        return acceptedTopKCount;
    }

    public double getAcceptedTopKRate() {
        return acceptedTopKRate;
    }

    public long getRejectedTopKCount() {
        return rejectedTopKCount;
    }

    public double getRejectedTopKRate() {
        return rejectedTopKRate;
    }

    public Double getAverageAcceptedRank() {
        return averageAcceptedRank;
    }

    public Double getAverageRejectedRank() {
        return averageRejectedRank;
    }

    public String getNotes() {
        return notes;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CandidateRecommendationFeedbackMetrics that)) return false;
        return evaluatedFeedbackCount == that.evaluatedFeedbackCount &&
                acceptedCount == that.acceptedCount &&
                rejectedCount == that.rejectedCount &&
                acceptedTopKCount == that.acceptedTopKCount &&
                Double.compare(that.acceptedTopKRate, acceptedTopKRate) == 0 &&
                rejectedTopKCount == that.rejectedTopKCount &&
                Double.compare(that.rejectedTopKRate, rejectedTopKRate) == 0 &&
                Objects.equals(averageAcceptedRank, that.averageAcceptedRank) &&
                Objects.equals(averageRejectedRank, that.averageRejectedRank) &&
                Objects.equals(notes, that.notes);
    }

    @Override
    public int hashCode() {
        return Objects.hash(evaluatedFeedbackCount, acceptedCount, rejectedCount,
                acceptedTopKCount, acceptedTopKRate, rejectedTopKCount, rejectedTopKRate,
                averageAcceptedRank, averageRejectedRank, notes);
    }

    @Override
    public String toString() {
        return "CandidateRecommendationFeedbackMetrics{" +
                "evaluatedFeedbackCount=" + evaluatedFeedbackCount +
                ", acceptedCount=" + acceptedCount +
                ", rejectedCount=" + rejectedCount +
                ", acceptedTopKCount=" + acceptedTopKCount +
                ", acceptedTopKRate=" + acceptedTopKRate +
                ", rejectedTopKCount=" + rejectedTopKCount +
                ", rejectedTopKRate=" + rejectedTopKRate +
                ", averageAcceptedRank=" + averageAcceptedRank +
                ", averageRejectedRank=" + averageRejectedRank +
                ", notes='" + notes + '\'' +
                '}';
    }
}
