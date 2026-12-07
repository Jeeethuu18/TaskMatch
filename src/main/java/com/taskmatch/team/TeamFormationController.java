package com.taskmatch.team;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;

/**
 * REST controller exposing endpoints to evaluate project team formation readiness,
 * inspect eligible candidate pools, and optimize team selection.
 * Enforces authenticated project ownership for MANAGER operations and system-wide ADMIN access.
 */
@RestController
@RequestMapping("/api/projects/{projectId}/team-formation")
public class TeamFormationController {

    private final TeamFormationService teamFormationService;
    private final TeamCompositionService teamCompositionService;
    private final TeamSelectionService teamSelectionService;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;

    @Autowired
    public TeamFormationController(TeamFormationService teamFormationService,
                                   @Autowired(required = false) TeamCompositionService teamCompositionService,
                                   @Autowired(required = false) TeamSelectionService teamSelectionService,
                                   @Autowired(required = false) ProjectRepository projectRepository,
                                   @Autowired(required = false) UserRepository userRepository) {
        this.teamFormationService = Objects.requireNonNull(teamFormationService, "teamFormationService cannot be null");
        this.teamCompositionService = teamCompositionService;
        this.teamSelectionService = teamSelectionService;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
    }

    public TeamFormationController(TeamFormationService teamFormationService,
                                   TeamCompositionService teamCompositionService,
                                   TeamSelectionService teamSelectionService) {
        this(teamFormationService, teamCompositionService, teamSelectionService, null, null);
    }

    public TeamFormationController(TeamFormationService teamFormationService,
                                   TeamCompositionService teamCompositionService) {
        this(teamFormationService, teamCompositionService, null, null, null);
    }

    public TeamFormationController(TeamFormationService teamFormationService) {
        this(teamFormationService, null, null, null, null);
    }

    private User getAuthenticatedUser(Authentication authentication) {
        if (authentication == null) {
            throw new AccessDeniedException("Authentication is required");
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof User user) {
            return user;
        }
        String email;
        if (principal instanceof org.springframework.security.core.userdetails.UserDetails userDetails) {
            email = userDetails.getUsername();
        } else if (principal instanceof String emailStr) {
            email = emailStr;
        } else {
            email = authentication.getName();
        }
        if (email == null) {
            throw new AccessDeniedException("Authentication principal name is null");
        }
        if (userRepository == null) {
            throw new IllegalStateException("UserRepository not configured for authentication");
        }
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new AccessDeniedException("Authenticated user not found: " + email));
    }

    private void enforceProjectOwnership(Long projectId, Authentication authentication) {
        if (projectRepository == null || userRepository == null) {
            throw new IllegalStateException("Security repositories not configured for project ownership enforcement");
        }
        if (authentication == null) {
            throw new AccessDeniedException("Authentication is required");
        }
        User user = getAuthenticatedUser(authentication);
        if (user == null) {
            throw new AccessDeniedException("Authenticated user could not be determined");
        }
        if (user.getRole() == Role.ADMIN) {
            if (!projectRepository.existsById(projectId)) {
                throw new ResourceNotFoundException("Project not found with ID: " + projectId);
            }
            return;
        }
        if (user.getRole() == Role.MANAGER) {
            Project project = projectRepository.findById(projectId)
                    .orElseThrow(() -> new ResourceNotFoundException("Project not found with ID: " + projectId));
            if (project.getManager() == null || !project.getManager().getId().equals(user.getId())) {
                throw new AccessDeniedException("You are not authorized to manage team formation for this project");
            }
            return;
        }
        throw new AccessDeniedException("Access denied: only MANAGER or ADMIN can access team formation");
    }

    /**
     * Evaluates potential team formations against project requirements, skills, experience, and workload.
     * The URL projectId is authoritative and overrides any body projectId.
     */
    @PostMapping("/evaluate")
    public ResponseEntity<TeamFormationEvaluation> evaluateTeamFormation(
            @PathVariable Long projectId,
            @RequestBody TeamFormationRequest request,
            Authentication authentication) {
        enforceProjectOwnership(projectId, authentication);
        return evaluateTeamFormation(projectId, request);
    }

    public ResponseEntity<TeamFormationEvaluation> evaluateTeamFormation(
            Long projectId,
            TeamFormationRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Team formation request cannot be null");
        }
        request.setProjectId(projectId);
        TeamFormationEvaluation evaluation = teamFormationService.evaluateTeamFormation(request);
        return ResponseEntity.ok(evaluation);
    }

    /**
     * Retrieves eligible employee candidate snapshots for a project.
     */
    @GetMapping("/candidates")
    public ResponseEntity<List<TeamFormationCandidate>> getEligibleCandidates(
            @PathVariable Long projectId,
            Authentication authentication) {
        enforceProjectOwnership(projectId, authentication);
        return getEligibleCandidates(projectId);
    }

    public ResponseEntity<List<TeamFormationCandidate>> getEligibleCandidates(
            Long projectId) {
        List<TeamFormationCandidate> candidates = teamFormationService.getEligibleCandidates(projectId);
        return ResponseEntity.ok(candidates);
    }

    /**
     * Evaluates team-level composition, collective skill coverage, and workload context
     * for a proposed set of employees on a project.
     */
    @PostMapping("/composition")
    public ResponseEntity<TeamCompositionEvaluation> evaluateComposition(
            @PathVariable Long projectId,
            @RequestBody TeamCompositionRequest request,
            Authentication authentication) {
        enforceProjectOwnership(projectId, authentication);
        return evaluateComposition(projectId, request);
    }

    public ResponseEntity<TeamCompositionEvaluation> evaluateComposition(
            Long projectId,
            TeamCompositionRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Team composition request cannot be null");
        }
        if (teamCompositionService == null) {
            throw new IllegalStateException("TeamCompositionService is not configured");
        }
        request.setProjectId(projectId);
        TeamCompositionEvaluation evaluation = teamCompositionService.evaluateComposition(request);
        return ResponseEntity.ok(evaluation);
    }

    /**
     * Selects and optimizes an explainable project team balancing skill coverage,
     * workload capacity, and employee availability.
     */
    @PostMapping("/select")
    public ResponseEntity<TeamSelectionResult> selectTeam(
            @PathVariable Long projectId,
            @RequestBody TeamSelectionRequest request,
            Authentication authentication) {
        enforceProjectOwnership(projectId, authentication);
        return selectTeam(projectId, request);
    }

    public ResponseEntity<TeamSelectionResult> selectTeam(
            Long projectId,
            TeamSelectionRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Team selection request cannot be null");
        }
        if (teamSelectionService == null) {
            throw new IllegalStateException("TeamSelectionService is not configured");
        }
        request.setProjectId(projectId);
        TeamSelectionResult result = teamSelectionService.selectTeam(request);
        return ResponseEntity.ok(result);
    }
}
