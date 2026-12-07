package com.taskmatch.application.dto;

import jakarta.validation.constraints.NotNull;

public class ApplyJobRequest {

    @NotNull(message = "Job ID is required")
    private Long jobId;

    public ApplyJobRequest() {
    }

    public ApplyJobRequest(Long jobId) {
        this.jobId = jobId;
    }

    public Long getJobId() {
        return jobId;
    }

    public void setJobId(Long jobId) {
        this.jobId = jobId;
    }
}
