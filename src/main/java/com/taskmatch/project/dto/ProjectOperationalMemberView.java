package com.taskmatch.project.dto;

import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRole;

import java.time.LocalDateTime;

public class ProjectOperationalMemberView {

    private Long membershipId;
    private Long employeeId;
    private String employeeEmail;
    private ProjectMembershipRole role;
    private LocalDateTime joinedAt;

    public ProjectOperationalMemberView() {
    }

    public ProjectOperationalMemberView(Long membershipId, Long employeeId, String employeeEmail,
                                        ProjectMembershipRole role, LocalDateTime joinedAt) {
        this.membershipId = membershipId;
        this.employeeId = employeeId;
        this.employeeEmail = employeeEmail;
        this.role = role;
        this.joinedAt = joinedAt;
    }

    public static ProjectOperationalMemberView from(ProjectMembership membership) {
        if (membership == null) {
            return null;
        }
        Long employeeId = membership.getEmployee() != null ? membership.getEmployee().getId() : null;
        String employeeEmail = membership.getEmployee() != null ? membership.getEmployee().getEmail() : null;
        return new ProjectOperationalMemberView(
                membership.getId(),
                employeeId,
                employeeEmail,
                membership.getMembershipRole(),
                membership.getJoinedAt()
        );
    }

    public Long getMembershipId() {
        return membershipId;
    }

    public Long getId() {
        return membershipId;
    }

    public void setMembershipId(Long membershipId) {
        this.membershipId = membershipId;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }

    public String getEmployeeEmail() {
        return employeeEmail;
    }

    public void setEmployeeEmail(String employeeEmail) {
        this.employeeEmail = employeeEmail;
    }

    public ProjectMembershipRole getRole() {
        return role;
    }

    public void setRole(ProjectMembershipRole role) {
        this.role = role;
    }

    public LocalDateTime getJoinedAt() {
        return joinedAt;
    }

    public void setJoinedAt(LocalDateTime joinedAt) {
        this.joinedAt = joinedAt;
    }
}
