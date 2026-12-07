package com.taskmatch.recommendation.readiness;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecommendationReadinessPolicyTest {

    @Test
    @DisplayName("Default policy instantiates with expected standard thresholds")
    void testDefaultPolicy() {
        RecommendationReadinessPolicy policy = RecommendationReadinessPolicy.defaultPolicy();

        assertThat(policy.getMinEvaluationCandidates()).isEqualTo(10);
        assertThat(policy.getMinTopKOverlapRate()).isEqualTo(50.0);
        assertThat(policy.isRequireTop1Agreement()).isFalse();
        assertThat(policy.getMaxAverageAbsoluteRankDifference()).isEqualTo(5.0);
        assertThat(policy.getMinFeedbackSampleSize()).isEqualTo(5);
        assertThat(policy.isRequireFeedbackSample()).isTrue();
    }

    @Test
    @DisplayName("Custom policy constructor applies provided thresholds")
    void testCustomPolicy() {
        RecommendationReadinessPolicy policy = new RecommendationReadinessPolicy(
                20, 60.0, true, 3.0, 10, false
        );

        assertThat(policy.getMinEvaluationCandidates()).isEqualTo(20);
        assertThat(policy.getMinTopKOverlapRate()).isEqualTo(60.0);
        assertThat(policy.isRequireTop1Agreement()).isTrue();
        assertThat(policy.getMaxAverageAbsoluteRankDifference()).isEqualTo(3.0);
        assertThat(policy.getMinFeedbackSampleSize()).isEqualTo(10);
        assertThat(policy.isRequireFeedbackSample()).isFalse();
    }

    @Test
    @DisplayName("Validates policy constructor arguments")
    void testValidation() {
        assertThatThrownBy(() -> new RecommendationReadinessPolicy(-1, 50.0, false, 5.0, 5, true))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new RecommendationReadinessPolicy(10, -5.0, false, 5.0, 5, true))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new RecommendationReadinessPolicy(10, 105.0, false, 5.0, 5, true))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new RecommendationReadinessPolicy(10, 50.0, false, -1.0, 5, true))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new RecommendationReadinessPolicy(10, 50.0, false, 5.0, -1, true))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
