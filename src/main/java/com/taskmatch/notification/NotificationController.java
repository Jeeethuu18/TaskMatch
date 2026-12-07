package com.taskmatch.notification;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.User;
import com.taskmatch.notification.dto.MarkNotificationReadResponse;
import com.taskmatch.notification.dto.NotificationResponse;
import com.taskmatch.notification.dto.UnreadNotificationCountResponse;
import com.taskmatch.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final UserRepository userRepository;

    public NotificationController(NotificationService notificationService, UserRepository userRepository) {
        this.notificationService = notificationService;
        this.userRepository = userRepository;
    }

    private User getAuthenticatedUser(Authentication authentication) {
        if (authentication == null) {
            throw new AccessDeniedException("Authentication is required");
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof User user) {
            return user;
        }
        String email;
        if (principal instanceof org.springframework.security.core.userdetails.UserDetails userDetails) {
            email = userDetails.getUsername();
        } else if (principal instanceof String emailStr) {
            email = emailStr;
        } else {
            email = authentication.getName();
        }
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }

    private Pageable createPageable(Integer page, Integer size) {
        int pageNum = (page != null) ? page : 0;
        int pageSize = (size != null) ? size : 20;

        if (pageNum < 0) {
            throw new IllegalArgumentException("Page index must not be less than zero");
        }
        if (pageSize <= 0 || pageSize > 100) {
            throw new IllegalArgumentException("Page size must be between 1 and 100");
        }

        return PageRequest.of(pageNum, pageSize, Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    @GetMapping
    public ResponseEntity<Page<NotificationResponse>> getNotifications(
            Authentication authentication,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size
    ) {
        User user = getAuthenticatedUser(authentication);
        Pageable pageable = createPageable(page, size);
        Page<NotificationResponse> result = notificationService.getUserNotifications(user.getId(), pageable);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/unread")
    public ResponseEntity<Page<NotificationResponse>> getUnreadNotifications(
            Authentication authentication,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size
    ) {
        User user = getAuthenticatedUser(authentication);
        Pageable pageable = createPageable(page, size);
        Page<NotificationResponse> result = notificationService.getUnreadNotifications(user.getId(), pageable);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/unread/count")
    public ResponseEntity<UnreadNotificationCountResponse> getUnreadCount(Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        UnreadNotificationCountResponse result = notificationService.getUnreadNotificationCount(user.getId());
        return ResponseEntity.ok(result);
    }

    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<NotificationResponse> markAsRead(
            Authentication authentication,
            @PathVariable Long notificationId
    ) {
        User user = getAuthenticatedUser(authentication);
        NotificationResponse result = notificationService.markAsRead(notificationId, user.getId());
        return ResponseEntity.ok(result);
    }

    @PatchMapping("/read-all")
    public ResponseEntity<MarkNotificationReadResponse> markAllAsRead(Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        MarkNotificationReadResponse result = notificationService.markAllAsRead(user.getId());
        return ResponseEntity.ok(result);
    }
}
