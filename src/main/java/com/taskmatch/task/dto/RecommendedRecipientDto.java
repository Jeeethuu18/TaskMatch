package com.taskmatch.task.dto;

public class RecommendedRecipientDto {

    private Long employeeId;
    private String email;
    private double matchPercentage;
    private AssignmentSuitabilityStatus suitabilityStatus;
    private int recipientCurrentHours;
    private int recipientProjectedHours;

    public RecommendedRecipientDto() {
    }

    public RecommendedRecipientDto(Long employeeId,
                                   String email,
                                   double matchPercentage,
                                   AssignmentSuitabilityStatus suitabilityStatus,
                                   int recipientCurrentHours,
                                   int recipientProjectedHours) {
        this.employeeId = employeeId;
        this.email = email;
        this.matchPercentage = matchPercentage;
        this.suitabilityStatus = suitabilityStatus;
        this.recipientCurrentHours = recipientCurrentHours;
        this.recipientProjectedHours = recipientProjectedHours;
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

    public double getMatchPercentage() {
        return matchPercentage;
    }

    public void setMatchPercentage(double matchPercentage) {
        this.matchPercentage = matchPercentage;
    }

    public AssignmentSuitabilityStatus getSuitabilityStatus() {
        return suitabilityStatus;
    }

    public void setSuitabilityStatus(AssignmentSuitabilityStatus suitabilityStatus) {
        this.suitabilityStatus = suitabilityStatus;
    }

    public int getRecipientCurrentHours() {
        return recipientCurrentHours;
    }

    public void setRecipientCurrentHours(int recipientCurrentHours) {
        this.recipientCurrentHours = recipientCurrentHours;
    }

    public int getRecipientProjectedHours() {
        return recipientProjectedHours;
    }

    public void setRecipientProjectedHours(int recipientProjectedHours) {
        this.recipientProjectedHours = recipientProjectedHours;
    }
}
