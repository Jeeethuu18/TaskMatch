package com.taskmatch.recommendation.intelligence;

import java.util.Optional;

/**
 * Immutable result model representing intelligence scoring outputs.
 * Contains raw metric calculations, weighted intermediate scores, and final normalized scores.
 * Independent of REST contracts and database persistence.
 */
public record RecommendationIntelligenceScore(
        Double rawMetricValue,
        Double weightedScore,
        double finalNormalizedScore,
        String metricName,
        int featureCount
) {

    public RecommendationIntelligenceScore {
        if (metricName == null || metricName.isBlank()) {
            throw new IllegalArgumentException("metricName cannot be null or blank");
        }
        if (featureCount < 0) {
            throw new IllegalArgumentException("featureCount cannot be negative: " + featureCount);
        }
        if (Double.isNaN(finalNormalizedScore) || Double.isInfinite(finalNormalizedScore)) {
            throw new IllegalArgumentException("finalNormalizedScore must be a finite number: " + finalNormalizedScore);
        }
        if (rawMetricValue != null && (Double.isNaN(rawMetricValue) || Double.isInfinite(rawMetricValue))) {
            throw new IllegalArgumentException("rawMetricValue must be finite if present");
        }
        if (weightedScore != null && (Double.isNaN(weightedScore) || Double.isInfinite(weightedScore))) {
            throw new IllegalArgumentException("weightedScore must be finite if present");
        }
    }

    public Optional<Double> getRawMetricValue() {
        return Optional.ofNullable(rawMetricValue);
    }

    public Optional<Double> getWeightedScore() {
        return Optional.ofNullable(weightedScore);
    }

    public double getFinalNormalizedScore() {
        return finalNormalizedScore;
    }

    public static RecommendationIntelligenceScore fromMetric(
            String metricName, double rawMetricValue, double finalNormalizedScore, int featureCount) {
        return new RecommendationIntelligenceScore(rawMetricValue, null, finalNormalizedScore, metricName, featureCount);
    }

    public static RecommendationIntelligenceScore fromWeighted(
            String metricName, double weightedScore, double finalNormalizedScore, int featureCount) {
        return new RecommendationIntelligenceScore(null, weightedScore, finalNormalizedScore, metricName, featureCount);
    }

    public static RecommendationIntelligenceScore of(
            String metricName, Double rawMetricValue, Double weightedScore, double finalNormalizedScore, int featureCount) {
        return new RecommendationIntelligenceScore(rawMetricValue, weightedScore, finalNormalizedScore, metricName, featureCount);
    }
}
