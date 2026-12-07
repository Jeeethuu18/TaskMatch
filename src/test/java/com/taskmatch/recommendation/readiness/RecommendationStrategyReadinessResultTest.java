package com.taskmatch.recommendation.readiness;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecommendationStrategyReadinessResultTest {

    @Test
    @DisplayName("Successfully creates result and exposes all properties")
    void testValidResultConstruction() {
        LocalDateTime now = LocalDateTime.of(2026, 10, 7, 12, 0, 0);
        RecommendationStrategyReadinessResult result = new RecommendationStrategyReadinessResult(
                "CANDIDATE_JOB_KNN",
                "CANDIDATE_JOB_MATCH",
                RecommendationStrategyReadinessStatus.READY,
                RecommendationProductionDecision.READY_FOR_CONTROLLED_PROMOTION_REVIEW,
                15,
                10,
                8,
                80.0,
                true,
                1.5,
                6,
                List.of("MIN_EVALUATION_SAMPLE", "TOP_K_OVERLAP_RATE"),
                List.of(),
                now
        );

        assertThat(result.getStrategyName()).isEqualTo("CANDIDATE_JOB_KNN");
        assertThat(result.getCurrentProductionStrategy()).isEqualTo("CANDIDATE_JOB_MATCH");
        assertThat(result.getReadinessStatus()).isEqualTo(RecommendationStrategyReadinessStatus.READY);
        assertThat(result.getDecision()).isEqualTo(RecommendationProductionDecision.READY_FOR_CONTROLLED_PROMOTION_REVIEW);
        assertThat(result.getEvaluationSampleSize()).isEqualTo(15);
        assertThat(result.getTopK()).isEqualTo(10);
        assertThat(result.getTopKOverlap()).isEqualTo(8);
        assertThat(result.getTopKOverlapRate()).isEqualTo(80.0);
        assertThat(result.isTopCandidateAgreement()).isTrue();
        assertThat(result.getTopCandidateAgreement()).isTrue();
        assertThat(result.getAverageAbsoluteRankDifference()).isEqualTo(1.5);
        assertThat(result.getFeedbackSampleSize()).isEqualTo(6);
        assertThat(result.getPassedCriteria()).containsExactly("MIN_EVALUATION_SAMPLE", "TOP_K_OVERLAP_RATE");
        assertThat(result.getFailedCriteria()).isEmpty();
        assertThat(result.getEvaluatedAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("Enforces immutability on passed and failed criteria lists")
    void testListImmutability() {
        List<String> passed = new java.util.ArrayList<>(List.of("MIN_EVALUATION_SAMPLE"));
        List<String> failed = new java.util.ArrayList<>(List.of("RANK_STABILITY"));

        RecommendationStrategyReadinessResult result = new RecommendationStrategyReadinessResult(
                "CANDIDATE_JOB_KNN",
                "CANDIDATE_JOB_MATCH",
                RecommendationStrategyReadinessStatus.NOT_READY,
                RecommendationProductionDecision.REMAIN_ON_CURRENT_PRODUCTION_STRATEGY,
                10, 10, 5, 50.0, false, 6.0, 5,
                passed, failed, LocalDateTime.now()
        );

        passed.add("NEW_CRITERION");
        assertThat(result.getPassedCriteria()).containsExactly("MIN_EVALUATION_SAMPLE");

        assertThatThrownBy(() -> result.getPassedCriteria().add("ANOTHER"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("Rejects null or negative required constructor arguments")
    void testConstructorValidation() {
        assertThatThrownBy(() -> new RecommendationStrategyReadinessResult(
                null, "CANDIDATE_JOB_MATCH",
                RecommendationStrategyReadinessStatus.READY,
                RecommendationProductionDecision.READY_FOR_CONTROLLED_PROMOTION_REVIEW,
                10, 10, 5, 50.0, true, 2.0, 5, List.of(), List.of(), LocalDateTime.now()
        )).isInstanceOf(NullPointerException.class);

        assertThatThrownBy(() -> new RecommendationStrategyReadinessResult(
                "CANDIDATE_JOB_KNN", null,
                RecommendationStrategyReadinessStatus.READY,
                RecommendationProductionDecision.READY_FOR_CONTROLLED_PROMOTION_REVIEW,
                10, 10, 5, 50.0, true, 2.0, 5, List.of(), List.of(), LocalDateTime.now()
        )).isInstanceOf(NullPointerException.class);

        assertThatThrownBy(() -> new RecommendationStrategyReadinessResult(
                "CANDIDATE_JOB_KNN", "CANDIDATE_JOB_MATCH",
                null,
                RecommendationProductionDecision.READY_FOR_CONTROLLED_PROMOTION_REVIEW,
                10, 10, 5, 50.0, true, 2.0, 5, List.of(), List.of(), LocalDateTime.now()
        )).isInstanceOf(NullPointerException.class);

        assertThatThrownBy(() -> new RecommendationStrategyReadinessResult(
                "CANDIDATE_JOB_KNN", "CANDIDATE_JOB_MATCH",
                RecommendationStrategyReadinessStatus.READY,
                null,
                10, 10, 5, 50.0, true, 2.0, 5, List.of(), List.of(), LocalDateTime.now()
        )).isInstanceOf(NullPointerException.class);

        assertThatThrownBy(() -> new RecommendationStrategyReadinessResult(
                "CANDIDATE_JOB_KNN", "CANDIDATE_JOB_MATCH",
                RecommendationStrategyReadinessStatus.READY,
                RecommendationProductionDecision.READY_FOR_CONTROLLED_PROMOTION_REVIEW,
                -1, 10, 5, 50.0, true, 2.0, 5, List.of(), List.of(), LocalDateTime.now()
        )).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Verifies equals, hashCode, and toString")
    void testEqualsAndHashCode() {
        LocalDateTime time = LocalDateTime.of(2026, 10, 7, 10, 0);
        RecommendationStrategyReadinessResult r1 = new RecommendationStrategyReadinessResult(
                "CANDIDATE_JOB_KNN", "CANDIDATE_JOB_MATCH",
                RecommendationStrategyReadinessStatus.READY,
                RecommendationProductionDecision.READY_FOR_CONTROLLED_PROMOTION_REVIEW,
                10, 10, 5, 50.0, true, 2.0, 5,
                List.of("MIN_EVALUATION_SAMPLE"), List.of(), time
        );
        RecommendationStrategyReadinessResult r2 = new RecommendationStrategyReadinessResult(
                "CANDIDATE_JOB_KNN", "CANDIDATE_JOB_MATCH",
                RecommendationStrategyReadinessStatus.READY,
                RecommendationProductionDecision.READY_FOR_CONTROLLED_PROMOTION_REVIEW,
                10, 10, 5, 50.0, true, 2.0, 5,
                List.of("MIN_EVALUATION_SAMPLE"), List.of(), time
        );

        assertThat(r1).isEqualTo(r2);
        assertThat(r1.hashCode()).isEqualTo(r2.hashCode());
        assertThat(r1.toString()).contains("CANDIDATE_JOB_KNN").contains("READY");
    }
}
