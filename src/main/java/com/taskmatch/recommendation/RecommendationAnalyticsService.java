package com.taskmatch.recommendation;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Service providing recommendation evaluation metrics, feedback analytics,
 * score/rank statistics, and strategy performance breakdowns.
 */
@Service
@Transactional(readOnly = true)
public class RecommendationAnalyticsService {

    private final RecommendationHistoryRepository repository;

    @PersistenceContext
    private final EntityManager entityManager;

    public RecommendationAnalyticsService(RecommendationHistoryRepository repository) {
        this(repository, null);
    }

    @Autowired
    public RecommendationAnalyticsService(RecommendationHistoryRepository repository,
                                         @Autowired(required = false) EntityManager entityManager) {
        this.repository = repository;
        this.entityManager = entityManager;
    }

    /**
     * Calculates centralized bounded percentage rates rounded to one decimal place.
     * Handled safely against zero denominators and overflow.
     *
     * @param numerator   count of targeted occurrences
     * @param denominator total baseline count
     * @return rate in [0.0, 100.0] rounded to 1 decimal place
     */
    public static double calculateRate(long numerator, long denominator) {
        if (denominator <= 0 || numerator <= 0) {
            return 0.0;
        }
        double raw = ((double) numerator / (double) denominator) * 100.0;
        return roundToOneDecimalPlace(Math.min(100.0, Math.max(0.0, raw)));
    }

    /**
     * Rounds double value to one decimal place. Returns null if input is null or NaN.
     */
    public static Double roundToOneDecimalPlace(Double value) {
        if (value == null || Double.isNaN(value) || Double.isInfinite(value)) {
            return null;
        }
        return Math.round(value * 10.0) / 10.0;
    }

    /**
     * Retrieves overall recommendation analytics matching the optional filter criteria.
     */
    public RecommendationAnalyticsResponse getAnalytics(RecommendationAnalyticsFilter filter) {
        if (filter != null) {
            filter.validate();
        }

        if (entityManager != null) {
            return getAnalyticsViaDatabase(filter);
        }

        // Fallback for standalone unit test environments where EntityManager is not wired
        Specification<RecommendationHistory> spec = filter != null ? filter.toSpecification() : null;
        List<RecommendationHistory> records = repository.findAll(spec);
        return calculateMetrics(records);
    }

    /**
     * Retrieves strategy-level summaries matching the optional filter criteria.
     */
    public List<RecommendationStrategyAnalytics> getStrategyAnalytics(RecommendationAnalyticsFilter filter) {
        return getAnalytics(filter).getByStrategy();
    }

