package com.taskmatch.recommendation.benchmark;

import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.recommendation.CandidateJobRecommendationStrategy;
import com.taskmatch.recommendation.RecommendationItem;
import com.taskmatch.recommendation.RecommendationProfile;
import com.taskmatch.recommendation.RecommendationProfileService;
import com.taskmatch.recommendation.RecommendationRequest;
import com.taskmatch.recommendation.RecommendationResult;
import com.taskmatch.recommendation.RecommendationSubjectType;
import com.taskmatch.recommendation.RecommendationTargetType;
import com.taskmatch.recommendation.evaluation.RecommendationQualityMetrics;
import com.taskmatch.recommendation.intelligence.CosineSimilarityMetric;
import com.taskmatch.recommendation.intelligence.JobCandidateFeatureExtractionService;
import com.taskmatch.recommendation.intelligence.JobCandidateFeatureExtractor;
import com.taskmatch.recommendation.intelligence.JobCandidateFeatureRequirements;
import com.taskmatch.recommendation.intelligence.JobCandidateKnnRankingResult;
import com.taskmatch.recommendation.intelligence.JobCandidateKnnRecommendation;
import com.taskmatch.recommendation.intelligence.JobCandidateKnnRecommendationService;
import com.taskmatch.recommendation.intelligence.KnnRecommendationRanker;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserProfileRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Repeatable, test-only benchmark execution runner that evaluates both existing
 * candidate-to-job recommendation strategies against the independent synthetic ground truth.
 *
 * <p>Operates strictly in-memory using test fixtures without modifying production code or
 * touching persistent database records.</p>
 */
public class RecommendationBenchmarkRunner {

    public static final List<Integer> K_VALUES = List.of(1, 3, 5, 10);

    public record QueryBenchmarkResult(
            Long jobId,
            String jobTitle,
            String jobCategory,
            List<Long> rankedCandidateIds,
            Map<Integer, Double> precisionAtK,
            Map<Integer, Double> recallAtK,
            Map<Integer, Double> ndcgAtK,
            double reciprocalRank,
            double reciprocalRankAt10
    ) {}

    public record StrategyBenchmarkResult(
            String strategyName,
            long executionTimeNanos,
            List<QueryBenchmarkResult> queryResults,
            Map<Integer, Double> meanPrecisionAtK,
            Map<Integer, Double> meanRecallAtK,
            Map<Integer, Double> meanNdcgAtK,
            double meanReciprocalRank,
            double meanReciprocalRankAt10
    ) {
        public double executionTimeMillis() {
            return executionTimeNanos / 1_000_000.0;
        }
    }

    public record BenchmarkSuiteResult(
            StrategyBenchmarkResult baselineResult,
            StrategyBenchmarkResult knnResult,
            int totalQueriesEvaluated,
            int totalCandidatesEvaluated
    ) {}

    private final SyntheticRecommendationDataset dataset;
    private final CandidateJobRecommendationStrategy baselineStrategy;
    private final JobCandidateKnnRecommendationService knnRecommendationService;
    private final Map<Long, Job> jobMap = new HashMap<>();

    public RecommendationBenchmarkRunner() {
        this(SyntheticRecommendationDataset.getInstance());
    }

    public RecommendationBenchmarkRunner(SyntheticRecommendationDataset dataset) {
        this.dataset = dataset;

        for (Job job : dataset.getJobs()) {
            this.jobMap.put(job.getId(), job);
        }

        // 1. Mock dependencies for Baseline Strategy
        JobRepository jobRepository = mock(JobRepository.class);
        when(jobRepository.findById(any())).thenAnswer(inv -> Optional.ofNullable(jobMap.get(inv.getArgument(0))));
        when(jobRepository.existsById(any())).thenAnswer(inv -> jobMap.containsKey(inv.getArgument(0)));

        RecommendationProfileService profileService = mock(RecommendationProfileService.class);
        when(profileService.getAllCandidateProfiles()).thenReturn(dataset.getCandidateProfiles());

        SkillRepository skillRepository = mock(SkillRepository.class);
        List<Skill> catalogSkills = new ArrayList<>(dataset.getSkillsCatalog().values());
        when(skillRepository.findAll()).thenReturn(catalogSkills);

        this.baselineStrategy = new CandidateJobRecommendationStrategy(
                jobRepository,
                profileService,
                skillRepository
        );

        // 2. Mock dependencies for KNN Strategy
        List<User> candidateUsers = dataset.getCandidateUsers();
        Map<Long, UserProfile> userProfilesMap = dataset.getUserProfilesMap(candidateUsers);
        Map<Long, List<UserSkill>> userSkillsMap = dataset.getUserSkillsMap(candidateUsers);

        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.findByRole(Role.CANDIDATE)).thenReturn(candidateUsers);
        when(userRepository.findAllById(anyCollection())).thenAnswer(inv -> {
            @SuppressWarnings("unchecked")
            Iterable<Long> ids = inv.getArgument(0);
            List<User> list = new ArrayList<>();
            Map<Long, User> uMap = new HashMap<>();
            for (User u : candidateUsers) uMap.put(u.getId(), u);
            for (Long id : ids) {
                if (uMap.containsKey(id)) list.add(uMap.get(id));
            }
            return list;
        });

