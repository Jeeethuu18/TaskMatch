package com.taskmatch.recommendation.intelligence;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.job.EmploymentType;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.job.JobStatus;
import com.taskmatch.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("JobCandidateKnnRecommendationService Tests")
class JobCandidateKnnRecommendationServiceTest {

    @Mock
    private JobRepository jobRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private JobCandidateFeatureExtractionService featureExtractionService;

    private JobCandidateKnnRecommendationService service;
    private Job testJob;

    @BeforeEach
    void setUp() {
        service = new JobCandidateKnnRecommendationService(
                jobRepository,
                userRepository,
                featureExtractionService
        );

        testJob = new Job("Senior Backend Developer", "Java Spring Boot specialist",
                "New York, NY", EmploymentType.FULL_TIME, JobStatus.OPEN);
        testJob.setId(10L);
    }

    private JobCandidateFeatureExtractionResult createExtractionResult(Long candidateId, List<Double> values, String summary) {
        RecommendationFeatureVector vector = RecommendationFeatureVector.of(
                JobCandidateFeatureExtractor.FEATURE_NAMES,
                values
        );
        return new JobCandidateFeatureExtractionResult(
                10L, candidateId, vector, Map.of("id", candidateId), summary
        );
    }

    @Test
    @DisplayName("Should rank identical candidate vector with cosine similarity 1.0 and score 100.0")
    void testIdenticalCandidateRankedAtTop() {
        when(jobRepository.findById(10L)).thenReturn(Optional.of(testJob));

        // Candidate 1: perfect match (1.0 across all 5 dimensions)
        // Candidate 2: partial match (0.5 across all dimensions)
        List<JobCandidateFeatureExtractionResult> extracted = List.of(
                createExtractionResult(101L, List.of(1.0, 1.0, 1.0, 1.0, 1.0), "Perfect match"),
                createExtractionResult(102L, List.of(0.2, 0.2, 0.2, 0.2, 0.2), "Low match")
        );
        when(featureExtractionService.extractFeaturesForAllCandidates(eq(10L), any()))
                .thenReturn(extracted);

        JobCandidateKnnRankingResult result = service.rankCandidates(10L, null, 10);

        assertEquals(10L, result.getJobId());
        assertEquals(10, result.getRequestedK());
        assertEquals(2, result.getTotalEvaluated());
        assertEquals("COSINE", result.getMetricName());
        assertEquals(2, result.size());

        JobCandidateKnnRecommendation topCandidate = result.getRankedCandidates().get(0);
        assertEquals(101L, topCandidate.getCandidateId());
        assertEquals(1, topCandidate.getRank());
        assertEquals(1.0, topCandidate.getRawCosineSimilarity(), 1e-6);
        assertEquals(100.0, topCandidate.getSimilarityScore(), 1e-6);
        assertEquals(1.0, topCandidate.getSkillCoverage());
        assertEquals(1.0, topCandidate.getSkillProficiency());
        assertEquals(1.0, topCandidate.getExperienceAlignment());
        assertEquals(1.0, topCandidate.getLocationAlignment());
        assertEquals(1.0, topCandidate.getKeywordAlignment());
    }

    @Test
    @DisplayName("Should rank higher similarity candidate above lower similarity candidate")
    void testHigherSimilarityRankedFirst() {
        when(jobRepository.findById(10L)).thenReturn(Optional.of(testJob));

        // Ideal target is [1, 1, 1, 1, 1]
        // c1: [0.9, 0.9, 0.9, 1.0, 0.9] -> high similarity
        // c2: [0.3, 0.2, 0.1, 0.0, 0.1] -> low similarity
        // c3: [0.7, 0.7, 0.7, 1.0, 0.8] -> medium similarity
        List<JobCandidateFeatureExtractionResult> extracted = List.of(
                createExtractionResult(201L, List.of(0.3, 0.2, 0.1, 0.0, 0.1), "Low"),
                createExtractionResult(202L, List.of(0.9, 0.9, 0.9, 1.0, 0.9), "High"),
                createExtractionResult(203L, List.of(0.7, 0.7, 0.7, 1.0, 0.8), "Medium")
        );
        when(featureExtractionService.extractFeaturesForAllCandidates(eq(10L), any()))
                .thenReturn(extracted);

        JobCandidateKnnRankingResult result = service.rankCandidates(10L, null, 10);

        assertEquals(3, result.size());
        assertEquals(202L, result.getRankedCandidates().get(0).getCandidateId());
        assertEquals(1, result.getRankedCandidates().get(0).getRank());

        assertEquals(203L, result.getRankedCandidates().get(1).getCandidateId());
        assertEquals(2, result.getRankedCandidates().get(1).getRank());

        assertEquals(201L, result.getRankedCandidates().get(2).getCandidateId());
        assertEquals(3, result.getRankedCandidates().get(2).getRank());

        assertTrue(result.getRankedCandidates().get(0).getSimilarityScore() >
                result.getRankedCandidates().get(1).getSimilarityScore());
        assertTrue(result.getRankedCandidates().get(1).getSimilarityScore() >
                result.getRankedCandidates().get(2).getSimilarityScore());
    }

