package com.taskmatch.task;

import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.project.ProjectMembershipRole;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.project.ProjectStatus;
import com.taskmatch.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Non-transactional integration test verifying task assignment read endpoints
 * execute cleanly without LazyInitializationException under spring.jpa.open-in-view=false.
 */
@SpringBootTest
@AutoConfigureMockMvc
class TaskAssignmentOpenInViewIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository projectMembershipRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Test
    void taskAssignmentReadEndpointsExecuteWithoutLazyInitializationException() throws Exception {
        User manager = userRepository.saveAndFlush(new User("mgr.ta.osiv@taskmatch.test", passwordEncoder.encode("Password123!"), Role.MANAGER));
        User employee = userRepository.saveAndFlush(new User("emp.ta.osiv@taskmatch.test", passwordEncoder.encode("Password123!"), Role.EMPLOYEE));

        Project project = projectRepository.saveAndFlush(
                new Project("TA OSIV Project", "Desc", manager, ProjectStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusMonths(1))
        );
        projectMembershipRepository.saveAndFlush(new ProjectMembership(project, employee, ProjectMembershipRole.MEMBER));

        Task task = taskRepository.saveAndFlush(
                new Task("TA OSIV Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 8, LocalDate.now().plusDays(5), project)
        );
        TaskAssignment assignment = taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, employee));

        String employeeToken = jwtService.generateToken(employee);
        String managerToken = jwtService.generateToken(manager);

        mockMvc.perform(get("/api/task-assignments/task/" + task.getId())
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(assignment.getId().intValue())))
                .andExpect(jsonPath("$[0].taskId", is(task.getId().intValue())))
                .andExpect(jsonPath("$[0].taskTitle", is("TA OSIV Task")))
                .andExpect(jsonPath("$[0].employeeId", is(employee.getId().intValue())));

        mockMvc.perform(get("/api/task-assignments/" + assignment.getId())
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId", is(task.getId().intValue())))
                .andExpect(jsonPath("$.taskTitle", is("TA OSIV Task")))
                .andExpect(jsonPath("$.employeeId", is(employee.getId().intValue())));

        mockMvc.perform(get("/api/task-assignments/employee/" + employee.getId())
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].taskTitle", is("TA OSIV Task")));

        mockMvc.perform(get("/api/task-assignments/task/" + task.getId() + "/employee/" + employee.getId())
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskTitle", is("TA OSIV Task")));

        mockMvc.perform(get("/api/task-assignments")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].taskTitle", is("TA OSIV Task")));
    }
}
