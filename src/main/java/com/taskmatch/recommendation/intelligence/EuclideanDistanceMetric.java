package com.taskmatch.recommendation.intelligence;

/**
 * Computes standard Euclidean distance between two recommendation feature vectors.
 * Square root of sum of squared differences.
 * Identical vectors return 0.0 distance. Distance is non-negative.
 */
public class EuclideanDistanceMetric implements SimilarityMetric {

    public static final String NAME = "EUCLIDEAN_DISTANCE";

    @Override
    public double calculate(RecommendationFeatureVector left, RecommendationFeatureVector right) {
        validateVectors(left, right);

        double sumSquares = 0.0;
        int dim = left.size();
        for (int i = 0; i < dim; i++) {
            double diff = left.getValue(i) - right.getValue(i);
            sumSquares += diff * diff;
        }

        double distance = Math.sqrt(sumSquares);
        return Math.max(0.0, distance);
    }

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public boolean isHigherBetter() {
        return false;
    }

    private void validateVectors(RecommendationFeatureVector left, RecommendationFeatureVector right) {
        if (left == null) {
            throw new IllegalArgumentException("Left feature vector cannot be null");
        }
        if (right == null) {
            throw new IllegalArgumentException("Right feature vector cannot be null");
        }
        if (left.size() != right.size()) {
            throw new IllegalArgumentException("Vector dimensions do not match: " + left.size() + " != " + right.size());
        }
        if (!left.getFeatureNames().equals(right.getFeatureNames())) {
            throw new IllegalArgumentException("Vector feature names do not match: " +
                    left.getFeatureNames() + " vs " + right.getFeatureNames());
        }
    }
}
