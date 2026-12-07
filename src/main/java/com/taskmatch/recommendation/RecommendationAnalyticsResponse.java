package com.taskmatch.recommendation;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Comprehensive recommendation evaluation and quality analytics response DTO.
 */
public class RecommendationAnalyticsResponse {

    private long totalRecommendations;
    private Map<RecommendationFeedbackStatus, Long> feedbackCounts = new EnumMap<>(RecommendationFeedbackStatus.class);
    private double feedbackCoverageRate;
    private double acceptanceRate;
    private double rejectionRate;
    private double ignoredRate;
    private Double averageScore;
    private Double minimumScore;
    private Double maximumScore;
    private Double averageRank;
    private Integer minimumRank;
    private Integer maximumRank;
    private Double averageRankAccepted;
    private Double averageRankRejected;
    private List<RecommendationStrategyAnalytics> byStrategy = new ArrayList<>();
    private List<RecommendationScoreBandAnalytics> byScoreBand = new ArrayList<>();
    private List<RecommendationRankBandAnalytics> byRankBand = new ArrayList<>();

    public RecommendationAnalyticsResponse() {
        initializeFeedbackCounts();
    }

    private void initializeFeedbackCounts() {
        for (RecommendationFeedbackStatus status : RecommendationFeedbackStatus.values()) {
            this.feedbackCounts.put(status, 0L);
        }
    }

    public long getTotalRecommendations() {
        return totalRecommendations;
    }

    public void setTotalRecommendations(long totalRecommendations) {
        this.totalRecommendations = totalRecommendations;
    }

    public Map<RecommendationFeedbackStatus, Long> getFeedbackCounts() {
        return feedbackCounts;
    }

    public void setFeedbackCounts(Map<RecommendationFeedbackStatus, Long> feedbackCounts) {
        if (feedbackCounts != null) {
            this.feedbackCounts = new EnumMap<>(feedbackCounts);
        }
    }

    public double getFeedbackCoverageRate() {
        return feedbackCoverageRate;
    }

    public void setFeedbackCoverageRate(double feedbackCoverageRate) {
        this.feedbackCoverageRate = feedbackCoverageRate;
    }

    public double getAcceptanceRate() {
        return acceptanceRate;
    }

    public void setAcceptanceRate(double acceptanceRate) {
        this.acceptanceRate = acceptanceRate;
    }

    public double getRejectionRate() {
        return rejectionRate;
    }

    public void setRejectionRate(double rejectionRate) {
        this.rejectionRate = rejectionRate;
    }

    public double getIgnoredRate() {
        return ignoredRate;
    }

    public void setIgnoredRate(double ignoredRate) {
        this.ignoredRate = ignoredRate;
    }

    public Double getAverageScore() {
        return averageScore;
    }

    public void setAverageScore(Double averageScore) {
        this.averageScore = averageScore;
    }

    public Double getMinimumScore() {
        return minimumScore;
    }

    public void setMinimumScore(Double minimumScore) {
        this.minimumScore = minimumScore;
    }

    public Double getMaximumScore() {
        return maximumScore;
    }

    public void setMaximumScore(Double maximumScore) {
        this.maximumScore = maximumScore;
    }

    public Double getAverageRank() {
        return averageRank;
    }

    public void setAverageRank(Double averageRank) {
        this.averageRank = averageRank;
    }

    public Integer getMinimumRank() {
        return minimumRank;
    }

    public void setMinimumRank(Integer minimumRank) {
        this.minimumRank = minimumRank;
    }

    public Integer getMaximumRank() {
        return maximumRank;
    }

    public void setMaximumRank(Integer maximumRank) {
        this.maximumRank = maximumRank;
    }

    public Double getAverageRankAccepted() {
        return averageRankAccepted;
    }

    public void setAverageRankAccepted(Double averageRankAccepted) {
        this.averageRankAccepted = averageRankAccepted;
    }

    public Double getAverageRankRejected() {
        return averageRankRejected;
    }

    public void setAverageRankRejected(Double averageRankRejected) {
        this.averageRankRejected = averageRankRejected;
    }

    public List<RecommendationStrategyAnalytics> getByStrategy() {
        return byStrategy;
    }

    public void setByStrategy(List<RecommendationStrategyAnalytics> byStrategy) {
        this.byStrategy = byStrategy != null ? byStrategy : new ArrayList<>();
    }

    public List<RecommendationScoreBandAnalytics> getByScoreBand() {
        return byScoreBand;
    }

    public void setByScoreBand(List<RecommendationScoreBandAnalytics> byScoreBand) {
        this.byScoreBand = byScoreBand != null ? byScoreBand : new ArrayList<>();
    }

    public List<RecommendationRankBandAnalytics> getByRankBand() {
        return byRankBand;
    }

    public void setByRankBand(List<RecommendationRankBandAnalytics> byRankBand) {
        this.byRankBand = byRankBand != null ? byRankBand : new ArrayList<>();
    }
}
