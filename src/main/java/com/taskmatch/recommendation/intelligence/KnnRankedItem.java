package com.taskmatch.recommendation.intelligence;

import java.util.Objects;

/**
 * Immutable representation of a candidate ranked by the KNN recommendation ranker.
 *
 * @param <ID> the identifier type
 */
public final class KnnRankedItem<ID> {

    private final ID id;
    private final int rank;
    private final double score;
    private final RecommendationFeatureVector featureVector;

    public KnnRankedItem(ID id, int rank, double score, RecommendationFeatureVector featureVector) {
        this.id = Objects.requireNonNull(id, "Candidate ID cannot be null");
        if (rank <= 0) {
            throw new IllegalArgumentException("Rank must be positive: " + rank);
        }
        if (Double.isNaN(score) || Double.isInfinite(score)) {
            throw new IllegalArgumentException("Score must be a finite number: " + score);
        }
        this.rank = rank;
        this.score = score;
        this.featureVector = Objects.requireNonNull(featureVector, "Feature vector cannot be null");
    }

    public ID getId() {
        return id;
    }

    public int getRank() {
        return rank;
    }

    public double getScore() {
        return score;
    }

    public RecommendationFeatureVector getFeatureVector() {
        return featureVector;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof KnnRankedItem<?> that)) return false;
        return rank == that.rank && Double.compare(that.score, score) == 0 &&
                Objects.equals(id, that.id) && Objects.equals(featureVector, that.featureVector);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, rank, score, featureVector);
    }

    @Override
    public String toString() {
        return "KnnRankedItem{" + "id=" + id + ", rank=" + rank + ", score=" + score + '}';
    }
}
