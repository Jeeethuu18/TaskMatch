package com.taskmatch.recommendation.readiness;

/**
 * High-level readiness status of an experimental recommendation strategy.
 */
public enum RecommendationStrategyReadinessStatus {
    /**
     * The strategy passed all mandatory readiness criteria and is eligible
     * for controlled promotion review.
     */
    READY,

    /**
     * The strategy failed one or more readiness criteria or has insufficient
     * evaluation data.
     */
    NOT_READY
}
