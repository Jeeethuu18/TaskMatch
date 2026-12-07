package com.taskmatch.user;

import com.taskmatch.entity.User;
import com.taskmatch.user.dto.BasicProfileUpdateRequest;
import com.taskmatch.user.dto.ProfessionalProfileUpdateRequest;
import com.taskmatch.user.dto.UserProfileResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/profile")
public class UserProfileController {

    private final UserProfileService userProfileService;

    public UserProfileController(UserProfileService userProfileService) {
        this.userProfileService = userProfileService;
    }

    private User getAuthenticatedUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof User user)) {
            throw new IllegalStateException("Authenticated user not found in SecurityContext");
        }
        return user;
    }

    @GetMapping
    public ResponseEntity<UserProfileResponse> getProfile(Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        UserProfile profile = userProfileService.getProfile(user.getId());
        return ResponseEntity.ok(UserProfileResponse.from(profile));
    }

    @PostMapping
    public ResponseEntity<UserProfileResponse> createProfile(Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        UserProfile profile = userProfileService.createProfile(user.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(UserProfileResponse.from(profile));
    }

    @PutMapping("/basic")
    public ResponseEntity<UserProfileResponse> updateBasicInfo(
            Authentication authentication,
            @Valid @RequestBody BasicProfileUpdateRequest request
    ) {
        User user = getAuthenticatedUser(authentication);
        UserProfile updated = userProfileService.updateBasicInfo(
                user.getId(),
                request.getFirstName(),
                request.getLastName(),
                request.getPhone(),
                request.getLocation(),
                request.getBio()
        );
        return ResponseEntity.ok(UserProfileResponse.from(updated));
    }

    @PutMapping("/professional")
    public ResponseEntity<UserProfileResponse> updateProfessionalInfo(
            Authentication authentication,
            @Valid @RequestBody ProfessionalProfileUpdateRequest request
    ) {
        User user = getAuthenticatedUser(authentication);
        UserProfile updated = userProfileService.updateProfessionalInfo(
                user.getId(),
                request.getYearsOfExperience(),
                request.getCurrentJobTitle(),
                request.getEducation()
        );
        return ResponseEntity.ok(UserProfileResponse.from(updated));
    }
}
