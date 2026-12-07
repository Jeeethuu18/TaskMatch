package com.taskmatch.recommendation;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RecommendationHistoryRepository extends JpaRepository<RecommendationHistory, Long>, JpaSpecificationExecutor<RecommendationHistory> {

    List<RecommendationHistory> findAllByOrderByGeneratedAtDescIdDesc();

    List<RecommendationHistory> findByTargetTypeAndTargetIdOrderByGeneratedAtDescIdDesc(
            RecommendationTargetType targetType, Long targetId
    );

    List<RecommendationHistory> findBySubjectTypeAndSubjectIdOrderByGeneratedAtDescIdDesc(
            RecommendationSubjectType subjectType, Long subjectId
    );

    List<RecommendationHistory> findByFeedbackStatusOrderByGeneratedAtDescIdDesc(
            RecommendationFeedbackStatus feedbackStatus
    );

    List<RecommendationHistory> findByStrategyNameIgnoreCaseOrderByGeneratedAtDescIdDesc(
            String strategyName
    );
}
