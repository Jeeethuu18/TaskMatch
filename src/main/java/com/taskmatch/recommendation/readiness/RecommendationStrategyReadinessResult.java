package com.taskmatch.recommendation.readiness;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable evaluation result detailing the production readiness of a recommendation strategy.
 */
public final class RecommendationStrategyReadinessResult {

    private final String strategyName;
    private final String currentProductionStrategy;
    private final RecommendationStrategyReadinessStatus readinessStatus;
    private final RecommendationProductionDecision decision;
    private final int evaluationSampleSize;
    private final int topK;
    private final int topKOverlap;
    private final double topKOverlapRate;
    private final boolean topCandidateAgreement;
    private final double averageAbsoluteRankDifference;
    private final int feedbackSampleSize;
    private final List<String> passedCriteria;
    private final List<String> failedCriteria;
    private final LocalDateTime evaluatedAt;

    public RecommendationStrategyReadinessResult(
            String strategyName,
            String currentProductionStrategy,
            RecommendationStrategyReadinessStatus readinessStatus,
            RecommendationProductionDecision decision,
            int evaluationSampleSize,
            int topK,
            int topKOverlap,
            double topKOverlapRate,
            boolean topCandidateAgreement,
            double averageAbsoluteRankDifference,
            int feedbackSampleSize,
            List<String> passedCriteria,
            List<String> failedCriteria,
            LocalDateTime evaluatedAt) {
        this.strategyName = Objects.requireNonNull(strategyName, "strategyName cannot be null");
        this.currentProductionStrategy = Objects.requireNonNull(currentProductionStrategy, "currentProductionStrategy cannot be null");
        this.readinessStatus = Objects.requireNonNull(readinessStatus, "readinessStatus cannot be null");
        this.decision = Objects.requireNonNull(decision, "decision cannot be null");
        if (evaluationSampleSize < 0) {
            throw new IllegalArgumentException("evaluationSampleSize cannot be negative: " + evaluationSampleSize);
        }
        if (topK < 0) {
            throw new IllegalArgumentException("topK cannot be negative: " + topK);
        }
        if (topKOverlap < 0) {
            throw new IllegalArgumentException("topKOverlap cannot be negative: " + topKOverlap);
        }
        if (feedbackSampleSize < 0) {
            throw new IllegalArgumentException("feedbackSampleSize cannot be negative: " + feedbackSampleSize);
        }

        this.evaluationSampleSize = evaluationSampleSize;
        this.topK = topK;
        this.topKOverlap = topKOverlap;
        this.topKOverlapRate = topKOverlapRate;
        this.topCandidateAgreement = topCandidateAgreement;
        this.averageAbsoluteRankDifference = averageAbsoluteRankDifference;
        this.feedbackSampleSize = feedbackSampleSize;
        this.passedCriteria = passedCriteria != null ? List.copyOf(passedCriteria) : Collections.emptyList();
        this.failedCriteria = failedCriteria != null ? List.copyOf(failedCriteria) : Collections.emptyList();
        this.evaluatedAt = evaluatedAt != null ? evaluatedAt : LocalDateTime.now();
    }

    public String getStrategyName() {
        return strategyName;
    }

    public String getCurrentProductionStrategy() {
        return currentProductionStrategy;
    }

    public RecommendationStrategyReadinessStatus getReadinessStatus() {
        return readinessStatus;
    }

    public RecommendationProductionDecision getDecision() {
        return decision;
    }

    public int getEvaluationSampleSize() {
        return evaluationSampleSize;
    }

    public int getTopK() {
        return topK;
    }

    public int getTopKOverlap() {
        return topKOverlap;
    }

    public double getTopKOverlapRate() {
        return topKOverlapRate;
    }

    public boolean isTopCandidateAgreement() {
        return topCandidateAgreement;
    }

    public boolean getTopCandidateAgreement() {
        return topCandidateAgreement;
    }

    public double getAverageAbsoluteRankDifference() {
        return averageAbsoluteRankDifference;
    }

    public int getFeedbackSampleSize() {
        return feedbackSampleSize;
    }

    public List<String> getPassedCriteria() {
        return passedCriteria;
    }

    public List<String> getFailedCriteria() {
        return failedCriteria;
    }

    public LocalDateTime getEvaluatedAt() {
        return evaluatedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RecommendationStrategyReadinessResult that)) return false;
        return evaluationSampleSize == that.evaluationSampleSize
                && topK == that.topK
                && topKOverlap == that.topKOverlap
                && Double.compare(that.topKOverlapRate, topKOverlapRate) == 0
                && topCandidateAgreement == that.topCandidateAgreement
                && Double.compare(that.averageAbsoluteRankDifference, averageAbsoluteRankDifference) == 0
                && feedbackSampleSize == that.feedbackSampleSize
                && Objects.equals(strategyName, that.strategyName)
                && Objects.equals(currentProductionStrategy, that.currentProductionStrategy)
                && readinessStatus == that.readinessStatus
                && decision == that.decision
                && Objects.equals(passedCriteria, that.passedCriteria)
                && Objects.equals(failedCriteria, that.failedCriteria)
                && Objects.equals(evaluatedAt, that.evaluatedAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(strategyName, currentProductionStrategy, readinessStatus, decision,
                evaluationSampleSize, topK, topKOverlap, topKOverlapRate, topCandidateAgreement,
                averageAbsoluteRankDifference, feedbackSampleSize, passedCriteria, failedCriteria, evaluatedAt);
    }

    @Override
    public String toString() {
        return "RecommendationStrategyReadinessResult{" +
                "strategyName='" + strategyName + '\'' +
                ", currentProductionStrategy='" + currentProductionStrategy + '\'' +
                ", readinessStatus=" + readinessStatus +
                ", decision=" + decision +
                ", evaluationSampleSize=" + evaluationSampleSize +
                ", topK=" + topK +
                ", topKOverlap=" + topKOverlap +
                ", topKOverlapRate=" + topKOverlapRate +
                ", topCandidateAgreement=" + topCandidateAgreement +
                ", averageAbsoluteRankDifference=" + averageAbsoluteRankDifference +
                ", feedbackSampleSize=" + feedbackSampleSize +
                ", passedCriteria=" + passedCriteria +
                ", failedCriteria=" + failedCriteria +
                ", evaluatedAt=" + evaluatedAt +
                '}';
    }
}
