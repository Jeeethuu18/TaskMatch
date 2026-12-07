package com.taskmatch.analytics.dto;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable analytics representation of organizational projects, lifecycle statuses, and membership density.
 */
public class ProjectAnalytics {

    private final long totalProjects;
    private final long planningProjects;
    private final long activeProjects;
    private final long onHoldProjects;
    private final long completedProjects;
    private final long cancelledProjects;
    private final Map<String, Long> countByStatus;
    private final long totalProjectMemberships;
    private final double averageMembersPerProject;

    public ProjectAnalytics(long totalProjects,
                            long planningProjects,
                            long activeProjects,
                            long onHoldProjects,
                            long completedProjects,
                            long cancelledProjects,
                            Map<String, Long> countByStatus,
                            long totalProjectMemberships,
                            double averageMembersPerProject) {
        this.totalProjects = totalProjects;
        this.planningProjects = planningProjects;
        this.activeProjects = activeProjects;
        this.onHoldProjects = onHoldProjects;
        this.completedProjects = completedProjects;
        this.cancelledProjects = cancelledProjects;
        this.countByStatus = countByStatus != null ? Map.copyOf(countByStatus) : Collections.emptyMap();
        this.totalProjectMemberships = totalProjectMemberships;
        this.averageMembersPerProject = averageMembersPerProject;
    }

    public static ProjectAnalytics empty() {
        return new ProjectAnalytics(0, 0, 0, 0, 0, 0, Collections.emptyMap(), 0, 0.0);
    }

    public long getTotalProjects() {
        return totalProjects;
    }

    public long getPlanningProjects() {
        return planningProjects;
    }

    public long getActiveProjects() {
        return activeProjects;
    }

    public long getOnHoldProjects() {
        return onHoldProjects;
    }

    public long getCompletedProjects() {
        return completedProjects;
    }

    public long getCancelledProjects() {
        return cancelledProjects;
    }

    public Map<String, Long> getCountByStatus() {
        return countByStatus;
    }

    public long getTotalProjectMemberships() {
        return totalProjectMemberships;
    }

    public double getAverageMembersPerProject() {
        return averageMembersPerProject;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ProjectAnalytics that)) return false;
        return totalProjects == that.totalProjects
                && planningProjects == that.planningProjects
                && activeProjects == that.activeProjects
                && onHoldProjects == that.onHoldProjects
                && completedProjects == that.completedProjects
                && cancelledProjects == that.cancelledProjects
                && totalProjectMemberships == that.totalProjectMemberships
                && Double.compare(that.averageMembersPerProject, averageMembersPerProject) == 0
                && Objects.equals(countByStatus, that.countByStatus);
    }

    @Override
    public int hashCode() {
        return Objects.hash(totalProjects, planningProjects, activeProjects, onHoldProjects,
                completedProjects, cancelledProjects, countByStatus, totalProjectMemberships, averageMembersPerProject);
    }

    @Override
    public String toString() {
        return "ProjectAnalytics{" +
                "totalProjects=" + totalProjects +
                ", planningProjects=" + planningProjects +
                ", activeProjects=" + activeProjects +
                ", onHoldProjects=" + onHoldProjects +
                ", completedProjects=" + completedProjects +
                ", cancelledProjects=" + cancelledProjects +
                ", countByStatus=" + countByStatus +
                ", totalProjectMemberships=" + totalProjectMemberships +
                ", averageMembersPerProject=" + averageMembersPerProject +
                '}';
    }
}
