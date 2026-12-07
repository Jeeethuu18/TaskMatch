package com.taskmatch.recommendation.intelligence;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure in-memory, deterministic ranker for candidate feature vectors against a target vector.
 * Supports configurable similarity or distance metrics and truncation to top-K candidates.
 * Breaks score ties deterministically using the candidate subject ID.
 */
public class KnnRecommendationRanker {

    private final SimilarityMetric defaultMetric;

    public KnnRecommendationRanker() {
        this(new CosineSimilarityMetric());
    }

    public KnnRecommendationRanker(SimilarityMetric defaultMetric) {
        this.defaultMetric = Objects.requireNonNull(defaultMetric, "Default similarity metric cannot be null");
    }

    public SimilarityMetric getDefaultMetric() {
        return defaultMetric;
    }

    /**
     * Ranks candidates against the target using the ranker's default metric.
     */
    public <ID> KnnRecommendationResult<ID> rank(
            RecommendationFeatureVector target,
            List<KnnCandidate<ID>> candidates,
            int k) {
        return rank(target, candidates, k, this.defaultMetric);
    }

    /**
     * Ranks candidates against the target using the specified metric.
     */
    public <ID> KnnRecommendationResult<ID> rank(
            RecommendationFeatureVector target,
            List<KnnCandidate<ID>> candidates,
            int k,
            SimilarityMetric metric) {
        if (target == null) {
            throw new IllegalArgumentException("Target feature vector cannot be null");
        }
        if (candidates == null) {
            throw new IllegalArgumentException("Candidates list cannot be null");
        }
        if (metric == null) {
            throw new IllegalArgumentException("Similarity metric cannot be null");
        }
        if (k <= 0) {
            throw new IllegalArgumentException("k must be greater than 0: " + k);
        }

        if (candidates.isEmpty()) {
            return new KnnRecommendationResult<>(metric.getName(), k, List.of());
        }

        List<ScoredCandidate<ID>> scoredList = new ArrayList<>(candidates.size());
        for (KnnCandidate<ID> candidate : candidates) {
            if (candidate == null) {
                throw new IllegalArgumentException("Candidate in list cannot be null");
            }
            double score = metric.calculate(target, candidate.getFeatureVector());
            scoredList.add(new ScoredCandidate<>(candidate, score));
        }

        scoredList.sort((a, b) -> {
            int scoreComp;
            if (metric.isHigherBetter()) {
                scoreComp = Double.compare(b.score, a.score);
            } else {
                scoreComp = Double.compare(a.score, b.score);
            }
            if (scoreComp != 0) {
                return scoreComp;
            }
            return compareIds(a.candidate.getId(), b.candidate.getId());
        });

        int limit = Math.min(k, scoredList.size());
        List<KnnRankedItem<ID>> items = new ArrayList<>(limit);
        for (int i = 0; i < limit; i++) {
            ScoredCandidate<ID> sc = scoredList.get(i);
            items.add(new KnnRankedItem<>(
                    sc.candidate.getId(),
                    i + 1,
                    sc.score,
                    sc.candidate.getFeatureVector()
            ));
        }

        return new KnnRecommendationResult<>(metric.getName(), k, items);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private <ID> int compareIds(ID id1, ID id2) {
        if (Objects.equals(id1, id2)) {
            return 0;
        }
        if (id1 == null) {
            return -1;
        }
        if (id2 == null) {
            return 1;
        }
        if (id1 instanceof Comparable c1 && id2 instanceof Comparable c2 && id1.getClass().isInstance(id2)) {
            return c1.compareTo(c2);
        }
        return String.valueOf(id1).compareTo(String.valueOf(id2));
    }

    private record ScoredCandidate<ID>(KnnCandidate<ID> candidate, double score) {}
}
