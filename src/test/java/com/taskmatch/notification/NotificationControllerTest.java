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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationControllerTest {

    @Mock
    private NotificationService notificationService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private Authentication authentication;

    private NotificationController controller;
    private User testUser;

    @BeforeEach
    void setUp() {
        controller = new NotificationController(notificationService, userRepository);
        testUser = new User("emp@taskmatch.com", "pass", Role.EMPLOYEE);
        ReflectionTestUtils.setField(testUser, "id", 100L);
    }

    private void mockAuthenticationUser() {
        when(authentication.getPrincipal()).thenReturn(testUser);
    }

    @Test
    @DisplayName("getNotifications should return paged notifications for authenticated user")
    void getNotificationsSuccess() {
        mockAuthenticationUser();
        NotificationResponse dto = new NotificationResponse(1L, NotificationType.TASK_ASSIGNED, "Title", "Msg", false, LocalDateTime.now(), null);
        Page<NotificationResponse> mockPage = new PageImpl<>(List.of(dto));

        when(notificationService.getUserNotifications(eq(100L), any(Pageable.class))).thenReturn(mockPage);

        ResponseEntity<Page<NotificationResponse>> response = controller.getNotifications(authentication, 0, 20);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockPage);
        verify(notificationService).getUserNotifications(eq(100L), any(Pageable.class));
    }

    @Test
    @DisplayName("getNotifications should reject negative page index with 400")
    void getNotificationsNegativePage() {
        mockAuthenticationUser();
        assertThatThrownBy(() -> controller.getNotifications(authentication, -1, 20))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Page index must not be less than zero");
    }

    @Test
    @DisplayName("getNotifications should reject page size exceeding 100 with 400")
    void getNotificationsSizeExceedsMax() {
        mockAuthenticationUser();
        assertThatThrownBy(() -> controller.getNotifications(authentication, 0, 101))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Page size must be between 1 and 100");
    }

    @Test
    @DisplayName("getUnreadNotifications should return paged unread notifications")
    void getUnreadNotificationsSuccess() {
        mockAuthenticationUser();
        NotificationResponse dto = new NotificationResponse(2L, NotificationType.APPLICATION_STATUS_CHANGED, "App", "Msg", false, LocalDateTime.now(), null);
        Page<NotificationResponse> mockPage = new PageImpl<>(List.of(dto));

        when(notificationService.getUnreadNotifications(eq(100L), any(Pageable.class))).thenReturn(mockPage);

        ResponseEntity<Page<NotificationResponse>> response = controller.getUnreadNotifications(authentication, null, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockPage);
        verify(notificationService).getUnreadNotifications(eq(100L), any(Pageable.class));
    }

    @Test
    @DisplayName("getUnreadCount should return unread notification count")
    void getUnreadCountSuccess() {
        mockAuthenticationUser();
        UnreadNotificationCountResponse countResponse = new UnreadNotificationCountResponse(5L);
        when(notificationService.getUnreadNotificationCount(100L)).thenReturn(countResponse);

        ResponseEntity<UnreadNotificationCountResponse> response = controller.getUnreadCount(authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(countResponse);
        verify(notificationService).getUnreadNotificationCount(100L);
    }

    @Test
    @DisplayName("markAsRead should delegate to service and return 200 OK")
    void markAsReadSuccess() {
        mockAuthenticationUser();
        NotificationResponse readDto = new NotificationResponse(5L, NotificationType.TASK_ASSIGNED, "T", "M", true, LocalDateTime.now(), LocalDateTime.now());
        when(notificationService.markAsRead(5L, 100L)).thenReturn(readDto);

        ResponseEntity<NotificationResponse> response = controller.markAsRead(authentication, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(readDto);
        verify(notificationService).markAsRead(5L, 100L);
    }

    @Test
    @DisplayName("markAsRead should propagate ResourceNotFoundException (404) for unauthorized or missing notification")
    void markAsReadNotFound() {
        mockAuthenticationUser();
        when(notificationService.markAsRead(99L, 100L))
                .thenThrow(new ResourceNotFoundException("Notification not found with ID: 99"));

        assertThatThrownBy(() -> controller.markAsRead(authentication, 99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Notification not found with ID: 99");
    }

    @Test
    @DisplayName("markAllAsRead should delegate to service and return 200 OK")
    void markAllAsReadSuccess() {
        mockAuthenticationUser();
        MarkNotificationReadResponse bulkDto = new MarkNotificationReadResponse(3, "3 notifications marked as read");
        when(notificationService.markAllAsRead(100L)).thenReturn(bulkDto);

        ResponseEntity<MarkNotificationReadResponse> response = controller.markAllAsRead(authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(bulkDto);
        verify(notificationService).markAllAsRead(100L);
    }

    @Test
    @DisplayName("Endpoints should reject null authentication with AccessDeniedException")
    void unauthenticatedThrowsAccessDenied() {
        assertThatThrownBy(() -> controller.getNotifications(null, 0, 20))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Authentication is required");
    }

    @Test
    @DisplayName("Controller should resolve user by email when principal is string or UserDetails")
    void shouldResolveUserByEmail() {
        when(authentication.getPrincipal()).thenReturn("emp@taskmatch.com");
        when(userRepository.findByEmail("emp@taskmatch.com")).thenReturn(Optional.of(testUser));

        when(notificationService.getUnreadNotificationCount(100L)).thenReturn(new UnreadNotificationCountResponse(0));

        ResponseEntity<UnreadNotificationCountResponse> response = controller.getUnreadCount(authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(userRepository).findByEmail("emp@taskmatch.com");
    }
}
