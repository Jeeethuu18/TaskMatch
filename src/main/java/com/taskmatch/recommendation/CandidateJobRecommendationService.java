package com.taskmatch.recommendation;

import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.job.JobStatus;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Service orchestrating candidate-facing recommended jobs generation.
 *
 * <p>Retrieves open job vacancies (`JobStatus.OPEN`), preloads the skills catalog once in bulk
 * to eliminate N+1 queries, evaluates qualification alignment using the shared
 * {@link CandidateJobScoringService}, and deterministically ranks jobs for the authenticated candidate.</p>
 */
@Service
public class CandidateJobRecommendationService {

    public static final int DEFAULT_LIMIT = 10;
    public static final int MAX_LIMIT = 50;

    private final JobRepository jobRepository;
    private final RecommendationProfileService profileService;
    private final SkillRepository skillRepository;
    private final CandidateJobScoringService scoringService;

    @Autowired
    public CandidateJobRecommendationService(
            JobRepository jobRepository,
            RecommendationProfileService profileService,
            @Autowired(required = false) SkillRepository skillRepository,
            @Autowired(required = false) CandidateJobScoringService scoringService) {
        this.jobRepository = Objects.requireNonNull(jobRepository, "JobRepository must not be null");
        this.profileService = Objects.requireNonNull(profileService, "RecommendationProfileService must not be null");
        this.skillRepository = skillRepository;
        this.scoringService = scoringService != null ? scoringService : new CandidateJobScoringService();
    }

    /**
     * Generates scored and ranked recommended open jobs for the authenticated candidate.
     *
     * @param candidateId ID of the authenticated user with Role.CANDIDATE
     * @param limit maximum number of recommendations to return (1 to 50)
     * @return candidate job recommendation result
     */
    @Transactional(readOnly = true)
    public CandidateJobRecommendationResult recommendJobsForCandidate(Long candidateId, Integer limit) {
        if (candidateId == null) {
            throw new IllegalArgumentException("Candidate ID must not be null");
        }
        int effectiveLimit = (limit != null && limit > 0) ? Math.min(limit, MAX_LIMIT) : DEFAULT_LIMIT;

        // 1. Retrieve candidate profile (enforces Role.CANDIDATE)
        RecommendationProfile candidate = profileService.getCandidateProfile(candidateId);

        // 2. Retrieve strictly OPEN jobs (excludes CLOSED, DRAFT)
        List<Job> openJobs = jobRepository.findByStatus(JobStatus.OPEN);
        if (openJobs == null || openJobs.isEmpty()) {
            return new CandidateJobRecommendationResult(
                    candidateId,
                    0,
                    0,
                    CandidateJobRecommendationStrategy.STRATEGY_NAME,
                    Collections.emptyList()
            );
        }

        // 3. Preload active skills catalog once in bulk and precompile regex patterns outside job loop
        List<Skill> knownSkills = skillRepository != null ? skillRepository.findAll() : Collections.emptyList();
        List<CandidateJobScoringService.CompiledSkillPattern> compiledSkillPatterns =
                scoringService.compileSkillPatterns(knownSkills);

        // 4. Evaluate qualification alignment across all eligible open jobs
        List<CandidateJobRecommendationItem> items = new ArrayList<>(openJobs.size());
        for (Job job : openJobs) {
            Map<String, CandidateJobScoringService.SkillRequirement> requiredSkills =
                    scoringService.resolveRequiredSkillsFromCompiledPatterns(job, compiledSkillPatterns);

            CandidateJobScoringService.MatchEvaluation evaluation =
                    scoringService.evaluateMatch(candidate, requiredSkills, null);

            CandidateJobScoringService.SkillMatchResult skillResult = evaluation.getSkillResult();
            CandidateJobScoringService.ExperienceMatchResult expResult = evaluation.getExpResult();
            boolean hasMeasurableRequirements = evaluation.hasSkills() || evaluation.hasExp();

            CandidateJobRecommendationItem.MatchAssessmentStatus assessmentStatus = hasMeasurableRequirements
                    ? CandidateJobRecommendationItem.MatchAssessmentStatus.ASSESSED
                    : CandidateJobRecommendationItem.MatchAssessmentStatus.INSUFFICIENT_REQUIREMENTS;

            Double itemScore = hasMeasurableRequirements ? evaluation.getScore() : null;
            Double experienceScore = evaluation.hasExp() ? expResult.getScore() : null;
            String explanation = scoringService.buildCandidateExplanation(
                    skillResult,
                    expResult,
                    evaluation.hasSkills(),
                    evaluation.hasExp(),
                    requiredSkills.size()
            );

            CandidateJobRecommendationItem item = new CandidateJobRecommendationItem(
                    0, // Assigned after sorting
                    job.getId(),
                    job.getTitle(),
                    job.getDescription(),
                    job.getLocation(),
                    job.getEmploymentType(),
                    job.getStatus(),
                    itemScore,
                    assessmentStatus,
                    explanation,
                    skillResult.getCoverage(),
                    skillResult.getMatchedSkills(),
                    skillResult.getMissingSkills(),
                    skillResult.getDeficientSkills(),
                    experienceScore,
                    candidate != null ? candidate.getYearsOfExperience() : null,
                    null // Jobs do not store explicit requiredExperience column
            );
            items.add(item);
        }

        // 5. Deterministic ordering: ASSESSED jobs ranked ahead of INSUFFICIENT_REQUIREMENTS,
        //    then Score descending, then Job ID ascending as tie-breaker
        Comparator<CandidateJobRecommendationItem> comparator = Comparator
                .comparing((CandidateJobRecommendationItem item) ->
                        item.getAssessmentStatus() == CandidateJobRecommendationItem.MatchAssessmentStatus.ASSESSED ? 0 : 1)
                .thenComparing(CandidateJobRecommendationItem::getScore,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(CandidateJobRecommendationItem::getJobId);
        items.sort(comparator);

        // 6. Assign 1-indexed ranks
        for (int i = 0; i < items.size(); i++) {
            items.get(i).setRank(i + 1);
        }

        // 7. Apply limit
        List<CandidateJobRecommendationItem> limitedItems = items.stream()
                .limit(effectiveLimit)
                .toList();

        return new CandidateJobRecommendationResult(
                candidateId,
                openJobs.size(),
                limitedItems.size(),
                CandidateJobRecommendationStrategy.STRATEGY_NAME,
                limitedItems
        );
    }
}
