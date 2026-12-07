package com.taskmatch.recommendation;

import com.taskmatch.job.Job;
import com.taskmatch.skill.Skill;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/**
 * Shared, deterministic scoring component for evaluating candidate-job qualification alignment.
 * Encapsulates the bounded 70% skill coverage + 30% experience alignment scoring formula,
 * explanation generator, and skill requirement resolution used across both recruiter-facing
 * and candidate-facing recommendation workflows.
 */
@Service
public class CandidateJobScoringService {

    public static final double SKILL_WEIGHT = 0.70;
    public static final double EXPERIENCE_WEIGHT = 0.30;
    private static final int MAX_CACHED_PATTERNS = 4096;

    // Bounded, thread-safe cache of stateless compiled token-boundary patterns keyed by normalized skill name.
    // Contains only catalog skill regex patterns — never user-specific profiles or recommendation results.
    private final ConcurrentHashMap<String, Pattern> tokenBoundaryPatternCache = new ConcurrentHashMap<>();
    private final AtomicLong patternCompileCount = new AtomicLong(0L);

    public static final class CompiledSkillPattern {
        private final String skillName;
        private final String lowerSkill;
        private final Pattern pattern;

        public CompiledSkillPattern(String skillName, String lowerSkill, Pattern pattern) {
            this.skillName = skillName;
            this.lowerSkill = lowerSkill;
            this.pattern = pattern;
        }

        public String getSkillName() {
            return skillName;
        }

        public String getLowerSkill() {
            return lowerSkill;
        }

        public Pattern getPattern() {
            return pattern;
        }
    }

    public static class SkillRequirement {
        private final String name;
        private final int minProficiency;

        public SkillRequirement(String name, int minProficiency) {
            this.name = name;
            this.minProficiency = minProficiency;
        }

        public String getName() {
            return name;
        }

        public int getMinProficiency() {
            return minProficiency;
        }
    }

    public static class SkillMatchResult {
        private final double score;
        private final String coverage;
        private final List<String> matchedSkills;
        private final List<String> missingSkills;
        private final List<String> deficientSkills;

        public SkillMatchResult(double score, String coverage, List<String> matchedSkills, List<String> missingSkills, List<String> deficientSkills) {
            this.score = score;
            this.coverage = coverage;
            this.matchedSkills = matchedSkills != null ? Collections.unmodifiableList(matchedSkills) : Collections.emptyList();
            this.missingSkills = missingSkills != null ? Collections.unmodifiableList(missingSkills) : Collections.emptyList();
            this.deficientSkills = deficientSkills != null ? Collections.unmodifiableList(deficientSkills) : Collections.emptyList();
        }

        public double getScore() {
            return score;
        }

        public String getCoverage() {
            return coverage;
        }

        public List<String> getMatchedSkills() {
            return matchedSkills;
        }

        public List<String> getMissingSkills() {
            return missingSkills;
        }

        public List<String> getDeficientSkills() {
            return deficientSkills;
        }
    }

    public static class ExperienceMatchResult {
        private final double score;
        private final int candidateYears;
        private final boolean satisfied;

        public ExperienceMatchResult(double score, int candidateYears, boolean satisfied) {
            this.score = score;
            this.candidateYears = candidateYears;
            this.satisfied = satisfied;
        }

        public double getScore() {
            return score;
        }

        public int getCandidateYears() {
            return candidateYears;
        }

        public boolean isSatisfied() {
            return satisfied;
        }
    }

    public static class MatchEvaluation {
        private final double score;
        private final String explanation;
        private final SkillMatchResult skillResult;
        private final ExperienceMatchResult expResult;
        private final boolean hasSkills;
        private final boolean hasExp;

        public MatchEvaluation(double score, String explanation, SkillMatchResult skillResult, ExperienceMatchResult expResult, boolean hasSkills, boolean hasExp) {
            this.score = score;
            this.explanation = explanation;
            this.skillResult = skillResult;
            this.expResult = expResult;
            this.hasSkills = hasSkills;
            this.hasExp = hasExp;
        }

        public double getScore() {
            return score;
        }

        public String getExplanation() {
            return explanation;
        }

        public SkillMatchResult getSkillResult() {
            return skillResult;
        }

        public ExperienceMatchResult getExpResult() {
            return expResult;
        }

        public boolean hasSkills() {
            return hasSkills;
        }

        public boolean hasExp() {
            return hasExp;
        }
    }