    /**
     * Computes analytics directly from an in-memory list of records.
     * Provides deterministic evaluation across empty, single, and multi-record datasets.
     */
    public RecommendationAnalyticsResponse calculateMetrics(List<RecommendationHistory> records) {
        RecommendationAnalyticsResponse response = new RecommendationAnalyticsResponse();
        response.setByScoreBand(createDefaultScoreBands());
        response.setByRankBand(createDefaultRankBands());

        if (records == null || records.isEmpty()) {
            return response;
        }

        long total = records.size();
        response.setTotalRecommendations(total);

        Map<RecommendationFeedbackStatus, Long> feedbackCounts = new EnumMap<>(RecommendationFeedbackStatus.class);
        for (RecommendationFeedbackStatus status : RecommendationFeedbackStatus.values()) {
            feedbackCounts.put(status, 0L);
        }

        double sumScore = 0.0;
        double minScore = Double.MAX_VALUE;
        double maxScore = -Double.MAX_VALUE;

        long sumRank = 0L;
        int minRank = Integer.MAX_VALUE;
        int maxRank = Integer.MIN_VALUE;

        long sumRankAccepted = 0L;
        long sumRankRejected = 0L;

        Map<String, List<RecommendationHistory>> byStrategyMap = new HashMap<>();

        // Band counting maps: BandName -> (Status -> Count)
        Map<String, Map<RecommendationFeedbackStatus, Long>> scoreBandCounts = new LinkedHashMap<>();
        for (String band : List.of("0-24.9", "25-49.9", "50-74.9", "75-89.9", "90-100")) {
            scoreBandCounts.put(band, new EnumMap<>(RecommendationFeedbackStatus.class));
        }

        Map<String, Map<RecommendationFeedbackStatus, Long>> rankBandCounts = new LinkedHashMap<>();
        for (String band : List.of("Rank 1", "Rank 2-3", "Rank 4-5", "Rank 6-10", "Rank > 10")) {
            rankBandCounts.put(band, new EnumMap<>(RecommendationFeedbackStatus.class));
        }

        for (RecommendationHistory record : records) {
            RecommendationFeedbackStatus status = record.getFeedbackStatus() != null
                    ? record.getFeedbackStatus() : RecommendationFeedbackStatus.NONE;
            feedbackCounts.put(status, feedbackCounts.get(status) + 1L);

            double score = record.getScore() != null ? record.getScore() : 0.0;
            sumScore += score;
            minScore = Math.min(minScore, score);
            maxScore = Math.max(maxScore, score);

            int rank = record.getRank() != null ? record.getRank() : 1;
            sumRank += rank;
            minRank = Math.min(minRank, rank);
            maxRank = Math.max(maxRank, rank);

            if (status == RecommendationFeedbackStatus.ACCEPTED) {
                sumRankAccepted += rank;
            } else if (status == RecommendationFeedbackStatus.REJECTED) {
                sumRankRejected += rank;
            }

            // Strategy grouping
            String strat = record.getStrategyName() != null ? record.getStrategyName() : "UNKNOWN";
            byStrategyMap.computeIfAbsent(strat, k -> new ArrayList<>()).add(record);

            // Score band classification
            String sBand = getScoreBand(score);
            Map<RecommendationFeedbackStatus, Long> sMap = scoreBandCounts.get(sBand);
            sMap.put(status, sMap.getOrDefault(status, 0L) + 1L);

            // Rank band classification
            String rBand = getRankBand(rank);
            Map<RecommendationFeedbackStatus, Long> rMap = rankBandCounts.get(rBand);
            rMap.put(status, rMap.getOrDefault(status, 0L) + 1L);
        }

        response.setFeedbackCounts(feedbackCounts);

        long accepted = feedbackCounts.get(RecommendationFeedbackStatus.ACCEPTED);
        long rejected = feedbackCounts.get(RecommendationFeedbackStatus.REJECTED);
        long ignored = feedbackCounts.get(RecommendationFeedbackStatus.IGNORED);
        long evaluated = accepted + rejected + ignored;

        response.setFeedbackCoverageRate(calculateRate(evaluated, total));
        response.setAcceptanceRate(calculateRate(accepted, evaluated));
        response.setRejectionRate(calculateRate(rejected, evaluated));
        response.setIgnoredRate(calculateRate(ignored, evaluated));

        response.setAverageScore(roundToOneDecimalPlace(sumScore / total));
        response.setMinimumScore(roundToOneDecimalPlace(minScore));
        response.setMaximumScore(roundToOneDecimalPlace(maxScore));

        response.setAverageRank(roundToOneDecimalPlace((double) sumRank / total));
        response.setMinimumRank(minRank);
        response.setMaximumRank(maxRank);

        if (accepted > 0) {
            response.setAverageRankAccepted(roundToOneDecimalPlace((double) sumRankAccepted / accepted));
        }
        if (rejected > 0) {
            response.setAverageRankRejected(roundToOneDecimalPlace((double) sumRankRejected / rejected));
        }

        // Build strategy analytics
        List<RecommendationStrategyAnalytics> strategyList = new ArrayList<>();
        List<String> sortedStrategies = new ArrayList<>(byStrategyMap.keySet());
        Collections.sort(sortedStrategies);

        for (String stratName : sortedStrategies) {
            List<RecommendationHistory> sRecords = byStrategyMap.get(stratName);
            strategyList.add(calculateStrategyAnalytics(stratName, sRecords));
        }
        response.setByStrategy(strategyList);

        // Build score bands
        List<RecommendationScoreBandAnalytics> scoreBands = new ArrayList<>();
        for (Map.Entry<String, Map<RecommendationFeedbackStatus, Long>> entry : scoreBandCounts.entrySet()) {
            scoreBands.add(buildScoreBand(entry.getKey(), entry.getValue()));
        }
        response.setByScoreBand(scoreBands);

        // Build rank bands
        List<RecommendationRankBandAnalytics> rankBands = new ArrayList<>();
        for (Map.Entry<String, Map<RecommendationFeedbackStatus, Long>> entry : rankBandCounts.entrySet()) {
            rankBands.add(buildRankBand(entry.getKey(), entry.getValue()));
        }
        response.setByRankBand(rankBands);

        return response;
    }

