package com.taskmatch.recommendation;

/**
 * Score-band analysis exposing recommendation volume and feedback outcome distributions per score range.
 */
public class RecommendationScoreBandAnalytics {

    private String band;
    private long totalRecommendations;
    private long evaluatedRecommendations;
    private long acceptedCount;
    private long rejectedCount;
    private long ignoredCount;
    private double acceptanceRate;

    public RecommendationScoreBandAnalytics() {
    }

    public RecommendationScoreBandAnalytics(String band) {
        this.band = band;
    }

    public RecommendationScoreBandAnalytics(String band,
                                            long totalRecommendations,
                                            long evaluatedRecommendations,
                                            long acceptedCount,
                                            long rejectedCount,
                                            long ignoredCount,
                                            double acceptanceRate) {
        this.band = band;
        this.totalRecommendations = totalRecommendations;
        this.evaluatedRecommendations = evaluatedRecommendations;
        this.acceptedCount = acceptedCount;
        this.rejectedCount = rejectedCount;
        this.ignoredCount = ignoredCount;
        this.acceptanceRate = acceptanceRate;
    }

    public String getBand() {
        return band;
    }

    public void setBand(String band) {
        this.band = band;
    }

    public long getTotalRecommendations() {
        return totalRecommendations;
    }

    public void setTotalRecommendations(long totalRecommendations) {
        this.totalRecommendations = totalRecommendations;
    }

    public long getEvaluatedRecommendations() {
        return evaluatedRecommendations;
    }

    public void setEvaluatedRecommendations(long evaluatedRecommendations) {
        this.evaluatedRecommendations = evaluatedRecommendations;
    }

    public long getAcceptedCount() {
        return acceptedCount;
    }

    public void setAcceptedCount(long acceptedCount) {
        this.acceptedCount = acceptedCount;
    }

    public long getRejectedCount() {
        return rejectedCount;
    }

    public void setRejectedCount(long rejectedCount) {
        this.rejectedCount = rejectedCount;
    }

    public long getIgnoredCount() {
        return ignoredCount;
    }

    public void setIgnoredCount(long ignoredCount) {
        this.ignoredCount = ignoredCount;
    }

    public double getAcceptanceRate() {
        return acceptanceRate;
    }

    public void setAcceptanceRate(double acceptanceRate) {
        this.acceptanceRate = acceptanceRate;
    }
}
