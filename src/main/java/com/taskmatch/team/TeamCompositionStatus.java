package com.taskmatch.team;

/**
 * Deterministic quality status representing the collective readiness and completeness
 * of a proposed project team composition.
 */
public enum TeamCompositionStatus {
    /**
     * All required skills are collectively covered and the requested team size is satisfied.
     */
    COMPLETE,

    /**
     * The requested team size is satisfied, but one or more project-required skills are missing.
     */
    PARTIAL_SKILL_COVERAGE,

    /**
     * The proposed or eligible team does not satisfy the requested team size.
     */
    INSUFFICIENT_TEAM_SIZE,

    /**
     * The project has no required skills, and the requested team size is satisfied.
     */
    EMPTY_REQUIREMENTS
}
