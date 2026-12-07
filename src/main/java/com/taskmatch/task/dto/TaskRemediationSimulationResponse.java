package com.taskmatch.task.dto;

import java.util.ArrayList;
import java.util.List;

public class TaskRemediationSimulationResponse {

    // TASK
    private Long taskId;
    private String taskTitle;
    private int taskEstimatedHours;

    // TASK RISK
    private DeliveryRiskLevel baselineRiskLevel;
    private List<TaskDeliveryRiskFactor> baselineRiskFactors = new ArrayList<>();
    private DeliveryRiskLevel simulatedRiskLevel;
    private List<TaskDeliveryRiskFactor> simulatedRiskFactors = new ArrayList<>();
    private boolean riskReduced;

    // TARGET EMPLOYEE
    private Long targetEmployeeId;
    private String targetEmployeeEmail;
    private int targetBaselineHours;
    private int targetSimulatedHours;
    private boolean targetSimulatedOverloaded;
    private boolean targetSimulatedNearCapacity;
    private boolean targetFullyQualified;

    // SOURCE EMPLOYEE
    private Long sourceEmployeeId;
    private String sourceEmployeeEmail;
    private Integer sourceBaselineHours;
    private Integer sourceSimulatedHours;
    private Boolean sourceOverloadRelieved;

    // PORTFOLIO
    private double baselinePortfolioHealthScore;
    private double simulatedPortfolioHealthScore;
    private double portfolioHealthScoreDelta;

    public TaskRemediationSimulationResponse() {
    }

    public TaskRemediationSimulationResponse(Long taskId,
                                             String taskTitle,
                                             int taskEstimatedHours,
                                             DeliveryRiskLevel baselineRiskLevel,
                                             List<TaskDeliveryRiskFactor> baselineRiskFactors,
                                             DeliveryRiskLevel simulatedRiskLevel,
                                             List<TaskDeliveryRiskFactor> simulatedRiskFactors,
                                             boolean riskReduced,
                                             Long targetEmployeeId,
                                             String targetEmployeeEmail,
                                             int targetBaselineHours,
                                             int targetSimulatedHours,
                                             boolean targetSimulatedOverloaded,
                                             boolean targetSimulatedNearCapacity,
                                             boolean targetFullyQualified,
                                             Long sourceEmployeeId,
                                             String sourceEmployeeEmail,
                                             Integer sourceBaselineHours,
                                             Integer sourceSimulatedHours,
                                             Boolean sourceOverloadRelieved,
                                             double baselinePortfolioHealthScore,
                                             double simulatedPortfolioHealthScore,
                                             double portfolioHealthScoreDelta) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.taskEstimatedHours = taskEstimatedHours;
        this.baselineRiskLevel = baselineRiskLevel;
        this.baselineRiskFactors = baselineRiskFactors != null ? baselineRiskFactors : new ArrayList<>();
        this.simulatedRiskLevel = simulatedRiskLevel;
        this.simulatedRiskFactors = simulatedRiskFactors != null ? simulatedRiskFactors : new ArrayList<>();
        this.riskReduced = riskReduced;
        this.targetEmployeeId = targetEmployeeId;
        this.targetEmployeeEmail = targetEmployeeEmail;
        this.targetBaselineHours = targetBaselineHours;
        this.targetSimulatedHours = targetSimulatedHours;
        this.targetSimulatedOverloaded = targetSimulatedOverloaded;
        this.targetSimulatedNearCapacity = targetSimulatedNearCapacity;
        this.targetFullyQualified = targetFullyQualified;
        this.sourceEmployeeId = sourceEmployeeId;
        this.sourceEmployeeEmail = sourceEmployeeEmail;
        this.sourceBaselineHours = sourceBaselineHours;
        this.sourceSimulatedHours = sourceSimulatedHours;
        this.sourceOverloadRelieved = sourceOverloadRelieved;
        this.baselinePortfolioHealthScore = baselinePortfolioHealthScore;
        this.simulatedPortfolioHealthScore = simulatedPortfolioHealthScore;
        this.portfolioHealthScoreDelta = portfolioHealthScoreDelta;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public String getTaskTitle() {
        return taskTitle;
    }

    public void setTaskTitle(String taskTitle) {
        this.taskTitle = taskTitle;
    }

    public int getTaskEstimatedHours() {
        return taskEstimatedHours;
    }

    public void setTaskEstimatedHours(int taskEstimatedHours) {
        this.taskEstimatedHours = taskEstimatedHours;
    }

    public DeliveryRiskLevel getBaselineRiskLevel() {
        return baselineRiskLevel;
    }

    public void setBaselineRiskLevel(DeliveryRiskLevel baselineRiskLevel) {
        this.baselineRiskLevel = baselineRiskLevel;
    }

    public List<TaskDeliveryRiskFactor> getBaselineRiskFactors() {
        return baselineRiskFactors;
    }

