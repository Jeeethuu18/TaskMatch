package com.taskmatch.recommendation.intelligence;

/**
 * Computes cosine similarity between two recommendation feature vectors.
 * Dot product divided by the product of Euclidean norms.
 * Bounded to [-1.0, 1.0]. Zero vectors return 0.0 safely.
 */
public class CosineSimilarityMetric implements SimilarityMetric {

    public static final String NAME = "COSINE";

    @Override
    public double calculate(RecommendationFeatureVector left, RecommendationFeatureVector right) {
        validateVectors(left, right);

        double dotProduct = 0.0;
        double normLeftSq = 0.0;
        double normRightSq = 0.0;

        int dim = left.size();
        for (int i = 0; i < dim; i++) {
            double v1 = left.getValue(i);
            double v2 = right.getValue(i);

            dotProduct += v1 * v2;
            normLeftSq += v1 * v1;
            normRightSq += v2 * v2;
        }

        double normLeft = Math.sqrt(normLeftSq);
        double normRight = Math.sqrt(normRightSq);

        if (normLeft == 0.0 || normRight == 0.0) {
            return 0.0;
        }

        double cosine = dotProduct / (normLeft * normRight);
        return Math.max(-1.0, Math.min(1.0, cosine));
    }

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public boolean isHigherBetter() {
        return true;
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
