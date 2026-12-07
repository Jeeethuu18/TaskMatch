package com.taskmatch.recommendation.readiness;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.recommendation.evaluation.CandidateRecommendationEvaluationResult;
import com.taskmatch.recommendation.evaluation.CandidateRecommendationEvaluationService;
import com.taskmatch.recommendation.evaluation.CandidateRecommendationFeedbackMetrics;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Service evaluating the production readiness of recommendation strategies.
 *
 * <p>Enforces deterministic readiness criteria over Stage 8.9 evaluation results without
 * modifying production behavior, scoring algorithms, or persisting recommendation history snapshots.</p>
 */
@Service
@Transactional(readOnly = true)
public class RecommendationStrategyReadinessService {

    public static final String CRITERION_MIN_EVALUATION_SAMPLE = "MIN_EVALUATION_SAMPLE";
    public static final String CRITERION_TOP_K_OVERLAP_RATE = "TOP_K_OVERLAP_RATE";
    public static final String CRITERION_TOP_1_AGREEMENT = "TOP_1_AGREEMENT";
    public static final String CRITERION_RANK_STABILITY = "RANK_STABILITY";
    public static final String CRITERION_FEEDBACK_SAMPLE = "FEEDBACK_SAMPLE";

    private final CandidateRecommendationEvaluationService evaluationService;
    private final RecommendationStrategyDecisionService decisionService;
    private final RecommendationReadinessPolicy policy;
    private final JobRepository jobRepository;
    private final Clock clock;

    public RecommendationStrategyReadinessService(
            CandidateRecommendationEvaluationService evaluationService,
            RecommendationStrategyDecisionService decisionService,
            RecommendationReadinessPolicy policy) {
        this(evaluationService, decisionService, policy, null, Clock.systemDefaultZone());
    }

    public RecommendationStrategyReadinessService(
            CandidateRecommendationEvaluationService evaluationService,
            RecommendationStrategyDecisionService decisionService,
            RecommendationReadinessPolicy policy,
            JobRepository jobRepository) {
        this(evaluationService, decisionService, policy, jobRepository, Clock.systemDefaultZone());
    }

    @Autowired
    public RecommendationStrategyReadinessService(
            CandidateRecommendationEvaluationService evaluationService,
            RecommendationStrategyDecisionService decisionService,
            RecommendationReadinessPolicy policy,
            @Autowired(required = false) JobRepository jobRepository,
            @Autowired(required = false) Clock clock) {
        this.evaluationService = Objects.requireNonNull(evaluationService, "evaluationService cannot be null");
        this.decisionService = Objects.requireNonNull(decisionService, "decisionService cannot be null");
        this.policy = policy != null ? policy : RecommendationReadinessPolicy.defaultPolicy();
        this.jobRepository = jobRepository;
        this.clock = clock != null ? clock : Clock.systemDefaultZone();
    }

    /**
     * Evaluates production readiness for a specified experimental strategy.
     *
     * @param strategyName experimental strategy identifier
     * @return readiness evaluation result
     */
    public RecommendationStrategyReadinessResult evaluateReadiness(String strategyName) {
        return evaluateReadiness(strategyName, null, 10, this.policy);
    }

    /**
     * Evaluates production readiness for a specified experimental strategy and target job.
     *
     * @param strategyName experimental strategy identifier
     * @param jobId target job identifier (optional)
     * @param limit evaluation limit K (optional)
     * @return readiness evaluation result
     */
    public RecommendationStrategyReadinessResult evaluateReadiness(String strategyName, Long jobId, Integer limit) {
        return evaluateReadiness(strategyName, jobId, limit, this.policy);
    }

    /**
     * Evaluates production readiness for a specified experimental strategy with custom policy.
     *
     * @param strategyName experimental strategy identifier
     * @param jobId target job identifier (optional)
     * @param limit evaluation limit K (optional)
     * @param customPolicy readiness evaluation policy
     * @return readiness evaluation result
     */
    public RecommendationStrategyReadinessResult evaluateReadiness(
            String strategyName,
            Long jobId,
            Integer limit,
            RecommendationReadinessPolicy customPolicy) {
        if (strategyName == null || !decisionService.isExperimentalStrategy(strategyName)) {
            throw new IllegalArgumentException("Unsupported recommendation strategy: " + strategyName);
        }

        if (limit != null && limit <= 0) {
            throw new IllegalArgumentException("Limit must be positive: " + limit);
        }

        int effectiveK = (limit != null) ? limit : 10;
        RecommendationReadinessPolicy effectivePolicy = (customPolicy != null) ? customPolicy : this.policy;

        CandidateRecommendationEvaluationResult evaluationResult;
        if (jobId != null) {
            if (jobRepository != null && !jobRepository.existsById(jobId)) {
                throw new ResourceNotFoundException("Job not found with ID: " + jobId);
            }
            evaluationResult = evaluationService.evaluateJobCandidateRecommendations(jobId, effectiveK);
        } else {
            List<Job> jobs = jobRepository != null ? jobRepository.findAll() : Collections.emptyList();
            if (jobs.isEmpty()) {
                evaluationResult = createEmptyEvaluationResult(strategyName, effectiveK);
            } else {
                Long targetJobId = jobs.get(0).getId();
                evaluationResult = evaluationService.evaluateJobCandidateRecommendations(targetJobId, effectiveK);
            }
        }

        return evaluateReadiness(evaluationResult, effectivePolicy);
    }

