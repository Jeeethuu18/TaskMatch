package com.taskmatch.project.dto;

import com.taskmatch.project.ProjectStatus;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class ProjectOperationalViewResponse {

    private Long projectId;
    private String projectName;
    private String description;
    private ProjectStatus status;
    private Long managerId;
    private String managerEmail;
    private LocalDate startDate;
    private LocalDate targetEndDate;
    private List<ProjectOperationalMemberView> members = new ArrayList<>();
    private List<ProjectOperationalTaskView> tasks = new ArrayList<>();

    public ProjectOperationalViewResponse() {
    }

    public ProjectOperationalViewResponse(Long projectId, String projectName, String description,
                                          ProjectStatus status, Long managerId, String managerEmail,
                                          LocalDate startDate, LocalDate targetEndDate,
                                          List<ProjectOperationalMemberView> members,
                                          List<ProjectOperationalTaskView> tasks) {
        this.projectId = projectId;
        this.projectName = projectName;
        this.description = description;
        this.status = status;
        this.managerId = managerId;
        this.managerEmail = managerEmail;
        this.startDate = startDate;
        this.targetEndDate = targetEndDate;
        this.members = members != null ? members : new ArrayList<>();
        this.tasks = tasks != null ? tasks : new ArrayList<>();
    }

    public Long getProjectId() {
        return projectId;
    }

    public Long getId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getProjectName() {
        return projectName;
    }

    public String getName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public ProjectStatus getStatus() {
        return status;
    }

    public void setStatus(ProjectStatus status) {
        this.status = status;
    }

    public Long getManagerId() {
        return managerId;
    }

    public void setManagerId(Long managerId) {
        this.managerId = managerId;
    }

    public String getManagerEmail() {
        return managerEmail;
    }

    public void setManagerEmail(String managerEmail) {
        this.managerEmail = managerEmail;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getTargetEndDate() {
        return targetEndDate;
    }

    public void setTargetEndDate(LocalDate targetEndDate) {
        this.targetEndDate = targetEndDate;
    }

    public List<ProjectOperationalMemberView> getMembers() {
        return members;
    }

    public void setMembers(List<ProjectOperationalMemberView> members) {
        this.members = members != null ? members : new ArrayList<>();
    }

    public List<ProjectOperationalTaskView> getTasks() {
        return tasks;
    }

    public void setTasks(List<ProjectOperationalTaskView> tasks) {
        this.tasks = tasks != null ? tasks : new ArrayList<>();
    }
}
