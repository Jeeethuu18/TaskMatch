package com.taskmatch.recommendation;

/**
 * Strategy contract for recommendation generation algorithms.
 * Allows decoupling the orchestration service and controllers from specific
 * recommendation, similarity, and ranking implementations (e.g. KNN, hybrid scoring, rule-based).
 */
public interface RecommendationStrategy {

    /**
     * Unique identifier for this recommendation strategy (e.g. "FOUNDATION", "KNN_SIMILARITY", "WEIGHTED_SCORING").
     *
     * @return strategy identifier name
     */
    String getName();

    /**
     * Determines whether this strategy can service the specified recommendation request context.
     *
     * @param request recommendation criteria and target context
     * @return true if the strategy supports the target and subject combination
     */
    boolean supports(RecommendationRequest request);

    /**
     * Generates recommendations based on the strategy's algorithm.
     *
     * @param request validated recommendation request
     * @return recommendation result containing scored items and evaluation metadata
     */
    RecommendationResult recommend(RecommendationRequest request);
}
