package com.taskmatch.task.dto;

public class SkillSupplyingEmployeeDto {

    private Long employeeId;
    private String email;
    private int proficiency;
    private boolean meetsRequirement;
    private int currentActiveHours;
    private int remainingCapacityHours;
    private boolean currentlyOverloaded;

    public SkillSupplyingEmployeeDto() {
    }

    public SkillSupplyingEmployeeDto(Long employeeId,
                                     String email,
                                     int proficiency,
                                     boolean meetsRequirement,
                                     int currentActiveHours,
                                     int remainingCapacityHours,
                                     boolean currentlyOverloaded) {
        this.employeeId = employeeId;
        this.email = email;
        this.proficiency = proficiency;
        this.meetsRequirement = meetsRequirement;
        this.currentActiveHours = currentActiveHours;
        this.remainingCapacityHours = remainingCapacityHours;
        this.currentlyOverloaded = currentlyOverloaded;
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

    public int getProficiency() {
        return proficiency;
    }

    public void setProficiency(int proficiency) {
        this.proficiency = proficiency;
    }

    public boolean isMeetsRequirement() {
        return meetsRequirement;
    }

    public void setMeetsRequirement(boolean meetsRequirement) {
        this.meetsRequirement = meetsRequirement;
    }

    public int getCurrentActiveHours() {
        return currentActiveHours;
    }

    public void setCurrentActiveHours(int currentActiveHours) {
        this.currentActiveHours = currentActiveHours;
    }

    public int getRemainingCapacityHours() {
        return remainingCapacityHours;
    }

    public void setRemainingCapacityHours(int remainingCapacityHours) {
        this.remainingCapacityHours = remainingCapacityHours;
    }

    public boolean isCurrentlyOverloaded() {
        return currentlyOverloaded;
    }

    public void setCurrentlyOverloaded(boolean currentlyOverloaded) {
        this.currentlyOverloaded = currentlyOverloaded;
    }
}
