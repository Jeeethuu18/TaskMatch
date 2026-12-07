package com.taskmatch.task.dto;

import com.taskmatch.task.TaskStatus;
import jakarta.validation.constraints.NotNull;

public class EmployeeTaskStatusUpdateRequest {

    @NotNull(message = "Status is required")
    private TaskStatus status;

    public EmployeeTaskStatusUpdateRequest() {
    }

    public EmployeeTaskStatusUpdateRequest(TaskStatus status) {
        this.status = status;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }
}
