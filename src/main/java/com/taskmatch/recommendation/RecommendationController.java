package com.taskmatch.recommendation;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskRepository;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.taskmatch.recommendation.intelligence.JobCandidateFeatureRequirements;
import com.taskmatch.recommendation.intelligence.JobCandidateKnnRankingResult;
import com.taskmatch.recommendation.intelligence.JobCandidateKnnRecommendationService;
import com.taskmatch.recommendation.evaluation.CandidateRecommendationEvaluationResult;
import com.taskmatch.recommendation.evaluation.CandidateRecommendationEvaluationService;
import com.taskmatch.recommendation.readiness.RecommendationStrategyReadinessResult;
import com.taskmatch.recommendation.readiness.RecommendationStrategyReadinessService;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * REST API controller exposing recommendation engine endpoints.
 */
@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private final RecommendationService recommendationService;
    private final RecommendationHistoryService recommendationHistoryService;
    private final UserRepository userRepository;
    private final RecommendationAnalyticsService recommendationAnalyticsService;
    private final JobCandidateKnnRecommendationService jobCandidateKnnRecommendationService;
    private final CandidateRecommendationEvaluationService candidateRecommendationEvaluationService;
    private final RecommendationStrategyReadinessService recommendationStrategyReadinessService;
    private final CandidateJobRecommendationService candidateJobRecommendationService;
    private final TaskRepository taskRepository;

    /**
     * Minimal constructor requiring mandatory dependencies.
     * TaskRepository is mandatory to guarantee fail-closed authorization.
     */
    public RecommendationController(RecommendationService recommendationService, TaskRepository taskRepository) {
        this(recommendationService, null, null, null, null, null, null, null, taskRepository);
    }

    /**
     * Constructor supporting existing 8-parameter callers.
     */
    public RecommendationController(
            RecommendationService recommendationService,
            RecommendationHistoryService recommendationHistoryService,
            UserRepository userRepository,
            RecommendationAnalyticsService recommendationAnalyticsService,
            JobCandidateKnnRecommendationService jobCandidateKnnRecommendationService,
            CandidateRecommendationEvaluationService candidateRecommendationEvaluationService,
            RecommendationStrategyReadinessService recommendationStrategyReadinessService,
            TaskRepository taskRepository) {
        this(recommendationService, recommendationHistoryService, userRepository, recommendationAnalyticsService,
                jobCandidateKnnRecommendationService, candidateRecommendationEvaluationService,
                recommendationStrategyReadinessService, null, taskRepository);
    }

    /**
     * Primary constructor with all dependencies.
     * TaskRepository and RecommendationService are strictly mandatory (cannot be omitted or null).
     */
    @Autowired
    public RecommendationController(
            RecommendationService recommendationService,
            @Autowired(required = false) RecommendationHistoryService recommendationHistoryService,
            @Autowired(required = false) UserRepository userRepository,
            @Autowired(required = false) RecommendationAnalyticsService recommendationAnalyticsService,
            @Autowired(required = false) JobCandidateKnnRecommendationService jobCandidateKnnRecommendationService,
            @Autowired(required = false) CandidateRecommendationEvaluationService candidateRecommendationEvaluationService,
            @Autowired(required = false) RecommendationStrategyReadinessService recommendationStrategyReadinessService,
            @Autowired(required = false) CandidateJobRecommendationService candidateJobRecommendationService,
            TaskRepository taskRepository) {
        this.recommendationService = java.util.Objects.requireNonNull(recommendationService, "RecommendationService must not be null");
        this.taskRepository = java.util.Objects.requireNonNull(taskRepository, "TaskRepository must not be null");
        this.recommendationHistoryService = recommendationHistoryService;
        this.userRepository = userRepository;
        this.recommendationAnalyticsService = recommendationAnalyticsService;
        this.jobCandidateKnnRecommendationService = jobCandidateKnnRecommendationService;
        this.candidateRecommendationEvaluationService = candidateRecommendationEvaluationService;
        this.recommendationStrategyReadinessService = recommendationStrategyReadinessService;
        this.candidateJobRecommendationService = candidateJobRecommendationService;
    }

    /**
     * Retrieves ranked recommended open jobs for the authenticated candidate.
     * Enforces that only CANDIDATE can access personalized job recommendations.
     * Candidate identity is derived strictly from the authenticated principal.
     *
     * @param limit maximum number of recommendations to return (1 to 50, default 10)
     * @param authentication authenticated principal
     * @return scored and ranked candidate job recommendations
     */
    @GetMapping("/jobs/my")
    public ResponseEntity<CandidateJobRecommendationResult> getMyRecommendedJobs(
            @RequestParam(required = false, defaultValue = "10") Integer limit,
            Authentication authentication
    ) {
        if (limit != null && (limit < 1 || limit > 50)) {
            throw new IllegalArgumentException("Limit must be between 1 and 50");
        }
        if (authentication == null) {
            throw new AccessDeniedException("Authentication is required");
        }
        User currentUser = getAuthenticatedUser(authentication);
        if (currentUser.getRole() != Role.CANDIDATE) {
            throw new AccessDeniedException("Access denied: only CANDIDATE can access personalized recommended jobs");
        }
        if (candidateJobRecommendationService == null) {
            throw new IllegalStateException("Candidate job recommendation service is not configured");
        }
        int effectiveLimit = (limit != null) ? limit : 10;
        CandidateJobRecommendationResult result =
                candidateJobRecommendationService.recommendJobsForCandidate(currentUser.getId(), effectiveLimit);
        return ResponseEntity.ok(result);
    }

    /**
     * Retrieves ranked candidate recommendations for the specified job.
     *
     * @param jobId job identifier
     * @param limit maximum number of recommendations to return
     * @param skills optional specific skill requirements (e.g. "Java:3,Spring:2")
     * @param minExperience optional minimum years of experience required
     * @return scored and ranked candidate recommendations
     */
    @GetMapping("/jobs/{jobId}/candidates")
    public ResponseEntity<RecommendationResult> getCandidateRecommendationsForJob(
            @PathVariable Long jobId,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) List<String> skills,
            @RequestParam(required = false) Integer minExperience
    ) {
        if (limit != null && limit <= 0) {
            throw new IllegalArgumentException("Limit must be positive");
        }
        if (minExperience != null && minExperience < 0) {
            throw new IllegalArgumentException("Minimum experience must be non-negative");
        }

        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.JOB,
                jobId,
                RecommendationSubjectType.CANDIDATE,
                limit
        );

        if (skills != null && !skills.isEmpty()) {
            Map<String, Integer> parsedSkills = parseSkillParameters(skills);
            if (!parsedSkills.isEmpty()) {
                request.addAttribute("requiredSkills", parsedSkills);
            }
        }

        if (minExperience != null) {
            request.addAttribute("minExperience", minExperience);
        }

        RecommendationResult result = recommendationService.getRecommendations(request);
        return ResponseEntity.ok(result);
    }

    /**
     * Experimental KNN-based candidate ranking endpoint for the specified job.
     * Operates alongside the default production recommendation endpoint.
     *
     * @param jobId job identifier
     * @param limit maximum number of recommendations to return (K)
     * @param skills optional specific skill requirements (e.g. "Java:3,Spring:2")
     * @param minExperience optional minimum years of experience required
     * @param location optional target location
     * @param keywords optional keyword requirements
     * @return KNN-ranked candidate recommendations
     */
    @GetMapping("/jobs/{jobId}/candidates/knn")
    public ResponseEntity<JobCandidateKnnRankingResult> getKnnCandidateRecommendationsForJob(
            @PathVariable Long jobId,
            @RequestParam(required = false, defaultValue = "10") Integer limit,
            @RequestParam(required = false) List<String> skills,
            @RequestParam(required = false) Integer minExperience,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) List<String> keywords
    ) {
        if (limit != null && limit <= 0) {
            throw new IllegalArgumentException("Limit must be positive");
        }
        if (minExperience != null && minExperience < 0) {
            throw new IllegalArgumentException("Minimum experience must be non-negative");
        }
        if (jobCandidateKnnRecommendationService == null) {
            throw new IllegalStateException("KNN recommendation service is not configured");
        }

        JobCandidateFeatureRequirements.Builder builder = JobCandidateFeatureRequirements.builder()
                .minimumExperience(minExperience)
                .location(location)
                .keywords(keywords);

        if (skills != null && !skills.isEmpty()) {
            Map<String, Integer> parsedSkills = parseSkillParameters(skills);
            builder.requiredSkills(parsedSkills);
        }

        int effectiveK = (limit != null) ? limit : 10;
        JobCandidateKnnRankingResult result = jobCandidateKnnRecommendationService.rankCandidates(
                jobId,
                builder.build(),
                effectiveK
        );

        return ResponseEntity.ok(result);
    }

    /**
     * Read-only evaluation endpoint comparing production CANDIDATE_JOB_MATCH
     * against experimental CANDIDATE_JOB_KNN for the specified job.
     *
     * @param jobId job identifier
     * @param limit maximum number of recommendations to evaluate (K)
     * @return comparison and evaluation metrics
     */
    @GetMapping("/jobs/{jobId}/candidates/evaluation")
    public ResponseEntity<CandidateRecommendationEvaluationResult> evaluateCandidateRecommendationsForJob(
            @PathVariable Long jobId,
            @RequestParam(required = false, defaultValue = "10") Integer limit
    ) {
        if (limit != null && limit <= 0) {
            throw new IllegalArgumentException("Limit must be positive");
        }
        if (candidateRecommendationEvaluationService == null) {
            throw new IllegalStateException("Evaluation service is not configured");
        }
        int effectiveLimit = (limit != null) ? limit : 10;
        CandidateRecommendationEvaluationResult result =
                candidateRecommendationEvaluationService.evaluateJobCandidateRecommendations(jobId, effectiveLimit);
        return ResponseEntity.ok(result);
    }

    /**
     * Read-only governance endpoint assessing production readiness of experimental recommendation strategies.
     *
     * @param strategy strategy identifier to evaluate (defaults to CANDIDATE_JOB_KNN)
     * @param jobId optional job identifier for targeted readiness evaluation
     * @param limit maximum recommendations to evaluate (defaults to 10)
     * @return strategy readiness result
     */
    @GetMapping("/readiness")
    public ResponseEntity<RecommendationStrategyReadinessResult> getRecommendationReadiness(
            @RequestParam(required = false, defaultValue = "CANDIDATE_JOB_KNN") String strategy,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false, defaultValue = "10") Integer limit
    ) {
        if (limit != null && limit <= 0) {
            throw new IllegalArgumentException("Limit must be positive");
        }
        if (recommendationStrategyReadinessService == null) {
            throw new IllegalStateException("Readiness service is not configured");
        }
        RecommendationStrategyReadinessResult result =
                recommendationStrategyReadinessService.evaluateReadiness(strategy, jobId, limit);
        return ResponseEntity.ok(result);
    }

    /**
     * Retrieves ranked employee recommendations for the specified task.
     * Enforces project ownership for MANAGER callers and system-wide visibility for ADMIN.
     *
     * @param taskId task identifier
     * @param limit maximum number of recommendations to return
     * @param authentication authenticated principal
     * @return scored and ranked employee recommendations
     */
    @GetMapping("/tasks/{taskId}/employees")
    public ResponseEntity<RecommendationResult> getEmployeeRecommendationsForTask(
            @PathVariable Long taskId,
            @RequestParam(required = false) Integer limit,
            Authentication authentication
    ) {
        enforceTaskRecommendationOwnership(taskId, authentication);
        return getEmployeeRecommendationsForTask(taskId, limit);
    }

    public ResponseEntity<RecommendationResult> getEmployeeRecommendationsForTask(
            Long taskId,
            Integer limit
    ) {
        if (limit != null && limit <= 0) {
            throw new IllegalArgumentException("Limit must be positive");
        }

        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.TASK,
                taskId,
                RecommendationSubjectType.EMPLOYEE,
                limit
        );

        RecommendationResult result = recommendationService.getRecommendations(request);
        return ResponseEntity.ok(result);
    }

    private Map<String, Integer> parseSkillParameters(List<String> skills) {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (String item : skills) {
            if (item == null || item.isBlank()) {
                continue;
            }
            String[] parts = item.split(",");
            for (String part : parts) {
                String trimmed = part.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                if (trimmed.contains(":")) {
                    String[] pair = trimmed.split(":", 2);
                    String skillName = pair[0].trim();
                    int proficiency = 1;
                    try {
                        proficiency = Integer.parseInt(pair[1].trim());
                    } catch (NumberFormatException ignored) {
                    }
                    map.put(skillName, Math.max(1, Math.min(5, proficiency)));
                } else {
                    map.put(trimmed, 1);
                }
            }
        }
        return map;
    }

    /**
     * Retrieves historical recommendations matching optional filter criteria, ordered newest first.
     */
    @GetMapping("/history")
    public ResponseEntity<List<RecommendationHistoryResponse>> getRecommendationHistory(
            @RequestParam(required = false) String strategy,
            @RequestParam(required = false) RecommendationTargetType targetType,
            @RequestParam(required = false) Long targetId,
            @RequestParam(required = false) RecommendationSubjectType subjectType,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) RecommendationFeedbackStatus feedbackStatus
    ) {
        if (recommendationHistoryService == null) {
            return ResponseEntity.ok(Collections.emptyList());
        }
        List<RecommendationHistoryResponse> history = recommendationHistoryService.getHistory(
                strategy, targetType, targetId, subjectType, subjectId, feedbackStatus
        );
        return ResponseEntity.ok(history);
    }

    /**
     * Retrieves a single recommendation history record by its primary key ID.
     */
    @GetMapping("/history/{historyId}")
    public ResponseEntity<RecommendationHistoryResponse> getRecommendationHistoryById(
            @PathVariable Long historyId
    ) {
        if (recommendationHistoryService == null) {
            throw new ResourceNotFoundException("Recommendation history service not available");
        }
        RecommendationHistoryResponse response = recommendationHistoryService.getHistoryById(historyId);
        return ResponseEntity.ok(response);
    }

    /**
     * Records or updates user evaluation feedback on an existing recommendation history record.
     */
    @PostMapping("/history/{historyId}/feedback")
    public ResponseEntity<RecommendationHistoryResponse> recordFeedback(
            @PathVariable Long historyId,
            @Valid @RequestBody RecommendationFeedbackRequest request,
            Authentication authentication
    ) {
        if (recommendationHistoryService == null) {
            throw new ResourceNotFoundException("Recommendation history service not available");
        }
        User currentUser = getAuthenticatedUser(authentication);
        RecommendationHistoryResponse response = recommendationHistoryService.recordFeedback(
                historyId, request, currentUser != null ? currentUser.getId() : null
        );
        return ResponseEntity.ok(response);
    }

    /**
     * Retrieves overall recommendation evaluation and quality analytics matching optional filters.
     */
    @GetMapping("/analytics")
    public ResponseEntity<RecommendationAnalyticsResponse> getRecommendationAnalytics(
            @RequestParam(required = false) String strategy,
            @RequestParam(required = false) RecommendationTargetType targetType,
            @RequestParam(required = false) Long targetId,
            @RequestParam(required = false) RecommendationSubjectType subjectType,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) RecommendationFeedbackStatus feedbackStatus,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime generatedFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime generatedTo
    ) {
        if (recommendationAnalyticsService == null) {
            return ResponseEntity.ok(new RecommendationAnalyticsResponse());
        }
        RecommendationAnalyticsFilter filter = new RecommendationAnalyticsFilter(
                strategy, targetType, targetId, subjectType, subjectId, feedbackStatus, generatedFrom, generatedTo
        );
        RecommendationAnalyticsResponse response = recommendationAnalyticsService.getAnalytics(filter);
        return ResponseEntity.ok(response);
    }

    /**
     * Retrieves strategy-level evaluation summaries matching optional filters.
     */
    @GetMapping("/analytics/strategies")
    public ResponseEntity<List<RecommendationStrategyAnalytics>> getStrategyAnalytics(
            @RequestParam(required = false) String strategy,
            @RequestParam(required = false) RecommendationTargetType targetType,
            @RequestParam(required = false) Long targetId,
            @RequestParam(required = false) RecommendationSubjectType subjectType,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) RecommendationFeedbackStatus feedbackStatus,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime generatedFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime generatedTo
    ) {
        if (recommendationAnalyticsService == null) {
            return ResponseEntity.ok(Collections.emptyList());
        }
        RecommendationAnalyticsFilter filter = new RecommendationAnalyticsFilter(
                strategy, targetType, targetId, subjectType, subjectId, feedbackStatus, generatedFrom, generatedTo
        );
        List<RecommendationStrategyAnalytics> response = recommendationAnalyticsService.getStrategyAnalytics(filter);
        return ResponseEntity.ok(response);
    }

    private void enforceTaskRecommendationOwnership(Long taskId, Authentication authentication) {
        if (authentication == null) {
            throw new AccessDeniedException("Authentication is required");
        }
        User user = getAuthenticatedUser(authentication);
        if (user == null) {
            throw new AccessDeniedException("Authenticated user could not be determined");
        }

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));

        if (user.getRole() == Role.ADMIN) {
            return;
        }

        if (user.getRole() == Role.MANAGER) {
            if (task.getProject() != null && task.getProject().getManager() != null
                    && task.getProject().getManager().getId().equals(user.getId())) {
                return;
            }
            throw new AccessDeniedException("You are not authorized to view employee recommendations for this task");
        }

        throw new AccessDeniedException("Access denied: only MANAGER or ADMIN can access employee recommendations for tasks");
    }

    private User getAuthenticatedUser(Authentication authentication) {
        if (authentication == null) {
            throw new AccessDeniedException("Authentication is required");
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof User user) {
            return user;
        }
        String email;
        if (principal instanceof org.springframework.security.core.userdetails.UserDetails userDetails) {
            email = userDetails.getUsername();
        } else if (principal instanceof String emailStr) {
            email = emailStr;
        } else {
            email = authentication.getName();
        }
        if (email == null) {
            throw new AccessDeniedException("Authentication principal name is null");
        }
        if (userRepository != null) {
            return userRepository.findByEmail(email)
                    .orElseThrow(() -> new AccessDeniedException("Authenticated user not found: " + email));
        }
        throw new AccessDeniedException("User authentication cannot be resolved");
    }
}
