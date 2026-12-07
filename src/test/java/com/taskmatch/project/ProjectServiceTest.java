package com.taskmatch.project;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.dto.ManagerDashboardSummaryResponse;
import com.taskmatch.project.dto.ProjectCreateRequest;
import com.taskmatch.project.dto.ProjectResponse;
import com.taskmatch.project.dto.ProjectStatusUpdateRequest;
import com.taskmatch.project.dto.ProjectUpdateRequest;
import com.taskmatch.project.dto.ProjectOperationalViewResponse;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProjectMembershipRepository projectMembershipRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskAssignmentRepository taskAssignmentRepository;

    @InjectMocks
    private ProjectService projectService;

    private User managerUser;
    private User hrUser;
    private User adminUser;
    private User employeeUser;
    private User candidateUser;

    @BeforeEach
    void setUp() {
        managerUser = createUser(1L, "manager@example.com", Role.MANAGER);
        hrUser = createUser(2L, "hr@example.com", Role.HR);
        adminUser = createUser(3L, "admin@example.com", Role.ADMIN);
        employeeUser = createUser(4L, "employee@example.com", Role.EMPLOYEE);
        candidateUser = createUser(5L, "candidate@example.com", Role.CANDIDATE);
    }

    private User createUser(Long id, String email, Role role) {
        User user = new User(email, "hashedPassword", role);
        user.setId(id);
        return user;
    }

    private Project createProject(Long id, String name, User manager, ProjectStatus status) {
        Project project = new Project(name, "Description for " + name, manager, status, null, null);
        project.setId(id);
        setTimestamp(project, "createdAt", LocalDateTime.now().minusDays(1));
        setTimestamp(project, "updatedAt", LocalDateTime.now());
        return project;
    }

    private void setTimestamp(Object target, String fieldName, LocalDateTime value) {
        try {
            Field field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Nested
    @DisplayName("createProject Tests")
    class CreateProjectTests {

        @Test
        @DisplayName("Should create project successfully with valid inputs and default PLANNING status")
        void shouldCreateProjectSuccessfully() {
            ProjectCreateRequest request = new ProjectCreateRequest(
                    "Cloud Platform",
                    "Enterprise cloud migration initiative",
                    managerUser.getId(),
                    LocalDate.of(2026, 11, 1),
                    LocalDate.of(2027, 4, 30)
            );

            when(userRepository.findById(managerUser.getId())).thenReturn(Optional.of(managerUser));
            when(projectRepository.save(any(Project.class))).thenAnswer(invocation -> {
                Project p = invocation.getArgument(0);
                p.setId(10L);
                setTimestamp(p, "createdAt", LocalDateTime.now());
                setTimestamp(p, "updatedAt", LocalDateTime.now());
                return p;
            });

            ProjectResponse response = projectService.createProject(request);

            assertThat(response).isNotNull();
            assertThat(response.getId()).isEqualTo(10L);
            assertThat(response.getName()).isEqualTo("Cloud Platform");
            assertThat(response.getDescription()).isEqualTo("Enterprise cloud migration initiative");
            assertThat(response.getStatus()).isEqualTo(ProjectStatus.PLANNING);
            assertThat(response.getManagerId()).isEqualTo(managerUser.getId());
            assertThat(response.getManagerEmail()).isEqualTo(managerUser.getEmail());
            assertThat(response.getStartDate()).isEqualTo(LocalDate.of(2026, 11, 1));
            assertThat(response.getTargetEndDate()).isEqualTo(LocalDate.of(2027, 4, 30));

            verify(projectRepository).save(any(Project.class));
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when manager does not exist")
        void shouldThrowWhenManagerNotFound() {
            ProjectCreateRequest request = new ProjectCreateRequest("Test", "Desc", 999L);
            when(userRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> projectService.createProject(request))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Manager not found with id: 999");

            verify(projectRepository, never()).save(any(Project.class));
        }

        @Test
        @DisplayName("Should reject EMPLOYEE as project manager")
        void shouldRejectEmployeeAsManager() {
            ProjectCreateRequest request = new ProjectCreateRequest("Test", "Desc", employeeUser.getId());
            when(userRepository.findById(employeeUser.getId())).thenReturn(Optional.of(employeeUser));

            assertThatThrownBy(() -> projectService.createProject(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("MANAGER, HR, or ADMIN role");

            verify(projectRepository, never()).save(any(Project.class));
        }

        @Test
        @DisplayName("Should reject CANDIDATE as project manager")
        void shouldRejectCandidateAsManager() {
            ProjectCreateRequest request = new ProjectCreateRequest("Test", "Desc", candidateUser.getId());
            when(userRepository.findById(candidateUser.getId())).thenReturn(Optional.of(candidateUser));

            assertThatThrownBy(() -> projectService.createProject(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("MANAGER, HR, or ADMIN role");

            verify(projectRepository, never()).save(any(Project.class));
        }

        @Test
        @DisplayName("Should accept HR user as project manager")
        void shouldAcceptHrAsManager() {
            ProjectCreateRequest request = new ProjectCreateRequest("HR Project", "Desc", hrUser.getId());
            when(userRepository.findById(hrUser.getId())).thenReturn(Optional.of(hrUser));
            when(projectRepository.save(any(Project.class))).thenAnswer(inv -> {
                Project p = inv.getArgument(0);
                p.setId(11L);
                return p;
            });

            ProjectResponse response = projectService.createProject(request);
            assertThat(response.getManagerId()).isEqualTo(hrUser.getId());
        }

        @Test
        @DisplayName("Should accept ADMIN user as project manager")
        void shouldAcceptAdminAsManager() {
            ProjectCreateRequest request = new ProjectCreateRequest("Admin Project", "Desc", adminUser.getId());
            when(userRepository.findById(adminUser.getId())).thenReturn(Optional.of(adminUser));
            when(projectRepository.save(any(Project.class))).thenAnswer(inv -> {
                Project p = inv.getArgument(0);
                p.setId(12L);
                return p;
            });

            ProjectResponse response = projectService.createProject(request);
            assertThat(response.getManagerId()).isEqualTo(adminUser.getId());
        }

        @Test
        @DisplayName("Should reject invalid date range where targetEndDate is before startDate")
        void shouldRejectInvalidDateRange() {
            ProjectCreateRequest request = new ProjectCreateRequest(
                    "Invalid Dates",
                    "Desc",
                    managerUser.getId(),
                    LocalDate.of(2027, 1, 1),
                    LocalDate.of(2026, 1, 1)
            );
            when(userRepository.findById(managerUser.getId())).thenReturn(Optional.of(managerUser));

            assertThatThrownBy(() -> projectService.createProject(request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Target end date must be on or after start date");

            verify(projectRepository, never()).save(any(Project.class));
        }

        @Test
        @DisplayName("Should reject null or blank project name")
        void shouldRejectBlankName() {
            ProjectCreateRequest nullNameReq = new ProjectCreateRequest(null, "Desc", managerUser.getId());
            assertThatThrownBy(() -> projectService.createProject(nullNameReq))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Project name must not be blank");

            ProjectCreateRequest blankNameReq = new ProjectCreateRequest("   ", "Desc", managerUser.getId());
            assertThatThrownBy(() -> projectService.createProject(blankNameReq))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Project name must not be blank");
        }

        @Test
        @DisplayName("Should reject project name exceeding 150 characters")
        void shouldRejectNameExceeding150Chars() {
            ProjectCreateRequest longNameReq = new ProjectCreateRequest("A".repeat(151), "Desc", managerUser.getId());
            assertThatThrownBy(() -> projectService.createProject(longNameReq))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("must not exceed 150 characters");
        }

        @Test
        @DisplayName("Should reject null manager ID")
        void shouldRejectNullManagerId() {
            ProjectCreateRequest nullMgrReq = new ProjectCreateRequest("Valid Name", "Desc", null);
            assertThatThrownBy(() -> projectService.createProject(nullMgrReq))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Manager ID must not be null");
        }
    }

    @Nested
    @DisplayName("getProject Tests")
    class GetProjectTests {

        @Test
        @DisplayName("Should retrieve project by ID")
        void shouldGetProjectById() {
            Project project = createProject(1L, "Search Project", managerUser, ProjectStatus.PLANNING);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(project));

            ProjectResponse response = projectService.getProjectById(1L);

            assertThat(response).isNotNull();
            assertThat(response.getId()).isEqualTo(1L);
            assertThat(response.getName()).isEqualTo("Search Project");
            assertThat(response.getManagerEmail()).isEqualTo(managerUser.getEmail());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException for nonexistent project ID")
        void shouldThrowForNonexistentProject() {
            when(projectRepository.findByIdWithManager(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> projectService.getProjectById(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Project not found with id: 999");
        }

        @Test
        @DisplayName("Should get all projects")
        void shouldGetAllProjects() {
            Project p1 = createProject(1L, "P1", managerUser, ProjectStatus.PLANNING);
            Project p2 = createProject(2L, "P2", hrUser, ProjectStatus.ACTIVE);
            when(projectRepository.findAllWithManager()).thenReturn(List.of(p1, p2));

            List<ProjectResponse> all = projectService.getAllProjects();

            assertThat(all).hasSize(2);
            assertThat(all).extracting(ProjectResponse::getName).containsExactly("P1", "P2");
        }

        @Test
        @DisplayName("Should get projects by manager ID")
        void shouldGetProjectsByManager() {
            Project p1 = createProject(1L, "P1", managerUser, ProjectStatus.PLANNING);
            when(projectRepository.findByManagerIdWithManager(managerUser.getId())).thenReturn(List.of(p1));

            List<ProjectResponse> result = projectService.getProjectsByManager(managerUser.getId());

            assertThat(result).hasSize(1);
            assertThat(result.get(0).getName()).isEqualTo("P1");
        }

        @Test
        @DisplayName("Should get projects by status")
        void shouldGetProjectsByStatus() {
            Project p1 = createProject(1L, "P1", managerUser, ProjectStatus.ACTIVE);
            when(projectRepository.findByStatusWithManager(ProjectStatus.ACTIVE)).thenReturn(List.of(p1));

            List<ProjectResponse> result = projectService.getProjectsByStatus(ProjectStatus.ACTIVE);

            assertThat(result).hasSize(1);
            assertThat(result.get(0).getStatus()).isEqualTo(ProjectStatus.ACTIVE);
        }
    }

    @Nested
    @DisplayName("updateProject Tests")
    class UpdateProjectTests {

        @Test
        @DisplayName("Should update project details successfully")
        void shouldUpdateProjectSuccessfully() {
            Project project = createProject(1L, "Old Name", managerUser, ProjectStatus.PLANNING);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(project));
            when(userRepository.findById(hrUser.getId())).thenReturn(Optional.of(hrUser));
            when(projectRepository.save(any(Project.class))).thenAnswer(inv -> inv.getArgument(0));

            ProjectUpdateRequest request = new ProjectUpdateRequest(
                    "New Name",
                    "New Description",
                    hrUser.getId(),
                    LocalDate.of(2026, 12, 1),
                    LocalDate.of(2027, 6, 30)
            );

            ProjectResponse response = projectService.updateProject(1L, request);

            assertThat(response.getName()).isEqualTo("New Name");
            assertThat(response.getDescription()).isEqualTo("New Description");
            assertThat(response.getManagerId()).isEqualTo(hrUser.getId());
            assertThat(response.getStartDate()).isEqualTo(LocalDate.of(2026, 12, 1));
            assertThat(response.getTargetEndDate()).isEqualTo(LocalDate.of(2027, 6, 30));

            verify(projectRepository).save(project);
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when update target project not found")
        void shouldThrowWhenUpdateProjectNotFound() {
            ProjectUpdateRequest request = new ProjectUpdateRequest("Name", "Desc", managerUser.getId());
            when(projectRepository.findByIdWithManager(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> projectService.updateProject(999L, request))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Project not found with id: 999");
        }

        @Test
        @DisplayName("Should reject updating a COMPLETED project")
        void shouldRejectUpdatingCompletedProject() {
            Project completed = createProject(1L, "Completed Project", managerUser, ProjectStatus.COMPLETED);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(completed));

            ProjectUpdateRequest request = new ProjectUpdateRequest("New Name", "Desc", managerUser.getId());

            assertThatThrownBy(() -> projectService.updateProject(1L, request))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot modify a completed or cancelled project");

            verify(projectRepository, never()).save(any(Project.class));
        }

        @Test
        @DisplayName("Should reject updating a CANCELLED project")
        void shouldRejectUpdatingCancelledProject() {
            Project cancelled = createProject(1L, "Cancelled Project", managerUser, ProjectStatus.CANCELLED);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(cancelled));

            ProjectUpdateRequest request = new ProjectUpdateRequest("New Name", "Desc", managerUser.getId());

            assertThatThrownBy(() -> projectService.updateProject(1L, request))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot modify a completed or cancelled project");

            verify(projectRepository, never()).save(any(Project.class));
        }

        @Test
        @DisplayName("Should reject invalid manager role on update")
        void shouldRejectInvalidManagerOnUpdate() {
            Project project = createProject(1L, "Project", managerUser, ProjectStatus.PLANNING);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(project));
            when(userRepository.findById(employeeUser.getId())).thenReturn(Optional.of(employeeUser));

            ProjectUpdateRequest request = new ProjectUpdateRequest("Name", "Desc", employeeUser.getId());

            assertThatThrownBy(() -> projectService.updateProject(1L, request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("MANAGER, HR, or ADMIN role");
        }

        @Test
        @DisplayName("Should reject invalid date range on update")
        void shouldRejectInvalidDatesOnUpdate() {
            Project project = createProject(1L, "Project", managerUser, ProjectStatus.PLANNING);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(project));
            when(userRepository.findById(managerUser.getId())).thenReturn(Optional.of(managerUser));

            ProjectUpdateRequest request = new ProjectUpdateRequest(
                    "Name",
                    "Desc",
                    managerUser.getId(),
                    LocalDate.of(2027, 1, 1),
                    LocalDate.of(2026, 1, 1)
            );

            assertThatThrownBy(() -> projectService.updateProject(1L, request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Target end date must be on or after start date");
        }
    }

    @Nested
    @DisplayName("updateProjectStatus Tests")
    class UpdateStatusTests {

        @Test
        @DisplayName("Should transition PLANNING -> ACTIVE")
        void shouldTransitionPlanningToActive() {
            Project project = createProject(1L, "P1", managerUser, ProjectStatus.PLANNING);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(project));
            when(projectRepository.save(any(Project.class))).thenAnswer(inv -> inv.getArgument(0));

            ProjectResponse response = projectService.updateProjectStatus(1L, new ProjectStatusUpdateRequest(ProjectStatus.ACTIVE));

            assertThat(response.getStatus()).isEqualTo(ProjectStatus.ACTIVE);
            assertThat(project.getStatus()).isEqualTo(ProjectStatus.ACTIVE);
        }

        @Test
        @DisplayName("Should transition PLANNING -> CANCELLED")
        void shouldTransitionPlanningToCancelled() {
            Project project = createProject(1L, "P1", managerUser, ProjectStatus.PLANNING);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(project));
            when(projectRepository.save(any(Project.class))).thenAnswer(inv -> inv.getArgument(0));

            ProjectResponse response = projectService.updateProjectStatus(1L, new ProjectStatusUpdateRequest(ProjectStatus.CANCELLED));

            assertThat(response.getStatus()).isEqualTo(ProjectStatus.CANCELLED);
        }

        @Test
        @DisplayName("Should transition ACTIVE -> ON_HOLD")
        void shouldTransitionActiveToOnHold() {
            Project project = createProject(1L, "P1", managerUser, ProjectStatus.ACTIVE);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(project));
            when(projectRepository.save(any(Project.class))).thenAnswer(inv -> inv.getArgument(0));

            ProjectResponse response = projectService.updateProjectStatus(1L, new ProjectStatusUpdateRequest(ProjectStatus.ON_HOLD));

            assertThat(response.getStatus()).isEqualTo(ProjectStatus.ON_HOLD);
        }

        @Test
        @DisplayName("Should transition ACTIVE -> COMPLETED")
        void shouldTransitionActiveToCompleted() {
            Project project = createProject(1L, "P1", managerUser, ProjectStatus.ACTIVE);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(project));
            when(projectRepository.save(any(Project.class))).thenAnswer(inv -> inv.getArgument(0));

            ProjectResponse response = projectService.updateProjectStatus(1L, new ProjectStatusUpdateRequest(ProjectStatus.COMPLETED));

            assertThat(response.getStatus()).isEqualTo(ProjectStatus.COMPLETED);
        }

        @Test
        @DisplayName("Should transition ACTIVE -> CANCELLED")
        void shouldTransitionActiveToCancelled() {
            Project project = createProject(1L, "P1", managerUser, ProjectStatus.ACTIVE);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(project));
            when(projectRepository.save(any(Project.class))).thenAnswer(inv -> inv.getArgument(0));

            ProjectResponse response = projectService.updateProjectStatus(1L, new ProjectStatusUpdateRequest(ProjectStatus.CANCELLED));

            assertThat(response.getStatus()).isEqualTo(ProjectStatus.CANCELLED);
        }

        @Test
        @DisplayName("Should transition ON_HOLD -> ACTIVE")
        void shouldTransitionOnHoldToActive() {
            Project project = createProject(1L, "P1", managerUser, ProjectStatus.ON_HOLD);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(project));
            when(projectRepository.save(any(Project.class))).thenAnswer(inv -> inv.getArgument(0));

            ProjectResponse response = projectService.updateProjectStatus(1L, new ProjectStatusUpdateRequest(ProjectStatus.ACTIVE));

            assertThat(response.getStatus()).isEqualTo(ProjectStatus.ACTIVE);
        }

        @Test
        @DisplayName("Should transition ON_HOLD -> CANCELLED")
        void shouldTransitionOnHoldToCancelled() {
            Project project = createProject(1L, "P1", managerUser, ProjectStatus.ON_HOLD);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(project));
            when(projectRepository.save(any(Project.class))).thenAnswer(inv -> inv.getArgument(0));

            ProjectResponse response = projectService.updateProjectStatus(1L, new ProjectStatusUpdateRequest(ProjectStatus.CANCELLED));

            assertThat(response.getStatus()).isEqualTo(ProjectStatus.CANCELLED);
        }

        @Test
        @DisplayName("Should reject invalid transition PLANNING -> ON_HOLD")
        void shouldRejectPlanningToOnHold() {
            Project project = createProject(1L, "P1", managerUser, ProjectStatus.PLANNING);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(project));

            assertThatThrownBy(() -> projectService.updateProjectStatus(1L, new ProjectStatusUpdateRequest(ProjectStatus.ON_HOLD)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Invalid status transition from PLANNING to ON_HOLD");
        }

        @Test
        @DisplayName("Should reject invalid transition PLANNING -> COMPLETED")
        void shouldRejectPlanningToCompleted() {
            Project project = createProject(1L, "P1", managerUser, ProjectStatus.PLANNING);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(project));

            assertThatThrownBy(() -> projectService.updateProjectStatus(1L, new ProjectStatusUpdateRequest(ProjectStatus.COMPLETED)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Invalid status transition from PLANNING to COMPLETED");
        }

        @Test
        @DisplayName("Should reject invalid transition ON_HOLD -> COMPLETED")
        void shouldRejectOnHoldToCompleted() {
            Project project = createProject(1L, "P1", managerUser, ProjectStatus.ON_HOLD);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(project));

            assertThatThrownBy(() -> projectService.updateProjectStatus(1L, new ProjectStatusUpdateRequest(ProjectStatus.COMPLETED)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Invalid status transition from ON_HOLD to COMPLETED");
        }

        @Test
        @DisplayName("Should reject transition from terminal COMPLETED state")
        void shouldRejectTransitionsFromCompleted() {
            Project project = createProject(1L, "P1", managerUser, ProjectStatus.COMPLETED);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(project));

            assertThatThrownBy(() -> projectService.updateProjectStatus(1L, new ProjectStatusUpdateRequest(ProjectStatus.ACTIVE)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Invalid status transition from COMPLETED to ACTIVE");

            assertThatThrownBy(() -> projectService.updateProjectStatus(1L, new ProjectStatusUpdateRequest(ProjectStatus.CANCELLED)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Invalid status transition from COMPLETED to CANCELLED");
        }

        @Test
        @DisplayName("Should reject transition from terminal CANCELLED state")
        void shouldRejectTransitionsFromCancelled() {
            Project project = createProject(1L, "P1", managerUser, ProjectStatus.CANCELLED);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(project));

            assertThatThrownBy(() -> projectService.updateProjectStatus(1L, new ProjectStatusUpdateRequest(ProjectStatus.ACTIVE)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Invalid status transition from CANCELLED to ACTIVE");

            assertThatThrownBy(() -> projectService.updateProjectStatus(1L, new ProjectStatusUpdateRequest(ProjectStatus.PLANNING)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Invalid status transition from CANCELLED to PLANNING");
        }
    }

    @Nested
    @DisplayName("deleteProject Tests")
    class DeleteProjectTests {

        @Test
        @DisplayName("Should delete open project and explicitly remove any associated memberships")
        void shouldDeleteOpenProjectWithMemberships() {
            Project project = createProject(1L, "Open Project", managerUser, ProjectStatus.ACTIVE);
            when(projectRepository.findById(1L)).thenReturn(Optional.of(project));

            ProjectMembership pm1 = new ProjectMembership(project, employeeUser, ProjectMembershipRole.LEAD);
            when(projectMembershipRepository.findByProjectId(1L)).thenReturn(List.of(pm1));

            projectService.deleteProject(1L);

            verify(projectMembershipRepository).deleteAll(List.of(pm1));
            verify(projectRepository).delete(project);
        }

        @Test
        @DisplayName("Should delete open project without memberships")
        void shouldDeleteOpenProjectWithoutMemberships() {
            Project project = createProject(1L, "Open Project", managerUser, ProjectStatus.PLANNING);
            when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
            when(projectMembershipRepository.findByProjectId(1L)).thenReturn(Collections.emptyList());

            projectService.deleteProject(1L);

            verify(projectMembershipRepository, never()).deleteAll(any());
            verify(projectRepository).delete(project);
        }

        @Test
        @DisplayName("Should reject deleting a COMPLETED project")
        void shouldRejectDeletingCompletedProject() {
            Project project = createProject(1L, "Closed Project", managerUser, ProjectStatus.COMPLETED);
            when(projectRepository.findById(1L)).thenReturn(Optional.of(project));

            assertThatThrownBy(() -> projectService.deleteProject(1L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot delete a completed or cancelled project");

            verify(projectRepository, never()).delete(any(Project.class));
        }

        @Test
        @DisplayName("Should reject deleting a CANCELLED project")
        void shouldRejectDeletingCancelledProject() {
            Project project = createProject(1L, "Closed Project", managerUser, ProjectStatus.CANCELLED);
            when(projectRepository.findById(1L)).thenReturn(Optional.of(project));

            assertThatThrownBy(() -> projectService.deleteProject(1L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot delete a completed or cancelled project");

            verify(projectRepository, never()).delete(any(Project.class));
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when deleting nonexistent project")
        void shouldThrowWhenDeletingNonexistentProject() {
            when(projectRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> projectService.deleteProject(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Project not found with id: 999");
        }

        @Test
        @DisplayName("Should reject deleting project with associated tasks")
        void shouldRejectDeletingProjectWithAssociatedTasks() {
            Project project = createProject(1L, "Project with Tasks", managerUser, ProjectStatus.ACTIVE);
            when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
            when(taskRepository.existsByProjectId(1L)).thenReturn(true);

            assertThatThrownBy(() -> projectService.deleteProject(1L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot delete project with associated tasks");

            verify(projectMembershipRepository, never()).deleteAll(any());
            verify(projectRepository, never()).delete(any(Project.class));
        }

        @Test
        @DisplayName("Should allow deleting project when no associated tasks exist")
        void shouldAllowDeletingProjectWhenNoAssociatedTasks() {
            Project project = createProject(1L, "Clean Project", managerUser, ProjectStatus.ACTIVE);
            when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
            when(taskRepository.existsByProjectId(1L)).thenReturn(false);
            when(projectMembershipRepository.findByProjectId(1L)).thenReturn(Collections.emptyList());

            projectService.deleteProject(1L);

            verify(projectRepository).delete(project);
        }
    }

    @Nested
    @DisplayName("getProjectOverview Tests")
    class ProjectOverviewTests {

        @Test
        @DisplayName("Should return project overview with members, tasks, and assignments")
        void shouldReturnProjectOverviewWithAllData() {
            Project project = createProject(1L, "Mobile Redesign", managerUser, ProjectStatus.ACTIVE);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(project));

            ProjectMembership pm = new ProjectMembership(project, employeeUser, ProjectMembershipRole.MEMBER);
            pm.setId(10L);
            when(projectMembershipRepository.findByProjectIdWithEmployee(1L)).thenReturn(List.of(pm));

            Task task = new Task("UI Flow", "Design UI", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 10, LocalDate.now().plusDays(5), project);
            task.setId(100L);
            task.setProgressPercentage(40);
            when(taskRepository.findByProjectId(1L)).thenReturn(List.of(task));

            TaskAssignment assignment = new TaskAssignment(task, employeeUser);
            assignment.setId(200L);
            when(taskAssignmentRepository.findByTaskIdInWithEmployeeAndTask(List.of(100L))).thenReturn(List.of(assignment));

            ProjectOperationalViewResponse response = projectService.getProjectOverview(1L);

            assertThat(response).isNotNull();
            assertThat(response.getProjectId()).isEqualTo(1L);
            assertThat(response.getProjectName()).isEqualTo("Mobile Redesign");
            assertThat(response.getStatus()).isEqualTo(ProjectStatus.ACTIVE);
            assertThat(response.getManagerId()).isEqualTo(managerUser.getId());
            assertThat(response.getManagerEmail()).isEqualTo(managerUser.getEmail());

            assertThat(response.getMembers()).hasSize(1);
            assertThat(response.getMembers().get(0).getMembershipId()).isEqualTo(10L);
            assertThat(response.getMembers().get(0).getEmployeeId()).isEqualTo(employeeUser.getId());
            assertThat(response.getMembers().get(0).getEmployeeEmail()).isEqualTo(employeeUser.getEmail());

            assertThat(response.getTasks()).hasSize(1);
            assertThat(response.getTasks().get(0).getTaskId()).isEqualTo(100L);
            assertThat(response.getTasks().get(0).getTitle()).isEqualTo("UI Flow");
            assertThat(response.getTasks().get(0).getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
            assertThat(response.getTasks().get(0).getProgressPercentage()).isEqualTo(40);
            assertThat(response.getTasks().get(0).getAssignedEmployeeIds()).containsExactly(employeeUser.getId());
            assertThat(response.getTasks().get(0).getAssignments()).hasSize(1);
            assertThat(response.getTasks().get(0).getAssignments().get(0).getAssignmentId()).isEqualTo(200L);
        }

        @Test
        @DisplayName("Should return project overview with empty lists for empty project")
        void shouldReturnProjectOverviewForEmptyProject() {
            Project project = createProject(1L, "Empty Project", managerUser, ProjectStatus.PLANNING);
            when(projectRepository.findByIdWithManager(1L)).thenReturn(Optional.of(project));
            when(projectMembershipRepository.findByProjectIdWithEmployee(1L)).thenReturn(Collections.emptyList());
            when(taskRepository.findByProjectId(1L)).thenReturn(Collections.emptyList());

            ProjectOperationalViewResponse response = projectService.getProjectOverview(1L);

            assertThat(response).isNotNull();
            assertThat(response.getProjectId()).isEqualTo(1L);
            assertThat(response.getMembers()).isEmpty();
            assertThat(response.getTasks()).isEmpty();
            verify(taskAssignmentRepository, never()).findByTaskIdInWithEmployeeAndTask(any());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException for nonexistent project")
        void shouldThrowResourceNotFoundForNonexistentProject() {
            when(projectRepository.findByIdWithManager(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> projectService.getProjectOverview(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Project not found with ID: 999");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException for null projectId")
        void shouldThrowIllegalArgumentForNullProjectId() {
            assertThatThrownBy(() -> projectService.getProjectOverview(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Project ID must not be null");
        }
    }

    @Nested
    @DisplayName("getManagerDashboardSummary")
    class GetManagerDashboardSummary {

        @Test
        @DisplayName("Should return accurate aggregate counts for manager with projects and tasks")
        void shouldReturnAccurateAggregateCountsForManager() {
            Long managerId = 1L;
            when(projectRepository.countByManagerId(managerId)).thenReturn(3L);
            when(projectRepository.countByManagerIdAndStatus(managerId, ProjectStatus.ACTIVE)).thenReturn(2L);
            when(taskRepository.countByProjectManagerId(managerId)).thenReturn(10L);
            when(taskRepository.countOpenTasksByProjectManagerId(managerId)).thenReturn(6L);
            when(taskRepository.countByProjectManagerIdAndStatus(managerId, TaskStatus.COMPLETED)).thenReturn(4L);
            when(projectMembershipRepository.countDistinctEmployeesByProjectManagerId(managerId)).thenReturn(5L);

            ManagerDashboardSummaryResponse response = projectService.getManagerDashboardSummary(managerId);

            assertThat(response).isNotNull();
            assertThat(response.getTotalProjects()).isEqualTo(3L);
            assertThat(response.getActiveProjects()).isEqualTo(2L);
            assertThat(response.getTotalTasks()).isEqualTo(10L);
            assertThat(response.getOpenTasks()).isEqualTo(6L);
            assertThat(response.getCompletedTasks()).isEqualTo(4L);
            assertThat(response.getTotalMembers()).isEqualTo(5L);
        }

        @Test
        @DisplayName("Should return all zeros when manager has no projects or tasks")
        void shouldReturnZerosWhenManagerHasNoProjects() {
            Long managerId = 99L;
            when(projectRepository.countByManagerId(managerId)).thenReturn(0L);
            when(projectRepository.countByManagerIdAndStatus(managerId, ProjectStatus.ACTIVE)).thenReturn(0L);
            when(taskRepository.countByProjectManagerId(managerId)).thenReturn(0L);
            when(taskRepository.countOpenTasksByProjectManagerId(managerId)).thenReturn(0L);
            when(taskRepository.countByProjectManagerIdAndStatus(managerId, TaskStatus.COMPLETED)).thenReturn(0L);
            when(projectMembershipRepository.countDistinctEmployeesByProjectManagerId(managerId)).thenReturn(0L);

            ManagerDashboardSummaryResponse response = projectService.getManagerDashboardSummary(managerId);

            assertThat(response).isNotNull();
            assertThat(response.getTotalProjects()).isEqualTo(0L);
            assertThat(response.getActiveProjects()).isEqualTo(0L);
            assertThat(response.getTotalTasks()).isEqualTo(0L);
            assertThat(response.getOpenTasks()).isEqualTo(0L);
            assertThat(response.getCompletedTasks()).isEqualTo(0L);
            assertThat(response.getTotalMembers()).isEqualTo(0L);
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when managerId is null")
        void shouldThrowExceptionWhenManagerIdIsNull() {
            assertThatThrownBy(() -> projectService.getManagerDashboardSummary(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Manager ID must not be null");
        }
    }
}
