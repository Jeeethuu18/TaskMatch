package com.taskmatch.task.controller;

import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.dto.SkillCoverageDetailResponse;
import com.taskmatch.task.dto.SkillCoverageResponse;
import com.taskmatch.task.dto.SkillCoverageStatus;
import com.taskmatch.task.dto.SkillCoverageSummaryResponse;
import com.taskmatch.task.dto.UnstaffableTaskResponse;
import com.taskmatch.task.service.TaskSkillCoverageService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tasks")
public class TaskSkillCoverageController {

    private final TaskSkillCoverageService taskSkillCoverageService;

    public TaskSkillCoverageController(TaskSkillCoverageService taskSkillCoverageService) {
        this.taskSkillCoverageService = taskSkillCoverageService;
    }

    @GetMapping("/skills/coverage")
    public ResponseEntity<List<SkillCoverageResponse>> getSkillCoverage(
            @RequestParam(defaultValue = "40") int capacityThreshold,
            @RequestParam(required = false) SkillCoverageStatus coverageStatus
    ) {
        List<SkillCoverageResponse> responses = taskSkillCoverageService.getSkillCoverage(capacityThreshold, coverageStatus);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/skills/coverage/summary")
    public ResponseEntity<SkillCoverageSummaryResponse> getSkillCoverageSummary(
            @RequestParam(defaultValue = "40") int capacityThreshold
    ) {
        SkillCoverageSummaryResponse response = taskSkillCoverageService.getSkillCoverageSummary(capacityThreshold);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/skills/coverage/{skillId:[0-9]+}")
    public ResponseEntity<SkillCoverageDetailResponse> getSkillCoverageDetail(
            @PathVariable Long skillId,
            @RequestParam(defaultValue = "40") int capacityThreshold
    ) {
        SkillCoverageDetailResponse response = taskSkillCoverageService.getSkillCoverageDetail(skillId, capacityThreshold);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/unstaffable")
    public ResponseEntity<List<UnstaffableTaskResponse>> getUnstaffableTasks(
            @RequestParam(required = false) TaskPriority priority
    ) {
        List<UnstaffableTaskResponse> responses = taskSkillCoverageService.getUnstaffableTasks(priority);
        return ResponseEntity.ok(responses);
    }
}
