package com.taskmatch.recommendation.intelligence;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("KnnRecommendationRanker Tests")
class KnnRecommendationRankerTest {

    private KnnRecommendationRanker ranker;

    @BeforeEach
    void setUp() {
        ranker = new KnnRecommendationRanker();
    }

    @Test
    @DisplayName("Should rank candidates in descending order of Cosine similarity")
    void testRankingOrderWithCosineSimilarity() {
        RecommendationFeatureVector target = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(1.0, 1.0));

        // c1: (1, 1) -> cos = 1.0
        // c2: (1, 0) -> cos ~= 0.707
        // c3: (0, 1) -> cos ~= 0.707
        // c4: (-1, -1) -> cos = -1.0
        List<KnnCandidate<Long>> candidates = List.of(
                KnnCandidate.of(4L, RecommendationFeatureVector.of(List.of("f1", "f2"), List.of(-1.0, -1.0))),
                KnnCandidate.of(1L, RecommendationFeatureVector.of(List.of("f1", "f2"), List.of(1.0, 1.0))),
                KnnCandidate.of(2L, RecommendationFeatureVector.of(List.of("f1", "f2"), List.of(1.0, 0.0)))
        );

        KnnRecommendationResult<Long> result = ranker.rank(target, candidates, 3);

        assertEquals("COSINE", result.getMetricName());
        assertEquals(3, result.getRequestedK());
        assertEquals(3, result.size());

        assertEquals(1L, result.getItems().get(0).getId());
        assertEquals(1, result.getItems().get(0).getRank());
        assertEquals(1.0, result.getItems().get(0).getScore(), 1e-5);

        assertEquals(2L, result.getItems().get(1).getId());
        assertEquals(2, result.getItems().get(1).getRank());