        UserProfileRepository userProfileRepository = mock(UserProfileRepository.class);
        when(userProfileRepository.findByUserIdIn(anyCollection())).thenAnswer(inv -> {
            @SuppressWarnings("unchecked")
            Iterable<Long> ids = inv.getArgument(0);
            List<UserProfile> list = new ArrayList<>();
            for (Long id : ids) {
                UserProfile up = userProfilesMap.get(id);
                if (up != null) list.add(up);
            }
            return list;
        });

        UserSkillRepository userSkillRepository = mock(UserSkillRepository.class);
        when(userSkillRepository.findByUserIdInWithSkill(anyCollection())).thenAnswer(inv -> {
            @SuppressWarnings("unchecked")
            Iterable<Long> ids = inv.getArgument(0);
            List<UserSkill> list = new ArrayList<>();
            for (Long id : ids) {
                List<UserSkill> usList = userSkillsMap.get(id);
                if (usList != null) list.addAll(usList);
            }
            return list;
        });

        JobCandidateFeatureExtractor extractor = new JobCandidateFeatureExtractor();
        JobCandidateFeatureExtractionService featureExtractionService = new JobCandidateFeatureExtractionService(
                jobRepository,
                userRepository,
                userProfileRepository,
                userSkillRepository,
                skillRepository,
                extractor
        );

