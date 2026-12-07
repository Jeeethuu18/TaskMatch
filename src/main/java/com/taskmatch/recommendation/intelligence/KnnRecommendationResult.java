package com.taskmatch.recommendation.intelligence;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable result returned by {@link KnnRecommendationRanker}, containing the ranked items.
 *
 * @param <ID> the candidate identifier type
 */
public final class KnnRecommendationResult<ID> {

    private final String metricName;
    private final int requestedK;
    private final List<KnnRankedItem<ID>> items;

    public KnnRecommendationResult(String metricName, int requestedK, List<KnnRankedItem<ID>> items) {
        if (metricName == null || metricName.isBlank()) {
            throw new IllegalArgumentException("metricName cannot be null or blank");
        }
        if (requestedK <= 0) {
            throw new IllegalArgumentException("requestedK must be positive: " + requestedK);
        }
        this.metricName = metricName;
        this.requestedK = requestedK;
        this.items = items != null ? List.copyOf(items) : Collections.emptyList();
    }

    public String getMetricName() {
        return metricName;
    }

    public int getRequestedK() {
        return requestedK;
    }

    public List<KnnRankedItem<ID>> getItems() {
        return items;
    }

    public int size() {
        return items.size();
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof KnnRecommendationResult<?> that)) return false;
        return requestedK == that.requestedK &&
                Objects.equals(metricName, that.metricName) &&
                Objects.equals(items, that.items);
    }

    @Override
    public int hashCode() {
        return Objects.hash(metricName, requestedK, items);
    }

    @Override
    public String toString() {
        return "KnnRecommendationResult{" +
                "metricName='" + metricName + '\'' +
                ", requestedK=" + requestedK +
                ", itemsCount=" + items.size() +
                '}';
    }
}
