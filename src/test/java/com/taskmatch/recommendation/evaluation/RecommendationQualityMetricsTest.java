package com.taskmatch.recommendation.evaluation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class RecommendationQualityMetricsTest {

    private static final double EPSILON = 1e-4;

    @Test
    @DisplayName("Precision@K calculates correctly for known hand-calculated example")
    void testPrecisionAtKHandCalculated() {
        // Ground truth: 101: 3, 102: 2, 103: 1, 104: 0, 105: 2
        // Threshold = 2 -> relevant items are {101, 102, 105}
        Map<Long, Integer> groundTruth = Map.of(
                101L, 3,
                102L, 2,
                103L, 1,
                104L, 0,
                105L, 2
        );

        List<Long> ranked = List.of(101L, 103L, 102L, 104L, 105L);

        // K=1: [101] -> 1 relevant / 1 = 1.0
        assertThat(RecommendationQualityMetrics.precisionAtK(ranked, groundTruth, 1)).isEqualTo(1.0);

        // K=3: [101, 103, 102] -> 2 relevant (101, 102) / 3 = 0.6666...
        assertThat(RecommendationQualityMetrics.precisionAtK(ranked, groundTruth, 3))
                .isCloseTo(2.0 / 3.0, within(EPSILON));

        // K=5: [101, 103, 102, 104, 105] -> 3 relevant (101, 102, 105) / 5 = 0.6
        assertThat(RecommendationQualityMetrics.precisionAtK(ranked, groundTruth, 5)).isEqualTo(0.6);

        // K=10: only 5 items available -> 3 relevant / 10 = 0.3
        assertThat(RecommendationQualityMetrics.precisionAtK(ranked, groundTruth, 10)).isEqualTo(0.3);
    }

    @Test
    @DisplayName("Recall@K calculates correctly for known hand-calculated example")
    void testRecallAtKHandCalculated() {
        // Total relevant in ground truth = 3 (101, 102, 105)
        Map<Long, Integer> groundTruth = Map.of(
                101L, 3,
                102L, 2,
                103L, 1,
                104L, 0,
                105L, 2
        );

        List<Long> ranked = List.of(101L, 103L, 102L, 104L, 105L);

        // K=1: [101] -> 1 retrieved / 3 total = 0.3333...
        assertThat(RecommendationQualityMetrics.recallAtK(ranked, groundTruth, 1))
                .isCloseTo(1.0 / 3.0, within(EPSILON));

        // K=3: [101, 103, 102] -> 2 retrieved / 3 total = 0.6666...
        assertThat(RecommendationQualityMetrics.recallAtK(ranked, groundTruth, 3))
                .isCloseTo(2.0 / 3.0, within(EPSILON));

        // K=5: all 3 retrieved / 3 total = 1.0
        assertThat(RecommendationQualityMetrics.recallAtK(ranked, groundTruth, 5)).isEqualTo(1.0);

        // K=10: all 3 retrieved / 3 total = 1.0
        assertThat(RecommendationQualityMetrics.recallAtK(ranked, groundTruth, 10)).isEqualTo(1.0);
    }

    @Test
    @DisplayName("NDCG@K calculates correctly for known hand-calculated example")
    void testNdcgAtKHandCalculated() {
        // Ground truth: 10L: 3, 20L: 2, 30L: 0, 40L: 3
        Map<Long, Integer> groundTruth = Map.of(
                10L, 3,
                20L, 2,
                30L, 0,
                40L, 3
        );

        List<Long> ranked = List.of(10L, 20L, 30L);

        // At K=1:
        // Rank 1 (10L): rel=3 -> gain = 7 / log2(2) = 7.0
        // Ideal at K=1: highest rel is 3 -> IDCG = 7.0
        // NDCG@1 = 7.0 / 7.0 = 1.0
        assertThat(RecommendationQualityMetrics.ndcgAtK(ranked, groundTruth, 1)).isEqualTo(1.0);

        // At K=3:
        // DCG@3 = (2^3-1)/log2(2) + (2^2-1)/log2(3) + (2^0-1)/log2(4)
        //       = 7 / 1.0 + 3 / 1.5849625 + 0 = 7.0 + 1.892789 = 8.892789
        // Ideal sorted: [3, 3, 2, 0]
        // IDCG@3 = 7 / log2(2) + 7 / log2(3) + 3 / log2(4)
        //        = 7.0 + 4.416508 + 1.5 = 12.916508
        // NDCG@3 = 8.892789 / 12.916508 = 0.68848
        double expectedNdcg3 = (7.0 + 3.0 / (Math.log(3.0) / Math.log(2.0)))
                / (7.0 + 7.0 / (Math.log(3.0) / Math.log(2.0)) + 3.0 / 2.0);
        assertThat(RecommendationQualityMetrics.ndcgAtK(ranked, groundTruth, 3))
                .isCloseTo(expectedNdcg3, within(EPSILON));
    }

    @Test
    @DisplayName("NDCG@K equals 1.0 for perfect ideal ranking")
    void testNdcgPerfectRanking() {
        Map<Long, Integer> groundTruth = Map.of(
                1L, 3,
                2L, 3,
                3L, 2,
                4L, 1,
                5L, 0
        );

        List<Long> perfectRanked = List.of(1L, 2L, 3L, 4L, 5L);

        assertThat(RecommendationQualityMetrics.ndcgAtK(perfectRanked, groundTruth, 1)).isEqualTo(1.0);
        assertThat(RecommendationQualityMetrics.ndcgAtK(perfectRanked, groundTruth, 3)).isEqualTo(1.0);
        assertThat(RecommendationQualityMetrics.ndcgAtK(perfectRanked, groundTruth, 5)).isEqualTo(1.0);
        assertThat(RecommendationQualityMetrics.ndcgAtK(perfectRanked, groundTruth, 10)).isEqualTo(1.0);
    }

    @Test
    @DisplayName("Reciprocal Rank: First relevant result at rank 1 produces RR = 1.0")
    void testReciprocalRankFirstRelevantAtRank1() {
        Map<Long, Integer> groundTruth = Map.of(1L, 3, 2L, 0, 3L, 0);
        List<Long> ranked = List.of(1L, 2L, 3L);

        // Standard full-ranking RR
        assertThat(RecommendationQualityMetrics.reciprocalRank(ranked, groundTruth)).isEqualTo(1.0);
        assertThat(RecommendationQualityMetrics.reciprocalRank(ranked, groundTruth, 2)).isEqualTo(1.0);

        // Cutoff RR@K
        assertThat(RecommendationQualityMetrics.reciprocalRankAtK(ranked, groundTruth, 1)).isEqualTo(1.0);
        assertThat(RecommendationQualityMetrics.reciprocalRankAtK(ranked, groundTruth, 5)).isEqualTo(1.0);
    }

    @Test
    @DisplayName("Reciprocal Rank: First relevant result at later ranks (rank 4, rank 15)")
    void testReciprocalRankFirstRelevantAtLaterRank() {
        // Only item 40L is relevant (grade 3), items 10, 20, 30 are not relevant (grade 0)
        Map<Long, Integer> groundTruth = Map.of(10L, 0, 20L, 0, 30L, 0, 40L, 3, 50L, 2);
        List<Long> ranked = List.of(10L, 20L, 30L, 40L, 50L);

        // Standard full-ranking RR: first relevant is at index 3 (rank 4) -> 1.0 / 4.0 = 0.25
        assertThat(RecommendationQualityMetrics.reciprocalRank(ranked, groundTruth)).isEqualTo(0.25);

        // Cutoff RR@3: first relevant is at rank 4 > 3 -> returns 0.0
        assertThat(RecommendationQualityMetrics.reciprocalRankAtK(ranked, groundTruth, 3)).isEqualTo(0.0);

        // Cutoff RR@5: first relevant is at rank 4 <= 5 -> returns 0.25
        assertThat(RecommendationQualityMetrics.reciprocalRankAtK(ranked, groundTruth, 5)).isEqualTo(0.25);

        // First relevant at rank 15
        List<Long> longRanking = new java.util.ArrayList<>();
        for (long i = 1; i <= 20; i++) {
            longRanking.add(i);
        }
        Map<Long, Integer> gtRank15 = Map.of(15L, 3);
        // Full ranking finds item 15L at rank 15 -> 1.0 / 15.0
        assertThat(RecommendationQualityMetrics.reciprocalRank(longRanking, gtRank15))
                .isCloseTo(1.0 / 15.0, within(EPSILON));
        // Cutoff at K=10 returns 0.0 because 15 > 10
        assertThat(RecommendationQualityMetrics.reciprocalRankAtK(longRanking, gtRank15, 10)).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Reciprocal Rank: No relevant result in ranking produces RR = 0.0")
    void testReciprocalRankNoRelevantResult() {
        // Items in ground truth have relevance < 2 (threshold is 2)
        Map<Long, Integer> groundTruth = Map.of(1L, 0, 2L, 1, 3L, 0);
        List<Long> ranked = List.of(1L, 2L, 3L);

        // Standard full-ranking RR
        assertThat(RecommendationQualityMetrics.reciprocalRank(ranked, groundTruth)).isEqualTo(0.0);
        assertThat(RecommendationQualityMetrics.reciprocalRank(ranked, groundTruth, 2)).isEqualTo(0.0);

        // Cutoff RR@K
        assertThat(RecommendationQualityMetrics.reciprocalRankAtK(ranked, groundTruth, 3)).isEqualTo(0.0);
        assertThat(RecommendationQualityMetrics.reciprocalRankAtK(ranked, groundTruth, 10)).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Reciprocal Rank: Empty ranking produces RR = 0.0")
    void testReciprocalRankEmptyRanking() {
        Map<Long, Integer> groundTruth = Map.of(1L, 3, 2L, 2);
        List<Long> empty = Collections.emptyList();

        // Standard full-ranking RR
        assertThat(RecommendationQualityMetrics.reciprocalRank(empty, groundTruth)).isEqualTo(0.0);
        assertThat(RecommendationQualityMetrics.reciprocalRank(empty, groundTruth, 2)).isEqualTo(0.0);

        // Cutoff RR@K
        assertThat(RecommendationQualityMetrics.reciprocalRankAtK(empty, groundTruth, 5)).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Reciprocal Rank: Explicit cutoff behavior comparison (Full Ranking vs RR@K)")
    void testReciprocalRankCutoffBehaviorExplicit() {
        // List of 10 items, first relevant is at rank 7 (item 70L)
        List<Long> ranked = List.of(10L, 20L, 30L, 40L, 50L, 60L, 70L, 80L, 90L, 100L);
        Map<Long, Integer> groundTruth = Map.of(70L, 3, 80L, 2);

        // Standard full-ranking: searches complete list -> rank 7 -> 1.0 / 7.0
        double expectedFull = 1.0 / 7.0;
        assertThat(RecommendationQualityMetrics.reciprocalRank(ranked, groundTruth)).isCloseTo(expectedFull, within(EPSILON));

        // Cutoff K=5: rank 7 is beyond cutoff -> 0.0
        assertThat(RecommendationQualityMetrics.reciprocalRankAtK(ranked, groundTruth, 5)).isEqualTo(0.0);

        // Cutoff K=10: rank 7 is within cutoff -> 1.0 / 7.0
        assertThat(RecommendationQualityMetrics.reciprocalRankAtK(ranked, groundTruth, 10)).isCloseTo(expectedFull, within(EPSILON));
    }

    @Test
    @DisplayName("Mean Reciprocal Rank: Full-ranking MRR vs MRR@K aggregation")
    void testMeanReciprocalRankFullRankingVsAtK() {
        // Query 1: first relevant at rank 1 -> RR = 1.0
        List<Long> q1 = List.of(1L, 2L, 3L, 4L, 5L);
        Map<Long, Integer> gt1 = Map.of(1L, 3);

        // Query 2: first relevant at rank 4 -> RR = 0.25 (full), RR@3 = 0.0, RR@5 = 0.25
        List<Long> q2 = List.of(10L, 20L, 30L, 40L, 50L);
        Map<Long, Integer> gt2 = Map.of(40L, 2);

        List<List<Long>> queries = List.of(q1, q2);
        List<Map<Long, Integer>> gts = List.of(gt1, gt2);

        // Standard full-ranking MRR = (1.0 + 0.25) / 2 = 0.625
        assertThat(RecommendationQualityMetrics.meanReciprocalRank(queries, gts)).isEqualTo(0.625);

        // Cutoff MRR@3 = (1.0 + 0.0) / 2 = 0.5
        assertThat(RecommendationQualityMetrics.meanReciprocalRankAtK(queries, gts, 3)).isEqualTo(0.5);

        // Cutoff MRR@5 = (1.0 + 0.25) / 2 = 0.625
        assertThat(RecommendationQualityMetrics.meanReciprocalRankAtK(queries, gts, 5)).isEqualTo(0.625);
    }

    @Test
    @DisplayName("Edge Case: Empty recommendations list returns 0.0 for all metrics")
    void testEmptyRecommendations() {
        Map<Long, Integer> groundTruth = Map.of(1L, 3, 2L, 2);
        List<Long> empty = Collections.emptyList();

        assertThat(RecommendationQualityMetrics.precisionAtK(empty, groundTruth, 5)).isEqualTo(0.0);
        assertThat(RecommendationQualityMetrics.recallAtK(empty, groundTruth, 5)).isEqualTo(0.0);
        assertThat(RecommendationQualityMetrics.ndcgAtK(empty, groundTruth, 5)).isEqualTo(0.0);
        assertThat(RecommendationQualityMetrics.reciprocalRank(empty, groundTruth)).isEqualTo(0.0);
        assertThat(RecommendationQualityMetrics.reciprocalRankAtK(empty, groundTruth, 5)).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Edge Case: Empty ground truth returns 0.0 for all metrics")
    void testEmptyGroundTruth() {
        List<Long> ranked = List.of(1L, 2L, 3L);
        Map<Long, Integer> emptyGt = Collections.emptyMap();

        assertThat(RecommendationQualityMetrics.precisionAtK(ranked, emptyGt, 3)).isEqualTo(0.0);
        assertThat(RecommendationQualityMetrics.recallAtK(ranked, emptyGt, 3)).isEqualTo(0.0);
        assertThat(RecommendationQualityMetrics.ndcgAtK(ranked, emptyGt, 3)).isEqualTo(0.0);
        assertThat(RecommendationQualityMetrics.reciprocalRank(ranked, emptyGt)).isEqualTo(0.0);
        assertThat(RecommendationQualityMetrics.reciprocalRankAtK(ranked, emptyGt, 3)).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Edge Case: No relevant items in ground truth returns 0.0 for all metrics")
    void testNoRelevantItemsInGroundTruth() {
        // All items have relevance 0 or 1, threshold is 2
        Map<Long, Integer> groundTruth = Map.of(1L, 1, 2L, 0, 3L, 1);
        List<Long> ranked = List.of(1L, 2L, 3L);

        assertThat(RecommendationQualityMetrics.precisionAtK(ranked, groundTruth, 3)).isEqualTo(0.0);
        assertThat(RecommendationQualityMetrics.recallAtK(ranked, groundTruth, 3)).isEqualTo(0.0);
        assertThat(RecommendationQualityMetrics.ndcgAtK(ranked, groundTruth, 3)).isGreaterThan(0.0); // rel=1 has non-zero gain in NDCG
        assertThat(RecommendationQualityMetrics.reciprocalRank(ranked, groundTruth)).isEqualTo(0.0);
        assertThat(RecommendationQualityMetrics.reciprocalRankAtK(ranked, groundTruth, 3)).isEqualTo(0.0);

        // Completely zero ground truth
        Map<Long, Integer> zeroGt = Map.of(1L, 0, 2L, 0);
        assertThat(RecommendationQualityMetrics.ndcgAtK(ranked, zeroGt, 3)).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Edge Case: Duplicate recommendation IDs are deduplicated and subsequent instances provide 0 gain")
    void testDuplicateRecommendationIds() {
        Map<Long, Integer> groundTruth = Map.of(1L, 3, 2L, 2);
        // Duplicate 1L at rank 1 and rank 2
        List<Long> withDuplicates = List.of(1L, 1L, 2L);

        // K=2: [1L, 1L] -> only 1 unique relevant item -> precision = 1 / 2 = 0.5
        assertThat(RecommendationQualityMetrics.precisionAtK(withDuplicates, groundTruth, 2)).isEqualTo(0.5);

        // Recall@2: only 1 relevant retrieved out of 2 total -> 1 / 2 = 0.5
        assertThat(RecommendationQualityMetrics.recallAtK(withDuplicates, groundTruth, 2)).isEqualTo(0.5);

        // DCG@2: 1L gives gain at rank 1, duplicate 1L gives 0 gain at rank 2
        double expectedDcg = (Math.pow(2.0, 3) - 1.0) / 1.0;
        assertThat(RecommendationQualityMetrics.dcgAtK(withDuplicates, groundTruth, 2)).isEqualTo(expectedDcg);
    }

    @Test
    @DisplayName("Edge Case: Unjudged items in ground truth default to relevance 0")
    void testUnjudgedItemsDefaultToZero() {
        Map<Long, Integer> groundTruth = Map.of(1L, 3);
        // Candidate 99L is not in ground truth
        List<Long> ranked = List.of(99L, 1L);

        assertThat(RecommendationQualityMetrics.precisionAtK(ranked, groundTruth, 1)).isEqualTo(0.0);
        assertThat(RecommendationQualityMetrics.reciprocalRank(ranked, groundTruth, 2)).isEqualTo(0.5);
    }

    @Test
    @DisplayName("Edge Case: Invalid k throws IllegalArgumentException")
    void testInvalidKThrows() {
        Map<Long, Integer> gt = Map.of(1L, 2);
        List<Long> ranked = List.of(1L);

        assertThatThrownBy(() -> RecommendationQualityMetrics.precisionAtK(ranked, gt, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RecommendationQualityMetrics.recallAtK(ranked, gt, -1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RecommendationQualityMetrics.ndcgAtK(ranked, gt, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RecommendationQualityMetrics.reciprocalRankAtK(ranked, gt, -5))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Aggregate metrics across multiple queries calculate correctly")
    void testAggregateMetrics() {
        Map<Long, Integer> gt1 = Map.of(1L, 3, 2L, 2, 3L, 0);
        Map<Long, Integer> gt2 = Map.of(4L, 3, 5L, 0, 6L, 0);

        List<Long> q1 = List.of(1L, 2L, 3L); // K=2 -> precision = 2/2 = 1.0, recall = 2/2 = 1.0, RR = 1.0
        List<Long> q2 = List.of(5L, 4L, 6L); // K=2 -> precision = 1/2 = 0.5, recall = 1/1 = 1.0, RR = 0.5

        List<List<Long>> queries = List.of(q1, q2);
        List<Map<Long, Integer>> gts = List.of(gt1, gt2);

        // Mean Precision@2 = (1.0 + 0.5) / 2 = 0.75
        assertThat(RecommendationQualityMetrics.meanPrecisionAtK(queries, gts, 2, 2)).isEqualTo(0.75);

        // Mean Recall@2 = (1.0 + 1.0) / 2 = 1.0
        assertThat(RecommendationQualityMetrics.meanRecallAtK(queries, gts, 2, 2)).isEqualTo(1.0);

        // Mean Reciprocal Rank (Full Ranking) = (1.0 + 0.5) / 2 = 0.75
        assertThat(RecommendationQualityMetrics.meanReciprocalRank(queries, gts, 2)).isEqualTo(0.75);
        assertThat(RecommendationQualityMetrics.meanReciprocalRank(queries, gts)).isEqualTo(0.75);

        // Mean Reciprocal Rank At K=2 = (1.0 + 0.5) / 2 = 0.75
        assertThat(RecommendationQualityMetrics.meanReciprocalRankAtK(queries, gts, 2, 2)).isEqualTo(0.75);
        assertThat(RecommendationQualityMetrics.meanReciprocalRankAtK(queries, gts, 2)).isEqualTo(0.75);
    }
}
