package com.taskmatch.recommendation;

import com.taskmatch.recommendation.evaluation.CandidateRecommendationEvaluationService;
import com.taskmatch.recommendation.intelligence.JobCandidateKnnRecommendationService;
import com.taskmatch.recommendation.readiness.RecommendationStrategyReadinessService;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.TaskRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.UnsatisfiedDependencyException;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * Focused Spring application-context tests verifying the fail-closed dependency contract
 * of {@link RecommendationController}.
 *
 * Verifies that:
 * 1. Missing {@link TaskRepository} causes an application-context startup failure
 *    (UnsatisfiedDependencyException -> NoSuchBeanDefinitionException).
 * 2. Providing mandatory {@link TaskRepository} alongside {@link RecommendationService}
 *    allows the application context to start successfully.
 * 3. A partially configured controller can NEVER be instantiated without TaskRepository.
 * 4. Direct constructor calls reject null TaskRepository with NullPointerException.
 */
class RecommendationControllerSpringDependencyFailClosedTest {

    @Test
    @DisplayName("1. Spring application context FAILS to start when mandatory TaskRepository is missing")
    void contextStartupFails_whenTaskRepositoryIsMissing() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            // Register mandatory RecommendationService, but deliberately omit TaskRepository
            context.getBeanFactory().registerSingleton("recommendationService", mock(RecommendationService.class));
            context.register(RecommendationController.class);

            // Context refresh MUST fail because TaskRepository is not available
            assertThatThrownBy(context::refresh)
                    .isInstanceOf(UnsatisfiedDependencyException.class)
                    .hasRootCauseInstanceOf(NoSuchBeanDefinitionException.class)
                    .satisfies(ex -> {
                        Throwable rootCause = ex.getCause();
                        while (rootCause.getCause() != null) {
                            rootCause = rootCause.getCause();
                        }
                        assertThat(rootCause)
                                .isInstanceOf(NoSuchBeanDefinitionException.class)
                                .hasMessageContaining("com.taskmatch.task.TaskRepository");
                    });

            // Verify context refresh failed, context is closed/inactive, and controller bean was never created
            assertThat(context.isActive()).isFalse();
            assertThatThrownBy(() -> context.getBean(RecommendationController.class))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    @Test
    @DisplayName("2. Spring application context SUCCEEDS when mandatory TaskRepository is provided")
    void contextStartupSucceeds_whenTaskRepositoryIsProvided() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            // Register mandatory dependencies
            context.getBeanFactory().registerSingleton("recommendationService", mock(RecommendationService.class));
            context.getBeanFactory().registerSingleton("taskRepository", mock(TaskRepository.class));
            context.register(RecommendationController.class);

            // Context refresh must succeed
            context.refresh();

            assertThat(context.isActive()).isTrue();
            assertThat(context.containsBean("recommendationController")).isTrue();
            RecommendationController controller = context.getBean(RecommendationController.class);
            assertThat(controller).isNotNull();
        }
    }

    @Test
    @DisplayName("3. Spring application context SUCCEEDS with all optional dependencies and mandatory TaskRepository")
    void contextStartupSucceeds_withAllDependenciesAndMandatoryTaskRepository() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            // Mandatory beans
            context.getBeanFactory().registerSingleton("recommendationService", mock(RecommendationService.class));
            context.getBeanFactory().registerSingleton("taskRepository", mock(TaskRepository.class));

            // Optional beans
            context.getBeanFactory().registerSingleton("recommendationHistoryService", mock(RecommendationHistoryService.class));
            context.getBeanFactory().registerSingleton("userRepository", mock(UserRepository.class));
            context.getBeanFactory().registerSingleton("recommendationAnalyticsService", mock(RecommendationAnalyticsService.class));
            context.getBeanFactory().registerSingleton("jobCandidateKnnRecommendationService", mock(JobCandidateKnnRecommendationService.class));
            context.getBeanFactory().registerSingleton("candidateRecommendationEvaluationService", mock(CandidateRecommendationEvaluationService.class));
            context.getBeanFactory().registerSingleton("recommendationStrategyReadinessService", mock(RecommendationStrategyReadinessService.class));

            context.register(RecommendationController.class);

            // Context refresh must succeed
            context.refresh();

            assertThat(context.isActive()).isTrue();
            assertThat(context.containsBean("recommendationController")).isTrue();
            RecommendationController controller = context.getBean(RecommendationController.class);
            assertThat(controller).isNotNull();
        }
    }

    @Test
    @DisplayName("4. Programmatic constructor fails fast with NullPointerException when TaskRepository is null")
    void constructorFailsFast_whenTaskRepositoryIsNull() {
        RecommendationService service = mock(RecommendationService.class);

        assertThatThrownBy(() -> new RecommendationController(service, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("TaskRepository must not be null");

        assertThatThrownBy(() -> new RecommendationController(
                service, null, null, null, null, null, null, null
        )).isInstanceOf(NullPointerException.class)
                .hasMessage("TaskRepository must not be null");
    }
}
