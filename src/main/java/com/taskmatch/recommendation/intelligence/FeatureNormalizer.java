package com.taskmatch.recommendation.intelligence;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Utility for converting heterogeneous numeric features into comparable bounded values [0.0, 1.0].
 * Implements deterministic min-max normalization:
 * normalized = (value - min) / (max - min)
 */
public final class FeatureNormalizer {

    private FeatureNormalizer() {
    }

    /**
     * Normalizes a value to the range [0.0, 1.0] using min-max scaling.
     * If min == max, returns 1.0 if value >= max, else 0.0 deterministically.
     *
     * @param value the numeric value to normalize
     * @param min   the minimum bound
     * @param max   the maximum bound
     * @return normalized value in [0.0, 1.0]
     */
    public static double normalize(double value, double min, double max) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            throw new IllegalArgumentException("value must be a finite number: " + value);
        }
        if (Double.isNaN(min) || Double.isInfinite(min)) {
            throw new IllegalArgumentException("min must be a finite number: " + min);
        }
        if (Double.isNaN(max) || Double.isInfinite(max)) {
            throw new IllegalArgumentException("max must be a finite number: " + max);
        }
        if (min > max) {
            throw new IllegalArgumentException("min cannot be greater than max: " + min + " > " + max);
        }

        if (Double.compare(min, max) == 0) {
            return value >= max ? 1.0 : 0.0;
        }

        double normalized = (value - min) / (max - min);
        return Math.max(0.0, Math.min(1.0, normalized));
    }

    /**
     * Normalizes a value using the given NormalizationBounds.
     *
     * @param value  the numeric value to normalize
     * @param bounds normalization bounds
     * @return normalized value in [0.0, 1.0]
     */
    public static double normalize(double value, NormalizationBounds bounds) {
        if (bounds == null) {
            throw new IllegalArgumentException("bounds cannot be null");
        }
        return normalize(value, bounds.min(), bounds.max());
    }

    /**
     * Normalizes all features of a feature vector using the provided bounds map.
     *
     * @param vector    the feature vector to normalize
     * @param boundsMap map of feature name to bounds
     * @return new RecommendationFeatureVector with normalized values
     */
    public static RecommendationFeatureVector normalize(
            RecommendationFeatureVector vector,
            Map<String, NormalizationBounds> boundsMap) {
        if (vector == null) {
            throw new IllegalArgumentException("Feature vector cannot be null");
        }
        if (boundsMap == null) {
            throw new IllegalArgumentException("Bounds map cannot be null");
        }

        List<String> names = vector.getFeatureNames();
        List<Double> normalizedValues = new ArrayList<>(names.size());
        for (String name : names) {
            NormalizationBounds bounds = boundsMap.get(name);
            if (bounds == null) {
                throw new IllegalArgumentException("Missing normalization bounds for feature: " + name);
            }
            double val = vector.getValue(name);
            normalizedValues.add(normalize(val, bounds));
        }

        return RecommendationFeatureVector.of(names, normalizedValues);
    }
}
