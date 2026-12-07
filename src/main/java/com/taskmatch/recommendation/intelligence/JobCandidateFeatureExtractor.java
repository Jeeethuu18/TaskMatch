package com.taskmatch.recommendation.intelligence;

import com.taskmatch.entity.User;
import com.taskmatch.job.Job;
import com.taskmatch.recommendation.RecommendationProfile;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserSkill;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Pure, deterministic feature extractor that converts Job and Candidate data into
 * standardized numeric {@link RecommendationFeatureVector} instances.
 *
 * <p>The generated feature vector has exactly 5 dimensions in strictly deterministic order:
 * <ol>
 *   <li>{@code skill_coverage} (0.0 to 1.0)</li>
 *   <li>{@code skill_proficiency} (0.0 to 1.0)</li>
 *   <li>{@code experience_alignment} (0.0 to 1.0)</li>
 *   <li>{@code location_alignment} (0.0 to 1.0)</li>
 *   <li>{@code keyword_alignment} (0.0 to 1.0)</li>
 * </ol>
 * </p>
 *
 * <p>This extractor is completely read-only, stateless, and performs no database operations.</p>
 */
@Component
public class JobCandidateFeatureExtractor implements RecommendationFeatureExtractor<Job, User> {

    public static final String FEATURE_SKILL_COVERAGE = "skill_coverage";
    public static final String FEATURE_SKILL_PROFICIENCY = "skill_proficiency";
    public static final String FEATURE_EXPERIENCE_ALIGNMENT = "experience_alignment";
    public static final String FEATURE_LOCATION_ALIGNMENT = "location_alignment";
    public static final String FEATURE_KEYWORD_ALIGNMENT = "keyword_alignment";

    public static final List<String> FEATURE_NAMES = List.of(
            FEATURE_SKILL_COVERAGE,
            FEATURE_SKILL_PROFICIENCY,
            FEATURE_EXPERIENCE_ALIGNMENT,
            FEATURE_LOCATION_ALIGNMENT,
            FEATURE_KEYWORD_ALIGNMENT
    );

    private static final int MAX_CACHED_PATTERNS = 4096;
    private final ConcurrentHashMap<String, Pattern> wordBoundaryPatternCache = new ConcurrentHashMap<>();

    @Override
    public RecommendationFeatureVector extract(Job target, User subject) {
        return extract(target, subject, null, Collections.emptyList(), JobCandidateFeatureRequirements.empty());
    }

    /**
     * Extracts a feature vector using explicit User, UserProfile, and UserSkill domain instances.
     */
    public RecommendationFeatureVector extract(
            Job job,
            User candidate,
            UserProfile profile,
            List<UserSkill> skills,
            JobCandidateFeatureRequirements requirements) {
        JobCandidateFeatureExtractionResult result = extractResult(job, candidate, profile, skills, requirements);
        return result.getFeatureVector();
    }

    /**
     * Extracts a feature vector using a pre-aggregated RecommendationProfile.
     */
    public RecommendationFeatureVector extract(
            Job job,
            RecommendationProfile candidateProfile,
            JobCandidateFeatureRequirements requirements) {
        JobCandidateFeatureExtractionResult result = extractResult(job, candidateProfile, requirements);
        return result.getFeatureVector();
    }

    /**
     * Extracts a rich result object containing the feature vector, metadata, and summary.
     */
    public JobCandidateFeatureExtractionResult extractResult(
            Job job,
            User candidate,
            UserProfile profile,
            List<UserSkill> skills,
            JobCandidateFeatureRequirements requirements) {
        Objects.requireNonNull(job, "Job target cannot be null");
        Objects.requireNonNull(candidate, "Candidate user cannot be null");

        JobCandidateFeatureRequirements reqs = requirements != null ? requirements : JobCandidateFeatureRequirements.empty();

        // 1. Skill evaluation
        Map<String, Integer> candidateSkills = extractSkillsMap(skills);
        double[] skillMetrics = computeSkillMetrics(candidateSkills, reqs.getRequiredSkills());
        double skillCoverage = skillMetrics[0];
        double skillProficiency = skillMetrics[1];

        // 2. Experience evaluation
        Integer candidateYears = profile != null ? profile.getYearsOfExperience() : null;
        double experienceAlignment = computeExperienceAlignment(candidateYears, reqs.getMinimumExperience());

        // 3. Location evaluation
        String candidateLocation = profile != null ? profile.getLocation() : null;
        String jobLocation = reqs.getLocation() != null ? reqs.getLocation() : job.getLocation();
        double locationAlignment = computeLocationAlignment(jobLocation, candidateLocation);

        // 4. Keyword / Title evaluation
        String candidateText = buildCandidateText(profile);
        double keywordAlignment = computeKeywordAlignment(job, candidateText, reqs);

        // 5. Build deterministic vector
        List<Double> values = List.of(
                skillCoverage,
                skillProficiency,
                experienceAlignment,
                locationAlignment,
                keywordAlignment
        );
        RecommendationFeatureVector vector = RecommendationFeatureVector.of(FEATURE_NAMES, values);

        // Metadata & Summary
        Map<String, Object> metadata = buildMetadata(skillCoverage, skillProficiency, experienceAlignment,
                locationAlignment, keywordAlignment, reqs);
        String summary = buildSummary(skillCoverage, skillProficiency, experienceAlignment,
                locationAlignment, keywordAlignment);

        return new JobCandidateFeatureExtractionResult(
                job.getId() != null ? job.getId() : 0L,
                candidate.getId() != null ? candidate.getId() : 0L,
                vector,
                metadata,
                summary
        );
    }

