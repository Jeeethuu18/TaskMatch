package com.taskmatch.recommendation;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserProfileRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Service responsible for aggregating and building standardized {@link RecommendationProfile} instances
 * for candidates and employees from the core user, profile, skill, and assignment repositories.
 */
@Service
public class RecommendationProfileService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;

    public RecommendationProfileService(UserRepository userRepository,
                                        UserProfileRepository userProfileRepository,
                                        UserSkillRepository userSkillRepository) {
        this(userRepository, userProfileRepository, userSkillRepository, null);
    }

    @Autowired
    public RecommendationProfileService(UserRepository userRepository,
                                        UserProfileRepository userProfileRepository,
                                        UserSkillRepository userSkillRepository,
                                        @Autowired(required = false) TaskAssignmentRepository taskAssignmentRepository) {
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
        this.userSkillRepository = userSkillRepository;
        this.taskAssignmentRepository = taskAssignmentRepository;
    }

    @Transactional(readOnly = true)
    public RecommendationProfile getCandidateProfile(Long candidateId) {
        if (candidateId == null) {
            throw new IllegalArgumentException("Candidate ID must not be null");
        }
        User user = userRepository.findById(candidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found with ID: " + candidateId));

        if (user.getRole() != Role.CANDIDATE) {
            throw new IllegalArgumentException("User with ID " + candidateId + " does not have CANDIDATE role");
        }

        return buildProfile(user);
    }

    @Transactional(readOnly = true)
    public RecommendationProfile getEmployeeProfile(Long employeeId) {
        if (employeeId == null) {
            throw new IllegalArgumentException("Employee ID must not be null");
        }
        User user = userRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + employeeId));

        if (user.getRole() != Role.EMPLOYEE) {
            throw new IllegalArgumentException("User with ID " + employeeId + " does not have EMPLOYEE role");
        }

        return buildProfile(user);
    }

    @Transactional(readOnly = true)
    public List<RecommendationProfile> getAllCandidateProfiles() {
        List<User> candidates = userRepository.findByRole(Role.CANDIDATE);
        return buildProfilesInBulk(candidates, false);
    }

    @Transactional(readOnly = true)
    public List<RecommendationProfile> getAllEmployeeProfiles() {
        List<User> employees = userRepository.findByRole(Role.EMPLOYEE);
        return buildProfilesInBulk(employees, true);
    }

    private List<RecommendationProfile> buildProfilesInBulk(List<User> users, boolean includeAssignments) {
        if (users == null || users.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> userIds = users.stream().map(User::getId).toList();

        Map<Long, UserProfile> profilesByUserId = new HashMap<>();
        List<UserProfile> profiles = userProfileRepository.findByUserIdIn(userIds);
        if (profiles != null) {
            for (UserProfile up : profiles) {
                if (up != null && up.getUser() != null && up.getUser().getId() != null) {
                    profilesByUserId.putIfAbsent(up.getUser().getId(), up);
                }
            }
        }

        Map<Long, List<UserSkill>> skillsByUserId = new HashMap<>();
        List<UserSkill> allSkills = userSkillRepository.findByUserIdInWithSkill(userIds);
        if (allSkills != null) {
            for (UserSkill us : allSkills) {
                if (us != null && us.getUser() != null && us.getUser().getId() != null) {
                    skillsByUserId.computeIfAbsent(us.getUser().getId(), k -> new ArrayList<>()).add(us);
                }
            }
        }

        Map<Long, List<TaskAssignment>> assignmentsByEmployeeId = Collections.emptyMap();
        if (includeAssignments && taskAssignmentRepository != null) {
            assignmentsByEmployeeId = new HashMap<>();
            List<TaskAssignment> allAssignments = taskAssignmentRepository.findByEmployeeIdInWithTask(userIds);
            if (allAssignments != null) {
                for (TaskAssignment ta : allAssignments) {
                    if (ta != null && ta.getEmployee() != null && ta.getEmployee().getId() != null) {
                        assignmentsByEmployeeId
                                .computeIfAbsent(ta.getEmployee().getId(), k -> new ArrayList<>())
                                .add(ta);
                    }
                }
            }
        }

        List<RecommendationProfile> results = new ArrayList<>(users.size());
        for (User user : users) {
            UserProfile up = profilesByUserId.get(user.getId());
            List<UserSkill> userSkills = skillsByUserId.getOrDefault(user.getId(), Collections.emptyList());
            List<TaskAssignment> assignments = (user.getRole() == Role.EMPLOYEE)
                    ? assignmentsByEmployeeId.getOrDefault(user.getId(), Collections.emptyList())
                    : Collections.emptyList();
            results.add(assembleProfile(user, up, userSkills, assignments));
        }
        return results;
    }

    private RecommendationProfile buildProfile(User user) {
        UserProfile up = userProfileRepository.findByUserId(user.getId()).orElse(null);
        List<UserSkill> userSkills = userSkillRepository.findByUserId(user.getId());
        List<TaskAssignment> assignments = (user.getRole() == Role.EMPLOYEE && taskAssignmentRepository != null)
                ? taskAssignmentRepository.findByEmployeeId(user.getId())
                : Collections.emptyList();
        return assembleProfile(user, up, userSkills, assignments);
    }

    private RecommendationProfile assembleProfile(User user,
                                                  UserProfile up,
                                                  List<UserSkill> userSkills,
                                                  List<TaskAssignment> assignments) {
        RecommendationProfile profile = new RecommendationProfile(user.getId(), user.getEmail(), user.getRole());

        // Basic and professional info from UserProfile
        if (up != null) {
            profile.setFirstName(up.getFirstName());
            profile.setLastName(up.getLastName());
            profile.setCurrentJobTitle(up.getCurrentJobTitle());
            profile.setYearsOfExperience(up.getYearsOfExperience());
            profile.setEducation(up.getEducation());
            profile.setLocation(up.getLocation());
            profile.setBio(up.getBio());
        }

        // Skills
        Map<String, Integer> skillsMap = new HashMap<>();
        if (userSkills != null) {
            for (UserSkill us : userSkills) {
                if (us.getSkill() != null && us.getSkill().getName() != null) {
                    skillsMap.put(us.getSkill().getName(), us.getProficiency());
                }
            }
        }
        profile.setSkills(skillsMap);

        // Employee Workload (if applicable)
        if (user.getRole() == Role.EMPLOYEE && assignments != null) {
            int activeTasks = 0;
            int activeHours = 0;
            for (TaskAssignment ta : assignments) {
                if (ta.getTask() != null) {
                    TaskStatus status = ta.getTask().getStatus();
                    if (status == TaskStatus.TODO || status == TaskStatus.IN_PROGRESS) {
                        activeTasks++;
                        Integer hours = ta.getTask().getEstimatedHours();
                        activeHours += (hours != null ? hours : 0);
                    }
                }
            }
            profile.setActiveTasksCount(activeTasks);
            profile.setActiveEstimatedHours(activeHours);
        }

        return profile;
    }
}
