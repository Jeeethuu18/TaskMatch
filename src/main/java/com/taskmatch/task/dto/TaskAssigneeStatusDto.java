package com.taskmatch.task.dto;

public class TaskAssigneeStatusDto {

    private Long employeeId;
    private String email;
    private int currentActiveHours;
    private boolean overloaded;
    private boolean fullyQualified;
    private int deficientSkillsCount;

    public TaskAssigneeStatusDto() {
    }

    public TaskAssigneeStatusDto(Long employeeId,
                                 String email,
                                 int currentActiveHours,
                                 boolean overloaded,
                                 boolean fullyQualified,
                                 int deficientSkillsCount) {
        this.employeeId = employeeId;
        this.email = email;
        this.currentActiveHours = currentActiveHours;
        this.overloaded = overloaded;
        this.fullyQualified = fullyQualified;
        this.deficientSkillsCount = deficientSkillsCount;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public int getCurrentActiveHours() {
        return currentActiveHours;
    }

    public void setCurrentActiveHours(int currentActiveHours) {
        this.currentActiveHours = currentActiveHours;
    }

    public boolean isOverloaded() {
        return overloaded;
    }

    public void setOverloaded(boolean overloaded) {
        this.overloaded = overloaded;
    }

    public boolean isFullyQualified() {
        return fullyQualified;
    }

    public void setFullyQualified(boolean fullyQualified) {
        this.fullyQualified = fullyQualified;
    }

    public int getDeficientSkillsCount() {
        return deficientSkillsCount;
    }

    public void setDeficientSkillsCount(int deficientSkillsCount) {
        this.deficientSkillsCount = deficientSkillsCount;
    }
}