    /**
     * Extracts a rich result object using a RecommendationProfile.
     */
    public JobCandidateFeatureExtractionResult extractResult(
            Job job,
            RecommendationProfile candidateProfile,
            JobCandidateFeatureRequirements requirements) {
        Objects.requireNonNull(job, "Job target cannot be null");
        Objects.requireNonNull(candidateProfile, "Candidate profile cannot be null");

        JobCandidateFeatureRequirements reqs = requirements != null ? requirements : JobCandidateFeatureRequirements.empty();

        // 1. Skill evaluation
        Map<String, Integer> candidateSkills = candidateProfile.getSkills() != null
                ? candidateProfile.getSkills()
                : Collections.emptyMap();
        double[] skillMetrics = computeSkillMetrics(candidateSkills, reqs.getRequiredSkills());
        double skillCoverage = skillMetrics[0];
        double skillProficiency = skillMetrics[1];

        // 2. Experience evaluation
        double experienceAlignment = computeExperienceAlignment(
                candidateProfile.getYearsOfExperience(), reqs.getMinimumExperience());

        // 3. Location evaluation
        String jobLocation = reqs.getLocation() != null ? reqs.getLocation() : job.getLocation();
        double locationAlignment = computeLocationAlignment(jobLocation, candidateProfile.getLocation());

        // 4. Keyword / Title evaluation
        StringBuilder sb = new StringBuilder();
        if (candidateProfile.getCurrentJobTitle() != null) sb.append(candidateProfile.getCurrentJobTitle()).append(" ");
        if (candidateProfile.getBio() != null) sb.append(candidateProfile.getBio()).append(" ");
        if (candidateProfile.getEducation() != null) sb.append(candidateProfile.getEducation()).append(" ");
        String candidateText = sb.toString();
        double keywordAlignment = computeKeywordAlignment(job, candidateText, reqs);

        // 5. Build deterministic vector
        List<Double> values = List.of(
                skillCoverage,
                skillProficiency,
                experienceAlignment,
                locationAlignment,
                keywordAlignment
        );
        RecommendationFeatureVector vector = RecommendationFeatureVector.of(FEATURE_NAMES, values);

        Map<String, Object> metadata = buildMetadata(skillCoverage, skillProficiency, experienceAlignment,
                locationAlignment, keywordAlignment, reqs);
        String summary = buildSummary(skillCoverage, skillProficiency, experienceAlignment,
                locationAlignment, keywordAlignment);

        return new JobCandidateFeatureExtractionResult(
                job.getId() != null ? job.getId() : 0L,
                candidateProfile.getUserId() != null ? candidateProfile.getUserId() : 0L,
                vector,
                metadata,
                summary
        );
    }

    private double[] computeSkillMetrics(Map<String, Integer> candidateSkills, Map<String, Integer> requiredSkills) {
        if (requiredSkills == null || requiredSkills.isEmpty()) {
            return new double[]{1.0, 1.0};
        }

        Map<String, Integer> normalizedCandidateSkills = new HashMap<>();
        if (candidateSkills != null) {
            for (Map.Entry<String, Integer> entry : candidateSkills.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    normalizedCandidateSkills.put(normalizeString(entry.getKey()), entry.getValue());
                }
            }
        }

        int totalRequired = requiredSkills.size();
        int matchedSkillsCount = 0;
        double accumulatedProficiencyContribution = 0.0;

        for (Map.Entry<String, Integer> req : requiredSkills.entrySet()) {
            String normReqName = normalizeString(req.getKey());
            int reqProf = req.getValue() != null ? Math.max(1, req.getValue()) : 1;

            Integer candProf = normalizedCandidateSkills.get(normReqName);
            if (candProf == null || candProf <= 0) {
                // missing skill contribution is 0.0
            } else {
                matchedSkillsCount++;
                if (candProf >= reqProf) {
                    accumulatedProficiencyContribution += 1.0;
                } else {
                    accumulatedProficiencyContribution += ((double) candProf / reqProf);
                }
            }
        }

        double coverage = (double) matchedSkillsCount / totalRequired;
        double proficiency = accumulatedProficiencyContribution / totalRequired;

