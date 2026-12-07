package com.taskmatch.task;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskAssignmentServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TaskAssignmentRepository taskAssignmentRepository;

    @Mock
    private ProjectMembershipRepository projectMembershipRepository;

    @InjectMocks
    private TaskAssignmentService taskAssignmentService;

    private Task testTask;
    private User testEmployee;
    private TaskAssignment testAssignment;

    @BeforeEach
    void setUp() {
        testTask = new Task("Test Task", "Description", TaskStatus.TODO, TaskPriority.MEDIUM);
        testTask.setId(10L);

        testEmployee = new User("employee@example.com", "hash", Role.EMPLOYEE);
        testEmployee.setId(20L);

        testAssignment = new TaskAssignment(testTask, testEmployee);
        testAssignment.setId(100L);
    }

    @Nested
    @DisplayName("assignEmployeeToTask Tests")
    class AssignEmployeeToTaskTests {

        @Test
        @DisplayName("Should successfully assign an employee to a task")
        void shouldAssignEmployeeToTaskSuccessfully() {
            when(taskRepository.findById(10L)).thenReturn(Optional.of(testTask));
            when(userRepository.findById(20L)).thenReturn(Optional.of(testEmployee));
            when(taskAssignmentRepository.existsByTaskIdAndEmployeeId(10L, 20L)).thenReturn(false);
            when(taskAssignmentRepository.save(any(TaskAssignment.class))).thenAnswer(inv -> {
                TaskAssignment a = inv.getArgument(0);
                a.setId(100L);
                return a;
            });

            TaskAssignment result = taskAssignmentService.assignEmployeeToTask(10L, 20L);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(100L);
            assertThat(result.getTask().getId()).isEqualTo(10L);
            assertThat(result.getEmployee().getId()).isEqualTo(20L);
            verify(taskAssignmentRepository).save(any(TaskAssignment.class));
        }

        @Test
        @DisplayName("Should reject null taskId with IllegalArgumentException")
        void shouldRejectNullTaskIdForAssign() {
            assertThatThrownBy(() -> taskAssignmentService.assignEmployeeToTask(null, 20L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task ID must not be null");

            verify(taskAssignmentRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject null employeeId with IllegalArgumentException")
        void shouldRejectNullEmployeeIdForAssign() {
            assertThatThrownBy(() -> taskAssignmentService.assignEmployeeToTask(10L, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Employee ID must not be null");

            verify(taskAssignmentRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when task is not found")
        void shouldThrowWhenTaskNotFoundForAssign() {
            when(taskRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskAssignmentService.assignEmployeeToTask(99L, 20L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Task not found with ID: 99");

            verify(taskAssignmentRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when employee is not found")
        void shouldThrowWhenEmployeeNotFoundForAssign() {
            when(taskRepository.findById(10L)).thenReturn(Optional.of(testTask));
            when(userRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskAssignmentService.assignEmployeeToTask(10L, 99L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Employee not found with ID: 99");

            verify(taskAssignmentRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject user that does not have EMPLOYEE role with IllegalArgumentException")
        void shouldRejectNonEmployeeUserForAssign() {
            User candidateUser = new User("cand@example.com", "hash", Role.CANDIDATE);
            candidateUser.setId(30L);
            User managerUser = new User("mgr@example.com", "hash", Role.MANAGER);
            managerUser.setId(31L);

            when(taskRepository.findById(10L)).thenReturn(Optional.of(testTask));
            when(userRepository.findById(30L)).thenReturn(Optional.of(candidateUser));

            assertThatThrownBy(() -> taskAssignmentService.assignEmployeeToTask(10L, 30L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("User must have EMPLOYEE role");

            when(userRepository.findById(31L)).thenReturn(Optional.of(managerUser));

            assertThatThrownBy(() -> taskAssignmentService.assignEmployeeToTask(10L, 31L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("User must have EMPLOYEE role");

            verify(taskAssignmentRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject duplicate assignment with IllegalStateException")
        void shouldRejectDuplicateAssignment() {
            when(taskRepository.findById(10L)).thenReturn(Optional.of(testTask));
            when(userRepository.findById(20L)).thenReturn(Optional.of(testEmployee));
            when(taskAssignmentRepository.existsByTaskIdAndEmployeeId(10L, 20L)).thenReturn(true);

            assertThatThrownBy(() -> taskAssignmentService.assignEmployeeToTask(10L, 20L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Employee is already assigned to this task");

            verify(taskAssignmentRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("getAssignment Tests")
    class GetAssignmentTests {

        @Test
        @DisplayName("Should successfully return assignment by ID")
        void shouldGetAssignmentSuccessfully() {
            when(taskAssignmentRepository.findById(100L)).thenReturn(Optional.of(testAssignment));

            TaskAssignment result = taskAssignmentService.getAssignment(100L);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(100L);
            verify(taskAssignmentRepository).findById(100L);
        }

        @Test
        @DisplayName("Should reject null assignmentId with IllegalArgumentException")
        void shouldRejectNullAssignmentId() {
            assertThatThrownBy(() -> taskAssignmentService.getAssignment(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Assignment ID must not be null");

            verify(taskAssignmentRepository, never()).findById(any());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when assignment is not found")
        void shouldThrowWhenAssignmentNotFound() {
            when(taskAssignmentRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskAssignmentService.getAssignment(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Task assignment not found with ID: 999");

            verify(taskAssignmentRepository).findById(999L);
        }
    }

    @Nested
    @DisplayName("getAssignmentsByTask Tests")
    class GetAssignmentsByTaskTests {

        @Test
        @DisplayName("Should return assignments for an existing task")
        void shouldGetAssignmentsByTaskSuccessfully() {
            when(taskRepository.existsById(10L)).thenReturn(true);
            when(taskAssignmentRepository.findByTaskId(10L)).thenReturn(List.of(testAssignment));

            List<TaskAssignment> results = taskAssignmentService.getAssignmentsByTask(10L);

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getId()).isEqualTo(100L);
            verify(taskAssignmentRepository).findByTaskId(10L);
        }

        @Test
        @DisplayName("Should reject null taskId for getAssignmentsByTask")
        void shouldRejectNullTaskIdForGetByTask() {
            assertThatThrownBy(() -> taskAssignmentService.getAssignmentsByTask(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task ID must not be null");

            verify(taskAssignmentRepository, never()).findByTaskId(any());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when task does not exist for getAssignmentsByTask")
        void shouldThrowWhenTaskDoesNotExistForGetByTask() {
            when(taskRepository.existsById(99L)).thenReturn(false);

            assertThatThrownBy(() -> taskAssignmentService.getAssignmentsByTask(99L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Task not found with ID: 99");

            verify(taskAssignmentRepository, never()).findByTaskId(any());
        }
    }

    @Nested
    @DisplayName("getAssignmentsByEmployee Tests")
    class GetAssignmentsByEmployeeTests {

        @Test
        @DisplayName("Should return assignments for an existing employee")
        void shouldGetAssignmentsByEmployeeSuccessfully() {
            when(userRepository.findById(20L)).thenReturn(Optional.of(testEmployee));
            when(taskAssignmentRepository.findByEmployeeId(20L)).thenReturn(List.of(testAssignment));

            List<TaskAssignment> results = taskAssignmentService.getAssignmentsByEmployee(20L);

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getId()).isEqualTo(100L);
            verify(taskAssignmentRepository).findByEmployeeId(20L);
        }

        @Test
        @DisplayName("Should reject null employeeId for getAssignmentsByEmployee")
        void shouldRejectNullEmployeeIdForGetByEmployee() {
            assertThatThrownBy(() -> taskAssignmentService.getAssignmentsByEmployee(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Employee ID must not be null");

            verify(taskAssignmentRepository, never()).findByEmployeeId(any());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when employee does not exist")
        void shouldThrowWhenEmployeeDoesNotExistForGetByEmployee() {
            when(userRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskAssignmentService.getAssignmentsByEmployee(99L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Employee not found with ID: 99");

            verify(taskAssignmentRepository, never()).findByEmployeeId(any());
        }

        @Test
        @DisplayName("Should reject user without EMPLOYEE role for getAssignmentsByEmployee")
        void shouldRejectNonEmployeeForGetByEmployee() {
            User nonEmployee = new User("candidate@example.com", "hash", Role.CANDIDATE);
            nonEmployee.setId(40L);
            when(userRepository.findById(40L)).thenReturn(Optional.of(nonEmployee));

            assertThatThrownBy(() -> taskAssignmentService.getAssignmentsByEmployee(40L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("User must have EMPLOYEE role");

            verify(taskAssignmentRepository, never()).findByEmployeeId(any());
        }
    }

    @Nested
    @DisplayName("isEmployeeAssignedToTask Tests")
    class IsEmployeeAssignedToTaskTests {

        @Test
        @DisplayName("Should return existence check result")
        void shouldReturnExistenceResult() {
            when(taskAssignmentRepository.existsByTaskIdAndEmployeeId(10L, 20L)).thenReturn(true);
            when(taskAssignmentRepository.existsByTaskIdAndEmployeeId(10L, 99L)).thenReturn(false);

            assertThat(taskAssignmentService.isEmployeeAssignedToTask(10L, 20L)).isTrue();
            assertThat(taskAssignmentService.isEmployeeAssignedToTask(10L, 99L)).isFalse();
        }

        @Test
        @DisplayName("Should reject null taskId for isEmployeeAssignedToTask")
        void shouldRejectNullTaskIdForIsAssigned() {
            assertThatThrownBy(() -> taskAssignmentService.isEmployeeAssignedToTask(null, 20L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task ID must not be null");
        }

        @Test
        @DisplayName("Should reject null employeeId for isEmployeeAssignedToTask")
        void shouldRejectNullEmployeeIdForIsAssigned() {
            assertThatThrownBy(() -> taskAssignmentService.isEmployeeAssignedToTask(10L, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Employee ID must not be null");
        }
    }

    @Nested
    @DisplayName("unassignEmployeeFromTask Tests")
    class UnassignEmployeeFromTaskTests {

        @Test
        @DisplayName("Should successfully unassign employee from task")
        void shouldUnassignEmployeeFromTaskSuccessfully() {
            when(taskAssignmentRepository.findByTaskIdAndEmployeeId(10L, 20L)).thenReturn(Optional.of(testAssignment));

            TaskAssignment removed = taskAssignmentService.unassignEmployeeFromTask(10L, 20L);

            assertThat(removed).isNotNull();
            assertThat(removed.getId()).isEqualTo(100L);
            verify(taskAssignmentRepository).delete(testAssignment);
        }

        @Test
        @DisplayName("Should reject null taskId for unassign")
        void shouldRejectNullTaskIdForUnassign() {
            assertThatThrownBy(() -> taskAssignmentService.unassignEmployeeFromTask(null, 20L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task ID must not be null");

            verify(taskAssignmentRepository, never()).delete(any());
        }

        @Test
        @DisplayName("Should reject null employeeId for unassign")
        void shouldRejectNullEmployeeIdForUnassign() {
            assertThatThrownBy(() -> taskAssignmentService.unassignEmployeeFromTask(10L, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Employee ID must not be null");

            verify(taskAssignmentRepository, never()).delete(any());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when assignment does not exist for unassign")
        void shouldThrowWhenAssignmentNotFoundForUnassign() {
            when(taskAssignmentRepository.findByTaskIdAndEmployeeId(10L, 20L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskAssignmentService.unassignEmployeeFromTask(10L, 20L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Task assignment not found for task ID: 10 and employee ID: 20");

            verify(taskAssignmentRepository, never()).delete(any());
        }
    }

    @Nested
    @DisplayName("Stage 6.11 Assignment Query Refinement Tests")
    class AssignmentQueryRefinementTests {

        @Test
        @DisplayName("Should return all assignments successfully")
        void shouldReturnAllAssignmentsSuccessfully() {
            when(taskAssignmentRepository.findAll()).thenReturn(List.of(testAssignment));

            List<TaskAssignment> assignments = taskAssignmentService.getAllAssignments();

            assertThat(assignments).hasSize(1);
            assertThat(assignments.get(0).getId()).isEqualTo(100L);
            verify(taskAssignmentRepository).findAll();
        }

        @Test
        @DisplayName("Should return empty list when no assignments exist")
        void shouldReturnEmptyListWhenNoAssignmentsExist() {
            when(taskAssignmentRepository.findAll()).thenReturn(List.of());

            List<TaskAssignment> assignments = taskAssignmentService.getAllAssignments();

            assertThat(assignments).isEmpty();
            verify(taskAssignmentRepository).findAll();
        }

        @Test
        @DisplayName("Should return assignment by task and employee successfully")
        void shouldReturnAssignmentByTaskAndEmployeeSuccessfully() {
            when(taskAssignmentRepository.findByTaskIdAndEmployeeId(10L, 20L)).thenReturn(Optional.of(testAssignment));

            TaskAssignment assignment = taskAssignmentService.getAssignmentByTaskAndEmployee(10L, 20L);

            assertThat(assignment).isNotNull();
            assertThat(assignment.getId()).isEqualTo(100L);
            assertThat(assignment.getTask().getId()).isEqualTo(10L);
            assertThat(assignment.getEmployee().getId()).isEqualTo(20L);
            verify(taskAssignmentRepository).findByTaskIdAndEmployeeId(10L, 20L);
        }

        @Test
        @DisplayName("Should reject null taskId for getAssignmentByTaskAndEmployee")
        void shouldRejectNullTaskIdForGetByTaskAndEmployee() {
            assertThatThrownBy(() -> taskAssignmentService.getAssignmentByTaskAndEmployee(null, 20L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task ID must not be null");

            verify(taskAssignmentRepository, never()).findByTaskIdAndEmployeeId(any(), any());
        }

        @Test
        @DisplayName("Should reject null employeeId for getAssignmentByTaskAndEmployee")
        void shouldRejectNullEmployeeIdForGetByTaskAndEmployee() {
            assertThatThrownBy(() -> taskAssignmentService.getAssignmentByTaskAndEmployee(10L, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Employee ID must not be null");

            verify(taskAssignmentRepository, never()).findByTaskIdAndEmployeeId(any(), any());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when assignment not found by task and employee")
        void shouldThrowWhenAssignmentNotFoundByTaskAndEmployee() {
            when(taskAssignmentRepository.findByTaskIdAndEmployeeId(10L, 20L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskAssignmentService.getAssignmentByTaskAndEmployee(10L, 20L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Task assignment not found for task ID: 10 and employee ID: 20");

            verify(taskAssignmentRepository).findByTaskIdAndEmployeeId(10L, 20L);
        }
    }

    @Nested
    @DisplayName("Stage 7.2 Step 3 Project Task Assignment Tests")
    class Stage72ProjectTaskAssignmentTests {

        private com.taskmatch.project.Project projectA;
        private com.taskmatch.project.Project projectB;
        private Task projectATask;
        private Task projectBTask;
        private User memberEmployee;
        private User otherProjectEmployee;
        private User nonMemberEmployee;

        @BeforeEach
        void setUpProjectScenario() {
            User manager = new User("mgr@example.com", "hash", Role.MANAGER);
            manager.setId(1L);

            projectA = new com.taskmatch.project.Project("Project A", "Desc A", manager, com.taskmatch.project.ProjectStatus.ACTIVE, null, null);
            projectA.setId(50L);

            projectB = new com.taskmatch.project.Project("Project B", "Desc B", manager, com.taskmatch.project.ProjectStatus.ACTIVE, null, null);
            projectB.setId(60L);

            projectATask = new Task("Task A", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 10, null, projectA);
            projectATask.setId(101L);

            projectBTask = new Task("Task B", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, 8, null, projectB);
            projectBTask.setId(102L);

            memberEmployee = new User("member.a@example.com", "hash", Role.EMPLOYEE);
            memberEmployee.setId(201L);

            otherProjectEmployee = new User("member.b@example.com", "hash", Role.EMPLOYEE);
            otherProjectEmployee.setId(202L);

            nonMemberEmployee = new User("no.membership@example.com", "hash", Role.EMPLOYEE);
            nonMemberEmployee.setId(203L);
        }

        @Test
        @DisplayName("1. Standalone Task + Employee -> existing assignment succeeds")
        void shouldAssignEmployeeToStandaloneTaskSuccessfully() {
            Task standaloneTask = new Task("Standalone", "Desc", TaskStatus.TODO, TaskPriority.LOW);
            standaloneTask.setId(103L);

            when(taskRepository.findById(103L)).thenReturn(Optional.of(standaloneTask));
            when(userRepository.findById(201L)).thenReturn(Optional.of(memberEmployee));
            when(taskAssignmentRepository.existsByTaskIdAndEmployeeId(103L, 201L)).thenReturn(false);
            when(taskAssignmentRepository.save(any(TaskAssignment.class))).thenAnswer(inv -> inv.getArgument(0));

            TaskAssignment assignment = taskAssignmentService.assignEmployeeToTask(103L, 201L);

            assertThat(assignment).isNotNull();
            assertThat(assignment.getTask().getProject()).isNull();
            verify(projectMembershipRepository, never()).existsByProjectIdAndEmployeeId(any(), any());
            verify(taskAssignmentRepository).save(any(TaskAssignment.class));
        }

        @Test
        @DisplayName("2. Project Task + Project Member -> assignment succeeds")
        void shouldAssignProjectMemberToProjectTaskSuccessfully() {
            when(taskRepository.findById(101L)).thenReturn(Optional.of(projectATask));
            when(userRepository.findById(201L)).thenReturn(Optional.of(memberEmployee));
            when(projectMembershipRepository.existsByProjectIdAndEmployeeId(50L, 201L)).thenReturn(true);
            when(taskAssignmentRepository.existsByTaskIdAndEmployeeId(101L, 201L)).thenReturn(false);
            when(taskAssignmentRepository.save(any(TaskAssignment.class))).thenAnswer(inv -> inv.getArgument(0));

            TaskAssignment assignment = taskAssignmentService.assignEmployeeToTask(101L, 201L);

            assertThat(assignment).isNotNull();
            assertThat(assignment.getTask().getProject().getId()).isEqualTo(50L);
            assertThat(assignment.getEmployee().getId()).isEqualTo(201L);
            verify(projectMembershipRepository).existsByProjectIdAndEmployeeId(50L, 201L);
            verify(taskAssignmentRepository).save(any(TaskAssignment.class));
        }

        @Test
        @DisplayName("3. Project Task + Employee from another Project -> rejected with IllegalArgumentException")
        void shouldRejectAssignmentWhenEmployeeBelongsToDifferentProject() {
            when(taskRepository.findById(101L)).thenReturn(Optional.of(projectATask));
            when(userRepository.findById(202L)).thenReturn(Optional.of(otherProjectEmployee));
            when(projectMembershipRepository.existsByProjectIdAndEmployeeId(50L, 202L)).thenReturn(false);

            assertThatThrownBy(() -> taskAssignmentService.assignEmployeeToTask(101L, 202L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Employee must be a member of project: 50");

            verify(projectMembershipRepository).existsByProjectIdAndEmployeeId(50L, 202L);
            verify(taskAssignmentRepository, never()).save(any());
        }

        @Test
        @DisplayName("4. Project Task + Employee with no membership -> rejected with IllegalArgumentException")
        void shouldRejectAssignmentWhenEmployeeHasNoProjectMembership() {
            when(taskRepository.findById(101L)).thenReturn(Optional.of(projectATask));
            when(userRepository.findById(203L)).thenReturn(Optional.of(nonMemberEmployee));
            when(projectMembershipRepository.existsByProjectIdAndEmployeeId(50L, 203L)).thenReturn(false);

            assertThatThrownBy(() -> taskAssignmentService.assignEmployeeToTask(101L, 203L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Employee must be a member of project: 50");

            verify(taskAssignmentRepository, never()).save(any());
        }

        @Test
        @DisplayName("5. Project A membership must not satisfy Project B task assignment")
        void shouldRejectWhenMemberOfProjectATriesToTakeProjectBTask() {
            when(taskRepository.findById(102L)).thenReturn(Optional.of(projectBTask));
            when(userRepository.findById(201L)).thenReturn(Optional.of(memberEmployee));
            when(projectMembershipRepository.existsByProjectIdAndEmployeeId(60L, 201L)).thenReturn(false);

            assertThatThrownBy(() -> taskAssignmentService.assignEmployeeToTask(102L, 201L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Employee must be a member of project: 60");

            verify(taskAssignmentRepository, never()).save(any());
        }

        @Test
        @DisplayName("6. Duplicate assignment behavior remains unchanged (IllegalStateException)")
        void shouldRejectDuplicateAssignmentForProjectTask() {
            when(taskRepository.findById(101L)).thenReturn(Optional.of(projectATask));
            when(userRepository.findById(201L)).thenReturn(Optional.of(memberEmployee));
            when(projectMembershipRepository.existsByProjectIdAndEmployeeId(50L, 201L)).thenReturn(true);
            when(taskAssignmentRepository.existsByTaskIdAndEmployeeId(101L, 201L)).thenReturn(true);

            assertThatThrownBy(() -> taskAssignmentService.assignEmployeeToTask(101L, 201L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Employee is already assigned to this task");

            verify(taskAssignmentRepository, never()).save(any());
        }

        @Test
        @DisplayName("7. Existing assignment lifecycle remains unchanged (unassign removes assignment)")
        void shouldUnassignEmployeeFromProjectTaskSuccessfully() {
            TaskAssignment assignment = new TaskAssignment(projectATask, memberEmployee);
            assignment.setId(301L);

            when(taskAssignmentRepository.findByTaskIdAndEmployeeId(101L, 201L)).thenReturn(Optional.of(assignment));

            TaskAssignment unassigned = taskAssignmentService.unassignEmployeeFromTask(101L, 201L);

            assertThat(unassigned).isNotNull();
            assertThat(unassigned.getId()).isEqualTo(301L);
            verify(taskAssignmentRepository).delete(assignment);
        }

        @Test
        @DisplayName("8. Removing assignment does not remove Project membership")
        void shouldVerifyUnassignDoesNotTouchProjectMembership() {
            TaskAssignment assignment = new TaskAssignment(projectATask, memberEmployee);
            assignment.setId(301L);

            when(taskAssignmentRepository.findByTaskIdAndEmployeeId(101L, 201L)).thenReturn(Optional.of(assignment));

            taskAssignmentService.unassignEmployeeFromTask(101L, 201L);

            verify(projectMembershipRepository, never()).delete(any());
            verify(projectMembershipRepository, never()).deleteById(any());
        }
    }
}