    private RecommendationStrategyAnalytics calculateStrategyAnalytics(String strategyName, List<RecommendationHistory> records) {
        RecommendationStrategyAnalytics analytics = new RecommendationStrategyAnalytics(strategyName);
        if (records == null || records.isEmpty()) {
            return analytics;
        }

        long total = records.size();
        analytics.setTotalRecommendations(total);

        Map<RecommendationFeedbackStatus, Long> counts = new EnumMap<>(RecommendationFeedbackStatus.class);
        for (RecommendationFeedbackStatus status : RecommendationFeedbackStatus.values()) {
            counts.put(status, 0L);
        }

        double sumScore = 0.0;
        double minScore = Double.MAX_VALUE;
        double maxScore = -Double.MAX_VALUE;

        long sumRank = 0L;
        int minRank = Integer.MAX_VALUE;
        int maxRank = Integer.MIN_VALUE;

        for (RecommendationHistory record : records) {
            RecommendationFeedbackStatus status = record.getFeedbackStatus() != null
                    ? record.getFeedbackStatus() : RecommendationFeedbackStatus.NONE;
            counts.put(status, counts.get(status) + 1L);

            double score = record.getScore() != null ? record.getScore() : 0.0;
            sumScore += score;
            minScore = Math.min(minScore, score);
            maxScore = Math.max(maxScore, score);

            int rank = record.getRank() != null ? record.getRank() : 1;
            sumRank += rank;
            minRank = Math.min(minRank, rank);
            maxRank = Math.max(maxRank, rank);
        }

        analytics.setFeedbackCounts(counts);

        long accepted = counts.get(RecommendationFeedbackStatus.ACCEPTED);
        long rejected = counts.get(RecommendationFeedbackStatus.REJECTED);
        long ignored = counts.get(RecommendationFeedbackStatus.IGNORED);
        long evaluated = accepted + rejected + ignored;

        analytics.setFeedbackCoverageRate(calculateRate(evaluated, total));
        analytics.setAcceptanceRate(calculateRate(accepted, evaluated));
        analytics.setRejectionRate(calculateRate(rejected, evaluated));
        analytics.setIgnoredRate(calculateRate(ignored, evaluated));

        analytics.setAverageScore(roundToOneDecimalPlace(sumScore / total));
        analytics.setMinimumScore(roundToOneDecimalPlace(minScore));
        analytics.setMaximumScore(roundToOneDecimalPlace(maxScore));

        analytics.setAverageRank(roundToOneDecimalPlace((double) sumRank / total));
        analytics.setMinimumRank(minRank);
        analytics.setMaximumRank(maxRank);

        return analytics;
    }

    private String getScoreBand(double score) {
        if (score < 25.0) {
            return "0-24.9";
        } else if (score < 50.0) {
            return "25-49.9";
        } else if (score < 75.0) {
            return "50-74.9";
        } else if (score < 90.0) {
            return "75-89.9";
        } else {
            return "90-100";
        }
    }

    private String getRankBand(int rank) {
        if (rank == 1) {
            return "Rank 1";
        } else if (rank <= 3) {
            return "Rank 2-3";
        } else if (rank <= 5) {
            return "Rank 4-5";
        } else if (rank <= 10) {
            return "Rank 6-10";
        } else {
            return "Rank > 10";
        }
    }

    private RecommendationScoreBandAnalytics buildScoreBand(String band, Map<RecommendationFeedbackStatus, Long> counts) {
        long none = counts.getOrDefault(RecommendationFeedbackStatus.NONE, 0L);
        long accepted = counts.getOrDefault(RecommendationFeedbackStatus.ACCEPTED, 0L);
        long rejected = counts.getOrDefault(RecommendationFeedbackStatus.REJECTED, 0L);
        long ignored = counts.getOrDefault(RecommendationFeedbackStatus.IGNORED, 0L);

        long total = none + accepted + rejected + ignored;
        long evaluated = accepted + rejected + ignored;
        double rate = calculateRate(accepted, evaluated);

        return new RecommendationScoreBandAnalytics(band, total, evaluated, accepted, rejected, ignored, rate);
    }

