package com.taskmatch.task.dto;

public class CurrentAssigneeReliefDto {

    private Long employeeId;
    private String email;
    private int currentActiveHours;
    private int hoursAfterRelief;
    private boolean currentlyOverloaded;
    private boolean reliefRelievesOverload;

    public CurrentAssigneeReliefDto() {
    }

    public CurrentAssigneeReliefDto(Long employeeId,
                                    String email,
                                    int currentActiveHours,
                                    int hoursAfterRelief,
                                    boolean currentlyOverloaded,
                                    boolean reliefRelievesOverload) {
        this.employeeId = employeeId;
        this.email = email;
        this.currentActiveHours = currentActiveHours;
        this.hoursAfterRelief = hoursAfterRelief;
        this.currentlyOverloaded = currentlyOverloaded;
        this.reliefRelievesOverload = reliefRelievesOverload;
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

    public int getHoursAfterRelief() {
        return hoursAfterRelief;
    }

    public void setHoursAfterRelief(int hoursAfterRelief) {
        this.hoursAfterRelief = hoursAfterRelief;
    }

    public boolean isCurrentlyOverloaded() {
        return currentlyOverloaded;
    }

    public void setCurrentlyOverloaded(boolean currentlyOverloaded) {
        this.currentlyOverloaded = currentlyOverloaded;
    }

    public boolean isReliefRelievesOverload() {
        return reliefRelievesOverload;
    }

    public void setReliefRelievesOverload(boolean reliefRelievesOverload) {
        this.reliefRelievesOverload = reliefRelievesOverload;
    }
}
