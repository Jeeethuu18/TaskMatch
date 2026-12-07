package com.taskmatch.task.dto;

public class RiskRemediationOptionDto {

    private int optionRank;
    private RiskRemediationStrategy strategy;
    private String description;
    private Long recommendedEmployeeId;
    private String recommendedEmployeeEmail;
    private int employeeCurrentHours;
    private int employeeProjectedHours;
    private boolean employeeProjectedOverloaded;
    private boolean employeeFullyQualified;
    private Integer skillsDeficientCount;
    private DeliveryRiskLevel projectedTaskRisk;
    private Double projectedPortfolioHealthDelta;

    public RiskRemediationOptionDto() {
    }

    public RiskRemediationOptionDto(int optionRank,
                                    RiskRemediationStrategy strategy,
                                    String description,
                                    Long recommendedEmployeeId,
                                    String recommendedEmployeeEmail,
                                    int employeeCurrentHours,
                                    int employeeProjectedHours,
                                    boolean employeeProjectedOverloaded,
                                    boolean employeeFullyQualified,
                                    Integer skillsDeficientCount,
                                    DeliveryRiskLevel projectedTaskRisk,
                                    Double projectedPortfolioHealthDelta) {
        this.optionRank = optionRank;
        this.strategy = strategy;
        this.description = description;
        this.recommendedEmployeeId = recommendedEmployeeId;
        this.recommendedEmployeeEmail = recommendedEmployeeEmail;
        this.employeeCurrentHours = employeeCurrentHours;
        this.employeeProjectedHours = employeeProjectedHours;
        this.employeeProjectedOverloaded = employeeProjectedOverloaded;
        this.employeeFullyQualified = employeeFullyQualified;
        this.skillsDeficientCount = skillsDeficientCount;
        this.projectedTaskRisk = projectedTaskRisk;
        this.projectedPortfolioHealthDelta = projectedPortfolioHealthDelta;
    }

    public int getOptionRank() {
        return optionRank;
    }

    public void setOptionRank(int optionRank) {
        this.optionRank = optionRank;
    }

    public RiskRemediationStrategy getStrategy() {
        return strategy;
    }

    public void setStrategy(RiskRemediationStrategy strategy) {
        this.strategy = strategy;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Long getRecommendedEmployeeId() {
        return recommendedEmployeeId;
    }

    public void setRecommendedEmployeeId(Long recommendedEmployeeId) {
        this.recommendedEmployeeId = recommendedEmployeeId;
    }

    public String getRecommendedEmployeeEmail() {
        return recommendedEmployeeEmail;
    }

    public void setRecommendedEmployeeEmail(String recommendedEmployeeEmail) {
        this.recommendedEmployeeEmail = recommendedEmployeeEmail;
    }

    public int getEmployeeCurrentHours() {
        return employeeCurrentHours;
    }

    public void setEmployeeCurrentHours(int employeeCurrentHours) {
        this.employeeCurrentHours = employeeCurrentHours;
    }

    public int getEmployeeProjectedHours() {
        return employeeProjectedHours;
    }

    public void setEmployeeProjectedHours(int employeeProjectedHours) {
        this.employeeProjectedHours = employeeProjectedHours;
    }

    public boolean isEmployeeProjectedOverloaded() {
        return employeeProjectedOverloaded;
    }

    public void setEmployeeProjectedOverloaded(boolean employeeProjectedOverloaded) {
        this.employeeProjectedOverloaded = employeeProjectedOverloaded;
    }

    public boolean isEmployeeFullyQualified() {
        return employeeFullyQualified;
    }

    public void setEmployeeFullyQualified(boolean employeeFullyQualified) {
        this.employeeFullyQualified = employeeFullyQualified;
    }

    public Integer getSkillsDeficientCount() {
        return skillsDeficientCount;
    }

    public void setSkillsDeficientCount(Integer skillsDeficientCount) {
        this.skillsDeficientCount = skillsDeficientCount;
    }

    public DeliveryRiskLevel getProjectedTaskRisk() {
        return projectedTaskRisk;
    }

    public void setProjectedTaskRisk(DeliveryRiskLevel projectedTaskRisk) {
        this.projectedTaskRisk = projectedTaskRisk;
    }

    public Double getProjectedPortfolioHealthDelta() {
        return projectedPortfolioHealthDelta;
    }

    public void setProjectedPortfolioHealthDelta(Double projectedPortfolioHealthDelta) {
        this.projectedPortfolioHealthDelta = projectedPortfolioHealthDelta;
    }
}
