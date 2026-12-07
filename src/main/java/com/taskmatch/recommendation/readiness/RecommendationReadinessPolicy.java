package com.taskmatch.recommendation.readiness;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Configurable thresholds and policy gates for recommendation strategy production readiness.
 */
@Component
public class RecommendationReadinessPolicy {

    public static final int DEFAULT_MIN_EVALUATION_CANDIDATES = 10;
    public static final double DEFAULT_MIN_TOP_K_OVERLAP_RATE = 50.0;
    public static final boolean DEFAULT_REQUIRE_TOP_1_AGREEMENT = false;
    public static final double DEFAULT_MAX_AVERAGE_ABSOLUTE_RANK_DIFFERENCE = 5.0;
    public static final int DEFAULT_MIN_FEEDBACK_SAMPLE_SIZE = 5;
    public static final boolean DEFAULT_REQUIRE_FEEDBACK_SAMPLE = true;

    private final int minEvaluationCandidates;
    private final double minTopKOverlapRate;
    private final boolean requireTop1Agreement;
    private final double maxAverageAbsoluteRankDifference;
    private final int minFeedbackSampleSize;
    private final boolean requireFeedbackSample;

    public RecommendationReadinessPolicy() {
        this(
                DEFAULT_MIN_EVALUATION_CANDIDATES,
                DEFAULT_MIN_TOP_K_OVERLAP_RATE,
                DEFAULT_REQUIRE_TOP_1_AGREEMENT,
                DEFAULT_MAX_AVERAGE_ABSOLUTE_RANK_DIFFERENCE,
                DEFAULT_MIN_FEEDBACK_SAMPLE_SIZE,
                DEFAULT_REQUIRE_FEEDBACK_SAMPLE
        );
    }

    public RecommendationReadinessPolicy(
            @Value("${recommendation.readiness.min-evaluation-candidates:10}") int minEvaluationCandidates,
            @Value("${recommendation.readiness.min-top-k-overlap-rate:50.0}") double minTopKOverlapRate,
            @Value("${recommendation.readiness.require-top-1-agreement:false}") boolean requireTop1Agreement,
            @Value("${recommendation.readiness.max-average-absolute-rank-difference:5.0}") double maxAverageAbsoluteRankDifference,
            @Value("${recommendation.readiness.min-feedback-sample-size:5}") int minFeedbackSampleSize,
            @Value("${recommendation.readiness.require-feedback-sample:true}") boolean requireFeedbackSample) {
        if (minEvaluationCandidates < 0) {
            throw new IllegalArgumentException("minEvaluationCandidates cannot be negative");
        }
        if (minTopKOverlapRate < 0.0 || minTopKOverlapRate > 100.0) {
            throw new IllegalArgumentException("minTopKOverlapRate must be between 0.0 and 100.0");
        }
        if (maxAverageAbsoluteRankDifference < 0.0) {
            throw new IllegalArgumentException("maxAverageAbsoluteRankDifference cannot be negative");
        }
        if (minFeedbackSampleSize < 0) {
            throw new IllegalArgumentException("minFeedbackSampleSize cannot be negative");
        }

        this.minEvaluationCandidates = minEvaluationCandidates;
        this.minTopKOverlapRate = minTopKOverlapRate;
        this.requireTop1Agreement = requireTop1Agreement;
        this.maxAverageAbsoluteRankDifference = maxAverageAbsoluteRankDifference;
        this.minFeedbackSampleSize = minFeedbackSampleSize;
        this.requireFeedbackSample = requireFeedbackSample;
    }

    public RecommendationReadinessPolicy(
            int minEvaluationCandidates,
            double minTopKOverlapRate,
            boolean requireTop1Agreement,
            double maxAverageAbsoluteRankDifference,
            int minFeedbackSampleSize) {
        this(minEvaluationCandidates, minTopKOverlapRate, requireTop1Agreement,
                maxAverageAbsoluteRankDifference, minFeedbackSampleSize, true);
    }

    public static RecommendationReadinessPolicy defaultPolicy() {
        return new RecommendationReadinessPolicy();
    }

    public int getMinEvaluationCandidates() {
        return minEvaluationCandidates;
    }

    public double getMinTopKOverlapRate() {
        return minTopKOverlapRate;
    }

    public boolean isRequireTop1Agreement() {
        return requireTop1Agreement;
    }

    public double getMaxAverageAbsoluteRankDifference() {
        return maxAverageAbsoluteRankDifference;
    }

    public int getMinFeedbackSampleSize() {
        return minFeedbackSampleSize;
    }

    public boolean isRequireFeedbackSample() {
        return requireFeedbackSample;
    }
}
