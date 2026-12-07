package com.taskmatch.recommendation;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.job.JobRepository;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.task.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {

    @Mock
    private JobRepository jobRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private RecommendationStrategy mockStrategyA;

    @Mock
    private RecommendationStrategy mockStrategyB;

    private RecommendationService recommendationService;

    @BeforeEach
    void setUp() {
        recommendationService = new RecommendationService(
                List.of(mockStrategyA, mockStrategyB),
                jobRepository,
                taskRepository,
                projectRepository
        );
    }

    @Test
    @DisplayName("getRecommendations throws IllegalArgumentException when request is null")
    void nullRequestThrows() {
        assertThatThrownBy(() -> recommendationService.getRecommendations(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Recommendation request must not be null");
    }

    @Test
    @DisplayName("getRecommendations validates request structure before target lookup")
    void invalidRequestThrowsBeforeLookup() {
        RecommendationRequest invalid = new RecommendationRequest(null, 1L, RecommendationSubjectType.CANDIDATE);
        assertThatThrownBy(() -> recommendationService.getRecommendations(invalid))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Target type is required");

        RecommendationRequest nonPositiveId = new RecommendationRequest(RecommendationTargetType.JOB, -1L, RecommendationSubjectType.CANDIDATE);
        assertThatThrownBy(() -> recommendationService.getRecommendations(nonPositiveId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Target ID must be positive");
    }

    @Test
    @DisplayName("getRecommendations verifies Job target existence and throws ResourceNotFoundException")
    void jobTargetNotFound() {
        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.JOB, 99L, RecommendationSubjectType.CANDIDATE
        );
        when(jobRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> recommendationService.getRecommendations(request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Job not found with ID: 99");
    }

    @Test
    @DisplayName("getRecommendations verifies Task target existence and throws ResourceNotFoundException")
    void taskTargetNotFound() {
        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.TASK, 88L, RecommendationSubjectType.EMPLOYEE
        );
        when(taskRepository.existsById(88L)).thenReturn(false);

        assertThatThrownBy(() -> recommendationService.getRecommendations(request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Task not found with ID: 88");
    }

    @Test
    @DisplayName("getRecommendations verifies Project target existence and throws ResourceNotFoundException")
    void projectTargetNotFound() {
        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.PROJECT, 77L, RecommendationSubjectType.EMPLOYEE
        );
        when(projectRepository.existsById(77L)).thenReturn(false);

        assertThatThrownBy(() -> recommendationService.getRecommendations(request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Project not found with ID: 77");
    }

    @Test
    @DisplayName("getRecommendations dispatches to first supporting strategy when strategyName is not specified")
    void defaultStrategyDispatch() {
        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.JOB, 10L, RecommendationSubjectType.CANDIDATE
        );
        when(jobRepository.existsById(10L)).thenReturn(true);
        when(mockStrategyA.supports(request)).thenReturn(false);
        when(mockStrategyB.supports(request)).thenReturn(true);

        RecommendationResult expectedResult = RecommendationResult.empty(request, "STRATEGY_B", 5);
        when(mockStrategyB.recommend(request)).thenReturn(expectedResult);

        RecommendationResult actual = recommendationService.getRecommendations(request);

        assertThat(actual).isSameAs(expectedResult);
        verify(mockStrategyB).recommend(request);
    }

    @Test
    @DisplayName("getRecommendations dispatches to explicitly named strategy")
    void explicitNamedStrategyDispatch() {
        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.TASK, 20L, RecommendationSubjectType.EMPLOYEE, 5, "STRATEGY_A"
        );
        when(taskRepository.existsById(20L)).thenReturn(true);
        when(mockStrategyA.getName()).thenReturn("STRATEGY_A");
        when(mockStrategyA.supports(request)).thenReturn(true);

        RecommendationResult expectedResult = RecommendationResult.empty(request, "STRATEGY_A", 12);
        when(mockStrategyA.recommend(request)).thenReturn(expectedResult);

        RecommendationResult actual = recommendationService.getRecommendations(request);

        assertThat(actual).isSameAs(expectedResult);
        verify(mockStrategyA).recommend(request);
    }

    @Test
    @DisplayName("getRecommendations throws IllegalArgumentException when named strategy does not exist")
    void namedStrategyNotFound() {
        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.JOB, 10L, RecommendationSubjectType.CANDIDATE, 5, "NON_EXISTENT"
        );
        when(jobRepository.existsById(10L)).thenReturn(true);
        when(mockStrategyA.getName()).thenReturn("STRATEGY_A");
        when(mockStrategyB.getName()).thenReturn("STRATEGY_B");

        assertThatThrownBy(() -> recommendationService.getRecommendations(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Recommendation strategy not found with name: NON_EXISTENT");
    }

    @Test
    @DisplayName("getRecommendations throws IllegalArgumentException when named strategy does not support request")
    void namedStrategyDoesNotSupport() {
        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.JOB, 10L, RecommendationSubjectType.CANDIDATE, 5, "STRATEGY_A"
        );
        when(jobRepository.existsById(10L)).thenReturn(true);
        when(mockStrategyA.getName()).thenReturn("STRATEGY_A");
        when(mockStrategyA.supports(request)).thenReturn(false);

        assertThatThrownBy(() -> recommendationService.getRecommendations(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not support target: JOB and subject: CANDIDATE");
    }

    @Test
    @DisplayName("getRecommendations throws UnsupportedOperationException when no registered strategy supports request")
    void noStrategySupportsThrows() {
        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.PROJECT, 5L, RecommendationSubjectType.CANDIDATE
        );
        when(projectRepository.existsById(5L)).thenReturn(true);
        when(mockStrategyA.supports(request)).thenReturn(false);
        when(mockStrategyB.supports(request)).thenReturn(false);

        assertThatThrownBy(() -> recommendationService.getRecommendations(request))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessage("No recommendation strategy available for target type: PROJECT and subject type: CANDIDATE");
    }

    @Test
    @DisplayName("getAvailableStrategies returns names of all registered strategies")
    void getAvailableStrategies() {
        when(mockStrategyA.getName()).thenReturn("ALPHA");
        when(mockStrategyB.getName()).thenReturn("BETA");

        List<String> names = recommendationService.getAvailableStrategies();

        assertThat(names).containsExactly("ALPHA", "BETA");
    }

    @Test
    @DisplayName("hasStrategyFor checks support correctly")
    void hasStrategyFor() {
        when(mockStrategyA.supports(any())).thenReturn(true);

        boolean supported = recommendationService.hasStrategyFor(
                RecommendationTargetType.JOB, RecommendationSubjectType.CANDIDATE
        );

        assertThat(supported).isTrue();
    }
}
