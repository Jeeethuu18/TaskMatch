package com.taskmatch.user;

import com.taskmatch.entity.User;
import com.taskmatch.user.dto.AddUserSkillRequest;
import com.taskmatch.user.dto.UpdateUserSkillRequest;
import com.taskmatch.user.dto.UserSkillResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/profile/skills")
public class UserSkillController {

    private final UserSkillService userSkillService;

    public UserSkillController(UserSkillService userSkillService) {
        this.userSkillService = userSkillService;
    }

    private User getAuthenticatedUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof User user)) {
            throw new IllegalStateException("Authenticated user not found in SecurityContext");
        }
        return user;
    }

    @GetMapping
    public ResponseEntity<List<UserSkillResponse>> getUserSkills(Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        List<UserSkill> skills = userSkillService.getUserSkills(user.getId());
        List<UserSkillResponse> response = skills.stream()
                .map(UserSkillResponse::from)
                .toList();
        return ResponseEntity.ok(response);
    }

    @PostMapping
    public ResponseEntity<UserSkillResponse> addSkill(
            Authentication authentication,
            @Valid @RequestBody AddUserSkillRequest request
    ) {
        User user = getAuthenticatedUser(authentication);
        UserSkill created = userSkillService.addSkill(user.getId(), request.getSkillId(), request.getProficiency());
        return ResponseEntity.status(HttpStatus.CREATED).body(UserSkillResponse.from(created));
    }

    @GetMapping("/{skillId}")
    public ResponseEntity<UserSkillResponse> getUserSkill(
            Authentication authentication,
            @PathVariable Long skillId
    ) {
        User user = getAuthenticatedUser(authentication);
        UserSkill skill = userSkillService.getUserSkill(user.getId(), skillId);
        return ResponseEntity.ok(UserSkillResponse.from(skill));
    }

    @PutMapping("/{skillId}")
    public ResponseEntity<UserSkillResponse> updateSkillProficiency(
            Authentication authentication,
            @PathVariable Long skillId,
            @Valid @RequestBody UpdateUserSkillRequest request
    ) {
        User user = getAuthenticatedUser(authentication);
        UserSkill updated = userSkillService.updateSkillProficiency(user.getId(), skillId, request.getProficiency());
        return ResponseEntity.ok(UserSkillResponse.from(updated));
    }

    @DeleteMapping("/{skillId}")
    public ResponseEntity<Void> removeSkill(
            Authentication authentication,
            @PathVariable Long skillId
    ) {
        User user = getAuthenticatedUser(authentication);
        userSkillService.removeSkill(user.getId(), skillId);
        return ResponseEntity.noContent().build();
    }
}