    private RecommendationRankBandAnalytics buildRankBand(String band, Map<RecommendationFeedbackStatus, Long> counts) {
        long none = counts.getOrDefault(RecommendationFeedbackStatus.NONE, 0L);
        long accepted = counts.getOrDefault(RecommendationFeedbackStatus.ACCEPTED, 0L);
        long rejected = counts.getOrDefault(RecommendationFeedbackStatus.REJECTED, 0L);
        long ignored = counts.getOrDefault(RecommendationFeedbackStatus.IGNORED, 0L);

        long total = none + accepted + rejected + ignored;
        long evaluated = accepted + rejected + ignored;
        double rate = calculateRate(accepted, evaluated);

        return new RecommendationRankBandAnalytics(band, total, evaluated, accepted, rejected, ignored, rate);
    }

    private List<RecommendationScoreBandAnalytics> createDefaultScoreBands() {
        return List.of(
                new RecommendationScoreBandAnalytics("0-24.9", 0, 0, 0, 0, 0, 0.0),
                new RecommendationScoreBandAnalytics("25-49.9", 0, 0, 0, 0, 0, 0.0),
                new RecommendationScoreBandAnalytics("50-74.9", 0, 0, 0, 0, 0, 0.0),
                new RecommendationScoreBandAnalytics("75-89.9", 0, 0, 0, 0, 0, 0.0),
                new RecommendationScoreBandAnalytics("90-100", 0, 0, 0, 0, 0, 0.0)
        );
    }

    private List<RecommendationRankBandAnalytics> createDefaultRankBands() {
        return List.of(
                new RecommendationRankBandAnalytics("Rank 1", 0, 0, 0, 0, 0, 0.0),
                new RecommendationRankBandAnalytics("Rank 2-3", 0, 0, 0, 0, 0, 0.0),
                new RecommendationRankBandAnalytics("Rank 4-5", 0, 0, 0, 0, 0, 0.0),
                new RecommendationRankBandAnalytics("Rank 6-10", 0, 0, 0, 0, 0, 0.0),
                new RecommendationRankBandAnalytics("Rank > 10", 0, 0, 0, 0, 0, 0.0)
        );
    }

    /**
     * Executes optimized database-level aggregation queries via JPA Criteria API.
     */
    private RecommendationAnalyticsResponse getAnalyticsViaDatabase(RecommendationAnalyticsFilter filter) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();

        // Query 1: Overall aggregates
        CriteriaQuery<Object[]> cqOverall = cb.createQuery(Object[].class);
        Root<RecommendationHistory> rootOverall = cqOverall.from(RecommendationHistory.class);

        cqOverall.select(cb.array(
                cb.count(rootOverall),
                cb.avg(rootOverall.get("score")),
                cb.min(rootOverall.get("score")),
                cb.max(rootOverall.get("score")),
                cb.avg(rootOverall.get("rank")),
                cb.min(rootOverall.get("rank")),
                cb.max(rootOverall.get("rank"))
        ));

        Predicate[] predsOverall = buildPredicates(cb, rootOverall, filter);
        if (predsOverall.length > 0) {
            cqOverall.where(predsOverall);
        }

        Object[] overall = entityManager.createQuery(cqOverall).getSingleResult();
        long totalCount = overall[0] != null ? ((Number) overall[0]).longValue() : 0L;

        RecommendationAnalyticsResponse response = new RecommendationAnalyticsResponse();
        response.setTotalRecommendations(totalCount);
        response.setByScoreBand(createDefaultScoreBands());
        response.setByRankBand(createDefaultRankBands());

        if (totalCount == 0L) {
            return response;
        }

        response.setAverageScore(roundToOneDecimalPlace(overall[1] != null ? ((Number) overall[1]).doubleValue() : null));
        response.setMinimumScore(roundToOneDecimalPlace(overall[2] != null ? ((Number) overall[2]).doubleValue() : null));
        response.setMaximumScore(roundToOneDecimalPlace(overall[3] != null ? ((Number) overall[3]).doubleValue() : null));
        response.setAverageRank(roundToOneDecimalPlace(overall[4] != null ? ((Number) overall[4]).doubleValue() : null));
        response.setMinimumRank(overall[5] != null ? ((Number) overall[5]).intValue() : null);
        response.setMaximumRank(overall[6] != null ? ((Number) overall[6]).intValue() : null);

        // Query 2: Feedback counts and rank aggregates
        CriteriaQuery<Object[]> cqFeedback = cb.createQuery(Object[].class);
        Root<RecommendationHistory> rootFeedback = cqFeedback.from(RecommendationHistory.class);

