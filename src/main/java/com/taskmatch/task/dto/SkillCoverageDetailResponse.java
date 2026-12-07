package com.taskmatch.task.dto;

import java.util.ArrayList;
import java.util.List;

public class SkillCoverageDetailResponse {

    private Long skillId;
    private String skillName;
    private int demandedTaskCount;
    private int demandedEstimatedHours;
    private int minProficiencyDemanded;
    private int maxProficiencyDemanded;
    private int totalSkilledEmployeesCount;
    private int qualifiedEmployeesCount;
    private int availableQualifiedEmployeesCount;
    private int totalAvailableCapacityHours;
    private SkillCoverageStatus coverageStatus;
    private List<SkillDemandingTaskDto> demandingTasks = new ArrayList<>();
    private List<SkillSupplyingEmployeeDto> supplyingEmployees = new ArrayList<>();

    public SkillCoverageDetailResponse() {
    }

    public SkillCoverageDetailResponse(Long skillId,
                                       String skillName,
                                       int demandedTaskCount,
                                       int demandedEstimatedHours,
                                       int minProficiencyDemanded,
                                       int maxProficiencyDemanded,
                                       int totalSkilledEmployeesCount,
                                       int qualifiedEmployeesCount,
                                       int availableQualifiedEmployeesCount,
                                       int totalAvailableCapacityHours,
                                       SkillCoverageStatus coverageStatus,
                                       List<SkillDemandingTaskDto> demandingTasks,
                                       List<SkillSupplyingEmployeeDto> supplyingEmployees) {
        this.skillId = skillId;
        this.skillName = skillName;
        this.demandedTaskCount = demandedTaskCount;
        this.demandedEstimatedHours = demandedEstimatedHours;
        this.minProficiencyDemanded = minProficiencyDemanded;
        this.maxProficiencyDemanded = maxProficiencyDemanded;
        this.totalSkilledEmployeesCount = totalSkilledEmployeesCount;
        this.qualifiedEmployeesCount = qualifiedEmployeesCount;
        this.availableQualifiedEmployeesCount = availableQualifiedEmployeesCount;
        this.totalAvailableCapacityHours = totalAvailableCapacityHours;
        this.coverageStatus = coverageStatus;
        this.demandingTasks = demandingTasks != null ? demandingTasks : new ArrayList<>();
        this.supplyingEmployees = supplyingEmployees != null ? supplyingEmployees : new ArrayList<>();
    }

    public Long getSkillId() {
        return skillId;
    }

    public void setSkillId(Long skillId) {
        this.skillId = skillId;
    }

    public String getSkillName() {
        return skillName;
    }

    public void setSkillName(String skillName) {
        this.skillName = skillName;
    }

    public int getDemandedTaskCount() {
        return demandedTaskCount;
    }

    public void setDemandedTaskCount(int demandedTaskCount) {
        this.demandedTaskCount = demandedTaskCount;
    }

    public int getDemandedEstimatedHours() {
        return demandedEstimatedHours;
    }

    public void setDemandedEstimatedHours(int demandedEstimatedHours) {
        this.demandedEstimatedHours = demandedEstimatedHours;
    }

    public int getMinProficiencyDemanded() {
        return minProficiencyDemanded;
    }

    public void setMinProficiencyDemanded(int minProficiencyDemanded) {
        this.minProficiencyDemanded = minProficiencyDemanded;
    }

    public int getMaxProficiencyDemanded() {
        return maxProficiencyDemanded;
    }

    public void setMaxProficiencyDemanded(int maxProficiencyDemanded) {
        this.maxProficiencyDemanded = maxProficiencyDemanded;
    }

    public int getTotalSkilledEmployeesCount() {
        return totalSkilledEmployeesCount;
    }

    public void setTotalSkilledEmployeesCount(int totalSkilledEmployeesCount) {
        this.totalSkilledEmployeesCount = totalSkilledEmployeesCount;
    }

    public int getQualifiedEmployeesCount() {
        return qualifiedEmployeesCount;
    }

    public void setQualifiedEmployeesCount(int qualifiedEmployeesCount) {
        this.qualifiedEmployeesCount = qualifiedEmployeesCount;
    }

    public int getAvailableQualifiedEmployeesCount() {
        return availableQualifiedEmployeesCount;
    }

    public void setAvailableQualifiedEmployeesCount(int availableQualifiedEmployeesCount) {
        this.availableQualifiedEmployeesCount = availableQualifiedEmployeesCount;
    }

    public int getTotalAvailableCapacityHours() {
        return totalAvailableCapacityHours;
    }

    public void setTotalAvailableCapacityHours(int totalAvailableCapacityHours) {
        this.totalAvailableCapacityHours = totalAvailableCapacityHours;
    }

    public SkillCoverageStatus getCoverageStatus() {
        return coverageStatus;
    }

    public void setCoverageStatus(SkillCoverageStatus coverageStatus) {
        this.coverageStatus = coverageStatus;
    }

    public List<SkillDemandingTaskDto> getDemandingTasks() {
        return demandingTasks;
    }

    public void setDemandingTasks(List<SkillDemandingTaskDto> demandingTasks) {
        this.demandingTasks = demandingTasks;
    }

    public List<SkillSupplyingEmployeeDto> getSupplyingEmployees() {
        return supplyingEmployees;
    }

    public void setSupplyingEmployees(List<SkillSupplyingEmployeeDto> supplyingEmployees) {
        this.supplyingEmployees = supplyingEmployees;
    }
}
