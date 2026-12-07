package com.taskmatch.recommendation.evaluation;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.job.JobRepository;
import com.taskmatch.recommendation.CandidateJobRecommendationStrategy;
import com.taskmatch.recommendation.RecommendationFeedbackStatus;
import com.taskmatch.recommendation.RecommendationHistory;
import com.taskmatch.recommendation.RecommendationHistoryRepository;
import com.taskmatch.recommendation.RecommendationItem;
import com.taskmatch.recommendation.RecommendationRequest;
import com.taskmatch.recommendation.RecommendationResult;
import com.taskmatch.recommendation.RecommendationSubjectType;
import com.taskmatch.recommendation.RecommendationTargetType;
import com.taskmatch.recommendation.intelligence.JobCandidateKnnRankingResult;
import com.taskmatch.recommendation.intelligence.JobCandidateKnnRecommendation;
import com.taskmatch.recommendation.intelligence.JobCandidateKnnRecommendationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Read-only evaluation service that objectively compares the existing production candidate recommendation
 * strategy (CANDIDATE_JOB_MATCH from Stage 8.2) against the experimental KNN candidate ranking strategy
 * (CANDIDATE_JOB_KNN from Stage 8.8).
 *
 * <p>Operates in-memory over already-produced rankings with strictly zero database mutations, zero writes to
 * {@code RecommendationHistory}, and zero modifications to existing production scoring algorithms.</p>
 */
@Service
@Transactional(readOnly = true)
public class CandidateRecommendationEvaluationService {

    public static final String EXISTING_STRATEGY_NAME = CandidateJobRecommendationStrategy.STRATEGY_NAME;
    public static final String KNN_STRATEGY_NAME = "CANDIDATE_JOB_KNN";
    public static final int DEFAULT_K = 10;

    private final JobRepository jobRepository;
    private final CandidateJobRecommendationStrategy candidateJobRecommendationStrategy;
    private final JobCandidateKnnRecommendationService knnRecommendationService;
    private final RecommendationHistoryRepository recommendationHistoryRepository;

    @Autowired
    public CandidateRecommendationEvaluationService(
            JobRepository jobRepository,
            CandidateJobRecommendationStrategy candidateJobRecommendationStrategy,
            JobCandidateKnnRecommendationService knnRecommendationService,
            @Autowired(required = false) RecommendationHistoryRepository recommendationHistoryRepository) {
        this.jobRepository = Objects.requireNonNull(jobRepository, "jobRepository cannot be null");
        this.candidateJobRecommendationStrategy = Objects.requireNonNull(candidateJobRecommendationStrategy, "candidateJobRecommendationStrategy cannot be null");
        this.knnRecommendationService = Objects.requireNonNull(knnRecommendationService, "knnRecommendationService cannot be null");
        this.recommendationHistoryRepository = recommendationHistoryRepository;
    }

    /**
     * Evaluates candidate recommendations for a job using the default limit (K = 10).
     *
     * @param jobId job identifier
     * @return comparison evaluation result
     */
    public CandidateRecommendationEvaluationResult evaluateJobCandidateRecommendations(Long jobId) {
        return evaluateJobCandidateRecommendations(jobId, DEFAULT_K);
    }

    /**
     * Evaluates candidate recommendations for a job comparing existing production ranking against KNN ranking.
     *
     * @param jobId job identifier
     * @param k requested top-K limit (must be positive)
     * @return comparison evaluation result
     */
    public CandidateRecommendationEvaluationResult evaluateJobCandidateRecommendations(Long jobId, int k) {
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID cannot be null");
        }
        if (k <= 0) {
            throw new IllegalArgumentException("Limit must be positive: " + k);
        }
        if (!jobRepository.existsById(jobId)) {
            throw new ResourceNotFoundException("Job not found with ID: " + jobId);
        }

        // 1. Obtain existing Stage 8.2 candidate recommendations (read-only execution without persisting history)
        RecommendationRequest request = new RecommendationRequest(
                RecommendationTargetType.JOB,
                jobId,
                RecommendationSubjectType.CANDIDATE,
                k
        );
        RecommendationResult existingResult = candidateJobRecommendationStrategy.recommend(request);

        // 2. Obtain Stage 8.8 KNN candidate recommendations (purely in-memory)
        JobCandidateKnnRankingResult knnResult = knnRecommendationService.rankCandidates(jobId, null, k);

        // 3. Extract items and candidate pool sizes
        List<RecommendationItem> existingItems = (existingResult != null && existingResult.getItems() != null)
                ? existingResult.getItems()
                : Collections.emptyList();
        List<JobCandidateKnnRecommendation> knnItems = (knnResult != null && knnResult.getRankedCandidates() != null)
                ? knnResult.getRankedCandidates()
                : Collections.emptyList();

