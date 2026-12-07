package com.taskmatch.recommendation.intelligence;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Service providing KNN-style Candidate-to-Job recommendation ranking using
 * Stage 8.7 feature extraction and Stage 8.6 generic KNN ranking infrastructure.
 *
 * <p>Operates alongside the Stage 8.2 production recommendation engine without replacing it.
 * Uses {@link CosineSimilarityMetric} as the default similarity metric across the
 * 5-dimensional normalized feature vector:
 * <ol>
 *   <li>{@code skill_coverage}</li>
 *   <li>{@code skill_proficiency}</li>
 *   <li>{@code experience_alignment}</li>
 *   <li>{@code location_alignment}</li>
 *   <li>{@code keyword_alignment}</li>
 * </ol>
 * </p>
 *
 * <p>All database operations are read-only and performed in bulk to eliminate N+1 queries.</p>
 */
@Service
public class JobCandidateKnnRecommendationService {

    public static final int DEFAULT_K = 10;

    public static final RecommendationFeatureVector DEFAULT_TARGET_VECTOR = RecommendationFeatureVector.of(
            JobCandidateFeatureExtractor.FEATURE_NAMES,
            List.of(1.0, 1.0, 1.0, 1.0, 1.0)
    );

    private final JobRepository jobRepository;
    private final UserRepository userRepository;
    private final JobCandidateFeatureExtractionService featureExtractionService;
    private final KnnRecommendationRanker knnRanker;
    private final SimilarityMetric similarityMetric;

    @Autowired
    public JobCandidateKnnRecommendationService(
            JobRepository jobRepository,
            UserRepository userRepository,
            JobCandidateFeatureExtractionService featureExtractionService) {
        this(jobRepository, userRepository, featureExtractionService,
                new KnnRecommendationRanker(new CosineSimilarityMetric()),
                new CosineSimilarityMetric());
    }

    public JobCandidateKnnRecommendationService(
            JobRepository jobRepository,
            UserRepository userRepository,
            JobCandidateFeatureExtractionService featureExtractionService,
            KnnRecommendationRanker knnRanker,
            SimilarityMetric similarityMetric) {
        this.jobRepository = Objects.requireNonNull(jobRepository, "JobRepository cannot be null");
        this.userRepository = Objects.requireNonNull(userRepository, "UserRepository cannot be null");
        this.featureExtractionService = Objects.requireNonNull(featureExtractionService, "JobCandidateFeatureExtractionService cannot be null");
        this.knnRanker = knnRanker != null ? knnRanker : new KnnRecommendationRanker(new CosineSimilarityMetric());
        this.similarityMetric = similarityMetric != null ? similarityMetric : new CosineSimilarityMetric();
    }

    /**
     * Ranks all eligible candidates in the system for a given Job using the default ideal target vector.
     */
    @Transactional(readOnly = true)
    public JobCandidateKnnRankingResult rankCandidates(
            Long jobId,
            JobCandidateFeatureRequirements requirements,
            Integer k) {
        return rankCandidates(jobId, requirements, k, DEFAULT_TARGET_VECTOR);
    }

