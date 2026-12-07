package com.taskmatch.recommendation.intelligence;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RecommendationIntelligenceScore Tests")
class RecommendationIntelligenceScoreTest {

    @Test
    @DisplayName("Should successfully construct score with all fields and accessors")
    void testValidConstructionAndAccessors() {
        RecommendationIntelligenceScore score = new RecommendationIntelligenceScore(
                0.92, 85.5, 87.2, "COSINE_WEIGHTED", 4);

        assertTrue(score.getRawMetricValue().isPresent());
        assertEquals(0.92, score.getRawMetricValue().get());
        assertTrue(score.getWeightedScore().isPresent());
        assertEquals(85.5, score.getWeightedScore().get());
        assertEquals(87.2, score.finalNormalizedScore());
        assertEquals(87.2, score.getFinalNormalizedScore());
        assertEquals("COSINE_WEIGHTED", score.metricName());
        assertEquals(4, score.featureCount());
    }

    @Test
    @DisplayName("Should support factory methods")
    void testFactoryMethods() {
        RecommendationIntelligenceScore fromMetric =
                RecommendationIntelligenceScore.fromMetric("COSINE", 0.95, 95.0, 3);
        assertTrue(fromMetric.getRawMetricValue().isPresent());
        assertTrue(fromMetric.getWeightedScore().isEmpty());
        assertEquals(95.0, fromMetric.finalNormalizedScore());

        RecommendationIntelligenceScore fromWeighted =
                RecommendationIntelligenceScore.fromWeighted("WEIGHTED_SUM", 82.5, 82.5, 2);
        assertTrue(fromWeighted.getRawMetricValue().isEmpty());
        assertTrue(fromWeighted.getWeightedScore().isPresent());
        assertEquals(82.5, fromWeighted.getWeightedScore().get());

        RecommendationIntelligenceScore ofAll =
                RecommendationIntelligenceScore.of("HYBRID", 0.8, 80.0, 80.0, 5);
        assertEquals(0.8, ofAll.getRawMetricValue().get());
        assertEquals(80.0, ofAll.getWeightedScore().get());
    }

    @Test
    @DisplayName("Should reject invalid construction arguments")
    void testInvalidConstructionArgumentsThrow() {
        assertThrows(IllegalArgumentException.class, () ->
                new RecommendationIntelligenceScore(0.5, 50.0, 50.0, null, 2));
        assertThrows(IllegalArgumentException.class, () ->
                new RecommendationIntelligenceScore(0.5, 50.0, 50.0, "   ", 2));
        assertThrows(IllegalArgumentException.class, () ->
                new RecommendationIntelligenceScore(0.5, 50.0, 50.0, "COSINE", -1));
        assertThrows(IllegalArgumentException.class, () ->
                new RecommendationIntelligenceScore(0.5, 50.0, Double.NaN, "COSINE", 2));
        assertThrows(IllegalArgumentException.class, () ->
                new RecommendationIntelligenceScore(Double.NaN, 50.0, 50.0, "COSINE", 2));
        assertThrows(IllegalArgumentException.class, () ->
                new RecommendationIntelligenceScore(0.5, Double.POSITIVE_INFINITY, 50.0, "COSINE", 2));
    }

    @Test
    @DisplayName("Should support equality and hashCode")
    void testEqualityAndHashCode() {
        RecommendationIntelligenceScore s1 = RecommendationIntelligenceScore.fromMetric("COSINE", 0.9, 90.0, 3);
        RecommendationIntelligenceScore s2 = RecommendationIntelligenceScore.fromMetric("COSINE", 0.9, 90.0, 3);
        RecommendationIntelligenceScore s3 = RecommendationIntelligenceScore.fromMetric("COSINE", 0.8, 80.0, 3);

        assertEquals(s1, s2);
        assertEquals(s1.hashCode(), s2.hashCode());
        assertNotEquals(s1, s3);
    }
}
