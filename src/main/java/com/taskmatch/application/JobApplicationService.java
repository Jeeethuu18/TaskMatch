package com.taskmatch.application;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.User;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.notification.NotificationService;
import com.taskmatch.notification.NotificationType;
import com.taskmatch.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class JobApplicationService {

    private static final Logger log = LoggerFactory.getLogger(JobApplicationService.class);

    private final UserRepository userRepository;
    private final JobRepository jobRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final NotificationService notificationService;

    public JobApplicationService(UserRepository userRepository,
                                 JobRepository jobRepository,
                                 JobApplicationRepository jobApplicationRepository) {
        this(userRepository, jobRepository, jobApplicationRepository, null);
    }

    @Autowired
    public JobApplicationService(UserRepository userRepository,
                                 JobRepository jobRepository,
                                 JobApplicationRepository jobApplicationRepository,
                                 @Autowired(required = false) NotificationService notificationService) {
        this.userRepository = userRepository;
        this.jobRepository = jobRepository;
        this.jobApplicationRepository = jobApplicationRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public JobApplication apply(Long userId, Long jobId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID must not be null");
        }
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID must not be null");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));

        if (jobApplicationRepository.existsByUserIdAndJobId(userId, jobId)) {
            throw new IllegalStateException("User has already applied for this job");
        }

        JobApplication application = new JobApplication(user, job, ApplicationStatus.APPLIED);
        JobApplication saved = jobApplicationRepository.save(application);
        log.info("Submitted job application: applicationId={}, jobId={}, userId={}", saved.getId(), jobId, userId);
        return saved;
    }

    @Transactional(readOnly = true)
    public JobApplication getApplication(Long applicationId) {
        if (applicationId == null) {
            throw new IllegalArgumentException("Application ID must not be null");
        }
        return jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found with ID: " + applicationId));
    }

    @Transactional(readOnly = true)
    public List<JobApplication> getApplicationsByUser(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID must not be null");
        }
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("User not found with ID: " + userId);
        }
        return jobApplicationRepository.findByUserId(userId);
    }

    @Transactional(readOnly = true)
    public List<JobApplication> getApplicationsByJob(Long jobId) {
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID must not be null");
        }
        if (!jobRepository.existsById(jobId)) {
            throw new ResourceNotFoundException("Job not found with ID: " + jobId);
        }
        return jobApplicationRepository.findByJobId(jobId);
    }

    @Transactional(readOnly = true)
    public Page<JobApplication> getApplicationsByJob(Long jobId, Pageable pageable) {
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID must not be null");
        }
        if (pageable == null) {
            throw new IllegalArgumentException("Pageable must not be null");
        }
        if (!jobRepository.existsById(jobId)) {
            throw new ResourceNotFoundException("Job not found with ID: " + jobId);
        }
        return jobApplicationRepository.findByJobId(jobId, pageable);
    }

    @Transactional(readOnly = true)
    public List<JobApplication> getApplicationsByStatus(ApplicationStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Application status must not be null");
        }
        return jobApplicationRepository.findByStatus(status);
    }

    @Transactional(readOnly = true)
    public Page<JobApplication> getApplicationsByStatus(ApplicationStatus status, Pageable pageable) {
        if (status == null) {
            throw new IllegalArgumentException("Application status must not be null");
        }
        if (pageable == null) {
            throw new IllegalArgumentException("Pageable must not be null");
        }
        return jobApplicationRepository.findByStatus(status, pageable);
    }

    @Transactional(readOnly = true)
    public JobApplication getApplicationByUserAndJob(Long userId, Long jobId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID must not be null");
        }
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID must not be null");
        }
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("User not found with ID: " + userId);
        }
        if (!jobRepository.existsById(jobId)) {
            throw new ResourceNotFoundException("Job not found with ID: " + jobId);
        }
        return jobApplicationRepository.findByUserIdAndJobId(userId, jobId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Application not found for user ID: " + userId + " and job ID: " + jobId
                ));
    }

    @Transactional
    public JobApplication updateStatus(Long applicationId, ApplicationStatus newStatus) {
        if (applicationId == null) {
            throw new IllegalArgumentException("Application ID must not be null");
        }
        if (newStatus == null) {
            throw new IllegalArgumentException("New application status must not be null");
        }

        JobApplication application = getApplication(applicationId);
        validateStatusTransition(application.getStatus(), newStatus);
        application.updateStatus(newStatus);
        JobApplication saved = jobApplicationRepository.save(application);
        log.info("Updated job application status: applicationId={}, newStatus={}", applicationId, newStatus);
        sendApplicationStatusNotification(saved, newStatus);
        return saved;
    }

    private void sendApplicationStatusNotification(JobApplication application, ApplicationStatus newStatus) {
        if (notificationService == null || application.getUser() == null) {
            return;
        }
        try {
            String jobTitle = (application.getJob() != null && application.getJob().getTitle() != null)
                    ? application.getJob().getTitle()
                    : "Job";
            String title = "Application Status Updated";
            String message = "Your application for " + jobTitle + " has been updated to: " + newStatus;
            notificationService.createNotification(application.getUser().getId(), NotificationType.APPLICATION_STATUS_CHANGED, title, message);
        } catch (Exception e) {
            log.error("Failed to create notification for application status update: applicationId={}", application.getId(), e);
        }
    }

    @Transactional
    public JobApplication withdrawApplication(Long applicationId) {
        return updateStatus(applicationId, ApplicationStatus.WITHDRAWN);
    }

    private void validateStatusTransition(ApplicationStatus current, ApplicationStatus target) {
        if (current == target) {
            return;
        }

        boolean valid = switch (current) {
            case APPLIED -> target == ApplicationStatus.UNDER_REVIEW || target == ApplicationStatus.WITHDRAWN;
            case UNDER_REVIEW -> target == ApplicationStatus.SHORTLISTED
                    || target == ApplicationStatus.REJECTED
                    || target == ApplicationStatus.WITHDRAWN;
            case SHORTLISTED -> target == ApplicationStatus.ACCEPTED
                    || target == ApplicationStatus.REJECTED
                    || target == ApplicationStatus.WITHDRAWN;
            case REJECTED, ACCEPTED, WITHDRAWN -> false;
        };

        if (!valid) {
            throw new IllegalStateException("Cannot transition application status from " + current + " to " + target);
        }
    }
}