    /**
     * Ranks all eligible candidates in the system for a given Job using a custom target vector.
     */
    @Transactional(readOnly = true)
    public JobCandidateKnnRankingResult rankCandidates(
            Long jobId,
            JobCandidateFeatureRequirements requirements,
            Integer k,
            RecommendationFeatureVector targetVector) {
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID cannot be null");
        }
        int effectiveK = (k != null) ? k : DEFAULT_K;
        if (effectiveK <= 0) {
            throw new IllegalArgumentException("k must be greater than 0: " + effectiveK);
        }
        if (targetVector == null) {
            throw new IllegalArgumentException("Target feature vector cannot be null");
        }
        validateVectorDimensions(targetVector);

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));

        JobCandidateFeatureRequirements reqs = (requirements != null) ? requirements : JobCandidateFeatureRequirements.empty();

        // 1. Bulk extract features for all eligible candidates (strictly Role.CANDIDATE)
        List<JobCandidateFeatureExtractionResult> extractionResults =
                featureExtractionService.extractFeaturesForAllCandidates(jobId, reqs);

        int totalEvaluated = extractionResults.size();
        if (totalEvaluated == 0) {
            return new JobCandidateKnnRankingResult(
                    jobId,
                    effectiveK,
                    0,
                    similarityMetric.getName(),
                    Collections.emptyList()
            );
        }

        // 2. Wrap candidate vectors for KnnRecommendationRanker
        List<KnnCandidate<Long>> knnCandidates = new ArrayList<>(totalEvaluated);
        Map<Long, JobCandidateFeatureExtractionResult> resultMap = new HashMap<>();

        for (JobCandidateFeatureExtractionResult res : extractionResults) {
            validateVectorDimensions(res.getFeatureVector());
            knnCandidates.add(new KnnCandidate<>(res.getCandidateId(), res.getFeatureVector()));
            resultMap.put(res.getCandidateId(), res);
        }

        // 3. Rank candidates using generic KnnRecommendationRanker and CosineSimilarityMetric
        KnnRecommendationResult<Long> knnResult = knnRanker.rank(
                targetVector,
                knnCandidates,
                effectiveK,
                similarityMetric
        );

        // 4. Convert to JobCandidateKnnRecommendation items
        List<JobCandidateKnnRecommendation> recommendations = new ArrayList<>(knnResult.size());
        for (KnnRankedItem<Long> item : knnResult.getItems()) {
            double rawCosine = item.getScore();
            double similarityScore = roundScore(Math.max(0.0, rawCosine) * 100.0);

            JobCandidateFeatureExtractionResult extRes = resultMap.get(item.getId());
            String summary = extRes != null ? extRes.getSummary() : "";

            recommendations.add(new JobCandidateKnnRecommendation(
                    item.getId(),
                    item.getRank(),
                    similarityScore,
                    rawCosine,
                    item.getFeatureVector(),
                    summary
            ));
        }

        return new JobCandidateKnnRankingResult(
                jobId,
                effectiveK,
                totalEvaluated,
                similarityMetric.getName(),
                recommendations
        );
    }

    /**
     * Ranks a specific subset of candidates for a given Job.
     */
    @Transactional(readOnly = true)
    public JobCandidateKnnRankingResult rankCandidates(
            Long jobId,
            List<Long> candidateIds,
            JobCandidateFeatureRequirements requirements,
            Integer k) {
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID cannot be null");
        }
        if (candidateIds == null) {
            throw new IllegalArgumentException("Candidate IDs cannot be null");
        }
        int effectiveK = (k != null) ? k : DEFAULT_K;
        if (effectiveK <= 0) {
            throw new IllegalArgumentException("k must be greater than 0: " + effectiveK);
        }

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));

        if (candidateIds.isEmpty()) {
            return new JobCandidateKnnRankingResult(
                    jobId,
                    effectiveK,
                    0,
                    similarityMetric.getName(),
                    Collections.emptyList()
            );
        }

        JobCandidateFeatureRequirements reqs = (requirements != null) ? requirements : JobCandidateFeatureRequirements.empty();

        List<JobCandidateFeatureExtractionResult> extractionResults =
                featureExtractionService.extractFeaturesForCandidates(jobId, candidateIds, reqs);

        int totalEvaluated = extractionResults.size();
        if (totalEvaluated == 0) {
            return new JobCandidateKnnRankingResult(
                    jobId,
                    effectiveK,
                    0,
                    similarityMetric.getName(),
                    Collections.emptyList()
            );
        }

        List<KnnCandidate<Long>> knnCandidates = new ArrayList<>(totalEvaluated);
        Map<Long, JobCandidateFeatureExtractionResult> resultMap = new HashMap<>();

        for (JobCandidateFeatureExtractionResult res : extractionResults) {
            validateVectorDimensions(res.getFeatureVector());
            knnCandidates.add(new KnnCandidate<>(res.getCandidateId(), res.getFeatureVector()));
            resultMap.put(res.getCandidateId(), res);
        }

        KnnRecommendationResult<Long> knnResult = knnRanker.rank(
                DEFAULT_TARGET_VECTOR,
                knnCandidates,
                effectiveK,
                similarityMetric
        );

        List<JobCandidateKnnRecommendation> recommendations = new ArrayList<>(knnResult.size());
        for (KnnRankedItem<Long> item : knnResult.getItems()) {
            double rawCosine = item.getScore();
            double similarityScore = roundScore(Math.max(0.0, rawCosine) * 100.0);

            JobCandidateFeatureExtractionResult extRes = resultMap.get(item.getId());
            String summary = extRes != null ? extRes.getSummary() : "";

            recommendations.add(new JobCandidateKnnRecommendation(
                    item.getId(),
                    item.getRank(),
                    similarityScore,
                    rawCosine,
                    item.getFeatureVector(),
                    summary
            ));
        }

        return new JobCandidateKnnRankingResult(
                jobId,
                effectiveK,
                totalEvaluated,
                similarityMetric.getName(),
                recommendations
        );
    }

    private void validateVectorDimensions(RecommendationFeatureVector vector) {
        if (vector.size() != JobCandidateFeatureExtractor.FEATURE_NAMES.size() ||
                !vector.getFeatureNames().equals(JobCandidateFeatureExtractor.FEATURE_NAMES)) {
            throw new IllegalArgumentException("Feature vector schema " + vector.getFeatureNames() +
                    " does not match expected schema " + JobCandidateFeatureExtractor.FEATURE_NAMES);
        }
    }

    private double roundScore(double val) {
        return BigDecimal.valueOf(val).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }
}
