package com.taskmatch.team;

import java.util.List;
import java.util.Set;

/**
 * Strategy interface defining workforce team selection and optimization.
 * Allows interchangeable selection algorithms (e.g., deterministic bounded search vs future experimental models).
 */
public interface TeamSelectionStrategy {

    /**
     * Selects an optimal team of the requested size from the candidate pool balancing skill coverage,
     * workload health, and availability.
     *
     * @param candidatePool eligible project candidate employees with computed metrics
     * @param requiredSkillIds set of project required skill IDs
     * @param targetTeamSize requested team size
     * @param maxCandidatesToEvaluate maximum number of candidate teams to evaluate
     * @return the highest-scoring candidate team
     */
    ScoredCandidateTeam selectTeam(List<TeamSelectionMember> candidatePool,
                                  Set<Long> requiredSkillIds,
                                  int targetTeamSize,
                                  int maxCandidatesToEvaluate);
}
