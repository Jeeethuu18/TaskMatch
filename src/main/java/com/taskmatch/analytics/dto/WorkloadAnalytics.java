package com.taskmatch.analytics.dto;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable analytics representation of aggregate employee workload, capacity health, and utilization rates.
 */
public class WorkloadAnalytics {

    private final int totalEmployeesEvaluated;
    private final int availableCount;
    private final int nearCapacityCount;
    private final int atCapacityCount;
    private final int overCapacityCount;
    private final double totalWorkloadHours;
    private final double totalCapacityHours;
    private final double totalAvailableCapacityHours;
    private final double averageUtilizationPercentage;
    private final double averageAvailableCapacityHours;
    private final Map<String, Long> countByCapacityStatus;

    public WorkloadAnalytics(int totalEmployeesEvaluated,
                             int availableCount,
                             int nearCapacityCount,
                             int atCapacityCount,
                             int overCapacityCount,
                             double totalWorkloadHours,
                             double totalCapacityHours,
                             double totalAvailableCapacityHours,
                             double averageUtilizationPercentage,
                             double averageAvailableCapacityHours,
                             Map<String, Long> countByCapacityStatus) {
        this.totalEmployeesEvaluated = totalEmployeesEvaluated;
        this.availableCount = availableCount;
        this.nearCapacityCount = nearCapacityCount;
        this.atCapacityCount = atCapacityCount;
        this.overCapacityCount = overCapacityCount;
        this.totalWorkloadHours = totalWorkloadHours;
        this.totalCapacityHours = totalCapacityHours;
        this.totalAvailableCapacityHours = totalAvailableCapacityHours;
        this.averageUtilizationPercentage = averageUtilizationPercentage;
        this.averageAvailableCapacityHours = averageAvailableCapacityHours;
        this.countByCapacityStatus = countByCapacityStatus != null ? Map.copyOf(countByCapacityStatus) : Collections.emptyMap();
    }

    public static WorkloadAnalytics empty() {
        return new WorkloadAnalytics(0, 0, 0, 0, 0, 0.0, 0.0, 0.0, 0.0, 0.0, Collections.emptyMap());
    }

    public int getTotalEmployeesEvaluated() {
        return totalEmployeesEvaluated;
    }

    public int getAvailableCount() {
        return availableCount;
    }

    public int getNearCapacityCount() {
        return nearCapacityCount;
    }

    public int getAtCapacityCount() {
        return atCapacityCount;
    }

    public int getOverCapacityCount() {
        return overCapacityCount;
    }

    public double getTotalWorkloadHours() {
        return totalWorkloadHours;
    }

    public double getTotalCapacityHours() {
        return totalCapacityHours;
    }

    public double getTotalAvailableCapacityHours() {
        return totalAvailableCapacityHours;
    }

    public double getAverageUtilizationPercentage() {
        return averageUtilizationPercentage;
    }

    public double getAverageAvailableCapacityHours() {
        return averageAvailableCapacityHours;
    }

    public Map<String, Long> getCountByCapacityStatus() {
        return countByCapacityStatus;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof WorkloadAnalytics that)) return false;
        return totalEmployeesEvaluated == that.totalEmployeesEvaluated
                && availableCount == that.availableCount
                && nearCapacityCount == that.nearCapacityCount
                && atCapacityCount == that.atCapacityCount
                && overCapacityCount == that.overCapacityCount
                && Double.compare(that.totalWorkloadHours, totalWorkloadHours) == 0
                && Double.compare(that.totalCapacityHours, totalCapacityHours) == 0
                && Double.compare(that.totalAvailableCapacityHours, totalAvailableCapacityHours) == 0
                && Double.compare(that.averageUtilizationPercentage, averageUtilizationPercentage) == 0
                && Double.compare(that.averageAvailableCapacityHours, averageAvailableCapacityHours) == 0
                && Objects.equals(countByCapacityStatus, that.countByCapacityStatus);
    }

    @Override
    public int hashCode() {
        return Objects.hash(totalEmployeesEvaluated, availableCount, nearCapacityCount, atCapacityCount,
                overCapacityCount, totalWorkloadHours, totalCapacityHours, totalAvailableCapacityHours,
                averageUtilizationPercentage, averageAvailableCapacityHours, countByCapacityStatus);
    }

    @Override
    public String toString() {
        return "WorkloadAnalytics{" +
                "totalEmployeesEvaluated=" + totalEmployeesEvaluated +
                ", availableCount=" + availableCount +
                ", nearCapacityCount=" + nearCapacityCount +
                ", atCapacityCount=" + atCapacityCount +
                ", overCapacityCount=" + overCapacityCount +
                ", totalWorkloadHours=" + totalWorkloadHours +
                ", totalCapacityHours=" + totalCapacityHours +
                ", totalAvailableCapacityHours=" + totalAvailableCapacityHours +
                ", averageUtilizationPercentage=" + averageUtilizationPercentage +
                ", averageAvailableCapacityHours=" + averageAvailableCapacityHours +
                ", countByCapacityStatus=" + countByCapacityStatus +
                '}';
    }
}
