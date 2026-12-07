package com.taskmatch.task.controller;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.Project;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.dto.EmployeeTaskMatchResponse;
import com.taskmatch.task.dto.TaskSkillMatchResponse;
import com.taskmatch.task.service.TaskSkillMatchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Focused unit and authorization tests verifying object-level authorization,
 * project manager ownership, standalone task rejection, role enforcement,
 * and fail-closed security for {@link TaskSkillMatchController}.
 */
@ExtendWith(MockitoExtension.class)
class TaskSkillMatchControllerTest {

    @Mock
    private TaskSkillMatchService taskSkillMatchService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private Authentication authentication;

    private TaskSkillMatchController controller;

    private User managerA;
    private User managerB;
    private User adminUser;
    private User employeeUser;
    private User candidateUser;
    private User hrUser;

    private Project projectA;
    private Project projectB;

    private Task taskA;
    private Task taskB;
    private Task standaloneTask;

    @BeforeEach
    void setUp() {
        controller = new TaskSkillMatchController(taskSkillMatchService, userRepository, taskRepository);

        managerA = new User("manager.a@example.com", "hash", Role.MANAGER);
        managerA.setId(10L);

        managerB = new User("manager.b@example.com", "hash", Role.MANAGER);
        managerB.setId(20L);

        adminUser = new User("admin@example.com", "hash", Role.ADMIN);
        adminUser.setId(30L);

        employeeUser = new User("emp@example.com", "hash", Role.EMPLOYEE);
        employeeUser.setId(40L);

        candidateUser = new User("cand@example.com", "hash", Role.CANDIDATE);
        candidateUser.setId(50L);

        hrUser = new User("hr@example.com", "hash", Role.HR);
        hrUser.setId(60L);

        projectA = new Project("Project Alpha", "Description Alpha", managerA);
        projectA.setId(100L);

        projectB = new Project("Project Beta", "Description Beta", managerB);
        projectB.setId(200L);

        taskA = new Task("Task A", "Desc A", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.now().plusDays(5));
        taskA.setId(1000L);
        taskA.setProject(projectA);

        taskB = new Task("Task B", "Desc B", TaskStatus.TODO, TaskPriority.MEDIUM, 8, LocalDate.now().plusDays(3));
        taskB.setId(2000L);
        taskB.setProject(projectB);

        standaloneTask = new Task("Standalone Task", "No Project", TaskStatus.TODO, TaskPriority.LOW, 4, LocalDate.now().plusDays(2));
        standaloneTask.setId(3000L);
        standaloneTask.setProject(null);
    }

    private void mockAuth(User user) {
        when(authentication.getPrincipal()).thenReturn(user);
    }

    // =========================================================================
    // 1. Manager Authorization Scenarios
    // =========================================================================
    @Nested
    @DisplayName("1. Manager Object-Level Authorization Scenarios")
    class ManagerAuthorizationScenarios {

        @Test
        @DisplayName("Scenario 1: Manager A accessing task in Manager A's project -> 200 OK")
        void managerCanAccessOwnProjectTask() {
            mockAuth(managerA);
            when(taskRepository.findById(1000L)).thenReturn(Optional.of(taskA));

            TaskSkillMatchResponse mockResponse = new TaskSkillMatchResponse(
                    1000L, "Task A", 40L, "emp@example.com", 2, 2, 0, 0, 100.0, true, Collections.emptyList()
            );
            when(taskSkillMatchService.assessMatch(1000L, 40L)).thenReturn(mockResponse);

            ResponseEntity<TaskSkillMatchResponse> response = controller.getEmployeeTaskMatch(1000L, 40L, authentication);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getTaskId()).isEqualTo(1000L);
            verify(taskSkillMatchService).assessMatch(1000L, 40L);
        }

        @Test
        @DisplayName("Scenario 2: Manager A accessing task in Manager B's project -> 403 AccessDeniedException")
        void managerDeniedAccessToOtherManagerProjectTask() {
            mockAuth(managerA);
            when(taskRepository.findById(2000L)).thenReturn(Optional.of(taskB));

            assertThatThrownBy(() -> controller.getEmployeeTaskMatch(2000L, 40L, authentication))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("You are not authorized to access task-skill matches for this task");

            verify(taskSkillMatchService, never()).assessMatch(any(), any());
        }

