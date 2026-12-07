package com.taskmatch.recommendation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationAnalyticsServiceTest {

    @Mock
    private RecommendationHistoryRepository repository;

    private RecommendationAnalyticsService service;

    @BeforeEach
    void setUp() {
        service = new RecommendationAnalyticsService(repository);
    }

    private RecommendationHistory createRecord(
            String strategy,
            RecommendationTargetType targetType,
            Long targetId,
            RecommendationSubjectType subjectType,
            Long subjectId,
            int rank,
            double score,
            RecommendationFeedbackStatus feedbackStatus,
            LocalDateTime generatedAt
    ) {
        RecommendationHistory entity = new RecommendationHistory(
                strategy, targetType, targetId, subjectType, subjectId, rank, score, "Explanation", generatedAt
        );
        entity.setFeedbackStatus(feedbackStatus);
        return entity;
    }

    @Nested
    @DisplayName("Empty Dataset & Zero-Denominator Safety")
    class EmptyAndZeroDenominatorTests {

        @Test
        @DisplayName("1. Empty history returns zero counts, zero rates, null score/rank stats, and default bands")
        void emptyHistoryReturnsDefaultZeroResponse() {
            RecommendationAnalyticsResponse response = service.calculateMetrics(Collections.emptyList());

            assertThat(response.getTotalRecommendations()).isEqualTo(0L);
            assertThat(response.getFeedbackCounts().get(RecommendationFeedbackStatus.NONE)).isEqualTo(0L);
            assertThat(response.getFeedbackCounts().get(RecommendationFeedbackStatus.ACCEPTED)).isEqualTo(0L);
            assertThat(response.getFeedbackCounts().get(RecommendationFeedbackStatus.REJECTED)).isEqualTo(0L);
            assertThat(response.getFeedbackCounts().get(RecommendationFeedbackStatus.IGNORED)).isEqualTo(0L);

            assertThat(response.getFeedbackCoverageRate()).isEqualTo(0.0);
            assertThat(response.getAcceptanceRate()).isEqualTo(0.0);
            assertThat(response.getRejectionRate()).isEqualTo(0.0);
            assertThat(response.getIgnoredRate()).isEqualTo(0.0);

            assertThat(response.getAverageScore()).isNull();
            assertThat(response.getMinimumScore()).isNull();
            assertThat(response.getMaximumScore()).isNull();

            assertThat(response.getAverageRank()).isNull();
            assertThat(response.getMinimumRank()).isNull();
            assertThat(response.getMaximumRank()).isNull();
            assertThat(response.getAverageRankAccepted()).isNull();
            assertThat(response.getAverageRankRejected()).isNull();

            assertThat(response.getByStrategy()).isEmpty();
            assertThat(response.getByScoreBand()).hasSize(5);
            assertThat(response.getByRankBand()).hasSize(5);
        }

        @Test
        @DisplayName("11. Zero-denominator handling: calculateRate safely returns 0.0 without division by zero")
        void calculateRateZeroDenominator() {
            assertThat(RecommendationAnalyticsService.calculateRate(0, 0)).isEqualTo(0.0);
            assertThat(RecommendationAnalyticsService.calculateRate(5, 0)).isEqualTo(0.0);
            assertThat(RecommendationAnalyticsService.calculateRate(0, 10)).isEqualTo(0.0);
            assertThat(RecommendationAnalyticsService.calculateRate(-2, 10)).isEqualTo(0.0);
            assertThat(RecommendationAnalyticsService.calculateRate(5, -10)).isEqualTo(0.0);
        }
    }

    @Nested
    @DisplayName("Volume, Feedback Counts & Rates")
    class VolumeFeedbackAndRatesTests {

        @Test
        @DisplayName("2-6. Correctly tallies total recommendations and counts for NONE, ACCEPTED, REJECTED, IGNORED")
        void talliesTotalAndFeedbackCounts() {
            LocalDateTime now = LocalDateTime.now();
            List<RecommendationHistory> records = List.of(
                    createRecord("CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 10L, 1, 90.0, RecommendationFeedbackStatus.ACCEPTED, now),
                    createRecord("CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 11L, 2, 80.0, RecommendationFeedbackStatus.REJECTED, now),
                    createRecord("CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 12L, 3, 70.0, RecommendationFeedbackStatus.IGNORED, now),
                    createRecord("CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 13L, 4, 60.0, RecommendationFeedbackStatus.NONE, now)
            );

            RecommendationAnalyticsResponse response = service.calculateMetrics(records);

            assertThat(response.getTotalRecommendations()).isEqualTo(4L);
            assertThat(response.getFeedbackCounts().get(RecommendationFeedbackStatus.ACCEPTED)).isEqualTo(1L);
            assertThat(response.getFeedbackCounts().get(RecommendationFeedbackStatus.REJECTED)).isEqualTo(1L);
            assertThat(response.getFeedbackCounts().get(RecommendationFeedbackStatus.IGNORED)).isEqualTo(1L);
            assertThat(response.getFeedbackCounts().get(RecommendationFeedbackStatus.NONE)).isEqualTo(1L);
        }

        @Test
        @DisplayName("7-10. Computes feedback coverage, acceptance, rejection, and ignored rates accurately")
        void computesFeedbackRates() {
            LocalDateTime now = LocalDateTime.now();
            // 10 total: 4 NONE, 3 ACCEPTED, 2 REJECTED, 1 IGNORED
            // Evaluated = 3 + 2 + 1 = 6
            // Coverage = 6 / 10 = 60.0%
            // Acceptance = 3 / 6 = 50.0%
            // Rejection = 2 / 6 = 33.3%
            // Ignored = 1 / 6 = 16.7%
            List<RecommendationHistory> records = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                records.add(createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, (long) i, 1, 80.0, RecommendationFeedbackStatus.NONE, now));
            }
            for (int i = 0; i < 3; i++) {
                records.add(createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, (long) (10 + i), 1, 85.0, RecommendationFeedbackStatus.ACCEPTED, now));
            }
            for (int i = 0; i < 2; i++) {
                records.add(createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, (long) (20 + i), 2, 70.0, RecommendationFeedbackStatus.REJECTED, now));
            }
            records.add(createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 30L, 3, 60.0, RecommendationFeedbackStatus.IGNORED, now));

            RecommendationAnalyticsResponse response = service.calculateMetrics(records);

            assertThat(response.getFeedbackCoverageRate()).isEqualTo(60.0);
            assertThat(response.getAcceptanceRate()).isEqualTo(50.0);
            assertThat(response.getRejectionRate()).isEqualTo(33.3);
            assertThat(response.getIgnoredRate()).isEqualTo(16.7);
        }

        @Test
        @DisplayName("25 & 26. Percentage rounding to 1 decimal place and bounding to [0.0, 100.0]")
        void percentageRoundingAndBounds() {
            // 7 evaluated out of 12 total -> 58.33333... -> 58.3%
            double rate = RecommendationAnalyticsService.calculateRate(7, 12);
            assertThat(rate).isEqualTo(58.3);

            // Bounded to 100.0 max
            assertThat(RecommendationAnalyticsService.calculateRate(15, 10)).isEqualTo(100.0);

            // Bounded to 0.0 min
            assertThat(RecommendationAnalyticsService.calculateRate(0, 10)).isEqualTo(0.0);
        }
    }

    @Nested
    @DisplayName("Score & Rank Statistics")
    class ScoreAndRankStatsTests {

        @Test
        @DisplayName("12-14. Computes average, minimum, and maximum recommendation scores with rounding")
        void scoreStatistics() {
            LocalDateTime now = LocalDateTime.now();
            List<RecommendationHistory> records = List.of(
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 1L, 1, 95.55, RecommendationFeedbackStatus.NONE, now),
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 2L, 2, 60.25, RecommendationFeedbackStatus.NONE, now),
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 3L, 3, 80.00, RecommendationFeedbackStatus.NONE, now)
            );
            // Average = (95.55 + 60.25 + 80.00) / 3 = 235.80 / 3 = 78.6
            RecommendationAnalyticsResponse response = service.calculateMetrics(records);

            assertThat(response.getAverageScore()).isEqualTo(78.6);
            assertThat(response.getMinimumScore()).isEqualTo(60.3);
            assertThat(response.getMaximumScore()).isEqualTo(95.6);
        }

        @Test
        @DisplayName("15-17. Computes average, minimum, and maximum recommendation ranks")
        void rankStatistics() {
            LocalDateTime now = LocalDateTime.now();
            List<RecommendationHistory> records = List.of(
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 1L, 1, 90.0, RecommendationFeedbackStatus.NONE, now),
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 2L, 2, 80.0, RecommendationFeedbackStatus.NONE, now),
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 3L, 6, 70.0, RecommendationFeedbackStatus.NONE, now)
            );
            // Average rank = (1 + 2 + 6) / 3 = 3.0
            RecommendationAnalyticsResponse response = service.calculateMetrics(records);

            assertThat(response.getAverageRank()).isEqualTo(3.0);
            assertThat(response.getMinimumRank()).isEqualTo(1);
            assertThat(response.getMaximumRank()).isEqualTo(6);
        }

        @Test
        @DisplayName("Computes average rank of accepted and rejected recommendations separately")
        void feedbackRankStatistics() {
            LocalDateTime now = LocalDateTime.now();
            List<RecommendationHistory> records = List.of(
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 1L, 1, 95.0, RecommendationFeedbackStatus.ACCEPTED, now),
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 2L, 2, 85.0, RecommendationFeedbackStatus.ACCEPTED, now),
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 3L, 4, 75.0, RecommendationFeedbackStatus.REJECTED, now),
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 4L, 6, 65.0, RecommendationFeedbackStatus.REJECTED, now)
            );
            // Accepted ranks: 1, 2 -> avg = 1.5
            // Rejected ranks: 4, 6 -> avg = 5.0
            RecommendationAnalyticsResponse response = service.calculateMetrics(records);

            assertThat(response.getAverageRankAccepted()).isEqualTo(1.5);
            assertThat(response.getAverageRankRejected()).isEqualTo(5.0);
        }
    }

    @Nested
    @DisplayName("Strategy Grouping & Ordering")
    class StrategyGroupingTests {

        @Test
        @DisplayName("18 & 19. Strategy grouping computes metrics per strategy and orders results alphabetically")
        void strategyGroupingAndOrdering() {
            LocalDateTime now = LocalDateTime.now();
            List<RecommendationHistory> records = List.of(
                    // EMPLOYEE_TASK_MATCH
                    createRecord("EMPLOYEE_TASK_MATCH", RecommendationTargetType.TASK, 100L, RecommendationSubjectType.EMPLOYEE, 1L, 1, 90.0, RecommendationFeedbackStatus.ACCEPTED, now),
                    createRecord("EMPLOYEE_TASK_MATCH", RecommendationTargetType.TASK, 100L, RecommendationSubjectType.EMPLOYEE, 2L, 2, 80.0, RecommendationFeedbackStatus.NONE, now),
                    // CANDIDATE_JOB_MATCH
                    createRecord("CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, 200L, RecommendationSubjectType.CANDIDATE, 3L, 1, 95.0, RecommendationFeedbackStatus.ACCEPTED, now),
                    createRecord("CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, 200L, RecommendationSubjectType.CANDIDATE, 4L, 2, 85.0, RecommendationFeedbackStatus.REJECTED, now)
            );

            RecommendationAnalyticsResponse response = service.calculateMetrics(records);
            List<RecommendationStrategyAnalytics> byStrategy = response.getByStrategy();

            assertThat(byStrategy).hasSize(2);
            // Alphabetical order: CANDIDATE_JOB_MATCH then EMPLOYEE_TASK_MATCH
            assertThat(byStrategy.get(0).getStrategyName()).isEqualTo("CANDIDATE_JOB_MATCH");
            assertThat(byStrategy.get(0).getTotalRecommendations()).isEqualTo(2L);
            assertThat(byStrategy.get(0).getAcceptanceRate()).isEqualTo(50.0);
            assertThat(byStrategy.get(0).getAverageScore()).isEqualTo(90.0);

            assertThat(byStrategy.get(1).getStrategyName()).isEqualTo("EMPLOYEE_TASK_MATCH");
            assertThat(byStrategy.get(1).getTotalRecommendations()).isEqualTo(2L);
            assertThat(byStrategy.get(1).getAcceptanceRate()).isEqualTo(100.0);
            assertThat(byStrategy.get(1).getAverageScore()).isEqualTo(85.0);
        }
    }

    @Nested
    @DisplayName("Score-Band & Rank-Band Analysis")
    class BandAnalysisTests {

        @Test
        @DisplayName("Score band distribution accurately groups recommendations and computes acceptance rates")
        void scoreBandAnalysis() {
            LocalDateTime now = LocalDateTime.now();
            List<RecommendationHistory> records = List.of(
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 1L, 1, 95.0, RecommendationFeedbackStatus.ACCEPTED, now), // 90-100
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 2L, 2, 85.0, RecommendationFeedbackStatus.REJECTED, now), // 75-89.9
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 3L, 3, 65.0, RecommendationFeedbackStatus.ACCEPTED, now), // 50-74.9
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 4L, 4, 40.0, RecommendationFeedbackStatus.IGNORED, now),  // 25-49.9
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 5L, 5, 10.0, RecommendationFeedbackStatus.NONE, now)      // 0-24.9
            );

            RecommendationAnalyticsResponse response = service.calculateMetrics(records);
            List<RecommendationScoreBandAnalytics> scoreBands = response.getByScoreBand();

            assertThat(scoreBands).hasSize(5);

            // 0-24.9
            assertThat(scoreBands.get(0).getBand()).isEqualTo("0-24.9");
            assertThat(scoreBands.get(0).getTotalRecommendations()).isEqualTo(1L);
            assertThat(scoreBands.get(0).getEvaluatedRecommendations()).isEqualTo(0L);

            // 90-100
            assertThat(scoreBands.get(4).getBand()).isEqualTo("90-100");
            assertThat(scoreBands.get(4).getTotalRecommendations()).isEqualTo(1L);
            assertThat(scoreBands.get(4).getAcceptedCount()).isEqualTo(1L);
            assertThat(scoreBands.get(4).getAcceptanceRate()).isEqualTo(100.0);
        }

        @Test
        @DisplayName("Rank band distribution accurately groups recommendations across rank tiers")
        void rankBandAnalysis() {
            LocalDateTime now = LocalDateTime.now();
            List<RecommendationHistory> records = List.of(
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 1L, 1, 95.0, RecommendationFeedbackStatus.ACCEPTED, now), // Rank 1
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 2L, 2, 85.0, RecommendationFeedbackStatus.ACCEPTED, now), // Rank 2-3
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 3L, 5, 75.0, RecommendationFeedbackStatus.REJECTED, now), // Rank 4-5
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 4L, 8, 65.0, RecommendationFeedbackStatus.NONE, now),     // Rank 6-10
                    createRecord("S1", RecommendationTargetType.JOB, 1L, RecommendationSubjectType.CANDIDATE, 5L, 12, 50.0, RecommendationFeedbackStatus.NONE, now)     // Rank > 10
            );

            RecommendationAnalyticsResponse response = service.calculateMetrics(records);
            List<RecommendationRankBandAnalytics> rankBands = response.getByRankBand();

            assertThat(rankBands).hasSize(5);
            assertThat(rankBands.get(0).getBand()).isEqualTo("Rank 1");
            assertThat(rankBands.get(0).getAcceptedCount()).isEqualTo(1L);

            assertThat(rankBands.get(1).getBand()).isEqualTo("Rank 2-3");
            assertThat(rankBands.get(1).getAcceptedCount()).isEqualTo(1L);

            assertThat(rankBands.get(2).getBand()).isEqualTo("Rank 4-5");
            assertThat(rankBands.get(2).getRejectedCount()).isEqualTo(1L);

            assertThat(rankBands.get(3).getBand()).isEqualTo("Rank 6-10");
            assertThat(rankBands.get(3).getTotalRecommendations()).isEqualTo(1L);

            assertThat(rankBands.get(4).getBand()).isEqualTo("Rank > 10");
            assertThat(rankBands.get(4).getTotalRecommendations()).isEqualTo(1L);
        }
    }

    @Nested
    @DisplayName("Filter Matching & Validation")
    class FilterTests {

        @Test
        @DisplayName("20-23. In-memory filter matches strategy, target, subject, feedbackStatus, and date bounds")
        void filterMatching() {
            LocalDateTime t1 = LocalDateTime.of(2026, 10, 1, 10, 0);
            LocalDateTime t2 = LocalDateTime.of(2026, 10, 2, 10, 0);

            RecommendationHistory r1 = createRecord("S1", RecommendationTargetType.JOB, 10L, RecommendationSubjectType.CANDIDATE, 20L, 1, 90.0, RecommendationFeedbackStatus.ACCEPTED, t1);
            RecommendationHistory r2 = createRecord("S2", RecommendationTargetType.TASK, 30L, RecommendationSubjectType.EMPLOYEE, 40L, 2, 80.0, RecommendationFeedbackStatus.NONE, t2);

            RecommendationAnalyticsFilter filterStrategy = new RecommendationAnalyticsFilter();
            filterStrategy.setStrategy("s1");
            assertThat(filterStrategy.matches(r1)).isTrue();
            assertThat(filterStrategy.matches(r2)).isFalse();

            RecommendationAnalyticsFilter filterTarget = new RecommendationAnalyticsFilter();
            filterTarget.setTargetType(RecommendationTargetType.JOB);
            filterTarget.setTargetId(10L);
            assertThat(filterTarget.matches(r1)).isTrue();
            assertThat(filterTarget.matches(r2)).isFalse();

            RecommendationAnalyticsFilter filterSubject = new RecommendationAnalyticsFilter();
            filterSubject.setSubjectType(RecommendationSubjectType.EMPLOYEE);
            filterSubject.setSubjectId(40L);
            assertThat(filterSubject.matches(r1)).isFalse();
            assertThat(filterSubject.matches(r2)).isTrue();

            RecommendationAnalyticsFilter filterStatus = new RecommendationAnalyticsFilter();
            filterStatus.setFeedbackStatus(RecommendationFeedbackStatus.ACCEPTED);
            assertThat(filterStatus.matches(r1)).isTrue();
            assertThat(filterStatus.matches(r2)).isFalse();

            // Date filtering (inclusive from, exclusive to)
            RecommendationAnalyticsFilter filterDate = new RecommendationAnalyticsFilter();
            filterDate.setGeneratedFrom(t1);
            filterDate.setGeneratedTo(t2); // t2 is exclusive!
            assertThat(filterDate.matches(r1)).isTrue();
            assertThat(filterDate.matches(r2)).isFalse();
        }

        @Test
        @DisplayName("Filter validation throws IllegalArgumentException when generatedFrom is after generatedTo")
        void invalidDateFilterThrowsException() {
            LocalDateTime from = LocalDateTime.of(2026, 10, 5, 12, 0);
            LocalDateTime to = LocalDateTime.of(2026, 10, 1, 12, 0);

            RecommendationAnalyticsFilter filter = new RecommendationAnalyticsFilter();
            filter.setGeneratedFrom(from);
            filter.setGeneratedTo(to);

            assertThatThrownBy(filter::validate)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("generatedFrom must not be after generatedTo");
        }

        @Test
        @DisplayName("Filter validation throws IllegalArgumentException when IDs are non-positive")
        void invalidIdFilterThrowsException() {
            RecommendationAnalyticsFilter filter = new RecommendationAnalyticsFilter();
            filter.setTargetId(-1L);
            assertThatThrownBy(filter::validate)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Target ID must be positive");

            RecommendationAnalyticsFilter filterSub = new RecommendationAnalyticsFilter();
            filterSub.setSubjectId(0L);
            assertThatThrownBy(filterSub::validate)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Subject ID must be positive");
        }
    }

    @Nested
    @DisplayName("Service Delegation & Determinism")
    class ServiceDelegationTests {

        @Test
        @DisplayName("24. getAnalytics delegates to repository specification when entityManager is null")
        void getAnalyticsDelegatesToRepository() {
            when(repository.findAll(any(Specification.class))).thenReturn(Collections.emptyList());

            RecommendationAnalyticsFilter filter = new RecommendationAnalyticsFilter();
            filter.setStrategy("CANDIDATE_JOB_MATCH");

            RecommendationAnalyticsResponse response = service.getAnalytics(filter);
            assertThat(response).isNotNull();
            assertThat(response.getTotalRecommendations()).isEqualTo(0L);

            verify(repository).findAll(any(Specification.class));
        }

        @Test
        @DisplayName("getStrategyAnalytics returns the exact byStrategy list from overall analytics")
        void getStrategyAnalyticsMatchesOverall() {
            when(repository.findAll(any(Specification.class))).thenReturn(Collections.emptyList());

            List<RecommendationStrategyAnalytics> strategies = service.getStrategyAnalytics(new RecommendationAnalyticsFilter());
            assertThat(strategies).isNotNull().isEmpty();
        }
    }
}
