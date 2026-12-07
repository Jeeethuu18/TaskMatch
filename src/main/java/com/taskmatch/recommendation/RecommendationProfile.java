package com.taskmatch.recommendation;

import com.taskmatch.entity.Role;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Standardized profile representation consumed by recommendation strategies.
 * Provides unified access to candidate and employee attributes without exposing
 * internal authentication credentials or raw JPA entity state.
 */
public class RecommendationProfile {

    private Long userId;
    private String email;
    private Role role;
    private String firstName;
    private String lastName;
    private String currentJobTitle;
    private Integer yearsOfExperience;
    private String education;
    private String location;
    private String bio;
    private Map<String, Integer> skills = new HashMap<>();
    private Integer activeTasksCount = 0;
    private Integer activeEstimatedHours = 0;

    public RecommendationProfile() {
    }

    public RecommendationProfile(Long userId, String email, Role role) {
        this.userId = userId;
        this.email = email;
        this.role = role;
    }

    public RecommendationProfile(Long userId, String email, Role role, String firstName, String lastName,
                                 String currentJobTitle, Integer yearsOfExperience, String education,
                                 String location, String bio, Map<String, Integer> skills,
                                 Integer activeTasksCount, Integer activeEstimatedHours) {
        this.userId = userId;
        this.email = email;
        this.role = role;
        this.firstName = firstName;
        this.lastName = lastName;
        this.currentJobTitle = currentJobTitle;
        this.yearsOfExperience = yearsOfExperience;
        this.education = education;
        this.location = location;
        this.bio = bio;
        if (skills != null) {
            this.skills = new HashMap<>(skills);
        }
        this.activeTasksCount = activeTasksCount != null ? activeTasksCount : 0;
        this.activeEstimatedHours = activeEstimatedHours != null ? activeEstimatedHours : 0;
    }

    public String getFullName() {
        if (firstName == null && lastName == null) {
            return email;
        }
        if (firstName != null && lastName != null) {
            return firstName.trim() + " " + lastName.trim();
        }
        return firstName != null ? firstName.trim() : lastName.trim();
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getCurrentJobTitle() {
        return currentJobTitle;
    }

    public void setCurrentJobTitle(String currentJobTitle) {
        this.currentJobTitle = currentJobTitle;
    }

    public Integer getYearsOfExperience() {
        return yearsOfExperience;
    }

    public void setYearsOfExperience(Integer yearsOfExperience) {
        this.yearsOfExperience = yearsOfExperience;
    }

    public String getEducation() {
        return education;
    }

    public void setEducation(String education) {
        this.education = education;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public Map<String, Integer> getSkills() {
        return skills != null ? Collections.unmodifiableMap(skills) : Collections.emptyMap();
    }

    public void setSkills(Map<String, Integer> skills) {
        this.skills = skills != null ? new HashMap<>(skills) : new HashMap<>();
    }

    public void addSkill(String skillName, Integer proficiency) {
        if (this.skills == null) {
            this.skills = new HashMap<>();
        }
        this.skills.put(skillName, proficiency);
    }

    public Integer getActiveTasksCount() {
        return activeTasksCount;
    }

    public void setActiveTasksCount(Integer activeTasksCount) {
        this.activeTasksCount = activeTasksCount != null ? activeTasksCount : 0;
    }

    public Integer getActiveEstimatedHours() {
        return activeEstimatedHours;
    }

    public void setActiveEstimatedHours(Integer activeEstimatedHours) {
        this.activeEstimatedHours = activeEstimatedHours != null ? activeEstimatedHours : 0;
    }
}
