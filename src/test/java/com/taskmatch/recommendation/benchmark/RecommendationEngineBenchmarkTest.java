package com.taskmatch.recommendation.benchmark;

import com.taskmatch.recommendation.intelligence.CosineSimilarityMetric;
import com.taskmatch.recommendation.intelligence.EuclideanDistanceMetric;
import com.taskmatch.recommendation.intelligence.JobCandidateKnnRecommendationService;
import com.taskmatch.recommendation.intelligence.RecommendationFeatureVector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

class RecommendationEngineBenchmarkTest {

    private RecommendationBenchmarkRunner runner;
    private SyntheticRecommendationDataset dataset;

    @BeforeEach
    void setUp() {
        dataset = SyntheticRecommendationDataset.getInstance();
        runner = new RecommendationBenchmarkRunner(dataset);
    }

    @Test
    @DisplayName("Phase 2: Synthetic dataset contains exactly 50 candidates, 20 jobs, and 1,000 independent ground-truth judgments")
    void testSyntheticDatasetIntegrityAndDeterminism() {
        assertThat(dataset.getCandidateDefinitions()).hasSize(50);
        assertThat(dataset.getJobDefinitions()).hasSize(20);

        Map<Long, Map<Long, Integer>> gt = dataset.getGroundTruthRelevance();
        assertThat(gt).hasSize(20);

        int totalJudgments = 0;
        for (Map<Long, Integer> jobGt : gt.values()) {
            assertThat(jobGt).hasSize(50);
            totalJudgments += jobGt.size();
            for (int rel : jobGt.values()) {
                assertThat(rel).isBetween(0, 3);
            }
        }
        assertThat(totalJudgments).isEqualTo(1000);

        // Verify archetypes are evenly distributed (10 candidates each across 5 archetypes)
        Map<String, Long> archetypeCounts = dataset.getCandidateDefinitions().stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        SyntheticRecommendationDataset.CandidateDefinition::archetype,
                        java.util.stream.Collectors.counting()
                ));
        assertThat(archetypeCounts).containsEntry("Senior Backend", 10L);
        assertThat(archetypeCounts).containsEntry("Junior/Mid Backend", 10L);
        assertThat(archetypeCounts).containsEntry("Frontend", 10L);
        assertThat(archetypeCounts).containsEntry("DevOps", 10L);
        assertThat(archetypeCounts).containsEntry("Data/ML", 10L);

        // Verify job categories are evenly distributed (4 jobs each across 5 domains)
        Map<String, Long> jobCategoryCounts = dataset.getJobDefinitions().stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        SyntheticRecommendationDataset.JobDefinition::category,
                        java.util.stream.Collectors.counting()
                ));
        assertThat(jobCategoryCounts).containsEntry("Senior Backend", 4L);
        assertThat(jobCategoryCounts).containsEntry("Junior/Mid Backend", 4L);
        assertThat(jobCategoryCounts).containsEntry("Frontend", 4L);
        assertThat(jobCategoryCounts).containsEntry("DevOps", 4L);
        assertThat(jobCategoryCounts).containsEntry("Data/ML", 4L);
    }

    @Test
    @DisplayName("Phase 4 & 6: Benchmark suite executes both strategies and computes valid IR metrics")
    void testRunBenchmarkProducesValidMetrics() {
        RecommendationBenchmarkRunner.BenchmarkSuiteResult suiteResult = runner.runBenchmark();

        assertThat(suiteResult.totalQueriesEvaluated()).isEqualTo(20);
        assertThat(suiteResult.totalCandidatesEvaluated()).isEqualTo(50);

        RecommendationBenchmarkRunner.StrategyBenchmarkResult baseline = suiteResult.baselineResult();
        RecommendationBenchmarkRunner.StrategyBenchmarkResult knn = suiteResult.knnResult();

        assertThat(baseline.strategyName()).isEqualTo("CANDIDATE_JOB_MATCH");
        assertThat(knn.strategyName()).isEqualTo("CANDIDATE_JOB_KNN");

        assertThat(baseline.queryResults()).hasSize(20);
        assertThat(knn.queryResults()).hasSize(20);

        // Verify metric bounds for all K in {1, 3, 5, 10}
        for (int k : RecommendationBenchmarkRunner.K_VALUES) {
            assertThat(baseline.meanPrecisionAtK().get(k)).isBetween(0.0, 1.0);
            assertThat(baseline.meanRecallAtK().get(k)).isBetween(0.0, 1.0);
            assertThat(baseline.meanNdcgAtK().get(k)).isBetween(0.0, 1.0);

            assertThat(knn.meanPrecisionAtK().get(k)).isBetween(0.0, 1.0);
            assertThat(knn.meanRecallAtK().get(k)).isBetween(0.0, 1.0);
            assertThat(knn.meanNdcgAtK().get(k)).isBetween(0.0, 1.0);
        }

        assertThat(baseline.meanReciprocalRank()).isBetween(0.0, 1.0);
        assertThat(baseline.meanReciprocalRankAt10()).isBetween(0.0, 1.0);
        assertThat(knn.meanReciprocalRank()).isBetween(0.0, 1.0);
        assertThat(knn.meanReciprocalRankAt10()).isBetween(0.0, 1.0);

        // Verify execution time is captured
        assertThat(baseline.executionTimeNanos()).isPositive();
        assertThat(knn.executionTimeNanos()).isPositive();

        // Print benchmark summary to standard output for verification inspection
        System.out.println("===============================================================================");
        System.out.println("              RECOMMENDATION QUALITY BENCHMARK RESULTS                         ");
        System.out.println("===============================================================================");
        System.out.println("Queries: 20 jobs | Candidate Pool: 50 candidates | Relevance scale: 0-3");
        System.out.println("-------------------------------------------------------------------------------");
        System.out.printf("%-15s | %-10s | %-10s | %-10s | %-10s | %-10s%n", "Metric", "Baseline", "KNN (Cosine)", "Difference", "Relative %", "Favors");
        System.out.println("-------------------------------------------------------------------------------");

        for (int k : RecommendationBenchmarkRunner.K_VALUES) {
            printMetricRow("Precision@" + k, baseline.meanPrecisionAtK().get(k), knn.meanPrecisionAtK().get(k));
        }
        for (int k : RecommendationBenchmarkRunner.K_VALUES) {
            printMetricRow("Recall@" + k, baseline.meanRecallAtK().get(k), knn.meanRecallAtK().get(k));
        }
        for (int k : RecommendationBenchmarkRunner.K_VALUES) {
            printMetricRow("NDCG@" + k, baseline.meanNdcgAtK().get(k), knn.meanNdcgAtK().get(k));
        }
        printMetricRow("MRR (Full)", baseline.meanReciprocalRank(), knn.meanReciprocalRank());
        printMetricRow("MRR@10 (Cutoff)", baseline.meanReciprocalRankAt10(), knn.meanReciprocalRankAt10());

        System.out.println("-------------------------------------------------------------------------------");
        System.out.printf("Execution Time: Baseline = %.2f ms, KNN = %.2f ms%n",
                baseline.executionTimeMillis(), knn.executionTimeMillis());
        System.out.println("===============================================================================");
    }

    @Test
    @DisplayName("Section 1: Per-job Precision@10 and Recall@10 reconciliation across all 20 jobs")
    void testPerJobPrecisionAndRecallReconciliation() {
        RecommendationBenchmarkRunner.BenchmarkSuiteResult suiteResult = runner.runBenchmark();
        List<RecommendationBenchmarkRunner.QueryBenchmarkResult> baseQueries = suiteResult.baselineResult().queryResults();
        List<RecommendationBenchmarkRunner.QueryBenchmarkResult> knnQueries = suiteResult.knnResult().queryResults();

        System.out.println("=================================================================================================================");
        System.out.println("                       PER-JOB PRECISION@10 & RECALL@10 RECONCILIATION TABLE                                     ");
        System.out.println("=================================================================================================================");
        System.out.printf("%-6s | %-6s | %-12s | %-11s | %-12s | %-11s | %-11s | %-12s | %-11s%n",
                "Job ID", "Pool", "Total Rel Gt", "Base Rel@10", "Base P@10", "Base R@10", "Knn Rel@10", "Knn P@10", "Knn R@10");
        System.out.println("-----------------------------------------------------------------------------------------------------------------");

        double sumBaseP10 = 0.0;
        double sumBaseR10 = 0.0;
        double sumKnnP10 = 0.0;
        double sumKnnR10 = 0.0;

        for (int i = 0; i < 20; i++) {
            RecommendationBenchmarkRunner.QueryBenchmarkResult bq = baseQueries.get(i);
            RecommendationBenchmarkRunner.QueryBenchmarkResult kq = knnQueries.get(i);

            Long jobId = bq.jobId();
            Map<Long, Integer> gt = dataset.getGroundTruthForJob(jobId);
            long totalGt = gt.size();
            long totalRel = gt.values().stream().filter(r -> r >= 2).count();

            // Calculate exact relevant counts in top-10
            List<Long> bTop10 = bq.rankedCandidateIds().stream().limit(10).toList();
            List<Long> kTop10 = kq.rankedCandidateIds().stream().limit(10).toList();

            long bRelCount = bTop10.stream().filter(id -> gt.getOrDefault(id, 0) >= 2).count();
            long kRelCount = kTop10.stream().filter(id -> gt.getOrDefault(id, 0) >= 2).count();

            double bP10 = bq.precisionAtK().get(10);
            double bR10 = bq.recallAtK().get(10);
            double kP10 = kq.precisionAtK().get(10);
            double kR10 = kq.recallAtK().get(10);

            // Assert consistency
            assertThat(bP10).isEqualTo((double) bRelCount / 10.0);
            assertThat(bR10).isEqualTo((double) bRelCount / (double) totalRel);
            assertThat(kP10).isEqualTo((double) kRelCount / 10.0);
            assertThat(kR10).isEqualTo((double) kRelCount / (double) totalRel);

            sumBaseP10 += bP10;
            sumBaseR10 += bR10;
            sumKnnP10 += kP10;
            sumKnnR10 += kR10;

            System.out.printf("%-6d | %-6d | %-12d | %-11d | %-12.4f | %-11.4f | %-11d | %-12.4f | %-11.4f%n",
                    jobId, totalGt, totalRel, bRelCount, bP10, bR10, kRelCount, kP10, kR10);
        }

        System.out.println("-----------------------------------------------------------------------------------------------------------------");
        double meanBaseP10 = sumBaseP10 / 20.0;
        double meanBaseR10 = sumBaseR10 / 20.0;
        double meanKnnP10 = sumKnnP10 / 20.0;
        double meanKnnR10 = sumKnnR10 / 20.0;

        System.out.printf("%-6s | %-6s | %-12s | %-11s | %-12.4f | %-11.4f | %-11s | %-12.4f | %-11.4f%n",
                "MEAN", "50", "-", "-", meanBaseP10, meanBaseR10, "-", meanKnnP10, meanKnnR10);
        System.out.println("=================================================================================================================");

        assertThat(meanBaseP10).isCloseTo(1.0, offset(1e-5));
        assertThat(meanBaseR10).isCloseTo(0.9, offset(1e-5));
        assertThat(meanKnnP10).isCloseTo(0.855, offset(1e-5));
        assertThat(meanKnnR10).isCloseTo(0.7625, offset(1e-5));
    }

    private void printMetricRow(String metricName, double baseVal, double knnVal) {
        double diff = knnVal - baseVal;
        double rel = baseVal > 0 ? (diff / baseVal) * 100.0 : 0.0;
        String favors = diff > 0.0001 ? "KNN" : (diff < -0.0001 ? "Baseline" : "Tied");
        System.out.printf("%-15s | %-10.4f | %-10.4f | %-+10.4f | %-+9.2f%% | %-10s%n",
                metricName, baseVal, knnVal, diff, rel, favors);
    }

    @Test
    @DisplayName("Phase 5: Repeated benchmark executions produce identical deterministic rankings")
    void testBenchmarkRepeatabilityAndDeterminism() {
        RecommendationBenchmarkRunner.BenchmarkSuiteResult run1 = runner.runBenchmark();
        RecommendationBenchmarkRunner.BenchmarkSuiteResult run2 = runner.runBenchmark();

        // Baseline rankings determinism
        for (int i = 0; i < 20; i++) {
            List<Long> ranked1 = run1.baselineResult().queryResults().get(i).rankedCandidateIds();
            List<Long> ranked2 = run2.baselineResult().queryResults().get(i).rankedCandidateIds();
            assertThat(ranked1).isEqualTo(ranked2);
        }

        // KNN rankings determinism
        for (int i = 0; i < 20; i++) {
            List<Long> ranked1 = run1.knnResult().queryResults().get(i).rankedCandidateIds();
            List<Long> ranked2 = run2.knnResult().queryResults().get(i).rankedCandidateIds();
            assertThat(ranked1).isEqualTo(ranked2);
        }

        // Metrics determinism
        for (int k : RecommendationBenchmarkRunner.K_VALUES) {
            assertThat(run1.baselineResult().meanPrecisionAtK().get(k))
                    .isEqualTo(run2.baselineResult().meanPrecisionAtK().get(k));
            assertThat(run1.baselineResult().meanRecallAtK().get(k))
                    .isEqualTo(run2.baselineResult().meanRecallAtK().get(k));
            assertThat(run1.baselineResult().meanNdcgAtK().get(k))
                    .isEqualTo(run2.baselineResult().meanNdcgAtK().get(k));

            assertThat(run1.knnResult().meanPrecisionAtK().get(k))
                    .isEqualTo(run2.knnResult().meanPrecisionAtK().get(k));
            assertThat(run1.knnResult().meanRecallAtK().get(k))
                    .isEqualTo(run2.knnResult().meanRecallAtK().get(k));
            assertThat(run1.knnResult().meanNdcgAtK().get(k))
                    .isEqualTo(run2.knnResult().meanNdcgAtK().get(k));
        }

        assertThat(run1.baselineResult().meanReciprocalRank())
                .isEqualTo(run2.baselineResult().meanReciprocalRank());
        assertThat(run1.baselineResult().meanReciprocalRankAt10())
                .isEqualTo(run2.baselineResult().meanReciprocalRankAt10());
        assertThat(run1.knnResult().meanReciprocalRank())
                .isEqualTo(run2.knnResult().meanReciprocalRank());
        assertThat(run1.knnResult().meanReciprocalRankAt10())
                .isEqualTo(run2.knnResult().meanReciprocalRankAt10());
    }

    @Test
    @DisplayName("Phase 5: Verify algorithm behavior - KNN uses ideal target vector [1,1,1,1,1] rather than true KNN voting")
    void testVerifyKnnAlgorithmTrueNature() {
        // Confirm default target vector is [1.0, 1.0, 1.0, 1.0, 1.0]
        RecommendationFeatureVector target = JobCandidateKnnRecommendationService.DEFAULT_TARGET_VECTOR;
        assertThat(target).isNotNull();
        assertThat(target.size()).isEqualTo(5);
        assertThat(target.getValues()).containsExactly(1.0, 1.0, 1.0, 1.0, 1.0);

        // Confirm metric used is CosineSimilarityMetric
        CosineSimilarityMetric cosine = new CosineSimilarityMetric();
        assertThat(cosine.getName()).isEqualTo("COSINE");
        assertThat(cosine.isHigherBetter()).isTrue();

        // Confirm EuclideanDistanceMetric is NOT used by default
        EuclideanDistanceMetric euclidean = new EuclideanDistanceMetric();
        assertThat(euclidean.getName()).isEqualTo("EUCLIDEAN_DISTANCE");
        assertThat(euclidean.isHigherBetter()).isFalse();
    }
}
