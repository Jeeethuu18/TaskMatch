package com.taskmatch.recommendation;

import com.taskmatch.job.EmploymentType;
import com.taskmatch.job.JobStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Represents an individual scored and ranked Job recommended to an authenticated candidate.
 * Contains only job vacancy data and qualification matching metadata appropriate for candidate display.
 */
public class CandidateJobRecommendationItem {

    /**
     * Indicates whether a meaningful match score could be computed against recognized job requirements.
     */
    public enum MatchAssessmentStatus {
        ASSESSED,
        INSUFFICIENT_REQUIREMENTS
    }

    private int rank;
    private Long jobId;
    private String title;
    private String description;
    private String location;
    private EmploymentType employmentType;
    private JobStatus status;
    private Double score;
    private MatchAssessmentStatus assessmentStatus = MatchAssessmentStatus.ASSESSED;
    private String explanation;
    private String skillCoverage;
    private List<String> matchedSkills = new ArrayList<>();
    private List<String> missingSkills = new ArrayList<>();
    private List<String> deficientSkills = new ArrayList<>();
    private Double experienceScore;
    private Integer candidateExperience;
    private Integer requiredExperience;

    public CandidateJobRecommendationItem() {
    }

    public CandidateJobRecommendationItem(
            int rank,
            Long jobId,
            String title,
            String description,
            String location,
            EmploymentType employmentType,
            JobStatus status,
            Double score,
            String explanation,
            String skillCoverage,
            List<String> matchedSkills,
            List<String> missingSkills,
            List<String> deficientSkills,
            Double experienceScore,
            Integer candidateExperience,
            Integer requiredExperience) {
        this(
                rank,
                jobId,
                title,
                description,
                location,
                employmentType,
                status,
                score,
                score != null ? MatchAssessmentStatus.ASSESSED : MatchAssessmentStatus.INSUFFICIENT_REQUIREMENTS,
                explanation,
                skillCoverage,
                matchedSkills,
                missingSkills,
                deficientSkills,
                experienceScore,
                candidateExperience,
                requiredExperience
        );
    }

    public CandidateJobRecommendationItem(
            int rank,
            Long jobId,
            String title,
            String description,
            String location,
            EmploymentType employmentType,
            JobStatus status,
            Double score,
            MatchAssessmentStatus assessmentStatus,
            String explanation,
            String skillCoverage,
            List<String> matchedSkills,
            List<String> missingSkills,
            List<String> deficientSkills,
            Double experienceScore,
            Integer candidateExperience,
            Integer requiredExperience) {
        this.rank = rank;
        this.jobId = jobId;
        this.title = title;
        this.description = description;
        this.location = location;
        this.employmentType = employmentType;
        this.status = status;
        this.score = score;
        this.assessmentStatus = assessmentStatus != null
                ? assessmentStatus
                : (score != null ? MatchAssessmentStatus.ASSESSED : MatchAssessmentStatus.INSUFFICIENT_REQUIREMENTS);
        this.explanation = explanation;
        this.skillCoverage = skillCoverage;
        this.matchedSkills = matchedSkills != null ? new ArrayList<>(matchedSkills) : new ArrayList<>();
        this.missingSkills = missingSkills != null ? new ArrayList<>(missingSkills) : new ArrayList<>();
        this.deficientSkills = deficientSkills != null ? new ArrayList<>(deficientSkills) : new ArrayList<>();
        this.experienceScore = experienceScore;
        this.candidateExperience = candidateExperience;
        this.requiredExperience = requiredExperience;
    }

    public int getRank() {
        return rank;
    }

    public void setRank(int rank) {
        this.rank = rank;
    }

    public Long getJobId() {
        return jobId;
    }

    public void setJobId(Long jobId) {
        this.jobId = jobId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public EmploymentType getEmploymentType() {
        return employmentType;
    }

    public void setEmploymentType(EmploymentType employmentType) {
        this.employmentType = employmentType;
    }

    public JobStatus getStatus() {
        return status;
    }

    public void setStatus(JobStatus status) {
        this.status = status;
    }

    public Double getScore() {
        return score;
    }

    public void setScore(Double score) {
        this.score = score;
    }

    public MatchAssessmentStatus getAssessmentStatus() {
        return assessmentStatus;
    }

    public void setAssessmentStatus(MatchAssessmentStatus assessmentStatus) {
        this.assessmentStatus = assessmentStatus;
    }

    public String getExplanation() {
        return explanation;
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }

    public String getSkillCoverage() {
        return skillCoverage;
    }

    public void setSkillCoverage(String skillCoverage) {
        this.skillCoverage = skillCoverage;
    }

    public List<String> getMatchedSkills() {
        return matchedSkills != null ? Collections.unmodifiableList(matchedSkills) : Collections.emptyList();
    }

    public void setMatchedSkills(List<String> matchedSkills) {
        this.matchedSkills = matchedSkills != null ? new ArrayList<>(matchedSkills) : new ArrayList<>();
    }

    public List<String> getMissingSkills() {
        return missingSkills != null ? Collections.unmodifiableList(missingSkills) : Collections.emptyList();
    }

    public void setMissingSkills(List<String> missingSkills) {
        this.missingSkills = missingSkills != null ? new ArrayList<>(missingSkills) : new ArrayList<>();
    }

    public List<String> getDeficientSkills() {
        return deficientSkills != null ? Collections.unmodifiableList(deficientSkills) : Collections.emptyList();
    }

    public void setDeficientSkills(List<String> deficientSkills) {
        this.deficientSkills = deficientSkills != null ? new ArrayList<>(deficientSkills) : new ArrayList<>();
    }

    public Double getExperienceScore() {
        return experienceScore;
    }

    public void setExperienceScore(Double experienceScore) {
        this.experienceScore = experienceScore;
    }

    public Integer getCandidateExperience() {
        return candidateExperience;
    }

    public void setCandidateExperience(Integer candidateExperience) {
        this.candidateExperience = candidateExperience;
    }

    public Integer getRequiredExperience() {
        return requiredExperience;
    }

    public void setRequiredExperience(Integer requiredExperience) {
        this.requiredExperience = requiredExperience;
    }

    @Override
    public String toString() {
        return "CandidateJobRecommendationItem{" +
                "rank=" + rank +
                ", jobId=" + jobId +
                ", title='" + title + '\'' +
                ", score=" + score +
                ", skillCoverage='" + skillCoverage + '\'' +
                ", explanation='" + explanation + '\'' +
                '}';
    }
}
