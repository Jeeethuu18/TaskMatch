package com.taskmatch.recommendation.intelligence;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("JobCandidateFeatureRequirements Tests")
class JobCandidateFeatureRequirementsTest {

    @Test
    @DisplayName("Should build empty requirements by default")
    void testDefaultAndEmpty() {
        JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.empty();

        assertNotNull(reqs.getRequiredSkills());
        assertTrue(reqs.getRequiredSkills().isEmpty());
        assertNull(reqs.getMinimumExperience());
        assertNull(reqs.getLocation());
        assertTrue(reqs.getKeywords().isEmpty());
        assertTrue(reqs.getFallbackKnownSkills().isEmpty());
    }

    @Test
    @DisplayName("Should build requirements with builder correctly")
    void testBuilder() {
        JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                .requiredSkill("Java", 4)
                .requiredSkill("Spring Boot", 3)
                .minimumExperience(5)
                .location("New York, NY")
                .keyword("microservices")
                .keyword("aws")
                .fallbackKnownSkills(List.of("Docker", "Kubernetes"))
                .build();

        assertEquals(2, reqs.getRequiredSkills().size());
        assertEquals(4, reqs.getRequiredSkills().get("java"));
        assertEquals(3, reqs.getRequiredSkills().get("spring boot"));
        assertEquals(5, reqs.getMinimumExperience());
        assertEquals("New York, NY", reqs.getLocation());
        assertEquals(List.of("microservices", "aws"), reqs.getKeywords());
        assertEquals(List.of("Docker", "Kubernetes"), reqs.getFallbackKnownSkills());
    }

    @Test
    @DisplayName("Should parse required skills from attributes map")
    void testFromAttributesMapSkills() {
        Map<String, Object> attributes = Map.of(
                "requiredSkills", Map.of("Java", 4, "Docker", 2),
                "minExperience", 3,
                "location", "Berlin",
                "keywords", List.of("cloud", "backend")
        );

        JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.fromAttributes(attributes);

        assertEquals(4, reqs.getRequiredSkills().get("java"));
        assertEquals(2, reqs.getRequiredSkills().get("docker"));
        assertEquals(3, reqs.getMinimumExperience());
        assertEquals("Berlin", reqs.getLocation());
        assertEquals(List.of("cloud", "backend"), reqs.getKeywords());
    }

    @Test
    @DisplayName("Should parse string formatted skills and experience")
    void testFromAttributesStringSkills() {
        Map<String, Object> attributes = Map.of(
                "skills", "Java:4, React:3, SQL",
                "requiredExperience", "4",
                "keywords", "distributed, nosql"
        );

        JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.fromAttributes(attributes);

        assertEquals(4, reqs.getRequiredSkills().get("java"));
        assertEquals(3, reqs.getRequiredSkills().get("react"));
        assertEquals(1, reqs.getRequiredSkills().get("sql"));
        assertEquals(4, reqs.getMinimumExperience());
        assertEquals(List.of("distributed", "nosql"), reqs.getKeywords());
    }

    @Test
    @DisplayName("Should normalize skill names and clamp proficiency between 1 and 5")
    void testSkillNormalizationAndProficiencyClamping() {
        JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                .requiredSkill("  PostgreSQL   Database ", 10)
                .requiredSkill("GoLang", 0)
                .build();

        assertEquals(5, reqs.getRequiredSkills().get("postgresql database"));
        assertEquals(1, reqs.getRequiredSkills().get("golang"));
    }

    @Test
    @DisplayName("Should support withFallbackKnownSkills")
    void testWithFallbackKnownSkills() {
        JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                .requiredSkill("Java", 3)
                .build();

        JobCandidateFeatureRequirements withFallback = reqs.withFallbackKnownSkills(List.of("Kotlin", "Scala"));

        assertEquals(2, withFallback.getFallbackKnownSkills().size());
        assertEquals(List.of("Kotlin", "Scala"), withFallback.getFallbackKnownSkills());
        assertEquals(1, withFallback.getRequiredSkills().size());
    }

    @Test
    @DisplayName("Should support equality, hashCode, and toString")
    void testEqualityAndHashCode() {
        JobCandidateFeatureRequirements r1 = JobCandidateFeatureRequirements.builder()
                .requiredSkill("Java", 3)
                .minimumExperience(2)
                .build();

        JobCandidateFeatureRequirements r2 = JobCandidateFeatureRequirements.builder()
                .requiredSkill("Java", 3)
                .minimumExperience(2)
                .build();

        JobCandidateFeatureRequirements r3 = JobCandidateFeatureRequirements.builder()
                .requiredSkill("Python", 3)
                .build();

        assertEquals(r1, r2);
        assertEquals(r1.hashCode(), r2.hashCode());
        assertNotEquals(r1, r3);
        assertNotNull(r1.toString());
    }
}
