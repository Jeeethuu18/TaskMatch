package com.taskmatch.task.controller;

import com.taskmatch.task.dto.TaskSkillCreateRequest;
import com.taskmatch.task.dto.TaskSkillResponse;
import com.taskmatch.task.dto.TaskSkillUpdateRequest;
import com.taskmatch.task.service.TaskSkillService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import com.taskmatch.config.OwnershipSecurityHelper;
import org.springframework.beans.factory.annotation.Autowired;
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
import java.util.Objects;

@RestController
@RequestMapping("/api/tasks/{taskId}/skills")
public class TaskSkillController {

    private final TaskSkillService taskSkillService;
    private final OwnershipSecurityHelper securityHelper;

    @Autowired
    public TaskSkillController(TaskSkillService taskSkillService, OwnershipSecurityHelper securityHelper) {
        this.taskSkillService = Objects.requireNonNull(taskSkillService, "taskSkillService must not be null");
        this.securityHelper = Objects.requireNonNull(securityHelper, "securityHelper must not be null");
    }

    @PostMapping
    public ResponseEntity<TaskSkillResponse> addTaskSkill(
            @PathVariable Long taskId,
            @Valid @RequestBody TaskSkillCreateRequest request,
            Authentication authentication
    ) {
        securityHelper.requireTaskManageAccess(taskId, authentication);
        TaskSkillResponse response = taskSkillService.addTaskSkill(
                taskId,
                request.getSkillId(),
                request.getMinimumProficiency()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<TaskSkillResponse>> getSkillsByTask(
            @PathVariable Long taskId,
            Authentication authentication
    ) {
        securityHelper.requireTaskReadAccess(taskId, authentication);
        List<TaskSkillResponse> response = taskSkillService.getSkillsByTask(taskId);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{skillId}")
    public ResponseEntity<TaskSkillResponse> updateTaskSkill(
            @PathVariable Long taskId,
            @PathVariable Long skillId,
            @Valid @RequestBody TaskSkillUpdateRequest request,
            Authentication authentication
    ) {
        securityHelper.requireTaskManageAccess(taskId, authentication);
        TaskSkillResponse response = taskSkillService.updateTaskSkill(
                taskId,
                skillId,
                request.getMinimumProficiency()
        );
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{skillId}")
    public ResponseEntity<Void> removeTaskSkill(
            @PathVariable Long taskId,
            @PathVariable Long skillId,
            Authentication authentication
    ) {
        securityHelper.requireTaskManageAccess(taskId, authentication);
        taskSkillService.removeTaskSkill(taskId, skillId);
        return ResponseEntity.noContent().build();
    }
}
