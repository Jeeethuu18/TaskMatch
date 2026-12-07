package com.taskmatch.recommendation;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Represents an individual scored and ranked recommendation item.
 */
public class RecommendationItem {

    private int rank;
    private Long subjectId;
    private RecommendationSubjectType subjectType;
    private Double score;
    private String subjectEmail;
    private String subjectName;
    private String subjectTitle;
    private String explanation;
    private Map<String, Object> metadata = new HashMap<>();

    public RecommendationItem() {
    }

    public RecommendationItem(int rank, Long subjectId, RecommendationSubjectType subjectType, Double score) {
        this(rank, subjectId, subjectType, score, null, null, null, null, null);
    }

    public RecommendationItem(int rank, Long subjectId, RecommendationSubjectType subjectType, Double score,
                              String subjectEmail, String subjectName, String subjectTitle,
                              String explanation, Map<String, Object> metadata) {
        this.rank = rank;
        this.subjectId = subjectId;
        this.subjectType = subjectType;
        this.score = score;
        this.subjectEmail = subjectEmail;
        this.subjectName = subjectName;
        this.subjectTitle = subjectTitle;
        this.explanation = explanation;
        if (metadata != null) {
            this.metadata = new HashMap<>(metadata);
        }
    }

    public int getRank() {
        return rank;
    }

    public void setRank(int rank) {
        this.rank = rank;
    }

    public Long getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(Long subjectId) {
        this.subjectId = subjectId;
    }

    public RecommendationSubjectType getSubjectType() {
        return subjectType;
    }

    public void setSubjectType(RecommendationSubjectType subjectType) {
        this.subjectType = subjectType;
    }

    public Double getScore() {
        return score;
    }

    public void setScore(Double score) {
        this.score = score;
    }

    public String getSubjectEmail() {
        return subjectEmail;
    }

    public void setSubjectEmail(String subjectEmail) {
        this.subjectEmail = subjectEmail;
    }

    public String getSubjectName() {
        return subjectName;
    }

    public void setSubjectName(String subjectName) {
        this.subjectName = subjectName;
    }

    public String getSubjectTitle() {
        return subjectTitle;
    }

    public void setSubjectTitle(String subjectTitle) {
        this.subjectTitle = subjectTitle;
    }

    public String getExplanation() {
        return explanation;
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }

    public Map<String, Object> getMetadata() {
        return metadata != null ? Collections.unmodifiableMap(metadata) : Collections.emptyMap();
    }

    public void setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata != null ? new HashMap<>(metadata) : new HashMap<>();
    }

    public void addMetadata(String key, Object value) {
        if (this.metadata == null) {
            this.metadata = new HashMap<>();
        }
        this.metadata.put(key, value);
    }
}
