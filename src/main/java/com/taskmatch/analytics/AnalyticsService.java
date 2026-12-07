package com.taskmatch.analytics;

import com.taskmatch.analytics.dto.AnalyticsOverviewResponse;
import com.taskmatch.analytics.dto.ApplicationAnalytics;
import com.taskmatch.analytics.dto.JobAnalytics;
import com.taskmatch.analytics.dto.ProjectAnalytics;
import com.taskmatch.analytics.dto.TaskAnalytics;
import com.taskmatch.analytics.dto.WorkforceAnalytics;
import com.taskmatch.analytics.dto.WorkloadAnalytics;
import com.taskmatch.application.ApplicationStatus;
import com.taskmatch.application.JobApplicationRepository;
import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.job.JobRepository;
import com.taskmatch.job.JobStatus;
import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.project.ProjectStatus;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.workload.CapacityStatus;
import com.taskmatch.workload.EmployeeWorkloadCapacity;
import com.taskmatch.workload.EmployeeWorkloadCapacityService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Foundation service providing production-quality, read-only aggregate operational metrics
 * across workforce, jobs, applications, projects, tasks, and employee workload.
 */
@Service
@Transactional(readOnly = true)
public class AnalyticsService {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsService.class);

    private final UserRepository userRepository;
    private final JobRepository jobRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMembershipRepository projectMembershipRepository;
    private final TaskRepository taskRepository;
    private final EmployeeWorkloadCapacityService workloadCapacityService;

    @Autowired
    public AnalyticsService(UserRepository userRepository,
                            JobRepository jobRepository,
                            JobApplicationRepository jobApplicationRepository,
                            ProjectRepository projectRepository,
                            ProjectMembershipRepository projectMembershipRepository,
                            TaskRepository taskRepository,
                            EmployeeWorkloadCapacityService workloadCapacityService) {
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository cannot be null");
        this.jobRepository = Objects.requireNonNull(jobRepository, "jobRepository cannot be null");
        this.jobApplicationRepository = Objects.requireNonNull(jobApplicationRepository, "jobApplicationRepository cannot be null");
        this.projectRepository = Objects.requireNonNull(projectRepository, "projectRepository cannot be null");
        this.projectMembershipRepository = Objects.requireNonNull(projectMembershipRepository, "projectMembershipRepository cannot be null");
        this.taskRepository = Objects.requireNonNull(taskRepository, "taskRepository cannot be null");
        this.workloadCapacityService = Objects.requireNonNull(workloadCapacityService, "workloadCapacityService cannot be null");
    }

    /**
     * Retrieves primary aggregate operational overview across all major platform domains.
     *
     * @return comprehensive overview analytics snapshot
     */
    public AnalyticsOverviewResponse getOverviewAnalytics() {
        log.info("Computing operational overview analytics snapshot");
        WorkforceAnalytics workforce = getWorkforceAnalytics();
        JobAnalytics jobs = getJobAnalytics();
        ApplicationAnalytics applications = getApplicationAnalytics(null);
        ProjectAnalytics projects = getProjectAnalytics();
        TaskAnalytics tasks = getTaskAnalytics(null);
        WorkloadAnalytics workload = getWorkloadAnalytics(null);

        return new AnalyticsOverviewResponse(workforce, jobs, applications, projects, tasks, workload);
    }

    /**
     * Aggregates workforce metrics broken down by organizational roles.
     *
     * @return workforce headcount analytics
     */
    public WorkforceAnalytics getWorkforceAnalytics() {
        long totalUsers = userRepository.count();
        long totalEmployees = userRepository.countByRole(Role.EMPLOYEE);
        long totalCandidates = userRepository.countByRole(Role.CANDIDATE);
        long totalHr = userRepository.countByRole(Role.HR);
        long totalManagers = userRepository.countByRole(Role.MANAGER);
        long totalAdmins = userRepository.countByRole(Role.ADMIN);

        Map<String, Long> countByRole = new LinkedHashMap<>();
        countByRole.put(Role.EMPLOYEE.name(), totalEmployees);
        countByRole.put(Role.CANDIDATE.name(), totalCandidates);
        countByRole.put(Role.HR.name(), totalHr);
        countByRole.put(Role.MANAGER.name(), totalManagers);
        countByRole.put(Role.ADMIN.name(), totalAdmins);

        return new WorkforceAnalytics(
                totalUsers,
                totalEmployees,
                totalCandidates,
                totalHr,
                totalManagers,
                totalAdmins,
                countByRole
        );
    }

    /**
     * Aggregates job postings and their publication lifecycle statuses.
     *
     * @return job posting analytics
     */
    public JobAnalytics getJobAnalytics() {
        long totalJobs = jobRepository.count();
        long openJobs = jobRepository.countByStatus(JobStatus.OPEN);
        long closedJobs = jobRepository.countByStatus(JobStatus.CLOSED);
        long draftJobs = jobRepository.countByStatus(JobStatus.DRAFT);

        Map<String, Long> countByStatus = new LinkedHashMap<>();
        countByStatus.put(JobStatus.OPEN.name(), openJobs);
        countByStatus.put(JobStatus.CLOSED.name(), closedJobs);
        countByStatus.put(JobStatus.DRAFT.name(), draftJobs);

        return new JobAnalytics(
                totalJobs,
                openJobs,
                closedJobs,
                draftJobs,
                countByStatus
        );
    }

    /**
     * Aggregates candidate job applications, optionally scoped to a single job posting.
     *
     * @param jobId optional unique identifier of a job to scope metrics to
     * @return candidate application analytics
     */
    public ApplicationAnalytics getApplicationAnalytics(Long jobId) {
        long totalApplications;
        long appliedCount;
        long underReviewCount;
        long shortlistedCount;
        long rejectedCount;
        long acceptedCount;
        long withdrawnCount;
        double averageApplicationsPerJob;

        if (jobId != null) {
            if (jobId <= 0) {
                throw new IllegalArgumentException("Job ID must be positive: " + jobId);
            }
            if (!jobRepository.existsById(jobId)) {
                throw new ResourceNotFoundException("Job not found with ID: " + jobId);
            }

            totalApplications = jobApplicationRepository.countByJobId(jobId);
            appliedCount = jobApplicationRepository.countByJobIdAndStatus(jobId, ApplicationStatus.APPLIED);
            underReviewCount = jobApplicationRepository.countByJobIdAndStatus(jobId, ApplicationStatus.UNDER_REVIEW);
            shortlistedCount = jobApplicationRepository.countByJobIdAndStatus(jobId, ApplicationStatus.SHORTLISTED);
            rejectedCount = jobApplicationRepository.countByJobIdAndStatus(jobId, ApplicationStatus.REJECTED);
            acceptedCount = jobApplicationRepository.countByJobIdAndStatus(jobId, ApplicationStatus.ACCEPTED);
            withdrawnCount = jobApplicationRepository.countByJobIdAndStatus(jobId, ApplicationStatus.WITHDRAWN);
            averageApplicationsPerJob = (double) totalApplications;
        } else {
            totalApplications = jobApplicationRepository.count();
            appliedCount = jobApplicationRepository.countByStatus(ApplicationStatus.APPLIED);
            underReviewCount = jobApplicationRepository.countByStatus(ApplicationStatus.UNDER_REVIEW);
            shortlistedCount = jobApplicationRepository.countByStatus(ApplicationStatus.SHORTLISTED);
            rejectedCount = jobApplicationRepository.countByStatus(ApplicationStatus.REJECTED);
            acceptedCount = jobApplicationRepository.countByStatus(ApplicationStatus.ACCEPTED);
            withdrawnCount = jobApplicationRepository.countByStatus(ApplicationStatus.WITHDRAWN);

            long totalJobs = jobRepository.count();
            averageApplicationsPerJob = totalJobs > 0
                    ? EmployeeWorkloadCapacityService.roundToOneDecimal((double) totalApplications / totalJobs)
                    : 0.0;
        }

        Map<String, Long> countByStatus = new LinkedHashMap<>();
        countByStatus.put(ApplicationStatus.APPLIED.name(), appliedCount);
        countByStatus.put(ApplicationStatus.UNDER_REVIEW.name(), underReviewCount);
        countByStatus.put(ApplicationStatus.SHORTLISTED.name(), shortlistedCount);
        countByStatus.put(ApplicationStatus.REJECTED.name(), rejectedCount);
        countByStatus.put(ApplicationStatus.ACCEPTED.name(), acceptedCount);
        countByStatus.put(ApplicationStatus.WITHDRAWN.name(), withdrawnCount);

        return new ApplicationAnalytics(
                totalApplications,
                appliedCount,
                underReviewCount,
                shortlistedCount,
                rejectedCount,
                acceptedCount,
                withdrawnCount,
                countByStatus,
                averageApplicationsPerJob
        );
    }

    /**
     * Aggregates project lifecycle statuses and team membership density.
     *
     * @return project portfolio analytics
     */
    public ProjectAnalytics getProjectAnalytics() {
        long totalProjects = projectRepository.count();
        long planningProjects = projectRepository.countByStatus(ProjectStatus.PLANNING);
        long activeProjects = projectRepository.countByStatus(ProjectStatus.ACTIVE);
        long onHoldProjects = projectRepository.countByStatus(ProjectStatus.ON_HOLD);
        long completedProjects = projectRepository.countByStatus(ProjectStatus.COMPLETED);
        long cancelledProjects = projectRepository.countByStatus(ProjectStatus.CANCELLED);
        long totalMemberships = projectMembershipRepository.count();

        double avgMembers = totalProjects > 0
                ? EmployeeWorkloadCapacityService.roundToOneDecimal((double) totalMemberships / totalProjects)
                : 0.0;

        Map<String, Long> countByStatus = new LinkedHashMap<>();
        countByStatus.put(ProjectStatus.PLANNING.name(), planningProjects);
        countByStatus.put(ProjectStatus.ACTIVE.name(), activeProjects);
        countByStatus.put(ProjectStatus.ON_HOLD.name(), onHoldProjects);
        countByStatus.put(ProjectStatus.COMPLETED.name(), completedProjects);
        countByStatus.put(ProjectStatus.CANCELLED.name(), cancelledProjects);

        return new ProjectAnalytics(
                totalProjects,
                planningProjects,
                activeProjects,
                onHoldProjects,
                completedProjects,
                cancelledProjects,
                countByStatus,
                totalMemberships,
                avgMembers
        );
    }

    /**
     * Aggregates task execution metrics, completion rates, and overdue tasks,
     * optionally filtered by a specific project.
     *
     * @param projectId optional unique identifier of a project to scope task metrics to
     * @return task execution analytics
     */
    public TaskAnalytics getTaskAnalytics(Long projectId) {
        LocalDate today = LocalDate.now();
        long totalTasks;
        long todoTasks;
        long inProgressTasks;
        long completedTasks;
        long cancelledTasks;
        long overdueTasks;

        if (projectId != null) {
            if (projectId <= 0) {
                throw new IllegalArgumentException("Project ID must be positive: " + projectId);
            }
            if (!projectRepository.existsById(projectId)) {
                throw new ResourceNotFoundException("Project not found with ID: " + projectId);
            }

            totalTasks = taskRepository.countByProjectId(projectId);
            todoTasks = taskRepository.countByProjectIdAndStatus(projectId, TaskStatus.TODO);
            inProgressTasks = taskRepository.countByProjectIdAndStatus(projectId, TaskStatus.IN_PROGRESS);
            completedTasks = taskRepository.countByProjectIdAndStatus(projectId, TaskStatus.COMPLETED);
            cancelledTasks = taskRepository.countByProjectIdAndStatus(projectId, TaskStatus.CANCELLED);
            overdueTasks = taskRepository.countOverdueTasksByProjectId(projectId, today);
        } else {
            totalTasks = taskRepository.count();
            todoTasks = taskRepository.countByStatus(TaskStatus.TODO);
            inProgressTasks = taskRepository.countByStatus(TaskStatus.IN_PROGRESS);
            completedTasks = taskRepository.countByStatus(TaskStatus.COMPLETED);
            cancelledTasks = taskRepository.countByStatus(TaskStatus.CANCELLED);
            overdueTasks = taskRepository.countOverdueTasks(today);
        }

        double completionRate = totalTasks > 0
                ? EmployeeWorkloadCapacityService.roundToOneDecimal(((double) completedTasks / totalTasks) * 100.0)
                : 0.0;

        Map<String, Long> countByStatus = new LinkedHashMap<>();
        countByStatus.put(TaskStatus.TODO.name(), todoTasks);
        countByStatus.put(TaskStatus.IN_PROGRESS.name(), inProgressTasks);
        countByStatus.put(TaskStatus.COMPLETED.name(), completedTasks);
        countByStatus.put(TaskStatus.CANCELLED.name(), cancelledTasks);

        return new TaskAnalytics(
                totalTasks,
                todoTasks,
                inProgressTasks,
                completedTasks,
                cancelledTasks,
                overdueTasks,
                countByStatus,
                completionRate
        );
    }

    /**
     * Aggregates employee workload and capacity utilization by reusing Stage 9
     * {@link EmployeeWorkloadCapacityService}.
     *
     * @param projectId optional unique identifier of a project to scope workload evaluation to
     * @return aggregate workload and capacity health analytics
     */
    public WorkloadAnalytics getWorkloadAnalytics(Long projectId) {
        List<EmployeeWorkloadCapacity> workloads;

        if (projectId != null) {
            if (projectId <= 0) {
                throw new IllegalArgumentException("Project ID must be positive: " + projectId);
            }
            if (!projectRepository.existsById(projectId)) {
                throw new ResourceNotFoundException("Project not found with ID: " + projectId);
            }

            List<ProjectMembership> members = projectMembershipRepository.findByProjectIdWithEmployee(projectId);
            Set<Long> employeeIds = members.stream()
                    .filter(pm -> pm.getEmployee() != null && pm.getEmployee().getRole() == Role.EMPLOYEE)
                    .map(pm -> pm.getEmployee().getId())
                    .collect(Collectors.toSet());

            workloads = workloadCapacityService.getWorkloadCapacityForEmployees(employeeIds);
        } else {
            workloads = workloadCapacityService.getAllEmployeeWorkloadCapacity();
        }

        if (workloads.isEmpty()) {
            Map<String, Long> emptyStatusMap = new LinkedHashMap<>();
            emptyStatusMap.put(CapacityStatus.AVAILABLE.name(), 0L);
            emptyStatusMap.put(CapacityStatus.NEAR_CAPACITY.name(), 0L);
            emptyStatusMap.put(CapacityStatus.AT_CAPACITY.name(), 0L);
            emptyStatusMap.put(CapacityStatus.OVER_CAPACITY.name(), 0L);
            return new WorkloadAnalytics(0, 0, 0, 0, 0, 0.0, 0.0, 0.0, 0.0, 0.0, emptyStatusMap);
        }

        int totalEvaluated = workloads.size();
        int availableCount = 0;
        int nearCapacityCount = 0;
        int atCapacityCount = 0;
        int overCapacityCount = 0;
        double sumWorkload = 0.0;
        double sumCapacity = 0.0;
        double sumAvailCapacity = 0.0;
        double sumUtilization = 0.0;

        for (EmployeeWorkloadCapacity w : workloads) {
            sumWorkload += w.getActiveWorkloadHours();
            sumCapacity += w.getCapacityHours();
            sumAvailCapacity += w.getAvailableCapacityHours();
            sumUtilization += w.getUtilizationPercentage();

            CapacityStatus status = w.getCapacityStatus() != null ? w.getCapacityStatus() : CapacityStatus.AVAILABLE;
            switch (status) {
                case AVAILABLE -> availableCount++;
                case NEAR_CAPACITY -> nearCapacityCount++;
                case AT_CAPACITY -> atCapacityCount++;
                case OVER_CAPACITY -> overCapacityCount++;
            }
        }

        Map<String, Long> countByCapacityStatus = new LinkedHashMap<>();
        countByCapacityStatus.put(CapacityStatus.AVAILABLE.name(), (long) availableCount);
        countByCapacityStatus.put(CapacityStatus.NEAR_CAPACITY.name(), (long) nearCapacityCount);
        countByCapacityStatus.put(CapacityStatus.AT_CAPACITY.name(), (long) atCapacityCount);
        countByCapacityStatus.put(CapacityStatus.OVER_CAPACITY.name(), (long) overCapacityCount);

        double avgUtilization = EmployeeWorkloadCapacityService.roundToOneDecimal(sumUtilization / totalEvaluated);
        double avgAvailCapacity = EmployeeWorkloadCapacityService.roundToOneDecimal(sumAvailCapacity / totalEvaluated);
        double totalWorkloadHours = EmployeeWorkloadCapacityService.roundToOneDecimal(sumWorkload);
        double totalCapacityHours = EmployeeWorkloadCapacityService.roundToOneDecimal(sumCapacity);
        double totalAvailableCapacityHours = EmployeeWorkloadCapacityService.roundToOneDecimal(sumAvailCapacity);

        return new WorkloadAnalytics(
                totalEvaluated,
                availableCount,
                nearCapacityCount,
                atCapacityCount,
                overCapacityCount,
                totalWorkloadHours,
                totalCapacityHours,
                totalAvailableCapacityHours,
                avgUtilization,
                avgAvailCapacity,
                countByCapacityStatus
        );
    }
}
