package com.taskmatch.recommendation.evaluation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Standard Information Retrieval (IR) evaluation metrics calculator for recommendation systems.
 *
 * <p>Provides deterministic, mathematically rigorous implementations of:
 * <ul>
 *   <li><b>Precision@K</b>: Proportion of top-K recommended items that are relevant (rel &ge; threshold).</li>
 *   <li><b>Recall@K</b>: Proportion of all relevant ground-truth items retrieved in top-K.</li>
 *   <li><b>NDCG@K</b>: Normalized Discounted Cumulative Gain at rank K using graded relevance (0–3)
 *       and exponential gain: {@code gain(rel) = 2^rel - 1} with logarithmic discount: {@code log2(rank + 1)}.</li>
 *   <li><b>Mean Reciprocal Rank (MRR)</b>: Reciprocal rank of the first relevant item retrieved in top-K.</li>
 * </ul>
 * </p>
 *
 * <p>Edge case conventions:
 * <ul>
 *   <li>Empty recommendation list: all metrics return 0.0.</li>
 *   <li>Zero relevant items in ground truth: Precision@K returns 0.0; Recall@K returns 0.0; NDCG@K returns 0.0; MRR returns 0.0.</li>
 *   <li>K larger than available recommendations: Precision@K divides by K (standard IR definition); Recall and NDCG evaluate available items.</li>
 *   <li>Duplicate recommendation IDs: only the first occurrence contributes to relevance/gain; duplicate occurrences contribute 0.0 gain.</li>
 *   <li>Unjudged / missing items in ground truth: assigned relevance 0 (not relevant).</li>
 *   <li>All metric results are guaranteed finite, non-NaN, and bounded in [0.0, 1.0].</li>
 * </ul>
 * </p>
 */
public final class RecommendationQualityMetrics {

    public static final int DEFAULT_RELEVANCE_THRESHOLD = 2; // Graded scale 0-3: 2 and 3 are relevant

    private static final double LN_2 = Math.log(2.0);

    private RecommendationQualityMetrics() {
        // Utility class
    }

    /**
     * Calculates Precision@K for a single query ranking.
     *
     * @param rankedIds recommended item IDs ordered from rank 1 to N
     * @param groundTruth relevance map from item ID to integer relevance grade (0–3)
     * @param k rank cutoff (must be &gt; 0)
     * @param relevanceThreshold minimum relevance grade to count as relevant (e.g. 2)
     * @return precision at K bounded in [0.0, 1.0]
     */
    public static double precisionAtK(
            List<Long> rankedIds,
            Map<Long, Integer> groundTruth,
            int k,
            int relevanceThreshold) {
        if (k <= 0) {
            throw new IllegalArgumentException("k must be greater than 0: " + k);
        }
        if (rankedIds == null || rankedIds.isEmpty() || groundTruth == null || groundTruth.isEmpty()) {
            return 0.0;
        }

        int limit = Math.min(k, rankedIds.size());
        Set<Long> seenIds = new HashSet<>();
        int relevantCount = 0;

        for (int i = 0; i < limit; i++) {
            Long id = rankedIds.get(i);
            if (id != null && seenIds.add(id)) {
                int rel = groundTruth.getOrDefault(id, 0);
                if (rel >= relevanceThreshold) {
                    relevantCount++;
                }
            }
        }

        double precision = (double) relevantCount / k;
        return sanitizeMetric(precision);
    }

    /**
     * Calculates Precision@K with default relevance threshold of 2.
     */
    public static double precisionAtK(List<Long> rankedIds, Map<Long, Integer> groundTruth, int k) {
        return precisionAtK(rankedIds, groundTruth, k, DEFAULT_RELEVANCE_THRESHOLD);
    }

    /**
     * Calculates Recall@K for a single query ranking.
     *
     * @param rankedIds recommended item IDs ordered from rank 1 to N
     * @param groundTruth relevance map from item ID to integer relevance grade (0–3)
     * @param k rank cutoff (must be &gt; 0)
     * @param relevanceThreshold minimum relevance grade to count as relevant (e.g. 2)
     * @return recall at K bounded in [0.0, 1.0]
     */
    public static double recallAtK(
            List<Long> rankedIds,
            Map<Long, Integer> groundTruth,
            int k,
            int relevanceThreshold) {
        if (k <= 0) {
            throw new IllegalArgumentException("k must be greater than 0: " + k);
        }
        if (groundTruth == null || groundTruth.isEmpty()) {
            return 0.0;
        }

        long totalRelevantInGroundTruth = groundTruth.values().stream()
                .filter(Objects::nonNull)
                .filter(rel -> rel >= relevanceThreshold)
                .count();

        if (totalRelevantInGroundTruth == 0) {
            // When no relevant items exist in ground truth, recall is defined as 0.0
            return 0.0;
        }

        if (rankedIds == null || rankedIds.isEmpty()) {
            return 0.0;
        }

        int limit = Math.min(k, rankedIds.size());
        Set<Long> seenIds = new HashSet<>();
        int retrievedRelevantCount = 0;

        for (int i = 0; i < limit; i++) {
            Long id = rankedIds.get(i);
            if (id != null && seenIds.add(id)) {
                int rel = groundTruth.getOrDefault(id, 0);
                if (rel >= relevanceThreshold) {
                    retrievedRelevantCount++;
                }
            }
        }

        double recall = (double) retrievedRelevantCount / totalRelevantInGroundTruth;
        return sanitizeMetric(recall);
    }

