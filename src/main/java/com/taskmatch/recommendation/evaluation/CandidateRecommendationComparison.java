package com.taskmatch.recommendation.evaluation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Immutable comparison model representing a single candidate evaluated across both
 * the existing production recommendation strategy (Stage 8.2: CANDIDATE_JOB_MATCH)
 * and the experimental KNN ranking strategy (Stage 8.8: CANDIDATE_JOB_KNN).
 *
 * <p>Conventions:
 * <ul>
 *   <li><b>rankDifference = existingRank - knnRank</b>: Defined when both ranks exist.
 *       A positive value indicates KNN ranked the candidate higher (better numerical rank, e.g. Rank 1 vs Rank 4 = +3).
 *       A negative value indicates the existing strategy ranked the candidate higher.</li>
 *   <li><b>scoreDifference = knnScore - existingScore</b>: Defined when both scores exist.
 *       A positive value indicates KNN scored the candidate higher; a negative value indicates existing scored higher.
 *       Rounded to 1 decimal place.</li>
 * </ul>
 * </p>
 */
public final class CandidateRecommendationComparison {

    private final Long candidateId;
    private final String candidateEmail;
    private final Integer existingRank;
    private final Double existingScore;
    private final Integer knnRank;
    private final Double knnScore;
    private final Integer rankDifference;
    private final Double scoreDifference;
    private final boolean inExistingTopK;
    private final boolean inKnnTopK;
    private final boolean inBothTopK;

    public CandidateRecommendationComparison(
            Long candidateId,
            String candidateEmail,
            Integer existingRank,
            Double existingScore,
            Integer knnRank,
            Double knnScore) {
        this.candidateId = Objects.requireNonNull(candidateId, "candidateId cannot be null");
        this.candidateEmail = candidateEmail != null ? candidateEmail : "";

        if (existingRank == null && knnRank == null) {
            throw new IllegalArgumentException("Candidate must be present in at least one ranking");
        }
        if (existingRank != null && existingRank <= 0) {
            throw new IllegalArgumentException("existingRank must be positive: " + existingRank);
        }
        if (knnRank != null && knnRank <= 0) {
            throw new IllegalArgumentException("knnRank must be positive: " + knnRank);
        }
        if (existingScore != null && (Double.isNaN(existingScore) || Double.isInfinite(existingScore))) {
            throw new IllegalArgumentException("existingScore must be a finite number: " + existingScore);
        }
        if (knnScore != null && (Double.isNaN(knnScore) || Double.isInfinite(knnScore))) {
            throw new IllegalArgumentException("knnScore must be a finite number: " + knnScore);
        }

        this.existingRank = existingRank;
        this.existingScore = existingScore;
        this.knnRank = knnRank;
        this.knnScore = knnScore;

        this.inExistingTopK = existingRank != null;
        this.inKnnTopK = knnRank != null;
        this.inBothTopK = this.inExistingTopK && this.inKnnTopK;

        if (this.inBothTopK) {
            this.rankDifference = existingRank - knnRank;
            this.scoreDifference = BigDecimal.valueOf(knnScore - existingScore)
                    .setScale(1, RoundingMode.HALF_UP)
                    .doubleValue();
        } else {
            this.rankDifference = null;
            this.scoreDifference = null;
        }
    }

    public CandidateRecommendationComparison(
            Long candidateId,
            Integer existingRank,
            Double existingScore,
            Integer knnRank,
            Double knnScore) {
        this(candidateId, "", existingRank, existingScore, knnRank, knnScore);
    }

    public Long getCandidateId() {
        return candidateId;
    }

    public String getCandidateEmail() {
        return candidateEmail;
    }

    public Integer getExistingRank() {
        return existingRank;
    }

    public Double getExistingScore() {
        return existingScore;
    }

    public Integer getKnnRank() {
        return knnRank;
    }

    public Double getKnnScore() {
        return knnScore;
    }

    public Integer getRankDifference() {
        return rankDifference;
    }

    public Double getScoreDifference() {
        return scoreDifference;
    }

    public boolean isInExistingTopK() {
        return inExistingTopK;
    }

    public boolean isInKnnTopK() {
        return inKnnTopK;
    }

    public boolean isInBothTopK() {
        return inBothTopK;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CandidateRecommendationComparison that)) return false;
        return inExistingTopK == that.inExistingTopK &&
                inKnnTopK == that.inKnnTopK &&
                inBothTopK == that.inBothTopK &&
                Objects.equals(candidateId, that.candidateId) &&
                Objects.equals(candidateEmail, that.candidateEmail) &&
                Objects.equals(existingRank, that.existingRank) &&
                Objects.equals(existingScore, that.existingScore) &&
                Objects.equals(knnRank, that.knnRank) &&
                Objects.equals(knnScore, that.knnScore) &&
                Objects.equals(rankDifference, that.rankDifference) &&
                Objects.equals(scoreDifference, that.scoreDifference);
    }

    @Override
    public int hashCode() {
        return Objects.hash(candidateId, candidateEmail, existingRank, existingScore,
                knnRank, knnScore, rankDifference, scoreDifference, inExistingTopK, inKnnTopK, inBothTopK);
    }

    @Override
    public String toString() {
        return "CandidateRecommendationComparison{" +
                "candidateId=" + candidateId +
                ", candidateEmail='" + candidateEmail + '\'' +
                ", existingRank=" + existingRank +
                ", existingScore=" + existingScore +
                ", knnRank=" + knnRank +
                ", knnScore=" + knnScore +
                ", rankDifference=" + rankDifference +
                ", scoreDifference=" + scoreDifference +
                ", inExistingTopK=" + inExistingTopK +
                ", inKnnTopK=" + inKnnTopK +
                ", inBothTopK=" + inBothTopK +
                '}';
    }
}