    /**
     * Evaluates production readiness directly from an existing Stage 8.9 evaluation result.
     *
     * @param evaluationResult Stage 8.9 evaluation result
     * @return readiness evaluation result
     */
    public RecommendationStrategyReadinessResult evaluateReadiness(CandidateRecommendationEvaluationResult evaluationResult) {
        return evaluateReadiness(evaluationResult, this.policy);
    }

    /**
     * Evaluates production readiness directly from an existing Stage 8.9 evaluation result using a custom policy.
     *
     * @param evaluationResult Stage 8.9 evaluation result
     * @param customPolicy readiness evaluation policy
     * @return readiness evaluation result
     */
    public RecommendationStrategyReadinessResult evaluateReadiness(
            CandidateRecommendationEvaluationResult evaluationResult,
            RecommendationReadinessPolicy customPolicy) {
        Objects.requireNonNull(evaluationResult, "evaluationResult cannot be null");
        RecommendationReadinessPolicy effectivePolicy = (customPolicy != null) ? customPolicy : this.policy;

        String strategyName = evaluationResult.getKnnStrategyName();
        String currentProduction = decisionService.getCurrentProductionStrategy();

        int evaluationSampleSize = evaluationResult.getTotalCandidatesEvaluated();
        int topK = evaluationResult.getRequestedK();
        int topKOverlap = evaluationResult.getOverlapAtK();
        double topKOverlapRate = evaluationResult.getOverlapRateAtK();
        boolean topCandidateAgreement = evaluationResult.isTopCandidateAgreement();
        double averageAbsoluteRankDifference = evaluationResult.getAverageAbsoluteRankDifference();
        int feedbackSampleSize = evaluationResult.getFeedbackMetrics() != null
                ? (int) Math.min(Integer.MAX_VALUE, evaluationResult.getFeedbackMetrics().getEvaluatedFeedbackCount())
                : 0;

        List<String> passedCriteria = new ArrayList<>();
        List<String> failedCriteria = new ArrayList<>();

        // 1. MIN_EVALUATION_SAMPLE
        if (evaluationSampleSize >= effectivePolicy.getMinEvaluationCandidates()) {
            passedCriteria.add(CRITERION_MIN_EVALUATION_SAMPLE);
        } else {
            failedCriteria.add(CRITERION_MIN_EVALUATION_SAMPLE);
        }

        // 2. TOP_K_OVERLAP_RATE
        if (topKOverlapRate >= effectivePolicy.getMinTopKOverlapRate()) {
            passedCriteria.add(CRITERION_TOP_K_OVERLAP_RATE);
        } else {
            failedCriteria.add(CRITERION_TOP_K_OVERLAP_RATE);
        }

        // 3. TOP_1_AGREEMENT
        if (!effectivePolicy.isRequireTop1Agreement() || topCandidateAgreement) {
            passedCriteria.add(CRITERION_TOP_1_AGREEMENT);
        } else {
            failedCriteria.add(CRITERION_TOP_1_AGREEMENT);
        }

        // 4. RANK_STABILITY
        if (averageAbsoluteRankDifference <= effectivePolicy.getMaxAverageAbsoluteRankDifference()) {
            passedCriteria.add(CRITERION_RANK_STABILITY);
        } else {
            failedCriteria.add(CRITERION_RANK_STABILITY);
        }

        // 5. FEEDBACK_SAMPLE
        if (!effectivePolicy.isRequireFeedbackSample() || feedbackSampleSize >= effectivePolicy.getMinFeedbackSampleSize()) {
            passedCriteria.add(CRITERION_FEEDBACK_SAMPLE);
        } else {
            failedCriteria.add(CRITERION_FEEDBACK_SAMPLE);
        }

        RecommendationStrategyReadinessStatus status;
        RecommendationProductionDecision decision;

        if (failedCriteria.isEmpty()) {
            status = RecommendationStrategyReadinessStatus.READY;
            decision = RecommendationProductionDecision.READY_FOR_CONTROLLED_PROMOTION_REVIEW;
        } else if (failedCriteria.contains(CRITERION_MIN_EVALUATION_SAMPLE)) {
            status = RecommendationStrategyReadinessStatus.NOT_READY;
            decision = RecommendationProductionDecision.INSUFFICIENT_EVALUATION_DATA;
        } else {
            status = RecommendationStrategyReadinessStatus.NOT_READY;
            decision = RecommendationProductionDecision.REMAIN_ON_CURRENT_PRODUCTION_STRATEGY;
        }

        LocalDateTime evaluatedAt = LocalDateTime.now(this.clock);

        return new RecommendationStrategyReadinessResult(
                strategyName,
                currentProduction,
                status,
                decision,
                evaluationSampleSize,
                topK,
                topKOverlap,
                topKOverlapRate,
                topCandidateAgreement,
                averageAbsoluteRankDifference,
                feedbackSampleSize,
                passedCriteria,
                failedCriteria,
                evaluatedAt
        );
    }

    private CandidateRecommendationEvaluationResult createEmptyEvaluationResult(String strategyName, int k) {
        return new CandidateRecommendationEvaluationResult(
                0L,
                k,
                0,
                decisionService.getCurrentProductionStrategy(),
                strategyName,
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
                Collections.emptyList(),
                new CandidateRecommendationFeedbackMetrics(0, 0, 0, 0, 0.0, 0, 0.0, 0.0, 0.0, "No historical feedback available")
        );
    }
}
