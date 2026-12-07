package com.taskmatch.recommendation.evaluation;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable evaluation result objectively comparing the existing production candidate recommendation
 * strategy (CANDIDATE_JOB_MATCH) against the experimental KNN candidate ranking strategy (CANDIDATE_JOB_KNN).
 *
 * <p>Contains alignment metrics (top candidate agreement, top-K overlap rate), rank difference metrics,
 * score distribution metrics, candidate-level comparison details, and optional historical feedback metrics.</p>
 */
public final class CandidateRecommendationEvaluationResult {

    private final Long jobId;
    private final int requestedK;
    private final int totalCandidatesEvaluated;
    private final String existingStrategyName;
    private final String knnStrategyName;
    private final boolean topCandidateAgreement;
    private final int overlapAtK;
    private final double overlapRateAtK;
    private final double averageRankDifference;
    private final double averageAbsoluteRankDifference;
    private final int maximumAbsoluteRankDifference;
    private final double existingAverageScore;
    private final double knnAverageScore;
    private final double averageScoreDifference;
    private final Long existingTopCandidateId;
    private final Long knnTopCandidateId;
    private final List<CandidateRecommendationComparison> comparisons;
    private final CandidateRecommendationFeedbackMetrics feedbackMetrics;

    public CandidateRecommendationEvaluationResult(
            Long jobId,
            int requestedK,
            int totalCandidatesEvaluated,
            String existingStrategyName,
            String knnStrategyName,
            boolean topCandidateAgreement,
            int overlapAtK,
            double overlapRateAtK,
            double averageRankDifference,
            double averageAbsoluteRankDifference,
            int maximumAbsoluteRankDifference,
            double existingAverageScore,
            double knnAverageScore,
            double averageScoreDifference,
            Long existingTopCandidateId,
            Long knnTopCandidateId,
            List<CandidateRecommendationComparison> comparisons,
            CandidateRecommendationFeedbackMetrics feedbackMetrics) {
        this.jobId = Objects.requireNonNull(jobId, "jobId cannot be null");
        if (requestedK <= 0) {
            throw new IllegalArgumentException("requestedK must be positive: " + requestedK);
        }
        if (totalCandidatesEvaluated < 0) {
            throw new IllegalArgumentException("totalCandidatesEvaluated cannot be negative: " + totalCandidatesEvaluated);
        }
        if (existingStrategyName == null || existingStrategyName.isBlank()) {
            throw new IllegalArgumentException("existingStrategyName cannot be null or blank");
        }
        if (knnStrategyName == null || knnStrategyName.isBlank()) {
            throw new IllegalArgumentException("knnStrategyName cannot be null or blank");
        }

        this.requestedK = requestedK;
        this.totalCandidatesEvaluated = totalCandidatesEvaluated;
        this.existingStrategyName = existingStrategyName;
        this.knnStrategyName = knnStrategyName;
        this.topCandidateAgreement = topCandidateAgreement;
        this.overlapAtK = overlapAtK;
        this.overlapRateAtK = overlapRateAtK;
        this.averageRankDifference = averageRankDifference;
        this.averageAbsoluteRankDifference = averageAbsoluteRankDifference;
        this.maximumAbsoluteRankDifference = maximumAbsoluteRankDifference;
        this.existingAverageScore = existingAverageScore;
        this.knnAverageScore = knnAverageScore;
        this.averageScoreDifference = averageScoreDifference;
        this.existingTopCandidateId = existingTopCandidateId;
        this.knnTopCandidateId = knnTopCandidateId;
        this.comparisons = comparisons != null ? List.copyOf(comparisons) : Collections.emptyList();
        this.feedbackMetrics = feedbackMetrics;
    }

    public Long getJobId() {
        return jobId;
    }

    public int getRequestedK() {
        return requestedK;
    }

    public int getTotalCandidatesEvaluated() {
        return totalCandidatesEvaluated;
    }

    public String getExistingStrategyName() {
        return existingStrategyName;
    }

    public String getKnnStrategyName() {
        return knnStrategyName;
    }

    public boolean isTopCandidateAgreement() {
        return topCandidateAgreement;
    }

    public int getOverlapAtK() {
        return overlapAtK;
    }