        return new double[]{
                Math.max(0.0, Math.min(1.0, coverage)),
                Math.max(0.0, Math.min(1.0, proficiency))
        };
    }

    private double computeExperienceAlignment(Integer candidateExperience, Integer minimumExperience) {
        if (minimumExperience == null || minimumExperience <= 0) {
            return 1.0;
        }
        if (candidateExperience == null || candidateExperience <= 0) {
            return 0.0;
        }
        if (candidateExperience >= minimumExperience) {
            return 1.0;
        }
        double alignment = (double) candidateExperience / minimumExperience;
        return Math.max(0.0, Math.min(1.0, alignment));
    }

    private double computeLocationAlignment(String jobLocation, String candidateLocation) {
        String normJob = normalizeLocation(jobLocation);
        String normCand = normalizeLocation(candidateLocation);

        if (normJob == null) {
            return 1.0;
        }
        if (normCand == null) {
            return 0.0;
        }
        return normJob.equals(normCand) ? 1.0 : 0.0;
    }

    private double computeKeywordAlignment(Job job, String candidateText, JobCandidateFeatureRequirements reqs) {
        List<String> keywords = reqs.getKeywords();
        List<String> resolvedKeywords = new ArrayList<>();

        if (keywords != null && !keywords.isEmpty()) {
            resolvedKeywords.addAll(keywords);
        } else {
            // Fallback: derive keywords from known skill names present in job title & description
            List<String> fallbackKnownSkills = reqs.getFallbackKnownSkills();
            if (fallbackKnownSkills != null && !fallbackKnownSkills.isEmpty() && job != null) {
                String jobCombined = ((job.getTitle() != null ? job.getTitle() : "") + " " +
                        (job.getDescription() != null ? job.getDescription() : "")).toLowerCase(Locale.ROOT);

                for (String skillName : fallbackKnownSkills) {
                    if (skillName != null && !skillName.trim().isEmpty()) {
                        String trimmed = skillName.trim();
                        Pattern p = getWordBoundaryPattern(trimmed.toLowerCase(Locale.ROOT));
                        if (p.matcher(jobCombined).find()) {
                            resolvedKeywords.add(trimmed);
                        }
                    }
                }
            }
        }

        if (resolvedKeywords.isEmpty()) {
            return 1.0;
        }

        String candTextLower = candidateText != null ? candidateText.toLowerCase(Locale.ROOT) : "";
        int matchedCount = 0;
        for (String kw : resolvedKeywords) {
            Pattern p = getWordBoundaryPattern(kw.trim().toLowerCase(Locale.ROOT));
            if (p.matcher(candTextLower).find()) {
                matchedCount++;
            }
        }

        double alignment = (double) matchedCount / resolvedKeywords.size();
        return Math.max(0.0, Math.min(1.0, alignment));
    }

    private Pattern getWordBoundaryPattern(String lowerKeyword) {
        Pattern cached = wordBoundaryPatternCache.get(lowerKeyword);
        if (cached != null) {
            return cached;
        }
        Pattern compiled = Pattern.compile("\\b" + Pattern.quote(lowerKeyword) + "\\b");
        if (wordBoundaryPatternCache.size() < MAX_CACHED_PATTERNS) {
            Pattern existing = wordBoundaryPatternCache.putIfAbsent(lowerKeyword, compiled);
            if (existing != null) {
                return existing;
            }
        }
        return compiled;
    }

    private Map<String, Integer> extractSkillsMap(List<UserSkill> skills) {
        Map<String, Integer> map = new HashMap<>();
        if (skills != null) {
            for (UserSkill us : skills) {
                if (us != null && us.getSkill() != null && us.getSkill().getName() != null) {
                    map.put(us.getSkill().getName(), us.getProficiency());
                }
            }
        }
        return map;
    }

    private String buildCandidateText(UserProfile profile) {
        if (profile == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (profile.getCurrentJobTitle() != null) sb.append(profile.getCurrentJobTitle()).append(" ");
        if (profile.getBio() != null) sb.append(profile.getBio()).append(" ");
        if (profile.getEducation() != null) sb.append(profile.getEducation()).append(" ");
        return sb.toString();
    }

    private String normalizeString(String input) {
        if (input == null) return "";
        return input.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private String normalizeLocation(String loc) {
        if (loc == null || loc.trim().isEmpty()) {
            return null;
        }
        return loc.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private Map<String, Object> buildMetadata(
            double skillCoverage,
            double skillProficiency,
            double experienceAlignment,
            double locationAlignment,
            double keywordAlignment,
            JobCandidateFeatureRequirements reqs) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("skillCoverage", skillCoverage);
        map.put("skillProficiency", skillProficiency);
        map.put("experienceAlignment", experienceAlignment);
        map.put("locationAlignment", locationAlignment);
        map.put("keywordAlignment", keywordAlignment);
        map.put("requiredSkillsCount", reqs.getRequiredSkills().size());
        map.put("hasExperienceRequirement", reqs.getMinimumExperience() != null && reqs.getMinimumExperience() > 0);
        map.put("hasLocationRequirement", reqs.getLocation() != null);
        map.put("hasExplicitKeywords", !reqs.getKeywords().isEmpty());
        return map;
    }

    private String buildSummary(
            double skillCoverage,
            double skillProficiency,
            double experienceAlignment,
            double locationAlignment,
            double keywordAlignment) {
        return String.format(Locale.ROOT,
                "Skills: coverage=%.2f, proficiency=%.2f; Exp: %.2f; Loc: %.2f; Keywords: %.2f",
                skillCoverage, skillProficiency, experienceAlignment, locationAlignment, keywordAlignment);
    }
}