        assertEquals(4L, result.getItems().get(2).getId());
        assertEquals(3, result.getItems().get(2).getRank());
    }

    @Test
    @DisplayName("Should rank candidates in ascending order of Euclidean distance")
    void testRankingOrderWithEuclideanDistance() {
        EuclideanDistanceMetric euclidean = new EuclideanDistanceMetric();
        KnnRecommendationRanker euclideanRanker = new KnnRecommendationRanker(euclidean);

        RecommendationFeatureVector target = RecommendationFeatureVector.of(
                List.of("x", "y"), List.of(0.0, 0.0));

        // c1: (0, 0) -> dist = 0.0
        // c2: (3, 4) -> dist = 5.0
        // c3: (1, 1) -> dist = sqrt(2) ~= 1.414
        List<KnnCandidate<String>> candidates = List.of(
                KnnCandidate.of("far", RecommendationFeatureVector.of(List.of("x", "y"), List.of(3.0, 4.0))),
                KnnCandidate.of("closest", RecommendationFeatureVector.of(List.of("x", "y"), List.of(0.0, 0.0))),
                KnnCandidate.of("medium", RecommendationFeatureVector.of(List.of("x", "y"), List.of(1.0, 1.0)))
        );

        KnnRecommendationResult<String> result = euclideanRanker.rank(target, candidates, 3);

        assertEquals("EUCLIDEAN_DISTANCE", result.getMetricName());
        assertEquals(3, result.size());

        assertEquals("closest", result.getItems().get(0).getId());
        assertEquals(1, result.getItems().get(0).getRank());
        assertEquals(0.0, result.getItems().get(0).getScore(), 1e-6);

        assertEquals("medium", result.getItems().get(1).getId());
        assertEquals(2, result.getItems().get(1).getRank());
        assertEquals(Math.sqrt(2), result.getItems().get(1).getScore(), 1e-5);

        assertEquals("far", result.getItems().get(2).getId());
        assertEquals(3, result.getItems().get(2).getRank());
        assertEquals(5.0, result.getItems().get(2).getScore(), 1e-6);
    }

    @Test
    @DisplayName("Should truncate results to requested K")
    void testKTruncation() {
        RecommendationFeatureVector target = RecommendationFeatureVector.of(
                List.of("f1"), List.of(1.0));

        List<KnnCandidate<Integer>> candidates = List.of(
                KnnCandidate.of(1, RecommendationFeatureVector.of(List.of("f1"), List.of(1.0))),
                KnnCandidate.of(2, RecommendationFeatureVector.of(List.of("f1"), List.of(0.9))),
                KnnCandidate.of(3, RecommendationFeatureVector.of(List.of("f1"), List.of(0.8))),
                KnnCandidate.of(4, RecommendationFeatureVector.of(List.of("f1"), List.of(0.7)))
        );

        KnnRecommendationResult<Integer> result = ranker.rank(target, candidates, 2);

        assertEquals(2, result.getRequestedK());
        assertEquals(2, result.size());
        assertEquals(1, result.getItems().get(0).getId());
        assertEquals(2, result.getItems().get(1).getId());
    }

    @Test
    @DisplayName("Should handle K larger than available candidate count")
    void testKLargerThanCandidateCount() {
        RecommendationFeatureVector target = RecommendationFeatureVector.of(
                List.of("f1"), List.of(1.0));

        List<KnnCandidate<Long>> candidates = List.of(
                KnnCandidate.of(10L, RecommendationFeatureVector.of(List.of("f1"), List.of(1.0))),
                KnnCandidate.of(20L, RecommendationFeatureVector.of(List.of("f1"), List.of(0.5)))
        );

        KnnRecommendationResult<Long> result = ranker.rank(target, candidates, 10);

        assertEquals(10, result.getRequestedK());
        assertEquals(2, result.size());
    }

    @Test
    @DisplayName("Should break score ties deterministically by subject ID")
    void testDeterministicTieBreakingBySubjectId() {
        RecommendationFeatureVector target = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(1.0, 1.0));

        // Both candidates have identical feature vectors and identical cosine score (1.0)
        List<KnnCandidate<Long>> candidates = List.of(
                KnnCandidate.of(99L, RecommendationFeatureVector.of(List.of("f1", "f2"), List.of(1.0, 1.0))),
                KnnCandidate.of(12L, RecommendationFeatureVector.of(List.of("f1", "f2"), List.of(1.0, 1.0))),
                KnnCandidate.of(45L, RecommendationFeatureVector.of(List.of("f1", "f2"), List.of(1.0, 1.0)))
        );

        KnnRecommendationResult<Long> result = ranker.rank(target, candidates, 3);

        assertEquals(3, result.size());
        // Natural ordering of Long IDs: 12L < 45L < 99L
        assertEquals(12L, result.getItems().get(0).getId());
        assertEquals(45L, result.getItems().get(1).getId());
        assertEquals(99L, result.getItems().get(2).getId());
    }

    @Test
    @DisplayName("Should reject invalid K <= 0")
    void testInvalidKThrows() {
        RecommendationFeatureVector target = RecommendationFeatureVector.of(
                List.of("f1"), List.of(1.0));
        List<KnnCandidate<Long>> candidates = List.of(
                KnnCandidate.of(1L, target));

        assertThrows(IllegalArgumentException.class, () -> ranker.rank(target, candidates, 0));
        assertThrows(IllegalArgumentException.class, () -> ranker.rank(target, candidates, -5));
    }

    @Test
    @DisplayName("Should return empty result when candidate list is empty")
    void testEmptyCandidatesReturnsEmptyResult() {
        RecommendationFeatureVector target = RecommendationFeatureVector.of(
                List.of("f1"), List.of(1.0));

        KnnRecommendationResult<Long> result = ranker.rank(target, List.of(), 5);

        assertTrue(result.isEmpty());
        assertEquals(0, result.size());
        assertEquals(5, result.getRequestedK());
    }

    @Test
    @DisplayName("Should reject null target, candidates list, or candidate element")
    void testNullInputsThrow() {
        RecommendationFeatureVector target = RecommendationFeatureVector.of(
                List.of("f1"), List.of(1.0));

        assertThrows(IllegalArgumentException.class, () -> ranker.rank(null, List.of(), 5));
        assertThrows(IllegalArgumentException.class, () -> ranker.rank(target, null, 5));

        List<KnnCandidate<Long>> withNull = new java.util.ArrayList<>();
        withNull.add(null);
        assertThrows(IllegalArgumentException.class, () -> ranker.rank(target, withNull, 5));
    }

    @Test
    @DisplayName("Should throw when candidate vector dimension mismatches target vector")
    void testCandidateDimensionMismatchThrows() {
        RecommendationFeatureVector target = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(1.0, 1.0));
        List<KnnCandidate<Long>> candidates = List.of(
                KnnCandidate.of(1L, RecommendationFeatureVector.of(List.of("f1"), List.of(1.0))));

        assertThrows(IllegalArgumentException.class, () -> ranker.rank(target, candidates, 5));
    }
}
