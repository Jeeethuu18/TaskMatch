package com.taskmatch.recommendation;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * Foundation baseline implementation of {@link RecommendationStrategy}.
 *
 * <p>This strategy serves as the foundational architectural baseline for Stage 8.1.
 * It establishes the request-processing pipeline, target/subject compatibility checking,
 * and profile pool evaluation without implementing KNN similarity, vector mathematics,
 * or arbitrary recommendation scoring formulas (which are intentionally deferred to later stages).</p>
 */
@Component
public class FoundationRecommendationStrategy implements RecommendationStrategy {

    public static final String STRATEGY_NAME = "FOUNDATION";

    private final RecommendationProfileService profileService;

    public FoundationRecommendationStrategy(RecommendationProfileService profileService) {
        this.profileService = profileService;
    }

    @Override
    public String getName() {
        return STRATEGY_NAME;
    }

    @Override
    public boolean supports(RecommendationRequest request) {
        if (request == null || request.getTargetType() == null || request.getSubjectType() == null) {
            return false;
        }

        // Standard supported target-subject pairings
        boolean jobForCandidates = request.getTargetType() == RecommendationTargetType.JOB
                && request.getSubjectType() == RecommendationSubjectType.CANDIDATE;

        boolean taskForEmployees = request.getTargetType() == RecommendationTargetType.TASK
                && request.getSubjectType() == RecommendationSubjectType.EMPLOYEE;

        boolean projectForEmployees = request.getTargetType() == RecommendationTargetType.PROJECT
                && request.getSubjectType() == RecommendationSubjectType.EMPLOYEE;

        return jobForCandidates || taskForEmployees || projectForEmployees;
    }

    @Override
    public RecommendationResult recommend(RecommendationRequest request) {
        if (!supports(request)) {
            throw new IllegalArgumentException("FoundationRecommendationStrategy does not support target: "
                    + (request != null ? request.getTargetType() : null)
                    + " with subject: " + (request != null ? request.getSubjectType() : null));
        }

        int totalEvaluated = 0;
        if (profileService != null) {
            if (request.getSubjectType() == RecommendationSubjectType.CANDIDATE) {
                List<RecommendationProfile> candidates = profileService.getAllCandidateProfiles();
                totalEvaluated = candidates.size();
            } else if (request.getSubjectType() == RecommendationSubjectType.EMPLOYEE) {
                List<RecommendationProfile> employees = profileService.getAllEmployeeProfiles();
                totalEvaluated = employees.size();
            }
        }

        // Foundation strategy strictly returns unranked empty items without generating fake scores.
        // Full algorithmic scoring will be introduced in subsequent Recommendation Engine stages.
        return new RecommendationResult(
                request.getTargetType(),
                request.getTargetId(),
                request.getSubjectType(),
                getName(),
                Collections.emptyList(),
                totalEvaluated,
                LocalDateTime.now()
        );
    }
}