        @Test
        @DisplayName("Scenario 3: Manager A accessing standalone task -> 403 AccessDeniedException")
        void managerDeniedAccessToStandaloneTask() {
            mockAuth(managerA);
            when(taskRepository.findById(3000L)).thenReturn(Optional.of(standaloneTask));

            assertThatThrownBy(() -> controller.getEmployeeTaskMatch(3000L, 40L, authentication))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("You are not authorized to access task-skill matches for this task");

            verify(taskSkillMatchService, never()).assessMatch(any(), any());
        }

        @Test
        @DisplayName("Scenario 4: Manager A accessing employee matches for Manager B's task -> 403 AccessDeniedException")
        void managerDeniedMatchingEmployeesForOtherManagerTask() {
            mockAuth(managerA);
            when(taskRepository.findById(2000L)).thenReturn(Optional.of(taskB));

            assertThatThrownBy(() -> controller.getMatchingEmployees(2000L, null, false, authentication))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("You are not authorized to access task-skill matches for this task");

            verify(taskSkillMatchService, never()).findMatchingEmployees(any(), any(), any());
        }

        @Test
        @DisplayName("Scenario 5: Manager A querying employee matching tasks -> scoped strictly to Manager A's projects")
        void managerQueryingEmployeeMatchingTasksScopedToOwnProjects() {
            mockAuth(managerA);

            EmployeeTaskMatchResponse mockMatch = new EmployeeTaskMatchResponse(
                    1000L, "Task A", "Desc A", TaskStatus.TODO, TaskPriority.HIGH,
                    LocalDate.now().plusDays(5), 10, false, 40L, "emp@example.com",
                    2, 2, 0, 0, 100.0, true, Collections.emptyList()
            );
            when(taskSkillMatchService.findMatchingTasksForEmployee(
                    eq(40L), eq(10L), eq(null), eq(null), eq(false), eq(null), eq(false)
            )).thenReturn(List.of(mockMatch));

            ResponseEntity<List<EmployeeTaskMatchResponse>> response = controller.getEmployeeMatchingTasks(
                    40L, null, null, false, null, false, authentication
            );

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).hasSize(1);
            assertThat(response.getBody().get(0).getTaskId()).isEqualTo(1000L);

