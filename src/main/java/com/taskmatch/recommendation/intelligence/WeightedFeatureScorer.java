package com.taskmatch.recommendation.intelligence;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Combines normalized feature values using explicit weights.
 * Produces a deterministic weighted score normalized to [0.0, 100.0].
 * Rounded to 2 decimal places only at the final public result boundary.
 */
public class WeightedFeatureScorer {

    private final Map<String, Double> weights;

    public WeightedFeatureScorer(Map<String, Double> weights) {
        this.weights = validateAndCopyWeights(weights);
    }

    public Map<String, Double> getWeights() {
        return weights;
    }

    /**
     * Calculates the rounded weighted score in [0.0, 100.0] for the given vector
     * using this scorer's configured weights.
     */
    public double score(RecommendationFeatureVector vector) {
        return score(vector, this.weights);
    }

    /**
     * Calculates the raw (unrounded) weighted score in [0.0, 100.0] for the given vector
     * using this scorer's configured weights.
     */
    public double calculateRawScore(RecommendationFeatureVector vector) {
        return calculateRawScore(vector, this.weights);
    }

    /**
     * Calculates the rounded weighted score in [0.0, 100.0] for the given vector and weights.
     */
    public static double score(RecommendationFeatureVector vector, Map<String, Double> weights) {
        double raw = calculateRawScore(vector, weights);
        return round(raw);
    }

    /**
     * Calculates the raw unrounded weighted score in [0.0, 100.0] for the given vector and weights.
     */
    public static double calculateRawScore(RecommendationFeatureVector vector, Map<String, Double> weights) {
        if (vector == null) {
            throw new IllegalArgumentException("Feature vector cannot be null");
        }
        Map<String, Double> validatedWeights = validateAndCopyWeights(weights);

        // Reject missing or unknown feature names: exact match between vector and weights features
        if (vector.size() != validatedWeights.size() ||
                !vector.getFeatureNames().containsAll(validatedWeights.keySet())) {
            throw new IllegalArgumentException(
                    "Feature vector features " + vector.getFeatureNames() +
                            " do not match expected weight features " + validatedWeights.keySet());
        }

        double totalWeight = 0.0;
        double weightedSum = 0.0;

        for (Map.Entry<String, Double> entry : validatedWeights.entrySet()) {
            String feature = entry.getKey();
            double weight = entry.getValue();
            double val = vector.getValue(feature);

            if (Double.isNaN(val) || Double.isInfinite(val)) {
                throw new IllegalArgumentException("Invalid feature value for '" + feature + "': " + val);
            }
            if (val < 0.0 || val > 1.0) {
                throw new IllegalArgumentException(
                        "Feature value must be normalized in range [0, 1] for '" + feature + "': " + val);
            }

            weightedSum += val * weight;
            totalWeight += weight;
        }

        if (Double.compare(totalWeight, 0.0) == 0) {
            return 0.0;
        }

        double weightedScore = (weightedSum / totalWeight) * 100.0;
        return Math.max(0.0, Math.min(100.0, weightedScore));
    }

    public static double round(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private static Map<String, Double> validateAndCopyWeights(Map<String, Double> weights) {
        if (weights == null || weights.isEmpty()) {
            throw new IllegalArgumentException("Weights map cannot be null or empty");
        }
        Map<String, Double> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Double> entry : weights.entrySet()) {
            String name = entry.getKey();
            if (name == null || name.trim().isEmpty()) {
                throw new IllegalArgumentException("Feature weight name cannot be null or blank");
            }
            Double weight = entry.getValue();
            if (weight == null) {
                throw new IllegalArgumentException("Weight value cannot be null for feature: " + name);
            }
            if (Double.isNaN(weight) || Double.isInfinite(weight)) {
                throw new IllegalArgumentException("Weight must be finite for feature: " + name);
            }
            if (weight < 0.0) {
                throw new IllegalArgumentException(
                        "Weight cannot be negative for feature: " + name + " (was " + weight + ")");
            }
            copy.put(name.trim(), weight);
        }
        return Collections.unmodifiableMap(copy);
    }
}
