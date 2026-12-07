package com.taskmatch.team;

import com.taskmatch.workload.AvailabilityStatus;
import com.taskmatch.workload.CapacityStatus;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable snapshot of an eligible proposed team member within a team composition evaluation.
 * Exposes workload capacity, availability context, and skills contributed to the project.
 */
public class TeamCompositionMemberContext {

    private final Long employeeId;
    private final String email;
    private final String firstName;
    private final String lastName;
    private final CapacityStatus capacityStatus;
    private final AvailabilityStatus availabilityStatus;
    private final double workloadHours;
    private final double capacityHours;
    private final double availableCapacityHours;
    private final double utilizationPercentage;
    private final boolean available;
    private final List<Long> contributedSkillIds;

    public TeamCompositionMemberContext(Long employeeId,
                                        String email,
                                        String firstName,
                                        String lastName,
                                        CapacityStatus capacityStatus,
                                        AvailabilityStatus availabilityStatus,
                                        double workloadHours,
                                        double capacityHours,
                                        double availableCapacityHours,
                                        double utilizationPercentage,
                                        boolean available,
                                        List<Long> contributedSkillIds) {
        this.employeeId = Objects.requireNonNull(employeeId, "employeeId cannot be null");
        this.email = email;
        this.firstName = firstName;
        this.lastName = lastName;
        this.capacityStatus = capacityStatus != null ? capacityStatus : CapacityStatus.AVAILABLE;
        this.availabilityStatus = availabilityStatus != null ? availabilityStatus : AvailabilityStatus.AVAILABLE;
        this.workloadHours = workloadHours;
        this.capacityHours = capacityHours;
        this.availableCapacityHours = availableCapacityHours;
        this.utilizationPercentage = utilizationPercentage;
        this.available = available;
        this.contributedSkillIds = contributedSkillIds != null
                ? List.copyOf(contributedSkillIds)
                : Collections.emptyList();
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public String getEmail() {
        return email;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public CapacityStatus getCapacityStatus() {
        return capacityStatus;
    }

    public AvailabilityStatus getAvailabilityStatus() {
        return availabilityStatus;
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

    public boolean isAvailable() {
        return available;
    }

    public List<Long> getContributedSkillIds() {
        return contributedSkillIds;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TeamCompositionMemberContext that)) return false;
        return Double.compare(that.workloadHours, workloadHours) == 0
                && Double.compare(that.capacityHours, capacityHours) == 0
                && Double.compare(that.availableCapacityHours, availableCapacityHours) == 0
                && Double.compare(that.utilizationPercentage, utilizationPercentage) == 0
                && available == that.available
                && Objects.equals(employeeId, that.employeeId)
                && Objects.equals(email, that.email)
                && Objects.equals(firstName, that.firstName)
                && Objects.equals(lastName, that.lastName)
                && capacityStatus == that.capacityStatus
                && availabilityStatus == that.availabilityStatus
                && Objects.equals(contributedSkillIds, that.contributedSkillIds);
    }

    @Override
    public int hashCode() {
        return Objects.hash(employeeId, email, firstName, lastName, capacityStatus, availabilityStatus,
                workloadHours, capacityHours, availableCapacityHours, utilizationPercentage, available, contributedSkillIds);
    }

    @Override
    public String toString() {
        return "TeamCompositionMemberContext{" +
                "employeeId=" + employeeId +
                ", email='" + email + '\'' +
                ", firstName='" + firstName + '\'' +
                ", lastName='" + lastName + '\'' +
                ", capacityStatus=" + capacityStatus +
                ", availabilityStatus=" + availabilityStatus +
                ", workloadHours=" + workloadHours +
                ", capacityHours=" + capacityHours +
                ", availableCapacityHours=" + availableCapacityHours +
                ", utilizationPercentage=" + utilizationPercentage +
                ", available=" + available +
                ", contributedSkillIds=" + contributedSkillIds +
                '}';
    }
}
