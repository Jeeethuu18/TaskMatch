package com.taskmatch.recommendation.intelligence;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("JobCandidateFeatureExtractionResult Tests")
class JobCandidateFeatureExtractionResultTest {

    @Test
    @DisplayName("Should expose all properties, feature getters, and metadata")
    void testResultPropertiesAndAccessors() {
        RecommendationFeatureVector vector = RecommendationFeatureVector.of(
                JobCandidateFeatureExtractor.FEATURE_NAMES,
                List.of(1.0, 0.8, 0.6, 1.0, 0.5)
        );
        Map<String, Object> metadata = Map.of("matchedSkills", 2);

        JobCandidateFeatureExtractionResult result = new JobCandidateFeatureExtractionResult(
                10L, 20L, vector, metadata, "Feature summary text"
        );

        assertEquals(10L, result.getJobId());
        assertEquals(20L, result.getCandidateId());
        assertEquals(vector, result.getFeatureVector());
        assertEquals(metadata, result.getRequirementMetadata());
        assertEquals("Feature summary text", result.getSummary());

        assertEquals(1.0, result.getSkillCoverage());
        assertEquals(0.8, result.getSkillProficiency());
        assertEquals(0.6, result.getExperienceAlignment());
        assertEquals(1.0, result.getLocationAlignment());
        assertEquals(0.5, result.getKeywordAlignment());
    }

    @Test
    @DisplayName("Should reject null mandatory parameters")
    void testNullValidation() {
        RecommendationFeatureVector vector = RecommendationFeatureVector.of(
                JobCandidateFeatureExtractor.FEATURE_NAMES,
                List.of(1.0, 1.0, 1.0, 1.0, 1.0)
        );

        assertThrows(NullPointerException.class, () ->
                new JobCandidateFeatureExtractionResult(null, 1L, vector, Map.of(), "summary"));
        assertThrows(NullPointerException.class, () ->
                new JobCandidateFeatureExtractionResult(1L, null, vector, Map.of(), "summary"));
        assertThrows(NullPointerException.class, () ->
                new JobCandidateFeatureExtractionResult(1L, 1L, null, Map.of(), "summary"));
    }

    @Test
    @DisplayName("Should handle null metadata and summary gracefully")
    void testNullMetadataAndSummary() {
        RecommendationFeatureVector vector = RecommendationFeatureVector.of(
                JobCandidateFeatureExtractor.FEATURE_NAMES,
                List.of(0.0, 0.0, 0.0, 0.0, 0.0)
        );

        JobCandidateFeatureExtractionResult result = new JobCandidateFeatureExtractionResult(
                1L, 2L, vector, null, null
        );

        assertNotNull(result.getRequirementMetadata());
        assertTrue(result.getRequirementMetadata().isEmpty());
        assertEquals("", result.getSummary());
    }

    @Test
    @DisplayName("Should support equality, hashCode, and toString")
    void testEqualityAndHashCode() {
        RecommendationFeatureVector vector = RecommendationFeatureVector.of(
                JobCandidateFeatureExtractor.FEATURE_NAMES,
                List.of(1.0, 1.0, 1.0, 1.0, 1.0)
        );

        JobCandidateFeatureExtractionResult r1 = new JobCandidateFeatureExtractionResult(
                1L, 2L, vector, Map.of(), "summary"
        );
        JobCandidateFeatureExtractionResult r2 = new JobCandidateFeatureExtractionResult(
                1L, 2L, vector, Map.of(), "summary"
        );
        JobCandidateFeatureExtractionResult r3 = new JobCandidateFeatureExtractionResult(
                2L, 2L, vector, Map.of(), "summary"
        );

        assertEquals(r1, r2);
        assertEquals(r1.hashCode(), r2.hashCode());
        assertNotEquals(r1, r3);
        assertNotNull(r1.toString());
        assertTrue(r1.toString().contains("jobId=1"));
    }
}
