package com.taskmatch.recommendation.intelligence;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("JobCandidateKnnRecommendation Tests")
class JobCandidateKnnRecommendationTest {

    @Test
    @DisplayName("Should construct recommendation and expose all properties and feature accessors")
    void testValidConstructionAndAccessors() {
        RecommendationFeatureVector vector = RecommendationFeatureVector.of(
                JobCandidateFeatureExtractor.FEATURE_NAMES,
                List.of(0.9, 0.85, 0.7, 1.0, 0.6)
        );

        JobCandidateKnnRecommendation rec = new JobCandidateKnnRecommendation(
                101L, 1, 92.5, 0.925, vector, "High skill and location match"
        );

        assertEquals(101L, rec.getCandidateId());
        assertEquals(1, rec.getRank());
        assertEquals(92.5, rec.getSimilarityScore(), 1e-6);
        assertEquals(0.925, rec.getRawCosineSimilarity(), 1e-6);
        assertEquals(vector, rec.getFeatureVector());
        assertEquals("High skill and location match", rec.getFeatureSummary());

        // Feature transparency accessors
        assertEquals(0.9, rec.getSkillCoverage(), 1e-6);
        assertEquals(0.85, rec.getSkillProficiency(), 1e-6);
        assertEquals(0.7, rec.getExperienceAlignment(), 1e-6);
        assertEquals(1.0, rec.getLocationAlignment(), 1e-6);
        assertEquals(0.6, rec.getKeywordAlignment(), 1e-6);
    }

    @Test
    @DisplayName("Should reject invalid construction arguments")
    void testInvalidConstructionArgumentsThrow() {
        RecommendationFeatureVector vector = RecommendationFeatureVector.of(
                JobCandidateFeatureExtractor.FEATURE_NAMES,
                List.of(1.0, 1.0, 1.0, 1.0, 1.0)
        );

        assertThrows(NullPointerException.class, () ->
                new JobCandidateKnnRecommendation(null, 1, 100.0, 1.0, vector, ""));
        assertThrows(IllegalArgumentException.class, () ->
                new JobCandidateKnnRecommendation(1L, 0, 100.0, 1.0, vector, ""));
        assertThrows(IllegalArgumentException.class, () ->
                new JobCandidateKnnRecommendation(1L, -1, 100.0, 1.0, vector, ""));
        assertThrows(IllegalArgumentException.class, () ->
                new JobCandidateKnnRecommendation(1L, 1, Double.NaN, 1.0, vector, ""));
        assertThrows(IllegalArgumentException.class, () ->
                new JobCandidateKnnRecommendation(1L, 1, 100.0, Double.POSITIVE_INFINITY, vector, ""));
        assertThrows(NullPointerException.class, () ->
                new JobCandidateKnnRecommendation(1L, 1, 100.0, 1.0, null, ""));
    }

    @Test
    @DisplayName("Should support equality, hashCode, and toString")
    void testEqualityAndHashCode() {
        RecommendationFeatureVector v1 = RecommendationFeatureVector.of(
                JobCandidateFeatureExtractor.FEATURE_NAMES, List.of(1.0, 1.0, 1.0, 1.0, 1.0));
        RecommendationFeatureVector v2 = RecommendationFeatureVector.of(
                JobCandidateFeatureExtractor.FEATURE_NAMES, List.of(0.5, 0.5, 0.5, 0.5, 0.5));

        JobCandidateKnnRecommendation r1 = new JobCandidateKnnRecommendation(1L, 1, 100.0, 1.0, v1, "sum");
        JobCandidateKnnRecommendation r2 = new JobCandidateKnnRecommendation(1L, 1, 100.0, 1.0, v1, "sum");
        JobCandidateKnnRecommendation r3 = new JobCandidateKnnRecommendation(1L, 2, 80.0, 0.8, v2, "sum");

        assertEquals(r1, r2);
        assertEquals(r1.hashCode(), r2.hashCode());
        assertNotEquals(r1, r3);
        assertNotNull(r1.toString());
        assertTrue(r1.toString().contains("candidateId=1"));
    }
}
