package com.taskmatch.recommendation.intelligence;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RecommendationFeatureExtractor Tests")
class RecommendationFeatureExtractorTest {

    record DummyJob(String title, int requiredExperience, double requiredSkillProficiency) {}
    record DummyCandidate(String name, int experienceYears, double skillProficiency) {}

    static class SimpleJobCandidateFeatureExtractor
            implements RecommendationFeatureExtractor<DummyJob, DummyCandidate> {

        @Override
        public RecommendationFeatureVector extract(DummyJob job, DummyCandidate candidate) {
            double expDiff = Math.max(0.0, candidate.experienceYears() - job.requiredExperience());
            double skillRatio = Math.min(1.0, candidate.skillProficiency() / Math.max(0.1, job.requiredSkillProficiency()));

            return RecommendationFeatureVector.of(
                    List.of("experienceDiff", "skillRatio"),
                    List.of(expDiff, skillRatio)
            );
        }
    }

    @Test
    @DisplayName("Should extract feature vector via concrete extractor implementation")
    void testConcreteExtractorImplementation() {
        SimpleJobCandidateFeatureExtractor extractor = new SimpleJobCandidateFeatureExtractor();
        DummyJob job = new DummyJob("Backend Engineer", 3, 4.0);
        DummyCandidate candidate = new DummyCandidate("Alice", 5, 4.0);

        RecommendationFeatureVector vector = extractor.extract(job, candidate);

        assertNotNull(vector);
        assertEquals(2, vector.size());
        assertEquals(2.0, vector.getValue("experienceDiff"));
        assertEquals(1.0, vector.getValue("skillRatio"));
    }

    @Test
    @DisplayName("Should extract feature vector via functional lambda expression")
    void testLambdaExtractor() {
        RecommendationFeatureExtractor<String, String> lengthExtractor = (target, subject) ->
                RecommendationFeatureVector.of(
                        List.of("targetLength", "subjectLength"),
                        List.of((double) target.length(), (double) subject.length())
                );

        RecommendationFeatureVector vector = lengthExtractor.extract("job-task", "cand");

        assertEquals(8.0, vector.getValue("targetLength"));
        assertEquals(4.0, vector.getValue("subjectLength"));
    }
}
