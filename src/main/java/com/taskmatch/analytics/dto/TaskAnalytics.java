package com.taskmatch.analytics.dto;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable analytics representation of operational tasks, execution progress, and delivery health.
 */
public class TaskAnalytics {

    private final long totalTasks;
    private final long todoTasks;
    private final long inProgressTasks;
    private final long completedTasks;
    private final long cancelledTasks;
    private final long overdueTasks;
    private final Map<String, Long> countByStatus;
    private final double completionRatePercentage;

    public TaskAnalytics(long totalTasks,
                         long todoTasks,
                         long inProgressTasks,
                         long completedTasks,
                         long cancelledTasks,
                         long overdueTasks,
                         Map<String, Long> countByStatus,
                         double completionRatePercentage) {
        this.totalTasks = totalTasks;
        this.todoTasks = todoTasks;
        this.inProgressTasks = inProgressTasks;
        this.completedTasks = completedTasks;
        this.cancelledTasks = cancelledTasks;
        this.overdueTasks = overdueTasks;
        this.countByStatus = countByStatus != null ? Map.copyOf(countByStatus) : Collections.emptyMap();
        this.completionRatePercentage = completionRatePercentage;
    }

    public static TaskAnalytics empty() {
        return new TaskAnalytics(0, 0, 0, 0, 0, 0, Collections.emptyMap(), 0.0);
    }

    public long getTotalTasks() {
        return totalTasks;
    }

    public long getTodoTasks() {
        return todoTasks;
    }

    public long getInProgressTasks() {
        return inProgressTasks;
    }

    public long getCompletedTasks() {
        return completedTasks;
    }

    public long getCancelledTasks() {
        return cancelledTasks;
    }

    public long getOverdueTasks() {
        return overdueTasks;
    }

    public Map<String, Long> getCountByStatus() {
        return countByStatus;
    }

    public double getCompletionRatePercentage() {
        return completionRatePercentage;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TaskAnalytics that)) return false;
        return totalTasks == that.totalTasks
                && todoTasks == that.todoTasks
                && inProgressTasks == that.inProgressTasks
                && completedTasks == that.completedTasks
                && cancelledTasks == that.cancelledTasks
                && overdueTasks == that.overdueTasks
                && Double.compare(that.completionRatePercentage, completionRatePercentage) == 0
                && Objects.equals(countByStatus, that.countByStatus);
    }

    @Override
    public int hashCode() {
        return Objects.hash(totalTasks, todoTasks, inProgressTasks, completedTasks,
                cancelledTasks, overdueTasks, countByStatus, completionRatePercentage);
    }

    @Override
    public String toString() {
        return "TaskAnalytics{" +
                "totalTasks=" + totalTasks +
                ", todoTasks=" + todoTasks +
                ", inProgressTasks=" + inProgressTasks +
                ", completedTasks=" + completedTasks +
                ", cancelledTasks=" + cancelledTasks +
                ", overdueTasks=" + overdueTasks +
                ", countByStatus=" + countByStatus +
                ", completionRatePercentage=" + completionRatePercentage +
                '}';
    }
}
