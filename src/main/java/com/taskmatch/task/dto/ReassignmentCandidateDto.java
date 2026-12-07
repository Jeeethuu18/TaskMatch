package com.taskmatch.task.dto;

import java.util.ArrayList;
import java.util.List;

public class ReassignmentCandidateDto {

    private Long employeeId;
    private String email;
    private int totalRequiredSkills;
    private int matchedSkillsCount;
    private int deficientSkillsCount;
    private int missingSkillsCount;
    private double matchPercentage;
    private boolean fullyQualified;
    private List<TaskSkillMatchDetailResponse> skillBreakdowns = new ArrayList<>();
    private int currentActiveTasks;
    private int currentActiveHours;
    private int projectedActiveHours;
    private boolean projectedOverloaded;
    private int remainingCapacityHours;
    private AssignmentSuitabilityStatus suitabilityStatus;

    public ReassignmentCandidateDto() {
    }

    public ReassignmentCandidateDto(Long employeeId,
                                    String email,
                                    int totalRequiredSkills,
                                    int matchedSkillsCount,
                                    int deficientSkillsCount,
                                    int missingSkillsCount,
                                    double matchPercentage,
                                    boolean fullyQualified,
                                    List<TaskSkillMatchDetailResponse> skillBreakdowns,
                                    int currentActiveTasks,
                                    int currentActiveHours,
                                    int projectedActiveHours,
                                    boolean projectedOverloaded,
                                    int remainingCapacityHours,
                                    AssignmentSuitabilityStatus suitabilityStatus) {
        this.employeeId = employeeId;
        this.email = email;
        this.totalRequiredSkills = totalRequiredSkills;
        this.matchedSkillsCount = matchedSkillsCount;
        this.deficientSkillsCount = deficientSkillsCount;
        this.missingSkillsCount = missingSkillsCount;
        this.matchPercentage = matchPercentage;
        this.fullyQualified = fullyQualified;
        this.skillBreakdowns = skillBreakdowns != null ? skillBreakdowns : new ArrayList<>();
        this.currentActiveTasks = currentActiveTasks;
        this.currentActiveHours = currentActiveHours;
        this.projectedActiveHours = projectedActiveHours;
        this.projectedOverloaded = projectedOverloaded;
        this.remainingCapacityHours = remainingCapacityHours;
        this.suitabilityStatus = suitabilityStatus;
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

    public int getTotalRequiredSkills() {
        return totalRequiredSkills;
    }

    public void setTotalRequiredSkills(int totalRequiredSkills) {
        this.totalRequiredSkills = totalRequiredSkills;
    }

    public int getMatchedSkillsCount() {
        return matchedSkillsCount;
    }

    public void setMatchedSkillsCount(int matchedSkillsCount) {
        this.matchedSkillsCount = matchedSkillsCount;
    }

    public int getDeficientSkillsCount() {
        return deficientSkillsCount;
    }

    public void setDeficientSkillsCount(int deficientSkillsCount) {
        this.deficientSkillsCount = deficientSkillsCount;
    }

    public int getMissingSkillsCount() {
        return missingSkillsCount;
    }

    public void setMissingSkillsCount(int missingSkillsCount) {
        this.missingSkillsCount = missingSkillsCount;
    }

    public double getMatchPercentage() {
        return matchPercentage;
    }

    public void setMatchPercentage(double matchPercentage) {
        this.matchPercentage = matchPercentage;
    }

    public boolean isFullyQualified() {
        return fullyQualified;
    }

    public void setFullyQualified(boolean fullyQualified) {
        this.fullyQualified = fullyQualified;
    }

    public List<TaskSkillMatchDetailResponse> getSkillBreakdowns() {
        return skillBreakdowns;
    }

    public void setSkillBreakdowns(List<TaskSkillMatchDetailResponse> skillBreakdowns) {
        this.skillBreakdowns = skillBreakdowns;
    }

    public int getCurrentActiveTasks() {
        return currentActiveTasks;
    }

    public void setCurrentActiveTasks(int currentActiveTasks) {
        this.currentActiveTasks = currentActiveTasks;
    }

    public int getCurrentActiveHours() {
        return currentActiveHours;
    }

    public void setCurrentActiveHours(int currentActiveHours) {
        this.currentActiveHours = currentActiveHours;
    }

    public int getProjectedActiveHours() {
        return projectedActiveHours;
    }

    public void setProjectedActiveHours(int projectedActiveHours) {
        this.projectedActiveHours = projectedActiveHours;
    }

    public boolean isProjectedOverloaded() {
        return projectedOverloaded;
    }

    public void setProjectedOverloaded(boolean projectedOverloaded) {
        this.projectedOverloaded = projectedOverloaded;
    }

    public int getRemainingCapacityHours() {
        return remainingCapacityHours;
    }

    public void setRemainingCapacityHours(int remainingCapacityHours) {
        this.remainingCapacityHours = remainingCapacityHours;
    }

    public AssignmentSuitabilityStatus getSuitabilityStatus() {
        return suitabilityStatus;
    }

    public void setSuitabilityStatus(AssignmentSuitabilityStatus suitabilityStatus) {
        this.suitabilityStatus = suitabilityStatus;
    }
}