        cqFeedback.select(cb.array(
                rootFeedback.get("feedbackStatus"),
                cb.count(rootFeedback),
                cb.avg(rootFeedback.get("rank"))
        ));
        Predicate[] predsFeedback = buildPredicates(cb, rootFeedback, filter);
        if (predsFeedback.length > 0) {
            cqFeedback.where(predsFeedback);
        }
        cqFeedback.groupBy(rootFeedback.get("feedbackStatus"));

        List<Object[]> feedbackRows = entityManager.createQuery(cqFeedback).getResultList();
        Map<RecommendationFeedbackStatus, Long> feedbackCounts = new EnumMap<>(RecommendationFeedbackStatus.class);
        for (RecommendationFeedbackStatus status : RecommendationFeedbackStatus.values()) {
            feedbackCounts.put(status, 0L);
        }

        Double avgRankAccepted = null;
        Double avgRankRejected = null;

        for (Object[] row : feedbackRows) {
            RecommendationFeedbackStatus status = (RecommendationFeedbackStatus) row[0];
            long count = row[1] != null ? ((Number) row[1]).longValue() : 0L;
            feedbackCounts.put(status, count);

            if (status == RecommendationFeedbackStatus.ACCEPTED && row[2] != null) {
                avgRankAccepted = roundToOneDecimalPlace(((Number) row[2]).doubleValue());
            } else if (status == RecommendationFeedbackStatus.REJECTED && row[2] != null) {
                avgRankRejected = roundToOneDecimalPlace(((Number) row[2]).doubleValue());
            }
        }

        response.setFeedbackCounts(feedbackCounts);
        response.setAverageRankAccepted(avgRankAccepted);
        response.setAverageRankRejected(avgRankRejected);

        long accepted = feedbackCounts.get(RecommendationFeedbackStatus.ACCEPTED);
        long rejected = feedbackCounts.get(RecommendationFeedbackStatus.REJECTED);
        long ignored = feedbackCounts.get(RecommendationFeedbackStatus.IGNORED);
        long evaluated = accepted + rejected + ignored;

        response.setFeedbackCoverageRate(calculateRate(evaluated, totalCount));
        response.setAcceptanceRate(calculateRate(accepted, evaluated));
        response.setRejectionRate(calculateRate(rejected, evaluated));
        response.setIgnoredRate(calculateRate(ignored, evaluated));

        // Query 3: Strategy stats & feedback breakdown
        CriteriaQuery<Object[]> cqStrat = cb.createQuery(Object[].class);
        Root<RecommendationHistory> rootStrat = cqStrat.from(RecommendationHistory.class);

        cqStrat.select(cb.array(
                rootStrat.get("strategyName"),
                cb.count(rootStrat),
                cb.avg(rootStrat.get("score")),
                cb.min(rootStrat.get("score")),
                cb.max(rootStrat.get("score")),
                cb.avg(rootStrat.get("rank")),
                cb.min(rootStrat.get("rank")),
                cb.max(rootStrat.get("rank"))
        ));
        Predicate[] predsStrat = buildPredicates(cb, rootStrat, filter);
        if (predsStrat.length > 0) {
            cqStrat.where(predsStrat);
        }
        cqStrat.groupBy(rootStrat.get("strategyName"));
        cqStrat.orderBy(cb.asc(rootStrat.get("strategyName")));

        List<Object[]> stratRows = entityManager.createQuery(cqStrat).getResultList();

        CriteriaQuery<Object[]> cqStratFeedback = cb.createQuery(Object[].class);
        Root<RecommendationHistory> rootStratFb = cqStratFeedback.from(RecommendationHistory.class);

        cqStratFeedback.select(cb.array(
                rootStratFb.get("strategyName"),
                rootStratFb.get("feedbackStatus"),
                cb.count(rootStratFb)
        ));
        Predicate[] predsStratFb = buildPredicates(cb, rootStratFb, filter);
        if (predsStratFb.length > 0) {
            cqStratFeedback.where(predsStratFb);
        }
        cqStratFeedback.groupBy(rootStratFb.get("strategyName"), rootStratFb.get("feedbackStatus"));

        List<Object[]> stratFbRows = entityManager.createQuery(cqStratFeedback).getResultList();
        Map<String, Map<RecommendationFeedbackStatus, Long>> stratFbCounts = new HashMap<>();

