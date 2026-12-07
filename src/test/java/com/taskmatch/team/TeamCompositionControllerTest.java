package com.taskmatch.team;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeamCompositionControllerTest {

    @Mock
    private TeamFormationService teamFormationService;

    @Mock
    private TeamCompositionService teamCompositionService;

    private TeamFormationController controller;

    @BeforeEach
    void setUp() {
        controller = new TeamFormationController(teamFormationService, teamCompositionService);
    }

    @Test
    @DisplayName("evaluateComposition delegates to service and returns 200 OK")
    void testEvaluateCompositionSuccess() {
        TeamCompositionRequest req = new TeamCompositionRequest(10L, List.of(101L, 102L), 2);
        TeamCompositionEvaluation mockEval = new TeamCompositionEvaluation(
                10L, 2, 2, 2, true, 2, 2, 0, 100.0, TeamCompositionStatus.COMPLETE,
                List.of("Java"), Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                List.of(101L, 102L), List.of(101L, 102L), Collections.emptyList(), "Summary"
        );
        when(teamCompositionService.evaluateComposition(any(TeamCompositionRequest.class))).thenReturn(mockEval);

        ResponseEntity<TeamCompositionEvaluation> response = controller.evaluateComposition(10L, req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockEval);
        verify(teamCompositionService).evaluateComposition(req);
    }

    @Test
    @DisplayName("URL projectId takes precedence over body projectId in evaluateComposition")
    void testUrlProjectIdOverridesBody() {
        TeamCompositionRequest req = new TeamCompositionRequest(999L, List.of(101L));
        TeamCompositionEvaluation mockEval = new TeamCompositionEvaluation(
                55L, 1, 1, 1, true, 0, 0, 0, 100.0, TeamCompositionStatus.EMPTY_REQUIREMENTS,
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                List.of(101L), List.of(101L), Collections.emptyList(), "Summary"
        );
        when(teamCompositionService.evaluateComposition(any(TeamCompositionRequest.class))).thenReturn(mockEval);

        controller.evaluateComposition(55L, req);

        assertThat(req.getProjectId()).isEqualTo(55L);
        verify(teamCompositionService).evaluateComposition(req);
    }

    @Test
    @DisplayName("Null request throws IllegalArgumentException")
    void testNullRequestThrows() {
        assertThatThrownBy(() -> controller.evaluateComposition(10L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Team composition request cannot be null");
    }

    @Test
    @DisplayName("Unconfigured composition service throws IllegalStateException")
    void testUnconfiguredServiceThrows() {
        TeamFormationController singleArgController = new TeamFormationController(teamFormationService);
        TeamCompositionRequest req = new TeamCompositionRequest(10L, List.of(101L));

        assertThatThrownBy(() -> singleArgController.evaluateComposition(10L, req))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TeamCompositionService is not configured");
    }
}
