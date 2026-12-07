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
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeamFormationControllerTest {

    @Mock
    private TeamFormationService teamFormationService;

    private TeamFormationController controller;

    @BeforeEach
    void setUp() {
        controller = new TeamFormationController(teamFormationService);
    }

    @Test
    @DisplayName("evaluateTeamFormation delegates to service and returns 200 OK")
    void testEvaluateTeamFormationSuccess() {
        TeamFormationRequest req = new TeamFormationRequest(
                100L, Set.of(101L), Map.of(101L, 3), 2.0, 3
        );
        TeamFormationEvaluation mockEval = new TeamFormationEvaluation(
                100L, 2, 3, false, 1, 1, 100.0, 3.5, 45.0, Collections.emptyList()
        );
        when(teamFormationService.evaluateTeamFormation(any(TeamFormationRequest.class))).thenReturn(mockEval);

        ResponseEntity<TeamFormationEvaluation> response = controller.evaluateTeamFormation(100L, req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockEval);
        verify(teamFormationService).evaluateTeamFormation(req);
    }

    @Test
    @DisplayName("URL projectId is authoritative and overrides body projectId")
    void testUrlProjectIdOverridesBody() {
        TeamFormationRequest req = new TeamFormationRequest(
                999L, Set.of(), Map.of(), null, null
        );
        TeamFormationEvaluation mockEval = new TeamFormationEvaluation(
                100L, 0, 0, false, 0, 0, 100.0, 0.0, 0.0, Collections.emptyList()
        );
        when(teamFormationService.evaluateTeamFormation(any(TeamFormationRequest.class))).thenReturn(mockEval);

        controller.evaluateTeamFormation(100L, req);

        assertThat(req.getProjectId()).isEqualTo(100L);
    }

    @Test
    @DisplayName("Null request body throws IllegalArgumentException")
    void testNullRequestBodyThrows() {
        assertThatThrownBy(() -> controller.evaluateTeamFormation(100L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Team formation request cannot be null");
    }

    @Test
    @DisplayName("getEligibleCandidates delegates to service and returns 200 OK")
    void testGetEligibleCandidates() {
        when(teamFormationService.getEligibleCandidates(100L)).thenReturn(Collections.emptyList());

        ResponseEntity<List<TeamFormationCandidate>> response = controller.getEligibleCandidates(100L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEmpty();
        verify(teamFormationService).getEligibleCandidates(100L);
    }
}
