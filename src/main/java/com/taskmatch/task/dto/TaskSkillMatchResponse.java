package com.taskmatch.task.dto;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class TaskSkillMatchResponse {

    private Long taskId;
    private String taskTitle;
    private Long employeeId;
    private String employeeEmail;
    private int totalRequiredSkills;
    private int matchedSkillsCount;
    private int deficientSkillsCount;
    private int missingSkillsCount;
    private double matchPercentage;
    private boolean fullyQualified;
    private List<TaskSkillMatchDetailResponse> skillBreakdowns = new ArrayList<>();

    public TaskSkillMatchResponse() {
    }

    public TaskSkillMatchResponse(Long taskId,
                                  String taskTitle,
                                  Long employeeId,
                                  String employeeEmail,
                                  int totalRequiredSkills,
                                  int matchedSkillsCount,
                                  int deficientSkillsCount,
                                  int missingSkillsCount,
                                  double matchPercentage,
                                  boolean fullyQualified,
                                  List<TaskSkillMatchDetailResponse> skillBreakdowns) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.employeeId = employeeId;
        this.employeeEmail = employeeEmail;
        this.totalRequiredSkills = totalRequiredSkills;
        this.matchedSkillsCount = matchedSkillsCount;
        this.deficientSkillsCount = deficientSkillsCount;
        this.missingSkillsCount = missingSkillsCount;
        this.matchPercentage = matchPercentage;
        this.fullyQualified = fullyQualified;
        this.skillBreakdowns = skillBreakdowns != null ? skillBreakdowns : new ArrayList<>();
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
        this.skillBreakdowns = skillBreakdowns != null ? skillBreakdowns : new ArrayList<>();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TaskSkillMatchResponse that = (TaskSkillMatchResponse) o;
        return totalRequiredSkills == that.totalRequiredSkills &&
                matchedSkillsCount == that.matchedSkillsCount &&
                deficientSkillsCount == that.deficientSkillsCount &&
                missingSkillsCount == that.missingSkillsCount &&
                Double.compare(that.matchPercentage, matchPercentage) == 0 &&
                fullyQualified == that.fullyQualified &&
                Objects.equals(taskId, that.taskId) &&
                Objects.equals(taskTitle, that.taskTitle) &&
                Objects.equals(employeeId, that.employeeId) &&
                Objects.equals(employeeEmail, that.employeeEmail) &&
                Objects.equals(skillBreakdowns, that.skillBreakdowns);
    }

    @Override
    public int hashCode() {
        return Objects.hash(taskId, taskTitle, employeeId, employeeEmail, totalRequiredSkills,
                matchedSkillsCount, deficientSkillsCount, missingSkillsCount, matchPercentage, fullyQualified, skillBreakdowns);
    }

    @Override
    public String toString() {
        return "TaskSkillMatchResponse{" +
                "taskId=" + taskId +
                ", taskTitle='" + taskTitle + '\'' +
                ", employeeId=" + employeeId +
                ", employeeEmail='" + employeeEmail + '\'' +
                ", totalRequiredSkills=" + totalRequiredSkills +
                ", matchedSkillsCount=" + matchedSkillsCount +
                ", deficientSkillsCount=" + deficientSkillsCount +
                ", missingSkillsCount=" + missingSkillsCount +
                ", matchPercentage=" + matchPercentage +
                ", fullyQualified=" + fullyQualified +
                ", skillBreakdowns=" + skillBreakdowns +
                '}';
    }
}
