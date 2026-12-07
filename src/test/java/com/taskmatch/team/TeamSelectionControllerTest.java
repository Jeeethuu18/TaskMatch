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
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeamSelectionControllerTest {

    @Mock
    private TeamFormationService teamFormationService;

    @Mock
    private TeamCompositionService teamCompositionService;

    @Mock
    private TeamSelectionService teamSelectionService;

    private TeamFormationController controller;

    @BeforeEach
    void setUp() {
        controller = new TeamFormationController(teamFormationService, teamCompositionService, teamSelectionService);
    }

    @Test
    @DisplayName("selectTeam delegates to TeamSelectionService and returns 200 OK")
    void testSelectTeamSuccess() {
        TeamSelectionRequest req = new TeamSelectionRequest(10L, 2, Set.of(1L, 2L), null);
        TeamSelectionResult mockResult = new TeamSelectionResult(
                10L, 2, 2, TeamSelectionStatus.SELECTED, 92.5, 100.0, 2, 2, 0,
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                TeamWorkloadSummary.empty(), TeamAvailabilitySummary.empty(), 5, "Optimized"
        );
        when(teamSelectionService.selectTeam(any(TeamSelectionRequest.class))).thenReturn(mockResult);

        ResponseEntity<TeamSelectionResult> response = controller.selectTeam(10L, req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockResult);
        verify(teamSelectionService).selectTeam(req);
    }

    @Test
    @DisplayName("URL projectId takes precedence over body projectId in selectTeam")
    void testUrlProjectIdOverridesBody() {
        TeamSelectionRequest req = new TeamSelectionRequest(999L, 3);
        TeamSelectionResult mockResult = new TeamSelectionResult(
                55L, 3, 3, TeamSelectionStatus.EMPTY_REQUIREMENTS, 85.0, 100.0, 0, 0, 0,
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                TeamWorkloadSummary.empty(), TeamAvailabilitySummary.empty(), 1, "Optimized"
        );
        when(teamSelectionService.selectTeam(any(TeamSelectionRequest.class))).thenReturn(mockResult);

        ResponseEntity<TeamSelectionResult> response = controller.selectTeam(55L, req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(req.getProjectId()).isEqualTo(55L);
        verify(teamSelectionService).selectTeam(req);
    }

    @Test
    @DisplayName("selectTeam throws IllegalArgumentException when request is null")
    void testSelectTeamNullRequest() {
        assertThatThrownBy(() -> controller.selectTeam(1L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be null");
    }

    @Test
    @DisplayName("selectTeam throws IllegalStateException when service is not configured")
    void testSelectTeamServiceNotConfigured() {
        TeamFormationController noServiceController = new TeamFormationController(teamFormationService, teamCompositionService);
        TeamSelectionRequest req = new TeamSelectionRequest(1L, 2);

        assertThatThrownBy(() -> noServiceController.selectTeam(1L, req))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TeamSelectionService is not configured");
    }

    @Test
    @DisplayName("selectTeam preserves all request payload fields including proficiencies and budget")
    void testSelectTeamPreservesAllFields() {
        TeamSelectionRequest req = new TeamSelectionRequest(10L, 3, Set.of(101L), java.util.Map.of(101L, 4), 50);
        TeamSelectionResult mockResult = TeamSelectionResult.insufficientCandidates(10L, 3, 1, "Insufficient");
        when(teamSelectionService.selectTeam(any(TeamSelectionRequest.class))).thenReturn(mockResult);

        ResponseEntity<TeamSelectionResult> response = controller.selectTeam(10L, req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getSelectionStatus()).isEqualTo(TeamSelectionStatus.INSUFFICIENT_CANDIDATES);
        verify(teamSelectionService).selectTeam(req);
    }

    @Test
    @DisplayName("selectTeam returns NO_ELIGIBLE_EMPLOYEES outcome successfully")
    void testSelectTeamReturnsNoEligibleEmployees() {
        TeamSelectionRequest req = new TeamSelectionRequest(10L, 2);
        TeamSelectionResult mockResult = TeamSelectionResult.noEligibleEmployees(10L, 2, "No employees");
        when(teamSelectionService.selectTeam(any(TeamSelectionRequest.class))).thenReturn(mockResult);

        ResponseEntity<TeamSelectionResult> response = controller.selectTeam(10L, req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getSelectionStatus()).isEqualTo(TeamSelectionStatus.NO_ELIGIBLE_EMPLOYEES);
    }
}
