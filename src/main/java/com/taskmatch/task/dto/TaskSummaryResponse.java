package com.taskmatch.task.dto;

public class TaskSummaryResponse {

    private long totalTasks;
    private long todoTasks;
    private long inProgressTasks;
    private long completedTasks;
    private long cancelledTasks;
    private long lowPriorityTasks;
    private long mediumPriorityTasks;
    private long highPriorityTasks;
    private long criticalPriorityTasks;
    private long assignedTasks;
    private long unassignedTasks;
    private long overdueTasks;
    private long dueSoonTasks;
    private long tasksWithoutDueDate;
    private int totalEstimatedHours;
    private int activeEstimatedHours;
    private int completedEstimatedHours;
    private double completionRate;

    public TaskSummaryResponse() {
    }

    public TaskSummaryResponse(long totalTasks, long todoTasks, long inProgressTasks,
                               long completedTasks, long cancelledTasks,
                               long lowPriorityTasks, long mediumPriorityTasks,
                               long highPriorityTasks, long criticalPriorityTasks,
                               long assignedTasks, long unassignedTasks,
                               long overdueTasks, long dueSoonTasks,
                               long tasksWithoutDueDate,
                               int totalEstimatedHours, int activeEstimatedHours,
                               int completedEstimatedHours, double completionRate) {
        this.totalTasks = totalTasks;
        this.todoTasks = todoTasks;
        this.inProgressTasks = inProgressTasks;
        this.completedTasks = completedTasks;
        this.cancelledTasks = cancelledTasks;
        this.lowPriorityTasks = lowPriorityTasks;
        this.mediumPriorityTasks = mediumPriorityTasks;
        this.highPriorityTasks = highPriorityTasks;
        this.criticalPriorityTasks = criticalPriorityTasks;
        this.assignedTasks = assignedTasks;
        this.unassignedTasks = unassignedTasks;
        this.overdueTasks = overdueTasks;
        this.dueSoonTasks = dueSoonTasks;
        this.tasksWithoutDueDate = tasksWithoutDueDate;
        this.totalEstimatedHours = totalEstimatedHours;
        this.activeEstimatedHours = activeEstimatedHours;
        this.completedEstimatedHours = completedEstimatedHours;
        this.completionRate = completionRate;
    }

    public long getTotalTasks() {
        return totalTasks;
    }

    public void setTotalTasks(long totalTasks) {
        this.totalTasks = totalTasks;
    }

    public long getTodoTasks() {
        return todoTasks;
    }

    public void setTodoTasks(long todoTasks) {
        this.todoTasks = todoTasks;
    }

    public long getInProgressTasks() {
        return inProgressTasks;
    }

    public void setInProgressTasks(long inProgressTasks) {
        this.inProgressTasks = inProgressTasks;
    }

    public long getCompletedTasks() {
        return completedTasks;
    }

    public void setCompletedTasks(long completedTasks) {
        this.completedTasks = completedTasks;
    }

    public long getCancelledTasks() {
        return cancelledTasks;
    }

    public void setCancelledTasks(long cancelledTasks) {
        this.cancelledTasks = cancelledTasks;
    }

    public long getLowPriorityTasks() {
        return lowPriorityTasks;
    }

    public void setLowPriorityTasks(long lowPriorityTasks) {
        this.lowPriorityTasks = lowPriorityTasks;
    }

    public long getMediumPriorityTasks() {
        return mediumPriorityTasks;
    }

    public void setMediumPriorityTasks(long mediumPriorityTasks) {
        this.mediumPriorityTasks = mediumPriorityTasks;
    }

    public long getHighPriorityTasks() {
        return highPriorityTasks;
    }

    public void setHighPriorityTasks(long highPriorityTasks) {
        this.highPriorityTasks = highPriorityTasks;
    }

    public long getCriticalPriorityTasks() {
        return criticalPriorityTasks;
    }

    public void setCriticalPriorityTasks(long criticalPriorityTasks) {
        this.criticalPriorityTasks = criticalPriorityTasks;
    }

    public long getAssignedTasks() {
        return assignedTasks;
    }

    public void setAssignedTasks(long assignedTasks) {
        this.assignedTasks = assignedTasks;
    }

    public long getUnassignedTasks() {
        return unassignedTasks;
    }

    public void setUnassignedTasks(long unassignedTasks) {
        this.unassignedTasks = unassignedTasks;
    }

    public long getOverdueTasks() {
        return overdueTasks;
    }

    public void setOverdueTasks(long overdueTasks) {
        this.overdueTasks = overdueTasks;
    }

    public long getDueSoonTasks() {
        return dueSoonTasks;
    }

    public void setDueSoonTasks(long dueSoonTasks) {
        this.dueSoonTasks = dueSoonTasks;
    }

    public long getTasksWithoutDueDate() {
        return tasksWithoutDueDate;
    }

    public void setTasksWithoutDueDate(long tasksWithoutDueDate) {
        this.tasksWithoutDueDate = tasksWithoutDueDate;
    }

    public int getTotalEstimatedHours() {
        return totalEstimatedHours;
    }

    public void setTotalEstimatedHours(int totalEstimatedHours) {
        this.totalEstimatedHours = totalEstimatedHours;
    }

    public int getActiveEstimatedHours() {
        return activeEstimatedHours;
    }

    public void setActiveEstimatedHours(int activeEstimatedHours) {
        this.activeEstimatedHours = activeEstimatedHours;
    }

    public int getCompletedEstimatedHours() {
        return completedEstimatedHours;
    }

    public void setCompletedEstimatedHours(int completedEstimatedHours) {
        this.completedEstimatedHours = completedEstimatedHours;
    }

    public double getCompletionRate() {
        return completionRate;
    }

    public void setCompletionRate(double completionRate) {
        this.completionRate = completionRate;
    }
}