        int existingEvaluated = existingResult != null ? existingResult.getTotalEvaluated() : 0;
        int knnEvaluated = knnResult != null ? knnResult.getTotalEvaluated() : 0;
        int totalCandidatesEvaluated = Math.max(existingEvaluated, knnEvaluated);

        // 4. Top candidate agreement
        Long existingTopCandidateId = !existingItems.isEmpty() ? existingItems.get(0).getSubjectId() : null;
        Long knnTopCandidateId = !knnItems.isEmpty() ? knnItems.get(0).getCandidateId() : null;
        boolean topCandidateAgreement = (existingTopCandidateId != null && existingTopCandidateId.equals(knnTopCandidateId));

        // 5. Top-K overlap & overlap rate
        Set<Long> existingTopKIds = new LinkedHashSet<>();
        for (RecommendationItem item : existingItems) {
            existingTopKIds.add(item.getSubjectId());
        }

        Set<Long> knnTopKIds = new LinkedHashSet<>();
        for (JobCandidateKnnRecommendation item : knnItems) {
            knnTopKIds.add(item.getCandidateId());
        }

        Set<Long> overlapIds = new HashSet<>(existingTopKIds);
        overlapIds.retainAll(knnTopKIds);
        int overlapAtK = overlapIds.size();

        double overlapRateAtK = 0.0;
        int minSize = Math.min(existingTopKIds.size(), knnTopKIds.size());
        if (minSize > 0) {
            double rate = ((double) overlapAtK / minSize) * 100.0;
            overlapRateAtK = roundToOneDecimal(Math.min(100.0, Math.max(0.0, rate)));
        }

        // 6. Average scores and score difference
        double existingAverageScore = existingItems.isEmpty()
                ? 0.0
                : roundToOneDecimal(existingItems.stream().mapToDouble(RecommendationItem::getScore).average().orElse(0.0));
        double knnAverageScore = knnItems.isEmpty()
                ? 0.0
                : roundToOneDecimal(knnItems.stream().mapToDouble(JobCandidateKnnRecommendation::getSimilarityScore).average().orElse(0.0));
        double averageScoreDifference = roundToOneDecimal(knnAverageScore - existingAverageScore);

        // 7. Candidate-level comparison details across the union of both rankings
        Set<Long> allCandidateIds = new HashSet<>(existingTopKIds);
        allCandidateIds.addAll(knnTopKIds);

        Map<Long, RecommendationItem> existingMap = existingItems.stream()
                .collect(Collectors.toMap(RecommendationItem::getSubjectId, item -> item, (a, b) -> a));
        Map<Long, JobCandidateKnnRecommendation> knnMap = knnItems.stream()
                .collect(Collectors.toMap(JobCandidateKnnRecommendation::getCandidateId, item -> item, (a, b) -> a));

        List<CandidateRecommendationComparison> comparisons = new ArrayList<>(allCandidateIds.size());
        for (Long candidateId : allCandidateIds) {
            RecommendationItem existingItem = existingMap.get(candidateId);
            JobCandidateKnnRecommendation knnItem = knnMap.get(candidateId);

            String email = (existingItem != null && existingItem.getSubjectEmail() != null)
                    ? existingItem.getSubjectEmail()
                    : "";
            Integer existingRank = existingItem != null ? existingItem.getRank() : null;
            Double existingScore = existingItem != null ? existingItem.getScore() : null;
            Integer knnRank = knnItem != null ? knnItem.getRank() : null;
            Double knnScore = knnItem != null ? knnItem.getSimilarityScore() : null;

            comparisons.add(new CandidateRecommendationComparison(
                    candidateId,
                    email,
                    existingRank,
                    existingScore,
                    knnRank,
                    knnScore
            ));
        }

        // Deterministic sorting: existingRank ASC (non-null first), then knnRank ASC (non-null first), then candidateId ASC
        comparisons.sort((a, b) -> {
            if (a.getExistingRank() != null && b.getExistingRank() != null) {
                int cmp = Integer.compare(a.getExistingRank(), b.getExistingRank());
                if (cmp != 0) return cmp;
            } else if (a.getExistingRank() != null) {
                return -1;
            } else if (b.getExistingRank() != null) {
                return 1;
            } else {
                if (a.getKnnRank() != null && b.getKnnRank() != null) {
                    int cmp = Integer.compare(a.getKnnRank(), b.getKnnRank());
                    if (cmp != 0) return cmp;
                } else if (a.getKnnRank() != null) {
                    return -1;
                } else if (b.getKnnRank() != null) {
                    return 1;
                }
            }
            return Long.compare(a.getCandidateId(), b.getCandidateId());
        });