    /**
     * Evaluates a candidate against structured skill requirements and minimum experience.
     */
    public MatchEvaluation evaluateMatch(
            RecommendationProfile candidate,
            Map<String, SkillRequirement> requiredSkills,
            Integer minExperience) {

        SkillMatchResult skillResult = evaluateSkillMatch(candidate, requiredSkills);
        ExperienceMatchResult expResult = evaluateExperienceMatch(candidate, minExperience);

        double overallScore;
        boolean hasSkills = requiredSkills != null && !requiredSkills.isEmpty();
        boolean hasExp = minExperience != null && minExperience > 0;

        if (hasSkills && hasExp) {
            overallScore = (skillResult.getScore() * SKILL_WEIGHT) + (expResult.getScore() * EXPERIENCE_WEIGHT);
        } else if (hasSkills) {
            overallScore = skillResult.getScore();
        } else if (hasExp) {
            overallScore = expResult.getScore();
        } else {
            // No specific skill or experience criteria specified
            overallScore = 100.0;
        }

        // Bounded [0.0, 100.0], rounded to 1 decimal place
        overallScore = Math.max(0.0, Math.min(100.0, overallScore));
        double boundedScore = Math.round(overallScore * 10.0) / 10.0;

        String explanation = buildExplanation(skillResult, expResult, hasSkills, hasExp);

        return new MatchEvaluation(
                boundedScore,
                explanation,
                skillResult,
                expResult,
                hasSkills,
                hasExp
        );
    }

    /**
     * Evaluates candidate skills against required skills, granting partial credit for deficient skills.
     */
    public SkillMatchResult evaluateSkillMatch(
            RecommendationProfile candidate,
            Map<String, SkillRequirement> requiredSkills) {

        if (requiredSkills == null || requiredSkills.isEmpty()) {
            return new SkillMatchResult(100.0, "COMPLETE", Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
        }

        Map<String, Integer> candidateSkills = (candidate != null && candidate.getSkills() != null)
                ? candidate.getSkills()
                : Collections.emptyMap();

        Map<String, Integer> normalizedCandidateSkills = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : candidateSkills.entrySet()) {
            if (entry.getKey() != null) {
                normalizedCandidateSkills.put(entry.getKey().toLowerCase(Locale.ROOT).trim(), entry.getValue() != null ? entry.getValue() : 1);
            }
        }

        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        List<String> deficient = new ArrayList<>();
        double accumulatedProficiencyScore = 0.0;

        for (SkillRequirement req : requiredSkills.values()) {
            String lowerName = req.getName().toLowerCase(Locale.ROOT).trim();
            Integer candProf = normalizedCandidateSkills.get(lowerName);

            if (candProf == null) {
                missing.add(req.getName());
            } else if (candProf >= req.getMinProficiency()) {
                matched.add(req.getName());
                accumulatedProficiencyScore += 1.0;
            } else {
                deficient.add(req.getName() + " (" + candProf + "/" + req.getMinProficiency() + ")");
                accumulatedProficiencyScore += ((double) candProf / req.getMinProficiency());
            }
        }

        double rawSkillScore = (accumulatedProficiencyScore / requiredSkills.size()) * 100.0;
        double score = Math.max(0.0, Math.min(100.0, rawSkillScore));

        String coverage;
        if (matched.size() == requiredSkills.size()) {
            coverage = "COMPLETE";
        } else if (matched.isEmpty() && deficient.isEmpty()) {
            coverage = "NONE";
        } else {
            coverage = "PARTIAL";
        }

        return new SkillMatchResult(score, coverage, matched, missing, deficient);
    }

    /**
     * Evaluates candidate experience against required minimum years.
     */
    public ExperienceMatchResult evaluateExperienceMatch(
            RecommendationProfile candidate,
            Integer minExperience) {

        if (minExperience == null || minExperience <= 0) {
            int candidateYears = (candidate != null && candidate.getYearsOfExperience() != null)
                    ? candidate.getYearsOfExperience() : 0;
            return new ExperienceMatchResult(100.0, candidateYears, true);
        }

        int candidateYears = (candidate != null && candidate.getYearsOfExperience() != null)
                ? candidate.getYearsOfExperience() : 0;

        if (candidateYears >= minExperience) {
            return new ExperienceMatchResult(100.0, candidateYears, true);
        }

        if (candidateYears <= 0) {
            return new ExperienceMatchResult(0.0, 0, false);
        }

        double rawExpScore = ((double) candidateYears / minExperience) * 100.0;
        double score = Math.max(0.0, Math.min(100.0, rawExpScore));
        return new ExperienceMatchResult(score, candidateYears, false);
    }

