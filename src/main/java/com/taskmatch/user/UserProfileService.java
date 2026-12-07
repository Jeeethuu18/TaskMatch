package com.taskmatch.user;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserProfileService {

    private static final Logger log = LoggerFactory.getLogger(UserProfileService.class);

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;

    public UserProfileService(UserRepository userRepository, UserProfileRepository userProfileRepository) {
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
    }

    @Transactional(readOnly = true)
    public UserProfile getProfile(Long userId) {
        return userProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Profile not found for user ID: " + userId));
    }

    @Transactional
    public UserProfile createProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));

        if (userProfileRepository.existsByUserId(userId)) {
            throw new IllegalStateException("User already has a profile with user ID: " + userId);
        }

        UserProfile profile = new UserProfile(user);
        UserProfile savedProfile = userProfileRepository.save(profile);
        log.info("Created user profile for userId={}", userId);
        return savedProfile;
    }

    @Transactional
    public UserProfile updateBasicInfo(Long userId, String firstName, String lastName, String phone, String location, String bio) {
        UserProfile profile = getProfile(userId);
        profile.updateBasicInfo(firstName, lastName, phone, location, bio);
        UserProfile savedProfile = userProfileRepository.save(profile);
        log.info("Updated basic profile information for userId={}", userId);
        return savedProfile;
    }

    @Transactional
    public UserProfile updateProfessionalInfo(Long userId, Integer yearsOfExperience, String currentJobTitle, String education) {
        if (yearsOfExperience != null && yearsOfExperience < 0) {
            throw new IllegalArgumentException("Years of experience must be non-negative");
        }
        UserProfile profile = getProfile(userId);
        profile.updateProfessionalInfo(yearsOfExperience, currentJobTitle, education);
        UserProfile savedProfile = userProfileRepository.save(profile);
        log.info("Updated professional profile information for userId={}", userId);
        return savedProfile;
    }
}
