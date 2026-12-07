package com.taskmatch.workload;

import java.util.Objects;

/**
 * Immutable value representation of an employee's derived availability,
 * workload capacity, utilization metrics, and prospective projections.
 */
public final class EmployeeAvailability {

    private final Long employeeId;
    private final String employeeEmail;
    private final String firstName;
    private final String lastName;
    private final boolean available;
    private final double capacityHours;
    private final double activeWorkloadHours;
    private final double availableCapacityHours;
    private final double projectedWorkloadHours;
    private final double projectedAvailableCapacityHours;
    private final double utilizationPercentage;
    private final double projectedUtilizationPercentage;
    private final AvailabilityStatus availabilityStatus;

    public EmployeeAvailability(
            Long employeeId,
            String employeeEmail,
            String firstName,
            String lastName,
            boolean available,
            double capacityHours,
            double activeWorkloadHours,
            double availableCapacityHours,
            double projectedWorkloadHours,
            double projectedAvailableCapacityHours,
            double utilizationPercentage,
            double projectedUtilizationPercentage,
            AvailabilityStatus availabilityStatus) {
        this.employeeId = Objects.requireNonNull(employeeId, "employeeId cannot be null");
        if (employeeId <= 0) {
            throw new IllegalArgumentException("employeeId must be positive: " + employeeId);
        }
        this.employeeEmail = Objects.requireNonNull(employeeEmail, "employeeEmail cannot be null");
        this.firstName = firstName;
        this.lastName = lastName;
        if (capacityHours < 0.0) {
            throw new IllegalArgumentException("capacityHours cannot be negative: " + capacityHours);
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
        if (projectedAvailableCapacityHours < 0.0) {
            throw new IllegalArgumentException("projectedAvailableCapacityHours cannot be negative: " + projectedAvailableCapacityHours);
        }
        if (utilizationPercentage < 0.0) {
            throw new IllegalArgumentException("utilizationPercentage cannot be negative: " + utilizationPercentage);
        }
        if (projectedUtilizationPercentage < 0.0) {
            throw new IllegalArgumentException("projectedUtilizationPercentage cannot be negative: " + projectedUtilizationPercentage);
        }
        this.availabilityStatus = Objects.requireNonNull(availabilityStatus, "availabilityStatus cannot be null");

        this.available = available;
        this.capacityHours = capacityHours;
        this.activeWorkloadHours = activeWorkloadHours;
        this.availableCapacityHours = availableCapacityHours;
        this.projectedWorkloadHours = projectedWorkloadHours;
        this.projectedAvailableCapacityHours = projectedAvailableCapacityHours;
        this.utilizationPercentage = utilizationPercentage;
        this.projectedUtilizationPercentage = projectedUtilizationPercentage;
    }

    public EmployeeAvailability(
            Long employeeId,
            String employeeEmail,
            boolean available,
            double capacityHours,
            double activeWorkloadHours,
            double availableCapacityHours,
            double projectedWorkloadHours,
            double projectedAvailableCapacityHours,
            double utilizationPercentage,
            double projectedUtilizationPercentage,
            AvailabilityStatus availabilityStatus) {
        this(
                employeeId,
                employeeEmail,
                null,
                null,
                available,
                capacityHours,
                activeWorkloadHours,
                availableCapacityHours,
                projectedWorkloadHours,
                projectedAvailableCapacityHours,
                utilizationPercentage,
                projectedUtilizationPercentage,
                availabilityStatus
        );
    }

    public EmployeeAvailability(
            Long employeeId,
            String employeeEmail,
            double capacityHours,
            double activeWorkloadHours,
            double availableCapacityHours,
            double projectedWorkloadHours,
            double projectedAvailableCapacityHours,
            double utilizationPercentage,
            double projectedUtilizationPercentage,
            AvailabilityStatus availabilityStatus) {
        this(
                employeeId,
                employeeEmail,
                null,
                null,
                projectedAvailableCapacityHours > 0.0,
                capacityHours,
                activeWorkloadHours,
                availableCapacityHours,
                projectedWorkloadHours,
                projectedAvailableCapacityHours,
                utilizationPercentage,
                projectedUtilizationPercentage,
                availabilityStatus
        );
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public String getEmployeeEmail() {
        return employeeEmail;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public boolean isAvailable() {
        return available;
    }

    public double getCapacityHours() {
        return capacityHours;
    }

    public double getActiveWorkloadHours() {
        return activeWorkloadHours;
    }

    public double getAvailableCapacityHours() {
        return availableCapacityHours;
    }

    public double getProjectedWorkloadHours() {
        return projectedWorkloadHours;
    }

    public double getProjectedAvailableCapacityHours() {
        return projectedAvailableCapacityHours;
    }

    public double getUtilizationPercentage() {
        return utilizationPercentage;
    }

    public double getProjectedUtilizationPercentage() {
        return projectedUtilizationPercentage;
    }

    public AvailabilityStatus getAvailabilityStatus() {
        return availabilityStatus;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof EmployeeAvailability that)) return false;
        return available == that.available
                && Double.compare(that.capacityHours, capacityHours) == 0
                && Double.compare(that.activeWorkloadHours, activeWorkloadHours) == 0
                && Double.compare(that.availableCapacityHours, availableCapacityHours) == 0
                && Double.compare(that.projectedWorkloadHours, projectedWorkloadHours) == 0
                && Double.compare(that.projectedAvailableCapacityHours, projectedAvailableCapacityHours) == 0
                && Double.compare(that.utilizationPercentage, utilizationPercentage) == 0
                && Double.compare(that.projectedUtilizationPercentage, projectedUtilizationPercentage) == 0
                && Objects.equals(employeeId, that.employeeId)
                && Objects.equals(employeeEmail, that.employeeEmail)
                && Objects.equals(firstName, that.firstName)
                && Objects.equals(lastName, that.lastName)
                && availabilityStatus == that.availabilityStatus;
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                employeeId, employeeEmail, firstName, lastName, available, capacityHours,
                activeWorkloadHours, availableCapacityHours, projectedWorkloadHours,
                projectedAvailableCapacityHours, utilizationPercentage,
                projectedUtilizationPercentage, availabilityStatus
        );
    }

    @Override
    public String toString() {
        return "EmployeeAvailability{" +
                "employeeId=" + employeeId +
                ", employeeEmail='" + employeeEmail + '\'' +
                ", firstName='" + firstName + '\'' +
                ", lastName='" + lastName + '\'' +
                ", available=" + available +
                ", capacityHours=" + capacityHours +
                ", activeWorkloadHours=" + activeWorkloadHours +
                ", availableCapacityHours=" + availableCapacityHours +
                ", projectedWorkloadHours=" + projectedWorkloadHours +
                ", projectedAvailableCapacityHours=" + projectedAvailableCapacityHours +
                ", utilizationPercentage=" + utilizationPercentage +
                ", projectedUtilizationPercentage=" + projectedUtilizationPercentage +
                ", availabilityStatus=" + availabilityStatus +
                '}';
    }
}
