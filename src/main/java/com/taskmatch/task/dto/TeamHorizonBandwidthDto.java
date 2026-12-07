package com.taskmatch.task.dto;

public class TeamHorizonBandwidthDto {

    private CapacityHorizonPeriod period;
    private int totalDemandedHours;
    private int totalDemandedTaskCount;
    private int totalWorkforceCapacity;
    private int netBandwidthHours;
    private int overloadedEmployeesCount;
    private double utilizationPercentage;

    public TeamHorizonBandwidthDto() {
    }

    public TeamHorizonBandwidthDto(CapacityHorizonPeriod period,
                                  int totalDemandedHours,
                                  int totalDemandedTaskCount,
                                  int totalWorkforceCapacity,
                                  int netBandwidthHours,
                                  int overloadedEmployeesCount,
                                  double utilizationPercentage) {
        this.period = period;
        this.totalDemandedHours = totalDemandedHours;
        this.totalDemandedTaskCount = totalDemandedTaskCount;
        this.totalWorkforceCapacity = totalWorkforceCapacity;
        this.netBandwidthHours = netBandwidthHours;
        this.overloadedEmployeesCount = overloadedEmployeesCount;
        this.utilizationPercentage = utilizationPercentage;
    }

    public CapacityHorizonPeriod getPeriod() {
        return period;
    }

    public void setPeriod(CapacityHorizonPeriod period) {
        this.period = period;
    }

    public int getTotalDemandedHours() {
        return totalDemandedHours;
    }

    public void setTotalDemandedHours(int totalDemandedHours) {
        this.totalDemandedHours = totalDemandedHours;
    }

    public int getTotalDemandedTaskCount() {
        return totalDemandedTaskCount;
    }

    public void setTotalDemandedTaskCount(int totalDemandedTaskCount) {
        this.totalDemandedTaskCount = totalDemandedTaskCount;
    }

    public int getTotalWorkforceCapacity() {
        return totalWorkforceCapacity;
    }

    public void setTotalWorkforceCapacity(int totalWorkforceCapacity) {
        this.totalWorkforceCapacity = totalWorkforceCapacity;
    }

    public int getNetBandwidthHours() {
        return netBandwidthHours;
    }

    public void setNetBandwidthHours(int netBandwidthHours) {
        this.netBandwidthHours = netBandwidthHours;
    }

    public int getOverloadedEmployeesCount() {
        return overloadedEmployeesCount;
    }

    public void setOverloadedEmployeesCount(int overloadedEmployeesCount) {
        this.overloadedEmployeesCount = overloadedEmployeesCount;
    }

    public double getUtilizationPercentage() {
        return utilizationPercentage;
    }

    public void setUtilizationPercentage(double utilizationPercentage) {
        this.utilizationPercentage = utilizationPercentage;
    }
}
