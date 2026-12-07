package com.taskmatch.recommendation;

import com.taskmatch.common.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationHistoryServiceTest {

    @Mock
    private RecommendationHistoryRepository repository;

    private RecommendationHistoryService service;

    @BeforeEach
    void setUp() {
        service = new RecommendationHistoryService(repository);
    }

    // ==========================================
    // 1. Persistence & Snapshot Semantics
    // ==========================================
    @Nested
    @DisplayName("Persistence & Snapshot Semantics")
    class PersistenceTests {

        @Test
        @DisplayName("Persists all recommendation items from result with exact snapshot fields")
        void recordRecommendationsSuccess() {
            LocalDateTime genTime = LocalDateTime.now().minusMinutes(1);

            RecommendationItem item1 = new RecommendationItem(
                    1, 101L, RecommendationSubjectType.EMPLOYEE, 92.5,
                    "emp1@taskmatch.com", "Alice Smith", "Lead Dev",
                    "All 3 skills matched; Available capacity", null
            );
            RecommendationItem item2 = new RecommendationItem(
                    2, 102L, RecommendationSubjectType.EMPLOYEE, 78.0,
                    "emp2@taskmatch.com", "Bob Jones", "Dev",
                    "Matched 2 of 3 skills; Available capacity", null
            );

            RecommendationResult result = new RecommendationResult(
                    RecommendationTargetType.TASK,
                    50L,
                    RecommendationSubjectType.EMPLOYEE,
                    "EMPLOYEE_TASK_MATCH",
                    List.of(item1, item2),
                    5,
                    genTime
            );

            when(repository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

            List<RecommendationHistoryResponse> responses = service.recordRecommendations(result);

            assertThat(responses).hasSize(2);

            @SuppressWarnings("unchecked")
            ArgumentCaptor<List<RecommendationHistory>> captor = ArgumentCaptor.forClass(List.class);
            verify(repository).saveAll(captor.capture());

            List<RecommendationHistory> saved = captor.getValue();
            assertThat(saved).hasSize(2);

            RecommendationHistory h1 = saved.get(0);
            assertThat(h1.getStrategyName()).isEqualTo("EMPLOYEE_TASK_MATCH");
            assertThat(h1.getTargetType()).isEqualTo(RecommendationTargetType.TASK);
            assertThat(h1.getTargetId()).isEqualTo(50L);
            assertThat(h1.getSubjectType()).isEqualTo(RecommendationSubjectType.EMPLOYEE);
            assertThat(h1.getSubjectId()).isEqualTo(101L);
            assertThat(h1.getRank()).isEqualTo(1);
            assertThat(h1.getScore()).isEqualTo(92.5);
            assertThat(h1.getExplanation()).isEqualTo("All 3 skills matched; Available capacity");
            assertThat(h1.getGeneratedAt()).isEqualTo(genTime);
            assertThat(h1.getFeedbackStatus()).isEqualTo(RecommendationFeedbackStatus.NONE);

            RecommendationHistory h2 = saved.get(1);
            assertThat(h2.getSubjectId()).isEqualTo(102L);
            assertThat(h2.getRank()).isEqualTo(2);
            assertThat(h2.getScore()).isEqualTo(78.0);
        }

        @Test
        @DisplayName("Does not persist anything if recommendation result is null or has empty items")
        void emptyResultDoesNotPersist() {
            List<RecommendationHistoryResponse> r1 = service.recordRecommendations(null);
            assertThat(r1).isEmpty();

            RecommendationResult emptyResult = new RecommendationResult(
                    RecommendationTargetType.JOB, 10L, RecommendationSubjectType.CANDIDATE,
                    "CANDIDATE_JOB_MATCH", Collections.emptyList(), 0
            );
            List<RecommendationHistoryResponse> r2 = service.recordRecommendations(emptyResult);
            assertThat(r2).isEmpty();

            verifyNoInteractions(repository);
        }

        @Test
        @DisplayName("Filters out duplicate subjects within the same recommendation result")
        void filtersDuplicateSubjectsInSingleResult() {
            RecommendationItem item1 = new RecommendationItem(1, 101L, RecommendationSubjectType.EMPLOYEE, 90.0);
            RecommendationItem itemDuplicate = new RecommendationItem(2, 101L, RecommendationSubjectType.EMPLOYEE, 90.0);

            RecommendationResult result = new RecommendationResult(
                    RecommendationTargetType.TASK, 50L, RecommendationSubjectType.EMPLOYEE,
                    "EMPLOYEE_TASK_MATCH", List.of(item1, itemDuplicate), 2
            );

            when(repository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

            List<RecommendationHistoryResponse> responses = service.recordRecommendations(result);
            assertThat(responses).hasSize(1);
        }
    }

    // ==========================================
    // 2. Retrieval & Querying
    // ==========================================
    @Nested
    @DisplayName("Retrieval & Querying")
    class RetrievalTests {

        @Test
        @DisplayName("getHistory delegates to repository with dynamic specification and sorting")
        void getHistoryWithFilters() {
            RecommendationHistory entity = new RecommendationHistory(
                    "CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, 10L,
                    RecommendationSubjectType.CANDIDATE, 5L, 1, 95.0, "Exp", LocalDateTime.now()
            );

            when(repository.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of(entity));

            List<RecommendationHistoryResponse> history = service.getHistory(
                    "CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, 10L,
                    RecommendationSubjectType.CANDIDATE, 5L, RecommendationFeedbackStatus.NONE
            );

            assertThat(history).hasSize(1);
            assertThat(history.get(0).getStrategyName()).isEqualTo("CANDIDATE_JOB_MATCH");
            assertThat(history.get(0).getScore()).isEqualTo(95.0);
        }

        @Test
        @DisplayName("getHistoryById returns response when record exists")
        void getHistoryByIdFound() {
            RecommendationHistory entity = new RecommendationHistory(
                    "EMPLOYEE_TASK_MATCH", RecommendationTargetType.TASK, 20L,
                    RecommendationSubjectType.EMPLOYEE, 8L, 1, 89.0, "Exp", LocalDateTime.now()
            );

            when(repository.findById(100L)).thenReturn(Optional.of(entity));

            RecommendationHistoryResponse response = service.getHistoryById(100L);
            assertThat(response).isNotNull();
            assertThat(response.getStrategyName()).isEqualTo("EMPLOYEE_TASK_MATCH");
            assertThat(response.getTargetId()).isEqualTo(20L);
        }

        @Test
        @DisplayName("getHistoryById throws ResourceNotFoundException when record not found")
        void getHistoryByIdNotFoundThrows() {
            when(repository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getHistoryById(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessage("Recommendation history not found with ID: 999");
        }

        @Test
        @DisplayName("getHistoryById throws IllegalArgumentException when id is null")
        void getHistoryByIdNullThrows() {
            assertThatThrownBy(() -> service.getHistoryById(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("History ID must not be null");
        }
    }

    // ==========================================
    // 3. Feedback Recording
    // ==========================================
    @Nested
    @DisplayName("Feedback Recording & Updating")
    class FeedbackTests {

        @Test
        @DisplayName("recordFeedback sets feedback status, comment, timestamp, and user while preserving snapshot")
        void recordFeedbackSuccess() {
            RecommendationHistory existing = new RecommendationHistory(
                    "EMPLOYEE_TASK_MATCH", RecommendationTargetType.TASK, 15L,
                    RecommendationSubjectType.EMPLOYEE, 30L, 1, 91.0,
                    "Original explanation snapshot", LocalDateTime.now().minusHours(2)
            );

            when(repository.findById(200L)).thenReturn(Optional.of(existing));
            when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

            RecommendationFeedbackRequest request = new RecommendationFeedbackRequest(
                    RecommendationFeedbackStatus.ACCEPTED, "Excellent candidate for this task"
            );

            RecommendationHistoryResponse response = service.recordFeedback(200L, request, 99L);

            assertThat(response.getFeedbackStatus()).isEqualTo(RecommendationFeedbackStatus.ACCEPTED);
            assertThat(response.getFeedbackComment()).isEqualTo("Excellent candidate for this task");
            assertThat(response.getFeedbackByUserId()).isEqualTo(99L);
            assertThat(response.getFeedbackAt()).isNotNull();

            // Verify original snapshot remained unchanged
            assertThat(response.getScore()).isEqualTo(91.0);
            assertThat(response.getRank()).isEqualTo(1);
            assertThat(response.getExplanation()).isEqualTo("Original explanation snapshot");
            assertThat(response.getTargetId()).isEqualTo(15L);
            assertThat(response.getSubjectId()).isEqualTo(30L);
            assertThat(response.getStrategyName()).isEqualTo("EMPLOYEE_TASK_MATCH");
        }

        @Test
        @DisplayName("recordFeedback updates existing feedback on subsequent submission")
        void updateExistingFeedback() {
            RecommendationHistory existing = new RecommendationHistory(
                    "CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, 10L,
                    RecommendationSubjectType.CANDIDATE, 5L, 1, 90.0, "Exp", LocalDateTime.now()
            );
            existing.setFeedbackStatus(RecommendationFeedbackStatus.ACCEPTED);
            existing.setFeedbackComment("Initial accept");
            existing.setFeedbackByUserId(1L);

            when(repository.findById(300L)).thenReturn(Optional.of(existing));
            when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

            RecommendationFeedbackRequest updateRequest = new RecommendationFeedbackRequest(
                    RecommendationFeedbackStatus.REJECTED, "Changed mind after interview"
            );

            RecommendationHistoryResponse updated = service.recordFeedback(300L, updateRequest, 2L);

            assertThat(updated.getFeedbackStatus()).isEqualTo(RecommendationFeedbackStatus.REJECTED);
            assertThat(updated.getFeedbackComment()).isEqualTo("Changed mind after interview");
            assertThat(updated.getFeedbackByUserId()).isEqualTo(2L);
        }

        @Test
        @DisplayName("recordFeedback throws IllegalArgumentException when request or status is null")
        void recordFeedbackValidationThrows() {
            assertThatThrownBy(() -> service.recordFeedback(null, new RecommendationFeedbackRequest(RecommendationFeedbackStatus.ACCEPTED), 1L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("History ID must not be null");

            assertThatThrownBy(() -> service.recordFeedback(1L, null, 1L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Feedback request must not be null");

            assertThatThrownBy(() -> service.recordFeedback(1L, new RecommendationFeedbackRequest(null), 1L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Feedback status is required");
        }

        @Test
        @DisplayName("recordFeedback throws ResourceNotFoundException when historyId does not exist")
        void recordFeedbackNonexistentThrows() {
            when(repository.findById(404L)).thenReturn(Optional.empty());

            RecommendationFeedbackRequest request = new RecommendationFeedbackRequest(RecommendationFeedbackStatus.ACCEPTED);

            assertThatThrownBy(() -> service.recordFeedback(404L, request, 1L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessage("Recommendation history not found with ID: 404");
        }
    }
}
