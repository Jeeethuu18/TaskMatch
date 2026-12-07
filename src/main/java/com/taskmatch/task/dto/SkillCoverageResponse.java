package com.taskmatch.task.dto;

public class SkillCoverageResponse {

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

    public SkillCoverageResponse() {
    }

    public SkillCoverageResponse(Long skillId,
                                 String skillName,
                                 int demandedTaskCount,
                                 int demandedEstimatedHours,
                                 int minProficiencyDemanded,
                                 int maxProficiencyDemanded,
                                 int totalSkilledEmployeesCount,
                                 int qualifiedEmployeesCount,
                                 int availableQualifiedEmployeesCount,
                                 int totalAvailableCapacityHours,
                                 SkillCoverageStatus coverageStatus) {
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
}
