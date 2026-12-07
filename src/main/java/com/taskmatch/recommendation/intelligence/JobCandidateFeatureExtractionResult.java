package com.taskmatch.recommendation.intelligence;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable result model returned after extracting features for a Candidate in the context of a Job.
 * Encapsulates the feature vector, identifiers, requirement metadata, and an explanatory summary.
 */
public final class JobCandidateFeatureExtractionResult {

    private final Long jobId;
    private final Long candidateId;
    private final RecommendationFeatureVector featureVector;
    private final Map<String, Object> requirementMetadata;
    private final String summary;

    public JobCandidateFeatureExtractionResult(
            Long jobId,
            Long candidateId,
            RecommendationFeatureVector featureVector,
            Map<String, Object> requirementMetadata,
            String summary) {
        this.jobId = Objects.requireNonNull(jobId, "jobId cannot be null");
        this.candidateId = Objects.requireNonNull(candidateId, "candidateId cannot be null");
        this.featureVector = Objects.requireNonNull(featureVector, "featureVector cannot be null");
        this.requirementMetadata = requirementMetadata != null ? Collections.unmodifiableMap(requirementMetadata) : Collections.emptyMap();
        this.summary = summary != null ? summary : "";
    }

    public Long getJobId() {
        return jobId;
    }

    public Long getCandidateId() {
        return candidateId;
    }

    public RecommendationFeatureVector getFeatureVector() {
        return featureVector;
    }

    public Map<String, Object> getRequirementMetadata() {
        return requirementMetadata;
    }

    public String getSummary() {
        return summary;
    }

    public double getSkillCoverage() {
        return featureVector.getValue(JobCandidateFeatureExtractor.FEATURE_SKILL_COVERAGE);
    }

    public double getSkillProficiency() {
        return featureVector.getValue(JobCandidateFeatureExtractor.FEATURE_SKILL_PROFICIENCY);
    }

    public double getExperienceAlignment() {
        return featureVector.getValue(JobCandidateFeatureExtractor.FEATURE_EXPERIENCE_ALIGNMENT);
    }

    public double getLocationAlignment() {
        return featureVector.getValue(JobCandidateFeatureExtractor.FEATURE_LOCATION_ALIGNMENT);
    }

    public double getKeywordAlignment() {
        return featureVector.getValue(JobCandidateFeatureExtractor.FEATURE_KEYWORD_ALIGNMENT);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof JobCandidateFeatureExtractionResult that)) return false;
        return Objects.equals(jobId, that.jobId) &&
                Objects.equals(candidateId, that.candidateId) &&
                Objects.equals(featureVector, that.featureVector) &&
                Objects.equals(requirementMetadata, that.requirementMetadata) &&
                Objects.equals(summary, that.summary);
    }

    @Override
    public int hashCode() {
        return Objects.hash(jobId, candidateId, featureVector, requirementMetadata, summary);
    }

    @Override
    public String toString() {
        return "JobCandidateFeatureExtractionResult{" +
                "jobId=" + jobId +
                ", candidateId=" + candidateId +
                ", featureVector=" + featureVector +
                ", summary='" + summary + '\'' +
                '}';
    }
}
