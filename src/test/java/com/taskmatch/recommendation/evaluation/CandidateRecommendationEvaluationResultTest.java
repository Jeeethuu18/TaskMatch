package com.taskmatch.recommendation.evaluation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CandidateRecommendationEvaluationResultTest {

    @Test
    @DisplayName("Should successfully construct result and verify all accessors")
    void testSuccessfulConstruction() {
        CandidateRecommendationComparison comp = new CandidateRecommendationComparison(
                10L, "cand@test.com", 1, 95.0, 1, 95.0
        );

        CandidateRecommendationFeedbackMetrics feedback = new CandidateRecommendationFeedbackMetrics(
                5, 4, 1, 3, 75.0, 1, 100.0, 1.5, 3.0, "Test notes"
        );

        CandidateRecommendationEvaluationResult result = new CandidateRecommendationEvaluationResult(
                100L,
                10,
                25,
                "CANDIDATE_JOB_MATCH",
                "CANDIDATE_JOB_KNN",
                true,
                1,
                100.0,
                0.0,
                0.0,
                0,
                95.0,
                95.0,
                0.0,
                10L,
                10L,
                List.of(comp),
                feedback
        );

        assertThat(result.getJobId()).isEqualTo(100L);
        assertThat(result.getRequestedK()).isEqualTo(10);
        assertThat(result.getTotalCandidatesEvaluated()).isEqualTo(25);
        assertThat(result.getExistingStrategyName()).isEqualTo("CANDIDATE_JOB_MATCH");
        assertThat(result.getKnnStrategyName()).isEqualTo("CANDIDATE_JOB_KNN");
        assertThat(result.isTopCandidateAgreement()).isTrue();
        assertThat(result.getOverlapAtK()).isEqualTo(1);
        assertThat(result.getOverlapRateAtK()).isEqualTo(100.0);
        assertThat(result.getAverageRankDifference()).isEqualTo(0.0);
        assertThat(result.getAverageAbsoluteRankDifference()).isEqualTo(0.0);
        assertThat(result.getMaximumAbsoluteRankDifference()).isEqualTo(0);
        assertThat(result.getExistingAverageScore()).isEqualTo(95.0);
        assertThat(result.getKnnAverageScore()).isEqualTo(95.0);
        assertThat(result.getAverageScoreDifference()).isEqualTo(0.0);
        assertThat(result.getExistingTopCandidateId()).isEqualTo(10L);
        assertThat(result.getKnnTopCandidateId()).isEqualTo(10L);
        assertThat(result.getComparisons()).hasSize(1);
        assertThat(result.size()).isEqualTo(1);
        assertThat(result.isEmpty()).isFalse();
        assertThat(result.getFeedbackMetrics()).isSameAs(feedback);
    }

    @Test
    @DisplayName("Should handle empty comparisons list safely")
    void testEmptyComparisons() {
        CandidateRecommendationEvaluationResult result = new CandidateRecommendationEvaluationResult(
                100L,
                10,
                0,
                "CANDIDATE_JOB_MATCH",
                "CANDIDATE_JOB_KNN",
                false,
                0,
                0.0,
                0.0,
                0.0,
                0,
                0.0,
                0.0,
                0.0,
                null,
                null,
                null,
                null
        );

        assertThat(result.getComparisons()).isEmpty();
        assertThat(result.isEmpty()).isTrue();
        assertThat(result.size()).isEqualTo(0);
        assertThat(result.isTopCandidateAgreement()).isFalse();
        assertThat(result.getExistingTopCandidateId()).isNull();
        assertThat(result.getKnnTopCandidateId()).isNull();
        assertThat(result.getFeedbackMetrics()).isNull();
    }

    @Test
    @DisplayName("Should ensure comparisons list is immutable")
    void testComparisonsImmutability() {
        List<CandidateRecommendationComparison> list = new ArrayList<>();
        list.add(new CandidateRecommendationComparison(1L, 1, 90.0, 1, 90.0));

        CandidateRecommendationEvaluationResult result = new CandidateRecommendationEvaluationResult(
                100L, 5, 1, "CANDIDATE_JOB_MATCH", "CANDIDATE_JOB_KNN",
                true, 1, 100.0, 0.0, 0.0, 0, 90.0, 90.0, 0.0,
                1L, 1L, list, null
        );

        // Attempting to modify returned list must throw UnsupportedOperationException
        assertThatThrownBy(() -> result.getComparisons().add(
                new CandidateRecommendationComparison(2L, 2, 80.0, 2, 80.0)
        )).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("Should reject invalid construction arguments")
    void testValidation() {
        assertThatThrownBy(() -> new CandidateRecommendationEvaluationResult(
                null, 10, 5, "CANDIDATE_JOB_MATCH", "CANDIDATE_JOB_KNN",
                false, 0, 0.0, 0.0, 0.0, 0, 0.0, 0.0, 0.0, null, null, List.of(), null
        )).isInstanceOf(NullPointerException.class).hasMessageContaining("jobId");

        assertThatThrownBy(() -> new CandidateRecommendationEvaluationResult(
                1L, 0, 5, "CANDIDATE_JOB_MATCH", "CANDIDATE_JOB_KNN",
                false, 0, 0.0, 0.0, 0.0, 0, 0.0, 0.0, 0.0, null, null, List.of(), null
        )).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("requestedK must be positive");

        assertThatThrownBy(() -> new CandidateRecommendationEvaluationResult(
                1L, 10, -1, "CANDIDATE_JOB_MATCH", "CANDIDATE_JOB_KNN",
                false, 0, 0.0, 0.0, 0.0, 0, 0.0, 0.0, 0.0, null, null, List.of(), null
        )).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("totalCandidatesEvaluated cannot be negative");

        assertThatThrownBy(() -> new CandidateRecommendationEvaluationResult(
                1L, 10, 5, "", "CANDIDATE_JOB_KNN",
                false, 0, 0.0, 0.0, 0.0, 0, 0.0, 0.0, 0.0, null, null, List.of(), null
        )).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("existingStrategyName cannot be null or blank");

        assertThatThrownBy(() -> new CandidateRecommendationEvaluationResult(
                1L, 10, 5, "CANDIDATE_JOB_MATCH", "  ",
                false, 0, 0.0, 0.0, 0.0, 0, 0.0, 0.0, 0.0, null, null, List.of(), null
        )).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("knnStrategyName cannot be null or blank");
    }

    @Test
    @DisplayName("CandidateRecommendationFeedbackMetrics validation and empty factory")
    void testFeedbackMetrics() {
        CandidateRecommendationFeedbackMetrics empty = CandidateRecommendationFeedbackMetrics.empty();
        assertThat(empty.getEvaluatedFeedbackCount()).isEqualTo(0);
        assertThat(empty.getAcceptedCount()).isEqualTo(0);
        assertThat(empty.getRejectedCount()).isEqualTo(0);
        assertThat(empty.getAverageAcceptedRank()).isNull();
        assertThat(empty.getAverageRejectedRank()).isNull();
        assertThat(empty.getNotes()).contains("KNN is experimental");

        assertThatThrownBy(() -> new CandidateRecommendationFeedbackMetrics(-1, 0, 0, 0, 0.0, 0, 0.0, null, null, ""))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
