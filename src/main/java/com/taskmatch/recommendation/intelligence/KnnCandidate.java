package com.taskmatch.recommendation.intelligence;

import java.util.Objects;

/**
 * Generic representation of a candidate for KNN recommendation.
 * Couples an opaque subject identifier with its corresponding feature vector.
 *
 * @param <ID> the identifier type (e.g. Long, UUID, String)
 */
public final class KnnCandidate<ID> {

    private final ID id;
    private final RecommendationFeatureVector featureVector;

    public KnnCandidate(ID id, RecommendationFeatureVector featureVector) {
        this.id = Objects.requireNonNull(id, "Candidate ID cannot be null");
        this.featureVector = Objects.requireNonNull(featureVector, "Feature vector cannot be null");
    }

    public static <ID> KnnCandidate<ID> of(ID id, RecommendationFeatureVector featureVector) {
        return new KnnCandidate<>(id, featureVector);
    }

    public ID getId() {
        return id;
    }

    public RecommendationFeatureVector getFeatureVector() {
        return featureVector;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof KnnCandidate<?> that)) return false;
        return Objects.equals(id, that.id) && Objects.equals(featureVector, that.featureVector);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, featureVector);
    }

    @Override
    public String toString() {
        return "KnnCandidate{" + "id=" + id + ", featureVector=" + featureVector + '}';
    }
}
