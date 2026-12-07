package com.taskmatch.recommendation;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Encapsulates optional filtering criteria for recommendation evaluation and quality analytics.
 */
public class RecommendationAnalyticsFilter {

    private String strategy;
    private RecommendationTargetType targetType;
    private Long targetId;
    private RecommendationSubjectType subjectType;
    private Long subjectId;
    private RecommendationFeedbackStatus feedbackStatus;
    private LocalDateTime generatedFrom;
    private LocalDateTime generatedTo;

    public RecommendationAnalyticsFilter() {
    }

    public RecommendationAnalyticsFilter(String strategy,
                                         RecommendationTargetType targetType,
                                         Long targetId,
                                         RecommendationSubjectType subjectType,
                                         Long subjectId,
                                         RecommendationFeedbackStatus feedbackStatus,
                                         LocalDateTime generatedFrom,
                                         LocalDateTime generatedTo) {
        this.strategy = strategy;
        this.targetType = targetType;
        this.targetId = targetId;
        this.subjectType = subjectType;
        this.subjectId = subjectId;
        this.feedbackStatus = feedbackStatus;
        this.generatedFrom = generatedFrom;
        this.generatedTo = generatedTo;
        validate();
    }

    /**
     * Validates filter consistency.
     */
    public void validate() {
        if (targetId != null && targetId <= 0) {
            throw new IllegalArgumentException("Target ID must be positive");
        }
        if (subjectId != null && subjectId <= 0) {
            throw new IllegalArgumentException("Subject ID must be positive");
        }
        if (generatedFrom != null && generatedTo != null && generatedFrom.isAfter(generatedTo)) {
            throw new IllegalArgumentException("generatedFrom must not be after generatedTo");
        }
    }

    /**
     * Evaluates whether an in-memory {@link RecommendationHistory} entity satisfies this filter.
     */
    public boolean matches(RecommendationHistory record) {
        if (record == null) {
            return false;
        }
        if (strategy != null && !strategy.isBlank()) {
            if (record.getStrategyName() == null || !record.getStrategyName().equalsIgnoreCase(strategy.trim())) {
                return false;
            }
        }
        if (targetType != null && record.getTargetType() != targetType) {
            return false;
        }
        if (targetId != null && !targetId.equals(record.getTargetId())) {
            return false;
        }
        if (subjectType != null && record.getSubjectType() != subjectType) {
            return false;
        }
        if (subjectId != null && !subjectId.equals(record.getSubjectId())) {
            return false;
        }
        if (feedbackStatus != null && record.getFeedbackStatus() != feedbackStatus) {
            return false;
        }
        if (generatedFrom != null) {
            if (record.getGeneratedAt() == null || record.getGeneratedAt().isBefore(generatedFrom)) {
                return false;
            }
        }
        if (generatedTo != null) {
            if (record.getGeneratedAt() == null || !record.getGeneratedAt().isBefore(generatedTo)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Converts this filter to a Spring Data JPA {@link Specification}.
     */
    public Specification<RecommendationHistory> toSpecification() {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (strategy != null && !strategy.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("strategyName")), strategy.trim().toLowerCase()));
            }
            if (targetType != null) {
                predicates.add(cb.equal(root.get("targetType"), targetType));
            }
            if (targetId != null) {
                predicates.add(cb.equal(root.get("targetId"), targetId));
            }
            if (subjectType != null) {
                predicates.add(cb.equal(root.get("subjectType"), subjectType));
            }
            if (subjectId != null) {
                predicates.add(cb.equal(root.get("subjectId"), subjectId));
            }
            if (feedbackStatus != null) {
                predicates.add(cb.equal(root.get("feedbackStatus"), feedbackStatus));
            }
            if (generatedFrom != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("generatedAt"), generatedFrom));
            }
            if (generatedTo != null) {
                predicates.add(cb.lessThan(root.get("generatedAt"), generatedTo));
            }

            return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    public String getStrategy() {
        return strategy;
    }

    public void setStrategy(String strategy) {
        this.strategy = strategy;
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

    public RecommendationFeedbackStatus getFeedbackStatus() {
        return feedbackStatus;
    }

    public void setFeedbackStatus(RecommendationFeedbackStatus feedbackStatus) {
        this.feedbackStatus = feedbackStatus;
    }

    public LocalDateTime getGeneratedFrom() {
        return generatedFrom;
    }

    public void setGeneratedFrom(LocalDateTime generatedFrom) {
        this.generatedFrom = generatedFrom;
    }

    public LocalDateTime getGeneratedTo() {
        return generatedTo;
    }

    public void setGeneratedTo(LocalDateTime generatedTo) {
        this.generatedTo = generatedTo;
    }
}
