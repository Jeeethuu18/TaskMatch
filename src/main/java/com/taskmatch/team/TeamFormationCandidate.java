package com.taskmatch.team;

import com.taskmatch.workload.AvailabilityStatus;

import java.util.Objects;

/**
 * Immutable DTO representing an individual employee's suitability, skill coverage,
 * workload, and availability as a prospective project team member.
 */
public final class TeamFormationCandidate {

    private final Long employeeId;
    private final String employeeEmail;
    private final String firstName;
    private final String lastName;
    private final double yearsOfExperience;
    private final boolean experienceSatisfied;
    private final int skillCount;
    private final double averageSkillProficiency;
    private final int requiredSkillCount;
    private final int matchedSkillCount;
    private final double skillCoveragePercentage;
    private final double workloadHours;
    private final double capacityHours;
    private final double availableCapacityHours;
    private final double utilizationPercentage;
    private final boolean available;
    private final AvailabilityStatus availabilityStatus;
    private final boolean projectMember;
    private final String membershipRole;

    public TeamFormationCandidate(
            Long employeeId,
            String employeeEmail,
            String firstName,
            String lastName,
            double yearsOfExperience,
            boolean experienceSatisfied,
            int skillCount,
            double averageSkillProficiency,
            int requiredSkillCount,
            int matchedSkillCount,
            double skillCoveragePercentage,
            double workloadHours,
            double capacityHours,
            double availableCapacityHours,
            double utilizationPercentage,
            boolean available,
            AvailabilityStatus availabilityStatus,
            boolean projectMember,
            String membershipRole) {
        this.employeeId = Objects.requireNonNull(employeeId, "employeeId cannot be null");
        if (employeeId <= 0) {
            throw new IllegalArgumentException("employeeId must be positive: " + employeeId);
        }
        this.employeeEmail = Objects.requireNonNull(employeeEmail, "employeeEmail cannot be null");
        if (yearsOfExperience < 0.0) {
            throw new IllegalArgumentException("yearsOfExperience cannot be negative: " + yearsOfExperience);
        }
        if (skillCount < 0) {
            throw new IllegalArgumentException("skillCount cannot be negative: " + skillCount);
        }
        if (averageSkillProficiency < 0.0) {
            throw new IllegalArgumentException("averageSkillProficiency cannot be negative: " + averageSkillProficiency);
        }
        if (requiredSkillCount < 0) {
            throw new IllegalArgumentException("requiredSkillCount cannot be negative: " + requiredSkillCount);
        }
        if (matchedSkillCount < 0) {
            throw new IllegalArgumentException("matchedSkillCount cannot be negative: " + matchedSkillCount);
        }
        if (skillCoveragePercentage < 0.0) {
            throw new IllegalArgumentException("skillCoveragePercentage cannot be negative: " + skillCoveragePercentage);
        }
        if (workloadHours < 0.0) {
            throw new IllegalArgumentException("workloadHours cannot be negative: " + workloadHours);
        }
        if (capacityHours < 0.0) {
            throw new IllegalArgumentException("capacityHours cannot be negative: " + capacityHours);
        }
        if (availableCapacityHours < 0.0) {
            throw new IllegalArgumentException("availableCapacityHours cannot be negative: " + availableCapacityHours);
        }
        if (utilizationPercentage < 0.0) {
            throw new IllegalArgumentException("utilizationPercentage cannot be negative: " + utilizationPercentage);
        }
        this.availabilityStatus = Objects.requireNonNull(availabilityStatus, "availabilityStatus cannot be null");

        this.firstName = firstName;
        this.lastName = lastName;
        this.yearsOfExperience = yearsOfExperience;
        this.experienceSatisfied = experienceSatisfied;
        this.skillCount = skillCount;
        this.averageSkillProficiency = averageSkillProficiency;
        this.requiredSkillCount = requiredSkillCount;
        this.matchedSkillCount = matchedSkillCount;
        this.skillCoveragePercentage = skillCoveragePercentage;
        this.workloadHours = workloadHours;
        this.capacityHours = capacityHours;
        this.availableCapacityHours = availableCapacityHours;
        this.utilizationPercentage = utilizationPercentage;
        this.available = available;
        this.projectMember = projectMember;
        this.membershipRole = membershipRole;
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

    public double getYearsOfExperience() {
        return yearsOfExperience;
    }

    public boolean isExperienceSatisfied() {
        return experienceSatisfied;
    }

    public int getSkillCount() {
        return skillCount;
    }

    public double getAverageSkillProficiency() {
        return averageSkillProficiency;
    }

    public int getRequiredSkillCount() {
        return requiredSkillCount;
    }

    public int getMatchedSkillCount() {
        return matchedSkillCount;
    }

    public double getSkillCoveragePercentage() {
        return skillCoveragePercentage;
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

    public AvailabilityStatus getAvailabilityStatus() {
        return availabilityStatus;
    }

    public boolean isProjectMember() {
        return projectMember;
    }

    public String getMembershipRole() {
        return membershipRole;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TeamFormationCandidate that)) return false;
        return Double.compare(that.yearsOfExperience, yearsOfExperience) == 0
                && experienceSatisfied == that.experienceSatisfied
                && skillCount == that.skillCount
                && Double.compare(that.averageSkillProficiency, averageSkillProficiency) == 0
                && requiredSkillCount == that.requiredSkillCount
                && matchedSkillCount == that.matchedSkillCount
                && Double.compare(that.skillCoveragePercentage, skillCoveragePercentage) == 0
                && Double.compare(that.workloadHours, workloadHours) == 0
                && Double.compare(that.capacityHours, capacityHours) == 0
                && Double.compare(that.availableCapacityHours, availableCapacityHours) == 0
                && Double.compare(that.utilizationPercentage, utilizationPercentage) == 0
                && available == that.available
                && projectMember == that.projectMember
                && Objects.equals(employeeId, that.employeeId)
                && Objects.equals(employeeEmail, that.employeeEmail)
                && Objects.equals(firstName, that.firstName)
                && Objects.equals(lastName, that.lastName)
                && availabilityStatus == that.availabilityStatus
                && Objects.equals(membershipRole, that.membershipRole);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                employeeId, employeeEmail, firstName, lastName, yearsOfExperience,
                experienceSatisfied, skillCount, averageSkillProficiency, requiredSkillCount,
                matchedSkillCount, skillCoveragePercentage, workloadHours, capacityHours,
                availableCapacityHours, utilizationPercentage, available, availabilityStatus,
                projectMember, membershipRole
        );
    }

    @Override
    public String toString() {
        return "TeamFormationCandidate{" +
                "employeeId=" + employeeId +
                ", employeeEmail='" + employeeEmail + '\'' +
                ", firstName='" + firstName + '\'' +
                ", lastName='" + lastName + '\'' +
                ", yearsOfExperience=" + yearsOfExperience +
                ", experienceSatisfied=" + experienceSatisfied +
                ", skillCount=" + skillCount +
                ", averageSkillProficiency=" + averageSkillProficiency +
                ", requiredSkillCount=" + requiredSkillCount +
                ", matchedSkillCount=" + matchedSkillCount +
                ", skillCoveragePercentage=" + skillCoveragePercentage +
                ", workloadHours=" + workloadHours +
                ", capacityHours=" + capacityHours +
                ", availableCapacityHours=" + availableCapacityHours +
                ", utilizationPercentage=" + utilizationPercentage +
                ", available=" + available +
                ", availabilityStatus=" + availabilityStatus +
                ", projectMember=" + projectMember +
                ", membershipRole='" + membershipRole + '\'' +
                '}';
    }
}
