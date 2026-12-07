package com.taskmatch.notification;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.notification.dto.MarkNotificationReadResponse;
import com.taskmatch.notification.dto.NotificationResponse;
import com.taskmatch.notification.dto.UnreadNotificationCountResponse;
import com.taskmatch.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private NotificationService notificationService;

    private User recipient;

    @BeforeEach
    void setUp() {
        recipient = new User("emp@taskmatch.com", "secret", Role.EMPLOYEE);
        ReflectionTestUtils.setField(recipient, "id", 100L);
    }

    @Test
    @DisplayName("createNotification should succeed with valid parameters")
    void createNotificationSuccess() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(recipient));

        Notification saved = new Notification(recipient, NotificationType.TASK_ASSIGNED, "Task Assigned", "You are assigned");
        ReflectionTestUtils.setField(saved, "id", 1L);
        when(notificationRepository.save(any(Notification.class))).thenReturn(saved);

        NotificationResponse response = notificationService.createNotification(
                100L,
                NotificationType.TASK_ASSIGNED,
                "Task Assigned",
                "You are assigned"
        );

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getType()).isEqualTo(NotificationType.TASK_ASSIGNED);
        assertThat(response.getTitle()).isEqualTo("Task Assigned");
        assertThat(response.getMessage()).isEqualTo("You are assigned");
        assertThat(response.isRead()).isFalse();
        verify(notificationRepository).save(any(Notification.class));
    }

    @Test
    @DisplayName("createNotification should fail when recipientUserId is null")
    void createNotificationNullRecipient() {
        assertThatThrownBy(() -> notificationService.createNotification(null, NotificationType.TASK_ASSIGNED, "Title", "Msg"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Recipient user ID must not be null");
    }

    @Test
    @DisplayName("createNotification should fail when NotificationType is null")
    void createNotificationNullType() {
        assertThatThrownBy(() -> notificationService.createNotification(100L, null, "Title", "Msg"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Notification type must not be null");
    }

    @Test
    @DisplayName("createNotification should fail when title is blank")
    void createNotificationBlankTitle() {
        assertThatThrownBy(() -> notificationService.createNotification(100L, NotificationType.TASK_ASSIGNED, "  ", "Msg"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Notification title must not be blank");
    }

    @Test
    @DisplayName("createNotification should fail when message is blank")
    void createNotificationBlankMessage() {
        assertThatThrownBy(() -> notificationService.createNotification(100L, NotificationType.TASK_ASSIGNED, "Title", ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Notification message must not be blank");
    }

    @Test
    @DisplayName("createNotification should fail when recipient is not found")
    void createNotificationRecipientNotFound() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> notificationService.createNotification(999L, NotificationType.TASK_ASSIGNED, "Title", "Msg"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User not found with ID: 999");
    }

    @Test
    @DisplayName("getUserNotifications should return paged responses")
    void getUserNotificationsSuccess() {
        Notification n = new Notification(recipient, NotificationType.TASK_ASSIGNED, "T1", "M1");
        ReflectionTestUtils.setField(n, "id", 1L);
        Page<Notification> page = new PageImpl<>(List.of(n));

        Pageable pageable = PageRequest.of(0, 10);
        when(notificationRepository.findByRecipientIdOrderByCreatedAtDesc(100L, pageable)).thenReturn(page);

        Page<NotificationResponse> result = notificationService.getUserNotifications(100L, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getTitle()).isEqualTo("T1");
        verify(notificationRepository).findByRecipientIdOrderByCreatedAtDesc(100L, pageable);
    }

    @Test
    @DisplayName("getUserNotifications should use default pageable when null")
    void getUserNotificationsDefaultPageable() {
        when(notificationRepository.findByRecipientIdOrderByCreatedAtDesc(eq(100L), any(Pageable.class)))
                .thenReturn(Page.empty());

        Page<NotificationResponse> result = notificationService.getUserNotifications(100L, null);

        assertThat(result).isNotNull();
        verify(notificationRepository).findByRecipientIdOrderByCreatedAtDesc(eq(100L), any(Pageable.class));
    }

    @Test
    @DisplayName("getUserNotifications should fail when userId is null")
    void getUserNotificationsNullUserId() {
        assertThatThrownBy(() -> notificationService.getUserNotifications(null, PageRequest.of(0, 10)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("User ID must not be null");
    }

    @Test
    @DisplayName("getUnreadNotifications should return paged unread responses")
    void getUnreadNotificationsSuccess() {
        Notification n = new Notification(recipient, NotificationType.APPLICATION_STATUS_CHANGED, "App", "Msg");
        ReflectionTestUtils.setField(n, "id", 2L);
        Page<Notification> page = new PageImpl<>(List.of(n));

        Pageable pageable = PageRequest.of(0, 5);
        when(notificationRepository.findByRecipientIdAndReadFalseOrderByCreatedAtDesc(100L, pageable)).thenReturn(page);

        Page<NotificationResponse> result = notificationService.getUnreadNotifications(100L, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(2L);
    }

    @Test
    @DisplayName("getUnreadNotifications should use default pageable when null")
    void getUnreadNotificationsDefaultPageable() {
        when(notificationRepository.findByRecipientIdAndReadFalseOrderByCreatedAtDesc(eq(100L), any(Pageable.class)))
                .thenReturn(Page.empty());

        Page<NotificationResponse> result = notificationService.getUnreadNotifications(100L, null);

        assertThat(result).isNotNull();
        verify(notificationRepository).findByRecipientIdAndReadFalseOrderByCreatedAtDesc(eq(100L), any(Pageable.class));
    }

    @Test
    @DisplayName("getUnreadNotifications should fail when userId is null")
    void getUnreadNotificationsNullUserId() {
        assertThatThrownBy(() -> notificationService.getUnreadNotifications(null, PageRequest.of(0, 10)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("User ID must not be null");
    }

    @Test
    @DisplayName("getUnreadNotificationCount should return count accurately")
    void getUnreadNotificationCountSuccess() {
        when(notificationRepository.countByRecipientIdAndReadFalse(100L)).thenReturn(7L);

        UnreadNotificationCountResponse countResponse = notificationService.getUnreadNotificationCount(100L);

        assertThat(countResponse.getUnreadCount()).isEqualTo(7L);
    }

    @Test
    @DisplayName("getUnreadNotificationCount should fail when userId is null")
    void getUnreadNotificationCountNullUserId() {
        assertThatThrownBy(() -> notificationService.getUnreadNotificationCount(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("User ID must not be null");
    }

    @Test
    @DisplayName("markAsRead should successfully mark unread notification as read")
    void markAsReadSuccess() {
        Notification n = new Notification(recipient, NotificationType.TASK_ASSIGNED, "Task", "Msg");
        ReflectionTestUtils.setField(n, "id", 10L);

        when(notificationRepository.findByIdAndRecipientId(10L, 100L)).thenReturn(Optional.of(n));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        NotificationResponse response = notificationService.markAsRead(10L, 100L);

        assertThat(response.isRead()).isTrue();
        assertThat(response.getReadAt()).isNotNull();
        verify(notificationRepository).save(n);
    }

    @Test
    @DisplayName("markAsRead should return already-read notification safely without re-saving")
    void markAsReadAlreadyRead() {
        Notification n = new Notification(recipient, NotificationType.TASK_ASSIGNED, "Task", "Msg");
        ReflectionTestUtils.setField(n, "id", 10L);
        n.markAsRead();
        LocalDateTime originalReadAt = n.getReadAt();

        when(notificationRepository.findByIdAndRecipientId(10L, 100L)).thenReturn(Optional.of(n));

        NotificationResponse response = notificationService.markAsRead(10L, 100L);

        assertThat(response.isRead()).isTrue();
        assertThat(response.getReadAt()).isEqualTo(originalReadAt);
        verify(notificationRepository, never()).save(any());
    }

    @Test
    @DisplayName("markAsRead should throw ResourceNotFoundException when notification ID not found")
    void markAsReadNotFound() {
        when(notificationRepository.findByIdAndRecipientId(999L, 100L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> notificationService.markAsRead(999L, 100L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Notification not found with ID: 999");
    }

    @Test
    @DisplayName("markAsRead should throw ResourceNotFoundException when notification belongs to another user")
    void markAsReadBelongsToOtherUser() {
        // Notification exists but repository query scoped to user 100L returns empty
        when(notificationRepository.findByIdAndRecipientId(20L, 100L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> notificationService.markAsRead(20L, 100L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Notification not found with ID: 20");
    }

    @Test
    @DisplayName("markAsRead should fail when notificationId is null")
    void markAsReadNullNotificationId() {
        assertThatThrownBy(() -> notificationService.markAsRead(null, 100L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Notification ID must not be null");
    }

    @Test
    @DisplayName("markAsRead should fail when userId is null")
    void markAsReadNullUserId() {
        assertThatThrownBy(() -> notificationService.markAsRead(1L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("User ID must not be null");
    }

    @Test
    @DisplayName("markAllAsRead should bulk update unread notifications and return count")
    void markAllAsReadSuccess() {
        when(notificationRepository.markAllAsReadByRecipientId(eq(100L), any(LocalDateTime.class))).thenReturn(4);

        MarkNotificationReadResponse response = notificationService.markAllAsRead(100L);

        assertThat(response.getUpdatedCount()).isEqualTo(4);
        assertThat(response.isRead()).isTrue();
        assertThat(response.getMessage()).contains("4 notifications marked as read");
        verify(notificationRepository).markAllAsReadByRecipientId(eq(100L), any(LocalDateTime.class));
    }

    @Test
    @DisplayName("markAllAsRead should fail when userId is null")
    void markAllAsReadNullUserId() {
        assertThatThrownBy(() -> notificationService.markAllAsRead(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("User ID must not be null");
    }
}
