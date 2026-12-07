package com.taskmatch.recommendation;

/**
 * Identifies the business entity target for which recommendations are generated.
 */
public enum RecommendationTargetType {
    /**
     * Recommending candidates for an open Job requisition.
     */
    JOB,

    /**
     * Recommending employees for a specific Task assignment.
     */
    TASK,

    /**
     * Recommending members/workforce for Project team formation.
     */
    PROJECT
}
