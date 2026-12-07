package com.taskmatch.team;

/**
 * Status indicating the outcome of a team selection optimization execution.
 */
public enum TeamSelectionStatus {
    /**
     * A valid team of the exact requested size was successfully selected and optimized.
     */
    SELECTED,

    /**
     * The project does not have enough eligible employees to satisfy the requested team size.
     */
    INSUFFICIENT_CANDIDATES,

    /**
     * The project has zero eligible employee members.
     */
    NO_ELIGIBLE_EMPLOYEES,

    /**
     * A team was successfully selected, and the project has no required skill constraints.
     */
    EMPTY_REQUIREMENTS
}
