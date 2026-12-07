package com.taskmatch.recommendation.readiness;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.job.EmploymentType;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.job.JobStatus;
import com.taskmatch.recommendation.evaluation.CandidateRecommendationEvaluationResult;
import com.taskmatch.recommendation.evaluation.CandidateRecommendationEvaluationService;
import com.taskmatch.recommendation.evaluation.CandidateRecommendationFeedbackMetrics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationStrategyReadinessServiceTest {

    @Mock
    private CandidateRecommendationEvaluationService evaluationService;

    @Mock
    private JobRepository jobRepository;

    private RecommendationStrategyDecisionService decisionService;
    private RecommendationReadinessPolicy policy;
    private Clock fixedClock;
    private RecommendationStrategyReadinessService readinessService;

    private static final Instant FIXED_INSTANT = Instant.parse("2026-10-07T12:00:00Z");

    @BeforeEach
    void setUp() {
        decisionService = new RecommendationStrategyDecisionService();
        policy = RecommendationReadinessPolicy.defaultPolicy();
        fixedClock = Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);
        readinessService = new RecommendationStrategyReadinessService(
                evaluationService, decisionService, policy, jobRepository, fixedClock
        );
    }

    private CandidateRecommendationEvaluationResult createResult(
            int totalEvaluated,
            double overlapRate,
            boolean top1Agreement,
            double avgAbsRankDiff,
            long feedbackCount) {
        return new CandidateRecommendationEvaluationResult(
                1L,
                10,
                totalEvaluated,
                "CANDIDATE_JOB_MATCH",
                "CANDIDATE_JOB_KNN",
                top1Agreement,
                (int) Math.round((overlapRate / 100.0) * 10),
                overlapRate,
                1.0,
                avgAbsRankDiff,
                (int) Math.round(avgAbsRankDiff),
                80.0,
                82.0,
                2.0,
                100L,
                top1Agreement ? 100L : 200L,
                Collections.emptyList(),
                new CandidateRecommendationFeedbackMetrics(
                        feedbackCount, feedbackCount, 0, feedbackCount, 100.0, 0, 0.0, 1.0, 0.0, "Test feedback"
                )
        );
    }

    @Test
    @DisplayName("1. Sufficient evaluation data and all criteria pass -> READY")
    void testAllCriteriaPassYieldsReady() {
        CandidateRecommendationEvaluationResult eval = createResult(15, 70.0, true, 2.5, 8);

        RecommendationStrategyReadinessResult readiness = readinessService.evaluateReadiness(eval);

        assertThat(readiness.getReadinessStatus()).isEqualTo(RecommendationStrategyReadinessStatus.READY);
        assertThat(readiness.getDecision()).isEqualTo(RecommendationProductionDecision.READY_FOR_CONTROLLED_PROMOTION_REVIEW);
        assertThat(readiness.getCurrentProductionStrategy()).isEqualTo("CANDIDATE_JOB_MATCH");
        assertThat(readiness.getStrategyName()).isEqualTo("CANDIDATE_JOB_KNN");
        assertThat(readiness.getPassedCriteria()).containsExactly(
                "MIN_EVALUATION_SAMPLE",
                "TOP_K_OVERLAP_RATE",
                "TOP_1_AGREEMENT",
                "RANK_STABILITY",
                "FEEDBACK_SAMPLE"
        );
        assertThat(readiness.getFailedCriteria()).isEmpty();
        assertThat(readiness.getEvaluatedAt()).isEqualTo(LocalDateTime.ofInstant(FIXED_INSTANT, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("2. Insufficient evaluation data -> NOT_READY with INSUFFICIENT_EVALUATION_DATA")
    void testInsufficientEvaluationDataYieldsNotReady() {
        CandidateRecommendationEvaluationResult eval = createResult(5, 80.0, true, 1.5, 10);

        RecommendationStrategyReadinessResult readiness = readinessService.evaluateReadiness(eval);

        assertThat(readiness.getReadinessStatus()).isEqualTo(RecommendationStrategyReadinessStatus.NOT_READY);
        assertThat(readiness.getDecision()).isEqualTo(RecommendationProductionDecision.INSUFFICIENT_EVALUATION_DATA);
        assertThat(readiness.getFailedCriteria()).contains("MIN_EVALUATION_SAMPLE");
    }

    @Test
    @DisplayName("3. Low Top-K overlap -> NOT_READY with REMAIN_ON_CURRENT_PRODUCTION_STRATEGY")
    void testLowTopKOverlapYieldsNotReady() {
        CandidateRecommendationEvaluationResult eval = createResult(15, 30.0, true, 2.0, 8);

        RecommendationStrategyReadinessResult readiness = readinessService.evaluateReadiness(eval);

        assertThat(readiness.getReadinessStatus()).isEqualTo(RecommendationStrategyReadinessStatus.NOT_READY);
        assertThat(readiness.getDecision()).isEqualTo(RecommendationProductionDecision.REMAIN_ON_CURRENT_PRODUCTION_STRATEGY);
        assertThat(readiness.getFailedCriteria()).contains("TOP_K_OVERLAP_RATE");
    }

    @Test
    @DisplayName("4. Excessive rank difference -> NOT_READY with REMAIN_ON_CURRENT_PRODUCTION_STRATEGY")
    void testExcessiveRankDifferenceYieldsNotReady() {
        CandidateRecommendationEvaluationResult eval = createResult(15, 70.0, true, 7.5, 8);

        RecommendationStrategyReadinessResult readiness = readinessService.evaluateReadiness(eval);

        assertThat(readiness.getReadinessStatus()).isEqualTo(RecommendationStrategyReadinessStatus.NOT_READY);
        assertThat(readiness.getDecision()).isEqualTo(RecommendationProductionDecision.REMAIN_ON_CURRENT_PRODUCTION_STRATEGY);
        assertThat(readiness.getFailedCriteria()).contains("RANK_STABILITY");
    }

    @Test
    @DisplayName("5. Insufficient feedback sample -> NOT_READY when feedback criterion is required")
    void testInsufficientFeedbackSampleYieldsNotReady() {
        CandidateRecommendationEvaluationResult eval = createResult(15, 70.0, true, 2.0, 2);

        RecommendationStrategyReadinessResult readiness = readinessService.evaluateReadiness(eval);

        assertThat(readiness.getReadinessStatus()).isEqualTo(RecommendationStrategyReadinessStatus.NOT_READY);
        assertThat(readiness.getDecision()).isEqualTo(RecommendationProductionDecision.REMAIN_ON_CURRENT_PRODUCTION_STRATEGY);
        assertThat(readiness.getFailedCriteria()).contains("FEEDBACK_SAMPLE");
    }

    @Test
    @DisplayName("6. Top-1 agreement false when configured as required -> NOT_READY")
    void testTop1AgreementFalseWhenRequiredYieldsNotReady() {
        RecommendationReadinessPolicy strictPolicy = new RecommendationReadinessPolicy(
                10, 50.0, true, 5.0, 5, true
        );
        CandidateRecommendationEvaluationResult eval = createResult(15, 70.0, false, 2.0, 8);

        RecommendationStrategyReadinessResult readiness = readinessService.evaluateReadiness(eval, strictPolicy);

        assertThat(readiness.getReadinessStatus()).isEqualTo(RecommendationStrategyReadinessStatus.NOT_READY);
        assertThat(readiness.getDecision()).isEqualTo(RecommendationProductionDecision.REMAIN_ON_CURRENT_PRODUCTION_STRATEGY);
        assertThat(readiness.getFailedCriteria()).contains("TOP_1_AGREEMENT");
    }

    @Test
    @DisplayName("7. Optional top-1 agreement disabled -> does not fail readiness")
    void testOptionalTop1AgreementDisabledDoesNotFail() {
        RecommendationReadinessPolicy lenientPolicy = new RecommendationReadinessPolicy(
                10, 50.0, false, 5.0, 5, true
        );
        CandidateRecommendationEvaluationResult eval = createResult(15, 70.0, false, 2.0, 8);

        RecommendationStrategyReadinessResult readiness = readinessService.evaluateReadiness(eval, lenientPolicy);

        assertThat(readiness.getReadinessStatus()).isEqualTo(RecommendationStrategyReadinessStatus.READY);
        assertThat(readiness.getPassedCriteria()).contains("TOP_1_AGREEMENT");
        assertThat(readiness.getFailedCriteria()).isEmpty();
    }

    @Test
    @DisplayName("8. Multiple failed criteria correctly gathered")
    void testMultipleFailedCriteria() {
        CandidateRecommendationEvaluationResult eval = createResult(5, 20.0, false, 8.0, 1);

        RecommendationStrategyReadinessResult readiness = readinessService.evaluateReadiness(eval);

        assertThat(readiness.getReadinessStatus()).isEqualTo(RecommendationStrategyReadinessStatus.NOT_READY);
        assertThat(readiness.getDecision()).isEqualTo(RecommendationProductionDecision.INSUFFICIENT_EVALUATION_DATA);
        assertThat(readiness.getFailedCriteria()).contains(
                "MIN_EVALUATION_SAMPLE",
                "TOP_K_OVERLAP_RATE",
                "RANK_STABILITY",
                "FEEDBACK_SAMPLE"
        );
    }

    @Test
    @DisplayName("9. Deterministic passed and failed criteria ordering")
    void testDeterministicCriteriaOrdering() {
        CandidateRecommendationEvaluationResult eval = createResult(15, 20.0, true, 8.0, 8);

        RecommendationStrategyReadinessResult readiness = readinessService.evaluateReadiness(eval);

        assertThat(readiness.getPassedCriteria()).containsExactly(
                "MIN_EVALUATION_SAMPLE",
                "TOP_1_AGREEMENT",
                "FEEDBACK_SAMPLE"
        );
        assertThat(readiness.getFailedCriteria()).containsExactly(
                "TOP_K_OVERLAP_RATE",
                "RANK_STABILITY"
        );
    }

    @Test
    @DisplayName("10. Unsupported strategy throws IllegalArgumentException")
    void testUnsupportedStrategyThrowsException() {
        assertThatThrownBy(() -> readinessService.evaluateReadiness("UNKNOWN_STRATEGY"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported recommendation strategy");

        assertThatThrownBy(() -> readinessService.evaluateReadiness((String) null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("11. Nonexistent job ID throws ResourceNotFoundException")
    void testNonexistentJobThrowsException() {
        when(jobRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> readinessService.evaluateReadiness("CANDIDATE_JOB_KNN", 999L, 10))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Job not found with ID: 999");
    }

    @Test
    @DisplayName("12. Non-positive limit throws IllegalArgumentException")
    void testNonPositiveLimitThrowsException() {
        assertThatThrownBy(() -> readinessService.evaluateReadiness("CANDIDATE_JOB_KNN", 1L, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Limit must be positive");

        assertThatThrownBy(() -> readinessService.evaluateReadiness("CANDIDATE_JOB_KNN", 1L, -5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Limit must be positive");
    }

    @Test
    @DisplayName("13. JobId null evaluates first available job from jobRepository")
    void testJobIdNullEvaluatesFirstAvailableJob() {
        Job job = new Job("Eng", "Desc", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN);
        job.setId(42L);
        when(jobRepository.findAll()).thenReturn(List.of(job));

        CandidateRecommendationEvaluationResult eval = createResult(15, 70.0, true, 2.0, 8);
        when(evaluationService.evaluateJobCandidateRecommendations(eq(42L), anyInt())).thenReturn(eval);

        RecommendationStrategyReadinessResult readiness = readinessService.evaluateReadiness("CANDIDATE_JOB_KNN");

        assertThat(readiness.getReadinessStatus()).isEqualTo(RecommendationStrategyReadinessStatus.READY);
        verify(evaluationService).evaluateJobCandidateRecommendations(42L, 10);
    }

    @Test
    @DisplayName("14. JobId null when no jobs exist returns INSUFFICIENT_EVALUATION_DATA")
    void testJobIdNullWithNoJobsReturnsInsufficientData() {
        when(jobRepository.findAll()).thenReturn(Collections.emptyList());

        RecommendationStrategyReadinessResult readiness = readinessService.evaluateReadiness("CANDIDATE_JOB_KNN");

        assertThat(readiness.getReadinessStatus()).isEqualTo(RecommendationStrategyReadinessStatus.NOT_READY);
        assertThat(readiness.getDecision()).isEqualTo(RecommendationProductionDecision.INSUFFICIENT_EVALUATION_DATA);
        assertThat(readiness.getEvaluationSampleSize()).isEqualTo(0);
        assertThat(readiness.getFailedCriteria()).contains("MIN_EVALUATION_SAMPLE");
    }
}
