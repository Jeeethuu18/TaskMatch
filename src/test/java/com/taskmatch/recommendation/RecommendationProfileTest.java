package com.taskmatch.recommendation;

import com.taskmatch.entity.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecommendationProfileTest {

    @Test
    @DisplayName("RecommendationProfile construction and getters")
    void profileConstructionAndGetters() {
        RecommendationProfile profile = new RecommendationProfile(
                101L,
                "dev@example.com",
                Role.EMPLOYEE,
                "John",
                "Doe",
                "Staff Software Engineer",
                8,
                "B.S. Computer Science",
                "New York",
                "Backend developer",
                Map.of("Java", 5, "Spring", 4),
                2,
                30
        );

        assertThat(profile.getUserId()).isEqualTo(101L);
        assertThat(profile.getEmail()).isEqualTo("dev@example.com");
        assertThat(profile.getRole()).isEqualTo(Role.EMPLOYEE);
        assertThat(profile.getFirstName()).isEqualTo("John");
        assertThat(profile.getLastName()).isEqualTo("Doe");
        assertThat(profile.getFullName()).isEqualTo("John Doe");
        assertThat(profile.getCurrentJobTitle()).isEqualTo("Staff Software Engineer");
        assertThat(profile.getYearsOfExperience()).isEqualTo(8);
        assertThat(profile.getEducation()).isEqualTo("B.S. Computer Science");
        assertThat(profile.getLocation()).isEqualTo("New York");
        assertThat(profile.getBio()).isEqualTo("Backend developer");
        assertThat(profile.getSkills()).containsEntry("Java", 5);
        assertThat(profile.getSkills()).containsEntry("Spring", 4);
        assertThat(profile.getActiveTasksCount()).isEqualTo(2);
        assertThat(profile.getActiveEstimatedHours()).isEqualTo(30);
    }

    @Test
    @DisplayName("getFullName() format variations")
    void getFullNameVariations() {
        RecommendationProfile both = new RecommendationProfile();
        both.setFirstName("Jane");
        both.setLastName("Doe");
        assertThat(both.getFullName()).isEqualTo("Jane Doe");

        RecommendationProfile firstNameOnly = new RecommendationProfile();
        firstNameOnly.setFirstName("Jane");
        assertThat(firstNameOnly.getFullName()).isEqualTo("Jane");

        RecommendationProfile lastNameOnly = new RecommendationProfile();
        lastNameOnly.setLastName("Doe");
        assertThat(lastNameOnly.getFullName()).isEqualTo("Doe");

        RecommendationProfile neither = new RecommendationProfile();
        neither.setEmail("jane.doe@example.com");
        assertThat(neither.getFullName()).isEqualTo("jane.doe@example.com");
    }

    @Test
    @DisplayName("Skills map manipulation and unmodifiable view")
    void skillsMapBehavior() {
        RecommendationProfile profile = new RecommendationProfile();
        profile.addSkill("PostgreSQL", 4);

        assertThat(profile.getSkills()).containsEntry("PostgreSQL", 4);

        Map<String, Integer> skills = profile.getSkills();
        assertThatThrownBy(() -> skills.put("Docker", 3))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
