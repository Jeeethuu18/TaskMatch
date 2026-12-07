package com.taskmatch.project;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.dto.ProjectMembershipCreateRequest;
import com.taskmatch.project.dto.ProjectMembershipResponse;
import com.taskmatch.project.dto.ProjectMembershipUpdateRequest;
import com.taskmatch.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectMembershipServiceTest {

    @Mock
    private ProjectMembershipRepository projectMembershipRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ProjectMembershipService projectMembershipService;

    private User managerUser;
    private User employeeUser;
    private User employee2User;
    private User hrUser;
    private User candidateUser;
    private Project activeProject;
    private Project completedProject;
    private Project cancelledProject;

    @BeforeEach
    void setUp() {
        managerUser = createUser(1L, "manager@example.com", Role.MANAGER);
        employeeUser = createUser(2L, "employee@example.com", Role.EMPLOYEE);
        employee2User = createUser(3L, "employee2@example.com", Role.EMPLOYEE);
        hrUser = createUser(4L, "hr@example.com", Role.HR);
        candidateUser = createUser(5L, "candidate@example.com", Role.CANDIDATE);

        activeProject = createProject(10L, "Active Project", managerUser, ProjectStatus.ACTIVE);
        completedProject = createProject(20L, "Completed Project", managerUser, ProjectStatus.COMPLETED);
        cancelledProject = createProject(30L, "Cancelled Project", managerUser, ProjectStatus.CANCELLED);
    }

    private User createUser(Long id, String email, Role role) {
        User user = new User(email, "hashedPassword", role);
        user.setId(id);
        return user;
    }

    private Project createProject(Long id, String name, User manager, ProjectStatus status) {
        Project project = new Project(name, "Desc", manager, status, null, null);
        project.setId(id);
        return project;
    }

    private ProjectMembership createMembership(Long id, Project project, User employee, ProjectMembershipRole role) {
        ProjectMembership membership = new ProjectMembership(project, employee, role);
        membership.setId(id);
        setTimestamp(membership, "joinedAt", LocalDateTime.now().minusDays(5));
        setTimestamp(membership, "createdAt", LocalDateTime.now().minusDays(5));
        setTimestamp(membership, "updatedAt", LocalDateTime.now());
        return membership;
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
    @DisplayName("addMember Tests")
    class AddMemberTests {

        @Test
        @DisplayName("Should add member successfully to an active project")
        void shouldAddMemberSuccessfully() {
            ProjectMembershipCreateRequest request = new ProjectMembershipCreateRequest(
                    employeeUser.getId(),
                    ProjectMembershipRole.LEAD
            );

            when(projectRepository.findById(activeProject.getId())).thenReturn(Optional.of(activeProject));
            when(userRepository.findById(employeeUser.getId())).thenReturn(Optional.of(employeeUser));
            when(projectMembershipRepository.existsByProjectIdAndEmployeeId(activeProject.getId(), employeeUser.getId()))
                    .thenReturn(false);
            when(projectMembershipRepository.save(any(ProjectMembership.class))).thenAnswer(inv -> {
                ProjectMembership pm = inv.getArgument(0);
                pm.setId(100L);
                setTimestamp(pm, "joinedAt", LocalDateTime.now());
                setTimestamp(pm, "createdAt", LocalDateTime.now());
                setTimestamp(pm, "updatedAt", LocalDateTime.now());
                return pm;
            });

            ProjectMembershipResponse response = projectMembershipService.addMember(activeProject.getId(), request);

            assertThat(response).isNotNull();
            assertThat(response.getId()).isEqualTo(100L);
            assertThat(response.getProjectId()).isEqualTo(activeProject.getId());
            assertThat(response.getProjectName()).isEqualTo(activeProject.getName());
            assertThat(response.getEmployeeId()).isEqualTo(employeeUser.getId());
            assertThat(response.getEmployeeEmail()).isEqualTo(employeeUser.getEmail());
            assertThat(response.getMembershipRole()).isEqualTo(ProjectMembershipRole.LEAD);

            verify(projectMembershipRepository).save(any(ProjectMembership.class));
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when project does not exist")
        void shouldThrowWhenProjectNotFound() {
            ProjectMembershipCreateRequest request = new ProjectMembershipCreateRequest(employeeUser.getId(), ProjectMembershipRole.MEMBER);
            when(projectRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> projectMembershipService.addMember(999L, request))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Project not found with id: 999");

            verify(projectMembershipRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when employee does not exist")
        void shouldThrowWhenEmployeeNotFound() {
            ProjectMembershipCreateRequest request = new ProjectMembershipCreateRequest(999L, ProjectMembershipRole.MEMBER);
            when(projectRepository.findById(activeProject.getId())).thenReturn(Optional.of(activeProject));
            when(userRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> projectMembershipService.addMember(activeProject.getId(), request))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Employee not found with id: 999");

            verify(projectMembershipRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject non-EMPLOYEE user (e.g. CANDIDATE or HR) from membership")
        void shouldRejectNonEmployeeRole() {
            when(projectRepository.findById(activeProject.getId())).thenReturn(Optional.of(activeProject));
            when(userRepository.findById(candidateUser.getId())).thenReturn(Optional.of(candidateUser));

            ProjectMembershipCreateRequest candReq = new ProjectMembershipCreateRequest(candidateUser.getId(), ProjectMembershipRole.MEMBER);
            assertThatThrownBy(() -> projectMembershipService.addMember(activeProject.getId(), candReq))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("User must have EMPLOYEE role");

            when(userRepository.findById(hrUser.getId())).thenReturn(Optional.of(hrUser));
            ProjectMembershipCreateRequest hrReq = new ProjectMembershipCreateRequest(hrUser.getId(), ProjectMembershipRole.MEMBER);
            assertThatThrownBy(() -> projectMembershipService.addMember(activeProject.getId(), hrReq))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("User must have EMPLOYEE role");

            verify(projectMembershipRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject duplicate membership for same employee in same project")
        void shouldRejectDuplicateMembership() {
            ProjectMembershipCreateRequest request = new ProjectMembershipCreateRequest(employeeUser.getId(), ProjectMembershipRole.MEMBER);
            when(projectRepository.findById(activeProject.getId())).thenReturn(Optional.of(activeProject));
            when(userRepository.findById(employeeUser.getId())).thenReturn(Optional.of(employeeUser));
            when(projectMembershipRepository.existsByProjectIdAndEmployeeId(activeProject.getId(), employeeUser.getId()))
                    .thenReturn(true);

            assertThatThrownBy(() -> projectMembershipService.addMember(activeProject.getId(), request))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Employee is already a member of this project");

            verify(projectMembershipRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject member addition to COMPLETED project")
        void shouldRejectAdditionToCompletedProject() {
            ProjectMembershipCreateRequest request = new ProjectMembershipCreateRequest(employeeUser.getId(), ProjectMembershipRole.MEMBER);
            when(projectRepository.findById(completedProject.getId())).thenReturn(Optional.of(completedProject));

            assertThatThrownBy(() -> projectMembershipService.addMember(completedProject.getId(), request))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot add members to a completed or cancelled project");

            verify(projectMembershipRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject member addition to CANCELLED project")
        void shouldRejectAdditionToCancelledProject() {
            ProjectMembershipCreateRequest request = new ProjectMembershipCreateRequest(employeeUser.getId(), ProjectMembershipRole.MEMBER);
            when(projectRepository.findById(cancelledProject.getId())).thenReturn(Optional.of(cancelledProject));

            assertThatThrownBy(() -> projectMembershipService.addMember(cancelledProject.getId(), request))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot add members to a completed or cancelled project");

            verify(projectMembershipRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("updateMemberRole Tests")
    class UpdateMemberRoleTests {

        @Test
        @DisplayName("Should update membership role successfully")
        void shouldUpdateMembershipRoleSuccessfully() {
            ProjectMembership membership = createMembership(100L, activeProject, employeeUser, ProjectMembershipRole.MEMBER);
            when(projectMembershipRepository.findById(100L)).thenReturn(Optional.of(membership));
            when(projectMembershipRepository.save(any(ProjectMembership.class))).thenAnswer(inv -> inv.getArgument(0));

            ProjectMembershipUpdateRequest request = new ProjectMembershipUpdateRequest(ProjectMembershipRole.LEAD);
            ProjectMembershipResponse response = projectMembershipService.updateMemberRole(100L, request);

            assertThat(response.getMembershipRole()).isEqualTo(ProjectMembershipRole.LEAD);
            assertThat(membership.getMembershipRole()).isEqualTo(ProjectMembershipRole.LEAD);
            verify(projectMembershipRepository).save(membership);
        }

        @Test
        @DisplayName("Should reject role update on COMPLETED project")
        void shouldRejectUpdateOnCompletedProject() {
            ProjectMembership membership = createMembership(100L, completedProject, employeeUser, ProjectMembershipRole.MEMBER);
            when(projectMembershipRepository.findById(100L)).thenReturn(Optional.of(membership));

            ProjectMembershipUpdateRequest request = new ProjectMembershipUpdateRequest(ProjectMembershipRole.LEAD);

            assertThatThrownBy(() -> projectMembershipService.updateMemberRole(100L, request))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot update membership on a completed or cancelled project");

            verify(projectMembershipRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject role update on CANCELLED project")
        void shouldRejectUpdateOnCancelledProject() {
            ProjectMembership membership = createMembership(100L, cancelledProject, employeeUser, ProjectMembershipRole.MEMBER);
            when(projectMembershipRepository.findById(100L)).thenReturn(Optional.of(membership));

            ProjectMembershipUpdateRequest request = new ProjectMembershipUpdateRequest(ProjectMembershipRole.LEAD);

            assertThatThrownBy(() -> projectMembershipService.updateMemberRole(100L, request))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot update membership on a completed or cancelled project");

            verify(projectMembershipRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when updating nonexistent membership")
        void shouldThrowWhenUpdatingNonexistentMembership() {
            when(projectMembershipRepository.findById(999L)).thenReturn(Optional.empty());

            ProjectMembershipUpdateRequest request = new ProjectMembershipUpdateRequest(ProjectMembershipRole.LEAD);

            assertThatThrownBy(() -> projectMembershipService.updateMemberRole(999L, request))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Project membership not found with id: 999");
        }

        @Test
        @DisplayName("Should reject updating membership belonging to a different project")
        void shouldRejectCrossProjectMembershipUpdate() {
            Project otherProject = createProject(99L, "Other Project", managerUser, ProjectStatus.ACTIVE);
            ProjectMembership membership = createMembership(100L, otherProject, employeeUser, ProjectMembershipRole.MEMBER);
            when(projectMembershipRepository.findById(100L)).thenReturn(Optional.of(membership));

            ProjectMembershipUpdateRequest request = new ProjectMembershipUpdateRequest(ProjectMembershipRole.LEAD);

            assertThatThrownBy(() -> projectMembershipService.updateMemberRole(activeProject.getId(), 100L, request))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("for project id: " + activeProject.getId());

            verify(projectMembershipRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("removeMember Tests")
    class RemoveMemberTests {

        @Test
        @DisplayName("Should remove member successfully from open project")
        void shouldRemoveMemberSuccessfully() {
            ProjectMembership membership = createMembership(100L, activeProject, employeeUser, ProjectMembershipRole.MEMBER);
            when(projectMembershipRepository.findById(100L)).thenReturn(Optional.of(membership));

            projectMembershipService.removeMember(100L);

            verify(projectMembershipRepository).delete(membership);
        }

        @Test
        @DisplayName("Should reject removing member from COMPLETED project")
        void shouldRejectRemoveFromCompletedProject() {
            ProjectMembership membership = createMembership(100L, completedProject, employeeUser, ProjectMembershipRole.MEMBER);
            when(projectMembershipRepository.findById(100L)).thenReturn(Optional.of(membership));

            assertThatThrownBy(() -> projectMembershipService.removeMember(100L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot remove member from a completed or cancelled project");

            verify(projectMembershipRepository, never()).delete(any());
        }

        @Test
        @DisplayName("Should reject removing member from CANCELLED project")
        void shouldRejectRemoveFromCancelledProject() {
            ProjectMembership membership = createMembership(100L, cancelledProject, employeeUser, ProjectMembershipRole.MEMBER);
            when(projectMembershipRepository.findById(100L)).thenReturn(Optional.of(membership));

            assertThatThrownBy(() -> projectMembershipService.removeMember(100L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot remove member from a completed or cancelled project");

            verify(projectMembershipRepository, never()).delete(any());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when removing nonexistent membership")
        void shouldThrowWhenRemovingNonexistentMembership() {
            when(projectMembershipRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> projectMembershipService.removeMember(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Project membership not found with id: 999");
        }

        @Test
        @DisplayName("Should reject removing membership belonging to a different project")
        void shouldRejectCrossProjectMembershipRemove() {
            Project otherProject = createProject(99L, "Other Project", managerUser, ProjectStatus.ACTIVE);
            ProjectMembership membership = createMembership(100L, otherProject, employeeUser, ProjectMembershipRole.MEMBER);
            when(projectMembershipRepository.findById(100L)).thenReturn(Optional.of(membership));

            assertThatThrownBy(() -> projectMembershipService.removeMember(activeProject.getId(), 100L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("for project id: " + activeProject.getId());

            verify(projectMembershipRepository, never()).delete(any());
        }
    }

    @Nested
    @DisplayName("Lookup & Query Tests")
    class LookupTests {

        @Test
        @DisplayName("Should retrieve project member roster")
        void shouldGetProjectMembers() {
            when(projectRepository.existsById(activeProject.getId())).thenReturn(true);
            ProjectMembership pm1 = createMembership(101L, activeProject, employeeUser, ProjectMembershipRole.LEAD);
            ProjectMembership pm2 = createMembership(102L, activeProject, employee2User, ProjectMembershipRole.MEMBER);
            when(projectMembershipRepository.findByProjectIdWithEmployee(activeProject.getId())).thenReturn(List.of(pm1, pm2));

            List<ProjectMembershipResponse> roster = projectMembershipService.getProjectMembers(activeProject.getId());

            assertThat(roster).hasSize(2);
            assertThat(roster).extracting(ProjectMembershipResponse::getEmployeeId)
                    .containsExactly(employeeUser.getId(), employee2User.getId());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when looking up members for nonexistent project")
        void shouldThrowWhenGettingMembersForNonexistentProject() {
            when(projectRepository.existsById(999L)).thenReturn(false);

            assertThatThrownBy(() -> projectMembershipService.getProjectMembers(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Project not found with id: 999");
        }

        @Test
        @DisplayName("Should retrieve employee projects")
        void shouldGetEmployeeProjects() {
            when(userRepository.existsById(employeeUser.getId())).thenReturn(true);
            ProjectMembership pm = createMembership(101L, activeProject, employeeUser, ProjectMembershipRole.CONTRIBUTOR);
            when(projectMembershipRepository.findByEmployeeIdWithProjectAndManager(employeeUser.getId())).thenReturn(List.of(pm));

            List<ProjectMembershipResponse> result = projectMembershipService.getEmployeeProjects(employeeUser.getId());

            assertThat(result).hasSize(1);
            assertThat(result.get(0).getProjectId()).isEqualTo(activeProject.getId());
            assertThat(result.get(0).getMembershipRole()).isEqualTo(ProjectMembershipRole.CONTRIBUTOR);
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when looking up projects for nonexistent employee")
        void shouldThrowWhenGettingProjectsForNonexistentEmployee() {
            when(userRepository.existsById(999L)).thenReturn(false);

            assertThatThrownBy(() -> projectMembershipService.getEmployeeProjects(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Employee not found with id: 999");
        }

        @Test
        @DisplayName("Should retrieve membership by ID")
        void shouldGetMembershipById() {
            ProjectMembership pm = createMembership(101L, activeProject, employeeUser, ProjectMembershipRole.MEMBER);
            when(projectMembershipRepository.findById(101L)).thenReturn(Optional.of(pm));

            ProjectMembershipResponse response = projectMembershipService.getMembershipById(101L);

            assertThat(response).isNotNull();
            assertThat(response.getId()).isEqualTo(101L);
            assertThat(response.getEmployeeEmail()).isEqualTo(employeeUser.getEmail());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when looking up nonexistent membership ID")
        void shouldThrowWhenGettingNonexistentMembershipById() {
            when(projectMembershipRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> projectMembershipService.getMembershipById(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Project membership not found with id: 999");
        }
    }
}