        for (Object[] row : stratFbRows) {
            String sName = (String) row[0];
            RecommendationFeedbackStatus status = (RecommendationFeedbackStatus) row[1];
            long count = row[2] != null ? ((Number) row[2]).longValue() : 0L;
            stratFbCounts.computeIfAbsent(sName, k -> new EnumMap<>(RecommendationFeedbackStatus.class))
                    .put(status, count);
        }

        List<RecommendationStrategyAnalytics> strategyList = new ArrayList<>();
        for (Object[] row : stratRows) {
            String sName = (String) row[0];
            long sTotal = row[1] != null ? ((Number) row[1]).longValue() : 0L;

            RecommendationStrategyAnalytics sa = new RecommendationStrategyAnalytics(sName);
            sa.setTotalRecommendations(sTotal);
            sa.setAverageScore(roundToOneDecimalPlace(row[2] != null ? ((Number) row[2]).doubleValue() : null));
            sa.setMinimumScore(roundToOneDecimalPlace(row[3] != null ? ((Number) row[3]).doubleValue() : null));
            sa.setMaximumScore(roundToOneDecimalPlace(row[4] != null ? ((Number) row[4]).doubleValue() : null));
            sa.setAverageRank(roundToOneDecimalPlace(row[5] != null ? ((Number) row[5]).doubleValue() : null));
            sa.setMinimumRank(row[6] != null ? ((Number) row[6]).intValue() : null);
            sa.setMaximumRank(row[7] != null ? ((Number) row[7]).intValue() : null);

            Map<RecommendationFeedbackStatus, Long> counts = new EnumMap<>(RecommendationFeedbackStatus.class);
            for (RecommendationFeedbackStatus status : RecommendationFeedbackStatus.values()) {
                counts.put(status, 0L);
            }
            Map<RecommendationFeedbackStatus, Long> found = stratFbCounts.get(sName);
            if (found != null) {
                counts.putAll(found);
            }
            sa.setFeedbackCounts(counts);

            long sAccepted = counts.get(RecommendationFeedbackStatus.ACCEPTED);
            long sRejected = counts.get(RecommendationFeedbackStatus.REJECTED);
            long sIgnored = counts.get(RecommendationFeedbackStatus.IGNORED);
            long sEvaluated = sAccepted + sRejected + sIgnored;

            sa.setFeedbackCoverageRate(calculateRate(sEvaluated, sTotal));
            sa.setAcceptanceRate(calculateRate(sAccepted, sEvaluated));
            sa.setRejectionRate(calculateRate(sRejected, sEvaluated));
            sa.setIgnoredRate(calculateRate(sIgnored, sEvaluated));

            strategyList.add(sa);
        }
        strategyList.sort(Comparator.comparing(RecommendationStrategyAnalytics::getStrategyName));
        response.setByStrategy(strategyList);

        // Query 4: Score Bands
        CriteriaQuery<Object[]> cqScoreBand = cb.createQuery(Object[].class);
        Root<RecommendationHistory> rootScore = cqScoreBand.from(RecommendationHistory.class);

        Expression<String> scoreBandExpr = cb.<String>selectCase()
                .when(cb.lt(rootScore.get("score"), 25.0), "0-24.9")
                .when(cb.lt(rootScore.get("score"), 50.0), "25-49.9")
                .when(cb.lt(rootScore.get("score"), 75.0), "50-74.9")
                .when(cb.lt(rootScore.get("score"), 90.0), "75-89.9")
                .otherwise("90-100");

        cqScoreBand.select(cb.array(
                scoreBandExpr,
                rootScore.get("feedbackStatus"),
                cb.count(rootScore)
        ));
        Predicate[] predsScore = buildPredicates(cb, rootScore, filter);
        if (predsScore.length > 0) {
            cqScoreBand.where(predsScore);
        }
        cqScoreBand.groupBy(scoreBandExpr, rootScore.get("feedbackStatus"));

        List<Object[]> scoreBandRows = entityManager.createQuery(cqScoreBand).getResultList();
        Map<String, Map<RecommendationFeedbackStatus, Long>> scoreBandMap = new LinkedHashMap<>();
        for (String band : List.of("0-24.9", "25-49.9", "50-74.9", "75-89.9", "90-100")) {
            scoreBandMap.put(band, new EnumMap<>(RecommendationFeedbackStatus.class));
        }

