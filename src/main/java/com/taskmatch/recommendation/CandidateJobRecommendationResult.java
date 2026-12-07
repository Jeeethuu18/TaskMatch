package com.taskmatch.recommendation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Strongly typed response model returned to an authenticated candidate requesting recommended jobs.
 */
public class CandidateJobRecommendationResult {

    private Long candidateId;
    private int totalEvaluated;
    private int returnedCount;
    private String strategy;
    private List<CandidateJobRecommendationItem> recommendations = new ArrayList<>();

    public CandidateJobRecommendationResult() {
        this.strategy = "CANDIDATE_JOB_MATCH";
    }

    public CandidateJobRecommendationResult(
            Long candidateId,
            int totalEvaluated,
            int returnedCount,
            String strategy,
            List<CandidateJobRecommendationItem> recommendations) {
        this.candidateId = candidateId;
        this.totalEvaluated = totalEvaluated;
        this.returnedCount = returnedCount;
        this.strategy = strategy != null ? strategy : "CANDIDATE_JOB_MATCH";
        this.recommendations = recommendations != null ? new ArrayList<>(recommendations) : new ArrayList<>();
    }

    public Long getCandidateId() {
        return candidateId;
    }

    public void setCandidateId(Long candidateId) {
        this.candidateId = candidateId;
    }

    public int getTotalEvaluated() {
        return totalEvaluated;
    }

    public void setTotalEvaluated(int totalEvaluated) {
        this.totalEvaluated = totalEvaluated;
    }

    public int getReturnedCount() {
        return returnedCount;
    }

    public void setReturnedCount(int returnedCount) {
        this.returnedCount = returnedCount;
    }

    public String getStrategy() {
        return strategy;
    }

    public void setStrategy(String strategy) {
        this.strategy = strategy;
    }

    public List<CandidateJobRecommendationItem> getRecommendations() {
        return recommendations != null ? Collections.unmodifiableList(recommendations) : Collections.emptyList();
    }

    public void setRecommendations(List<CandidateJobRecommendationItem> recommendations) {
        this.recommendations = recommendations != null ? new ArrayList<>(recommendations) : new ArrayList<>();
        this.returnedCount = this.recommendations.size();
    }

    @Override
    public String toString() {
        return "CandidateJobRecommendationResult{" +
                "candidateId=" + candidateId +
                ", totalEvaluated=" + totalEvaluated +
                ", returnedCount=" + returnedCount +
                ", strategy='" + strategy + '\'' +
                ", recommendationsCount=" + (recommendations != null ? recommendations.size() : 0) +
                '}';
    }
}
