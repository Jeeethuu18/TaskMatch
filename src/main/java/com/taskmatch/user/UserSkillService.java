package com.taskmatch.user;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserSkillService {

    private static final Logger log = LoggerFactory.getLogger(UserSkillService.class);

    private final UserRepository userRepository;
    private final SkillRepository skillRepository;
    private final UserSkillRepository userSkillRepository;

    public UserSkillService(
            UserRepository userRepository,
            SkillRepository skillRepository,
            UserSkillRepository userSkillRepository
    ) {
        this.userRepository = userRepository;
        this.skillRepository = skillRepository;
        this.userSkillRepository = userSkillRepository;
    }

    @Transactional
    public UserSkill addSkill(Long userId, Long skillId, Integer proficiency) {
        validateProficiency(proficiency);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));

        Skill skill = skillRepository.findById(skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found with ID: " + skillId));

        if (userSkillRepository.existsByUserIdAndSkillId(userId, skillId)) {
            throw new IllegalStateException("User already has skill with ID: " + skillId);
        }

        UserSkill userSkill = new UserSkill(user, skill, proficiency);
        UserSkill savedUserSkill = userSkillRepository.save(userSkill);
        log.info("Added skill to user: userId={}, skillId={}, proficiency={}", userId, skillId, proficiency);
        return savedUserSkill;
    }

    @Transactional(readOnly = true)
    public List<UserSkill> getUserSkills(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("User not found with ID: " + userId);
        }
        return userSkillRepository.findByUserId(userId);
    }

    @Transactional(readOnly = true)
    public UserSkill getUserSkill(Long userId, Long skillId) {
        return userSkillRepository.findByUserIdAndSkillId(userId, skillId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User skill not found for user ID: " + userId + " and skill ID: " + skillId
                ));
    }

    @Transactional
    public UserSkill updateSkillProficiency(Long userId, Long skillId, Integer proficiency) {
        validateProficiency(proficiency);
        UserSkill userSkill = getUserSkill(userId, skillId);
        userSkill.updateProficiency(proficiency);
        UserSkill savedUserSkill = userSkillRepository.save(userSkill);
        log.info("Updated skill proficiency: userId={}, skillId={}, proficiency={}", userId, skillId, proficiency);
        return savedUserSkill;
    }

    @Transactional
    public void removeSkill(Long userId, Long skillId) {
        UserSkill userSkill = getUserSkill(userId, skillId);
        userSkillRepository.delete(userSkill);
        log.info("Removed skill from user: userId={}, skillId={}", userId, skillId);
    }

    private void validateProficiency(Integer proficiency) {
        if (proficiency == null || proficiency < 1 || proficiency > 5) {
            throw new IllegalArgumentException("Proficiency must be between 1 and 5");
        }
    }
}
