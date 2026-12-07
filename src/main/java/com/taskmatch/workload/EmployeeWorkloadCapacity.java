package com.taskmatch.workload;

import java.util.Objects;

/**
 * Immutable representation of an employee's active workload, capacity metrics,
 * utilization rates, and prospective workload projections.
 */
public final class EmployeeWorkloadCapacity {

    private final Long employeeId;
    private final int activeTaskCount;
    private final double activeWorkloadHours;
    private final double capacityHours;
    private final double availableCapacityHours;
    private final double utilizationPercentage;
    private final double projectedWorkloadHours;
    private final double projectedUtilizationPercentage;
    private final CapacityStatus capacityStatus;

    public EmployeeWorkloadCapacity(
            Long employeeId,
            int activeTaskCount,
            double activeWorkloadHours,
            double capacityHours,
            double availableCapacityHours,
            double utilizationPercentage,
            double projectedWorkloadHours,
            double projectedUtilizationPercentage,
            CapacityStatus capacityStatus) {
        this.employeeId = Objects.requireNonNull(employeeId, "employeeId cannot be null");
        if (activeTaskCount < 0) {
            throw new IllegalArgumentException("activeTaskCount cannot be negative: " + activeTaskCount);
        }
        if (activeWorkloadHours < 0.0) {
            throw new IllegalArgumentException("activeWorkloadHours cannot be negative: " + activeWorkloadHours);
        }
        if (availableCapacityHours < 0.0) {
            throw new IllegalArgumentException("availableCapacityHours cannot be negative: " + availableCapacityHours);
        }
        if (projectedWorkloadHours < 0.0) {
            throw new IllegalArgumentException("projectedWorkloadHours cannot be negative: " + projectedWorkloadHours);
        }
        this.capacityStatus = Objects.requireNonNull(capacityStatus, "capacityStatus cannot be null");

        this.activeTaskCount = activeTaskCount;
        this.activeWorkloadHours = activeWorkloadHours;
        this.capacityHours = capacityHours;
        this.availableCapacityHours = availableCapacityHours;
        this.utilizationPercentage = utilizationPercentage;
        this.projectedWorkloadHours = projectedWorkloadHours;
        this.projectedUtilizationPercentage = projectedUtilizationPercentage;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public int getActiveTaskCount() {
        return activeTaskCount;
    }

    public double getActiveWorkloadHours() {
        return activeWorkloadHours;
    }

    public double getCapacityHours() {
        return capacityHours;
    }

    public double getAvailableCapacityHours() {
        return availableCapacityHours;
    }

    public double getUtilizationPercentage() {
        return utilizationPercentage;
    }

    public double getProjectedWorkloadHours() {
        return projectedWorkloadHours;
    }

    public double getProjectedUtilizationPercentage() {
        return projectedUtilizationPercentage;
    }

    public CapacityStatus getCapacityStatus() {
        return capacityStatus;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof EmployeeWorkloadCapacity that)) return false;
        return activeTaskCount == that.activeTaskCount
                && Double.compare(that.activeWorkloadHours, activeWorkloadHours) == 0
                && Double.compare(that.capacityHours, capacityHours) == 0
                && Double.compare(that.availableCapacityHours, availableCapacityHours) == 0
                && Double.compare(that.utilizationPercentage, utilizationPercentage) == 0
                && Double.compare(that.projectedWorkloadHours, projectedWorkloadHours) == 0
                && Double.compare(that.projectedUtilizationPercentage, projectedUtilizationPercentage) == 0
                && Objects.equals(employeeId, that.employeeId)
                && capacityStatus == that.capacityStatus;
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                employeeId, activeTaskCount, activeWorkloadHours, capacityHours,
                availableCapacityHours, utilizationPercentage, projectedWorkloadHours,
                projectedUtilizationPercentage, capacityStatus
        );
    }

    @Override
    public String toString() {
        return "EmployeeWorkloadCapacity{" +
                "employeeId=" + employeeId +
                ", activeTaskCount=" + activeTaskCount +
                ", activeWorkloadHours=" + activeWorkloadHours +
                ", capacityHours=" + capacityHours +
                ", availableCapacityHours=" + availableCapacityHours +
                ", utilizationPercentage=" + utilizationPercentage +
                ", projectedWorkloadHours=" + projectedWorkloadHours +
                ", projectedUtilizationPercentage=" + projectedUtilizationPercentage +
                ", capacityStatus=" + capacityStatus +
                '}';
    }
}