        // 8. Rank difference aggregates for candidates in both rankings
        List<CandidateRecommendationComparison> bothRanked = comparisons.stream()
                .filter(CandidateRecommendationComparison::isInBothTopK)
                .toList();

        double averageRankDifference = 0.0;
        double averageAbsoluteRankDifference = 0.0;
        int maximumAbsoluteRankDifference = 0;

        if (!bothRanked.isEmpty()) {
            averageRankDifference = roundToOneDecimal(bothRanked.stream()
                    .mapToInt(CandidateRecommendationComparison::getRankDifference)
                    .average()
                    .orElse(0.0));
            averageAbsoluteRankDifference = roundToOneDecimal(bothRanked.stream()
                    .mapToInt(c -> Math.abs(c.getRankDifference()))
                    .average()
                    .orElse(0.0));
            maximumAbsoluteRankDifference = bothRanked.stream()
                    .mapToInt(c -> Math.abs(c.getRankDifference()))
                    .max()
                    .orElse(0);
        }

        // 9. Historical feedback metrics for existing strategy (read-only audit data)
        CandidateRecommendationFeedbackMetrics feedbackMetrics = null;
        if (recommendationHistoryRepository != null) {
            feedbackMetrics = computeHistoricalFeedbackMetrics(jobId, k);
        }

        return new CandidateRecommendationEvaluationResult(
                jobId,
                k,
                totalCandidatesEvaluated,
                EXISTING_STRATEGY_NAME,
                KNN_STRATEGY_NAME,
                topCandidateAgreement,
                overlapAtK,
                overlapRateAtK,
                averageRankDifference,
                averageAbsoluteRankDifference,
                maximumAbsoluteRankDifference,
                existingAverageScore,
                knnAverageScore,
                averageScoreDifference,
                existingTopCandidateId,
                knnTopCandidateId,
                comparisons,
                feedbackMetrics
        );
    }

    private CandidateRecommendationFeedbackMetrics computeHistoricalFeedbackMetrics(Long jobId, int k) {
        List<RecommendationHistory> historyRecords = recommendationHistoryRepository
                .findByTargetTypeAndTargetIdOrderByGeneratedAtDescIdDesc(RecommendationTargetType.JOB, jobId);

        List<RecommendationHistory> strategyHistory = historyRecords.stream()
                .filter(r -> EXISTING_STRATEGY_NAME.equalsIgnoreCase(r.getStrategyName()))
                .toList();

        long evaluatedCount = strategyHistory.stream()
                .filter(r -> r.getFeedbackStatus() != null && r.getFeedbackStatus() != RecommendationFeedbackStatus.NONE)
                .count();

        List<RecommendationHistory> accepted = strategyHistory.stream()
                .filter(r -> r.getFeedbackStatus() == RecommendationFeedbackStatus.ACCEPTED)
                .toList();
        List<RecommendationHistory> rejected = strategyHistory.stream()
                .filter(r -> r.getFeedbackStatus() == RecommendationFeedbackStatus.REJECTED)
                .toList();

        long acceptedCount = accepted.size();
        long rejectedCount = rejected.size();

        long acceptedTopKCount = accepted.stream()
                .filter(r -> r.getRank() != null && r.getRank() <= k)
                .count();
        double acceptedTopKRate = acceptedCount > 0
                ? roundToOneDecimal((double) acceptedTopKCount / acceptedCount * 100.0)
                : 0.0;

        long rejectedTopKCount = rejected.stream()
                .filter(r -> r.getRank() != null && r.getRank() <= k)
                .count();
        double rejectedTopKRate = rejectedCount > 0
                ? roundToOneDecimal((double) rejectedTopKCount / rejectedCount * 100.0)
                : 0.0;

        Double avgAcceptedRank = acceptedCount > 0
                ? roundToOneDecimal(accepted.stream().mapToInt(RecommendationHistory::getRank).average().orElse(0.0))
                : null;
        Double avgRejectedRank = rejectedCount > 0
                ? roundToOneDecimal(rejected.stream().mapToInt(RecommendationHistory::getRank).average().orElse(0.0))
                : null;

        return new CandidateRecommendationFeedbackMetrics(
                evaluatedCount,
                acceptedCount,
                rejectedCount,
                acceptedTopKCount,
                acceptedTopKRate,
                rejectedTopKCount,
                rejectedTopKRate,
                avgAcceptedRank,
                avgRejectedRank,
                "Historical feedback metrics for CANDIDATE_JOB_MATCH; KNN is experimental with no historical feedback."
        );
    }

    private static double roundToOneDecimal(double val) {
        if (Double.isNaN(val) || Double.isInfinite(val)) {
            return 0.0;
        }
        return BigDecimal.valueOf(val).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }
}
