package com.taskmatch.recommendation;

import com.taskmatch.entity.Role;
import com.taskmatch.job.EmploymentType;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.job.JobStatus;
import com.taskmatch.skill.Skill;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CandidateJobScoringServiceTest {

    private CandidateJobScoringService scoringService;

    @BeforeEach
    void setUp() {
        scoringService = new CandidateJobScoringService();
    }

    private RecommendationProfile createCandidate(Long id, Integer yearsExp, Map<String, Integer> skills) {
        RecommendationProfile profile = new RecommendationProfile(id, "cand" + id + "@test.com", Role.CANDIDATE);
        profile.setFirstName("First" + id);
        profile.setLastName("Last" + id);
        profile.setYearsOfExperience(yearsExp);
        if (skills != null) {
            profile.setSkills(skills);
        }
        return profile;
    }

    @Nested
    @DisplayName("Skill Matching Tests")
    class SkillMatchingTests {

        @Test
        @DisplayName("Complete skill match yields 100% score and COMPLETE coverage")
        void completeSkillMatch() {
            RecommendationProfile candidate = createCandidate(1L, 3, Map.of("Java", 3, "Spring Boot", 2));
            Map<String, CandidateJobScoringService.SkillRequirement> requiredSkills = Map.of(
                    "java", new CandidateJobScoringService.SkillRequirement("Java", 3),
                    "spring boot", new CandidateJobScoringService.SkillRequirement("Spring Boot", 2)
            );

            CandidateJobScoringService.SkillMatchResult result = scoringService.evaluateSkillMatch(candidate, requiredSkills);

            assertThat(result.getScore()).isEqualTo(100.0);
            assertThat(result.getCoverage()).isEqualTo("COMPLETE");
            assertThat(result.getMatchedSkills()).containsExactlyInAnyOrder("Java", "Spring Boot");
            assertThat(result.getMissingSkills()).isEmpty();
            assertThat(result.getDeficientSkills()).isEmpty();
        }

        @Test
        @DisplayName("Partial skill match with deficient and missing skills calculates proportional proficiency credit")
        void partialSkillMatchWithDeficientAndMissing() {
            // Java req 4, cand has 2 -> credit 2/4 = 0.5. Docker req 2, cand missing -> credit 0.0.
            // Raw score: (0.5 + 0.0) / 2 * 100 = 25.0%
            RecommendationProfile candidate = createCandidate(2L, 2, Map.of("Java", 2));
            Map<String, CandidateJobScoringService.SkillRequirement> requiredSkills = Map.of(
                    "java", new CandidateJobScoringService.SkillRequirement("Java", 4),
                    "docker", new CandidateJobScoringService.SkillRequirement("Docker", 2)
            );

            CandidateJobScoringService.SkillMatchResult result = scoringService.evaluateSkillMatch(candidate, requiredSkills);

            assertThat(result.getScore()).isEqualTo(25.0);
            assertThat(result.getCoverage()).isEqualTo("PARTIAL");
            assertThat(result.getMatchedSkills()).isEmpty();
            assertThat(result.getMissingSkills()).containsExactly("Docker");
            assertThat(result.getDeficientSkills()).containsExactly("Java (2/4)");
        }

        @Test
        @DisplayName("No required skills yields 100% score and COMPLETE coverage")
        void noRequiredSkills() {
            RecommendationProfile candidate = createCandidate(3L, 2, Map.of("Python", 3));

            CandidateJobScoringService.SkillMatchResult result = scoringService.evaluateSkillMatch(candidate, Map.of());

            assertThat(result.getScore()).isEqualTo(100.0);
            assertThat(result.getCoverage()).isEqualTo("COMPLETE");
            assertThat(result.getMatchedSkills()).isEmpty();
        }

        @Test
        @DisplayName("Candidate with no skills matching required skills yields 0% score and NONE coverage")
        void candidateWithNoMatchingSkills() {
            RecommendationProfile candidate = createCandidate(4L, 2, Map.of());
            Map<String, CandidateJobScoringService.SkillRequirement> requiredSkills = Map.of(
                    "java", new CandidateJobScoringService.SkillRequirement("Java", 2)
            );

            CandidateJobScoringService.SkillMatchResult result = scoringService.evaluateSkillMatch(candidate, requiredSkills);

            assertThat(result.getScore()).isEqualTo(0.0);
            assertThat(result.getCoverage()).isEqualTo("NONE");
            assertThat(result.getMissingSkills()).containsExactly("Java");
        }

        @Test
        @DisplayName("Candidate proficiency equal to required proficiency receives full credit (1.0)")
        void proficiencyEqualToRequiredReceivesFullCredit() {
            RecommendationProfile candidate = createCandidate(5L, 3, Map.of("Java", 3));
            Map<String, CandidateJobScoringService.SkillRequirement> requiredSkills = Map.of(
                    "java", new CandidateJobScoringService.SkillRequirement("Java", 3)
            );

            CandidateJobScoringService.SkillMatchResult result = scoringService.evaluateSkillMatch(candidate, requiredSkills);

            assertThat(result.getScore()).isEqualTo(100.0);
            assertThat(result.getCoverage()).isEqualTo("COMPLETE");
            assertThat(result.getMatchedSkills()).containsExactly("Java");
            assertThat(result.getDeficientSkills()).isEmpty();
            assertThat(result.getMissingSkills()).isEmpty();
        }

        @Test
        @DisplayName("Candidate proficiency above required proficiency receives full credit (capped at 1.0, bounded at 100.0)")
        void proficiencyAboveRequiredReceivesFullCredit() {
            RecommendationProfile candidate = createCandidate(6L, 5, Map.of("Java", 5));
            Map<String, CandidateJobScoringService.SkillRequirement> requiredSkills = Map.of(
                    "java", new CandidateJobScoringService.SkillRequirement("Java", 2)
            );

            CandidateJobScoringService.SkillMatchResult result = scoringService.evaluateSkillMatch(candidate, requiredSkills);

            assertThat(result.getScore()).isEqualTo(100.0);
            assertThat(result.getCoverage()).isEqualTo("COMPLETE");
            assertThat(result.getMatchedSkills()).containsExactly("Java");
            assertThat(result.getDeficientSkills()).isEmpty();
            assertThat(result.getMissingSkills()).isEmpty();
        }

        @Test
        @DisplayName("Candidate proficiency below required proficiency receives proportional partial credit (cand/req)")
        void proficiencyBelowRequiredReceivesProportionalCredit() {
            Map<String, CandidateJobScoringService.SkillRequirement> requiredSkills = Map.of(
                    "java", new CandidateJobScoringService.SkillRequirement("Java", 4)
            );

            // Level 1 out of 4 -> 1/4 = 0.25 -> 25.0%
            RecommendationProfile cand1 = createCandidate(7L, 1, Map.of("Java", 1));
            CandidateJobScoringService.SkillMatchResult res1 = scoringService.evaluateSkillMatch(cand1, requiredSkills);
            assertThat(res1.getScore()).isEqualTo(25.0);
            assertThat(res1.getDeficientSkills()).containsExactly("Java (1/4)");

            // Level 2 out of 4 -> 2/4 = 0.50 -> 50.0%
            RecommendationProfile cand2 = createCandidate(8L, 2, Map.of("Java", 2));
            CandidateJobScoringService.SkillMatchResult res2 = scoringService.evaluateSkillMatch(cand2, requiredSkills);
            assertThat(res2.getScore()).isEqualTo(50.0);
            assertThat(res2.getDeficientSkills()).containsExactly("Java (2/4)");

            // Level 3 out of 4 -> 3/4 = 0.75 -> 75.0%
            RecommendationProfile cand3 = createCandidate(9L, 3, Map.of("Java", 3));
            CandidateJobScoringService.SkillMatchResult res3 = scoringService.evaluateSkillMatch(cand3, requiredSkills);
            assertThat(res3.getScore()).isEqualTo(75.0);
            assertThat(res3.getDeficientSkills()).containsExactly("Java (3/4)");
        }

        @Test
        @DisplayName("Missing skills receive zero credit")
        void missingSkillsReceiveZeroCredit() {
            Map<String, CandidateJobScoringService.SkillRequirement> requiredSkills = Map.of(
                    "java", new CandidateJobScoringService.SkillRequirement("Java", 3),
                    "docker", new CandidateJobScoringService.SkillRequirement("Docker", 2)
            );

            // Candidate has Java (3/3 = 1.0), Docker is missing (0.0) -> (1.0 + 0.0) / 2 * 100 = 50.0%
            RecommendationProfile candidate = createCandidate(10L, 2, Map.of("Java", 3));
            CandidateJobScoringService.SkillMatchResult result = scoringService.evaluateSkillMatch(candidate, requiredSkills);

            assertThat(result.getScore()).isEqualTo(50.0);
            assertThat(result.getMatchedSkills()).containsExactly("Java");
            assertThat(result.getMissingSkills()).containsExactly("Docker");

            // Candidate missing both skills -> 0.0%
            RecommendationProfile candidateNoSkills = createCandidate(11L, 2, Map.of());
            CandidateJobScoringService.SkillMatchResult resultNoSkills = scoringService.evaluateSkillMatch(candidateNoSkills, requiredSkills);

            assertThat(resultNoSkills.getScore()).isEqualTo(0.0);
            assertThat(resultNoSkills.getMissingSkills()).containsExactlyInAnyOrder("Java", "Docker");
        }
    }

    @Nested
    @DisplayName("Experience Matching Tests")
    class ExperienceMatchingTests {

        @Test
        @DisplayName("Candidate meeting or exceeding min experience receives 100% score and satisfied true")
        void experienceSatisfied() {
            RecommendationProfile candidate = createCandidate(10L, 5, Map.of());

            CandidateJobScoringService.ExperienceMatchResult result = scoringService.evaluateExperienceMatch(candidate, 3);

            assertThat(result.getScore()).isEqualTo(100.0);
            assertThat(result.isSatisfied()).isTrue();
            assertThat(result.getCandidateYears()).isEqualTo(5);
        }

        @Test
        @DisplayName("Candidate with partial experience receives proportional score and satisfied false")
        void experiencePartial() {
            RecommendationProfile candidate = createCandidate(11L, 2, Map.of());

            CandidateJobScoringService.ExperienceMatchResult result = scoringService.evaluateExperienceMatch(candidate, 4);

            assertThat(result.getScore()).isEqualTo(50.0);
            assertThat(result.isSatisfied()).isFalse();
            assertThat(result.getCandidateYears()).isEqualTo(2);
        }

        @Test
        @DisplayName("Candidate with 0 experience receives 0% score and satisfied false")
        void experienceZero() {
            RecommendationProfile candidate = createCandidate(12L, 0, Map.of());

            CandidateJobScoringService.ExperienceMatchResult result = scoringService.evaluateExperienceMatch(candidate, 3);

            assertThat(result.getScore()).isEqualTo(0.0);
            assertThat(result.isSatisfied()).isFalse();
        }

        @Test
        @DisplayName("No required experience yields 100% score and satisfied true")
        void noRequiredExperience() {
            RecommendationProfile candidate = createCandidate(13L, 2, Map.of());

            CandidateJobScoringService.ExperienceMatchResult result = scoringService.evaluateExperienceMatch(candidate, null);

            assertThat(result.getScore()).isEqualTo(100.0);
            assertThat(result.isSatisfied()).isTrue();
        }

        @Test
        @DisplayName("Candidate experience exceeding requirement receives full credit (100.0%) and satisfied true")
        void candidateExperienceExceedingRequirementReceivesFullCredit() {
            RecommendationProfile candidate = createCandidate(14L, 7, Map.of());

            CandidateJobScoringService.ExperienceMatchResult result = scoringService.evaluateExperienceMatch(candidate, 3);

            assertThat(result.getScore()).isEqualTo(100.0);
            assertThat(result.isSatisfied()).isTrue();
            assertThat(result.getCandidateYears()).isEqualTo(7);
        }

        @Test
        @DisplayName("Candidate with null experience receives 0% score and satisfied false when requirement is positive")
        void candidateWithNullExperienceReceivesZeroWithPositiveRequirement() {
            RecommendationProfile candidate = createCandidate(15L, null, Map.of());

            CandidateJobScoringService.ExperienceMatchResult result = scoringService.evaluateExperienceMatch(candidate, 3);

            assertThat(result.getScore()).isEqualTo(0.0);
            assertThat(result.isSatisfied()).isFalse();
            assertThat(result.getCandidateYears()).isEqualTo(0);
        }

        @Test
        @DisplayName("Candidate with 0 experience and 0 required experience receives 100% score and satisfied true")
        void candidateWithZeroRequiredExperienceReceivesFullCredit() {
            RecommendationProfile candidate = createCandidate(16L, 0, Map.of());

            CandidateJobScoringService.ExperienceMatchResult result = scoringService.evaluateExperienceMatch(candidate, 0);

            assertThat(result.getScore()).isEqualTo(100.0);
            assertThat(result.isSatisfied()).isTrue();
            assertThat(result.getCandidateYears()).isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("Combined Overall Scoring Tests")
    class CombinedScoringTests {

        @Test
        @DisplayName("Combined scoring applies 70% skill and 30% experience weighting with 1-decimal rounding")
        void combinedScoringWeighting() {
            // Candidate: skill 100%, experience 50% (2/4 years)
            // Expected: 100 * 0.70 + 50 * 0.30 = 70.0 + 15.0 = 85.0
            RecommendationProfile candidate = createCandidate(20L, 2, Map.of("Java", 3));
            Map<String, CandidateJobScoringService.SkillRequirement> requiredSkills = Map.of(
                    "java", new CandidateJobScoringService.SkillRequirement("Java", 3)
            );

            CandidateJobScoringService.MatchEvaluation eval = scoringService.evaluateMatch(candidate, requiredSkills, 4);

            assertThat(eval.getScore()).isEqualTo(85.0);
            assertThat(eval.hasSkills()).isTrue();
            assertThat(eval.hasExp()).isTrue();
            assertThat(eval.getExplanation()).contains("All 1 required skills matched")
                    .contains("Below required experience (2 years)");
        }

        @Test
        @DisplayName("Only skills specified normalizes skill score to 100% weight")
        void onlySkillsSpecified() {
            RecommendationProfile candidate = createCandidate(21L, 0, Map.of("Java", 3));
            Map<String, CandidateJobScoringService.SkillRequirement> requiredSkills = Map.of(
                    "java", new CandidateJobScoringService.SkillRequirement("Java", 3)
            );

            CandidateJobScoringService.MatchEvaluation eval = scoringService.evaluateMatch(candidate, requiredSkills, null);

            assertThat(eval.getScore()).isEqualTo(100.0);
            assertThat(eval.hasSkills()).isTrue();
            assertThat(eval.hasExp()).isFalse();
        }

        @Test
        @DisplayName("Only experience specified normalizes experience score to 100% weight")
        void onlyExperienceSpecified() {
            RecommendationProfile candidate = createCandidate(22L, 3, Map.of());

            CandidateJobScoringService.MatchEvaluation eval = scoringService.evaluateMatch(candidate, Map.of(), 5);

            // 3/5 = 60.0%
            assertThat(eval.getScore()).isEqualTo(60.0);
            assertThat(eval.hasSkills()).isFalse();
            assertThat(eval.hasExp()).isTrue();
        }

        @Test
        @DisplayName("Neither skill nor experience specified defaults to 100.0%")
        void neitherSpecified() {
            RecommendationProfile candidate = createCandidate(23L, 0, Map.of());

            CandidateJobScoringService.MatchEvaluation eval = scoringService.evaluateMatch(candidate, Map.of(), null);

            assertThat(eval.getScore()).isEqualTo(100.0);
            assertThat(eval.hasSkills()).isFalse();
            assertThat(eval.hasExp()).isFalse();
            assertThat(eval.getExplanation()).isEqualTo("No specific job requirements specified");
        }
    }

    @Nested
    @DisplayName("Catalog Pattern Matching Tests")
    class CatalogPatternMatchingTests {

        @Test
        @DisplayName("Regex word-boundary pattern extracts skills from title and description safely")
        void regexWordBoundarySkillExtraction() {
            Job job = new Job("Senior Java Backend Engineer", "We need an engineer proficient in Spring Boot and Docker.", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN);

            List<Skill> catalog = List.of(
                    new Skill("Java"),
                    new Skill("Spring Boot"),
                    new Skill("Docker"),
                    new Skill("Python")
            );

            Map<String, CandidateJobScoringService.SkillRequirement> extracted =
                    scoringService.resolveRequiredSkillsFromJobAndCatalog(job, catalog);

            assertThat(extracted.keySet()).containsExactlyInAnyOrder("java", "spring boot", "docker");
            assertThat(extracted.get("java").getMinProficiency()).isEqualTo(1);
        }

        @Test
        @DisplayName("Word boundary does not match partial substrings (e.g. 'Go' does not match 'Good')")
        void regexWordBoundaryDoesNotMatchSubstrings() {
            Job job = new Job("Good Software Engineer", "Looking for good team players.", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN);

            List<Skill> catalog = List.of(
                    new Skill("Go")
            );

            Map<String, CandidateJobScoringService.SkillRequirement> extracted =
                    scoringService.resolveRequiredSkillsFromJobAndCatalog(job, catalog);

            assertThat(extracted).isEmpty();
        }

        @Test
        @DisplayName("Token-boundary matching extracts C++, C#, .NET, Node.js, Express.js without false positives")
        void tokenBoundaryExtractsPunctuationSkillsSafely() {
            Job job = new Job(
                    "Systems & Web Engineer (C++/.NET)",
                    "Build services in C++, C#, .NET, and (Node.js/Express.js). Requires (Java), Python, and Go. Avoid example.net, JavaScript, AngularJS, Category, CSS, and Good.",
                    "Remote",
                    EmploymentType.FULL_TIME,
                    JobStatus.OPEN
            );

            List<Skill> catalog = List.of(
                    new Skill("C++"),
                    new Skill("C#"),
                    new Skill(".NET"),
                    new Skill("Node.js"),
                    new Skill("Express.js"),
                    new Skill("Java"),
                    new Skill("Python"),
                    new Skill("Go"),
                    new Skill("C"),
                    new Skill("Angular")
            );

            Map<String, CandidateJobScoringService.SkillRequirement> extracted =
                    scoringService.resolveRequiredSkillsFromJobAndCatalog(job, catalog);

            assertThat(extracted.keySet()).containsExactlyInAnyOrder(
                    "c++", "c#", ".net", "node.js", "express.js", "java", "python", "go"
            );
            assertThat(extracted).doesNotContainKeys("c", "angular");
        }

        @Test
        @DisplayName("Standalone C matches cleanly around punctuation and does not collide with C++ or C#")
        void standaloneCMatchesSafely() {
            Job job = new Job(
                    "Embedded Systems Engineer",
                    "Experience with C, C++, and (C#) in embedded firmware.",
                    "Remote",
                    EmploymentType.FULL_TIME,
                    JobStatus.OPEN
            );

            List<Skill> catalog = List.of(new Skill("C"), new Skill("C++"), new Skill("C#"));

            Map<String, CandidateJobScoringService.SkillRequirement> extracted =
                    scoringService.resolveRequiredSkillsFromJobAndCatalog(job, catalog);

            assertThat(extracted.keySet()).containsExactlyInAnyOrder("c", "c++", "c#");
        }

        @Test
        @DisplayName("Does not match .NET inside domain names like example.net while matching .NET at sentence end")
        void dotNetBoundaryRespectsDomainVsSentencePeriod() {
            Job domainOnlyJob = new Job("Web Ops", "Docs hosted at example.net and portal.net.", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN);
            Job sentenceEndJob = new Job("Backend Dev", "Core services built on .NET.", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN);

            List<Skill> catalog = List.of(new Skill(".NET"));

            assertThat(scoringService.resolveRequiredSkillsFromJobAndCatalog(domainOnlyJob, catalog)).isEmpty();
            assertThat(scoringService.resolveRequiredSkillsFromJobAndCatalog(sentenceEndJob, catalog).keySet())
                    .containsExactly(".net");
        }

        @Test
        @DisplayName("Precompiled catalog patterns produce identical extraction and eliminate per-job recompilation")
        void precompiledPatternsMatchUncachedAndEliminatePerJobRecompilation() {
            List<Skill> catalog = List.of(
                    new Skill("C"),
                    new Skill("C++"),
                    new Skill("C#"),
                    new Skill(".NET"),
                    new Skill("Node.js"),
                    new Skill("Express.js"),
                    new Skill("Java"),
                    new Skill("JavaScript"),
                    new Skill("Angular"),
                    new Skill("AngularJS"),
                    new Skill("Go"),
                    new Skill("CSS")
            );

            List<Job> jobs = List.of(
                    new Job("C++ / .NET Systems Engineer", "Build backend with C++, (C#), .NET. Avoid example.net and Good.", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN),
                    new Job("Full Stack JS Engineer", "Use Node.js/Express.js, Angular, and CSS (not Java or Go).", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN),
                    new Job("Frontend JavaScript Engineer", "JavaScript and AngularJS SPA development. Embedded C experience optional.", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN),
                    new Job("Platform Go Developer", "Microservices in Go and Java.", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN)
            );

            CandidateJobScoringService freshService = new CandidateJobScoringService();
            List<CandidateJobScoringService.CompiledSkillPattern> compiled = freshService.compileSkillPatterns(catalog);
            assertThat(freshService.getPatternCompileCount()).isEqualTo(catalog.size());

            CandidateJobScoringService referenceService = new CandidateJobScoringService();
            for (int round = 0; round < 5; round++) {
                for (Job job : jobs) {
                    Map<String, CandidateJobScoringService.SkillRequirement> precompiledRes =
                            freshService.resolveRequiredSkillsFromCompiledPatterns(job, compiled);
                    Map<String, CandidateJobScoringService.SkillRequirement> directRes =
                            referenceService.resolveRequiredSkillsFromJobAndCatalog(job, catalog);

                    assertThat(precompiledRes.keySet()).containsExactlyElementsOf(directRes.keySet());
                    for (String key : directRes.keySet()) {
                        assertThat(precompiledRes.get(key).getName()).isEqualTo(directRes.get(key).getName());
                        assertThat(precompiledRes.get(key).getMinProficiency()).isEqualTo(directRes.get(key).getMinProficiency());
                    }
                }
            }
            // Subsequent evaluations across 20 job passes still only ever compiled 12 patterns total
            assertThat(freshService.getPatternCompileCount()).isEqualTo(catalog.size());
        }

        @Test
        @DisplayName("Candidate-facing explanation uses accurate counts, grammar, and unassessed wording")
        void candidateExplanationAccuracyAndGrammar() {
            CandidateJobScoringService.SkillMatchResult partial = new CandidateJobScoringService.SkillMatchResult(
                    50.0, "PARTIAL", List.of("Java"), List.of("Docker", "SQL"), List.of()
            );
            assertThat(scoringService.buildCandidateExplanation(partial, null, true, false, 3))
                    .isEqualTo("Matched 1 of 3 required skills. Missing: Docker, SQL.");

            CandidateJobScoringService.SkillMatchResult single = new CandidateJobScoringService.SkillMatchResult(
                    100.0, "COMPLETE", List.of("Java"), List.of(), List.of()
            );
            assertThat(scoringService.buildCandidateExplanation(single, null, true, false, 1))
                    .isEqualTo("Matched 1 of 1 required skill.");

            CandidateJobScoringService.SkillMatchResult deficient = new CandidateJobScoringService.SkillMatchResult(
                    50.0, "PARTIAL", List.of(), List.of(), List.of("Java (2/4)")
            );
            assertThat(scoringService.buildCandidateExplanation(deficient, null, true, false, 1))
                    .isEqualTo("Matched 0 of 1 required skill. Below required proficiency: Java (2/4).");

            assertThat(scoringService.buildCandidateExplanation(null, null, false, false, 0))
                    .isEqualTo("No recognized skill or experience requirements are available to calculate a match.");
        }
    }

    @Nested
    @DisplayName("Scoring Parity & Weight Normalization Tests")
    class ScoringParityVerificationTests {

        @Test
        @DisplayName("Dynamic weight normalization: 70/30 when both present, 100/0 when skills only, 0/100 when exp only, 100% fallback when neither")
        void dynamicWeightNormalizationPreserved() {
            // Case 1: Both skills (75.0%) and experience (40.0%)
            // Skills: Java req 4, cand has 3 -> 3/4 = 75.0%
            // Experience: req 5, cand has 2 -> 2/5 = 40.0%
            // Overall: (75.0 * 0.70) + (40.0 * 0.30) = 52.5 + 12.0 = 64.5%
            RecommendationProfile candidate = createCandidate(30L, 2, Map.of("Java", 3));
            Map<String, CandidateJobScoringService.SkillRequirement> requiredSkills = Map.of(
                    "java", new CandidateJobScoringService.SkillRequirement("Java", 4)
            );

            CandidateJobScoringService.MatchEvaluation bothEval = scoringService.evaluateMatch(candidate, requiredSkills, 5);
            assertThat(bothEval.getScore()).isEqualTo(64.5);
            assertThat(bothEval.hasSkills()).isTrue();
            assertThat(bothEval.hasExp()).isTrue();

            // Case 2: Only skills present (no minExperience required) -> 100% skill weight
            CandidateJobScoringService.MatchEvaluation skillsOnlyEval = scoringService.evaluateMatch(candidate, requiredSkills, null);
            assertThat(skillsOnlyEval.getScore()).isEqualTo(75.0);
            assertThat(skillsOnlyEval.hasSkills()).isTrue();
            assertThat(skillsOnlyEval.hasExp()).isFalse();

            // Case 3: Only experience present (no skills required) -> 100% experience weight
            CandidateJobScoringService.MatchEvaluation expOnlyEval = scoringService.evaluateMatch(candidate, Map.of(), 5);
            assertThat(expOnlyEval.getScore()).isEqualTo(40.0);
            assertThat(expOnlyEval.hasSkills()).isFalse();
            assertThat(expOnlyEval.hasExp()).isTrue();

            // Case 4: Neither present -> 100.0% fallback
            CandidateJobScoringService.MatchEvaluation neitherEval = scoringService.evaluateMatch(candidate, Map.of(), 0);
            assertThat(neitherEval.getScore()).isEqualTo(100.0);
            assertThat(neitherEval.hasSkills()).isFalse();
            assertThat(neitherEval.hasExp()).isFalse();
        }

        @Test
        @DisplayName("Candidate-facing and recruiter-facing scoring yield exact identical numerical scores and breakdowns")
        void candidateFacingAndRecruiterFacingScoringParity() {
            // Target requirements: Java: 4, minExperience: 5
            // Candidate: Java: 2 (2/4 = 50.0%), experience: 3 (3/5 = 60.0%)
            // Expected composite score: (50.0 * 0.70) + (60.0 * 0.30) = 35.0 + 18.0 = 53.0%
            RecommendationProfile candidate = createCandidate(40L, 3, Map.of("Java", 2));
            Map<String, CandidateJobScoringService.SkillRequirement> requiredSkills = Map.of(
                    "java", new CandidateJobScoringService.SkillRequirement("Java", 4)
            );

            // 1. Evaluate directly via shared CandidateJobScoringService
            CandidateJobScoringService.MatchEvaluation directEval = scoringService.evaluateMatch(candidate, requiredSkills, 5);
            assertThat(directEval.getScore()).isEqualTo(53.0);
            assertThat(directEval.getSkillResult().getScore()).isEqualTo(50.0);
            assertThat(directEval.getExpResult().getScore()).isEqualTo(60.0);
            assertThat(directEval.getSkillResult().getDeficientSkills()).containsExactly("Java (2/4)");

            // 2. Evaluate through recruiter-facing CandidateJobRecommendationStrategy
            JobRepository mockJobRepo = mock(JobRepository.class);
            RecommendationProfileService mockProfileService = mock(RecommendationProfileService.class);
            Job sampleJob = new Job("Backend Engineer", "Job description", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN);
            sampleJob.setId(101L);

            when(mockJobRepo.findById(101L)).thenReturn(Optional.of(sampleJob));
            when(mockProfileService.getAllCandidateProfiles()).thenReturn(List.of(candidate));

            CandidateJobRecommendationStrategy strategy = new CandidateJobRecommendationStrategy(
                    mockJobRepo,
                    mockProfileService,
                    null,
                    scoringService
            );

            RecommendationRequest request = new RecommendationRequest(
                    RecommendationTargetType.JOB,
                    101L,
                    RecommendationSubjectType.CANDIDATE
            );
            request.addAttribute("requiredSkills", Map.of("Java", 4));
            request.addAttribute("minExperience", 5);

            RecommendationResult strategyResult = strategy.recommend(request);

            assertThat(strategyResult.getItems()).hasSize(1);
            RecommendationItem item = strategyResult.getItems().get(0);

            // Explicitly assert parity between candidate-facing and recruiter-facing numerical scores
            assertThat(item.getScore()).isEqualTo(directEval.getScore()).isEqualTo(53.0);
            assertThat((Double) item.getMetadata().get("skillScore")).isEqualTo(directEval.getSkillResult().getScore()).isEqualTo(50.0);
            assertThat((Double) item.getMetadata().get("experienceScore")).isEqualTo(directEval.getExpResult().getScore()).isEqualTo(60.0);
            assertThat(item.getMetadata().get("deficientSkills")).isEqualTo(directEval.getSkillResult().getDeficientSkills());
        }
    }
}