    /**
     * Constructs a human-readable explanation string detailing qualification match.
     */
    public String buildExplanation(
            SkillMatchResult skillResult,
            ExperienceMatchResult expResult,
            boolean hasSkills,
            boolean hasExp) {

        List<String> parts = new ArrayList<>();

        if (hasSkills && skillResult != null) {
            if ("COMPLETE".equals(skillResult.getCoverage())) {
                parts.add("All " + skillResult.getMatchedSkills().size() + " required skills matched");
            } else {
                parts.add("Matched " + skillResult.getMatchedSkills().size() + " skills");
                if (!skillResult.getMissingSkills().isEmpty()) {
                    parts.add("Missing: " + String.join(", ", skillResult.getMissingSkills()));
                }
                if (!skillResult.getDeficientSkills().isEmpty()) {
                    parts.add("Deficient: " + String.join(", ", skillResult.getDeficientSkills()));
                }
            }
        }

        if (hasExp && expResult != null) {
            if (expResult.isSatisfied()) {
                parts.add("Experience requirement satisfied (" + expResult.getCandidateYears() + " years)");
            } else {
                parts.add("Below required experience (" + expResult.getCandidateYears() + " years)");
            }
        }

        if (parts.isEmpty()) {
            return "No specific job requirements specified";
        }

        return String.join("; ", parts);
    }

    /**
     * Constructs an accurate, grammatically clear explanation for candidate-facing job recommendations.
     */
    public String buildCandidateExplanation(
            SkillMatchResult skillResult,
            ExperienceMatchResult expResult,
            boolean hasSkills,
            boolean hasExp,
            int totalRequiredSkills) {

        if (!hasSkills && !hasExp) {
            return "No recognized skill or experience requirements are available to calculate a match.";
        }

        List<String> parts = new ArrayList<>();

        if (hasSkills && skillResult != null) {
            int matchedCount = skillResult.getMatchedSkills().size();
            String noun = totalRequiredSkills == 1 ? "skill" : "skills";
            parts.add("Matched " + matchedCount + " of " + totalRequiredSkills + " required " + noun + ".");

            if (!skillResult.getMissingSkills().isEmpty()) {
                parts.add("Missing: " + String.join(", ", skillResult.getMissingSkills()) + ".");
            }
            if (!skillResult.getDeficientSkills().isEmpty()) {
                parts.add("Below required proficiency: " + String.join(", ", skillResult.getDeficientSkills()) + ".");
            }
        }

        if (hasExp && expResult != null) {
            int years = expResult.getCandidateYears();
            String yearNoun = years == 1 ? "year" : "years";
            if (expResult.isSatisfied()) {
                parts.add("Experience requirement satisfied (" + years + " " + yearNoun + ").");
            } else {
                parts.add("Below required experience (" + years + " " + yearNoun + ").");
            }
        }

        return String.join(" ", parts);
    }

    /**
     * Normalizes the skill catalog once and returns precompiled punctuation-aware regex patterns
     * for reuse across multiple jobs in a single recommendation pass.
     */
    public List<CompiledSkillPattern> compileSkillPatterns(List<Skill> knownSkills) {
        if (knownSkills == null || knownSkills.isEmpty()) {
            return Collections.emptyList();
        }
        List<CompiledSkillPattern> compiled = new ArrayList<>(knownSkills.size());
        for (Skill skill : knownSkills) {
            if (skill != null && skill.getName() != null && !skill.getName().isBlank()) {
                String skillName = skill.getName().trim();
                String lowerSkill = skillName.toLowerCase(Locale.ROOT);
                Pattern pattern = getOrCompileTokenBoundaryPattern(lowerSkill);
                compiled.add(new CompiledSkillPattern(skillName, lowerSkill, pattern));
            }
        }
        return Collections.unmodifiableList(compiled);
    }

    /**
     * Extracts skill requirements from a Job's title and description using precompiled catalog patterns.
     * Preserves identical matching order and punctuation-aware token boundaries with zero per-job regex compilation.
     */
    public Map<String, SkillRequirement> resolveRequiredSkillsFromCompiledPatterns(
            Job job,
            List<CompiledSkillPattern> compiledPatterns) {
        Map<String, SkillRequirement> required = new LinkedHashMap<>();
        if (job == null || compiledPatterns == null || compiledPatterns.isEmpty()) {
            return required;
        }

        String combinedText = buildCombinedJobText(job);
        for (CompiledSkillPattern entry : compiledPatterns) {
            if (entry.getPattern().matcher(combinedText).find()) {
                required.put(entry.getLowerSkill(), new SkillRequirement(entry.getSkillName(), 1));
            }
        }
        return required;
    }

    /**
     * Extracts skill requirements from a Job's title and description using a preloaded list of known skills.
     * Supports punctuation-containing skills (e.g., C++, C#, .NET, Node.js) with token-boundary matching
     * and guarantees 0 database queries during per-job evaluation.
     */
    public Map<String, SkillRequirement> resolveRequiredSkillsFromJobAndCatalog(Job job, List<Skill> knownSkills) {
        Map<String, SkillRequirement> required = new LinkedHashMap<>();
        if (job == null || knownSkills == null || knownSkills.isEmpty()) {
            return required;
        }

        String combinedText = buildCombinedJobText(job);

        for (Skill skill : knownSkills) {
            if (skill != null && skill.getName() != null && !skill.getName().isBlank()) {
                String skillName = skill.getName().trim();
                String lowerSkill = skillName.toLowerCase(Locale.ROOT);
                Pattern pattern = getOrCompileTokenBoundaryPattern(lowerSkill);
                if (pattern.matcher(combinedText).find()) {
                    required.put(lowerSkill, new SkillRequirement(skillName, 1));
                }
            }
        }
        return required;
    }

