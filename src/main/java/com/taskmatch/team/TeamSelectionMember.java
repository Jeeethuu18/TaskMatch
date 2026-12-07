package com.taskmatch.team;

import com.taskmatch.workload.AvailabilityStatus;
import com.taskmatch.workload.CapacityStatus;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable representation of a selected employee in an optimized team,
 * capturing profile details, workload metrics, and contributed project skills.
 */
public class TeamSelectionMember {

    private final Long employeeId;
    private final String firstName;
    private final String lastName;
    private final double workloadHours;
    private final double capacityHours;
    private final double availableCapacityHours;
    private final double utilizationPercentage;
    private final CapacityStatus capacityStatus;
    private final AvailabilityStatus availabilityStatus;
    private final List<Long> contributedSkillIds;

    public TeamSelectionMember(Long employeeId,
                               String firstName,
                               String lastName,
                               double workloadHours,
                               double capacityHours,
                               double availableCapacityHours,
                               double utilizationPercentage,
                               CapacityStatus capacityStatus,
                               AvailabilityStatus availabilityStatus,
                               List<Long> contributedSkillIds) {
        this.employeeId = Objects.requireNonNull(employeeId, "employeeId cannot be null");
        this.firstName = firstName;
        this.lastName = lastName;
        this.workloadHours = workloadHours;
        this.capacityHours = capacityHours;
        this.availableCapacityHours = availableCapacityHours;
        this.utilizationPercentage = utilizationPercentage;
        this.capacityStatus = capacityStatus != null ? capacityStatus : CapacityStatus.AVAILABLE;
        this.availabilityStatus = availabilityStatus != null ? availabilityStatus : AvailabilityStatus.AVAILABLE;
        this.contributedSkillIds = contributedSkillIds != null
                ? List.copyOf(contributedSkillIds)
                : Collections.emptyList();
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public double getWorkloadHours() {
        return workloadHours;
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

    public CapacityStatus getCapacityStatus() {
        return capacityStatus;
    }

    public AvailabilityStatus getAvailabilityStatus() {
        return availabilityStatus;
    }

    public List<Long> getContributedSkillIds() {
        return contributedSkillIds;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TeamSelectionMember that)) return false;
        return Double.compare(that.workloadHours, workloadHours) == 0
                && Double.compare(that.capacityHours, capacityHours) == 0
                && Double.compare(that.availableCapacityHours, availableCapacityHours) == 0
                && Double.compare(that.utilizationPercentage, utilizationPercentage) == 0
                && Objects.equals(employeeId, that.employeeId)
                && Objects.equals(firstName, that.firstName)
                && Objects.equals(lastName, that.lastName)
                && capacityStatus == that.capacityStatus
                && availabilityStatus == that.availabilityStatus
                && Objects.equals(contributedSkillIds, that.contributedSkillIds);
    }

    @Override
    public int hashCode() {
        return Objects.hash(employeeId, firstName, lastName, workloadHours, capacityHours,
                availableCapacityHours, utilizationPercentage, capacityStatus, availabilityStatus, contributedSkillIds);
    }

    @Override
    public String toString() {
        return "TeamSelectionMember{" +
                "employeeId=" + employeeId +
                ", firstName='" + firstName + '\'' +
                ", lastName='" + lastName + '\'' +
                ", workloadHours=" + workloadHours +
                ", capacityHours=" + capacityHours +
                ", availableCapacityHours=" + availableCapacityHours +
                ", utilizationPercentage=" + utilizationPercentage +
                ", capacityStatus=" + capacityStatus +
                ", availabilityStatus=" + availabilityStatus +
                ", contributedSkillIds=" + contributedSkillIds +
                '}';
    }
}
