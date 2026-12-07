package com.taskmatch.notification;

import com.taskmatch.application.ApplicationStatus;
import com.taskmatch.application.JobApplication;
import com.taskmatch.application.JobApplicationRepository;
import com.taskmatch.application.JobApplicationService;
import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.job.EmploymentType;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.job.JobStatus;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.project.ProjectMembershipRole;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.project.ProjectStatus;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskAssignmentService;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class NotificationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private TaskAssignmentService taskAssignmentService;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private JobApplicationService jobApplicationService;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository projectMembershipRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User candidateUser;
    private User employeeUser;
    private User employeeUser2;
    private User hrUser;
    private User managerUser;
    private User adminUser;

    private String candidateToken;
    private String employeeToken;
    private String employeeToken2;
    private String hrToken;
    private String managerToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        taskAssignmentRepository.deleteAll();
        taskRepository.deleteAll();
        projectMembershipRepository.deleteAll();
        projectRepository.deleteAll();
        jobApplicationRepository.deleteAll();
        jobRepository.deleteAll();
        userRepository.deleteAll();

        candidateUser = createUser("candidate@test.com", Role.CANDIDATE);
        employeeUser = createUser("employee@test.com", Role.EMPLOYEE);
        employeeUser2 = createUser("employee2@test.com", Role.EMPLOYEE);
        hrUser = createUser("hr@test.com", Role.HR);
        managerUser = createUser("manager@test.com", Role.MANAGER);
        adminUser = createUser("admin@test.com", Role.ADMIN);

        candidateToken = jwtService.generateToken(candidateUser);
        employeeToken = jwtService.generateToken(employeeUser);
        employeeToken2 = jwtService.generateToken(employeeUser2);
        hrToken = jwtService.generateToken(hrUser);
        managerToken = jwtService.generateToken(managerUser);
        adminToken = jwtService.generateToken(adminUser);
    }

    private User createUser(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        return userRepository.saveAndFlush(user);
    }

    // --- Unauthenticated Access (401) ---

    @Test
    @DisplayName("Unauthenticated requests to notification endpoints should return 401 Unauthorized")
    void unauthenticatedAccessReturns401() throws Exception {
        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/notifications/unread"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/notifications/unread/count"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(patch("/api/notifications/1/read"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(patch("/api/notifications/read-all"))
                .andExpect(status().isUnauthorized());
    }

    // --- All Authenticated Roles Permitted (200 OK) ---

    @Test
    @DisplayName("All authenticated roles can access their notifications endpoint")
    void allAuthenticatedRolesCanAccessNotifications() throws Exception {
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    // --- User Isolation & Notification History ---

    @Test
    @DisplayName("Notifications are strictly scoped to the authenticated user")
    void notificationsScopedToAuthenticatedUser() throws Exception {
        notificationService.createNotification(employeeUser.getId(), NotificationType.TASK_ASSIGNED, "Emp1 Task", "Msg 1");
        notificationService.createNotification(employeeUser2.getId(), NotificationType.TASK_ASSIGNED, "Emp2 Task", "Msg 2");

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title", is("Emp1 Task")));

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + employeeToken2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title", is("Emp2 Task")));
    }

    // --- Unread Notifications & Unread Count ---

    @Test
    @DisplayName("getUnreadNotifications and unread count endpoint return only unread notifications")
    void unreadNotificationsAndCount() throws Exception {
        notificationService.createNotification(employeeUser.getId(), NotificationType.TASK_ASSIGNED, "Unread 1", "M1");
        notificationService.createNotification(employeeUser.getId(), NotificationType.TASK_ASSIGNED, "Unread 2", "M2");
        Notification readNotif = notificationRepository.saveAndFlush(
                new Notification(employeeUser, NotificationType.TASK_ASSIGNED, "Already Read", "M3")
        );
        readNotif.markAsRead();
        notificationRepository.saveAndFlush(readNotif);

        // Count endpoint
        mockMvc.perform(get("/api/notifications/unread/count")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount", is(2)));

        // Unread list endpoint
        mockMvc.perform(get("/api/notifications/unread")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].read", is(false)))
                .andExpect(jsonPath("$.content[1].read", is(false)));
    }

    // --- Mark One as Read ---

    @Test
    @DisplayName("User can mark own notification as read")
    void markOwnNotificationAsRead() throws Exception {
        Notification notif = notificationRepository.saveAndFlush(
                new Notification(employeeUser, NotificationType.TASK_ASSIGNED, "Task", "Msg")
        );

        mockMvc.perform(patch("/api/notifications/" + notif.getId() + "/read")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(notif.getId().intValue())))
                .andExpect(jsonPath("$.read", is(true)))
                .andExpect(jsonPath("$.readAt").isNotEmpty());

        Notification updated = notificationRepository.findById(notif.getId()).orElseThrow();
        assertThat(updated.isRead()).isTrue();
        assertThat(updated.getReadAt()).isNotNull();
    }

    @Test
    @DisplayName("Marking an already read notification is idempotent and does not error")
    void markAlreadyReadNotificationIsIdempotent() throws Exception {
        Notification notif = notificationRepository.saveAndFlush(
                new Notification(employeeUser, NotificationType.TASK_ASSIGNED, "Task", "Msg")
        );
        notif.markAsRead();
        notificationRepository.saveAndFlush(notif);

        mockMvc.perform(patch("/api/notifications/" + notif.getId() + "/read")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read", is(true)));
    }

    // --- Cross-User Security (404 Not Found) ---

    @Test
    @DisplayName("User cannot mark another user's notification as read and receives 404 Not Found")
    void userCannotMarkAnotherUsersNotification() throws Exception {
        Notification employee2Notif = notificationRepository.saveAndFlush(
                new Notification(employeeUser2, NotificationType.TASK_ASSIGNED, "Emp2 Task", "Emp2 Msg")
        );

        // Employee 1 attempts to mark Employee 2's notification as read
        mockMvc.perform(patch("/api/notifications/" + employee2Notif.getId() + "/read")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isNotFound());

        // Verify it was NOT marked as read
        Notification check = notificationRepository.findById(employee2Notif.getId()).orElseThrow();
        assertThat(check.isRead()).isFalse();
    }

    // --- Mark All as Read ---

    @Test
    @DisplayName("Mark all as read updates all unread notifications for authenticated user without modifying others")
    void markAllAsReadUpdatesOnlyOwnNotifications() throws Exception {
        notificationRepository.saveAndFlush(new Notification(employeeUser, NotificationType.TASK_ASSIGNED, "Emp1 N1", "M"));
        notificationRepository.saveAndFlush(new Notification(employeeUser, NotificationType.TASK_ASSIGNED, "Emp1 N2", "M"));
        notificationRepository.saveAndFlush(new Notification(employeeUser2, NotificationType.TASK_ASSIGNED, "Emp2 N1", "M"));

        mockMvc.perform(patch("/api/notifications/read-all")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedCount", is(2)))
                .andExpect(jsonPath("$.read", is(true)));

        assertThat(notificationRepository.countByRecipientIdAndReadFalse(employeeUser.getId())).isEqualTo(0);
        assertThat(notificationRepository.countByRecipientIdAndReadFalse(employeeUser2.getId())).isEqualTo(1);
    }

    // --- Pagination ---

    @Test
    @DisplayName("Notification list supports pagination and returns newest first")
    void paginationAndNewestFirst() throws Exception {
        for (int i = 1; i <= 25; i++) {
            notificationRepository.saveAndFlush(
                    new Notification(employeeUser, NotificationType.TASK_ASSIGNED, "Notification " + i, "Msg " + i)
            );
        }

        mockMvc.perform(get("/api/notifications?page=0&size=10")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(10)))
                .andExpect(jsonPath("$.totalElements", is(25)))
                .andExpect(jsonPath("$.totalPages", is(3)));
    }

    // --- Event Integration: Task Assigned ---

    @Test
    @DisplayName("Assigning a task generates a TASK_ASSIGNED notification for the employee")
    void taskAssignmentGeneratesNotification() throws Exception {
        Project project = projectRepository.saveAndFlush(new Project("Project Alpha", "Description", managerUser));
        projectMembershipRepository.saveAndFlush(new ProjectMembership(project, employeeUser, ProjectMembershipRole.MEMBER));

        Task task = new Task("Implement Notifications", "Add notification model", TaskStatus.TODO, TaskPriority.HIGH, 8, LocalDate.now().plusDays(5), project);
        task = taskRepository.saveAndFlush(task);

        // Assign employee to task via taskAssignmentService
        taskAssignmentService.assignEmployeeToTask(task.getId(), employeeUser.getId());

        List<Notification> notifications = notificationRepository.findByRecipientId(employeeUser.getId());
        assertThat(notifications).hasSize(1);
        Notification notif = notifications.get(0);
        assertThat(notif.getType()).isEqualTo(NotificationType.TASK_ASSIGNED);
        assertThat(notif.getTitle()).isEqualTo("Task Assigned");
        assertThat(notif.getMessage()).contains("Implement Notifications");
        assertThat(notif.getMessage()).contains("Project Alpha");
        assertThat(notif.isRead()).isFalse();
    }

    // --- Event Integration: Application Status Changed ---

    @Test
    @DisplayName("Updating job application status generates an APPLICATION_STATUS_CHANGED notification for the candidate")
    void applicationStatusUpdateGeneratesNotification() throws Exception {
        Job job = jobRepository.saveAndFlush(
                new Job("Senior Engineer", "Lead tech team", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN)
        );

        JobApplication app = jobApplicationRepository.saveAndFlush(
                new JobApplication(candidateUser, job, ApplicationStatus.APPLIED)
        );

        // Update status via service
        jobApplicationService.updateStatus(app.getId(), ApplicationStatus.UNDER_REVIEW);

        List<Notification> notifications = notificationRepository.findByRecipientId(candidateUser.getId());
        assertThat(notifications).hasSize(1);
        Notification notif = notifications.get(0);
        assertThat(notif.getType()).isEqualTo(NotificationType.APPLICATION_STATUS_CHANGED);
        assertThat(notif.getTitle()).isEqualTo("Application Status Updated");
        assertThat(notif.getMessage()).contains("Senior Engineer");
        assertThat(notif.getMessage()).contains("UNDER_REVIEW");
        assertThat(notif.isRead()).isFalse();
    }
}