        for (Object[] row : scoreBandRows) {
            String band = (String) row[0];
            RecommendationFeedbackStatus status = (RecommendationFeedbackStatus) row[1];
            long count = row[2] != null ? ((Number) row[2]).longValue() : 0L;
            Map<RecommendationFeedbackStatus, Long> map = scoreBandMap.get(band);
            if (map != null) {
                map.put(status, count);
            }
        }

        List<RecommendationScoreBandAnalytics> scoreBands = new ArrayList<>();
        for (Map.Entry<String, Map<RecommendationFeedbackStatus, Long>> entry : scoreBandMap.entrySet()) {
            scoreBands.add(buildScoreBand(entry.getKey(), entry.getValue()));
        }
        response.setByScoreBand(scoreBands);

        // Query 5: Rank Bands
        CriteriaQuery<Object[]> cqRankBand = cb.createQuery(Object[].class);
        Root<RecommendationHistory> rootRank = cqRankBand.from(RecommendationHistory.class);

        Expression<String> rankBandExpr = cb.<String>selectCase()
                .when(cb.equal(rootRank.get("rank"), 1), "Rank 1")
                .when(cb.le(rootRank.get("rank"), 3), "Rank 2-3")
                .when(cb.le(rootRank.get("rank"), 5), "Rank 4-5")
                .when(cb.le(rootRank.get("rank"), 10), "Rank 6-10")
                .otherwise("Rank > 10");

        cqRankBand.select(cb.array(
                rankBandExpr,
                rootRank.get("feedbackStatus"),
                cb.count(rootRank)
        ));
        Predicate[] predsRank = buildPredicates(cb, rootRank, filter);
        if (predsRank.length > 0) {
            cqRankBand.where(predsRank);
        }
        cqRankBand.groupBy(rankBandExpr, rootRank.get("feedbackStatus"));

        List<Object[]> rankBandRows = entityManager.createQuery(cqRankBand).getResultList();
        Map<String, Map<RecommendationFeedbackStatus, Long>> rankBandMap = new LinkedHashMap<>();
        for (String band : List.of("Rank 1", "Rank 2-3", "Rank 4-5", "Rank 6-10", "Rank > 10")) {
            rankBandMap.put(band, new EnumMap<>(RecommendationFeedbackStatus.class));
        }

        for (Object[] row : rankBandRows) {
            String band = (String) row[0];
            RecommendationFeedbackStatus status = (RecommendationFeedbackStatus) row[1];
            long count = row[2] != null ? ((Number) row[2]).longValue() : 0L;
            Map<RecommendationFeedbackStatus, Long> map = rankBandMap.get(band);
            if (map != null) {
                map.put(status, count);
            }
        }

        List<RecommendationRankBandAnalytics> rankBands = new ArrayList<>();
        for (Map.Entry<String, Map<RecommendationFeedbackStatus, Long>> entry : rankBandMap.entrySet()) {
            rankBands.add(buildRankBand(entry.getKey(), entry.getValue()));
        }
        response.setByRankBand(rankBands);

        return response;
    }

    private Predicate[] buildPredicates(CriteriaBuilder cb, Root<RecommendationHistory> root, RecommendationAnalyticsFilter filter) {
        if (filter == null) {
            return new Predicate[0];
        }
        List<Predicate> predicates = new ArrayList<>();
        if (filter.getStrategy() != null && !filter.getStrategy().isBlank()) {
            predicates.add(cb.equal(cb.lower(root.get("strategyName")), filter.getStrategy().trim().toLowerCase()));
        }
        if (filter.getTargetType() != null) {
            predicates.add(cb.equal(root.get("targetType"), filter.getTargetType()));
        }
        if (filter.getTargetId() != null) {
            predicates.add(cb.equal(root.get("targetId"), filter.getTargetId()));
        }
        if (filter.getSubjectType() != null) {
            predicates.add(cb.equal(root.get("subjectType"), filter.getSubjectType()));
        }
        if (filter.getSubjectId() != null) {
            predicates.add(cb.equal(root.get("subjectId"), filter.getSubjectId()));
        }
        if (filter.getFeedbackStatus() != null) {
            predicates.add(cb.equal(root.get("feedbackStatus"), filter.getFeedbackStatus()));
        }
        if (filter.getGeneratedFrom() != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.get("generatedAt"), filter.getGeneratedFrom()));
        }
        if (filter.getGeneratedTo() != null) {
            predicates.add(cb.lessThan(root.get("generatedAt"), filter.getGeneratedTo()));
        }
        return predicates.toArray(new Predicate[0]);
    }
}
