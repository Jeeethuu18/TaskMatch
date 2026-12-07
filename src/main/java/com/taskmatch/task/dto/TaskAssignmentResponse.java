package com.taskmatch.task.dto;

import com.taskmatch.task.TaskAssignment;

import java.time.LocalDateTime;

public class TaskAssignmentResponse {

    private Long id;
    private Long taskId;
    private String taskTitle;
    private Long employeeId;
    private LocalDateTime assignedAt;
    private LocalDateTime updatedAt;

    public TaskAssignmentResponse() {
    }

    public TaskAssignmentResponse(Long id, Long taskId, String taskTitle, Long employeeId,
                                  LocalDateTime assignedAt, LocalDateTime updatedAt) {
        this.id = id;
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.employeeId = employeeId;
        this.assignedAt = assignedAt;
        this.updatedAt = updatedAt;
    }

    public static TaskAssignmentResponse from(TaskAssignment assignment) {
        if (assignment == null) {
            return null;
        }
        Long taskId = assignment.getTask() != null ? assignment.getTask().getId() : null;
        String taskTitle = assignment.getTask() != null ? assignment.getTask().getTitle() : null;
        Long employeeId = assignment.getEmployee() != null ? assignment.getEmployee().getId() : null;
        return new TaskAssignmentResponse(
                assignment.getId(),
                taskId,
                taskTitle,
                employeeId,
                assignment.getAssignedAt(),
                assignment.getUpdatedAt()
        );
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public String getTaskTitle() {
        return taskTitle;
    }

    public void setTaskTitle(String taskTitle) {
        this.taskTitle = taskTitle;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }

    public LocalDateTime getAssignedAt() {
        return assignedAt;
    }

    public void setAssignedAt(LocalDateTime assignedAt) {
        this.assignedAt = assignedAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
