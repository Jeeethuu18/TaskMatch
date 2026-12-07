package com.taskmatch.task.dto;

import com.taskmatch.task.TaskStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class TaskExecutionUpdateRequest {

    @NotNull(message = "Status is required")
    private TaskStatus status;

    @Min(value = 0, message = "Progress percentage must be between 0 and 100")
    @Max(value = 100, message = "Progress percentage must be between 0 and 100")
    private Integer progressPercentage;

    public TaskExecutionUpdateRequest() {
    }

    public TaskExecutionUpdateRequest(TaskStatus status) {
        this(status, null);
    }

    public TaskExecutionUpdateRequest(TaskStatus status, Integer progressPercentage) {
        this.status = status;
        this.progressPercentage = progressPercentage;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public Integer getProgressPercentage() {
        return progressPercentage;
    }

    public void setProgressPercentage(Integer progressPercentage) {
        this.progressPercentage = progressPercentage;
    }
}
