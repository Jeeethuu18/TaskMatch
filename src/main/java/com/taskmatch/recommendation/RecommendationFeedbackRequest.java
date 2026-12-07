package com.taskmatch.recommendation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for submitting or updating evaluation feedback on a recommendation history record.
 */
public class RecommendationFeedbackRequest {

    @NotNull(message = "Feedback status is required")
    private RecommendationFeedbackStatus status;

    @Size(max = 1000, message = "Feedback comment must not exceed 1000 characters")
    private String comment;

    public RecommendationFeedbackRequest() {
    }

    public RecommendationFeedbackRequest(RecommendationFeedbackStatus status) {
        this(status, null);
    }

    public RecommendationFeedbackRequest(RecommendationFeedbackStatus status, String comment) {
        this.status = status;
        this.comment = comment;
    }

    public RecommendationFeedbackStatus getStatus() {
        return status;
    }

    public void setStatus(RecommendationFeedbackStatus status) {
        this.status = status;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }
}
