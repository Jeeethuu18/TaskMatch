package com.taskmatch.task.dto;

import java.util.ArrayList;
import java.util.List;

public class WorkforceCapacityForecastSummaryResponse {

    private int totalEmployees;
    private int totalActiveTasks;
    private int totalActiveHours;
    private int criticalCrunchCount;
    private int elevatedBurnoutCount;
    private int balancedCount;
    private int underutilizedCount;
    private List<TeamHorizonBandwidthDto> horizonBandwidths = new ArrayList<>();

    public WorkforceCapacityForecastSummaryResponse() {
    }

    public WorkforceCapacityForecastSummaryResponse(int totalEmployees,
                                                    int totalActiveTasks,
                                                    int totalActiveHours,
                                                    int criticalCrunchCount,
                                                    int elevatedBurnoutCount,
                                                    int balancedCount,
                                                    int underutilizedCount,
                                                    List<TeamHorizonBandwidthDto> horizonBandwidths) {
        this.totalEmployees = totalEmployees;
        this.totalActiveTasks = totalActiveTasks;
        this.totalActiveHours = totalActiveHours;
        this.criticalCrunchCount = criticalCrunchCount;
        this.elevatedBurnoutCount = elevatedBurnoutCount;
        this.balancedCount = balancedCount;
        this.underutilizedCount = underutilizedCount;
        this.horizonBandwidths = horizonBandwidths != null ? horizonBandwidths : new ArrayList<>();
    }

    public int getTotalEmployees() {
        return totalEmployees;
    }

    public void setTotalEmployees(int totalEmployees) {
        this.totalEmployees = totalEmployees;
    }

    public int getTotalActiveTasks() {
        return totalActiveTasks;
    }

    public void setTotalActiveTasks(int totalActiveTasks) {
        this.totalActiveTasks = totalActiveTasks;
    }

    public int getTotalActiveHours() {
        return totalActiveHours;
    }

    public void setTotalActiveHours(int totalActiveHours) {
        this.totalActiveHours = totalActiveHours;
    }

    public int getCriticalCrunchCount() {
        return criticalCrunchCount;
    }

    public void setCriticalCrunchCount(int criticalCrunchCount) {
        this.criticalCrunchCount = criticalCrunchCount;
    }

    public int getElevatedBurnoutCount() {
        return elevatedBurnoutCount;
    }

    public void setElevatedBurnoutCount(int elevatedBurnoutCount) {
        this.elevatedBurnoutCount = elevatedBurnoutCount;
    }

    public int getBalancedCount() {
        return balancedCount;
    }

    public void setBalancedCount(int balancedCount) {
        this.balancedCount = balancedCount;
    }

    public int getUnderutilizedCount() {
        return underutilizedCount;
    }

    public void setUnderutilizedCount(int underutilizedCount) {
        this.underutilizedCount = underutilizedCount;
    }

    public List<TeamHorizonBandwidthDto> getHorizonBandwidths() {
        return horizonBandwidths;
    }

    public void setHorizonBandwidths(List<TeamHorizonBandwidthDto> horizonBandwidths) {
        this.horizonBandwidths = horizonBandwidths != null ? horizonBandwidths : new ArrayList<>();
    }
}
