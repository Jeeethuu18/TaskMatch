package com.taskmatch.recommendation.readiness;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RecommendationStrategyDecisionServiceTest {

    private RecommendationStrategyDecisionService decisionService;

    @BeforeEach
    void setUp() {
        decisionService = new RecommendationStrategyDecisionService();
    }

    @Test
    @DisplayName("Current production strategy is authoritative CANDIDATE_JOB_MATCH")
    void testCurrentProductionStrategy() {
        assertThat(decisionService.getCurrentProductionStrategy()).isEqualTo("CANDIDATE_JOB_MATCH");
    }

    @Test
    @DisplayName("Resolving strategy when status is READY preserves CANDIDATE_JOB_MATCH and prevents automatic promotion")
    void testResolveStrategyWhenReadyPreservesProduction() {
        String strategy = decisionService.resolveStrategy(RecommendationStrategyReadinessStatus.READY);
        assertThat(strategy).isEqualTo("CANDIDATE_JOB_MATCH");
    }

    @Test
    @DisplayName("Resolving strategy when status is NOT_READY preserves CANDIDATE_JOB_MATCH")
    void testResolveStrategyWhenNotReadyPreservesProduction() {
        String strategy = decisionService.resolveStrategy(RecommendationStrategyReadinessStatus.NOT_READY);
        assertThat(strategy).isEqualTo("CANDIDATE_JOB_MATCH");
    }

    @Test
    @DisplayName("Checks production strategy identification correctly and case-insensitively")
    void testIsProductionStrategy() {
        assertThat(decisionService.isProductionStrategy("CANDIDATE_JOB_MATCH")).isTrue();
        assertThat(decisionService.isProductionStrategy("candidate_job_match")).isTrue();
        assertThat(decisionService.isProductionStrategy("CANDIDATE_JOB_KNN")).isFalse();
        assertThat(decisionService.isProductionStrategy(null)).isFalse();
    }

    @Test
    @DisplayName("Checks experimental strategy identification correctly and case-insensitively")
    void testIsExperimentalStrategy() {
        assertThat(decisionService.isExperimentalStrategy("CANDIDATE_JOB_KNN")).isTrue();
        assertThat(decisionService.isExperimentalStrategy("candidate_job_knn")).isTrue();
        assertThat(decisionService.isExperimentalStrategy("CANDIDATE_JOB_MATCH")).isFalse();
        assertThat(decisionService.isExperimentalStrategy(null)).isFalse();
    }

    @Test
    @DisplayName("Checks supported strategy verification")
    void testIsSupportedStrategy() {
        assertThat(decisionService.isSupportedStrategy("CANDIDATE_JOB_MATCH")).isTrue();
        assertThat(decisionService.isSupportedStrategy("CANDIDATE_JOB_KNN")).isTrue();
        assertThat(decisionService.isSupportedStrategy("UNKNOWN_ML_STRATEGY")).isFalse();
        assertThat(decisionService.isSupportedStrategy(null)).isFalse();
    }
}