        KnnRecommendationRanker knnRanker = new KnnRecommendationRanker(new CosineSimilarityMetric());
        this.knnRecommendationService = new JobCandidateKnnRecommendationService(
                jobRepository,
                userRepository,
                featureExtractionService,
                knnRanker,
                new CosineSimilarityMetric()
        );
    }

    /**
     * Executes the full benchmark across all 20 jobs and 50 candidates for both strategies.
     */
    public BenchmarkSuiteResult runBenchmark() {
        StrategyBenchmarkResult baseline = runBaselineStrategy();
        StrategyBenchmarkResult knn = runKnnStrategy();

        return new BenchmarkSuiteResult(
                baseline,
                knn,
                dataset.getJobDefinitions().size(),
                dataset.getCandidateDefinitions().size()
        );
    }

    /**
     * Runs the baseline 70/30 heuristic recommendation strategy across all benchmark jobs.
     */
    public StrategyBenchmarkResult runBaselineStrategy() {
        List<SyntheticRecommendationDataset.JobDefinition> jobDefs = dataset.getJobDefinitions();
        int candidatePoolSize = dataset.getCandidateDefinitions().size();
        List<QueryBenchmarkResult> queryResults = new ArrayList<>(jobDefs.size());

        long startTime = System.nanoTime();

        for (SyntheticRecommendationDataset.JobDefinition jd : jobDefs) {
            Map<String, Object> attributes = new HashMap<>();
            attributes.put("requiredSkills", jd.requiredSkills());
            attributes.put("minExperience", jd.minExperience());

            RecommendationRequest request = new RecommendationRequest(
                    RecommendationTargetType.JOB,
                    jd.id(),
                    RecommendationSubjectType.CANDIDATE,
                    candidatePoolSize,
                    CandidateJobRecommendationStrategy.STRATEGY_NAME,
                    attributes
            );

            RecommendationResult result = baselineStrategy.recommend(request);

            List<Long> rankedIds = (result != null && result.getItems() != null)
                    ? result.getItems().stream().map(RecommendationItem::getSubjectId).toList()
                    : Collections.emptyList();

            Map<Long, Integer> groundTruth = dataset.getGroundTruthForJob(jd.id());
            queryResults.add(evaluateQuery(jd, rankedIds, groundTruth));
        }

        long elapsedNanos = System.nanoTime() - startTime;
        return aggregateStrategyResults(CandidateJobRecommendationStrategy.STRATEGY_NAME, elapsedNanos, queryResults);
    }

    /**
     * Runs the KNN / Cosine similarity recommendation strategy across all benchmark jobs.
     */
    public StrategyBenchmarkResult runKnnStrategy() {
        List<SyntheticRecommendationDataset.JobDefinition> jobDefs = dataset.getJobDefinitions();
        int candidatePoolSize = dataset.getCandidateDefinitions().size();
        Map<Long, JobCandidateFeatureRequirements> reqsMap = dataset.getFeatureRequirementsMap();
        List<QueryBenchmarkResult> queryResults = new ArrayList<>(jobDefs.size());

        long startTime = System.nanoTime();

        for (SyntheticRecommendationDataset.JobDefinition jd : jobDefs) {
            JobCandidateFeatureRequirements reqs = reqsMap.get(jd.id());

            JobCandidateKnnRankingResult result = knnRecommendationService.rankCandidates(jd.id(), reqs, candidatePoolSize);

            List<Long> rankedIds = (result != null && result.getRankedCandidates() != null)
                    ? result.getRankedCandidates().stream().map(JobCandidateKnnRecommendation::getCandidateId).toList()
                    : Collections.emptyList();

            Map<Long, Integer> groundTruth = dataset.getGroundTruthForJob(jd.id());
            queryResults.add(evaluateQuery(jd, rankedIds, groundTruth));
        }

        long elapsedNanos = System.nanoTime() - startTime;
        return aggregateStrategyResults("CANDIDATE_JOB_KNN", elapsedNanos, queryResults);
    }

    private QueryBenchmarkResult evaluateQuery(
            SyntheticRecommendationDataset.JobDefinition jd,
            List<Long> rankedIds,
            Map<Long, Integer> groundTruth) {

        Map<Integer, Double> precisions = new LinkedHashMap<>();
        Map<Integer, Double> recalls = new LinkedHashMap<>();
        Map<Integer, Double> ndcgs = new LinkedHashMap<>();

        for (int k : K_VALUES) {
            precisions.put(k, RecommendationQualityMetrics.precisionAtK(rankedIds, groundTruth, k));
            recalls.put(k, RecommendationQualityMetrics.recallAtK(rankedIds, groundTruth, k));
            ndcgs.put(k, RecommendationQualityMetrics.ndcgAtK(rankedIds, groundTruth, k));
        }

        double rr = RecommendationQualityMetrics.reciprocalRank(rankedIds, groundTruth);
        double rrAt10 = RecommendationQualityMetrics.reciprocalRankAtK(rankedIds, groundTruth, 10);

        return new QueryBenchmarkResult(
                jd.id(),
                jd.title(),
                jd.category(),
                rankedIds,
                precisions,
                recalls,
                ndcgs,
                rr,
                rrAt10
        );
    }

    private StrategyBenchmarkResult aggregateStrategyResults(
            String strategyName,
            long elapsedNanos,
            List<QueryBenchmarkResult> queryResults) {

        int totalQueries = queryResults.size();
        Map<Integer, Double> meanPrecisions = new LinkedHashMap<>();
        Map<Integer, Double> meanRecalls = new LinkedHashMap<>();
        Map<Integer, Double> meanNdcgs = new LinkedHashMap<>();

        for (int k : K_VALUES) {
            double sumP = 0.0;
            double sumR = 0.0;
            double sumNdcg = 0.0;

            for (QueryBenchmarkResult qr : queryResults) {
                sumP += qr.precisionAtK().get(k);
                sumR += qr.recallAtK().get(k);
                sumNdcg += qr.ndcgAtK().get(k);
            }

            meanPrecisions.put(k, totalQueries > 0 ? RecommendationQualityMetrics.roundMetric(sumP / totalQueries) : 0.0);
            meanRecalls.put(k, totalQueries > 0 ? RecommendationQualityMetrics.roundMetric(sumR / totalQueries) : 0.0);
            meanNdcgs.put(k, totalQueries > 0 ? RecommendationQualityMetrics.roundMetric(sumNdcg / totalQueries) : 0.0);
        }

        double sumRr = 0.0;
        double sumRrAt10 = 0.0;
        for (QueryBenchmarkResult qr : queryResults) {
            sumRr += qr.reciprocalRank();
            sumRrAt10 += qr.reciprocalRankAt10();
        }
        double meanMmr = totalQueries > 0 ? RecommendationQualityMetrics.roundMetric(sumRr / totalQueries) : 0.0;
        double meanMmrAt10 = totalQueries > 0 ? RecommendationQualityMetrics.roundMetric(sumRrAt10 / totalQueries) : 0.0;

        return new StrategyBenchmarkResult(
                strategyName,
                elapsedNanos,
                queryResults,
                meanPrecisions,
                meanRecalls,
                meanNdcgs,
                meanMmr,
                meanMmrAt10
        );
    }
}
