package com.taskmatch.task.dto;

public class PortfolioDeliveryHealthSummaryResponse {

    private int totalActiveTasks;
    private int criticalRiskTasksCount;
    private int highRiskTasksCount;
    private int mediumRiskTasksCount;
    private int lowRiskTasksCount;
    private double healthIndexScore;
    private int overdueTasksCount;
    private int unassignedAtRiskTasksCount;
    private int overloadedAssigneeTasksCount;
    private int skillMismatchedTasksCount;

    public PortfolioDeliveryHealthSummaryResponse() {
    }

    public PortfolioDeliveryHealthSummaryResponse(int totalActiveTasks,
                                                  int criticalRiskTasksCount,
                                                  int highRiskTasksCount,
                                                  int mediumRiskTasksCount,
                                                  int lowRiskTasksCount,
                                                  double healthIndexScore,
                                                  int overdueTasksCount,
                                                  int unassignedAtRiskTasksCount,
                                                  int overloadedAssigneeTasksCount,
                                                  int skillMismatchedTasksCount) {
        this.totalActiveTasks = totalActiveTasks;
        this.criticalRiskTasksCount = criticalRiskTasksCount;
        this.highRiskTasksCount = highRiskTasksCount;
        this.mediumRiskTasksCount = mediumRiskTasksCount;
        this.lowRiskTasksCount = lowRiskTasksCount;
        this.healthIndexScore = healthIndexScore;
        this.overdueTasksCount = overdueTasksCount;
        this.unassignedAtRiskTasksCount = unassignedAtRiskTasksCount;
        this.overloadedAssigneeTasksCount = overloadedAssigneeTasksCount;
        this.skillMismatchedTasksCount = skillMismatchedTasksCount;
    }

    public int getTotalActiveTasks() {
        return totalActiveTasks;
    }

    public void setTotalActiveTasks(int totalActiveTasks) {
        this.totalActiveTasks = totalActiveTasks;
    }

    public int getCriticalRiskTasksCount() {
        return criticalRiskTasksCount;
    }

    public void setCriticalRiskTasksCount(int criticalRiskTasksCount) {
        this.criticalRiskTasksCount = criticalRiskTasksCount;
    }

    public int getHighRiskTasksCount() {
        return highRiskTasksCount;
    }

    public void setHighRiskTasksCount(int highRiskTasksCount) {
        this.highRiskTasksCount = highRiskTasksCount;
    }

    public int getMediumRiskTasksCount() {
        return mediumRiskTasksCount;
    }

    public void setMediumRiskTasksCount(int mediumRiskTasksCount) {
        this.mediumRiskTasksCount = mediumRiskTasksCount;
    }

    public int getLowRiskTasksCount() {
        return lowRiskTasksCount;
    }

    public void setLowRiskTasksCount(int lowRiskTasksCount) {
        this.lowRiskTasksCount = lowRiskTasksCount;
    }

    public double getHealthIndexScore() {
        return healthIndexScore;
    }

    public void setHealthIndexScore(double healthIndexScore) {
        this.healthIndexScore = healthIndexScore;
    }

    public int getOverdueTasksCount() {
        return overdueTasksCount;
    }

    public void setOverdueTasksCount(int overdueTasksCount) {
        this.overdueTasksCount = overdueTasksCount;
    }

    public int getUnassignedAtRiskTasksCount() {
        return unassignedAtRiskTasksCount;
    }

    public void setUnassignedAtRiskTasksCount(int unassignedAtRiskTasksCount) {
        this.unassignedAtRiskTasksCount = unassignedAtRiskTasksCount;
    }

    public int getOverloadedAssigneeTasksCount() {
        return overloadedAssigneeTasksCount;
    }

    public void setOverloadedAssigneeTasksCount(int overloadedAssigneeTasksCount) {
        this.overloadedAssigneeTasksCount = overloadedAssigneeTasksCount;
    }

    public int getSkillMismatchedTasksCount() {
        return skillMismatchedTasksCount;
    }

    public void setSkillMismatchedTasksCount(int skillMismatchedTasksCount) {
        this.skillMismatchedTasksCount = skillMismatchedTasksCount;
    }
}
