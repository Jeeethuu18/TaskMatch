package com.taskmatch.application.dto;

import com.taskmatch.application.ApplicationStatus;
import com.taskmatch.application.JobApplication;

import java.time.LocalDateTime;

public class JobApplicationResponse {

    private Long id;
    private Long userId;
    private Long jobId;
    private String jobTitle;
    private ApplicationStatus status;
    private LocalDateTime appliedAt;
    private LocalDateTime updatedAt;

    public JobApplicationResponse() {
    }

    public JobApplicationResponse(Long id, Long userId, Long jobId, String jobTitle,
                                  ApplicationStatus status, LocalDateTime appliedAt, LocalDateTime updatedAt) {
        this.id = id;
        this.userId = userId;
        this.jobId = jobId;
        this.jobTitle = jobTitle;
        this.status = status;
        this.appliedAt = appliedAt;
        this.updatedAt = updatedAt;
    }

    public static JobApplicationResponse from(JobApplication application) {
        if (application == null) {
            return null;
        }
        Long userId = null;
        if (application.getUser() != null) {
            try {
                userId = application.getUser().getId();
            } catch (Exception ignored) {
            }
        }
        Long jobId = null;
        String jobTitle = null;
        if (application.getJob() != null) {
            try {
                jobId = application.getJob().getId();
                jobTitle = application.getJob().getTitle();
            } catch (Exception ignored) {
            }
        }
        return new JobApplicationResponse(
                application.getId(),
                userId,
                jobId,
                jobTitle,
                application.getStatus(),
                application.getAppliedAt(),
                application.getUpdatedAt()
        );
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getJobId() {
        return jobId;
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public ApplicationStatus getStatus() {
        return status;
    }

    public LocalDateTime getAppliedAt() {
        return appliedAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
