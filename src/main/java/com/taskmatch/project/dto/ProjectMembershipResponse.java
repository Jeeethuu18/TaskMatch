package com.taskmatch.project.dto;

import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRole;

import java.time.LocalDateTime;

public class ProjectMembershipResponse {

    private Long id;
    private Long projectId;
    private String projectName;
    private Long employeeId;
    private String employeeEmail;
    private ProjectMembershipRole membershipRole;
    private LocalDateTime joinedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public ProjectMembershipResponse() {
    }

    public ProjectMembershipResponse(Long id, Long projectId, Long employeeId, String employeeEmail,
                                     ProjectMembershipRole membershipRole, LocalDateTime joinedAt,
                                     LocalDateTime createdAt, LocalDateTime updatedAt) {
        this(id, projectId, null, employeeId, employeeEmail, membershipRole, joinedAt, createdAt, updatedAt);
    }

    public ProjectMembershipResponse(Long id, Long projectId, String projectName, Long employeeId,
                                     String employeeEmail, ProjectMembershipRole membershipRole,
                                     LocalDateTime joinedAt, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.projectId = projectId;
        this.projectName = projectName;
        this.employeeId = employeeId;
        this.employeeEmail = employeeEmail;
        this.membershipRole = membershipRole;
        this.joinedAt = joinedAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static ProjectMembershipResponse from(ProjectMembership membership) {
        if (membership == null) {
            return null;
        }
        Long projectId = membership.getProject() != null ? membership.getProject().getId() : null;
        String projectName = membership.getProject() != null ? membership.getProject().getName() : null;
        Long employeeId = membership.getEmployee() != null ? membership.getEmployee().getId() : null;
        String employeeEmail = membership.getEmployee() != null ? membership.getEmployee().getEmail() : null;
        return new ProjectMembershipResponse(
                membership.getId(),
                projectId,
                projectName,
                employeeId,
                employeeEmail,
                membership.getMembershipRole(),
                membership.getJoinedAt(),
                membership.getCreatedAt(),
                membership.getUpdatedAt()
        );
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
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

    public ProjectMembershipRole getMembershipRole() {
        return membershipRole;
    }

    public void setMembershipRole(ProjectMembershipRole membershipRole) {
        this.membershipRole = membershipRole;
    }

    public LocalDateTime getJoinedAt() {
        return joinedAt;
    }

    public void setJoinedAt(LocalDateTime joinedAt) {
        this.joinedAt = joinedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
