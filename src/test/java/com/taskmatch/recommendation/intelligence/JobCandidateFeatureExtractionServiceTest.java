package com.taskmatch.recommendation.intelligence;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.job.EmploymentType;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.job.JobStatus;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserProfileRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("JobCandidateFeatureExtractionService Tests")
class JobCandidateFeatureExtractionServiceTest {

    @Mock
    private JobRepository jobRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private SkillRepository skillRepository;

    private JobCandidateFeatureExtractor extractor;
    private JobCandidateFeatureExtractionService service;

    private Job testJob;
    private User candidate1;
    private User candidate2;

    @BeforeEach
    void setUp() {
        extractor = new JobCandidateFeatureExtractor();
        service = new JobCandidateFeatureExtractionService(
                jobRepository,
                userRepository,
                userProfileRepository,
                userSkillRepository,
                skillRepository,
                extractor
        );

        testJob = new Job("Java Backend Lead", "Looking for Spring Boot and Docker expert",
                "New York, NY", EmploymentType.FULL_TIME, JobStatus.OPEN);
        testJob.setId(10L);

        candidate1 = new User("cand1@test.com", "pw", Role.CANDIDATE);
        candidate1.setId(101L);

        candidate2 = new User("cand2@test.com", "pw", Role.CANDIDATE);
        candidate2.setId(102L);
    }

    @Test
    @DisplayName("Should extract features for a single candidate successfully")
    void testExtractFeaturesSingleCandidate() {
        when(jobRepository.findById(10L)).thenReturn(Optional.of(testJob));
        when(userRepository.findById(101L)).thenReturn(Optional.of(candidate1));

        UserProfile profile = new UserProfile(candidate1);
        profile.updateBasicInfo("John", "Doe", "123", "New York, NY", "Experienced engineer");
        profile.updateProfessionalInfo(5, "Java Dev", "BSc");
        when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(profile));

        UserSkill skill = new UserSkill(candidate1, new Skill("Java"), 4);
        when(userSkillRepository.findByUserId(101L)).thenReturn(List.of(skill));

        JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                .requiredSkill("Java", 4)
                .minimumExperience(3)
                .location("New York, NY")
                .build();

        JobCandidateFeatureExtractionResult result = service.extractFeatures(10L, 101L, reqs);

