package com.taskmatch.recommendation;

/**
 * Represents the evaluation and feedback status for a generated recommendation history record.
 */
public enum RecommendationFeedbackStatus {
    /**
     * Initial state when recommendation is generated; no user feedback has been recorded yet.
     */
    NONE,

    /**
     * An authorized user reviewed and accepted the recommendation.
     */
    ACCEPTED,

    /**
     * An authorized user reviewed and rejected the recommendation.
     */
    REJECTED,

    /**
     * An authorized user explicitly marked the recommendation as ignored or skipped.
     */
    IGNORED
}