    @Test
    @DisplayName("Should deterministically break score ties using candidate ID ascending")
    void testDeterministicTieBreakingByCandidateId() {
        when(jobRepository.findById(10L)).thenReturn(Optional.of(testJob));

        // Candidates with identical feature vectors (same cosine score)
        List<JobCandidateFeatureExtractionResult> extracted = List.of(
                createExtractionResult(350L, List.of(0.8, 0.8, 0.8, 0.8, 0.8), "Same"),
                createExtractionResult(120L, List.of(0.8, 0.8, 0.8, 0.8, 0.8), "Same"),
                createExtractionResult(240L, List.of(0.8, 0.8, 0.8, 0.8, 0.8), "Same")
        );
        when(featureExtractionService.extractFeaturesForAllCandidates(eq(10L), any()))
                .thenReturn(extracted);

        JobCandidateKnnRankingResult result = service.rankCandidates(10L, null, 10);

        assertEquals(3, result.size());
        // Natural ordering: 120 < 240 < 350
        assertEquals(120L, result.getRankedCandidates().get(0).getCandidateId());
        assertEquals(1, result.getRankedCandidates().get(0).getRank());

        assertEquals(240L, result.getRankedCandidates().get(1).getCandidateId());
        assertEquals(2, result.getRankedCandidates().get(1).getRank());

        assertEquals(350L, result.getRankedCandidates().get(2).getCandidateId());
        assertEquals(3, result.getRankedCandidates().get(2).getRank());
    }

    @Test
    @DisplayName("Should truncate results to requested K and preserve totalEvaluated count")
    void testKTruncationAndTotalEvaluated() {
        when(jobRepository.findById(10L)).thenReturn(Optional.of(testJob));

        List<JobCandidateFeatureExtractionResult> extracted = List.of(
                createExtractionResult(1L, List.of(1.0, 1.0, 1.0, 1.0, 1.0), "C1"),
                createExtractionResult(2L, List.of(1.0, 1.0, 1.0, 1.0, 0.0), "C2"),
                createExtractionResult(3L, List.of(1.0, 1.0, 0.0, 0.0, 0.0), "C3"),
                createExtractionResult(4L, List.of(1.0, 0.0, 0.0, 0.0, 0.0), "C4")
        );
        when(featureExtractionService.extractFeaturesForAllCandidates(eq(10L), any()))
                .thenReturn(extracted);

        // Request K = 2 out of 4 total candidates
        JobCandidateKnnRankingResult result = service.rankCandidates(10L, null, 2);

        assertEquals(2, result.getRequestedK());
        assertEquals(4, result.getTotalEvaluated()); // Total before truncation
        assertEquals(2, result.size());             // Truncated count

        assertEquals(1L, result.getRankedCandidates().get(0).getCandidateId());
        assertEquals(1, result.getRankedCandidates().get(0).getRank());
        assertEquals(2L, result.getRankedCandidates().get(1).getCandidateId());
        assertEquals(2, result.getRankedCandidates().get(1).getRank());
    }

