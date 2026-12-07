package com.taskmatch.project.dto;

import java.util.Objects;

/**
 * Immutable aggregated dashboard metrics response scoped strictly to projects
 * managed by the authenticated project manager.
 */
public class ManagerDashboardSummaryResponse {

    private final long totalProjects;
    private final long activeProjects;
    private final long totalTasks;
    private final long openTasks;
    private final long completedTasks;
    private final long totalMembers;

    public ManagerDashboardSummaryResponse() {
        this(0L, 0L, 0L, 0L, 0L, 0L);
    }

    public ManagerDashboardSummaryResponse(long totalProjects,
                                          long activeProjects,
                                          long totalTasks,
                                          long openTasks,
                                          long completedTasks,
                                          long totalMembers) {
        this.totalProjects = totalProjects;
        this.activeProjects = activeProjects;
        this.totalTasks = totalTasks;
        this.openTasks = openTasks;
        this.completedTasks = completedTasks;
        this.totalMembers = totalMembers;
    }

    public static ManagerDashboardSummaryResponse empty() {
        return new ManagerDashboardSummaryResponse(0L, 0L, 0L, 0L, 0L, 0L);
    }

    public long getTotalProjects() {
        return totalProjects;
    }

    public long getActiveProjects() {
        return activeProjects;
    }

    public long getTotalTasks() {
        return totalTasks;
    }

    public long getOpenTasks() {
        return openTasks;
    }

    public long getCompletedTasks() {
        return completedTasks;
    }

    public long getTotalMembers() {
        return totalMembers;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ManagerDashboardSummaryResponse that)) return false;
        return totalProjects == that.totalProjects
                && activeProjects == that.activeProjects
                && totalTasks == that.totalTasks
                && openTasks == that.openTasks
                && completedTasks == that.completedTasks
                && totalMembers == that.totalMembers;
    }

    @Override
    public int hashCode() {
        return Objects.hash(totalProjects, activeProjects, totalTasks, openTasks, completedTasks, totalMembers);
    }

    @Override
    public String toString() {
        return "ManagerDashboardSummaryResponse{" +
                "totalProjects=" + totalProjects +
                ", activeProjects=" + activeProjects +
                ", totalTasks=" + totalTasks +
                ", openTasks=" + openTasks +
                ", completedTasks=" + completedTasks +
                ", totalMembers=" + totalMembers +
                '}';
    }
}
