package com.taskmatch.recommendation.readiness;

/**
 * Explicit governance decision regarding an evaluated recommendation strategy.
 */
public enum RecommendationProductionDecision {

    /**
     * The strategy is currently serving production traffic as the default engine.
     */
    CURRENT_PRODUCTION("Current production strategy"),

    /**
     * The experimental strategy passed all defined readiness gates and is eligible
     * for human-supervised controlled promotion review. Does not trigger automatic promotion.
     */
    READY_FOR_CONTROLLED_PROMOTION_REVIEW("Ready for controlled promotion review"),

    /**
     * The strategy did not satisfy one or more qualitative/alignment readiness gates.
     * Recommendation traffic must remain on the existing production strategy.
     */
    REMAIN_ON_CURRENT_PRODUCTION_STRATEGY("Remain on current production strategy"),

    /**
     * The strategy cannot be evaluated because sample size or candidate data is insufficient.
     */
    INSUFFICIENT_EVALUATION_DATA("Insufficient evaluation data");

    private final String description;

    RecommendationProductionDecision(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
