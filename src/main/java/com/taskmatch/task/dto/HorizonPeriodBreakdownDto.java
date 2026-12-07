package com.taskmatch.task.dto;

import java.util.ArrayList;
import java.util.List;

public class HorizonPeriodBreakdownDto {

    private CapacityHorizonPeriod period;
    private int assignedHours;
    private int assignedTaskCount;
    private int capacityLimitHours;
    private int remainingCapacityHours;
    private boolean overloaded;
    private List<Long> taskIds = new ArrayList<>();

    public HorizonPeriodBreakdownDto() {
    }

    public HorizonPeriodBreakdownDto(CapacityHorizonPeriod period,
                                     int assignedHours,
                                     int assignedTaskCount,
                                     int capacityLimitHours,
                                     int remainingCapacityHours,
                                     boolean overloaded,
                                     List<Long> taskIds) {
        this.period = period;
        this.assignedHours = assignedHours;
        this.assignedTaskCount = assignedTaskCount;
        this.capacityLimitHours = capacityLimitHours;
        this.remainingCapacityHours = remainingCapacityHours;
        this.overloaded = overloaded;
        this.taskIds = taskIds != null ? taskIds : new ArrayList<>();
    }

    public CapacityHorizonPeriod getPeriod() {
        return period;
    }

    public void setPeriod(CapacityHorizonPeriod period) {
        this.period = period;
    }

    public int getAssignedHours() {
        return assignedHours;
    }

    public void setAssignedHours(int assignedHours) {
        this.assignedHours = assignedHours;
    }

    public int getAssignedTaskCount() {
        return assignedTaskCount;
    }

    public void setAssignedTaskCount(int assignedTaskCount) {
        this.assignedTaskCount = assignedTaskCount;
    }

    public int getCapacityLimitHours() {
        return capacityLimitHours;
    }

    public void setCapacityLimitHours(int capacityLimitHours) {
        this.capacityLimitHours = capacityLimitHours;
    }

    public int getRemainingCapacityHours() {
        return remainingCapacityHours;
    }

    public void setRemainingCapacityHours(int remainingCapacityHours) {
        this.remainingCapacityHours = remainingCapacityHours;
    }

    public boolean isOverloaded() {
        return overloaded;
    }

    public void setOverloaded(boolean overloaded) {
        this.overloaded = overloaded;
    }

    public List<Long> getTaskIds() {
        return taskIds;
    }

    public void setTaskIds(List<Long> taskIds) {
        this.taskIds = taskIds != null ? taskIds : new ArrayList<>();
    }
}
