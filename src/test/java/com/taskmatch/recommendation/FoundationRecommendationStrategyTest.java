package com.taskmatch.recommendation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FoundationRecommendationStrategyTest {

    @Mock
    private RecommendationProfileService profileService;

    private FoundationRecommendationStrategy strategy;

    @BeforeEach
    void setUp() {
        strategy = new FoundationRecommendationStrategy(profileService);
    }

    @Test
    @DisplayName("Strategy name is FOUNDATION")
    void strategyName() {
        assertThat(strategy.getName()).isEqualTo("FOUNDATION");
    }

    @Test
    @DisplayName("supports() returns true for standard target and subject pairings")
    void supportsValidPairings() {
        RecommendationRequest jobReq = new RecommendationRequest(
                RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE
        );
        RecommendationRequest taskReq = new RecommendationRequest(
                RecommendationTargetType.TASK, 2L, RecommendationSubjectType.EMPLOYEE
        );
        RecommendationRequest projReq = new RecommendationRequest(
                RecommendationTargetType.PROJECT, 3L, RecommendationSubjectType.EMPLOYEE
        );

        assertThat(strategy.supports(jobReq)).isTrue();
        assertThat(strategy.supports(taskReq)).isTrue();
        assertThat(strategy.supports(projReq)).isTrue();
    }

    @Test
    @DisplayName("supports() returns false for unsupported pairings and null values")
    void supportsInvalidPairings() {
        assertThat(strategy.supports(null)).isFalse();

        RecommendationRequest nullTarget = new RecommendationRequest(null, 1L, RecommendationSubjectType.CANDIDATE);
        assertThat(strategy.supports(nullTarget)).isFalse();

        RecommendationRequest nullSubject = new RecommendationRequest(RecommendationTargetType.JOB, 1L, null);
        assertThat(strategy.supports(nullSubject)).isFalse();

        RecommendationRequest taskForCand = new RecommendationRequest(
                RecommendationTargetType.TASK, 1L, RecommendationSubjectType.CANDIDATE
        );
        assertThat(strategy.supports(taskForCand)).isFalse();

        RecommendationRequest projForCand = new RecommendationRequest(
                RecommendationTargetType.PROJECT, 1L, RecommendationSubjectType.CANDIDATE
        );
        assertThat(strategy.supports(projForCand)).isFalse();
    }

    @Test
    @DisplayName("recommend() evaluates candidate pool and returns clean foundation result")
    void recommendJobCandidates() {
        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.JOB,
                42L,
                RecommendationSubjectType.CANDIDATE
        );

        RecommendationProfile p1 = new RecommendationProfile();
        RecommendationProfile p2 = new RecommendationProfile();
        when(profileService.getAllCandidateProfiles()).thenReturn(List.of(p1, p2));

        RecommendationResult result = strategy.recommend(request);

        assertThat(result.getTargetType()).isEqualTo(RecommendationTargetType.JOB);
        assertThat(result.getTargetId()).isEqualTo(42L);
        assertThat(result.getSubjectType()).isEqualTo(RecommendationSubjectType.CANDIDATE);
        assertThat(result.getStrategyName()).isEqualTo("FOUNDATION");
        assertThat(result.getItems()).isEmpty();
        assertThat(result.getTotalEvaluated()).isEqualTo(2);
        assertThat(result.getGeneratedAt()).isNotNull();
    }

    @Test
    @DisplayName("recommend() evaluates employee pool for task recommendations")
    void recommendTaskEmployees() {
        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.TASK,
                15L,
                RecommendationSubjectType.EMPLOYEE
        );

        RecommendationProfile e1 = new RecommendationProfile();
        when(profileService.getAllEmployeeProfiles()).thenReturn(List.of(e1));

        RecommendationResult result = strategy.recommend(request);

        assertThat(result.getTargetType()).isEqualTo(RecommendationTargetType.TASK);
        assertThat(result.getTargetId()).isEqualTo(15L);
        assertThat(result.getSubjectType()).isEqualTo(RecommendationSubjectType.EMPLOYEE);
        assertThat(result.getItems()).isEmpty();
        assertThat(result.getTotalEvaluated()).isEqualTo(1);
    }

    @Test
    @DisplayName("recommend() throws IllegalArgumentException on unsupported request")
    void recommendUnsupportedThrows() {
        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.TASK,
                1L,
                RecommendationSubjectType.CANDIDATE
        );

        assertThatThrownBy(() -> strategy.recommend(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("FoundationRecommendationStrategy does not support target");
    }
}
