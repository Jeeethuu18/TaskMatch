package com.taskmatch.recommendation.intelligence;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CosineSimilarityMetric Tests")
class CosineSimilarityMetricTest {

    private CosineSimilarityMetric metric;

    @BeforeEach
    void setUp() {
        metric = new CosineSimilarityMetric();
    }

    @Test
    @DisplayName("Should return 1.0 for identical non-zero vectors")
    void testIdenticalVectorsReturnOne() {
        RecommendationFeatureVector v1 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(3.0, 4.0));
        RecommendationFeatureVector v2 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(3.0, 4.0));

        double sim = metric.calculate(v1, v2);

        assertEquals(1.0, sim, 1e-6);
        assertTrue(metric.isHigherBetter());
        assertEquals("COSINE", metric.getName());
    }

    @Test
    @DisplayName("Should return 1.0 for parallel vectors with different magnitudes")
    void testParallelVectorsReturnOne() {
        RecommendationFeatureVector v1 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(1.0, 2.0));
        RecommendationFeatureVector v2 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(2.0, 4.0));

        double sim = metric.calculate(v1, v2);

        assertEquals(1.0, sim, 1e-6);
    }

    @Test
    @DisplayName("Should return 0.0 for orthogonal vectors")
    void testOrthogonalVectorsReturnZero() {
        RecommendationFeatureVector v1 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(1.0, 0.0));
        RecommendationFeatureVector v2 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(0.0, 1.0));

        double sim = metric.calculate(v1, v2);

        assertEquals(0.0, sim, 1e-6);
    }

    @Test
    @DisplayName("Should return -1.0 for opposite vectors")
    void testOppositeVectorsReturnNegativeOne() {
        RecommendationFeatureVector v1 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(1.0, 0.0));
        RecommendationFeatureVector v2 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(-1.0, 0.0));

        double sim = metric.calculate(v1, v2);

        assertEquals(-1.0, sim, 1e-6);
    }

    @Test
    @DisplayName("Should return 0.0 when one or both vectors are all zeroes")
    void testZeroVectorsReturnZero() {
        RecommendationFeatureVector zero = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(0.0, 0.0));
        RecommendationFeatureVector nonZero = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(1.0, 2.0));

        assertEquals(0.0, metric.calculate(zero, nonZero), 1e-6);
        assertEquals(0.0, metric.calculate(nonZero, zero), 1e-6);
        assertEquals(0.0, metric.calculate(zero, zero), 1e-6);
    }

    @Test
    @DisplayName("Should calculate expected cosine for arbitrary vectors")
    void testArbitraryVectors() {
        // v1 = (1, 2, 3), v2 = (4, 5, 6)
        // dot = 1*4 + 2*5 + 3*6 = 4 + 10 + 18 = 32
        // |v1| = sqrt(1+4+9) = sqrt(14) ~= 3.741657
        // |v2| = sqrt(16+25+36) = sqrt(77) ~= 8.774964
        // cos = 32 / (sqrt(14)*sqrt(77)) = 32 / sqrt(1078) ~= 0.9746318
        RecommendationFeatureVector v1 = RecommendationFeatureVector.of(
                List.of("x", "y", "z"), List.of(1.0, 2.0, 3.0));
        RecommendationFeatureVector v2 = RecommendationFeatureVector.of(
                List.of("x", "y", "z"), List.of(4.0, 5.0, 6.0));

        double sim = metric.calculate(v1, v2);
        double expected = 32.0 / Math.sqrt(14.0 * 77.0);

        assertEquals(expected, sim, 1e-5);
    }

    @Test
    @DisplayName("Should reject vectors with mismatched dimensions or feature names")
    void testMismatchedVectorsThrow() {
        RecommendationFeatureVector v1 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(1.0, 2.0));
        RecommendationFeatureVector vDimMismatch = RecommendationFeatureVector.of(
                List.of("f1", "f2", "f3"), List.of(1.0, 2.0, 3.0));
        RecommendationFeatureVector vNameMismatch = RecommendationFeatureVector.of(
                List.of("f1", "other"), List.of(1.0, 2.0));

        assertThrows(IllegalArgumentException.class, () -> metric.calculate(v1, vDimMismatch));
        assertThrows(IllegalArgumentException.class, () -> metric.calculate(v1, vNameMismatch));
        assertThrows(IllegalArgumentException.class, () -> metric.calculate(null, v1));
        assertThrows(IllegalArgumentException.class, () -> metric.calculate(v1, null));
    }

    @Test
    @DisplayName("Should produce deterministic output across multiple invocations")
    void testDeterministicOutput() {
        RecommendationFeatureVector v1 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(0.45, 0.89));
        RecommendationFeatureVector v2 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(0.12, 0.67));

        double first = metric.calculate(v1, v2);
        for (int i = 0; i < 10; i++) {
            assertEquals(first, metric.calculate(v1, v2));
        }
    }
}
