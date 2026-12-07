package com.taskmatch.task;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class TaskResponse {

    private Long id;
    private String title;
    private String description;
    private TaskStatus status;
    private TaskPriority priority;
    private Integer estimatedHours;
    private LocalDate dueDate;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long projectId;
    private String projectName;
    private Integer progressPercentage;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;

    public TaskResponse() {
    }

    public TaskResponse(Long id, String title, String description, TaskStatus status, TaskPriority priority,
                        Integer estimatedHours, LocalDate dueDate, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this(id, title, description, status, priority, estimatedHours, dueDate, createdAt, updatedAt, null, null);
    }

    public TaskResponse(Long id, String title, String description, TaskStatus status, TaskPriority priority,
                        Integer estimatedHours, LocalDate dueDate, LocalDateTime createdAt, LocalDateTime updatedAt,
                        Long projectId, String projectName) {
        this(id, title, description, status, priority, estimatedHours, dueDate, createdAt, updatedAt, projectId, projectName, 0, null, null);
    }

    public TaskResponse(Long id, String title, String description, TaskStatus status, TaskPriority priority,
                        Integer estimatedHours, LocalDate dueDate, LocalDateTime createdAt, LocalDateTime updatedAt,
                        Long projectId, String projectName, Integer progressPercentage, LocalDateTime startedAt, LocalDateTime completedAt) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = priority;
        this.estimatedHours = estimatedHours;
        this.dueDate = dueDate;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.projectId = projectId;
        this.projectName = projectName;
        this.progressPercentage = progressPercentage != null ? progressPercentage : 0;
        this.startedAt = startedAt;
        this.completedAt = completedAt;
    }

    public static TaskResponse from(Task task) {
        if (task == null) {
            return null;
        }
        Long projectId = null;
        String projectName = null;
        if (task.getProject() != null) {
            try {
                projectId = task.getProject().getId();
                if (jakarta.persistence.Persistence.getPersistenceUtil().isLoaded(task.getProject())) {
                    projectName = task.getProject().getName();
                }
            } catch (Exception ignored) {
            }
        }
        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority(),
                task.getEstimatedHours(),
                task.getDueDate(),
                task.getCreatedAt(),
                task.getUpdatedAt(),
                projectId,
                projectName,
                task.getProgressPercentage() != null ? task.getProgressPercentage() : 0,
                task.getStartedAt(),
                task.getCompletedAt()
        );
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public void setPriority(TaskPriority priority) {
        this.priority = priority;
    }

    public Integer getEstimatedHours() {
        return estimatedHours;
    }

    public void setEstimatedHours(Integer estimatedHours) {
        this.estimatedHours = estimatedHours;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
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

    public Integer getProgressPercentage() {
        return progressPercentage;
    }

    public void setProgressPercentage(Integer progressPercentage) {
        this.progressPercentage = progressPercentage;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }
}
