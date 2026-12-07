package com.taskmatch.recommendation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import com.taskmatch.recommendation.intelligence.JobCandidateFeatureRequirements;
import com.taskmatch.recommendation.intelligence.JobCandidateKnnRankingResult;
import com.taskmatch.recommendation.intelligence.JobCandidateKnnRecommendationService;
import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.Project;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.util.Optional;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationControllerTest {

    @Mock
    private RecommendationService recommendationService;

    @Mock
    private RecommendationHistoryService recommendationHistoryService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RecommendationAnalyticsService recommendationAnalyticsService;

    @Mock
    private JobCandidateKnnRecommendationService jobCandidateKnnRecommendationService;

    @Mock
    private com.taskmatch.recommendation.evaluation.CandidateRecommendationEvaluationService candidateRecommendationEvaluationService;

    @Mock
    private com.taskmatch.recommendation.readiness.RecommendationStrategyReadinessService recommendationStrategyReadinessService;

    @Mock
    private CandidateJobRecommendationService candidateJobRecommendationService;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private Authentication authentication;

    private RecommendationController controller;

    @BeforeEach
    void setUp() {
        controller = new RecommendationController(
                recommendationService,
                recommendationHistoryService,
                userRepository,
                recommendationAnalyticsService,
                jobCandidateKnnRecommendationService,
                candidateRecommendationEvaluationService,
                recommendationStrategyReadinessService,
                candidateJobRecommendationService,
                taskRepository
        );
    }

    @Test
    @DisplayName("getCandidateRecommendationsForJob delegates to recommendationService and returns 200 OK")
    void getCandidateRecommendationsSuccess() {
        RecommendationResult mockResult = new RecommendationResult();
        mockResult.setTargetType(RecommendationTargetType.JOB);
        mockResult.setTargetId(10L);
        mockResult.setStrategyName("CANDIDATE_JOB_MATCH");

        when(recommendationService.getRecommendations(any())).thenReturn(mockResult);

        ResponseEntity<RecommendationResult> response = controller.getCandidateRecommendationsForJob(
                10L, 5, List.of("Java:3", "Spring Boot:2"), 3
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockResult);

        ArgumentCaptor<RecommendationRequest> captor = ArgumentCaptor.forClass(RecommendationRequest.class);
        verify(recommendationService).getRecommendations(captor.capture());

        RecommendationRequest captured = captor.getValue();
        assertThat(captured.getTargetType()).isEqualTo(RecommendationTargetType.JOB);
        assertThat(captured.getTargetId()).isEqualTo(10L);
        assertThat(captured.getSubjectType()).isEqualTo(RecommendationSubjectType.CANDIDATE);
        assertThat(captured.getLimit()).isEqualTo(5);

        @SuppressWarnings("unchecked")
        Map<String, Integer> skills = (Map<String, Integer>) captured.getAttributes().get("requiredSkills");
        assertThat(skills).containsEntry("Java", 3).containsEntry("Spring Boot", 2);
        assertThat(captured.getAttributes().get("minExperience")).isEqualTo(3);
    }

    @Test
    @DisplayName("getCandidateRecommendationsForJob rejects non-positive limit with IllegalArgumentException")
    void invalidLimitThrows() {
        assertThatThrownBy(() -> controller.getCandidateRecommendationsForJob(10L, 0, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Limit must be positive");

        assertThatThrownBy(() -> controller.getCandidateRecommendationsForJob(10L, -5, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Limit must be positive");
    }

    @Test
    @DisplayName("getCandidateRecommendationsForJob rejects negative minExperience with IllegalArgumentException")
    void negativeExperienceThrows() {
        assertThatThrownBy(() -> controller.getCandidateRecommendationsForJob(10L, 5, null, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Minimum experience must be non-negative");
    }

    @Test
    @DisplayName("getCandidateRecommendationsForJob parses skills with default proficiency 1 when omitted")
    void parseSkillsDefaultProficiency() {
        RecommendationResult mockResult = new RecommendationResult();
        when(recommendationService.getRecommendations(any())).thenReturn(mockResult);

        controller.getCandidateRecommendationsForJob(10L, null, List.of("Python", "SQL:4"), null);

        ArgumentCaptor<RecommendationRequest> captor = ArgumentCaptor.forClass(RecommendationRequest.class);
        verify(recommendationService).getRecommendations(captor.capture());

        @SuppressWarnings("unchecked")
        Map<String, Integer> skills = (Map<String, Integer>) captor.getValue().getAttributes().get("requiredSkills");
        assertThat(skills).containsEntry("Python", 1).containsEntry("SQL", 4);
    }

    @Test
    @DisplayName("getEmployeeRecommendationsForTask delegates to recommendationService and returns 200 OK")
    void getEmployeeRecommendationsSuccess() {
        RecommendationResult mockResult = new RecommendationResult();
        mockResult.setTargetType(RecommendationTargetType.TASK);
        mockResult.setTargetId(25L);
        mockResult.setStrategyName("EMPLOYEE_TASK_MATCH");

        when(recommendationService.getRecommendations(any())).thenReturn(mockResult);

        ResponseEntity<RecommendationResult> response = controller.getEmployeeRecommendationsForTask(25L, 8);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockResult);

        ArgumentCaptor<RecommendationRequest> captor = ArgumentCaptor.forClass(RecommendationRequest.class);
        verify(recommendationService).getRecommendations(captor.capture());

        RecommendationRequest captured = captor.getValue();
        assertThat(captured.getTargetType()).isEqualTo(RecommendationTargetType.TASK);
        assertThat(captured.getTargetId()).isEqualTo(25L);
        assertThat(captured.getSubjectType()).isEqualTo(RecommendationSubjectType.EMPLOYEE);
        assertThat(captured.getLimit()).isEqualTo(8);
    }

    @Test
    @DisplayName("getEmployeeRecommendationsForTask rejects non-positive limit with IllegalArgumentException")
    void getEmployeeRecommendationsInvalidLimitThrows() {
        assertThatThrownBy(() -> controller.getEmployeeRecommendationsForTask(25L, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Limit must be positive");

        assertThatThrownBy(() -> controller.getEmployeeRecommendationsForTask(25L, -3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Limit must be positive");
    }

    @Test
    @DisplayName("getEmployeeRecommendationsForTask allows null limit")
    void getEmployeeRecommendationsNullLimit() {
        RecommendationResult mockResult = new RecommendationResult();
        when(recommendationService.getRecommendations(any())).thenReturn(mockResult);

        ResponseEntity<RecommendationResult> response = controller.getEmployeeRecommendationsForTask(25L, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        ArgumentCaptor<RecommendationRequest> captor = ArgumentCaptor.forClass(RecommendationRequest.class);
        verify(recommendationService).getRecommendations(captor.capture());

        RecommendationRequest captured = captor.getValue();
        assertThat(captured.getLimit()).isNull();
    }

    @Test
    @DisplayName("getEmployeeRecommendationsForTask with auth: ADMIN can request recommendations for any project task")
    void getEmployeeRecommendationsWithAuth_admin_succeedsForProjectTask() {
        User admin = new User("admin@taskmatch.com", "hash", Role.ADMIN);
        admin.setId(1L);
        when(authentication.getPrincipal()).thenReturn(admin);

        Task task = new Task("Task 1", "Desc", TaskStatus.TODO, TaskPriority.HIGH);
        task.setId(25L);
        when(taskRepository.findById(25L)).thenReturn(Optional.of(task));

        RecommendationResult mockResult = new RecommendationResult();
        when(recommendationService.getRecommendations(any())).thenReturn(mockResult);

        ResponseEntity<RecommendationResult> response = controller.getEmployeeRecommendationsForTask(25L, 5, authentication);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("getEmployeeRecommendationsForTask with auth: ADMIN can request recommendations for standalone task")
    void getEmployeeRecommendationsWithAuth_admin_succeedsForStandaloneTask() {
        User admin = new User("admin@taskmatch.com", "hash", Role.ADMIN);
        admin.setId(1L);
        when(authentication.getPrincipal()).thenReturn(admin);

        Task standalone = new Task("Standalone", "Desc", TaskStatus.TODO, TaskPriority.LOW);
        standalone.setId(30L);
        standalone.setProject(null);
        when(taskRepository.findById(30L)).thenReturn(Optional.of(standalone));

        RecommendationResult mockResult = new RecommendationResult();
        when(recommendationService.getRecommendations(any())).thenReturn(mockResult);

        ResponseEntity<RecommendationResult> response = controller.getEmployeeRecommendationsForTask(30L, 5, authentication);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("getEmployeeRecommendationsForTask with auth: MANAGER can request recommendations for own project task")
    void getEmployeeRecommendationsWithAuth_manager_succeedsForOwnProjectTask() {
        User manager = new User("manager@taskmatch.com", "hash", Role.MANAGER);
        manager.setId(2L);
        when(authentication.getPrincipal()).thenReturn(manager);

        Project project = new Project("Project Alpha", "Desc", manager);
        project.setId(10L);

        Task task = new Task("Task Alpha", "Desc", TaskStatus.TODO, TaskPriority.HIGH);
        task.setId(40L);
        task.setProject(project);
        when(taskRepository.findById(40L)).thenReturn(Optional.of(task));

        RecommendationResult mockResult = new RecommendationResult();
        when(recommendationService.getRecommendations(any())).thenReturn(mockResult);

        ResponseEntity<RecommendationResult> response = controller.getEmployeeRecommendationsForTask(40L, 5, authentication);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("getEmployeeRecommendationsForTask with auth: MANAGER is denied access to other manager's project task")
    void getEmployeeRecommendationsWithAuth_manager_deniedForOtherManagerTask() {
        User managerA = new User("managerA@taskmatch.com", "hash", Role.MANAGER);
        managerA.setId(2L);
        when(authentication.getPrincipal()).thenReturn(managerA);

        User managerB = new User("managerB@taskmatch.com", "hash", Role.MANAGER);
        managerB.setId(3L);

        Project projectB = new Project("Project Beta", "Desc", managerB);
        projectB.setId(20L);

        Task taskB = new Task("Task Beta", "Desc", TaskStatus.TODO, TaskPriority.HIGH);
        taskB.setId(50L);
        taskB.setProject(projectB);
        when(taskRepository.findById(50L)).thenReturn(Optional.of(taskB));

        assertThatThrownBy(() -> controller.getEmployeeRecommendationsForTask(50L, 5, authentication))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("You are not authorized to view employee recommendations for this task");
        verify(recommendationService, never()).getRecommendations(any());
    }

    @Test
    @DisplayName("getEmployeeRecommendationsForTask with auth: MANAGER is denied access to standalone task")
    void getEmployeeRecommendationsWithAuth_manager_deniedForStandaloneTask() {
        User manager = new User("manager@taskmatch.com", "hash", Role.MANAGER);
        manager.setId(2L);
        when(authentication.getPrincipal()).thenReturn(manager);

        Task standalone = new Task("Standalone", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM);
        standalone.setId(60L);
        standalone.setProject(null);
        when(taskRepository.findById(60L)).thenReturn(Optional.of(standalone));

        assertThatThrownBy(() -> controller.getEmployeeRecommendationsForTask(60L, 5, authentication))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("You are not authorized to view employee recommendations for this task");
        verify(recommendationService, never()).getRecommendations(any());
    }

    @Test
    @DisplayName("getEmployeeRecommendationsForTask with auth: Non-existent task throws ResourceNotFoundException (404)")
    void getEmployeeRecommendationsWithAuth_nonexistentTask_throwsNotFound() {
        User manager = new User("manager@taskmatch.com", "hash", Role.MANAGER);
        manager.setId(2L);
        when(authentication.getPrincipal()).thenReturn(manager);

        when(taskRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.getEmployeeRecommendationsForTask(999L, 5, authentication))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Task not found with ID: 999");
        verify(recommendationService, never()).getRecommendations(any());
    }

    @Test
    @DisplayName("getEmployeeRecommendationsForTask with auth: Unauthenticated request throws AccessDeniedException")
    void getEmployeeRecommendationsWithAuth_unauthenticated_throwsAccessDenied() {
        assertThatThrownBy(() -> controller.getEmployeeRecommendationsForTask(25L, 5, null))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Authentication is required");
        verify(recommendationService, never()).getRecommendations(any());
    }

    @Test
    @DisplayName("getEmployeeRecommendationsForTask with auth: CANDIDATE, EMPLOYEE, HR roles are denied")
    void getEmployeeRecommendationsWithAuth_otherRoles_denied() {
        User hr = new User("hr@taskmatch.com", "hash", Role.HR);
        hr.setId(4L);
        when(authentication.getPrincipal()).thenReturn(hr);

        Task task = new Task("Task", "Desc", TaskStatus.TODO, TaskPriority.LOW);
        task.setId(70L);
        when(taskRepository.findById(70L)).thenReturn(Optional.of(task));

        assertThatThrownBy(() -> controller.getEmployeeRecommendationsForTask(70L, 5, authentication))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Access denied: only MANAGER or ADMIN can access employee recommendations for tasks");
        verify(recommendationService, never()).getRecommendations(any());
    }

    @Test
    @DisplayName("RecommendationController fails fast with NullPointerException when TaskRepository is null")
    void constructorRejectsNullTaskRepository() {
        assertThatThrownBy(() -> new RecommendationController(recommendationService, (TaskRepository) null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("TaskRepository must not be null");

        assertThatThrownBy(() -> new RecommendationController(
                recommendationService,
                recommendationHistoryService,
                userRepository,
                recommendationAnalyticsService,
                jobCandidateKnnRecommendationService,
                candidateRecommendationEvaluationService,
                recommendationStrategyReadinessService,
                null
        )).isInstanceOf(NullPointerException.class)
                .hasMessage("TaskRepository must not be null");
    }

    @Test
    @DisplayName("getRecommendationHistory delegates to recommendationHistoryService and returns 200 OK")
    void getRecommendationHistorySuccess() {
        RecommendationHistoryResponse item = new RecommendationHistoryResponse();
        item.setId(1L);
        item.setStrategyName("CANDIDATE_JOB_MATCH");

        when(recommendationHistoryService.getHistory(any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of(item));

        ResponseEntity<List<RecommendationHistoryResponse>> response = controller.getRecommendationHistory(
                "CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, 10L,
                RecommendationSubjectType.CANDIDATE, 20L, RecommendationFeedbackStatus.NONE
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).hasSize(1);
        assertThat(response.getBody().get(0).getId()).isEqualTo(1L);

        verify(recommendationHistoryService).getHistory(
                "CANDIDATE_JOB_MATCH", RecommendationTargetType.JOB, 10L,
                RecommendationSubjectType.CANDIDATE, 20L, RecommendationFeedbackStatus.NONE
        );
    }

    @Test
    @DisplayName("getRecommendationHistoryById delegates to recommendationHistoryService and returns 200 OK")
    void getRecommendationHistoryByIdSuccess() {
        RecommendationHistoryResponse item = new RecommendationHistoryResponse();
        item.setId(55L);
        item.setStrategyName("EMPLOYEE_TASK_MATCH");

        when(recommendationHistoryService.getHistoryById(55L)).thenReturn(item);

        ResponseEntity<RecommendationHistoryResponse> response = controller.getRecommendationHistoryById(55L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(item);
    }

    @Test
    @DisplayName("recordFeedback resolves authenticated user and delegates to recommendationHistoryService")
    void recordFeedbackSuccess() {
        User user = new User("hr@taskmatch.com", "pass", Role.HR);
        user.setId(77L);

        when(authentication.getPrincipal()).thenReturn(user);

        RecommendationHistoryResponse updated = new RecommendationHistoryResponse();
        updated.setId(10L);
        updated.setFeedbackStatus(RecommendationFeedbackStatus.ACCEPTED);
        updated.setFeedbackComment("Great match");

        when(recommendationHistoryService.recordFeedback(any(), any(), any())).thenReturn(updated);

        RecommendationFeedbackRequest request = new RecommendationFeedbackRequest(
                RecommendationFeedbackStatus.ACCEPTED, "Great match"
        );

        ResponseEntity<RecommendationHistoryResponse> response = controller.recordFeedback(
                10L, request, authentication
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(updated);

        verify(recommendationHistoryService).recordFeedback(10L, request, 77L);
    }

    @Test
    @DisplayName("getRecommendationAnalytics delegates to recommendationAnalyticsService and returns 200 OK")
    void getRecommendationAnalyticsSuccess() {
        RecommendationAnalyticsResponse mockResponse = new RecommendationAnalyticsResponse();
        mockResponse.setTotalRecommendations(42L);
        mockResponse.setAcceptanceRate(75.0);

        when(recommendationAnalyticsService.getAnalytics(any(RecommendationAnalyticsFilter.class)))
                .thenReturn(mockResponse);

        ResponseEntity<RecommendationAnalyticsResponse> response = controller.getRecommendationAnalytics(
                "CANDIDATE_JOB_MATCH",
                RecommendationTargetType.JOB,
                10L,
                RecommendationSubjectType.CANDIDATE,
                20L,
                RecommendationFeedbackStatus.ACCEPTED,
                null,
                null
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockResponse);
        assertThat(response.getBody().getTotalRecommendations()).isEqualTo(42L);
        assertThat(response.getBody().getAcceptanceRate()).isEqualTo(75.0);

        verify(recommendationAnalyticsService).getAnalytics(any(RecommendationAnalyticsFilter.class));
    }

    @Test
    @DisplayName("getStrategyAnalytics delegates to recommendationAnalyticsService and returns 200 OK")
    void getStrategyAnalyticsSuccess() {
        RecommendationStrategyAnalytics strat = new RecommendationStrategyAnalytics("EMPLOYEE_TASK_MATCH");
        strat.setTotalRecommendations(15L);
        List<RecommendationStrategyAnalytics> list = List.of(strat);

        when(recommendationAnalyticsService.getStrategyAnalytics(any(RecommendationAnalyticsFilter.class)))
                .thenReturn(list);

        ResponseEntity<List<RecommendationStrategyAnalytics>> response = controller.getStrategyAnalytics(
                null, null, null, null, null, null, null, null
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).hasSize(1);
        assertThat(response.getBody().get(0).getStrategyName()).isEqualTo("EMPLOYEE_TASK_MATCH");

        verify(recommendationAnalyticsService).getStrategyAnalytics(any(RecommendationAnalyticsFilter.class));
    }

    @Test
    @DisplayName("getKnnCandidateRecommendationsForJob delegates to jobCandidateKnnRecommendationService and returns 200 OK")
    void getKnnCandidateRecommendationsSuccess() {
        JobCandidateKnnRankingResult mockResult = new JobCandidateKnnRankingResult(10L, 5, 20, "COSINE", List.of());
        when(jobCandidateKnnRecommendationService.rankCandidates(eq(10L), any(JobCandidateFeatureRequirements.class), eq(5)))
                .thenReturn(mockResult);

        ResponseEntity<JobCandidateKnnRankingResult> response = controller.getKnnCandidateRecommendationsForJob(
                10L, 5, List.of("Java:3", "Spring Boot:2"), 3, "Remote", List.of("backend", "aws")
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockResult);

        ArgumentCaptor<JobCandidateFeatureRequirements> reqCaptor =
                ArgumentCaptor.forClass(JobCandidateFeatureRequirements.class);
        verify(jobCandidateKnnRecommendationService).rankCandidates(eq(10L), reqCaptor.capture(), eq(5));

        JobCandidateFeatureRequirements capturedReq = reqCaptor.getValue();
        assertThat(capturedReq.getMinimumExperience()).isEqualTo(3);
        assertThat(capturedReq.getLocation()).isEqualTo("Remote");
        assertThat(capturedReq.getKeywords()).containsExactly("backend", "aws");
        assertThat(capturedReq.getRequiredSkills()).containsEntry("java", 3).containsEntry("spring boot", 2);
    }

    @Test
    @DisplayName("getKnnCandidateRecommendationsForJob defaults limit to 10 when null")
    void getKnnCandidateRecommendationsDefaultLimit() {
        JobCandidateKnnRankingResult mockResult = new JobCandidateKnnRankingResult(10L, 10, 10, "COSINE", List.of());
        when(jobCandidateKnnRecommendationService.rankCandidates(eq(10L), any(JobCandidateFeatureRequirements.class), eq(10)))
                .thenReturn(mockResult);

        ResponseEntity<JobCandidateKnnRankingResult> response = controller.getKnnCandidateRecommendationsForJob(
                10L, null, null, null, null, null
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockResult);

        verify(jobCandidateKnnRecommendationService).rankCandidates(eq(10L), any(JobCandidateFeatureRequirements.class), eq(10));
    }

    @Test
    @DisplayName("getKnnCandidateRecommendationsForJob rejects non-positive limit with IllegalArgumentException")
    void getKnnCandidateRecommendationsInvalidLimitThrows() {
        assertThatThrownBy(() -> controller.getKnnCandidateRecommendationsForJob(10L, 0, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Limit must be positive");

        assertThatThrownBy(() -> controller.getKnnCandidateRecommendationsForJob(10L, -1, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Limit must be positive");
    }

    @Test
    @DisplayName("getKnnCandidateRecommendationsForJob rejects negative minExperience with IllegalArgumentException")
    void getKnnCandidateRecommendationsNegativeMinExperienceThrows() {
        assertThatThrownBy(() -> controller.getKnnCandidateRecommendationsForJob(10L, 5, null, -1, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Minimum experience must be non-negative");
    }

    @Test
    @DisplayName("getKnnCandidateRecommendationsForJob throws IllegalStateException when service is null")
    void getKnnCandidateRecommendationsNullServiceThrows() {
        RecommendationController legacyController = new RecommendationController(
                recommendationService,
                recommendationHistoryService,
                userRepository,
                recommendationAnalyticsService,
                null,
                null,
                null,
                taskRepository
        );

        assertThatThrownBy(() -> legacyController.getKnnCandidateRecommendationsForJob(10L, 5, null, null, null, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("KNN recommendation service is not configured");
    }

    @Test
    @DisplayName("evaluateCandidateRecommendationsForJob delegates to candidateRecommendationEvaluationService and returns 200 OK")
    void evaluateCandidateRecommendationsSuccess() {
        com.taskmatch.recommendation.evaluation.CandidateRecommendationEvaluationResult mockResult =
                new com.taskmatch.recommendation.evaluation.CandidateRecommendationEvaluationResult(
                        10L, 5, 20, "CANDIDATE_JOB_MATCH", "CANDIDATE_JOB_KNN",
                        true, 5, 100.0, 0.0, 0.0, 0, 90.0, 90.0, 0.0, 1L, 1L, List.of(), null
                );

        when(candidateRecommendationEvaluationService.evaluateJobCandidateRecommendations(10L, 5))
                .thenReturn(mockResult);

        ResponseEntity<com.taskmatch.recommendation.evaluation.CandidateRecommendationEvaluationResult> response =
                controller.evaluateCandidateRecommendationsForJob(10L, 5);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockResult);

        verify(candidateRecommendationEvaluationService).evaluateJobCandidateRecommendations(10L, 5);
    }

    @Test
    @DisplayName("evaluateCandidateRecommendationsForJob defaults limit to 10 when null")
    void evaluateCandidateRecommendationsDefaultLimit() {
        com.taskmatch.recommendation.evaluation.CandidateRecommendationEvaluationResult mockResult =
                new com.taskmatch.recommendation.evaluation.CandidateRecommendationEvaluationResult(
                        10L, 10, 20, "CANDIDATE_JOB_MATCH", "CANDIDATE_JOB_KNN",
                        true, 10, 100.0, 0.0, 0.0, 0, 90.0, 90.0, 0.0, 1L, 1L, List.of(), null
                );

        when(candidateRecommendationEvaluationService.evaluateJobCandidateRecommendations(10L, 10))
                .thenReturn(mockResult);

        ResponseEntity<com.taskmatch.recommendation.evaluation.CandidateRecommendationEvaluationResult> response =
                controller.evaluateCandidateRecommendationsForJob(10L, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockResult);

        verify(candidateRecommendationEvaluationService).evaluateJobCandidateRecommendations(10L, 10);
    }

    @Test
    @DisplayName("evaluateCandidateRecommendationsForJob rejects non-positive limit with IllegalArgumentException")
    void evaluateCandidateRecommendationsInvalidLimitThrows() {
        assertThatThrownBy(() -> controller.evaluateCandidateRecommendationsForJob(10L, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Limit must be positive");

        assertThatThrownBy(() -> controller.evaluateCandidateRecommendationsForJob(10L, -2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Limit must be positive");
    }

    @Test
    @DisplayName("evaluateCandidateRecommendationsForJob throws IllegalStateException when service is null")
    void evaluateCandidateRecommendationsNullServiceThrows() {
        RecommendationController legacyController = new RecommendationController(
                recommendationService,
                recommendationHistoryService,
                userRepository,
                recommendationAnalyticsService,
                jobCandidateKnnRecommendationService,
                null,
                null,
                taskRepository
        );

        assertThatThrownBy(() -> legacyController.evaluateCandidateRecommendationsForJob(10L, 10))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Evaluation service is not configured");
    }

    @Test
    @DisplayName("getRecommendationReadiness delegates to readinessService with defaults")
    void getRecommendationReadinessDefaultSuccess() {
        com.taskmatch.recommendation.readiness.RecommendationStrategyReadinessResult mockResult =
                new com.taskmatch.recommendation.readiness.RecommendationStrategyReadinessResult(
                        "CANDIDATE_JOB_KNN", "CANDIDATE_JOB_MATCH",
                        com.taskmatch.recommendation.readiness.RecommendationStrategyReadinessStatus.READY,
                        com.taskmatch.recommendation.readiness.RecommendationProductionDecision.READY_FOR_CONTROLLED_PROMOTION_REVIEW,
                        15, 10, 8, 80.0, true, 2.0, 5,
                        List.of("MIN_EVALUATION_SAMPLE"), List.of(), java.time.LocalDateTime.now()
                );

        when(recommendationStrategyReadinessService.evaluateReadiness("CANDIDATE_JOB_KNN", null, 10))
                .thenReturn(mockResult);

        ResponseEntity<com.taskmatch.recommendation.readiness.RecommendationStrategyReadinessResult> response =
                controller.getRecommendationReadiness("CANDIDATE_JOB_KNN", null, 10);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockResult);

        verify(recommendationStrategyReadinessService).evaluateReadiness("CANDIDATE_JOB_KNN", null, 10);
    }

    @Test
    @DisplayName("getRecommendationReadiness delegates with explicit jobId and limit")
    void getRecommendationReadinessExplicitParams() {
        com.taskmatch.recommendation.readiness.RecommendationStrategyReadinessResult mockResult =
                new com.taskmatch.recommendation.readiness.RecommendationStrategyReadinessResult(
                        "CANDIDATE_JOB_KNN", "CANDIDATE_JOB_MATCH",
                        com.taskmatch.recommendation.readiness.RecommendationStrategyReadinessStatus.READY,
                        com.taskmatch.recommendation.readiness.RecommendationProductionDecision.READY_FOR_CONTROLLED_PROMOTION_REVIEW,
                        15, 5, 4, 80.0, true, 2.0, 5,
                        List.of("MIN_EVALUATION_SAMPLE"), List.of(), java.time.LocalDateTime.now()
                );

        when(recommendationStrategyReadinessService.evaluateReadiness("CANDIDATE_JOB_KNN", 42L, 5))
                .thenReturn(mockResult);

        ResponseEntity<com.taskmatch.recommendation.readiness.RecommendationStrategyReadinessResult> response =
                controller.getRecommendationReadiness("CANDIDATE_JOB_KNN", 42L, 5);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockResult);

        verify(recommendationStrategyReadinessService).evaluateReadiness("CANDIDATE_JOB_KNN", 42L, 5);
    }

    @Test
    @DisplayName("getRecommendationReadiness rejects non-positive limit with IllegalArgumentException")
    void getRecommendationReadinessInvalidLimitThrows() {
        assertThatThrownBy(() -> controller.getRecommendationReadiness("CANDIDATE_JOB_KNN", null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Limit must be positive");

        assertThatThrownBy(() -> controller.getRecommendationReadiness("CANDIDATE_JOB_KNN", null, -5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Limit must be positive");
    }

    @Test
    @DisplayName("getRecommendationReadiness throws IllegalStateException when service is null")
    void getRecommendationReadinessNullServiceThrows() {
        RecommendationController legacyController = new RecommendationController(
                recommendationService,
                recommendationHistoryService,
                userRepository,
                recommendationAnalyticsService,
                jobCandidateKnnRecommendationService,
                candidateRecommendationEvaluationService,
                null,
                taskRepository
        );

        assertThatThrownBy(() -> legacyController.getRecommendationReadiness("CANDIDATE_JOB_KNN", null, 10))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Readiness service is not configured");
    }

    // =========================================================================
    // Candidate-Facing Recommended Jobs Tests (Stage 12.7.4B)
    // =========================================================================

    @Test
    @DisplayName("getMyRecommendedJobs as authenticated CANDIDATE returns 200 OK and ranked jobs")
    void getMyRecommendedJobsSuccessAsCandidate() {
        User candidate = new User("cand@test.com", "hash", Role.CANDIDATE);
        candidate.setId(100L);

        when(authentication.getPrincipal()).thenReturn(candidate);

        CandidateJobRecommendationResult mockResult = new CandidateJobRecommendationResult(
                100L, 5, 2, "CANDIDATE_JOB_MATCH", List.of()
        );
        when(candidateJobRecommendationService.recommendJobsForCandidate(100L, 10))
                .thenReturn(mockResult);

        ResponseEntity<CandidateJobRecommendationResult> response =
                controller.getMyRecommendedJobs(10, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockResult);
        verify(candidateJobRecommendationService).recommendJobsForCandidate(100L, 10);
    }

    @Test
    @DisplayName("getMyRecommendedJobs derives candidate identity strictly from authentication principal")
    void getMyRecommendedJobsDerivesIdentityFromAuthentication() {
        User candidate = new User("cand2@test.com", "hash", Role.CANDIDATE);
        candidate.setId(250L);

        when(authentication.getPrincipal()).thenReturn(candidate);

        CandidateJobRecommendationResult mockResult = new CandidateJobRecommendationResult(
                250L, 2, 2, "CANDIDATE_JOB_MATCH", List.of()
        );
        when(candidateJobRecommendationService.recommendJobsForCandidate(250L, 5))
                .thenReturn(mockResult);

        ResponseEntity<CandidateJobRecommendationResult> response =
                controller.getMyRecommendedJobs(5, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(candidateJobRecommendationService).recommendJobsForCandidate(250L, 5);
    }

    @Test
    @DisplayName("getMyRecommendedJobs with null authentication throws AccessDeniedException")
    void getMyRecommendedJobsNullAuthenticationThrows() {
        assertThatThrownBy(() -> controller.getMyRecommendedJobs(10, null))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Authentication is required");
    }

    @Test
    @DisplayName("getMyRecommendedJobs as EMPLOYEE throws AccessDeniedException (403)")
    void getMyRecommendedJobsAsEmployeeThrows() {
        User employee = new User("emp@test.com", "hash", Role.EMPLOYEE);
        employee.setId(101L);

        when(authentication.getPrincipal()).thenReturn(employee);

        assertThatThrownBy(() -> controller.getMyRecommendedJobs(10, authentication))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("only CANDIDATE can access personalized recommended jobs");

        verify(candidateJobRecommendationService, never()).recommendJobsForCandidate(any(), any());
    }

    @Test
    @DisplayName("getMyRecommendedJobs as HR throws AccessDeniedException (403)")
    void getMyRecommendedJobsAsHrThrows() {
        User hr = new User("hr@test.com", "hash", Role.HR);
        hr.setId(102L);

        when(authentication.getPrincipal()).thenReturn(hr);

        assertThatThrownBy(() -> controller.getMyRecommendedJobs(10, authentication))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("only CANDIDATE can access personalized recommended jobs");

        verify(candidateJobRecommendationService, never()).recommendJobsForCandidate(any(), any());
    }

    @Test
    @DisplayName("getMyRecommendedJobs as MANAGER throws AccessDeniedException (403)")
    void getMyRecommendedJobsAsManagerThrows() {
        User manager = new User("mgr@test.com", "hash", Role.MANAGER);
        manager.setId(103L);

        when(authentication.getPrincipal()).thenReturn(manager);

        assertThatThrownBy(() -> controller.getMyRecommendedJobs(10, authentication))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("only CANDIDATE can access personalized recommended jobs");

        verify(candidateJobRecommendationService, never()).recommendJobsForCandidate(any(), any());
    }

    @Test
    @DisplayName("getMyRecommendedJobs as ADMIN throws AccessDeniedException (403)")
    void getMyRecommendedJobsAsAdminThrows() {
        User admin = new User("admin@test.com", "hash", Role.ADMIN);
        admin.setId(1L);

        when(authentication.getPrincipal()).thenReturn(admin);

        assertThatThrownBy(() -> controller.getMyRecommendedJobs(10, authentication))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("only CANDIDATE can access personalized recommended jobs");

        verify(candidateJobRecommendationService, never()).recommendJobsForCandidate(any(), any());
    }

    @Test
    @DisplayName("getMyRecommendedJobs rejects limits outside 1..50 with IllegalArgumentException")
    void getMyRecommendedJobsRejectsInvalidLimits() {
        assertThatThrownBy(() -> controller.getMyRecommendedJobs(0, authentication))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Limit must be between 1 and 50");

        assertThatThrownBy(() -> controller.getMyRecommendedJobs(-5, authentication))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Limit must be between 1 and 50");

        assertThatThrownBy(() -> controller.getMyRecommendedJobs(51, authentication))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Limit must be between 1 and 50");
    }

    @Test
    @DisplayName("getMyRecommendedJobs throws IllegalStateException when CandidateJobRecommendationService is not configured")
    void getMyRecommendedJobsNullServiceThrows() {
        RecommendationController legacyController = new RecommendationController(
                recommendationService,
                recommendationHistoryService,
                userRepository,
                recommendationAnalyticsService,
                jobCandidateKnnRecommendationService,
                candidateRecommendationEvaluationService,
                recommendationStrategyReadinessService,
                null, // null candidateJobRecommendationService
                taskRepository
        );

        User candidate = new User("cand@test.com", "hash", Role.CANDIDATE);
        candidate.setId(100L);
        when(authentication.getPrincipal()).thenReturn(candidate);

        assertThatThrownBy(() -> legacyController.getMyRecommendedJobs(10, authentication))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Candidate job recommendation service is not configured");
    }
}
