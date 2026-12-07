package com.taskmatch.recommendation;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.job.JobRepository;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.task.TaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Orchestrator service for the TaskMatch Recommendation Engine.
 *
 * <p>Validates recommendation requests, verifies target entity existence,
 * selects the appropriate {@link RecommendationStrategy}, and delegates execution
 * without coupling callers or controllers to concrete scoring or similarity algorithms.</p>
 */
@Service
public class RecommendationService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationService.class);

    private final List<RecommendationStrategy> strategies;
    private final JobRepository jobRepository;
    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final RecommendationHistoryService recommendationHistoryService;

    public RecommendationService(List<RecommendationStrategy> strategies) {
        this(strategies, null, null, null, null);
    }

    public RecommendationService(List<RecommendationStrategy> strategies,
                                 JobRepository jobRepository,
                                 TaskRepository taskRepository,
                                 ProjectRepository projectRepository) {
        this(strategies, jobRepository, taskRepository, projectRepository, null);
    }

    @Autowired
    public RecommendationService(List<RecommendationStrategy> strategies,
                                 @Autowired(required = false) JobRepository jobRepository,
                                 @Autowired(required = false) TaskRepository taskRepository,
                                 @Autowired(required = false) ProjectRepository projectRepository,
                                 @Autowired(required = false) RecommendationHistoryService recommendationHistoryService) {
        this.strategies = strategies != null ? new ArrayList<>(strategies) : new ArrayList<>();
        this.jobRepository = jobRepository;
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
        this.recommendationHistoryService = recommendationHistoryService;
    }

    @Transactional
    public RecommendationResult getRecommendations(RecommendationRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Recommendation request must not be null");
        }

        // 1. Validate request structure and parameters
        request.validate();
        log.info("Generating recommendations: targetType={}, targetId={}", request.getTargetType(), request.getTargetId());

        // 2. Verify target entity existence
        validateTargetExistence(request.getTargetType(), request.getTargetId());

        // 3. Resolve recommendation strategy
        RecommendationStrategy strategy = resolveStrategy(request);

        // 4. Delegate to strategy
        RecommendationResult result = strategy.recommend(request);

        // 5. Persist recommendation history snapshot
        if (recommendationHistoryService != null && result != null && !result.getItems().isEmpty()) {
            recommendationHistoryService.recordRecommendations(result);
        }

        log.info("Recommendations generated: targetType={}, targetId={}, itemCount={}",
                request.getTargetType(), request.getTargetId(), result != null ? result.getItems().size() : 0);
        return result;
    }

    private void validateTargetExistence(RecommendationTargetType targetType, Long targetId) {
        switch (targetType) {
            case JOB -> {
                if (jobRepository != null && !jobRepository.existsById(targetId)) {
                    throw new ResourceNotFoundException("Job not found with ID: " + targetId);
                }
            }
            case TASK -> {
                if (taskRepository != null && !taskRepository.existsById(targetId)) {
                    throw new ResourceNotFoundException("Task not found with ID: " + targetId);
                }
            }
            case PROJECT -> {
                if (projectRepository != null && !projectRepository.existsById(targetId)) {
                    throw new ResourceNotFoundException("Project not found with ID: " + targetId);
                }
            }
        }
    }

    private RecommendationStrategy resolveStrategy(RecommendationRequest request) {
        if (request.getStrategyName() != null && !request.getStrategyName().isBlank()) {
            String requestedName = request.getStrategyName().trim();
            RecommendationStrategy matched = strategies.stream()
                    .filter(s -> s.getName().equalsIgnoreCase(requestedName))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Recommendation strategy not found with name: " + requestedName));

            if (!matched.supports(request)) {
                throw new IllegalArgumentException("Strategy '" + matched.getName()
                        + "' does not support target: " + request.getTargetType()
                        + " and subject: " + request.getSubjectType());
            }
            return matched;
        }

        // Prefer specialized strategies over generic FOUNDATION fallback
        return strategies.stream()
                .filter(s -> !FoundationRecommendationStrategy.STRATEGY_NAME.equalsIgnoreCase(s.getName()))
                .filter(s -> s.supports(request))
                .findFirst()
                .or(() -> strategies.stream()
                        .filter(s -> s.supports(request))
                        .findFirst())
                .orElseThrow(() -> new UnsupportedOperationException(
                        "No recommendation strategy available for target type: "
                                + request.getTargetType() + " and subject type: " + request.getSubjectType()
                ));
    }

    public List<String> getAvailableStrategies() {
        return strategies.stream()
                .map(RecommendationStrategy::getName)
                .toList();
    }

    public boolean hasStrategyFor(RecommendationTargetType targetType, RecommendationSubjectType subjectType) {
        RecommendationRequest testRequest = new RecommendationRequest(targetType, 1L, subjectType);
        return strategies.stream().anyMatch(s -> s.supports(testRequest));
    }
}
