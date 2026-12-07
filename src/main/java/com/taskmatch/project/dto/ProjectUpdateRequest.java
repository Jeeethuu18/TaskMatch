package com.taskmatch.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class ProjectUpdateRequest {

    @NotBlank(message = "Project name is required")
    @Size(max = 150, message = "Project name must not exceed 150 characters")
    private String name;

    private String description;

    @NotNull(message = "Manager ID is required")
    private Long managerId;

    private LocalDate startDate;

    private LocalDate targetEndDate;

    public ProjectUpdateRequest() {
    }

    public ProjectUpdateRequest(String name, String description, Long managerId, LocalDate startDate, LocalDate targetEndDate) {
        this.name = name;
        this.description = description;
        this.managerId = managerId;
        this.startDate = startDate;
        this.targetEndDate = targetEndDate;
    }

    public ProjectUpdateRequest(String name, String description, Long managerId) {
        this(name, description, managerId, null, null);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Long getManagerId() {
        return managerId;
    }

    public void setManagerId(Long managerId) {
        this.managerId = managerId;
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
}