    /**
     * Calculates Recall@K with default relevance threshold of 2.
     */
    public static double recallAtK(List<Long> rankedIds, Map<Long, Integer> groundTruth, int k) {
        return recallAtK(rankedIds, groundTruth, k, DEFAULT_RELEVANCE_THRESHOLD);
    }

    /**
     * Calculates Discounted Cumulative Gain at rank K (DCG@K).
     *
     * <p>Formula: {@code sum_{i=1}^{min(k, N)} (2^rel(i) - 1) / log2(i + 1)}</p>
     */
    public static double dcgAtK(List<Long> rankedIds, Map<Long, Integer> groundTruth, int k) {
        if (k <= 0) {
            throw new IllegalArgumentException("k must be greater than 0: " + k);
        }
        if (rankedIds == null || rankedIds.isEmpty() || groundTruth == null || groundTruth.isEmpty()) {
            return 0.0;
        }

        int limit = Math.min(k, rankedIds.size());
        Set<Long> seenIds = new HashSet<>();
        double dcg = 0.0;

        for (int i = 0; i < limit; i++) {
            Long id = rankedIds.get(i);
            int rel = 0;
            if (id != null && seenIds.add(id)) {
                rel = Math.max(0, groundTruth.getOrDefault(id, 0));
            }
            if (rel > 0) {
                double gain = Math.pow(2.0, rel) - 1.0;
                double discount = Math.log(i + 2.0) / LN_2; // log2(i + 2), i is 0-indexed so rank is i+1 -> log2(rank + 1)
                dcg += gain / discount;
            }
        }

        return dcg;
    }

    /**
     * Calculates Ideal Discounted Cumulative Gain at rank K (IDCG@K).
     *
     * <p>Sorts all ground-truth relevance grades in descending order and calculates DCG@K.</p>
     */
    public static double idcgAtK(Map<Long, Integer> groundTruth, int k) {
        if (k <= 0) {
            throw new IllegalArgumentException("k must be greater than 0: " + k);
        }
        if (groundTruth == null || groundTruth.isEmpty()) {
            return 0.0;
        }

        List<Integer> sortedRelevances = new ArrayList<>(groundTruth.values().stream()
                .filter(Objects::nonNull)
                .filter(rel -> rel > 0)
                .toList());

        sortedRelevances.sort(Collections.reverseOrder());

        int limit = Math.min(k, sortedRelevances.size());
        double idcg = 0.0;

        for (int i = 0; i < limit; i++) {
            int rel = sortedRelevances.get(i);
            double gain = Math.pow(2.0, rel) - 1.0;
            double discount = Math.log(i + 2.0) / LN_2;
            idcg += gain / discount;
        }

        return idcg;
    }

    /**
     * Calculates Normalized Discounted Cumulative Gain at rank K (NDCG@K).
     *
     * <p>Formula: {@code DCG@K / IDCG@K}. If IDCG is 0.0, NDCG is defined as 0.0.</p>
     */
    public static double ndcgAtK(List<Long> rankedIds, Map<Long, Integer> groundTruth, int k) {
        if (k <= 0) {
            throw new IllegalArgumentException("k must be greater than 0: " + k);
        }
        if (rankedIds == null || rankedIds.isEmpty() || groundTruth == null || groundTruth.isEmpty()) {
            return 0.0;
        }

        double idcg = idcgAtK(groundTruth, k);
        if (idcg <= 0.0) {
            return 0.0;
        }

        double dcg = dcgAtK(rankedIds, groundTruth, k);
        double ndcg = dcg / idcg;
        return sanitizeMetric(ndcg);
    }

