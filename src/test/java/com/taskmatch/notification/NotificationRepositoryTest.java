package com.taskmatch.notification;

import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class NotificationRepositoryTest {

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    private User user1;
    private User user2;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        userRepository.deleteAll();

        user1 = userRepository.saveAndFlush(new User("user1@taskmatch.com", "pass123", Role.EMPLOYEE));
        user2 = userRepository.saveAndFlush(new User("user2@taskmatch.com", "pass123", Role.CANDIDATE));
    }

    @Test
    @DisplayName("Should persist notification with default unread state and timestamps")
    void shouldPersistNotificationWithDefaultUnreadState() {
        Notification notification = new Notification(user1, NotificationType.TASK_ASSIGNED, "Task 1", "You got a task");
        Notification saved = notificationRepository.saveAndFlush(notification);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getRecipient().getId()).isEqualTo(user1.getId());
        assertThat(saved.getType()).isEqualTo(NotificationType.TASK_ASSIGNED);
        assertThat(saved.getTitle()).isEqualTo("Task 1");
        assertThat(saved.getMessage()).isEqualTo("You got a task");
        assertThat(saved.isRead()).isFalse();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getReadAt()).isNull();
    }

    @Test
    @DisplayName("Should persist and retrieve all notification types correctly")
    void shouldPersistNotificationType() {
        Notification n1 = notificationRepository.saveAndFlush(new Notification(user1, NotificationType.TASK_STATUS_CHANGED, "Status", "Changed"));
        Notification n2 = notificationRepository.saveAndFlush(new Notification(user1, NotificationType.APPLICATION_STATUS_CHANGED, "App", "Updated"));
        Notification n3 = notificationRepository.saveAndFlush(new Notification(user1, NotificationType.PROJECT_MEMBERSHIP_CHANGED, "Project", "Joined"));
        Notification n4 = notificationRepository.saveAndFlush(new Notification(user1, NotificationType.TEAM_SELECTED, "Team", "Selected"));

        assertThat(notificationRepository.findById(n1.getId()).orElseThrow().getType()).isEqualTo(NotificationType.TASK_STATUS_CHANGED);
        assertThat(notificationRepository.findById(n2.getId()).orElseThrow().getType()).isEqualTo(NotificationType.APPLICATION_STATUS_CHANGED);
        assertThat(notificationRepository.findById(n3.getId()).orElseThrow().getType()).isEqualTo(NotificationType.PROJECT_MEMBERSHIP_CHANGED);
        assertThat(notificationRepository.findById(n4.getId()).orElseThrow().getType()).isEqualTo(NotificationType.TEAM_SELECTED);
    }

    @Test
    @DisplayName("Should find notifications for user ordered by createdAt descending")
    void shouldFindNotificationsByRecipientIdOrderedByCreatedAtDesc() throws InterruptedException {
        Notification n1 = new Notification(user1, NotificationType.TASK_ASSIGNED, "First", "First message");
        notificationRepository.saveAndFlush(n1);

        Thread.sleep(10);

        Notification n2 = new Notification(user1, NotificationType.TASK_ASSIGNED, "Second", "Second message");
        notificationRepository.saveAndFlush(n2);

        Page<Notification> page = notificationRepository.findByRecipientIdOrderByCreatedAtDesc(
                user1.getId(),
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt"))
        );

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent().get(0).getTitle()).isEqualTo("Second");
        assertThat(page.getContent().get(1).getTitle()).isEqualTo("First");
    }

    @Test
    @DisplayName("Should find only unread notifications for recipient")
    void shouldFindUnreadNotificationsOnly() {
        Notification unread = new Notification(user1, NotificationType.TASK_ASSIGNED, "Unread", "Msg");
        Notification read = new Notification(user1, NotificationType.TASK_ASSIGNED, "Read", "Msg");
        read.markAsRead();

        notificationRepository.saveAndFlush(unread);
        notificationRepository.saveAndFlush(read);

        Page<Notification> page = notificationRepository.findByRecipientIdAndReadFalseOrderByCreatedAtDesc(
                user1.getId(),
                PageRequest.of(0, 10)
        );

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).getTitle()).isEqualTo("Unread");
        assertThat(page.getContent().get(0).isRead()).isFalse();
    }

    @Test
    @DisplayName("Should count unread notifications accurately")
    void shouldCountUnreadNotificationsAccurately() {
        Notification n1 = new Notification(user1, NotificationType.TASK_ASSIGNED, "T1", "M1");
        Notification n2 = new Notification(user1, NotificationType.TASK_ASSIGNED, "T2", "M2");
        Notification n3 = new Notification(user1, NotificationType.TASK_ASSIGNED, "T3", "M3");
        n3.markAsRead();

        // Notification for user2 to ensure isolation
        Notification nUser2 = new Notification(user2, NotificationType.TASK_ASSIGNED, "T4", "M4");

        notificationRepository.saveAndFlush(n1);
        notificationRepository.saveAndFlush(n2);
        notificationRepository.saveAndFlush(n3);
        notificationRepository.saveAndFlush(nUser2);

        long user1Unread = notificationRepository.countByRecipientIdAndReadFalse(user1.getId());
        long user2Unread = notificationRepository.countByRecipientIdAndReadFalse(user2.getId());

        assertThat(user1Unread).isEqualTo(2);
        assertThat(user2Unread).isEqualTo(1);
    }

    @Test
    @DisplayName("Should find by ID and recipient ID when matching")
    void shouldFindByIdAndRecipientIdWhenMatching() {
        Notification n = notificationRepository.saveAndFlush(
                new Notification(user1, NotificationType.TASK_ASSIGNED, "T1", "M1")
        );

        Optional<Notification> found = notificationRepository.findByIdAndRecipientId(n.getId(), user1.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(n.getId());
    }

    @Test
    @DisplayName("Should return empty when queried with another user's ID or nonexistent notification ID")
    void shouldReturnEmptyWhenIdOrRecipientMismatch() {
        Notification n = notificationRepository.saveAndFlush(
                new Notification(user1, NotificationType.TASK_ASSIGNED, "T1", "M1")
        );

        Optional<Notification> notFoundWrongUser = notificationRepository.findByIdAndRecipientId(n.getId(), user2.getId());
        Optional<Notification> notFoundNonExistent = notificationRepository.findByIdAndRecipientId(99999L, user1.getId());

        assertThat(notFoundWrongUser).isEmpty();
        assertThat(notFoundNonExistent).isEmpty();
    }

    @Test
    @DisplayName("Should bulk mark all as read for target user only")
    void shouldBulkMarkAllAsReadForTargetUserOnly() {
        Notification u1n1 = notificationRepository.saveAndFlush(new Notification(user1, NotificationType.TASK_ASSIGNED, "T1", "M1"));
        Notification u1n2 = notificationRepository.saveAndFlush(new Notification(user1, NotificationType.TASK_ASSIGNED, "T2", "M2"));
        Notification u2n1 = notificationRepository.saveAndFlush(new Notification(user2, NotificationType.TASK_ASSIGNED, "T3", "M3"));

        int updated = notificationRepository.markAllAsReadByRecipientId(user1.getId(), LocalDateTime.now());

        assertThat(updated).isEqualTo(2);
        assertThat(notificationRepository.countByRecipientIdAndReadFalse(user1.getId())).isEqualTo(0);
        assertThat(notificationRepository.countByRecipientIdAndReadFalse(user2.getId())).isEqualTo(1);
    }

    @Test
    @DisplayName("Should support pagination limits and page navigation")
    void shouldSupportPaginationLimits() {
        for (int i = 1; i <= 5; i++) {
            notificationRepository.saveAndFlush(
                    new Notification(user1, NotificationType.TASK_ASSIGNED, "Title " + i, "Msg " + i)
            );
        }

        Page<Notification> page0 = notificationRepository.findByRecipientIdOrderByCreatedAtDesc(
                user1.getId(),
                PageRequest.of(0, 2)
        );
        Page<Notification> page1 = notificationRepository.findByRecipientIdOrderByCreatedAtDesc(
                user1.getId(),
                PageRequest.of(1, 2)
        );
        Page<Notification> page2 = notificationRepository.findByRecipientIdOrderByCreatedAtDesc(
                user1.getId(),
                PageRequest.of(2, 2)
        );

        assertThat(page0.getNumberOfElements()).isEqualTo(2);
        assertThat(page1.getNumberOfElements()).isEqualTo(2);
        assertThat(page2.getNumberOfElements()).isEqualTo(1);
        assertThat(page0.getTotalElements()).isEqualTo(5);
        assertThat(page0.getTotalPages()).isEqualTo(3);
    }
}