        assertNotNull(result);
        assertEquals(10L, result.getJobId());
        assertEquals(101L, result.getCandidateId());
        assertEquals(1.0, result.getSkillCoverage());
        assertEquals(1.0, result.getSkillProficiency());
        assertEquals(1.0, result.getExperienceAlignment());
        assertEquals(1.0, result.getLocationAlignment());
    }

    @Test
    @DisplayName("Should reject user when role is not CANDIDATE")
    void testExtractFeaturesNonCandidateRoleThrows() {
        User employee = new User("emp@test.com", "pw", Role.EMPLOYEE);
        employee.setId(201L);

        when(jobRepository.findById(10L)).thenReturn(Optional.of(testJob));
        when(userRepository.findById(201L)).thenReturn(Optional.of(employee));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                service.extractFeatures(10L, 201L, null));
        assertTrue(ex.getMessage().contains("does not have CANDIDATE role"));
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when Job or Candidate does not exist")
    void testNotFoundThrows() {
        when(jobRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.extractFeatures(999L, 101L, null));

        when(jobRepository.findById(10L)).thenReturn(Optional.of(testJob));
        when(userRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.extractFeatures(10L, 999L, null));
    }

    @Test
    @DisplayName("Should bulk extract features for specified candidate IDs avoiding N+1 queries")
    void testExtractFeaturesForCandidatesBulk() {
        when(jobRepository.findById(10L)).thenReturn(Optional.of(testJob));
        when(userRepository.findAllById(List.of(101L, 102L))).thenReturn(List.of(candidate1, candidate2));

        UserProfile p1 = new UserProfile(candidate1);
        p1.updateBasicInfo("C1", "Doe", null, "New York, NY", null);
        UserProfile p2 = new UserProfile(candidate2);
        p2.updateBasicInfo("C2", "Smith", null, "London, UK", null);
        when(userProfileRepository.findByUserIdIn(List.of(101L, 102L))).thenReturn(List.of(p1, p2));

        UserSkill s1 = new UserSkill(candidate1, new Skill("Java"), 4);
        UserSkill s2 = new UserSkill(candidate2, new Skill("Python"), 3);
        when(userSkillRepository.findByUserIdInWithSkill(List.of(101L, 102L))).thenReturn(List.of(s1, s2));

        JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                .requiredSkill("Java", 4)
                .location("New York, NY")
                .build();

        List<JobCandidateFeatureExtractionResult> results = service.extractFeaturesForCandidates(
                10L, List.of(101L, 102L), reqs);

        assertEquals(2, results.size());
        assertEquals(101L, results.get(0).getCandidateId());
        assertEquals(1.0, results.get(0).getSkillCoverage());
        assertEquals(1.0, results.get(0).getLocationAlignment());

        assertEquals(102L, results.get(1).getCandidateId());
        assertEquals(0.0, results.get(1).getSkillCoverage());
        assertEquals(0.0, results.get(1).getLocationAlignment());

        // Verify single bulk calls were made (no N+1)
        verify(userRepository, times(1)).findAllById(anyList());
        verify(userProfileRepository, times(1)).findByUserIdIn(anyList());
        verify(userSkillRepository, times(1)).findByUserIdInWithSkill(anyList());
    }

    @Test
    @DisplayName("Should preserve candidate ordering specified in input candidateIds")
    void testExtractFeaturesForCandidatesPreservesOrder() {
        when(jobRepository.findById(10L)).thenReturn(Optional.of(testJob));
        // Requested order: [102L, 101L]
        when(userRepository.findAllById(List.of(102L, 101L))).thenReturn(List.of(candidate1, candidate2));
        when(userProfileRepository.findByUserIdIn(List.of(102L, 101L))).thenReturn(List.of());
        when(userSkillRepository.findByUserIdInWithSkill(List.of(102L, 101L))).thenReturn(List.of());

        List<JobCandidateFeatureExtractionResult> results = service.extractFeaturesForCandidates(
                10L, List.of(102L, 101L), null);

        assertEquals(2, results.size());
        assertEquals(102L, results.get(0).getCandidateId());
        assertEquals(101L, results.get(1).getCandidateId());
    }

    @Test
    @DisplayName("Should extract features for all candidates sorted deterministically by ID ascending")
    void testExtractFeaturesForAllCandidatesOrdersByIdAscending() {
        User candidate3 = new User("cand3@test.com", "pw", Role.CANDIDATE);
        candidate3.setId(103L);

        when(jobRepository.findById(10L)).thenReturn(Optional.of(testJob));
        // Return unordered list from repository
        when(userRepository.findByRole(Role.CANDIDATE)).thenReturn(List.of(candidate3, candidate1, candidate2));
        when(userProfileRepository.findByUserIdIn(List.of(101L, 102L, 103L))).thenReturn(List.of());
        when(userSkillRepository.findByUserIdInWithSkill(List.of(101L, 102L, 103L))).thenReturn(List.of());

        List<JobCandidateFeatureExtractionResult> results = service.extractFeaturesForAllCandidates(10L, null);

        assertEquals(3, results.size());
        assertEquals(101L, results.get(0).getCandidateId());
        assertEquals(102L, results.get(1).getCandidateId());
        assertEquals(103L, results.get(2).getCandidateId());
    }

    @Test
    @DisplayName("Should return empty list when candidateIds is empty or no candidates exist")
    void testEmptyCandidates() {
        List<JobCandidateFeatureExtractionResult> r1 = service.extractFeaturesForCandidates(10L, List.of(), null);
        assertTrue(r1.isEmpty());

        when(jobRepository.findById(10L)).thenReturn(Optional.of(testJob));
        when(userRepository.findByRole(Role.CANDIDATE)).thenReturn(List.of());

        List<JobCandidateFeatureExtractionResult> r2 = service.extractFeaturesForAllCandidates(10L, null);
        assertTrue(r2.isEmpty());
    }

    @Test
    @DisplayName("Should automatically load fallback known skills from skillRepository when needed")
    void testFallbackSkillRepositoryLoading() {
        when(jobRepository.findById(10L)).thenReturn(Optional.of(testJob));
        when(userRepository.findById(101L)).thenReturn(Optional.of(candidate1));
        when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.empty());
        when(userSkillRepository.findByUserId(101L)).thenReturn(List.of());

        when(skillRepository.findAll()).thenReturn(List.of(
                new Skill("Java"), new Skill("Spring Boot"), new Skill("Docker")
        ));

        // Requirements without explicit keywords or fallback skills
        JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder().build();

        JobCandidateFeatureExtractionResult result = service.extractFeatures(10L, 101L, reqs);

        assertNotNull(result);
        verify(skillRepository, times(1)).findAll();
    }
}