    /**
     * Calculates standard full-ranking Reciprocal Rank (RR) for a single query ranking.
     *
     * <p>Formula: {@code 1.0 / first_relevant_rank} where relevance &ge; relevanceThreshold.
     * Scans the entire evaluated ranking. If no relevant item exists in the ranking, returns 0.0.</p>
     *
     * @param rankedIds recommended item IDs ordered from rank 1 to N
     * @param groundTruth relevance map from item ID to integer relevance grade (0–3)
     * @param relevanceThreshold minimum relevance grade to count as relevant (e.g. 2)
     * @return reciprocal rank bounded in [0.0, 1.0]
     */
    public static double reciprocalRank(
            List<Long> rankedIds,
            Map<Long, Integer> groundTruth,
            int relevanceThreshold) {
        if (rankedIds == null || rankedIds.isEmpty() || groundTruth == null || groundTruth.isEmpty()) {
            return 0.0;
        }

        Set<Long> seenIds = new HashSet<>();

        for (int i = 0; i < rankedIds.size(); i++) {
            Long id = rankedIds.get(i);
            if (id != null && seenIds.add(id)) {
                int rel = groundTruth.getOrDefault(id, 0);
                if (rel >= relevanceThreshold) {
                    return 1.0 / (i + 1);
                }
            }
        }

        return 0.0;
    }

    /**
     * Calculates standard full-ranking Reciprocal Rank with default relevance threshold of 2.
     */
    public static double reciprocalRank(List<Long> rankedIds, Map<Long, Integer> groundTruth) {
        return reciprocalRank(rankedIds, groundTruth, DEFAULT_RELEVANCE_THRESHOLD);
    }

    /**
     * Calculates Reciprocal Rank with an explicit cutoff K (RR@K).
     *
     * <p>Returns {@code 1.0 / first_relevant_rank} if a relevant item (rel &ge; relevanceThreshold)
     * occurs within rank &le; K. If no relevant item is found within rank &le; K, returns 0.0.</p>
     *
     * @param rankedIds recommended item IDs ordered from rank 1 to N
     * @param groundTruth relevance map from item ID to integer relevance grade (0–3)
     * @param k rank cutoff (must be &gt; 0)
     * @param relevanceThreshold minimum relevance grade to count as relevant (e.g. 2)
     * @return reciprocal rank at K bounded in [0.0, 1.0]
     */
    public static double reciprocalRankAtK(
            List<Long> rankedIds,
            Map<Long, Integer> groundTruth,
            int k,
            int relevanceThreshold) {
        if (k <= 0) {
            throw new IllegalArgumentException("k must be greater than 0: " + k);
        }
        if (rankedIds == null || rankedIds.isEmpty() || groundTruth == null || groundTruth.isEmpty()) {
            return 0.0;
        }

        int limit = Math.min(k, rankedIds.size());
        Set<Long> seenIds = new HashSet<>();

        for (int i = 0; i < limit; i++) {
            Long id = rankedIds.get(i);
            if (id != null && seenIds.add(id)) {
                int rel = groundTruth.getOrDefault(id, 0);
                if (rel >= relevanceThreshold) {
                    return 1.0 / (i + 1);
                }
            }
        }

        return 0.0;
    }

    /**
     * Calculates Reciprocal Rank at K with default relevance threshold of 2.
     */
    public static double reciprocalRankAtK(List<Long> rankedIds, Map<Long, Integer> groundTruth, int k) {
        return reciprocalRankAtK(rankedIds, groundTruth, k, DEFAULT_RELEVANCE_THRESHOLD);
    }

    /**
     * Calculates Mean Precision@K across multiple queries.
     */
    public static double meanPrecisionAtK(
            List<List<Long>> queryRankings,
            List<Map<Long, Integer>> queryGroundTruths,
            int k,
            int relevanceThreshold) {
        validateQueryLists(queryRankings, queryGroundTruths);
        if (queryRankings.isEmpty()) {
            return 0.0;
        }
        double sum = 0.0;
        for (int i = 0; i < queryRankings.size(); i++) {
            sum += precisionAtK(queryRankings.get(i), queryGroundTruths.get(i), k, relevanceThreshold);
        }
        return sanitizeMetric(sum / queryRankings.size());
    }

    /**
     * Calculates Mean Precision@K with default relevance threshold of 2.
     */
    public static double meanPrecisionAtK(
            List<List<Long>> queryRankings,
            List<Map<Long, Integer>> queryGroundTruths,
            int k) {
        return meanPrecisionAtK(queryRankings, queryGroundTruths, k, DEFAULT_RELEVANCE_THRESHOLD);
    }

