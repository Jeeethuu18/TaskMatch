package com.taskmatch.task.dto;

import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskStatus;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class EmployeeTaskSuitabilityResponse {

    private Long taskId;
    private String taskTitle;
    private String taskDescription;
    private TaskStatus taskStatus;
    private TaskPriority taskPriority;
    private LocalDate taskDueDate;
    private int taskEstimatedHours;

    private Long employeeId;
    private String employeeEmail;

    private boolean alreadyAssigned;

    private int totalRequiredSkills;
    private int matchedSkillsCount;
    private int deficientSkillsCount;
    private int missingSkillsCount;
    private double matchPercentage;
    private boolean fullyQualified;
    private List<TaskSkillMatchDetailResponse> skillBreakdowns = new ArrayList<>();

    private int capacityThreshold;
    private int currentActiveTasks;
    private int currentActiveHours;
    private boolean currentlyOverloaded;
    private int projectedActiveHours;
    private boolean projectedOverloaded;
    private int remainingCapacityHours;

    private AssignmentSuitabilityStatus suitabilityStatus;

    public EmployeeTaskSuitabilityResponse() {
    }

    public EmployeeTaskSuitabilityResponse(Long taskId,
                                          String taskTitle,
                                          String taskDescription,
                                          TaskStatus taskStatus,
                                          TaskPriority taskPriority,
                                          LocalDate taskDueDate,
                                          int taskEstimatedHours,
                                          Long employeeId,
                                          String employeeEmail,
                                          boolean alreadyAssigned,
                                          int totalRequiredSkills,
                                          int matchedSkillsCount,
                                          int deficientSkillsCount,
                                          int missingSkillsCount,
                                          double matchPercentage,
                                          boolean fullyQualified,
                                          List<TaskSkillMatchDetailResponse> skillBreakdowns,
                                          int capacityThreshold,
                                          int currentActiveTasks,
                                          int currentActiveHours,
                                          boolean currentlyOverloaded,
                                          int projectedActiveHours,
                                          boolean projectedOverloaded,
                                          int remainingCapacityHours,
                                          AssignmentSuitabilityStatus suitabilityStatus) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.taskDescription = taskDescription;
        this.taskStatus = taskStatus;
        this.taskPriority = taskPriority;
        this.taskDueDate = taskDueDate;
        this.taskEstimatedHours = taskEstimatedHours;
        this.employeeId = employeeId;
        this.employeeEmail = employeeEmail;
        this.alreadyAssigned = alreadyAssigned;
        this.totalRequiredSkills = totalRequiredSkills;
        this.matchedSkillsCount = matchedSkillsCount;
        this.deficientSkillsCount = deficientSkillsCount;
        this.missingSkillsCount = missingSkillsCount;
        this.matchPercentage = matchPercentage;
        this.fullyQualified = fullyQualified;
        this.skillBreakdowns = skillBreakdowns != null ? skillBreakdowns : new ArrayList<>();
        this.capacityThreshold = capacityThreshold;
        this.currentActiveTasks = currentActiveTasks;
        this.currentActiveHours = currentActiveHours;
        this.currentlyOverloaded = currentlyOverloaded;
        this.projectedActiveHours = projectedActiveHours;
        this.projectedOverloaded = projectedOverloaded;
        this.remainingCapacityHours = remainingCapacityHours;
        this.suitabilityStatus = suitabilityStatus;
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

    public String getTaskDescription() {
        return taskDescription;
    }

    public void setTaskDescription(String taskDescription) {
        this.taskDescription = taskDescription;
    }

    public TaskStatus getTaskStatus() {
        return taskStatus;
    }

    public void setTaskStatus(TaskStatus taskStatus) {
        this.taskStatus = taskStatus;
    }

    public TaskPriority getTaskPriority() {
        return taskPriority;
    }

    public void setTaskPriority(TaskPriority taskPriority) {
        this.taskPriority = taskPriority;
    }

    public LocalDate getTaskDueDate() {
        return taskDueDate;
    }

    public void setTaskDueDate(LocalDate taskDueDate) {
        this.taskDueDate = taskDueDate;
    }

    public int getTaskEstimatedHours() {
        return taskEstimatedHours;
    }

    public void setTaskEstimatedHours(int taskEstimatedHours) {
        this.taskEstimatedHours = taskEstimatedHours;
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

    public boolean isAlreadyAssigned() {
        return alreadyAssigned;
    }

    public void setAlreadyAssigned(boolean alreadyAssigned) {
        this.alreadyAssigned = alreadyAssigned;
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

    public int getCapacityThreshold() {
        return capacityThreshold;
    }

    public void setCapacityThreshold(int capacityThreshold) {
        this.capacityThreshold = capacityThreshold;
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

    public boolean isCurrentlyOverloaded() {
        return currentlyOverloaded;
    }

    public void setCurrentlyOverloaded(boolean currentlyOverloaded) {
        this.currentlyOverloaded = currentlyOverloaded;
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
