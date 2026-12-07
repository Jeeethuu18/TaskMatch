package com.taskmatch.user.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public class ProfessionalProfileUpdateRequest {

    @Min(value = 0, message = "Years of experience must be non-negative")
    private Integer yearsOfExperience;

    @Size(max = 100, message = "Current job title must not exceed 100 characters")
    private String currentJobTitle;

    @Size(max = 200, message = "Education must not exceed 200 characters")
    private String education;

    public ProfessionalProfileUpdateRequest() {
    }

    public ProfessionalProfileUpdateRequest(Integer yearsOfExperience, String currentJobTitle, String education) {
        this.yearsOfExperience = yearsOfExperience;
        this.currentJobTitle = currentJobTitle;
        this.education = education;
    }

    public Integer getYearsOfExperience() {
        return yearsOfExperience;
    }

    public void setYearsOfExperience(Integer yearsOfExperience) {
        this.yearsOfExperience = yearsOfExperience;
    }

    public String getCurrentJobTitle() {
        return currentJobTitle;
    }

    public void setCurrentJobTitle(String currentJobTitle) {
        this.currentJobTitle = currentJobTitle;
    }

    public String getEducation() {
        return education;
    }

    public void setEducation(String education) {
        this.education = education;
    }
}