    public double getOverlapRateAtK() {
        return overlapRateAtK;
    }

    public double getAverageRankDifference() {
        return averageRankDifference;
    }

    public double getAverageAbsoluteRankDifference() {
        return averageAbsoluteRankDifference;
    }

    public int getMaximumAbsoluteRankDifference() {
        return maximumAbsoluteRankDifference;
    }

    public double getExistingAverageScore() {
        return existingAverageScore;
    }

    public double getKnnAverageScore() {
        return knnAverageScore;
    }

    public double getAverageScoreDifference() {
        return averageScoreDifference;
    }

    public Long getExistingTopCandidateId() {
        return existingTopCandidateId;
    }

    public Long getKnnTopCandidateId() {
        return knnTopCandidateId;
    }

    public List<CandidateRecommendationComparison> getComparisons() {
        return comparisons;
    }

    public CandidateRecommendationFeedbackMetrics getFeedbackMetrics() {
        return feedbackMetrics;
    }

    public int size() {
        return comparisons.size();
    }

    public boolean isEmpty() {
        return comparisons.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CandidateRecommendationEvaluationResult that)) return false;
        return requestedK == that.requestedK &&
                totalCandidatesEvaluated == that.totalCandidatesEvaluated &&
                topCandidateAgreement == that.topCandidateAgreement &&
                overlapAtK == that.overlapAtK &&
                Double.compare(that.overlapRateAtK, overlapRateAtK) == 0 &&
                Double.compare(that.averageRankDifference, averageRankDifference) == 0 &&
                Double.compare(that.averageAbsoluteRankDifference, averageAbsoluteRankDifference) == 0 &&
                maximumAbsoluteRankDifference == that.maximumAbsoluteRankDifference &&
                Double.compare(that.existingAverageScore, existingAverageScore) == 0 &&
                Double.compare(that.knnAverageScore, knnAverageScore) == 0 &&
                Double.compare(that.averageScoreDifference, averageScoreDifference) == 0 &&
                Objects.equals(jobId, that.jobId) &&
                Objects.equals(existingStrategyName, that.existingStrategyName) &&
                Objects.equals(knnStrategyName, that.knnStrategyName) &&
                Objects.equals(existingTopCandidateId, that.existingTopCandidateId) &&
                Objects.equals(knnTopCandidateId, that.knnTopCandidateId) &&
                Objects.equals(comparisons, that.comparisons) &&
                Objects.equals(feedbackMetrics, that.feedbackMetrics);
    }

    @Override
    public int hashCode() {
        return Objects.hash(jobId, requestedK, totalCandidatesEvaluated, existingStrategyName,
                knnStrategyName, topCandidateAgreement, overlapAtK, overlapRateAtK,
                averageRankDifference, averageAbsoluteRankDifference, maximumAbsoluteRankDifference,
                existingAverageScore, knnAverageScore, averageScoreDifference,
                existingTopCandidateId, knnTopCandidateId, comparisons, feedbackMetrics);
    }

    @Override
    public String toString() {
        return "CandidateRecommendationEvaluationResult{" +
                "jobId=" + jobId +
                ", requestedK=" + requestedK +
                ", totalCandidatesEvaluated=" + totalCandidatesEvaluated +
                ", existingStrategyName='" + existingStrategyName + '\'' +
                ", knnStrategyName='" + knnStrategyName + '\'' +
                ", topCandidateAgreement=" + topCandidateAgreement +
                ", overlapAtK=" + overlapAtK +
                ", overlapRateAtK=" + overlapRateAtK +
                ", averageRankDifference=" + averageRankDifference +
                ", averageAbsoluteRankDifference=" + averageAbsoluteRankDifference +
                ", maximumAbsoluteRankDifference=" + maximumAbsoluteRankDifference +
                ", existingAverageScore=" + existingAverageScore +
                ", knnAverageScore=" + knnAverageScore +
                ", averageScoreDifference=" + averageScoreDifference +
                ", existingTopCandidateId=" + existingTopCandidateId +
                ", knnTopCandidateId=" + knnTopCandidateId +
                ", comparisonsCount=" + comparisons.size() +
                '}';
    }
}
