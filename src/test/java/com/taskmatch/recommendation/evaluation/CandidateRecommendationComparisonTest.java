package com.taskmatch.recommendation.evaluation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CandidateRecommendationComparisonTest {

    @Test
    @DisplayName("Should correctly calculate rankDifference and scoreDifference when candidate is in both rankings")
    void testCandidateInBothRankings() {
        // existingRank = 1, knnRank = 3 -> rankDifference = 1 - 3 = -2
        // existingScore = 90.0, knnScore = 85.5 -> scoreDifference = 85.5 - 90.0 = -4.5
        CandidateRecommendationComparison comparison = new CandidateRecommendationComparison(
                100L, "cand@test.com", 1, 90.0, 3, 85.5
        );

        assertThat(comparison.getCandidateId()).isEqualTo(100L);
        assertThat(comparison.getCandidateEmail()).isEqualTo("cand@test.com");
        assertThat(comparison.getExistingRank()).isEqualTo(1);
        assertThat(comparison.getExistingScore()).isEqualTo(90.0);
        assertThat(comparison.getKnnRank()).isEqualTo(3);
        assertThat(comparison.getKnnScore()).isEqualTo(85.5);
        assertThat(comparison.getRankDifference()).isEqualTo(-2);
        assertThat(comparison.getScoreDifference()).isEqualTo(-4.5);
        assertThat(comparison.isInExistingTopK()).isTrue();
        assertThat(comparison.isInKnnTopK()).isTrue();
        assertThat(comparison.isInBothTopK()).isTrue();
    }

    @Test
    @DisplayName("Should correctly handle candidate present only in existing ranking")
    void testCandidateOnlyInExisting() {
        CandidateRecommendationComparison comparison = new CandidateRecommendationComparison(
                101L, "only_exist@test.com", 2, 75.0, null, null
        );

        assertThat(comparison.getCandidateId()).isEqualTo(101L);
        assertThat(comparison.getExistingRank()).isEqualTo(2);
        assertThat(comparison.getExistingScore()).isEqualTo(75.0);
        assertThat(comparison.getKnnRank()).isNull();
        assertThat(comparison.getKnnScore()).isNull();
        assertThat(comparison.getRankDifference()).isNull();
        assertThat(comparison.getScoreDifference()).isNull();
        assertThat(comparison.isInExistingTopK()).isTrue();
        assertThat(comparison.isInKnnTopK()).isFalse();
        assertThat(comparison.isInBothTopK()).isFalse();
    }

    @Test
    @DisplayName("Should correctly handle candidate present only in KNN ranking")
    void testCandidateOnlyInKnn() {
        CandidateRecommendationComparison comparison = new CandidateRecommendationComparison(
                102L, null, null, 1, 95.0
        );

        assertThat(comparison.getCandidateId()).isEqualTo(102L);
        assertThat(comparison.getExistingRank()).isNull();
        assertThat(comparison.getExistingScore()).isNull();
        assertThat(comparison.getKnnRank()).isEqualTo(1);
        assertThat(comparison.getKnnScore()).isEqualTo(95.0);
        assertThat(comparison.getRankDifference()).isNull();
        assertThat(comparison.getScoreDifference()).isNull();
        assertThat(comparison.isInExistingTopK()).isFalse();
        assertThat(comparison.isInKnnTopK()).isTrue();
        assertThat(comparison.isInBothTopK()).isFalse();
    }

    @Test
    @DisplayName("Positive rank difference convention: KNN ranked candidate higher (better rank number)")
    void testPositiveRankDifference() {
        // existingRank = 5, knnRank = 2 -> rankDifference = 5 - 2 = +3 (KNN ranked 3 positions higher)
        CandidateRecommendationComparison comparison = new CandidateRecommendationComparison(
                103L, 5, 60.0, 2, 88.0
        );

        assertThat(comparison.getRankDifference()).isEqualTo(3);
        assertThat(comparison.getScoreDifference()).isEqualTo(28.0);
    }

    @Test
    @DisplayName("Should reject invalid construction arguments")
    void testValidation() {
        // Null candidateId
        assertThatThrownBy(() -> new CandidateRecommendationComparison(null, 1, 80.0, 1, 80.0))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("candidateId");

        // Both rankings absent
        assertThatThrownBy(() -> new CandidateRecommendationComparison(10L, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least one ranking");

        // Invalid ranks
        assertThatThrownBy(() -> new CandidateRecommendationComparison(10L, 0, 80.0, 1, 80.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("existingRank must be positive");

        assertThatThrownBy(() -> new CandidateRecommendationComparison(10L, 1, 80.0, -1, 80.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("knnRank must be positive");

        // Invalid scores
        assertThatThrownBy(() -> new CandidateRecommendationComparison(10L, 1, Double.NaN, 1, 80.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("existingScore must be a finite number");

        assertThatThrownBy(() -> new CandidateRecommendationComparison(10L, 1, 80.0, 1, Double.POSITIVE_INFINITY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("knnScore must be a finite number");
    }

    @Test
    @DisplayName("Equals and hashCode consistency")
    void testEqualsAndHashCode() {
        CandidateRecommendationComparison c1 = new CandidateRecommendationComparison(10L, "email", 1, 90.0, 1, 90.0);
        CandidateRecommendationComparison c2 = new CandidateRecommendationComparison(10L, "email", 1, 90.0, 1, 90.0);
        CandidateRecommendationComparison c3 = new CandidateRecommendationComparison(20L, "other", 2, 80.0, 2, 80.0);

        assertThat(c1).isEqualTo(c2);
        assertThat(c1.hashCode()).isEqualTo(c2.hashCode());
        assertThat(c1).isNotEqualTo(c3);
    }
}