    @Test
    @DisplayName("Should return all candidates when K is larger than candidate count")
    void testKLargerThanCandidateCount() {
        when(jobRepository.findById(10L)).thenReturn(Optional.of(testJob));

        List<JobCandidateFeatureExtractionResult> extracted = List.of(
                createExtractionResult(1L, List.of(1.0, 1.0, 1.0, 1.0, 1.0), "C1"),
                createExtractionResult(2L, List.of(0.8, 0.8, 0.8, 0.8, 0.8), "C2")
        );
        when(featureExtractionService.extractFeaturesForAllCandidates(eq(10L), any()))
                .thenReturn(extracted);

        // K = 10 with only 2 candidates
        JobCandidateKnnRankingResult result = service.rankCandidates(10L, null, 10);

        assertEquals(10, result.getRequestedK());
        assertEquals(2, result.getTotalEvaluated());
        assertEquals(2, result.size());
    }

    @Test
    @DisplayName("Should return empty result when candidate pool is empty")
    void testEmptyCandidatePool() {
        when(jobRepository.findById(10L)).thenReturn(Optional.of(testJob));
        when(featureExtractionService.extractFeaturesForAllCandidates(eq(10L), any()))
                .thenReturn(Collections.emptyList());

        JobCandidateKnnRankingResult result = service.rankCandidates(10L, null, 10);

        assertTrue(result.isEmpty());
        assertEquals(0, result.size());
        assertEquals(0, result.getTotalEvaluated());
        assertEquals(10, result.getRequestedK());
    }

    @Test
    @DisplayName("Should reject invalid K <= 0")
    void testInvalidKThrows() {
        assertThrows(IllegalArgumentException.class, () -> service.rankCandidates(10L, null, 0));
        assertThrows(IllegalArgumentException.class, () -> service.rankCandidates(10L, null, -5));
    }

    @Test
    @DisplayName("Should throw when Job ID is null or Job is not found")
    void testJobValidationThrows() {
        assertThrows(IllegalArgumentException.class, () -> service.rankCandidates(null, null, 10));

        when(jobRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.rankCandidates(999L, null, 10));
    }

    @Test
    @DisplayName("Should reject incompatible target vector dimensions")
    void testIncompatibleTargetVectorThrows() {
        RecommendationFeatureVector invalidDimVector = RecommendationFeatureVector.of(
                List.of("skill_coverage", "other"),
                List.of(1.0, 1.0)
        );

        assertThrows(IllegalArgumentException.class, () ->
                service.rankCandidates(10L, null, 10, invalidDimVector));
    }

    @Test
    @DisplayName("Should rank specific subset of candidates with rankCandidates(jobId, candidateIds, reqs, k)")
    void testRankSpecificCandidateSubset() {
        when(jobRepository.findById(10L)).thenReturn(Optional.of(testJob));

        List<JobCandidateFeatureExtractionResult> extracted = List.of(
                createExtractionResult(101L, List.of(0.9, 0.9, 0.9, 0.9, 0.9), "C1"),
                createExtractionResult(102L, List.of(0.5, 0.5, 0.5, 0.5, 0.5), "C2")
        );
        when(featureExtractionService.extractFeaturesForCandidates(eq(10L), eq(List.of(101L, 102L)), any()))
                .thenReturn(extracted);

        JobCandidateKnnRankingResult result = service.rankCandidates(
                10L, List.of(101L, 102L), null, 5);

        assertEquals(2, result.size());
        assertEquals(101L, result.getRankedCandidates().get(0).getCandidateId());
        assertEquals(102L, result.getRankedCandidates().get(1).getCandidateId());
    }

    @Test
    @DisplayName("Should convert similarity to 0-100 scale and round to 1 decimal place")
    void testSimilarityScoreConversionAndRounding() {
        when(jobRepository.findById(10L)).thenReturn(Optional.of(testJob));

        // c1: cosine similarity ~ 0.95618
        List<JobCandidateFeatureExtractionResult> extracted = List.of(
                createExtractionResult(101L, List.of(0.5, 0.5, 1.0, 1.0, 1.0), "C1")
        );
        when(featureExtractionService.extractFeaturesForAllCandidates(eq(10L), any()))
                .thenReturn(extracted);

        JobCandidateKnnRankingResult result = service.rankCandidates(10L, null, 10);

        JobCandidateKnnRecommendation item = result.getRankedCandidates().get(0);
        assertTrue(item.getSimilarityScore() >= 0.0 && item.getSimilarityScore() <= 100.0);
        // Verify rounded to 1 decimal place
        assertEquals(item.getSimilarityScore(), Math.round(item.getSimilarityScore() * 10.0) / 10.0, 1e-6);
    }
}
