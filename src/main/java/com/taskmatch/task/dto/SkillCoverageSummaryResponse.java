package com.taskmatch.task.dto;

public class SkillCoverageSummaryResponse {

    private int totalActiveTasks;
    private int totalActiveTasksWithSkills;
    private int totalUniqueSkillsDemanded;
    private int fullyCoveredSkillsCount;
    private int capacityConstrainedSkillsCount;
    private int skillDeficientSkillsCount;
    private int uncoveredSkillsCount;
    private int unstaffableTasksCount;
    private double unstaffableTasksPercentage;

    public SkillCoverageSummaryResponse() {
    }

    public SkillCoverageSummaryResponse(int totalActiveTasks,
                                        int totalActiveTasksWithSkills,
                                        int totalUniqueSkillsDemanded,
                                        int fullyCoveredSkillsCount,
                                        int capacityConstrainedSkillsCount,
                                        int skillDeficientSkillsCount,
                                        int uncoveredSkillsCount,
                                        int unstaffableTasksCount,
                                        double unstaffableTasksPercentage) {
        this.totalActiveTasks = totalActiveTasks;
        this.totalActiveTasksWithSkills = totalActiveTasksWithSkills;
        this.totalUniqueSkillsDemanded = totalUniqueSkillsDemanded;
        this.fullyCoveredSkillsCount = fullyCoveredSkillsCount;
        this.capacityConstrainedSkillsCount = capacityConstrainedSkillsCount;
        this.skillDeficientSkillsCount = skillDeficientSkillsCount;
        this.uncoveredSkillsCount = uncoveredSkillsCount;
        this.unstaffableTasksCount = unstaffableTasksCount;
        this.unstaffableTasksPercentage = unstaffableTasksPercentage;
    }

    public int getTotalActiveTasks() {
        return totalActiveTasks;
    }

    public void setTotalActiveTasks(int totalActiveTasks) {
        this.totalActiveTasks = totalActiveTasks;
    }

    public int getTotalActiveTasksWithSkills() {
        return totalActiveTasksWithSkills;
    }

    public void setTotalActiveTasksWithSkills(int totalActiveTasksWithSkills) {
        this.totalActiveTasksWithSkills = totalActiveTasksWithSkills;
    }

    public int getTotalUniqueSkillsDemanded() {
        return totalUniqueSkillsDemanded;
    }

    public void setTotalUniqueSkillsDemanded(int totalUniqueSkillsDemanded) {
        this.totalUniqueSkillsDemanded = totalUniqueSkillsDemanded;
    }

    public int getFullyCoveredSkillsCount() {
        return fullyCoveredSkillsCount;
    }

    public void setFullyCoveredSkillsCount(int fullyCoveredSkillsCount) {
        this.fullyCoveredSkillsCount = fullyCoveredSkillsCount;
    }

    public int getCapacityConstrainedSkillsCount() {
        return capacityConstrainedSkillsCount;
    }

    public void setCapacityConstrainedSkillsCount(int capacityConstrainedSkillsCount) {
        this.capacityConstrainedSkillsCount = capacityConstrainedSkillsCount;
    }

    public int getSkillDeficientSkillsCount() {
        return skillDeficientSkillsCount;
    }

    public void setSkillDeficientSkillsCount(int skillDeficientSkillsCount) {
        this.skillDeficientSkillsCount = skillDeficientSkillsCount;
    }

    public int getUncoveredSkillsCount() {
        return uncoveredSkillsCount;
    }

    public void setUncoveredSkillsCount(int uncoveredSkillsCount) {
        this.uncoveredSkillsCount = uncoveredSkillsCount;
    }

    public int getUnstaffableTasksCount() {
        return unstaffableTasksCount;
    }

    public void setUnstaffableTasksCount(int unstaffableTasksCount) {
        this.unstaffableTasksCount = unstaffableTasksCount;
    }

    public double getUnstaffableTasksPercentage() {
        return unstaffableTasksPercentage;
    }

    public void setUnstaffableTasksPercentage(double unstaffableTasksPercentage) {
        this.unstaffableTasksPercentage = unstaffableTasksPercentage;
    }
}
