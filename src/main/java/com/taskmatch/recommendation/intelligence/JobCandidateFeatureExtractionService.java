package com.taskmatch.recommendation.intelligence;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserProfileRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Database-aware service coordinating repository data retrieval and pure feature extraction.
 *
 * <p>Provides bulk and single candidate feature extraction while strictly avoiding N+1 database queries.
 * Operates in read-only mode and preserves deterministic candidate ordering.</p>
 */
@Service
public class JobCandidateFeatureExtractionService {

    private final JobRepository jobRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final SkillRepository skillRepository;
    private final JobCandidateFeatureExtractor extractor;

    @Autowired
    public JobCandidateFeatureExtractionService(
            JobRepository jobRepository,
            UserRepository userRepository,
            UserProfileRepository userProfileRepository,
            UserSkillRepository userSkillRepository,
            @Autowired(required = false) SkillRepository skillRepository,
            JobCandidateFeatureExtractor extractor) {
        this.jobRepository = Objects.requireNonNull(jobRepository, "JobRepository cannot be null");
        this.userRepository = Objects.requireNonNull(userRepository, "UserRepository cannot be null");
        this.userProfileRepository = Objects.requireNonNull(userProfileRepository, "UserProfileRepository cannot be null");
        this.userSkillRepository = Objects.requireNonNull(userSkillRepository, "UserSkillRepository cannot be null");
        this.skillRepository = skillRepository;
        this.extractor = extractor != null ? extractor : new JobCandidateFeatureExtractor();
    }

    /**
     * Extracts features for a single candidate against a target Job.
     */
    @Transactional(readOnly = true)
    public JobCandidateFeatureExtractionResult extractFeatures(
            Long jobId,
            Long candidateId,
            JobCandidateFeatureRequirements requirements) {
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID cannot be null");
        }
        if (candidateId == null) {
            throw new IllegalArgumentException("Candidate ID cannot be null");
        }

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));

        User candidate = userRepository.findById(candidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found with ID: " + candidateId));

        if (candidate.getRole() != Role.CANDIDATE) {
            throw new IllegalArgumentException("User with ID " + candidateId + " does not have CANDIDATE role");
        }

        UserProfile profile = userProfileRepository.findByUserId(candidateId).orElse(null);
        List<UserSkill> skills = userSkillRepository.findByUserId(candidateId);

        JobCandidateFeatureRequirements effectiveReqs = ensureFallbackKnownSkills(requirements);

        return extractor.extractResult(job, candidate, profile, skills, effectiveReqs);
    }

    /**
     * Extracts features for a specific list of candidates in bulk, avoiding N+1 queries.
     * Preserves the ordering of candidate IDs specified in the input list.
     */
    @Transactional(readOnly = true)
    public List<JobCandidateFeatureExtractionResult> extractFeaturesForCandidates(
            Long jobId,
            List<Long> candidateIds,
            JobCandidateFeatureRequirements requirements) {
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID cannot be null");
        }
        if (candidateIds == null) {
            throw new IllegalArgumentException("Candidate IDs list cannot be null");
        }
        if (candidateIds.isEmpty()) {
            return Collections.emptyList();
        }

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));

        List<Long> distinctIds = candidateIds.stream().filter(Objects::nonNull).distinct().toList();
        if (distinctIds.isEmpty()) {
            return Collections.emptyList();
        }

        // Bulk load all users, profiles, and skills
        Map<Long, User> userMap = new HashMap<>();
        for (User u : userRepository.findAllById(distinctIds)) {
            if (u.getRole() == Role.CANDIDATE) {
                userMap.put(u.getId(), u);
            }
        }

        Map<Long, UserProfile> profileMap = new HashMap<>();
        for (UserProfile up : userProfileRepository.findByUserIdIn(distinctIds)) {
            if (up.getUser() != null) {
                profileMap.put(up.getUser().getId(), up);
            }
        }

        Map<Long, List<UserSkill>> skillMap = new HashMap<>();
        for (UserSkill us : userSkillRepository.findByUserIdInWithSkill(distinctIds)) {
            if (us.getUser() != null) {
                skillMap.computeIfAbsent(us.getUser().getId(), k -> new ArrayList<>()).add(us);
            }
        }

        JobCandidateFeatureRequirements effectiveReqs = ensureFallbackKnownSkills(requirements);

        List<JobCandidateFeatureExtractionResult> results = new ArrayList<>(distinctIds.size());
        for (Long cId : distinctIds) {
            User candidate = userMap.get(cId);
            if (candidate != null) {
                UserProfile profile = profileMap.get(cId);
                List<UserSkill> skills = skillMap.getOrDefault(cId, Collections.emptyList());

                JobCandidateFeatureExtractionResult res = extractor.extractResult(
                        job, candidate, profile, skills, effectiveReqs);
                results.add(res);
            }
        }

        return Collections.unmodifiableList(results);
    }

    /**
     * Extracts features for all eligible candidates in the system for a given Job.
     * Orders results deterministically by candidate ID ascending.
     */
    @Transactional(readOnly = true)
    public List<JobCandidateFeatureExtractionResult> extractFeaturesForAllCandidates(
            Long jobId,
            JobCandidateFeatureRequirements requirements) {
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID cannot be null");
        }

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));

        List<User> candidates = userRepository.findByRole(Role.CANDIDATE);
        if (candidates.isEmpty()) {
            return Collections.emptyList();
        }

        // Deterministic ordering by ID ascending
        List<User> sortedCandidates = new ArrayList<>(candidates);
        sortedCandidates.sort(Comparator.comparing(User::getId));

        List<Long> candidateIds = sortedCandidates.stream().map(User::getId).toList();

        Map<Long, UserProfile> profileMap = new HashMap<>();
        for (UserProfile up : userProfileRepository.findByUserIdIn(candidateIds)) {
            if (up.getUser() != null) {
                profileMap.put(up.getUser().getId(), up);
            }
        }

        Map<Long, List<UserSkill>> skillMap = new HashMap<>();
        for (UserSkill us : userSkillRepository.findByUserIdInWithSkill(candidateIds)) {
            if (us.getUser() != null) {
                skillMap.computeIfAbsent(us.getUser().getId(), k -> new ArrayList<>()).add(us);
            }
        }

        JobCandidateFeatureRequirements effectiveReqs = ensureFallbackKnownSkills(requirements);

        List<JobCandidateFeatureExtractionResult> results = new ArrayList<>(sortedCandidates.size());
        for (User candidate : sortedCandidates) {
            Long cId = candidate.getId();
            UserProfile profile = profileMap.get(cId);
            List<UserSkill> skills = skillMap.getOrDefault(cId, Collections.emptyList());

            JobCandidateFeatureExtractionResult res = extractor.extractResult(
                    job, candidate, profile, skills, effectiveReqs);
            results.add(res);
        }

        return Collections.unmodifiableList(results);
    }

    private JobCandidateFeatureRequirements ensureFallbackKnownSkills(JobCandidateFeatureRequirements reqs) {
        if (reqs == null) {
            reqs = JobCandidateFeatureRequirements.empty();
        }
        if (reqs.getKeywords().isEmpty() && reqs.getFallbackKnownSkills().isEmpty() && skillRepository != null) {
            List<String> allSkillNames = skillRepository.findAll().stream()
                    .map(Skill::getName)
                    .filter(Objects::nonNull)
                    .toList();
            return reqs.withFallbackKnownSkills(allSkillNames);
        }
        return reqs;
    }
}
