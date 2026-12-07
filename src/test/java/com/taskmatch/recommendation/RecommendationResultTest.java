package com.taskmatch.recommendation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecommendationResultTest {

    @Test
    @DisplayName("RecommendationResult construction and properties")
    void resultConstructionAndProperties() {
        RecommendationItem item = new RecommendationItem(
                1,
                55L,
                RecommendationSubjectType.CANDIDATE,
                92.5,
                "cand@example.com",
                "Alice Smith",
                "Senior Java Engineer",
                "Matched Java and Spring Boot",
                Map.of("skillScore", 95)
        );

        LocalDateTime now = LocalDateTime.now();
        RecommendationResult result = new RecommendationResult(
                RecommendationTargetType.JOB,
                10L,
                RecommendationSubjectType.CANDIDATE,
                "FOUNDATION",
                List.of(item),
                25,
                now
        );

        assertThat(result.getTargetType()).isEqualTo(RecommendationTargetType.JOB);
        assertThat(result.getTargetId()).isEqualTo(10L);
        assertThat(result.getSubjectType()).isEqualTo(RecommendationSubjectType.CANDIDATE);
        assertThat(result.getStrategyName()).isEqualTo("FOUNDATION");
        assertThat(result.getItems()).hasSize(1);
        assertThat(result.getTotalEvaluated()).isEqualTo(25);
        assertThat(result.getGeneratedAt()).isEqualTo(now);

        RecommendationItem first = result.getItems().get(0);
        assertThat(first.getRank()).isEqualTo(1);
        assertThat(first.getSubjectId()).isEqualTo(55L);
        assertThat(first.getSubjectType()).isEqualTo(RecommendationSubjectType.CANDIDATE);
        assertThat(first.getScore()).isEqualTo(92.5);
        assertThat(first.getSubjectEmail()).isEqualTo("cand@example.com");
        assertThat(first.getSubjectName()).isEqualTo("Alice Smith");
        assertThat(first.getSubjectTitle()).isEqualTo("Senior Java Engineer");
        assertThat(first.getExplanation()).isEqualTo("Matched Java and Spring Boot");
        assertThat(first.getMetadata()).containsEntry("skillScore", 95);
    }

    @Test
    @DisplayName("RecommendationResult empty() factory method creates clean empty result")
    void emptyFactoryMethod() {
        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.TASK,
                20L,
                RecommendationSubjectType.EMPLOYEE
        );

        RecommendationResult emptyResult = RecommendationResult.empty(request, "FOUNDATION", 15);

        assertThat(emptyResult.getTargetType()).isEqualTo(RecommendationTargetType.TASK);
        assertThat(emptyResult.getTargetId()).isEqualTo(20L);
        assertThat(emptyResult.getSubjectType()).isEqualTo(RecommendationSubjectType.EMPLOYEE);
        assertThat(emptyResult.getStrategyName()).isEqualTo("FOUNDATION");
        assertThat(emptyResult.getItems()).isEmpty();
        assertThat(emptyResult.getTotalEvaluated()).isEqualTo(15);
        assertThat(emptyResult.getGeneratedAt()).isNotNull();
    }

    @Test
    @DisplayName("Items list in RecommendationResult is unmodifiable")
    void itemsListIsUnmodifiable() {
        RecommendationResult result = new RecommendationResult();
        RecommendationItem item = new RecommendationItem(1, 1L, RecommendationSubjectType.EMPLOYEE, 80.0);
        result.setItems(List.of(item));

        List<RecommendationItem> items = result.getItems();
        assertThatThrownBy(() -> items.add(new RecommendationItem()))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("Security audit: Recommendation DTOs do not contain password or token fields")
    void securityAuditNoSensitiveFields() {
        Class<?>[] dtoClasses = {
                RecommendationRequest.class,
                RecommendationResult.class,
                RecommendationItem.class,
                RecommendationProfile.class
        };

        for (Class<?> clazz : dtoClasses) {
            for (Field field : clazz.getDeclaredFields()) {
                String name = field.getName().toLowerCase();
                assertThat(name)
                        .as("Class " + clazz.getSimpleName() + " must not declare sensitive field: " + name)
                        .doesNotContain("password")
                        .doesNotContain("secret")
                        .doesNotContain("hash")
                        .doesNotContain("token");
            }
        }
    }
}
