package com.taskmatch.recommendation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class RecommendationHistoryRepositoryTest {

    @Autowired
    private RecommendationHistoryRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    @DisplayName("Persists recommendation history entity and retrieves it by ID")
    void persistAndFindById() {
        RecommendationHistory history = new RecommendationHistory(
                "CANDIDATE_JOB_MATCH",
                RecommendationTargetType.JOB,
                100L,
                RecommendationSubjectType.CANDIDATE,
                50L,
                1,
                95.5,
                "All 3 required skills matched",
                LocalDateTime.now()
        );

        RecommendationHistory saved = repository.saveAndFlush(history);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getFeedbackStatus()).isEqualTo(RecommendationFeedbackStatus.NONE);

        Optional<RecommendationHistory> found = repository.findById(saved.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getStrategyName()).isEqualTo("CANDIDATE_JOB_MATCH");
        assertThat(found.get().getScore()).isEqualTo(95.5);
        assertThat(found.get().getRank()).isEqualTo(1);
        assertThat(found.get().getExplanation()).isEqualTo("All 3 required skills matched");
    }

    @Test
    @DisplayName("Finds history ordered by generatedAt DESC, id DESC")
    void findAllByOrderByGeneratedAtDescIdDesc() {
        LocalDateTime t1 = LocalDateTime.now().minusMinutes(10);
        LocalDateTime t2 = LocalDateTime.now().minusMinutes(5);

        RecommendationHistory h1 = new RecommendationHistory(
                "EMPLOYEE_TASK_MATCH", RecommendationTargetType.TASK, 200L,
                RecommendationSubjectType.EMPLOYEE, 1L, 2, 80.0, "Exp 1", t1
        );
        RecommendationHistory h2 = new RecommendationHistory(
                "EMPLOYEE_TASK_MATCH", RecommendationTargetType.TASK, 200L,
                RecommendationSubjectType.EMPLOYEE, 2L, 1, 90.0, "Exp 2", t2
        );

        repository.saveAndFlush(h1);
        repository.saveAndFlush(h2);

        List<RecommendationHistory> all = repository.findAllByOrderByGeneratedAtDescIdDesc();
        assertThat(all).hasSize(2);
        assertThat(all.get(0).getSubjectId()).isEqualTo(2L);
        assertThat(all.get(1).getSubjectId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Finds history by target, subject, feedback status, and strategy")
    void findBySpecificCriteria() {
        RecommendationHistory h1 = new RecommendationHistory(
                "EMPLOYEE_TASK_MATCH", RecommendationTargetType.TASK, 300L,
                RecommendationSubjectType.EMPLOYEE, 10L, 1, 88.0, "Exp 1", LocalDateTime.now()
        );
        h1.setFeedbackStatus(RecommendationFeedbackStatus.ACCEPTED);

        RecommendationHistory h2 = new RecommendationHistory(
                "CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, 400L,
                RecommendationSubjectType.CANDIDATE, 20L, 1, 92.0, "Exp 2", LocalDateTime.now()
        );
        h2.setFeedbackStatus(RecommendationFeedbackStatus.REJECTED);

        repository.saveAndFlush(h1);
        repository.saveAndFlush(h2);

        assertThat(repository.findByTargetTypeAndTargetIdOrderByGeneratedAtDescIdDesc(RecommendationTargetType.TASK, 300L))
                .hasSize(1);
        assertThat(repository.findBySubjectTypeAndSubjectIdOrderByGeneratedAtDescIdDesc(RecommendationSubjectType.CANDIDATE, 20L))
                .hasSize(1);
        assertThat(repository.findByFeedbackStatusOrderByGeneratedAtDescIdDesc(RecommendationFeedbackStatus.ACCEPTED))
                .hasSize(1);
        assertThat(repository.findByStrategyNameIgnoreCaseOrderByGeneratedAtDescIdDesc("employee_task_match"))
                .hasSize(1);
    }

    @Test
    @DisplayName("Specification query correctly filters by multiple optional criteria")
    void specificationFilters() {
        RecommendationHistory h1 = new RecommendationHistory(
                "EMPLOYEE_TASK_MATCH", RecommendationTargetType.TASK, 500L,
                RecommendationSubjectType.EMPLOYEE, 101L, 1, 85.0, "Exp 1", LocalDateTime.now()
        );
        h1.setFeedbackStatus(RecommendationFeedbackStatus.ACCEPTED);

        RecommendationHistory h2 = new RecommendationHistory(
                "EMPLOYEE_TASK_MATCH", RecommendationTargetType.TASK, 500L,
                RecommendationSubjectType.EMPLOYEE, 102L, 2, 75.0, "Exp 2", LocalDateTime.now()
        );
        h2.setFeedbackStatus(RecommendationFeedbackStatus.REJECTED);

        RecommendationHistory h3 = new RecommendationHistory(
                "CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, 600L,
                RecommendationSubjectType.CANDIDATE, 201L, 1, 95.0, "Exp 3", LocalDateTime.now()
        );

        repository.saveAllAndFlush(List.of(h1, h2, h3));

        Specification<RecommendationHistory> taskSpec = (root, query, cb) ->
                cb.equal(root.get("targetType"), RecommendationTargetType.TASK);
        List<RecommendationHistory> taskHistory = repository.findAll(taskSpec, Sort.by(Sort.Direction.DESC, "generatedAt"));
        assertThat(taskHistory).hasSize(2);

        Specification<RecommendationHistory> acceptedSpec = (root, query, cb) ->
                cb.equal(root.get("feedbackStatus"), RecommendationFeedbackStatus.ACCEPTED);
        List<RecommendationHistory> acceptedHistory = repository.findAll(acceptedSpec, Sort.by(Sort.Direction.DESC, "generatedAt"));
        assertThat(acceptedHistory).hasSize(1);
        assertThat(acceptedHistory.get(0).getSubjectId()).isEqualTo(101L);
    }
}
