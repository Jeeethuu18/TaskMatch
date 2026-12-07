package com.taskmatch.recommendation.intelligence;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("EuclideanDistanceMetric Tests")
class EuclideanDistanceMetricTest {

    private EuclideanDistanceMetric metric;

    @BeforeEach
    void setUp() {
        metric = new EuclideanDistanceMetric();
    }

    @Test
    @DisplayName("Should return 0.0 distance for identical vectors")
    void testIdenticalVectorsReturnZeroDistance() {
        RecommendationFeatureVector v1 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(3.0, 4.0));
        RecommendationFeatureVector v2 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(3.0, 4.0));

        double dist = metric.calculate(v1, v2);

        assertEquals(0.0, dist, 1e-6);
        assertFalse(metric.isHigherBetter());
        assertEquals("EUCLIDEAN_DISTANCE", metric.getName());
    }

    @Test
    @DisplayName("Should correctly calculate known Euclidean distance")
    void testKnownDistance() {
        // v1 = (0, 0), v2 = (3, 4) -> distance = sqrt(3^2 + 4^2) = 5.0
        RecommendationFeatureVector v1 = RecommendationFeatureVector.of(
                List.of("x", "y"), List.of(0.0, 0.0));
        RecommendationFeatureVector v2 = RecommendationFeatureVector.of(
                List.of("x", "y"), List.of(3.0, 4.0));

        double dist = metric.calculate(v1, v2);

        assertEquals(5.0, dist, 1e-6);
    }

    @Test
    @DisplayName("Should reject vectors with mismatched dimensions or feature names")
    void testMismatchedVectorsThrow() {
        RecommendationFeatureVector v1 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(1.0, 2.0));
        RecommendationFeatureVector vDimMismatch = RecommendationFeatureVector.of(
                List.of("f1", "f2", "f3"), List.of(1.0, 2.0, 3.0));
        RecommendationFeatureVector vNameMismatch = RecommendationFeatureVector.of(
                List.of("f1", "different"), List.of(1.0, 2.0));

        assertThrows(IllegalArgumentException.class, () -> metric.calculate(v1, vDimMismatch));
        assertThrows(IllegalArgumentException.class, () -> metric.calculate(v1, vNameMismatch));
        assertThrows(IllegalArgumentException.class, () -> metric.calculate(null, v1));
        assertThrows(IllegalArgumentException.class, () -> metric.calculate(v1, null));
    }

    @Test
    @DisplayName("Should produce deterministic output across multiple invocations")
    void testDeterministicOutput() {
        RecommendationFeatureVector v1 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(1.23, 4.56));
        RecommendationFeatureVector v2 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(7.89, 0.12));

        double first = metric.calculate(v1, v2);
        for (int i = 0; i < 10; i++) {
            assertEquals(first, metric.calculate(v1, v2));
        }
    }

    @Test
    @DisplayName("Should always return non-negative distance")
    void testNonNegativeDistance() {
        RecommendationFeatureVector v1 = RecommendationFeatureVector.of(
                List.of("f1"), List.of(-10.0));
        RecommendationFeatureVector v2 = RecommendationFeatureVector.of(
                List.of("f1"), List.of(10.0));

        double dist = metric.calculate(v1, v2);
        assertTrue(dist >= 0.0);
        assertEquals(20.0, dist, 1e-6);
    }
}
