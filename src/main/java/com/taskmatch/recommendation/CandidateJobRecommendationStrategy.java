package com.taskmatch.recommendation;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Strategy implementation for Candidate-to-Job recommendation.
 *
 * <p>Given a target {@link Job}, evaluates eligible candidates (strictly users with role {@code Role.CANDIDATE})
 * using transparent, deterministic, and bounded scoring across structured skill requirements and experience requirements.</p>
 *
 * <p>Core scoring model:
 * <ul>
 *   <li>Skill match component: 70% weight (evaluates coverage and proficiency)</li>
 *   <li>Experience match component: 30% weight (evaluates years of experience against minimum required)</li>
 * </ul>
 * When only one category of requirement is present, that category takes 100% weight.
 * Ordering is deterministic (score descending, then candidate ID ascending as tie-breaker).
 * Results are bounded to [0.0, 100.0] and limit is strictly respected.</p>
 */
@Component
@Order(1)
public class CandidateJobRecommendationStrategy implements RecommendationStrategy, Ordered {

    public static final String STRATEGY_NAME = "CANDIDATE_JOB_MATCH";

    public static final double SKILL_WEIGHT = CandidateJobScoringService.SKILL_WEIGHT;
    public static final double EXPERIENCE_WEIGHT = CandidateJobScoringService.EXPERIENCE_WEIGHT;
    public static final int DEFAULT_LIMIT = 10;

    private final JobRepository jobRepository;
    private final RecommendationProfileService profileService;
    private final SkillRepository skillRepository;
    private final CandidateJobScoringService scoringService;

    public CandidateJobRecommendationStrategy(JobRepository jobRepository,
                                              RecommendationProfileService profileService,
                                              SkillRepository skillRepository) {
        this(jobRepository, profileService, skillRepository, new CandidateJobScoringService());
    }

    @Autowired
    public CandidateJobRecommendationStrategy(JobRepository jobRepository,
                                              RecommendationProfileService profileService,
                                              @Autowired(required = false) SkillRepository skillRepository,
                                              @Autowired(required = false) CandidateJobScoringService scoringService) {
        this.jobRepository = jobRepository;
        this.profileService = profileService;
        this.skillRepository = skillRepository;
        this.scoringService = scoringService != null ? scoringService : new CandidateJobScoringService();
    }

    @Override
    public String getName() {
        return STRATEGY_NAME;
    }

    @Override
    public int getOrder() {
        return 1;
    }

    @Override
    public boolean supports(RecommendationRequest request) {
        if (request == null || request.getTargetType() == null || request.getSubjectType() == null) {
            return false;
        }
        return request.getTargetType() == RecommendationTargetType.JOB
                && request.getSubjectType() == RecommendationSubjectType.CANDIDATE;
    }

    @Override
    public RecommendationResult recommend(RecommendationRequest request) {
        if (!supports(request)) {
            throw new IllegalArgumentException("CandidateJobRecommendationStrategy does not support target: "
                    + (request != null ? request.getTargetType() : null)
                    + " with subject: " + (request != null ? request.getSubjectType() : null));
        }

        Job job = jobRepository.findById(request.getTargetId())
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + request.getTargetId()));

        // 1. Resolve Job requirements
        List<Skill> knownSkills = skillRepository != null ? skillRepository.findAll() : Collections.emptyList();
        Map<String, CandidateJobScoringService.SkillRequirement> requiredSkills =
                scoringService.resolveRequiredSkills(job, request, knownSkills);
        Integer minExperience = scoringService.resolveMinExperience(request);

        // 2. Fetch candidate profiles (strictly Role.CANDIDATE)
        List<RecommendationProfile> candidates = profileService != null
                ? profileService.getAllCandidateProfiles()
                : Collections.emptyList();

        int totalEvaluated = candidates.size();
        if (candidates.isEmpty()) {
            return new RecommendationResult(
                    request.getTargetType(),
                    request.getTargetId(),
                    request.getSubjectType(),
                    getName(),
                    Collections.emptyList(),
                    0,
                    LocalDateTime.now()
            );
        }

        // 3. Evaluate each candidate deterministically
        List<RecommendationItem> scoredItems = new ArrayList<>();
        for (RecommendationProfile candidate : candidates) {
            RecommendationItem item = evaluateCandidate(candidate, job, requiredSkills, minExperience);
            scoredItems.add(item);
        }

        // 4. Deterministic sorting: score DESC, tie-breaker: subjectId ASC
        Comparator<RecommendationItem> comparator = Comparator
                .comparing(RecommendationItem::getScore, Comparator.reverseOrder())
                .thenComparing(RecommendationItem::getSubjectId);

        scoredItems.sort(comparator);

        // 5. Assign 1-indexed ranks after final sorting
        for (int i = 0; i < scoredItems.size(); i++) {
            scoredItems.get(i).setRank(i + 1);
        }

        // 6. Apply limit
        int effectiveLimit = (request.getLimit() != null && request.getLimit() > 0)
                ? request.getLimit()
                : DEFAULT_LIMIT;

        List<RecommendationItem> limitedItems = scoredItems.stream()
                .limit(effectiveLimit)
                .toList();

        return new RecommendationResult(
                request.getTargetType(),
                request.getTargetId(),
                request.getSubjectType(),
                getName(),
                limitedItems,
                totalEvaluated,
                LocalDateTime.now()
        );
    }

    private RecommendationItem evaluateCandidate(RecommendationProfile candidate,
                                                  Job job,
                                                  Map<String, CandidateJobScoringService.SkillRequirement> requiredSkills,
                                                  Integer minExperience) {
        CandidateJobScoringService.MatchEvaluation evaluation = scoringService.evaluateMatch(candidate, requiredSkills, minExperience);
        CandidateJobScoringService.SkillMatchResult skillResult = evaluation.getSkillResult();
        CandidateJobScoringService.ExperienceMatchResult expResult = evaluation.getExpResult();

        // --- Metadata ---
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("skillScore", Math.round(skillResult.getScore() * 10.0) / 10.0);
        metadata.put("skillCoverage", skillResult.getCoverage());
        metadata.put("matchedSkills", skillResult.getMatchedSkills());
        metadata.put("missingSkills", skillResult.getMissingSkills());
        metadata.put("deficientSkills", skillResult.getDeficientSkills());
        metadata.put("totalRequiredSkills", requiredSkills.size());
        metadata.put("matchedSkillsCount", skillResult.getMatchedSkills().size());

        if (evaluation.hasExp()) {
            metadata.put("experienceScore", Math.round(expResult.getScore() * 10.0) / 10.0);
            metadata.put("candidateExperience", expResult.getCandidateYears());
            metadata.put("requiredExperience", minExperience);
            metadata.put("experienceSatisfied", expResult.isSatisfied());
        }

        if (candidate.getLocation() != null) {
            metadata.put("candidateLocation", candidate.getLocation());
        }
        if (job.getLocation() != null) {
            metadata.put("jobLocation", job.getLocation());
        }

        return new RecommendationItem(
                0, // rank assigned after sorting
                candidate.getUserId(),
                RecommendationSubjectType.CANDIDATE,
                evaluation.getScore(),
                candidate.getEmail(),
                candidate.getFullName(),
                candidate.getCurrentJobTitle(),
                evaluation.getExplanation(),
                metadata
        );
    }
}
