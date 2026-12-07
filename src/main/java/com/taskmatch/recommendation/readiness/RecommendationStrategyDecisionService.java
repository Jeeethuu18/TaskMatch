package com.taskmatch.recommendation.readiness;

import com.taskmatch.recommendation.CandidateJobRecommendationStrategy;
import org.springframework.stereotype.Service;

/**
 * Service governing recommendation strategy selection and production routing.
 *
 * <p>Guarantees that {@code CANDIDATE_JOB_MATCH} remains the authoritative production
 * recommendation strategy. Experimental strategies such as {@code CANDIDATE_JOB_KNN}
 * are never automatically promoted, even when readiness evaluation yields {@code READY}.</p>
 */
@Service
public class RecommendationStrategyDecisionService {

    public static final String PRODUCTION_STRATEGY = CandidateJobRecommendationStrategy.STRATEGY_NAME; // "CANDIDATE_JOB_MATCH"
    public static final String EXPERIMENTAL_STRATEGY = "CANDIDATE_JOB_KNN";

    /**
     * Resolves the current authoritative production recommendation strategy.
     * Always returns {@code CANDIDATE_JOB_MATCH}.
     *
     * @return current production strategy identifier
     */
    public String getCurrentProductionStrategy() {
        return PRODUCTION_STRATEGY;
    }

    /**
     * Resolves the strategy for execution given a readiness status.
     * Strictly preserves fallback to the production strategy {@code CANDIDATE_JOB_MATCH}.
     *
     * @param status readiness status
     * @return production strategy identifier
     */
    public String resolveStrategy(RecommendationStrategyReadinessStatus status) {
        // Safe fallback rule: Even when READY, do NOT automatically switch production traffic.
        return PRODUCTION_STRATEGY;
    }

    /**
     * Checks if the given strategy identifier represents the production strategy.
     */
    public boolean isProductionStrategy(String strategyName) {
        return strategyName != null && PRODUCTION_STRATEGY.equalsIgnoreCase(strategyName.trim());
    }

    /**
     * Checks if the given strategy identifier represents a supported experimental strategy.
     */
    public boolean isExperimentalStrategy(String strategyName) {
        return strategyName != null && EXPERIMENTAL_STRATEGY.equalsIgnoreCase(strategyName.trim());
    }

    /**
     * Checks if the given strategy is recognized by the recommendation system.
     */
    public boolean isSupportedStrategy(String strategyName) {
        return isProductionStrategy(strategyName) || isExperimentalStrategy(strategyName);
    }
}