    public void setBaselineRiskFactors(List<TaskDeliveryRiskFactor> baselineRiskFactors) {
        this.baselineRiskFactors = baselineRiskFactors != null ? baselineRiskFactors : new ArrayList<>();
    }

    public DeliveryRiskLevel getSimulatedRiskLevel() {
        return simulatedRiskLevel;
    }

    public void setSimulatedRiskLevel(DeliveryRiskLevel simulatedRiskLevel) {
        this.simulatedRiskLevel = simulatedRiskLevel;
    }

    public List<TaskDeliveryRiskFactor> getSimulatedRiskFactors() {
        return simulatedRiskFactors;
    }

    public void setSimulatedRiskFactors(List<TaskDeliveryRiskFactor> simulatedRiskFactors) {
        this.simulatedRiskFactors = simulatedRiskFactors != null ? simulatedRiskFactors : new ArrayList<>();
    }

    public boolean isRiskReduced() {
        return riskReduced;
    }

    public void setRiskReduced(boolean riskReduced) {
        this.riskReduced = riskReduced;
    }

    public Long getTargetEmployeeId() {
        return targetEmployeeId;
    }

    public void setTargetEmployeeId(Long targetEmployeeId) {
        this.targetEmployeeId = targetEmployeeId;
    }

    public String getTargetEmployeeEmail() {
        return targetEmployeeEmail;
    }

    public void setTargetEmployeeEmail(String targetEmployeeEmail) {
        this.targetEmployeeEmail = targetEmployeeEmail;
    }

    public int getTargetBaselineHours() {
        return targetBaselineHours;
    }

    public void setTargetBaselineHours(int targetBaselineHours) {
        this.targetBaselineHours = targetBaselineHours;
    }

    public int getTargetSimulatedHours() {
        return targetSimulatedHours;
    }

    public void setTargetSimulatedHours(int targetSimulatedHours) {
        this.targetSimulatedHours = targetSimulatedHours;
    }

    public boolean isTargetSimulatedOverloaded() {
        return targetSimulatedOverloaded;
    }

    public void setTargetSimulatedOverloaded(boolean targetSimulatedOverloaded) {
        this.targetSimulatedOverloaded = targetSimulatedOverloaded;
    }

    public boolean isTargetSimulatedNearCapacity() {
        return targetSimulatedNearCapacity;
    }

    public void setTargetSimulatedNearCapacity(boolean targetSimulatedNearCapacity) {
        this.targetSimulatedNearCapacity = targetSimulatedNearCapacity;
    }

    public boolean isTargetFullyQualified() {
        return targetFullyQualified;
    }

    public void setTargetFullyQualified(boolean targetFullyQualified) {
        this.targetFullyQualified = targetFullyQualified;
    }

    public Long getSourceEmployeeId() {
        return sourceEmployeeId;
    }

    public void setSourceEmployeeId(Long sourceEmployeeId) {
        this.sourceEmployeeId = sourceEmployeeId;
    }

    public String getSourceEmployeeEmail() {
        return sourceEmployeeEmail;
    }

    public void setSourceEmployeeEmail(String sourceEmployeeEmail) {
        this.sourceEmployeeEmail = sourceEmployeeEmail;
    }

    public Integer getSourceBaselineHours() {
        return sourceBaselineHours;
    }

    public void setSourceBaselineHours(Integer sourceBaselineHours) {
        this.sourceBaselineHours = sourceBaselineHours;
    }

    public Integer getSourceSimulatedHours() {
        return sourceSimulatedHours;
    }

    public void setSourceSimulatedHours(Integer sourceSimulatedHours) {
        this.sourceSimulatedHours = sourceSimulatedHours;
    }

    public Boolean getSourceOverloadRelieved() {
        return sourceOverloadRelieved;
    }

    public void setSourceOverloadRelieved(Boolean sourceOverloadRelieved) {
        this.sourceOverloadRelieved = sourceOverloadRelieved;
    }

    public double getBaselinePortfolioHealthScore() {
        return baselinePortfolioHealthScore;
    }

    public void setBaselinePortfolioHealthScore(double baselinePortfolioHealthScore) {
        this.baselinePortfolioHealthScore = baselinePortfolioHealthScore;
    }

    public double getSimulatedPortfolioHealthScore() {
        return simulatedPortfolioHealthScore;
    }

    public void setSimulatedPortfolioHealthScore(double simulatedPortfolioHealthScore) {
        this.simulatedPortfolioHealthScore = simulatedPortfolioHealthScore;
    }

    public double getPortfolioHealthScoreDelta() {
        return portfolioHealthScoreDelta;
    }

    public void setPortfolioHealthScoreDelta(double portfolioHealthScoreDelta) {
        this.portfolioHealthScoreDelta = portfolioHealthScoreDelta;
    }
}