            // Verifies the manager ID was passed as scopedManagerId (10L), not null!
            verify(taskSkillMatchService).findMatchingTasksForEmployee(40L, 10L, null, null, false, null, false);
        }

        @Test
        @DisplayName("Scenario 6: Manipulated task IDs cannot bypass authorization")
        void manipulatedTaskIdCannotBypassAuthorization() {
            mockAuth(managerA);
            when(taskRepository.findById(9999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> controller.getEmployeeTaskMatch(9999L, 40L, authentication))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Task not found with ID: 9999");

            verify(taskSkillMatchService, never()).assessMatch(any(), any());
        }

        @Test
        @DisplayName("Scenario 7: Non-existent task returns 404 ResourceNotFoundException")
        void nonExistentTaskReturns404() {
            mockAuth(managerA);
            when(taskRepository.findById(9999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> controller.getMatchingEmployees(9999L, null, false, authentication))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Task not found with ID: 9999");

            verify(taskSkillMatchService, never()).findMatchingEmployees(any(), any(), any());
        }
    }

    // =========================================================================
    // 2. Admin Authorization Scenarios
    // =========================================================================
    @Nested
    @DisplayName("2. Admin Authorization Scenarios")
    class AdminAuthorizationScenarios {

        @Test
        @DisplayName("Scenario 8: ADMIN can access task in any project -> 200 OK")
        void adminCanAccessAnyProjectTask() {
            mockAuth(adminUser);
            when(taskRepository.findById(2000L)).thenReturn(Optional.of(taskB));

            TaskSkillMatchResponse mockResponse = new TaskSkillMatchResponse(
                    2000L, "Task B", 40L, "emp@example.com", 2, 2, 0, 0, 100.0, true, Collections.emptyList()
            );
            when(taskSkillMatchService.assessMatch(2000L, 40L)).thenReturn(mockResponse);

            ResponseEntity<TaskSkillMatchResponse> response = controller.getEmployeeTaskMatch(2000L, 40L, authentication);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            verify(taskSkillMatchService).assessMatch(2000L, 40L);
        }

        @Test
        @DisplayName("Scenario 9: ADMIN can access standalone tasks -> 200 OK")
        void adminCanAccessStandaloneTask() {
            mockAuth(adminUser);
            when(taskRepository.findById(3000L)).thenReturn(Optional.of(standaloneTask));

            TaskSkillMatchResponse mockResponse = new TaskSkillMatchResponse(
                    3000L, "Standalone Task", 40L, "emp@example.com", 1, 1, 0, 0, 100.0, true, Collections.emptyList()
            );
            when(taskSkillMatchService.assessMatch(3000L, 40L)).thenReturn(mockResponse);

            ResponseEntity<TaskSkillMatchResponse> response = controller.getEmployeeTaskMatch(3000L, 40L, authentication);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            verify(taskSkillMatchService).assessMatch(3000L, 40L);
        }

        @Test
        @DisplayName("Scenario 10: ADMIN retains global employee-task matching behavior (scopedManagerId is null)")
        void adminRetainsGlobalEmployeeTaskMatching() {
            mockAuth(adminUser);

            when(taskSkillMatchService.findMatchingTasksForEmployee(
                    eq(40L), eq(null), eq(null), eq(null), eq(false), eq(null), eq(false)
            )).thenReturn(Collections.emptyList());

            ResponseEntity<List<EmployeeTaskMatchResponse>> response = controller.getEmployeeMatchingTasks(
                    40L, null, null, false, null, false, authentication
            );

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            // Verifies scopedManagerId was null for ADMIN
            verify(taskSkillMatchService).findMatchingTasksForEmployee(40L, null, null, null, false, null, false);
        }
    }

    // =========================================================================
    // 3. Other Roles Rejection Scenarios
    // =========================================================================
    @Nested
    @DisplayName("3. Other Roles Denial Scenarios")
    class OtherRolesDenialScenarios {

        @Test
        @DisplayName("Scenario 11: Anonymous (null authentication) -> AccessDeniedException")
        void anonymousAccessDenied() {
            assertThatThrownBy(() -> controller.getEmployeeTaskMatch(1000L, 40L, null))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Authentication is required");

            verify(taskSkillMatchService, never()).assessMatch(any(), any());
        }

        @Test
        @DisplayName("Scenario 12: CANDIDATE denied access to manager endpoints -> 403 AccessDeniedException")
        void candidateDeniedAccessToManagerEndpoints() {
            mockAuth(candidateUser);
            when(taskRepository.findById(1000L)).thenReturn(Optional.of(taskA));

            assertThatThrownBy(() -> controller.getEmployeeTaskMatch(1000L, 40L, authentication))
                    .isInstanceOf(AccessDeniedException.class);

            verify(taskSkillMatchService, never()).assessMatch(any(), any());
        }

        @Test
        @DisplayName("Scenario 13: EMPLOYEE denied access to manager endpoints -> 403 AccessDeniedException")
        void employeeDeniedAccessToManagerEndpoints() {
            mockAuth(employeeUser);
            when(taskRepository.findById(1000L)).thenReturn(Optional.of(taskA));

            assertThatThrownBy(() -> controller.getMatchingEmployees(1000L, null, false, authentication))
                    .isInstanceOf(AccessDeniedException.class);

            verify(taskSkillMatchService, never()).findMatchingEmployees(any(), any(), any());
        }

        @Test
        @DisplayName("Scenario 14: HR denied access to manager task matching -> 403 AccessDeniedException")
        void hrDeniedAccessToManagerMatchingEndpoints() {
            mockAuth(hrUser);
            when(taskRepository.findById(1000L)).thenReturn(Optional.of(taskA));

            assertThatThrownBy(() -> controller.getEmployeeTaskMatch(1000L, 40L, authentication))
                    .isInstanceOf(AccessDeniedException.class);

            verify(taskSkillMatchService, never()).assessMatch(any(), any());
        }
    }

    // =========================================================================
    // 4. Employee Endpoint Scenarios
    // =========================================================================
    @Nested
    @DisplayName("4. Employee Endpoint Scenarios")
    class EmployeeEndpointScenarios {

        @Test
        @DisplayName("Scenario 15: Employee identity is derived strictly from authenticated principal")
        void employeeIdentityDerivedFromPrincipal() {
            mockAuth(employeeUser);
            when(taskRepository.existsById(1000L)).thenReturn(true);

            TaskSkillMatchResponse mockResponse = new TaskSkillMatchResponse(
                    1000L, "Task A", 40L, "emp@example.com", 2, 2, 0, 0, 100.0, true, Collections.emptyList()
            );
            when(taskSkillMatchService.assessMatch(1000L, 40L)).thenReturn(mockResponse);

            ResponseEntity<TaskSkillMatchResponse> response = controller.getMyTaskMatch(1000L, authentication);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().getEmployeeId()).isEqualTo(40L);
            verify(taskSkillMatchService).assessMatch(1000L, 40L);
        }

        @Test
        @DisplayName("Scenario 16: Non-employee (e.g. MANAGER) calling getMyTaskMatch receives 403 AccessDeniedException")
        void nonEmployeeCannotInvokeMyTaskMatch() {
            mockAuth(managerA);

            assertThatThrownBy(() -> controller.getMyTaskMatch(1000L, authentication))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("only EMPLOYEE can access personal task match");

            verify(taskSkillMatchService, never()).assessMatch(any(), any());
        }

        @Test
        @DisplayName("Scenario 17: Employee accessing non-existent task returns 404 ResourceNotFoundException")
        void employeeAccessingNonExistentTaskReturns404() {
            mockAuth(employeeUser);
            when(taskRepository.existsById(9999L)).thenReturn(false);

            assertThatThrownBy(() -> controller.getMyTaskMatch(9999L, authentication))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Task not found with ID: 9999");

            verify(taskSkillMatchService, never()).assessMatch(any(), any());
        }

        @Test
        @DisplayName("Scenario 18: Existing legitimate organization-wide task discovery remains functional for employee")
        void employeeLegitimateTaskDiscoveryRemainsFunctional() {
            mockAuth(employeeUser);

            EmployeeTaskMatchResponse match = new EmployeeTaskMatchResponse(
                    1000L, "Task A", "Desc A", TaskStatus.TODO, TaskPriority.HIGH,
                    LocalDate.now().plusDays(5), 10, false, 40L, "emp@example.com",
                    2, 2, 0, 0, 100.0, true, Collections.emptyList()
            );
            when(taskSkillMatchService.findMatchingTasksForEmployee(40L, null, null, false, null, false))
                    .thenReturn(List.of(match));

            ResponseEntity<List<EmployeeTaskMatchResponse>> response = controller.getMyMatchingTasks(
                    authentication, null, null, false, null, false
            );

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).hasSize(1);
            assertThat(response.getBody().get(0).getTaskId()).isEqualTo(1000L);
            verify(taskSkillMatchService).findMatchingTasksForEmployee(40L, null, null, false, null, false);
        }
    }

    // =========================================================================
    // 5. Fail-Closed Downstream Invocation Safety
    // =========================================================================
    @Nested
    @DisplayName("5. Fail-Closed Downstream Invocation Safety")
    class DownstreamSafetyScenarios {

        @Test
        @DisplayName("Scenario 22: Rejected authorization requests do not invoke downstream matching operations")
        void rejectedRequestsDoNotInvokeDownstreamService() {
            mockAuth(managerA);
            when(taskRepository.findById(2000L)).thenReturn(Optional.of(taskB));

            assertThatThrownBy(() -> controller.getEmployeeTaskMatch(2000L, 40L, authentication))
                    .isInstanceOf(AccessDeniedException.class);

            assertThatThrownBy(() -> controller.getMatchingEmployees(2000L, null, false, authentication))
                    .isInstanceOf(AccessDeniedException.class);

            verify(taskSkillMatchService, never()).assessMatch(any(), any());
            verify(taskSkillMatchService, never()).findMatchingEmployees(any(), any(), any());
        }
    }
}
