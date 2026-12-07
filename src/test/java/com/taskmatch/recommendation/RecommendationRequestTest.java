package com.taskmatch.recommendation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecommendationRequestTest {

    @Test
    @DisplayName("Valid recommendation request passes validation")
    void validRequestPassesValidation() {
        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.JOB,
                100L,
                RecommendationSubjectType.CANDIDATE,
                10,
                "FOUNDATION",
                Map.of("minExperience", 3)
        );

        assertThatCode(request::validate).doesNotThrowAnyException();
        assertThat(request.getTargetType()).isEqualTo(RecommendationTargetType.JOB);
        assertThat(request.getTargetId()).isEqualTo(100L);
        assertThat(request.getSubjectType()).isEqualTo(RecommendationSubjectType.CANDIDATE);
        assertThat(request.getLimit()).isEqualTo(10);
        assertThat(request.getStrategyName()).isEqualTo("FOUNDATION");
        assertThat(request.getAttributes()).containsEntry("minExperience", 3);
    }

    @Test
    @DisplayName("Validation fails when targetType is null")
    void validationFailsWhenTargetTypeNull() {
        RecommendationRequest request = new RecommendationRequest(
                null,
                100L,
                RecommendationSubjectType.CANDIDATE
        );

        assertThatThrownBy(request::validate)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Target type is required");
    }

    @Test
    @DisplayName("Validation fails when targetId is null")
    void validationFailsWhenTargetIdNull() {
        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.TASK,
                null,
                RecommendationSubjectType.EMPLOYEE
        );

        assertThatThrownBy(request::validate)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Target ID is required");
    }

    @Test
    @DisplayName("Validation fails when targetId is zero or negative")
    void validationFailsWhenTargetIdNonPositive() {
        RecommendationRequest zeroId = new RecommendationRequest(
                RecommendationTargetType.PROJECT,
                0L,
                RecommendationSubjectType.EMPLOYEE
        );
        assertThatThrownBy(zeroId::validate)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Target ID must be positive");

        RecommendationRequest negativeId = new RecommendationRequest(
                RecommendationTargetType.PROJECT,
                -5L,
                RecommendationSubjectType.EMPLOYEE
        );
        assertThatThrownBy(negativeId::validate)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Target ID must be positive");
    }

    @Test
    @DisplayName("Validation fails when subjectType is null")
    void validationFailsWhenSubjectTypeNull() {
        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.JOB,
                1L,
                null
        );

        assertThatThrownBy(request::validate)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Subject type is required");
    }

    @Test
    @DisplayName("Validation fails when limit is non-positive")
    void validationFailsWhenLimitNonPositive() {
        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.TASK,
                10L,
                RecommendationSubjectType.EMPLOYEE,
                0
        );

        assertThatThrownBy(request::validate)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Limit must be positive");

        request.setLimit(-3);
        assertThatThrownBy(request::validate)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Limit must be positive");
    }

    @Test
    @DisplayName("Attributes map manipulation and null handling")
    void attributesMapManipulation() {
        RecommendationRequest request = new RecommendationRequest();
        assertThat(request.getAttributes()).isEmpty();

        request.addAttribute("location", "Remote");
        assertThat(request.getAttributes()).containsEntry("location", "Remote");

        request.setAttributes(null);
        assertThat(request.getAttributes()).isEmpty();
    }
}
