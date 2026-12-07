package com.taskmatch.recommendation.intelligence;

/**
 * Metric interface for computing similarity or distance between two recommendation feature vectors.
 */
public interface SimilarityMetric {

    /**
     * Computes the metric value (similarity or distance) between left and right feature vectors.
     *
     * @param left  the first feature vector, must not be null
     * @param right the second feature vector, must not be null
     * @return the computed metric value
     * @throws IllegalArgumentException if either vector is null, dimensions mismatch, or feature names mismatch
     */
    double calculate(RecommendationFeatureVector left, RecommendationFeatureVector right);

    /**
     * Returns the unique identifying name of this metric.
     *
     * @return metric name
     */
    String getName();

    /**
     * Indicates whether higher values represent greater similarity (true)
     * or lower values represent closer proximity / distance (false).
     *
     * @return true if higher is better (similarity), false if lower is better (distance)
     */
    default boolean isHigherBetter() {
        return true;
    }
}
