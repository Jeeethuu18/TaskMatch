package com.taskmatch.analytics;

import com.taskmatch.analytics.dto.AnalyticsOverviewResponse;
import com.taskmatch.analytics.dto.ApplicationAnalytics;
import com.taskmatch.analytics.dto.JobAnalytics;
import com.taskmatch.analytics.dto.ProjectAnalytics;
import com.taskmatch.analytics.dto.TaskAnalytics;
import com.taskmatch.analytics.dto.WorkforceAnalytics;
import com.taskmatch.analytics.dto.WorkloadAnalytics;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

/**
 * REST controller exposing aggregate read-only operational analytics
 * across workforce, jobs, applications, projects, tasks, and workload.
 */
@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @Autowired
    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = Objects.requireNonNull(analyticsService, "analyticsService cannot be null");
    }

    /**
     * Retrieves primary aggregate operational overview across all major platform domains.
     *
     * @return comprehensive overview analytics snapshot
     */
    @GetMapping("/overview")
    public ResponseEntity<AnalyticsOverviewResponse> getOverviewAnalytics() {
        AnalyticsOverviewResponse overview = analyticsService.getOverviewAnalytics();
        return ResponseEntity.ok(overview);
    }

    /**
     * Retrieves workforce headcount metrics broken down by organizational roles.
     *
     * @return workforce headcount analytics
     */
    @GetMapping("/workforce")
    public ResponseEntity<WorkforceAnalytics> getWorkforceAnalytics() {
        WorkforceAnalytics workforce = analyticsService.getWorkforceAnalytics();
        return ResponseEntity.ok(workforce);
    }

    /**
     * Retrieves job postings metrics and publication lifecycle counts.
     *
     * @return job posting analytics
     */
    @GetMapping("/jobs")
    public ResponseEntity<JobAnalytics> getJobAnalytics() {
        JobAnalytics jobs = analyticsService.getJobAnalytics();
        return ResponseEntity.ok(jobs);
    }

    /**
     * Retrieves candidate job application pipeline metrics, optionally filtered by job ID.
     *
     * @param jobId optional unique identifier of a job to scope application metrics to
     * @return application pipeline analytics
     */
    @GetMapping("/applications")
    public ResponseEntity<ApplicationAnalytics> getApplicationAnalytics(
            @RequestParam(required = false) Long jobId) {
        ApplicationAnalytics applications = analyticsService.getApplicationAnalytics(jobId);
        return ResponseEntity.ok(applications);
    }

    /**
     * Retrieves project portfolio metrics and lifecycle status distribution.
     *
     * @return project portfolio analytics
     */
    @GetMapping("/projects")
    public ResponseEntity<ProjectAnalytics> getProjectAnalytics() {
        ProjectAnalytics projects = analyticsService.getProjectAnalytics();
        return ResponseEntity.ok(projects);
    }

    /**
     * Retrieves task execution metrics, completion rates, and overdue counts,
     * optionally filtered by project ID.
     *
     * @param projectId optional unique identifier of a project to scope task metrics to
     * @return task execution analytics
     */
    @GetMapping("/tasks")
    public ResponseEntity<TaskAnalytics> getTaskAnalytics(
            @RequestParam(required = false) Long projectId) {
        TaskAnalytics tasks = analyticsService.getTaskAnalytics(projectId);
        return ResponseEntity.ok(tasks);
    }

    /**
     * Retrieves aggregate employee workload and capacity utilization metrics,
     * optionally filtered by project ID.
     *
     * @param projectId optional unique identifier of a project to scope workload evaluation to
     * @return aggregate workload health analytics
     */
    @GetMapping("/workload")
    public ResponseEntity<WorkloadAnalytics> getWorkloadAnalytics(
            @RequestParam(required = false) Long projectId) {
        WorkloadAnalytics workload = analyticsService.getWorkloadAnalytics(projectId);
        return ResponseEntity.ok(workload);
    }
}
