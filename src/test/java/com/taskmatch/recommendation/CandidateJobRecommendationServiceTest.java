package com.taskmatch.recommendation;

import com.taskmatch.entity.Role;
import com.taskmatch.job.EmploymentType;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.job.JobStatus;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CandidateJobRecommendationServiceTest {

    @Mock
    private JobRepository jobRepository;

    @Mock
    private RecommendationProfileService profileService;

    @Mock
    private SkillRepository skillRepository;

    private CandidateJobScoringService scoringService;
    private CandidateJobRecommendationService recommendationService;

    private RecommendationProfile sampleCandidate;
    private List<Skill> sampleSkillCatalog;

    @BeforeEach
    void setUp() {
        scoringService = new CandidateJobScoringService();
        recommendationService = new CandidateJobRecommendationService(
                jobRepository,
                profileService,
                skillRepository,
                scoringService
        );

        sampleCandidate = new RecommendationProfile(100L, "cand@test.com", Role.CANDIDATE);
        sampleCandidate.setFirstName("Jane");
        sampleCandidate.setLastName("Candidate");
        sampleCandidate.setYearsOfExperience(4);
        sampleCandidate.setSkills(Map.of("Java", 3, "Spring Boot", 2, "SQL", 3));

        sampleSkillCatalog = List.of(
                new Skill("Java"),
                new Skill("Spring Boot"),
                new Skill("SQL"),
                new Skill("Docker"),
                new Skill("Python")
        );
    }

    private Job createJob(Long id, String title, String description, JobStatus status) {
        Job job = new Job(title, description, "Remote", EmploymentType.FULL_TIME, status);
        job.setId(id);
        return job;
    }

    @Test
    @DisplayName("1. Matching skills produce expected ranking with score descending")
    void matchingSkillsProduceExpectedRanking() {
        // Job 1: Requires Java & Spring Boot (Candidate has both -> 100%)
        Job job1 = createJob(1L, "Java Developer", "Requires Java and Spring Boot experience.", JobStatus.OPEN);
        // Job 2: Requires Java & Docker (Candidate has Java, missing Docker -> 50%)
        Job job2 = createJob(2L, "DevOps Engineer", "Requires Java and Docker experience.", JobStatus.OPEN);
        // Job 3: Requires Python (Candidate has none -> 0%)
        Job job3 = createJob(3L, "Data Engineer", "Requires Python proficiency.", JobStatus.OPEN);

        when(profileService.getCandidateProfile(100L)).thenReturn(sampleCandidate);
        when(jobRepository.findByStatus(JobStatus.OPEN)).thenReturn(List.of(job3, job1, job2));
        when(skillRepository.findAll()).thenReturn(sampleSkillCatalog);

        CandidateJobRecommendationResult result = recommendationService.recommendJobsForCandidate(100L, 10);

        assertThat(result.getCandidateId()).isEqualTo(100L);
        assertThat(result.getTotalEvaluated()).isEqualTo(3);
        assertThat(result.getReturnedCount()).isEqualTo(3);
        assertThat(result.getStrategy()).isEqualTo("CANDIDATE_JOB_MATCH");

        List<CandidateJobRecommendationItem> items = result.getRecommendations();
        assertThat(items).hasSize(3);

        // Rank 1: Job 1 (100.0%)
        assertThat(items.get(0).getRank()).isEqualTo(1);
        assertThat(items.get(0).getJobId()).isEqualTo(1L);
        assertThat(items.get(0).getScore()).isEqualTo(100.0);
        assertThat(items.get(0).getSkillCoverage()).isEqualTo("COMPLETE");
        assertThat(items.get(0).getMatchedSkills()).containsExactlyInAnyOrder("Java", "Spring Boot");

        // Rank 2: Job 2 (50.0%)
        assertThat(items.get(1).getRank()).isEqualTo(2);
        assertThat(items.get(1).getJobId()).isEqualTo(2L);
        assertThat(items.get(1).getScore()).isEqualTo(50.0);
        assertThat(items.get(1).getSkillCoverage()).isEqualTo("PARTIAL");
        assertThat(items.get(1).getMatchedSkills()).containsExactly("Java");
        assertThat(items.get(1).getMissingSkills()).containsExactly("Docker");

        // Rank 3: Job 3 (0.0%)
        assertThat(items.get(2).getRank()).isEqualTo(3);
        assertThat(items.get(2).getJobId()).isEqualTo(3L);
        assertThat(items.get(2).getScore()).isEqualTo(0.0);
        assertThat(items.get(2).getSkillCoverage()).isEqualTo("NONE");
        assertThat(items.get(2).getMissingSkills()).containsExactly("Python");
    }

    @Test
    @DisplayName("2. Only OPEN jobs are retrieved; closed and draft jobs are excluded")
    void onlyOpenJobsRetrieved() {
        Job openJob = createJob(10L, "Open Job", "Requires Java.", JobStatus.OPEN);

        when(profileService.getCandidateProfile(100L)).thenReturn(sampleCandidate);
        // Repository findByStatus(OPEN) returns only the open job
        when(jobRepository.findByStatus(JobStatus.OPEN)).thenReturn(List.of(openJob));
        when(skillRepository.findAll()).thenReturn(sampleSkillCatalog);

        CandidateJobRecommendationResult result = recommendationService.recommendJobsForCandidate(100L, 10);

        assertThat(result.getRecommendations()).hasSize(1);
        assertThat(result.getRecommendations().get(0).getJobId()).isEqualTo(10L);
        assertThat(result.getRecommendations().get(0).getStatus()).isEqualTo(JobStatus.OPEN);
    }

    @Test
    @DisplayName("3. Zero open jobs returns valid empty recommendation result")
    void zeroOpenJobsReturnsEmptyResult() {
        when(profileService.getCandidateProfile(100L)).thenReturn(sampleCandidate);
        when(jobRepository.findByStatus(JobStatus.OPEN)).thenReturn(Collections.emptyList());

        CandidateJobRecommendationResult result = recommendationService.recommendJobsForCandidate(100L, 10);

        assertThat(result.getCandidateId()).isEqualTo(100L);
        assertThat(result.getTotalEvaluated()).isEqualTo(0);
        assertThat(result.getReturnedCount()).isEqualTo(0);
        assertThat(result.getRecommendations()).isEmpty();
    }

    @Test
    @DisplayName("4. Candidate with missing profile or 0 skills is handled safely without NPE")
    void candidateWithNoSkillsHandledSafely() {
        RecommendationProfile emptyCandidate = new RecommendationProfile(200L, "empty@test.com", Role.CANDIDATE);
        emptyCandidate.setYearsOfExperience(null);
        emptyCandidate.setSkills(Collections.emptyMap());

        Job jobWithSkills = createJob(5L, "Java Dev", "Requires Java and SQL.", JobStatus.OPEN);
        Job jobWithoutSkills = createJob(6L, "General Worker", "General tasks without technical skills.", JobStatus.OPEN);

        when(profileService.getCandidateProfile(200L)).thenReturn(emptyCandidate);
        when(jobRepository.findByStatus(JobStatus.OPEN)).thenReturn(List.of(jobWithSkills, jobWithoutSkills));
        when(skillRepository.findAll()).thenReturn(sampleSkillCatalog);

        CandidateJobRecommendationResult result = recommendationService.recommendJobsForCandidate(200L, 10);

        assertThat(result.getRecommendations()).hasSize(2);

        // Assessed job with measurable skill requirements (0.0%) ranks AHEAD of unassessed job
        CandidateJobRecommendationItem assessedItem = result.getRecommendations().get(0);
        assertThat(assessedItem.getJobId()).isEqualTo(5L);
        assertThat(assessedItem.getAssessmentStatus())
                .isEqualTo(CandidateJobRecommendationItem.MatchAssessmentStatus.ASSESSED);
        assertThat(assessedItem.getScore()).isEqualTo(0.0);
        assertThat(assessedItem.getCandidateExperience()).isNull();
        assertThat(assessedItem.getExperienceScore()).isNull();

        // Unassessed job without skills remains visible with null score and explicit explanation
        CandidateJobRecommendationItem unassessedItem = result.getRecommendations().get(1);
        assertThat(unassessedItem.getJobId()).isEqualTo(6L);
        assertThat(unassessedItem.getAssessmentStatus())
                .isEqualTo(CandidateJobRecommendationItem.MatchAssessmentStatus.INSUFFICIENT_REQUIREMENTS);
        assertThat(unassessedItem.getScore()).isNull();
        assertThat(unassessedItem.getExplanation())
                .isEqualTo("No recognized skill or experience requirements are available to calculate a match.");
    }

    @Test
    @DisplayName("5. Deterministic tie-breaking orders by Job ID ascending when scores are equal")
    void deterministicTieBreakingByJobIdAscending() {
        // Both jobs require Java -> both candidate scores = 100.0%
        Job jobA = createJob(50L, "Java Engineer B", "Requires Java.", JobStatus.OPEN);
        Job jobB = createJob(20L, "Java Engineer A", "Requires Java.", JobStatus.OPEN);
        Job jobC = createJob(30L, "Java Engineer C", "Requires Java.", JobStatus.OPEN);

        when(profileService.getCandidateProfile(100L)).thenReturn(sampleCandidate);
        when(jobRepository.findByStatus(JobStatus.OPEN)).thenReturn(List.of(jobA, jobB, jobC));
        when(skillRepository.findAll()).thenReturn(sampleSkillCatalog);

        CandidateJobRecommendationResult result = recommendationService.recommendJobsForCandidate(100L, 10);

        List<CandidateJobRecommendationItem> items = result.getRecommendations();
        assertThat(items).hasSize(3);
        assertThat(items.get(0).getJobId()).isEqualTo(20L); // lowest ID first
        assertThat(items.get(0).getRank()).isEqualTo(1);
        assertThat(items.get(1).getJobId()).isEqualTo(30L);
        assertThat(items.get(1).getRank()).isEqualTo(2);
        assertThat(items.get(2).getJobId()).isEqualTo(50L);
        assertThat(items.get(2).getRank()).isEqualTo(3);
    }

    @Test
    @DisplayName("6. Assessed jobs always rank ahead of unassessed zero-requirement jobs; tie-breakers preserved")
    void assessedJobsRankAheadOfUnassessedJobs() {
        // Assessed 100% (IDs 40, 20)
        Job jobAssessed100B = createJob(40L, "Java Role B", "Requires Java.", JobStatus.OPEN);
        Job jobAssessed100A = createJob(20L, "Java Role A", "Requires Java.", JobStatus.OPEN);
        // Assessed 50% (ID 50: Java + Docker)
        Job jobAssessed50 = createJob(50L, "DevOps Role", "Requires Java and Docker.", JobStatus.OPEN);
        // Assessed 0% (ID 15: Python)
        Job jobAssessed0 = createJob(15L, "Python Role", "Requires Python.", JobStatus.OPEN);
        // Unassessed zero-requirement jobs (IDs 25, 5)
        Job jobUnassessedB = createJob(25L, "Coordinator B", "Office administration.", JobStatus.OPEN);
        Job jobUnassessedA = createJob(5L, "Coordinator A", "General logistics.", JobStatus.OPEN);

        when(profileService.getCandidateProfile(100L)).thenReturn(sampleCandidate);
        when(jobRepository.findByStatus(JobStatus.OPEN)).thenReturn(List.of(
                jobUnassessedB, jobAssessed0, jobAssessed100B, jobUnassessedA, jobAssessed50, jobAssessed100A
        ));
        when(skillRepository.findAll()).thenReturn(sampleSkillCatalog);

        CandidateJobRecommendationResult result = recommendationService.recommendJobsForCandidate(100L, 10);

        List<CandidateJobRecommendationItem> items = result.getRecommendations();
        assertThat(items).hasSize(6);

        // Rank 1 & 2: Assessed 100.0%, ordered by jobId ASC (20, 40)
        assertThat(items.get(0).getJobId()).isEqualTo(20L);
        assertThat(items.get(0).getScore()).isEqualTo(100.0);
        assertThat(items.get(1).getJobId()).isEqualTo(40L);
        assertThat(items.get(1).getScore()).isEqualTo(100.0);

        // Rank 3: Assessed 50.0%
        assertThat(items.get(2).getJobId()).isEqualTo(50L);
        assertThat(items.get(2).getScore()).isEqualTo(50.0);

        // Rank 4: Assessed 0.0% still ranks ahead of unassessed jobs
        assertThat(items.get(3).getJobId()).isEqualTo(15L);
        assertThat(items.get(3).getScore()).isEqualTo(0.0);
        assertThat(items.get(3).getAssessmentStatus())
                .isEqualTo(CandidateJobRecommendationItem.MatchAssessmentStatus.ASSESSED);

        // Rank 5 & 6: Unassessed jobs remain visible at the end, ordered by jobId ASC (5, 25)
        assertThat(items.get(4).getJobId()).isEqualTo(5L);
        assertThat(items.get(4).getScore()).isNull();
        assertThat(items.get(4).getAssessmentStatus())
                .isEqualTo(CandidateJobRecommendationItem.MatchAssessmentStatus.INSUFFICIENT_REQUIREMENTS);
        assertThat(items.get(5).getJobId()).isEqualTo(25L);
        assertThat(items.get(5).getScore()).isNull();
        assertThat(items.get(5).getAssessmentStatus())
                .isEqualTo(CandidateJobRecommendationItem.MatchAssessmentStatus.INSUFFICIENT_REQUIREMENTS);
    }

    @Test
    @DisplayName("7. Top-K limit is strictly respected")
    void topKLimitStrictlyRespected() {
        Job job1 = createJob(1L, "Job 1", "Requires Java.", JobStatus.OPEN);
        Job job2 = createJob(2L, "Job 2", "Requires Java.", JobStatus.OPEN);
        Job job3 = createJob(3L, "Job 3", "Requires Java.", JobStatus.OPEN);

        when(profileService.getCandidateProfile(100L)).thenReturn(sampleCandidate);
        when(jobRepository.findByStatus(JobStatus.OPEN)).thenReturn(List.of(job1, job2, job3));
        when(skillRepository.findAll()).thenReturn(sampleSkillCatalog);

        CandidateJobRecommendationResult result = recommendationService.recommendJobsForCandidate(100L, 2);

        assertThat(result.getTotalEvaluated()).isEqualTo(3);
        assertThat(result.getReturnedCount()).isEqualTo(2);
        assertThat(result.getRecommendations()).hasSize(2);
    }

    @Test
    @DisplayName("8. Non-candidate user throws IllegalArgumentException")
    void nonCandidateThrowsException() {
        when(profileService.getCandidateProfile(999L))
                .thenThrow(new IllegalArgumentException("User with ID 999 does not have CANDIDATE role"));

        assertThatThrownBy(() -> recommendationService.recommendJobsForCandidate(999L, 10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not have CANDIDATE role");
    }
}
