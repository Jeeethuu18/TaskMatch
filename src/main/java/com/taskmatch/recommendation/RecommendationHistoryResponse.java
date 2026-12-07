package com.taskmatch.recommendation;

import java.time.LocalDateTime;

/**
 * Response DTO exposing historical recommendation snapshot and feedback state.
 */
public class RecommendationHistoryResponse {

    private Long id;
    private String strategyName;
    private RecommendationTargetType targetType;
    private Long targetId;
    private RecommendationSubjectType subjectType;
    private Long subjectId;
    private int rank;
    private Double score;
    private String explanation;
    private LocalDateTime generatedAt;
    private RecommendationFeedbackStatus feedbackStatus;
    private String feedbackComment;
    private LocalDateTime feedbackAt;
    private Long feedbackByUserId;

    public RecommendationHistoryResponse() {
    }

    public static RecommendationHistoryResponse from(RecommendationHistory entity) {
        if (entity == null) {
            return null;
        }
        RecommendationHistoryResponse dto = new RecommendationHistoryResponse();
        dto.setId(entity.getId());
        dto.setStrategyName(entity.getStrategyName());
        dto.setTargetType(entity.getTargetType());
        dto.setTargetId(entity.getTargetId());
        dto.setSubjectType(entity.getSubjectType());
        dto.setSubjectId(entity.getSubjectId());
        dto.setRank(entity.getRank());
        dto.setScore(entity.getScore());
        dto.setExplanation(entity.getExplanation());
        dto.setGeneratedAt(entity.getGeneratedAt());
        dto.setFeedbackStatus(entity.getFeedbackStatus());
        dto.setFeedbackComment(entity.getFeedbackComment());
        dto.setFeedbackAt(entity.getFeedbackAt());
        dto.setFeedbackByUserId(entity.getFeedbackByUserId());
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getStrategyName() {
        return strategyName;
    }

    public void setStrategyName(String strategyName) {
        this.strategyName = strategyName;
    }

    public RecommendationTargetType getTargetType() {
        return targetType;
    }

    public void setTargetType(RecommendationTargetType targetType) {
        this.targetType = targetType;
    }

    public Long getTargetId() {
        return targetId;
    }

    public void setTargetId(Long targetId) {
        this.targetId = targetId;
    }

    public RecommendationSubjectType getSubjectType() {
        return subjectType;
    }

    public void setSubjectType(RecommendationSubjectType subjectType) {
        this.subjectType = subjectType;
    }

    public Long getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(Long subjectId) {
        this.subjectId = subjectId;
    }

    public int getRank() {
        return rank;
    }

    public void setRank(int rank) {
        this.rank = rank;
    }

    public Double getScore() {
        return score;
    }

    public void setScore(Double score) {
        this.score = score;
    }

    public String getExplanation() {
        return explanation;
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }

    public LocalDateTime getGeneratedAt() {
        return generatedAt;
    }

    public void setGeneratedAt(LocalDateTime generatedAt) {
        this.generatedAt = generatedAt;
    }

    public RecommendationFeedbackStatus getFeedbackStatus() {
        return feedbackStatus;
    }

    public void setFeedbackStatus(RecommendationFeedbackStatus feedbackStatus) {
        this.feedbackStatus = feedbackStatus;
    }

    public String getFeedbackComment() {
        return feedbackComment;
    }

    public void setFeedbackComment(String feedbackComment) {
        this.feedbackComment = feedbackComment;
    }

    public LocalDateTime getFeedbackAt() {
        return feedbackAt;
    }

    public void setFeedbackAt(LocalDateTime feedbackAt) {
        this.feedbackAt = feedbackAt;
    }

    public Long getFeedbackByUserId() {
        return feedbackByUserId;
    }

    public void setFeedbackByUserId(Long feedbackByUserId) {
        this.feedbackByUserId = feedbackByUserId;
    }
}
