package com.taskmatch.project.dto;

import com.taskmatch.project.ProjectMembershipRole;
import jakarta.validation.constraints.NotNull;

public class ProjectMembershipCreateRequest {

    @NotNull(message = "Employee ID is required")
    private Long employeeId;

    @NotNull(message = "Membership role is required")
    private ProjectMembershipRole membershipRole;

    public ProjectMembershipCreateRequest() {
    }

    public ProjectMembershipCreateRequest(Long employeeId, ProjectMembershipRole membershipRole) {
        this.employeeId = employeeId;
        this.membershipRole = membershipRole;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }

    public ProjectMembershipRole getMembershipRole() {
        return membershipRole;
    }

    public void setMembershipRole(ProjectMembershipRole membershipRole) {
        this.membershipRole = membershipRole;
    }
}
