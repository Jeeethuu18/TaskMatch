package com.taskmatch.recommendation;

import com.taskmatch.common.ResourceNotFoundException;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Service managing recommendation history persistence, retrieval with dynamic filtering,
 * and user feedback recording.
 */
@Service
public class RecommendationHistoryService {

    private final RecommendationHistoryRepository repository;

    public RecommendationHistoryService(RecommendationHistoryRepository repository) {
        this.repository = repository;
    }

    /**
     * Persists recommendation items from a successful recommendation result as historical snapshots.
     *
     * @param result the recommendation result to persist
     * @return the list of persisted history responses
     */
    @Transactional
    public List<RecommendationHistoryResponse> recordRecommendations(RecommendationResult result) {
        if (result == null || result.getItems() == null || result.getItems().isEmpty()) {
            return Collections.emptyList();
        }

        LocalDateTime generatedAt = result.getGeneratedAt() != null ? result.getGeneratedAt() : LocalDateTime.now();
        List<RecommendationHistory> entities = new ArrayList<>();
        Set<Long> seenSubjectIds = new HashSet<>();

        for (RecommendationItem item : result.getItems()) {
            if (item == null || item.getSubjectId() == null) {
                continue;
            }
            // Ensure one subject is not persisted twice within the same recommendation generation event
            if (!seenSubjectIds.add(item.getSubjectId())) {
                continue;
            }

            RecommendationHistory entity = new RecommendationHistory(
                    result.getStrategyName(),
                    result.getTargetType(),
                    result.getTargetId(),
                    item.getSubjectType() != null ? item.getSubjectType() : result.getSubjectType(),
                    item.getSubjectId(),
                    item.getRank(),
                    item.getScore(),
                    item.getExplanation(),
                    generatedAt
            );
            entities.add(entity);
        }

        if (entities.isEmpty()) {
            return Collections.emptyList();
        }

        List<RecommendationHistory> saved = repository.saveAll(entities);
        return saved.stream()
                .map(RecommendationHistoryResponse::from)
                .toList();
    }

    /**
     * Retrieves historical recommendations matching optional filter criteria, ordered newest first.
     */
    @Transactional(readOnly = true)
    public List<RecommendationHistoryResponse> getHistory(
            String strategy,
            RecommendationTargetType targetType,
            Long targetId,
            RecommendationSubjectType subjectType,
            Long subjectId,
            RecommendationFeedbackStatus feedbackStatus
    ) {
        Specification<RecommendationHistory> spec = (root, query, cb) -> {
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

            return predicates.isEmpty() ? null : cb.and(predicates.toArray(new Predicate[0]));
        };

        Sort sort = Sort.by(Sort.Order.desc("generatedAt"), Sort.Order.desc("id"));
        List<RecommendationHistory> results = repository.findAll(spec, sort);

        return results.stream()
                .map(RecommendationHistoryResponse::from)
                .toList();
    }

    /**
     * Retrieves a single recommendation history record by its primary key ID.
     */
    @Transactional(readOnly = true)
    public RecommendationHistoryResponse getHistoryById(Long historyId) {
        if (historyId == null) {
            throw new IllegalArgumentException("History ID must not be null");
        }
        RecommendationHistory history = repository.findById(historyId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation history not found with ID: " + historyId));
        return RecommendationHistoryResponse.from(history);
    }

    /**
     * Records or updates user evaluation feedback on an existing recommendation history record.
     */
    @Transactional
    public RecommendationHistoryResponse recordFeedback(Long historyId, RecommendationFeedbackRequest request, Long userId) {
        if (historyId == null) {
            throw new IllegalArgumentException("History ID must not be null");
        }
        if (request == null) {
            throw new IllegalArgumentException("Feedback request must not be null");
        }
        if (request.getStatus() == null) {
            throw new IllegalArgumentException("Feedback status is required");
        }

        RecommendationHistory history = repository.findById(historyId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation history not found with ID: " + historyId));

        history.setFeedbackStatus(request.getStatus());
        history.setFeedbackComment(request.getComment());
        history.setFeedbackAt(LocalDateTime.now());
        history.setFeedbackByUserId(userId);

        RecommendationHistory saved = repository.save(history);
        return RecommendationHistoryResponse.from(saved);
    }
}
