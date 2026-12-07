package com.taskmatch.task.dto;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class EmployeeCapacityHorizonResponse {

    private Long employeeId;
    private String employeeEmail;
    private int totalActiveHours;
    private int totalActiveTasks;
    private double dailyVelocity;
    private BurnoutRiskLevel burnoutRisk;
    private boolean hasOverdueTasks;
    private LocalDate projectedReleaseDate;
    private long daysUntilRelease;
    private boolean immediatelyAvailable;
    private List<HorizonPeriodBreakdownDto> horizons = new ArrayList<>();

    public EmployeeCapacityHorizonResponse() {
    }

    public EmployeeCapacityHorizonResponse(Long employeeId,
                                           String employeeEmail,
                                           int totalActiveHours,
                                           int totalActiveTasks,
                                           double dailyVelocity,
                                           BurnoutRiskLevel burnoutRisk,
                                           boolean hasOverdueTasks,
                                           LocalDate projectedReleaseDate,
                                           long daysUntilRelease,
                                           boolean immediatelyAvailable,
                                           List<HorizonPeriodBreakdownDto> horizons) {
        this.employeeId = employeeId;
        this.employeeEmail = employeeEmail;
        this.totalActiveHours = totalActiveHours;
        this.totalActiveTasks = totalActiveTasks;
        this.dailyVelocity = dailyVelocity;
        this.burnoutRisk = burnoutRisk;
        this.hasOverdueTasks = hasOverdueTasks;
        this.projectedReleaseDate = projectedReleaseDate;
        this.daysUntilRelease = daysUntilRelease;
        this.immediatelyAvailable = immediatelyAvailable;
        this.horizons = horizons != null ? horizons : new ArrayList<>();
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

    public int getTotalActiveHours() {
        return totalActiveHours;
    }

    public void setTotalActiveHours(int totalActiveHours) {
        this.totalActiveHours = totalActiveHours;
    }

    public int getTotalActiveTasks() {
        return totalActiveTasks;
    }

    public void setTotalActiveTasks(int totalActiveTasks) {
        this.totalActiveTasks = totalActiveTasks;
    }

    public double getDailyVelocity() {
        return dailyVelocity;
    }

    public void setDailyVelocity(double dailyVelocity) {
        this.dailyVelocity = dailyVelocity;
    }

    public BurnoutRiskLevel getBurnoutRisk() {
        return burnoutRisk;
    }

    public void setBurnoutRisk(BurnoutRiskLevel burnoutRisk) {
        this.burnoutRisk = burnoutRisk;
    }

    public boolean isHasOverdueTasks() {
        return hasOverdueTasks;
    }

    public void setHasOverdueTasks(boolean hasOverdueTasks) {
        this.hasOverdueTasks = hasOverdueTasks;
    }

    public LocalDate getProjectedReleaseDate() {
        return projectedReleaseDate;
    }

    public void setProjectedReleaseDate(LocalDate projectedReleaseDate) {
        this.projectedReleaseDate = projectedReleaseDate;
    }

    public long getDaysUntilRelease() {
        return daysUntilRelease;
    }

    public void setDaysUntilRelease(long daysUntilRelease) {
        this.daysUntilRelease = daysUntilRelease;
    }

    public boolean isImmediatelyAvailable() {
        return immediatelyAvailable;
    }

    public void setImmediatelyAvailable(boolean immediatelyAvailable) {
        this.immediatelyAvailable = immediatelyAvailable;
    }

    public List<HorizonPeriodBreakdownDto> getHorizons() {
        return horizons;
    }

    public void setHorizons(List<HorizonPeriodBreakdownDto> horizons) {
        this.horizons = horizons != null ? horizons : new ArrayList<>();
    }
}
