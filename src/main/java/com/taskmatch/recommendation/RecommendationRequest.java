package com.taskmatch.recommendation;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Encapsulates the context and criteria for a recommendation request.
 */
public class RecommendationRequest {

    private RecommendationTargetType targetType;
    private Long targetId;
    private RecommendationSubjectType subjectType;
    private Integer limit;
    private String strategyName;
    private Map<String, Object> attributes = new HashMap<>();

    public RecommendationRequest() {
    }

    public RecommendationRequest(RecommendationTargetType targetType, Long targetId, RecommendationSubjectType subjectType) {
        this(targetType, targetId, subjectType, null, null, null);
    }

    public RecommendationRequest(RecommendationTargetType targetType, Long targetId, RecommendationSubjectType subjectType, Integer limit) {
        this(targetType, targetId, subjectType, limit, null, null);
    }

    public RecommendationRequest(RecommendationTargetType targetType, Long targetId, RecommendationSubjectType subjectType, Integer limit, String strategyName) {
        this(targetType, targetId, subjectType, limit, strategyName, null);
    }

    public RecommendationRequest(RecommendationTargetType targetType, Long targetId, RecommendationSubjectType subjectType,
                                 Integer limit, String strategyName, Map<String, Object> attributes) {
        this.targetType = targetType;
        this.targetId = targetId;
        this.subjectType = subjectType;
        this.limit = limit;
        this.strategyName = strategyName;
        if (attributes != null) {
            this.attributes = new HashMap<>(attributes);
        }
    }

    public void validate() {
        if (targetType == null) {
            throw new IllegalArgumentException("Target type is required");
        }
        if (targetId == null) {
            throw new IllegalArgumentException("Target ID is required");
        }
        if (targetId <= 0) {
            throw new IllegalArgumentException("Target ID must be positive");
        }
        if (subjectType == null) {
            throw new IllegalArgumentException("Subject type is required");
        }
        if (limit != null && limit <= 0) {
            throw new IllegalArgumentException("Limit must be positive");
        }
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

    public Integer getLimit() {
        return limit;
    }

    public void setLimit(Integer limit) {
        this.limit = limit;
    }

    public String getStrategyName() {
        return strategyName;
    }

    public void setStrategyName(String strategyName) {
        this.strategyName = strategyName;
    }

    public Map<String, Object> getAttributes() {
        return attributes != null ? Collections.unmodifiableMap(attributes) : Collections.emptyMap();
    }

    public void setAttributes(Map<String, Object> attributes) {
        this.attributes = attributes != null ? new HashMap<>(attributes) : new HashMap<>();
    }

    public void addAttribute(String key, Object value) {
        if (this.attributes == null) {
            this.attributes = new HashMap<>();
        }
        this.attributes.put(key, value);
    }
}
