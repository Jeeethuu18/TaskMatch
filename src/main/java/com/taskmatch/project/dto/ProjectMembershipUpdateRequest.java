package com.taskmatch.project.dto;

import com.taskmatch.project.ProjectMembershipRole;
import jakarta.validation.constraints.NotNull;

public class ProjectMembershipUpdateRequest {

    @NotNull(message = "Membership role is required")
    private ProjectMembershipRole membershipRole;

    public ProjectMembershipUpdateRequest() {
    }

    public ProjectMembershipUpdateRequest(ProjectMembershipRole membershipRole) {
        this.membershipRole = membershipRole;
    }

    public ProjectMembershipRole getMembershipRole() {
        return membershipRole;
    }

    public void setMembershipRole(ProjectMembershipRole membershipRole) {
        this.membershipRole = membershipRole;
    }
}
