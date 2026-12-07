package com.taskmatch.analytics.dto;

import java.util.Objects;

/**
 * Immutable aggregated analytics response encapsulating all primary operational categories.
 */
public class AnalyticsOverviewResponse {

    private final WorkforceAnalytics workforce;
    private final JobAnalytics jobs;
    private final ApplicationAnalytics applications;
    private final ProjectAnalytics projects;
    private final TaskAnalytics tasks;
    private final WorkloadAnalytics workload;

    public AnalyticsOverviewResponse(WorkforceAnalytics workforce,
                                     JobAnalytics jobs,
                                     ApplicationAnalytics applications,
                                     ProjectAnalytics projects,
                                     TaskAnalytics tasks,
                                     WorkloadAnalytics workload) {
        this.workforce = workforce != null ? workforce : WorkforceAnalytics.empty();
        this.jobs = jobs != null ? jobs : JobAnalytics.empty();
        this.applications = applications != null ? applications : ApplicationAnalytics.empty();
        this.projects = projects != null ? projects : ProjectAnalytics.empty();
        this.tasks = tasks != null ? tasks : TaskAnalytics.empty();
        this.workload = workload != null ? workload : WorkloadAnalytics.empty();
    }

    public WorkforceAnalytics getWorkforce() {
        return workforce;
    }

    public JobAnalytics getJobs() {
        return jobs;
    }

    public ApplicationAnalytics getApplications() {
        return applications;
    }

    public ProjectAnalytics getProjects() {
        return projects;
    }

    public TaskAnalytics getTasks() {
        return tasks;
    }

    public WorkloadAnalytics getWorkload() {
        return workload;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AnalyticsOverviewResponse that)) return false;
        return Objects.equals(workforce, that.workforce)
                && Objects.equals(jobs, that.jobs)
                && Objects.equals(applications, that.applications)
                && Objects.equals(projects, that.projects)
                && Objects.equals(tasks, that.tasks)
                && Objects.equals(workload, that.workload);
    }

    @Override
    public int hashCode() {
        return Objects.hash(workforce, jobs, applications, projects, tasks, workload);
    }

    @Override
    public String toString() {
        return "AnalyticsOverviewResponse{" +
                "workforce=" + workforce +
                ", jobs=" + jobs +
                ", applications=" + applications +
                ", projects=" + projects +
                ", tasks=" + tasks +
                ", workload=" + workload +
                '}';
    }
}