    long getPatternCompileCount() {
        return patternCompileCount.get();
    }

    void resetPatternCompileCount() {
        patternCompileCount.set(0L);
    }

    private String buildCombinedJobText(Job job) {
        return ((job.getTitle() != null ? job.getTitle() : "") + " "
                + (job.getDescription() != null ? job.getDescription() : "")).toLowerCase(Locale.ROOT);
    }

    private Pattern getOrCompileTokenBoundaryPattern(String lowerSkill) {
        Pattern cached = tokenBoundaryPatternCache.get(lowerSkill);
        if (cached != null) {
            return cached;
        }
        Pattern compiled = compileTokenBoundaryPattern(lowerSkill);
        if (tokenBoundaryPatternCache.size() < MAX_CACHED_PATTERNS) {
            Pattern existing = tokenBoundaryPatternCache.putIfAbsent(lowerSkill, compiled);
            if (existing != null) {
                return existing;
            }
        }
        return compiled;
    }

    private Pattern compileTokenBoundaryPattern(String lowerSkill) {
        patternCompileCount.incrementAndGet();
        return Pattern.compile(
                "(?<![a-zA-Z0-9_+#.])" + Pattern.quote(lowerSkill) + "(?![a-zA-Z0-9_+#]|\\.[a-zA-Z0-9_])"
        );
    }

    /**
     * Resolves required skills from recommendation request attributes, with fallback to pattern matching against known skills.
     */
    public Map<String, SkillRequirement> resolveRequiredSkills(Job job, RecommendationRequest request, List<Skill> fallbackKnownSkills) {
        Map<String, SkillRequirement> required = new LinkedHashMap<>();

        if (request != null && request.getAttributes() != null) {
            Object reqSkillsObj = request.getAttributes().get("requiredSkills");
            if (reqSkillsObj == null) {
                reqSkillsObj = request.getAttributes().get("skills");
            }

            if (reqSkillsObj instanceof Map<?, ?> map) {
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    if (entry.getKey() != null) {
                        String name = entry.getKey().toString().trim();
                        if (!name.isEmpty()) {
                            int prof = 1;
                            if (entry.getValue() instanceof Number num) {
                                prof = Math.max(1, Math.min(5, num.intValue()));
                            }
                            required.put(name.toLowerCase(Locale.ROOT), new SkillRequirement(name, prof));
                        }
                    }
                }
                return required;
            }

            if (reqSkillsObj instanceof Iterable<?> iterable) {
                for (Object item : iterable) {
                    if (item != null) {
                        parseSkillItem(item.toString(), required);
                    }
                }
                return required;
            }

            if (reqSkillsObj instanceof String str && !str.isBlank()) {
                for (String part : str.split(",")) {
                    parseSkillItem(part, required);
                }
                return required;
            }
        }

        // Fallback: inspect known skills in database against job title & description
        return resolveRequiredSkillsFromJobAndCatalog(job, fallbackKnownSkills);
    }

    public void parseSkillItem(String item, Map<String, SkillRequirement> target) {
        String trimmed = item.trim();
        if (trimmed.isEmpty()) {
            return;
        }
        if (trimmed.contains(":")) {
            String[] parts = trimmed.split(":", 2);
            String name = parts[0].trim();
            int prof = 1;
            try {
                prof = Math.max(1, Math.min(5, Integer.parseInt(parts[1].trim())));
            } catch (NumberFormatException ignored) {
            }
            if (!name.isEmpty()) {
                target.put(name.toLowerCase(Locale.ROOT), new SkillRequirement(name, prof));
            }
        } else {
            target.put(trimmed.toLowerCase(Locale.ROOT), new SkillRequirement(trimmed, 1));
        }
    }

    public Integer resolveMinExperience(RecommendationRequest request) {
        if (request == null || request.getAttributes() == null) {
            return null;
        }
        Object expObj = request.getAttributes().get("minExperience");
        if (expObj == null) {
            expObj = request.getAttributes().get("requiredExperience");
        }

        if (expObj instanceof Number num) {
            return Math.max(0, num.intValue());
        }
        if (expObj instanceof String str && !str.isBlank()) {
            try {
                return Math.max(0, Integer.parseInt(str.trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }
}
