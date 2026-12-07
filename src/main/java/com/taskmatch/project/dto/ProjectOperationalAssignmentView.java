package com.taskmatch.project.dto;

import com.taskmatch.task.TaskAssignment;

import java.time.LocalDateTime;

public class ProjectOperationalAssignmentView {

    private Long assignmentId;
    private Long employeeId;
    private String employeeEmail;
    private LocalDateTime assignedAt;

    public ProjectOperationalAssignmentView() {
    }

    public ProjectOperationalAssignmentView(Long assignmentId, Long employeeId, String employeeEmail, LocalDateTime assignedAt) {
        this.assignmentId = assignmentId;
        this.employeeId = employeeId;
        this.employeeEmail = employeeEmail;
        this.assignedAt = assignedAt;
    }

    public static ProjectOperationalAssignmentView from(TaskAssignment assignment) {
        if (assignment == null) {
            return null;
        }
        Long employeeId = assignment.getEmployee() != null ? assignment.getEmployee().getId() : null;
        String employeeEmail = assignment.getEmployee() != null ? assignment.getEmployee().getEmail() : null;
        return new ProjectOperationalAssignmentView(
                assignment.getId(),
                employeeId,
                employeeEmail,
                assignment.getAssignedAt()
        );
    }

    public Long getAssignmentId() {
        return assignmentId;
    }

    public Long getId() {
        return assignmentId;
    }

    public void setAssignmentId(Long assignmentId) {
        this.assignmentId = assignmentId;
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

    public LocalDateTime getAssignedAt() {
        return assignedAt;
    }

    public void setAssignedAt(LocalDateTime assignedAt) {
        this.assignedAt = assignedAt;
    }
}
