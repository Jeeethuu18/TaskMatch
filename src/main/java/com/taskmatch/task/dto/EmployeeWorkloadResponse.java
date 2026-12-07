package com.taskmatch.task.dto;

public class EmployeeWorkloadResponse {

    private Long employeeId;
    private String employeeEmail;
    private int totalAssignedTasks;
    private int activeTasksCount;
    private int completedTasksCount;
    private int cancelledTasksCount;
    private int totalEstimatedHours;
    private int activeEstimatedHours;
    private int overdueTasksCount;
    private int capacityThreshold;
    private boolean overloaded;

    public EmployeeWorkloadResponse() {
    }

    public EmployeeWorkloadResponse(Long employeeId, String employeeEmail, int totalAssignedTasks,
                                  int activeTasksCount, int completedTasksCount, int cancelledTasksCount,
                                  int totalEstimatedHours, int activeEstimatedHours, int overdueTasksCount,
                                  int capacityThreshold, boolean overloaded) {
        this.employeeId = employeeId;
        this.employeeEmail = employeeEmail;
        this.totalAssignedTasks = totalAssignedTasks;
        this.activeTasksCount = activeTasksCount;
        this.completedTasksCount = completedTasksCount;
        this.cancelledTasksCount = cancelledTasksCount;
        this.totalEstimatedHours = totalEstimatedHours;
        this.activeEstimatedHours = activeEstimatedHours;
        this.overdueTasksCount = overdueTasksCount;
        this.capacityThreshold = capacityThreshold;
        this.overloaded = overloaded;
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

    public int getTotalAssignedTasks() {
        return totalAssignedTasks;
    }

    public void setTotalAssignedTasks(int totalAssignedTasks) {
        this.totalAssignedTasks = totalAssignedTasks;
    }

    public int getActiveTasksCount() {
        return activeTasksCount;
    }

    public void setActiveTasksCount(int activeTasksCount) {
        this.activeTasksCount = activeTasksCount;
    }

    public int getCompletedTasksCount() {
        return completedTasksCount;
    }

    public void setCompletedTasksCount(int completedTasksCount) {
        this.completedTasksCount = completedTasksCount;
    }

    public int getCancelledTasksCount() {
        return cancelledTasksCount;
    }

    public void setCancelledTasksCount(int cancelledTasksCount) {
        this.cancelledTasksCount = cancelledTasksCount;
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

    public int getOverdueTasksCount() {
        return overdueTasksCount;
    }

    public void setOverdueTasksCount(int overdueTasksCount) {
        this.overdueTasksCount = overdueTasksCount;
    }

    public int getCapacityThreshold() {
        return capacityThreshold;
    }

    public void setCapacityThreshold(int capacityThreshold) {
        this.capacityThreshold = capacityThreshold;
    }

    public boolean isOverloaded() {
        return overloaded;
    }

    public void setOverloaded(boolean overloaded) {
        this.overloaded = overloaded;
    }
}
