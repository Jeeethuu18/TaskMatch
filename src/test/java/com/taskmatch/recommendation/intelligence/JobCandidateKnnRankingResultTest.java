package com.taskmatch.recommendation.intelligence;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("JobCandidateKnnRankingResult Tests")
class JobCandidateKnnRankingResultTest {

    @Test
    @DisplayName("Should construct result and expose properties and collection helpers")
    void testValidConstructionAndAccessors() {
        RecommendationFeatureVector vector = RecommendationFeatureVector.of(
                JobCandidateFeatureExtractor.FEATURE_NAMES, List.of(1.0, 1.0, 1.0, 1.0, 1.0));
        JobCandidateKnnRecommendation item = new JobCandidateKnnRecommendation(
                10L, 1, 100.0, 1.0, vector, "Ideal match");

        JobCandidateKnnRankingResult result = new JobCandidateKnnRankingResult(
                100L, 5, 20, "COSINE", List.of(item));

        assertEquals(100L, result.getJobId());
        assertEquals(5, result.getRequestedK());
        assertEquals(20, result.getTotalEvaluated());
        assertEquals("COSINE", result.getMetricName());
        assertEquals(1, result.size());
        assertFalse(result.isEmpty());
        assertEquals(item, result.getRankedCandidates().get(0));
    }

    @Test
    @DisplayName("Should handle empty result list correctly")
    void testEmptyResult() {
        JobCandidateKnnRankingResult result = new JobCandidateKnnRankingResult(
                100L, 10, 0, "COSINE", List.of());

        assertTrue(result.isEmpty());
        assertEquals(0, result.size());
        assertEquals(10, result.getRequestedK());
        assertEquals(0, result.getTotalEvaluated());
    }

    @Test
    @DisplayName("Should reject invalid construction arguments")
    void testInvalidConstructionArgumentsThrow() {
        assertThrows(NullPointerException.class, () ->
                new JobCandidateKnnRankingResult(null, 10, 5, "COSINE", List.of()));
        assertThrows(IllegalArgumentException.class, () ->
                new JobCandidateKnnRankingResult(1L, 0, 5, "COSINE", List.of()));
        assertThrows(IllegalArgumentException.class, () ->
                new JobCandidateKnnRankingResult(1L, -1, 5, "COSINE", List.of()));
        assertThrows(IllegalArgumentException.class, () ->
                new JobCandidateKnnRankingResult(1L, 10, -1, "COSINE", List.of()));
        assertThrows(IllegalArgumentException.class, () ->
                new JobCandidateKnnRankingResult(1L, 10, 5, null, List.of()));
        assertThrows(IllegalArgumentException.class, () ->
                new JobCandidateKnnRankingResult(1L, 10, 5, "   ", List.of()));
    }

    @Test
    @DisplayName("Should support equality, hashCode, and toString")
    void testEqualityAndHashCode() {
        JobCandidateKnnRankingResult r1 = new JobCandidateKnnRankingResult(
                1L, 5, 10, "COSINE", List.of());
        JobCandidateKnnRankingResult r2 = new JobCandidateKnnRankingResult(
                1L, 5, 10, "COSINE", List.of());
        JobCandidateKnnRankingResult r3 = new JobCandidateKnnRankingResult(
                2L, 5, 10, "COSINE", List.of());

        assertEquals(r1, r2);
        assertEquals(r1.hashCode(), r2.hashCode());
        assertNotEquals(r1, r3);
        assertNotNull(r1.toString());
        assertTrue(r1.toString().contains("jobId=1"));
    }
}
