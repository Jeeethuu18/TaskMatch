package com.taskmatch.recommendation.intelligence;

import java.util.Objects;

/**
 * Immutable representation of a single candidate ranked by the KNN candidate recommendation pipeline.
 * Contains candidate identification, 1-based rank, KNN similarity score (0.0 - 100.0),
 * raw cosine similarity (-1.0 to 1.0), the 5D feature vector, and feature transparency accessors.
 */
public final class JobCandidateKnnRecommendation {

    private final Long candidateId;
    private final int rank;
    private final double similarityScore;
    private final double rawCosineSimilarity;
    private final RecommendationFeatureVector featureVector;
    private final String featureSummary;

    public JobCandidateKnnRecommendation(
            Long candidateId,
            int rank,
            double similarityScore,
            double rawCosineSimilarity,
            RecommendationFeatureVector featureVector,
            String featureSummary) {
        this.candidateId = Objects.requireNonNull(candidateId, "candidateId cannot be null");
        if (rank <= 0) {
            throw new IllegalArgumentException("Rank must be positive: " + rank);
        }
        if (Double.isNaN(similarityScore) || Double.isInfinite(similarityScore)) {
            throw new IllegalArgumentException("similarityScore must be a finite number: " + similarityScore);
        }
        if (Double.isNaN(rawCosineSimilarity) || Double.isInfinite(rawCosineSimilarity)) {
            throw new IllegalArgumentException("rawCosineSimilarity must be a finite number: " + rawCosineSimilarity);
        }
        this.rank = rank;
        this.similarityScore = similarityScore;
        this.rawCosineSimilarity = rawCosineSimilarity;
        this.featureVector = Objects.requireNonNull(featureVector, "featureVector cannot be null");
        this.featureSummary = featureSummary != null ? featureSummary : "";
    }

    public Long getCandidateId() {
        return candidateId;
    }

    public int getRank() {
        return rank;
    }

    public double getSimilarityScore() {
        return similarityScore;
    }

    public double getRawCosineSimilarity() {
        return rawCosineSimilarity;
    }

    public RecommendationFeatureVector getFeatureVector() {
        return featureVector;
    }

    public String getFeatureSummary() {
        return featureSummary;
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
        if (!(o instanceof JobCandidateKnnRecommendation that)) return false;
        return rank == that.rank &&
                Double.compare(that.similarityScore, similarityScore) == 0 &&
                Double.compare(that.rawCosineSimilarity, rawCosineSimilarity) == 0 &&
                Objects.equals(candidateId, that.candidateId) &&
                Objects.equals(featureVector, that.featureVector) &&
                Objects.equals(featureSummary, that.featureSummary);
    }

    @Override
    public int hashCode() {
        return Objects.hash(candidateId, rank, similarityScore, rawCosineSimilarity, featureVector, featureSummary);
    }

    @Override
    public String toString() {
        return "JobCandidateKnnRecommendation{" +
                "candidateId=" + candidateId +
                ", rank=" + rank +
                ", similarityScore=" + similarityScore +
                ", rawCosineSimilarity=" + rawCosineSimilarity +
                '}';
    }
}
