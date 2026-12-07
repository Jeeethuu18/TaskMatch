package com.taskmatch.recommendation;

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
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Non-transactional integration test verifying manager project-task ownership checks
 * execute cleanly without LazyInitializationException under spring.jpa.open-in-view=false.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ManagerTaskRecommendationOpenInViewIntegrationTest {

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
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Test
    void managerCanAccessTaskRecommendationsAndSkillMatchWithoutLazyInitializationException() throws Exception {
        User ownerManager = userRepository.saveAndFlush(new User("owner.osiv@taskmatch.test", passwordEncoder.encode("Password123!"), Role.MANAGER));
        User otherManager = userRepository.saveAndFlush(new User("other.osiv@taskmatch.test", passwordEncoder.encode("Password123!"), Role.MANAGER));
        User employee = userRepository.saveAndFlush(new User("emp.osiv@taskmatch.test", passwordEncoder.encode("Password123!"), Role.EMPLOYEE));

        Project project = projectRepository.saveAndFlush(
                new Project("OSIV Project", "Desc", ownerManager, ProjectStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusMonths(1))
        );
        projectMembershipRepository.saveAndFlush(new ProjectMembership(project, employee, ProjectMembershipRole.MEMBER));
        Task task = taskRepository.saveAndFlush(
                new Task("OSIV Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 8, LocalDate.now().plusDays(7), project)
        );

        String ownerToken = jwtService.generateToken(ownerManager);
        String otherToken = jwtService.generateToken(otherManager);

        mockMvc.perform(get("/api/recommendations/tasks/" + task.getId() + "/employees")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetId").value(task.getId().intValue()));

        mockMvc.perform(get("/api/recommendations/tasks/" + task.getId() + "/employees")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/" + task.getId() + "/match/" + employee.getId())
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId").value(task.getId().intValue()));

        mockMvc.perform(get("/api/tasks/" + task.getId() + "/match/" + employee.getId())
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());
    }
}
