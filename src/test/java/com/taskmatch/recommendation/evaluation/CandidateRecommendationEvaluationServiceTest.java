package com.taskmatch.recommendation.evaluation;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.job.Job;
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
import com.taskmatch.recommendation.intelligence.RecommendationFeatureVector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CandidateRecommendationEvaluationServiceTest {

    @Mock
    private JobRepository jobRepository;

    @Mock
    private CandidateJobRecommendationStrategy candidateJobRecommendationStrategy;

    @Mock
    private JobCandidateKnnRecommendationService knnRecommendationService;

    @Mock
    private RecommendationHistoryRepository recommendationHistoryRepository;

    private CandidateRecommendationEvaluationService service;

    private final Long jobId = 100L;

    @BeforeEach
    void setUp() {
        service = new CandidateRecommendationEvaluationService(
                jobRepository,
                candidateJobRecommendationStrategy,
                knnRecommendationService,
                recommendationHistoryRepository
        );
    }

    private RecommendationResult createExistingResult(List<RecommendationItem> items, int total) {
        return new RecommendationResult(
                RecommendationTargetType.JOB,
                jobId,
                RecommendationSubjectType.CANDIDATE,
                "CANDIDATE_JOB_MATCH",
                items,
                total,
                LocalDateTime.now()
        );
    }

    private RecommendationItem createExistingItem(Long candidateId, String email, int rank, double score) {
        RecommendationItem item = new RecommendationItem(rank, candidateId, RecommendationSubjectType.CANDIDATE, score);
        item.setSubjectEmail(email);
        return item;
    }

    private JobCandidateKnnRankingResult createKnnResult(int k, List<JobCandidateKnnRecommendation> candidates, int total) {
        return new JobCandidateKnnRankingResult(jobId, k, total, "COSINE", candidates);
    }

    private JobCandidateKnnRecommendation createKnnItem(Long candidateId, int rank, double similarityScore) {
        RecommendationFeatureVector vec = RecommendationFeatureVector.of(
                List.of("f1", "f2", "f3", "f4", "f5"),
                List.of(1.0, 1.0, 1.0, 1.0, 1.0)
        );
        return new JobCandidateKnnRecommendation(candidateId, rank, similarityScore, similarityScore / 100.0, vec, "Summary");
    }

    @Test
    @DisplayName("1. Empty candidate pool returns clean zeroed result")
    void testEmptyCandidatePool() {
        when(jobRepository.existsById(jobId)).thenReturn(true);
        when(candidateJobRecommendationStrategy.recommend(any(RecommendationRequest.class)))
                .thenReturn(createExistingResult(Collections.emptyList(), 0));
        when(knnRecommendationService.rankCandidates(eq(jobId), any(), eq(10)))
                .thenReturn(createKnnResult(10, Collections.emptyList(), 0));

        CandidateRecommendationEvaluationResult result = service.evaluateJobCandidateRecommendations(jobId, 10);

        assertThat(result.getJobId()).isEqualTo(jobId);
        assertThat(result.getRequestedK()).isEqualTo(10);
        assertThat(result.getTotalCandidatesEvaluated()).isEqualTo(0);
        assertThat(result.isTopCandidateAgreement()).isFalse();
        assertThat(result.getOverlapAtK()).isEqualTo(0);
        assertThat(result.getOverlapRateAtK()).isEqualTo(0.0);
        assertThat(result.getExistingAverageScore()).isEqualTo(0.0);
        assertThat(result.getKnnAverageScore()).isEqualTo(0.0);
        assertThat(result.getAverageScoreDifference()).isEqualTo(0.0);
        assertThat(result.getAverageRankDifference()).isEqualTo(0.0);
        assertThat(result.getAverageAbsoluteRankDifference()).isEqualTo(0.0);
        assertThat(result.getMaximumAbsoluteRankDifference()).isEqualTo(0);
        assertThat(result.getExistingTopCandidateId()).isNull();
        assertThat(result.getKnnTopCandidateId()).isNull();
        assertThat(result.getComparisons()).isEmpty();
    }

    @Test
    @DisplayName("2. Single candidate in both rankings yields 100% overlap and top candidate agreement")
    void testSingleCandidateInBoth() {
        when(jobRepository.existsById(jobId)).thenReturn(true);

        RecommendationItem existingItem = createExistingItem(1L, "c1@test.com", 1, 90.0);
        JobCandidateKnnRecommendation knnItem = createKnnItem(1L, 1, 95.0);

        when(candidateJobRecommendationStrategy.recommend(any(RecommendationRequest.class)))
                .thenReturn(createExistingResult(List.of(existingItem), 1));
        when(knnRecommendationService.rankCandidates(eq(jobId), any(), eq(5)))
                .thenReturn(createKnnResult(5, List.of(knnItem), 1));

        CandidateRecommendationEvaluationResult result = service.evaluateJobCandidateRecommendations(jobId, 5);

        assertThat(result.getTotalCandidatesEvaluated()).isEqualTo(1);
        assertThat(result.isTopCandidateAgreement()).isTrue();
        assertThat(result.getExistingTopCandidateId()).isEqualTo(1L);
        assertThat(result.getKnnTopCandidateId()).isEqualTo(1L);
        assertThat(result.getOverlapAtK()).isEqualTo(1);
        assertThat(result.getOverlapRateAtK()).isEqualTo(100.0);
        assertThat(result.getExistingAverageScore()).isEqualTo(90.0);
        assertThat(result.getKnnAverageScore()).isEqualTo(95.0);
        assertThat(result.getAverageScoreDifference()).isEqualTo(5.0); // 95.0 - 90.0
        assertThat(result.getAverageRankDifference()).isEqualTo(0.0);   // 1 - 1
        assertThat(result.getMaximumAbsoluteRankDifference()).isEqualTo(0);

        assertThat(result.getComparisons()).hasSize(1);
        CandidateRecommendationComparison comp = result.getComparisons().get(0);
        assertThat(comp.getCandidateId()).isEqualTo(1L);
        assertThat(comp.getRankDifference()).isEqualTo(0);
        assertThat(comp.getScoreDifference()).isEqualTo(5.0);
        assertThat(comp.isInBothTopK()).isTrue();
    }

    @Test
    @DisplayName("3. Identical rankings across multiple candidates yields 0 rank difference and 100% overlap")
    void testIdenticalRankings() {
        when(jobRepository.existsById(jobId)).thenReturn(true);

        List<RecommendationItem> existingItems = List.of(
                createExistingItem(1L, "c1@test.com", 1, 95.0),
                createExistingItem(2L, "c2@test.com", 2, 85.0),
                createExistingItem(3L, "c3@test.com", 3, 75.0)
        );

        List<JobCandidateKnnRecommendation> knnItems = List.of(
                createKnnItem(1L, 1, 92.0),
                createKnnItem(2L, 2, 88.0),
                createKnnItem(3L, 3, 70.0)
        );

        when(candidateJobRecommendationStrategy.recommend(any(RecommendationRequest.class)))
                .thenReturn(createExistingResult(existingItems, 3));
        when(knnRecommendationService.rankCandidates(eq(jobId), any(), eq(10)))
                .thenReturn(createKnnResult(10, knnItems, 3));

        CandidateRecommendationEvaluationResult result = service.evaluateJobCandidateRecommendations(jobId, 10);

        assertThat(result.isTopCandidateAgreement()).isTrue();
        assertThat(result.getOverlapAtK()).isEqualTo(3);
        assertThat(result.getOverlapRateAtK()).isEqualTo(100.0);
        assertThat(result.getAverageRankDifference()).isEqualTo(0.0);
        assertThat(result.getAverageAbsoluteRankDifference()).isEqualTo(0.0);
        assertThat(result.getMaximumAbsoluteRankDifference()).isEqualTo(0);
        assertThat(result.getExistingAverageScore()).isEqualTo(85.0); // (95 + 85 + 75) / 3
        assertThat(result.getKnnAverageScore()).isEqualTo(83.3);      // (92 + 88 + 70) / 3 = 83.333 -> 83.3
        assertThat(result.getAverageScoreDifference()).isEqualTo(-1.7); // 83.3 - 85.0 = -1.7
    }

    @Test
    @DisplayName("4. Completely disjoint rankings (zero overlap) produces 0.0 overlap rate and null differences")
    void testCompletelyDisjointRankings() {
        when(jobRepository.existsById(jobId)).thenReturn(true);

        List<RecommendationItem> existingItems = List.of(
                createExistingItem(1L, "c1@test.com", 1, 90.0),
                createExistingItem(2L, "c2@test.com", 2, 80.0)
        );

        List<JobCandidateKnnRecommendation> knnItems = List.of(
                createKnnItem(3L, 1, 85.0),
                createKnnItem(4L, 2, 75.0)
        );

        when(candidateJobRecommendationStrategy.recommend(any(RecommendationRequest.class)))
                .thenReturn(createExistingResult(existingItems, 4));
        when(knnRecommendationService.rankCandidates(eq(jobId), any(), eq(5)))
                .thenReturn(createKnnResult(5, knnItems, 4));

        CandidateRecommendationEvaluationResult result = service.evaluateJobCandidateRecommendations(jobId, 5);

        assertThat(result.isTopCandidateAgreement()).isFalse();
        assertThat(result.getExistingTopCandidateId()).isEqualTo(1L);
        assertThat(result.getKnnTopCandidateId()).isEqualTo(3L);
        assertThat(result.getOverlapAtK()).isEqualTo(0);
        assertThat(result.getOverlapRateAtK()).isEqualTo(0.0);
        assertThat(result.getAverageRankDifference()).isEqualTo(0.0);
        assertThat(result.getAverageAbsoluteRankDifference()).isEqualTo(0.0);
        assertThat(result.getMaximumAbsoluteRankDifference()).isEqualTo(0);

        // Union of {1, 2} and {3, 4} = 4 comparisons
        assertThat(result.getComparisons()).hasSize(4);
        for (CandidateRecommendationComparison comp : result.getComparisons()) {
            assertThat(comp.isInBothTopK()).isFalse();
            assertThat(comp.getRankDifference()).isNull();
            assertThat(comp.getScoreDifference()).isNull();
        }
    }

    @Test
    @DisplayName("5. Partial overlap correctly computes overlap rate, rank differences, and score differences")
    void testPartialOverlap() {
        when(jobRepository.existsById(jobId)).thenReturn(true);

        // Existing: [C1(rank 1), C2(rank 2), C3(rank 3)]
        List<RecommendationItem> existingItems = List.of(
                createExistingItem(1L, "c1@test.com", 1, 90.0),
                createExistingItem(2L, "c2@test.com", 2, 80.0),
                createExistingItem(3L, "c3@test.com", 3, 70.0)
        );

        // KNN: [C2(rank 1), C3(rank 2), C4(rank 3)]
        List<JobCandidateKnnRecommendation> knnItems = List.of(
                createKnnItem(2L, 1, 95.0),
                createKnnItem(3L, 2, 85.0),
                createKnnItem(4L, 3, 75.0)
        );

        when(candidateJobRecommendationStrategy.recommend(any(RecommendationRequest.class)))
                .thenReturn(createExistingResult(existingItems, 4));
        when(knnRecommendationService.rankCandidates(eq(jobId), any(), eq(3)))
                .thenReturn(createKnnResult(3, knnItems, 4));

        CandidateRecommendationEvaluationResult result = service.evaluateJobCandidateRecommendations(jobId, 3);

        assertThat(result.isTopCandidateAgreement()).isFalse(); // C1 vs C2
        assertThat(result.getOverlapAtK()).isEqualTo(2); // C2, C3
        // min(3, 3) = 3 -> 2/3 * 100 = 66.666 -> 66.7
        assertThat(result.getOverlapRateAtK()).isEqualTo(66.7);

        // In both:
        // C2: existingRank=2, knnRank=1 -> rankDifference = 2 - 1 = +1
        // C3: existingRank=3, knnRank=2 -> rankDifference = 3 - 2 = +1
        assertThat(result.getAverageRankDifference()).isEqualTo(1.0);
        assertThat(result.getAverageAbsoluteRankDifference()).isEqualTo(1.0);
        assertThat(result.getMaximumAbsoluteRankDifference()).isEqualTo(1);

        // Comparisons ordering:
        // 1: C1 (existing rank 1)
        // 2: C2 (existing rank 2)
        // 3: C3 (existing rank 3)
        // 4: C4 (knn rank 3)
        assertThat(result.getComparisons()).hasSize(4);
        assertThat(result.getComparisons().get(0).getCandidateId()).isEqualTo(1L);
        assertThat(result.getComparisons().get(0).isInExistingTopK()).isTrue();
        assertThat(result.getComparisons().get(0).isInKnnTopK()).isFalse();

        assertThat(result.getComparisons().get(1).getCandidateId()).isEqualTo(2L);
        assertThat(result.getComparisons().get(1).getRankDifference()).isEqualTo(1);
        assertThat(result.getComparisons().get(1).getScoreDifference()).isEqualTo(15.0); // 95 - 80

        assertThat(result.getComparisons().get(2).getCandidateId()).isEqualTo(3L);
        assertThat(result.getComparisons().get(2).getRankDifference()).isEqualTo(1);
        assertThat(result.getComparisons().get(2).getScoreDifference()).isEqualTo(15.0); // 85 - 70

        assertThat(result.getComparisons().get(3).getCandidateId()).isEqualTo(4L);
        assertThat(result.getComparisons().get(3).isInExistingTopK()).isFalse();
        assertThat(result.getComparisons().get(3).isInKnnTopK()).isTrue();
    }

    @Test
    @DisplayName("6. Top-1 agreement is true only when top candidate IDs match")
    void testTopCandidateAgreement() {
        when(jobRepository.existsById(jobId)).thenReturn(true);

        // Case A: Agreement
        when(candidateJobRecommendationStrategy.recommend(any(RecommendationRequest.class)))
                .thenReturn(createExistingResult(List.of(createExistingItem(5L, "c5", 1, 90.0)), 1));
        when(knnRecommendationService.rankCandidates(eq(jobId), any(), eq(10)))
                .thenReturn(createKnnResult(10, List.of(createKnnItem(5L, 1, 92.0)), 1));

        CandidateRecommendationEvaluationResult res1 = service.evaluateJobCandidateRecommendations(jobId, 10);
        assertThat(res1.isTopCandidateAgreement()).isTrue();

        // Case B: Disagreement
        when(candidateJobRecommendationStrategy.recommend(any(RecommendationRequest.class)))
                .thenReturn(createExistingResult(List.of(createExistingItem(5L, "c5", 1, 90.0)), 2));
        when(knnRecommendationService.rankCandidates(eq(jobId), any(), eq(10)))
                .thenReturn(createKnnResult(10, List.of(createKnnItem(6L, 1, 92.0)), 2));

        CandidateRecommendationEvaluationResult res2 = service.evaluateJobCandidateRecommendations(jobId, 10);
        assertThat(res2.isTopCandidateAgreement()).isFalse();
    }

    @Test
    @DisplayName("7. Deterministic comparison ordering: existing rank, then knn rank, then candidate ID")
    void testDeterministicComparisonOrdering() {
        when(jobRepository.existsById(jobId)).thenReturn(true);

        // Existing: C2 (rank 1), C4 (rank 2)
        List<RecommendationItem> existingItems = List.of(
                createExistingItem(2L, "c2", 1, 90.0),
                createExistingItem(4L, "c4", 2, 80.0)
        );

        // KNN: C4 (rank 1), C1 (rank 2), C3 (rank 3)
        List<JobCandidateKnnRecommendation> knnItems = List.of(
                createKnnItem(4L, 1, 95.0),
                createKnnItem(1L, 2, 85.0),
                createKnnItem(3L, 3, 75.0)
        );

        when(candidateJobRecommendationStrategy.recommend(any(RecommendationRequest.class)))
                .thenReturn(createExistingResult(existingItems, 4));
        when(knnRecommendationService.rankCandidates(eq(jobId), any(), eq(5)))
                .thenReturn(createKnnResult(5, knnItems, 4));

        CandidateRecommendationEvaluationResult result = service.evaluateJobCandidateRecommendations(jobId, 5);

        // Expected ordering:
        // C2 (existing rank 1)
        // C4 (existing rank 2)
        // C1 (no existing rank, knn rank 2)
        // C3 (no existing rank, knn rank 3)
        List<Long> orderedIds = result.getComparisons().stream()
                .map(CandidateRecommendationComparison::getCandidateId)
                .toList();

        assertThat(orderedIds).containsExactly(2L, 4L, 1L, 3L);
    }

    @Test
    @DisplayName("8. Rejects invalid limit <= 0 and null jobId")
    void testValidation() {
        assertThatThrownBy(() -> service.evaluateJobCandidateRecommendations(null, 10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Job ID cannot be null");

        assertThatThrownBy(() -> service.evaluateJobCandidateRecommendations(jobId, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Limit must be positive");

        assertThatThrownBy(() -> service.evaluateJobCandidateRecommendations(jobId, -3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Limit must be positive");
    }

    @Test
    @DisplayName("9. Throws ResourceNotFoundException for unknown job")
    void testUnknownJobThrows() {
        when(jobRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> service.evaluateJobCandidateRecommendations(999L, 10))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Job not found with ID: 999");
    }

    @Test
    @DisplayName("10. Historical feedback metrics correctly aggregated for CANDIDATE_JOB_MATCH")
    void testHistoricalFeedbackMetrics() {
        when(jobRepository.existsById(jobId)).thenReturn(true);
        when(candidateJobRecommendationStrategy.recommend(any(RecommendationRequest.class)))
                .thenReturn(createExistingResult(Collections.emptyList(), 0));
        when(knnRecommendationService.rankCandidates(eq(jobId), any(), eq(5)))
                .thenReturn(createKnnResult(5, Collections.emptyList(), 0));

        LocalDateTime now = LocalDateTime.now();
        // 1. Accepted, rank 1
        RecommendationHistory h1 = new RecommendationHistory(
                "CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, jobId,
                RecommendationSubjectType.CANDIDATE, 1L, 1, 95.0, "Good", now
        );
        h1.setFeedbackStatus(RecommendationFeedbackStatus.ACCEPTED);
        h1.setFeedbackComment("Hired");
        h1.setFeedbackByUserId(50L);
        h1.setFeedbackAt(now);

        // 2. Accepted, rank 4
        RecommendationHistory h2 = new RecommendationHistory(
                "CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, jobId,
                RecommendationSubjectType.CANDIDATE, 2L, 4, 85.0, "Okay", now
        );
        h2.setFeedbackStatus(RecommendationFeedbackStatus.ACCEPTED);
        h2.setFeedbackComment("Good fit");
        h2.setFeedbackByUserId(50L);
        h2.setFeedbackAt(now);

        // 3. Rejected, rank 8
        RecommendationHistory h3 = new RecommendationHistory(
                "CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, jobId,
                RecommendationSubjectType.CANDIDATE, 3L, 8, 70.0, "Weak", now
        );
        h3.setFeedbackStatus(RecommendationFeedbackStatus.REJECTED);
        h3.setFeedbackComment("Not qualified");
        h3.setFeedbackByUserId(50L);
        h3.setFeedbackAt(now);

        // 4. Ignored / un-evaluated (feedback status NONE)
        RecommendationHistory h4 = new RecommendationHistory(
                "CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, jobId,
                RecommendationSubjectType.CANDIDATE, 4L, 9, 65.0, "Eval", now
        );

        when(recommendationHistoryRepository.findByTargetTypeAndTargetIdOrderByGeneratedAtDescIdDesc(
                RecommendationTargetType.JOB, jobId
        )).thenReturn(List.of(h1, h2, h3, h4));

        CandidateRecommendationEvaluationResult result = service.evaluateJobCandidateRecommendations(jobId, 5);

        CandidateRecommendationFeedbackMetrics feedback = result.getFeedbackMetrics();
        assertThat(feedback).isNotNull();
        assertThat(feedback.getEvaluatedFeedbackCount()).isEqualTo(3);
        assertThat(feedback.getAcceptedCount()).isEqualTo(2);
        assertThat(feedback.getRejectedCount()).isEqualTo(1);
        // Both accepted (ranks 1 and 4) are <= K (5)
        assertThat(feedback.getAcceptedTopKCount()).isEqualTo(2);
        assertThat(feedback.getAcceptedTopKRate()).isEqualTo(100.0);
        // Rejected (rank 8) is NOT <= K (5)
        assertThat(feedback.getRejectedTopKCount()).isEqualTo(0);
        assertThat(feedback.getRejectedTopKRate()).isEqualTo(0.0);
        // Average accepted rank: (1 + 4) / 2 = 2.5
        assertThat(feedback.getAverageAcceptedRank()).isEqualTo(2.5);
        // Average rejected rank: 8.0
        assertThat(feedback.getAverageRejectedRank()).isEqualTo(8.0);
    }
}
