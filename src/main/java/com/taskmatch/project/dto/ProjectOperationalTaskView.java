package com.taskmatch.project.dto;

import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ProjectOperationalTaskView {

    private Long taskId;
    private String title;
    private String description;
    private TaskStatus status;
    private TaskPriority priority;
    private Integer estimatedHours;
    private LocalDate dueDate;
    private Integer progressPercentage;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private List<ProjectOperationalAssignmentView> assignments = new ArrayList<>();
    private List<Long> assignedEmployeeIds = new ArrayList<>();

    public ProjectOperationalTaskView() {
    }

    public ProjectOperationalTaskView(Long taskId, String title, String description, TaskStatus status,
                                      TaskPriority priority, Integer estimatedHours, LocalDate dueDate,
                                      Integer progressPercentage, LocalDateTime startedAt, LocalDateTime completedAt,
                                      List<ProjectOperationalAssignmentView> assignments, List<Long> assignedEmployeeIds) {
        this.taskId = taskId;
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = priority;
        this.estimatedHours = estimatedHours;
        this.dueDate = dueDate;
        this.progressPercentage = progressPercentage != null ? progressPercentage : 0;
        this.startedAt = startedAt;
        this.completedAt = completedAt;
        this.assignments = assignments != null ? assignments : new ArrayList<>();
        this.assignedEmployeeIds = assignedEmployeeIds != null ? assignedEmployeeIds : new ArrayList<>();
    }

    public static ProjectOperationalTaskView from(Task task, List<TaskAssignment> taskAssignments) {
        if (task == null) {
            return null;
        }
        List<ProjectOperationalAssignmentView> assignmentViews = new ArrayList<>();
        List<Long> empIds = new ArrayList<>();
        if (taskAssignments != null) {
            for (TaskAssignment ta : taskAssignments) {
                assignmentViews.add(ProjectOperationalAssignmentView.from(ta));
                if (ta.getEmployee() != null && ta.getEmployee().getId() != null) {
                    empIds.add(ta.getEmployee().getId());
                }
            }
        }
        return new ProjectOperationalTaskView(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority(),
                task.getEstimatedHours(),
                task.getDueDate(),
                task.getProgressPercentage(),
                task.getStartedAt(),
                task.getCompletedAt(),
                assignmentViews,
                empIds
        );
    }

    public Long getTaskId() {
        return taskId;
    }

    public Long getId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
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

    public List<ProjectOperationalAssignmentView> getAssignments() {
        return assignments;
    }

    public void setAssignments(List<ProjectOperationalAssignmentView> assignments) {
        this.assignments = assignments;
    }

    public List<Long> getAssignedEmployeeIds() {
        return assignedEmployeeIds;
    }

    public void setAssignedEmployeeIds(List<Long> assignedEmployeeIds) {
        this.assignedEmployeeIds = assignedEmployeeIds;
    }
}
