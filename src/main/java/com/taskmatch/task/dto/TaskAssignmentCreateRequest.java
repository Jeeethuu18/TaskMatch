package com.taskmatch.task.dto;

import jakarta.validation.constraints.NotNull;

public class TaskAssignmentCreateRequest {

    @NotNull(message = "Task ID is required")
    private Long taskId;

    @NotNull(message = "Employee ID is required")
    private Long employeeId;

    public TaskAssignmentCreateRequest() {
    }

    public TaskAssignmentCreateRequest(Long taskId, Long employeeId) {
        this.taskId = taskId;
        this.employeeId = employeeId;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }
}
