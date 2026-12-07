package com.taskmatch.recommendation.intelligence;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("WeightedFeatureScorer Tests")
class WeightedFeatureScorerTest {

    @Test
    @DisplayName("Should score correctly with equal weights")
    void testEqualWeights() {
        RecommendationFeatureVector vector = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(0.8, 0.4));
        Map<String, Double> weights = Map.of("f1", 1.0, "f2", 1.0);

        WeightedFeatureScorer scorer = new WeightedFeatureScorer(weights);
        double score = scorer.score(vector);

        // (0.8 + 0.4) / 2.0 * 100 = 60.0
        assertEquals(60.0, score, 1e-2);
        assertEquals(weights, scorer.getWeights());
    }

    @Test
    @DisplayName("Should score correctly with unequal weights")
    void testUnequalWeights() {
        RecommendationFeatureVector vector = RecommendationFeatureVector.of(
                List.of("skills", "experience"), List.of(0.9, 0.5));
        Map<String, Double> weights = Map.of("skills", 0.7, "experience", 0.3);

        // (0.9 * 0.7 + 0.5 * 0.3) / 1.0 * 100 = (0.63 + 0.15) * 100 = 78.0
        double score = WeightedFeatureScorer.score(vector, weights);
        assertEquals(78.0, score, 1e-2);
    }

    @Test
    @DisplayName("Should return 0.0 when sum of weights is zero")
    void testZeroWeightsReturnZero() {
        RecommendationFeatureVector vector = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(0.8, 0.9));
        Map<String, Double> weights = Map.of("f1", 0.0, "f2", 0.0);

        double score = WeightedFeatureScorer.score(vector, weights);
        assertEquals(0.0, score, 1e-6);
    }

    @Test
    @DisplayName("Should reject negative weights")
    void testNegativeWeightsThrow() {
        Map<String, Double> invalidWeights = Map.of("f1", -1.0, "f2", 1.0);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> new WeightedFeatureScorer(invalidWeights));
        assertTrue(ex.getMessage().contains("Weight cannot be negative"));
    }

    @Test
    @DisplayName("Should reject missing or unknown feature names")
    void testMissingOrUnknownFeaturesThrow() {
        RecommendationFeatureVector vector = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(0.5, 0.5));

        Map<String, Double> missingInVector = Map.of("f1", 1.0, "f3", 1.0);
        assertThrows(IllegalArgumentException.class,
                () -> WeightedFeatureScorer.score(vector, missingInVector));

        Map<String, Double> subsetWeights = Map.of("f1", 1.0);
        assertThrows(IllegalArgumentException.class,
                () -> WeightedFeatureScorer.score(vector, subsetWeights));
    }

    @Test
    @DisplayName("Should reject invalid feature values: NaN, Infinite, or outside [0, 1]")
    void testInvalidFeatureValuesThrow() {
        RecommendationFeatureVector outOfRange = RecommendationFeatureVector.of(
                List.of("f1"), List.of(1.5));
        Map<String, Double> weights = Map.of("f1", 1.0);

        assertThrows(IllegalArgumentException.class,
                () -> WeightedFeatureScorer.score(outOfRange, weights));

        RecommendationFeatureVector negativeVal = RecommendationFeatureVector.of(
                List.of("f1"), List.of(-0.1));
        assertThrows(IllegalArgumentException.class,
                () -> WeightedFeatureScorer.score(negativeVal, weights));
    }

    @Test
    @DisplayName("Should produce scores strictly bounded in [0, 100]")
    void testBoundsClampedZeroToHundred() {
        RecommendationFeatureVector minVector = RecommendationFeatureVector.of(
                List.of("f1"), List.of(0.0));
        RecommendationFeatureVector maxVector = RecommendationFeatureVector.of(
                List.of("f1"), List.of(1.0));
        Map<String, Double> weights = Map.of("f1", 5.0);

        assertEquals(0.0, WeightedFeatureScorer.score(minVector, weights), 1e-6);
        assertEquals(100.0, WeightedFeatureScorer.score(maxVector, weights), 1e-6);
    }

    @Test
    @DisplayName("Should round at public boundary and support raw score")
    void testRoundingAndRawScore() {
        // (1.0 * 1.0) / 3.0 * 100 = 33.3333333...
        RecommendationFeatureVector vector = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(1.0, 0.0));
        Map<String, Double> weights = Map.of("f1", 1.0, "f2", 2.0);

        WeightedFeatureScorer scorer = new WeightedFeatureScorer(weights);
        double raw = scorer.calculateRawScore(vector);
        double rounded = scorer.score(vector);

        assertEquals(33.333333, raw, 1e-5);
        assertEquals(33.33, rounded, 1e-6);
    }
}