    /**
     * Calculates Mean Recall@K across multiple queries.
     */
    public static double meanRecallAtK(
            List<List<Long>> queryRankings,
            List<Map<Long, Integer>> queryGroundTruths,
            int k,
            int relevanceThreshold) {
        validateQueryLists(queryRankings, queryGroundTruths);
        if (queryRankings.isEmpty()) {
            return 0.0;
        }
        double sum = 0.0;
        for (int i = 0; i < queryRankings.size(); i++) {
            sum += recallAtK(queryRankings.get(i), queryGroundTruths.get(i), k, relevanceThreshold);
        }
        return sanitizeMetric(sum / queryRankings.size());
    }

    /**
     * Calculates Mean Recall@K with default relevance threshold of 2.
     */
    public static double meanRecallAtK(
            List<List<Long>> queryRankings,
            List<Map<Long, Integer>> queryGroundTruths,
            int k) {
        return meanRecallAtK(queryRankings, queryGroundTruths, k, DEFAULT_RELEVANCE_THRESHOLD);
    }

    /**
     * Calculates Mean NDCG@K across multiple queries.
     */
    public static double meanNdcgAtK(
            List<List<Long>> queryRankings,
            List<Map<Long, Integer>> queryGroundTruths,
            int k) {
        validateQueryLists(queryRankings, queryGroundTruths);
        if (queryRankings.isEmpty()) {
            return 0.0;
        }
        double sum = 0.0;
        for (int i = 0; i < queryRankings.size(); i++) {
            sum += ndcgAtK(queryRankings.get(i), queryGroundTruths.get(i), k);
        }
        return sanitizeMetric(sum / queryRankings.size());
    }

    /**
     * Calculates standard full-ranking Mean Reciprocal Rank (MRR) across multiple queries.
     *
     * <p>Averages RR(q) over all evaluated queries without rank cutoff.</p>
     */
    public static double meanReciprocalRank(
            List<List<Long>> queryRankings,
            List<Map<Long, Integer>> queryGroundTruths,
            int relevanceThreshold) {
        validateQueryLists(queryRankings, queryGroundTruths);
        if (queryRankings.isEmpty()) {
            return 0.0;
        }
        double sum = 0.0;
        for (int i = 0; i < queryRankings.size(); i++) {
            sum += reciprocalRank(queryRankings.get(i), queryGroundTruths.get(i), relevanceThreshold);
        }
        return sanitizeMetric(sum / queryRankings.size());
    }

    /**
     * Calculates standard full-ranking Mean Reciprocal Rank (MRR) with default relevance threshold of 2.
     */
    public static double meanReciprocalRank(
            List<List<Long>> queryRankings,
            List<Map<Long, Integer>> queryGroundTruths) {
        return meanReciprocalRank(queryRankings, queryGroundTruths, DEFAULT_RELEVANCE_THRESHOLD);
    }

    /**
     * Calculates Mean Reciprocal Rank at rank cutoff K (MRR@K) across multiple queries.
     */
    public static double meanReciprocalRankAtK(
            List<List<Long>> queryRankings,
            List<Map<Long, Integer>> queryGroundTruths,
            int k,
            int relevanceThreshold) {
        validateQueryLists(queryRankings, queryGroundTruths);
        if (queryRankings.isEmpty()) {
            return 0.0;
        }
        double sum = 0.0;
        for (int i = 0; i < queryRankings.size(); i++) {
            sum += reciprocalRankAtK(queryRankings.get(i), queryGroundTruths.get(i), k, relevanceThreshold);
        }
        return sanitizeMetric(sum / queryRankings.size());
    }

    /**
     * Calculates Mean Reciprocal Rank at rank cutoff K with default relevance threshold of 2.
     */
    public static double meanReciprocalRankAtK(
            List<List<Long>> queryRankings,
            List<Map<Long, Integer>> queryGroundTruths,
            int k) {
        return meanReciprocalRankAtK(queryRankings, queryGroundTruths, k, DEFAULT_RELEVANCE_THRESHOLD);
    }

    /**
     * Rounds a metric value to 4 decimal places for reporting clarity.
     */
    public static double roundMetric(double value) {
        if (!Double.isFinite(value)) {
            return 0.0;
        }
        return BigDecimal.valueOf(value).setScale(4, RoundingMode.HALF_UP).doubleValue();
    }

    private static void validateQueryLists(List<?> rankings, List<?> groundTruths) {
        if (rankings == null || groundTruths == null) {
            throw new IllegalArgumentException("Query rankings and ground truth lists cannot be null");
        }
        if (rankings.size() != groundTruths.size()) {
            throw new IllegalArgumentException("Query rankings and ground truths must have identical sizes: " +
                    rankings.size() + " vs " + groundTruths.size());
        }
    }

    private static double sanitizeMetric(double value) {
        if (!Double.isFinite(value)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, value));
    }
}
