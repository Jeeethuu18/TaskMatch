package com.taskmatch.recommendation;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.job.EmploymentType;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.job.JobStatus;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CandidateJobRecommendationStrategyTest {

    @Mock
    private JobRepository jobRepository;

    @Mock
    private RecommendationProfileService profileService;

    @Mock
    private SkillRepository skillRepository;

    private CandidateJobRecommendationStrategy strategy;

    private Job sampleJob;

    @BeforeEach
    void setUp() {
        strategy = new CandidateJobRecommendationStrategy(jobRepository, profileService, skillRepository);
        sampleJob = new Job("Senior Java Developer", "Seeking experienced Java and Spring developer", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN);
        sampleJob.setId(100L);
    }

    private RecommendationProfile createCandidate(Long userId, String email, String title, Integer yearsExp, Map<String, Integer> skills) {
        RecommendationProfile profile = new RecommendationProfile(userId, email, Role.CANDIDATE);
        profile.setFirstName("First" + userId);
        profile.setLastName("Last" + userId);
        profile.setCurrentJobTitle(title);
        profile.setYearsOfExperience(yearsExp);
        profile.setLocation("Remote");
        if (skills != null) {
            profile.setSkills(skills);
        }
        return profile;
    }

    @SuppressWarnings("unchecked")
    private List<String> getListMetadata(RecommendationItem item, String key) {
        return (List<String>) item.getMetadata().get(key);
    }

    @Nested
    @DisplayName("Strategy Contract & Identification Tests")
    class ContractTests {

        @Test
        @DisplayName("Strategy name is CANDIDATE_JOB_MATCH")
        void strategyName() {
            assertThat(strategy.getName()).isEqualTo("CANDIDATE_JOB_MATCH");
        }

        @Test
        @DisplayName("Strategy order is 1")
        void strategyOrder() {
            assertThat(strategy.getOrder()).isEqualTo(1);
        }

        @Test
        @DisplayName("supports() returns true for JOB and CANDIDATE")
        void supportsJobCandidate() {
            RecommendationRequest valid = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);
            assertThat(strategy.supports(valid)).isTrue();
        }

        @Test
        @DisplayName("18. Unsupported recommendation request does not use this strategy")
        void unsupportedRequests() {
            assertThat(strategy.supports(null)).isFalse();
            assertThat(strategy.supports(new RecommendationRequest(null, 1L, RecommendationSubjectType.CANDIDATE))).isFalse();
            assertThat(strategy.supports(new RecommendationRequest(RecommendationTargetType.JOB, 1L, null))).isFalse();

            // Task + Employee is unsupported
            RecommendationRequest taskReq = new RecommendationRequest(RecommendationTargetType.TASK, 1L, RecommendationSubjectType.EMPLOYEE);
            assertThat(strategy.supports(taskReq)).isFalse();

            // Project + Employee is unsupported
            RecommendationRequest projReq = new RecommendationRequest(RecommendationTargetType.PROJECT, 1L, RecommendationSubjectType.EMPLOYEE);
            assertThat(strategy.supports(projReq)).isFalse();

            // Job + Employee is unsupported
            RecommendationRequest jobEmp = new RecommendationRequest(RecommendationTargetType.JOB, 1L, RecommendationSubjectType.EMPLOYEE);
            assertThat(strategy.supports(jobEmp)).isFalse();

            assertThatThrownBy(() -> strategy.recommend(taskReq))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("CandidateJobRecommendationStrategy does not support target");
        }
    }

    @Nested
    @DisplayName("Skill Matching Scenarios")
    class SkillMatchingTests {

        @Test
        @DisplayName("1. Candidate with complete skill coverage")
        void candidateWithCompleteSkillCoverage() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);
            request.addAttribute("requiredSkills", Map.of("Java", 3, "Spring Boot", 2));

            RecommendationProfile candidate = createCandidate(1L, "alice@test.com", "Java Dev", 4, Map.of("Java", 4, "Spring Boot", 3));

            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));
            when(profileService.getAllCandidateProfiles()).thenReturn(List.of(candidate));

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getItems()).hasSize(1);
            RecommendationItem item = result.getItems().get(0);
            assertThat(item.getScore()).isEqualTo(100.0);
            assertThat(item.getRank()).isEqualTo(1);
            assertThat(item.getMetadata().get("skillCoverage")).isEqualTo("COMPLETE");
            assertThat(getListMetadata(item, "matchedSkills")).containsExactlyInAnyOrder("Java", "Spring Boot");
            assertThat(getListMetadata(item, "missingSkills")).isEmpty();
            assertThat(item.getExplanation()).contains("All 2 required skills matched");
        }

        @Test
        @DisplayName("2. Candidate with partial skill coverage")
        void candidateWithPartialSkillCoverage() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);
            request.addAttribute("requiredSkills", Map.of("Java", 3, "Docker", 2));

            RecommendationProfile candidate = createCandidate(1L, "bob@test.com", "Java Dev", 4, Map.of("Java", 3));

            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));
            when(profileService.getAllCandidateProfiles()).thenReturn(List.of(candidate));

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getItems()).hasSize(1);
            RecommendationItem item = result.getItems().get(0);
            // 1 out of 2 skills matched at full proficiency: 50.0%
            assertThat(item.getScore()).isEqualTo(50.0);
            assertThat(item.getMetadata().get("skillCoverage")).isEqualTo("PARTIAL");
            assertThat(getListMetadata(item, "matchedSkills")).containsExactly("Java");
            assertThat(getListMetadata(item, "missingSkills")).containsExactly("Docker");
            assertThat(item.getExplanation()).contains("Matched 1 skills").contains("Missing: Docker");
        }

        @Test
        @DisplayName("3. Candidate with no required skills")
        void candidateWithNoRequiredSkills() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);
            request.addAttribute("requiredSkills", Map.of("Java", 3, "Spring Boot", 2));

            RecommendationProfile candidate = createCandidate(1L, "charlie@test.com", "Frontend Dev", 3, Map.of("Python", 4, "React", 5));

            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));
            when(profileService.getAllCandidateProfiles()).thenReturn(List.of(candidate));

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getItems()).hasSize(1);
            RecommendationItem item = result.getItems().get(0);
            assertThat(item.getScore()).isEqualTo(0.0);
            assertThat(item.getMetadata().get("skillCoverage")).isEqualTo("NONE");
            assertThat(getListMetadata(item, "missingSkills")).containsExactlyInAnyOrder("Java", "Spring Boot");
        }

        @Test
        @DisplayName("4. Candidate with extra irrelevant skills")
        void candidateWithExtraIrrelevantSkills() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);
            request.addAttribute("requiredSkills", Map.of("Java", 3));

            // Candidate has required Java plus extra skills: Python, React, Go, Ruby
            RecommendationProfile candidate = createCandidate(1L, "dave@test.com", "Fullstack", 5,
                    Map.of("Java", 3, "Python", 5, "React", 4, "Go", 3, "Ruby", 2));

            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));
            when(profileService.getAllCandidateProfiles()).thenReturn(List.of(candidate));

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getItems()).hasSize(1);
            RecommendationItem item = result.getItems().get(0);
            // Extra skills do not inflate score beyond required 100.0%
            assertThat(item.getScore()).isEqualTo(100.0);
            assertThat(item.getMetadata().get("skillCoverage")).isEqualTo("COMPLETE");
        }

        @Test
        @DisplayName("5. Candidate below required proficiency")
        void candidateBelowRequiredProficiency() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);
            request.addAttribute("requiredSkills", Map.of("Java", 4));

            // Candidate has Java at proficiency 2 (required is 4) -> 2/4 = 50.0%
            RecommendationProfile candidate = createCandidate(1L, "eve@test.com", "Junior Dev", 2, Map.of("Java", 2));

            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));
            when(profileService.getAllCandidateProfiles()).thenReturn(List.of(candidate));

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getItems()).hasSize(1);
            RecommendationItem item = result.getItems().get(0);
            assertThat(item.getScore()).isEqualTo(50.0);
            assertThat(item.getMetadata().get("skillCoverage")).isEqualTo("PARTIAL");
            assertThat(getListMetadata(item, "deficientSkills")).isNotEmpty();
            assertThat(item.getExplanation()).contains("Deficient");
        }

        @Test
        @DisplayName("Fallback skill extraction from job title and description via SkillRepository")
        void fallbackSkillExtractionFromJob() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);
            // No requiredSkills attribute supplied

            Skill javaSkill = new Skill("Java");
            Skill springSkill = new Skill("Spring");
            Skill pythonSkill = new Skill("Python");

            when(skillRepository.findAll()).thenReturn(List.of(javaSkill, springSkill, pythonSkill));
            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob)); // title/desc mentions "Java" and "Spring"

            RecommendationProfile candidate = createCandidate(1L, "frank@test.com", "Dev", 3, Map.of("Java", 3, "Spring", 3));
            when(profileService.getAllCandidateProfiles()).thenReturn(List.of(candidate));

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getItems()).hasSize(1);
            RecommendationItem item = result.getItems().get(0);
            assertThat(item.getScore()).isEqualTo(100.0);
            assertThat(getListMetadata(item, "matchedSkills")).containsExactlyInAnyOrder("Java", "Spring");
        }
    }

    @Nested
    @DisplayName("Experience & Combined Scoring Scenarios")
    class ExperienceScoringTests {

        @Test
        @DisplayName("6. Candidate meeting required experience")
        void candidateMeetingRequiredExperience() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);
            request.addAttribute("minExperience", 3);

            RecommendationProfile candidate = createCandidate(1L, "george@test.com", "Mid Dev", 5, Map.of());

            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));
            when(profileService.getAllCandidateProfiles()).thenReturn(List.of(candidate));

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getItems()).hasSize(1);
            RecommendationItem item = result.getItems().get(0);
            assertThat(item.getScore()).isEqualTo(100.0);
            assertThat(item.getMetadata().get("experienceSatisfied")).isEqualTo(true);
            assertThat(item.getExplanation()).contains("Experience requirement satisfied (5 years)");
        }

        @Test
        @DisplayName("7. Candidate below required experience")
        void candidateBelowRequiredExperience() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);
            request.addAttribute("minExperience", 5);

            // Candidate has 2 years out of 5 -> 2/5 = 40.0%
            RecommendationProfile candidate = createCandidate(1L, "hannah@test.com", "Junior", 2, Map.of());

            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));
            when(profileService.getAllCandidateProfiles()).thenReturn(List.of(candidate));

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getItems()).hasSize(1);
            RecommendationItem item = result.getItems().get(0);
            assertThat(item.getScore()).isEqualTo(40.0);
            assertThat(item.getMetadata().get("experienceSatisfied")).isEqualTo(false);
            assertThat(item.getExplanation()).contains("Below required experience (2 years)");
        }

        @Test
        @DisplayName("Combined 70/30 weighting when both skills and experience are specified")
        void combinedWeighting70Skill30Experience() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);
            request.addAttribute("requiredSkills", Map.of("Java", 3, "Spring", 3));
            request.addAttribute("minExperience", 4);

            // Candidate has full skills (100.0% * 0.70 = 70.0)
            // Candidate has 2 years experience (2/4 = 50.0% * 0.30 = 15.0)
            // Total = 70.0 + 15.0 = 85.0
            RecommendationProfile candidate = createCandidate(1L, "ian@test.com", "Dev", 2, Map.of("Java", 3, "Spring", 3));

            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));
            when(profileService.getAllCandidateProfiles()).thenReturn(List.of(candidate));

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getItems()).hasSize(1);
            RecommendationItem item = result.getItems().get(0);
            assertThat(item.getScore()).isEqualTo(85.0);
            assertThat((Double) item.getMetadata().get("skillScore")).isEqualTo(100.0);
            assertThat((Double) item.getMetadata().get("experienceScore")).isEqualTo(50.0);
        }
    }

    @Nested
    @DisplayName("Edge Cases & Data Resilience")
    class EdgeCasesTests {

        @Test
        @DisplayName("8. Missing candidate profile (null/default attributes)")
        void missingCandidateProfile() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);
            request.addAttribute("requiredSkills", Map.of("Java", 3));
            request.addAttribute("minExperience", 3);

            // Candidate with bare minimal info, no profile data (experience is null, skills empty)
            RecommendationProfile bare = new RecommendationProfile(99L, "bare@test.com", Role.CANDIDATE);

            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));
            when(profileService.getAllCandidateProfiles()).thenReturn(List.of(bare));

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getItems()).hasSize(1);
            RecommendationItem item = result.getItems().get(0);
            assertThat(item.getScore()).isEqualTo(0.0);
            assertThat(item.getMetadata().get("skillCoverage")).isEqualTo("NONE");
        }

        @Test
        @DisplayName("9. Missing candidate skills (empty map)")
        void missingCandidateSkills() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);
            request.addAttribute("requiredSkills", Map.of("Java", 3));

            RecommendationProfile candNoSkills = createCandidate(1L, "noskill@test.com", "Intern", 1, Collections.emptyMap());

            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));
            when(profileService.getAllCandidateProfiles()).thenReturn(List.of(candNoSkills));

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getItems().get(0).getScore()).isEqualTo(0.0);
            assertThat(result.getItems().get(0).getMetadata().get("skillCoverage")).isEqualTo("NONE");
        }

        @Test
        @DisplayName("10. Empty candidate pool returns empty items and 0 evaluated")
        void emptyCandidatePool() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);

            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));
            when(profileService.getAllCandidateProfiles()).thenReturn(Collections.emptyList());

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getItems()).isEmpty();
            assertThat(result.getTotalEvaluated()).isEqualTo(0);
            assertThat(result.getTargetId()).isEqualTo(100L);
        }

        @Test
        @DisplayName("Non-existent Job throws ResourceNotFoundException")
        void nonExistentJobThrows() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 999L, RecommendationSubjectType.CANDIDATE);

            when(jobRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> strategy.recommend(request))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessage("Job not found with ID: 999");
        }

        @Test
        @DisplayName("16. Score bounds: scores are strictly between 0.0 and 100.0")
        void scoreBoundsEnforced() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);
            request.addAttribute("requiredSkills", Map.of("Java", 3));
            request.addAttribute("minExperience", 3);

            // Candidate with 10 years experience and proficiency 5
            RecommendationProfile overQualified = createCandidate(1L, "senior@test.com", "Staff", 10, Map.of("Java", 5));
            // Candidate with 0 years and no skills
            RecommendationProfile underQualified = createCandidate(2L, "zero@test.com", "Novice", 0, Map.of());

            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));
            when(profileService.getAllCandidateProfiles()).thenReturn(List.of(overQualified, underQualified));

            RecommendationResult result = strategy.recommend(request);

            for (RecommendationItem item : result.getItems()) {
                assertThat(item.getScore()).isGreaterThanOrEqualTo(0.0).isLessThanOrEqualTo(100.0);
            }
            assertThat(result.getItems().get(0).getScore()).isEqualTo(100.0);
            assertThat(result.getItems().get(1).getScore()).isEqualTo(0.0);
        }

        @Test
        @DisplayName("17. Null and edge case attribute parsing handles invalid formats safely")
        void nullAndEdgeCasesAttributes() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);
            // String format with spaces and invalid numbers
            request.addAttribute("requiredSkills", "Java:invalid, Spring:5, ,");
            request.addAttribute("minExperience", "invalid");

            RecommendationProfile cand = createCandidate(1L, "test@test.com", "Dev", 2, Map.of("Java", 1, "Spring", 5));

            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));
            when(profileService.getAllCandidateProfiles()).thenReturn(List.of(cand));

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getItems()).hasSize(1);
            assertThat(result.getItems().get(0).getScore()).isEqualTo(100.0);
        }
    }

    @Nested
    @DisplayName("Sorting, Tie-breaking, Limiting & Ranking")
    class RankingAndSortingTests {

        @Test
        @DisplayName("11. Deterministic sorting: higher scores rank above lower scores")
        void deterministicScoreSorting() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);
            request.addAttribute("requiredSkills", Map.of("Java", 3, "Spring", 3));

            RecommendationProfile candHigh = createCandidate(1L, "high@test.com", "Lead", 5, Map.of("Java", 3, "Spring", 3)); // 100.0
            RecommendationProfile candMid = createCandidate(2L, "mid@test.com", "Dev", 3, Map.of("Java", 3));                  // 50.0
            RecommendationProfile candLow = createCandidate(3L, "low@test.com", "Intern", 1, Map.of());                       // 0.0

            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));
            // Return candidates out of order
            when(profileService.getAllCandidateProfiles()).thenReturn(List.of(candMid, candLow, candHigh));

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getItems()).extracting(RecommendationItem::getSubjectId).containsExactly(1L, 2L, 3L);
            assertThat(result.getItems()).extracting(RecommendationItem::getScore).containsExactly(100.0, 50.0, 0.0);
        }

        @Test
        @DisplayName("12. Deterministic tie-breaking: identical scores broken by subjectId ASC")
        void deterministicTieBreaking() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);
            request.addAttribute("requiredSkills", Map.of("Java", 3));

            // Both have identical score 100.0, but IDs are 50 and 20
            RecommendationProfile c50 = createCandidate(50L, "c50@test.com", "Dev", 3, Map.of("Java", 3));
            RecommendationProfile c20 = createCandidate(20L, "c20@test.com", "Dev", 3, Map.of("Java", 3));

            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));
            when(profileService.getAllCandidateProfiles()).thenReturn(List.of(c50, c20));

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getItems()).extracting(RecommendationItem::getSubjectId).containsExactly(20L, 50L);
            assertThat(result.getItems()).extracting(RecommendationItem::getRank).containsExactly(1, 2);
        }

        @Test
        @DisplayName("13. Limit handling: limits result items while totalEvaluated retains candidate pool count")
        void limitHandling() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE, 2);
            request.addAttribute("requiredSkills", Map.of("Java", 3));

            List<RecommendationProfile> pool = new ArrayList<>();
            for (long i = 1; i <= 5; i++) {
                pool.add(createCandidate(i, "user" + i + "@test.com", "Dev", 3, Map.of("Java", 3)));
            }

            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));
            when(profileService.getAllCandidateProfiles()).thenReturn(pool);

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getTotalEvaluated()).isEqualTo(5);
            assertThat(result.getItems()).hasSize(2);
            assertThat(result.getItems().get(0).getRank()).isEqualTo(1);
            assertThat(result.getItems().get(1).getRank()).isEqualTo(2);
        }

        @Test
        @DisplayName("14. Ranking assignment: ranks reflect final sorted positions starting at 1")
        void rankingAssignment() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);
            request.addAttribute("requiredSkills", Map.of("Java", 3));

            RecommendationProfile c1 = createCandidate(10L, "c10@test.com", "Dev", 3, Map.of("Java", 3));
            RecommendationProfile c2 = createCandidate(5L, "c5@test.com", "Dev", 3, Map.of("Java", 3));
            RecommendationProfile c3 = createCandidate(15L, "c15@test.com", "Dev", 3, Map.of());

            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));
            when(profileService.getAllCandidateProfiles()).thenReturn(List.of(c1, c2, c3));

            RecommendationResult result = strategy.recommend(request);

            assertThat(result.getItems()).hasSize(3);
            assertThat(result.getItems().get(0).getRank()).isEqualTo(1);
            assertThat(result.getItems().get(0).getSubjectId()).isEqualTo(5L);
            assertThat(result.getItems().get(1).getRank()).isEqualTo(2);
            assertThat(result.getItems().get(1).getSubjectId()).isEqualTo(10L);
            assertThat(result.getItems().get(2).getRank()).isEqualTo(3);
            assertThat(result.getItems().get(2).getSubjectId()).isEqualTo(15L);
        }

        @Test
        @DisplayName("15. Explanation generation reflects actual matching facts")
        void explanationGeneration() {
            RecommendationRequest request = new RecommendationRequest(RecommendationTargetType.JOB, 100L, RecommendationSubjectType.CANDIDATE);
            request.addAttribute("requiredSkills", Map.of("Java", 4, "PostgreSQL", 3));
            request.addAttribute("minExperience", 5);

            RecommendationProfile c = createCandidate(1L, "emp@test.com", "Dev", 3, Map.of("Java", 2));

            when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));
            when(profileService.getAllCandidateProfiles()).thenReturn(List.of(c));

            RecommendationResult result = strategy.recommend(request);

            RecommendationItem item = result.getItems().get(0);
            assertThat(item.getExplanation())
                    .contains("Matched 0 skills")
                    .contains("Missing: PostgreSQL")
                    .contains("Deficient: Java (2/4)")
                    .contains("Below required experience (3 years)");
        }
    }
}
