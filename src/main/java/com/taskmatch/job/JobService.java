package com.taskmatch.job;

import com.taskmatch.common.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class JobService {

    private static final Logger log = LoggerFactory.getLogger(JobService.class);

    private final JobRepository jobRepository;

    public JobService(JobRepository jobRepository) {
        this.jobRepository = jobRepository;
    }

    @Transactional
    public Job createJob(String title, String description, String location, EmploymentType employmentType, JobStatus status) {
        validateJobFields(title, description, location, employmentType, status);
        Job job = new Job(title, description, location, employmentType, status);
        Job savedJob = jobRepository.save(job);
        log.info("Created job vacancy: jobId={}, title={}, status={}", savedJob.getId(), savedJob.getTitle(), savedJob.getStatus());
        return savedJob;
    }

    @Transactional(readOnly = true)
    public Job getJob(Long jobId) {
        return jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));
    }

    @Transactional(readOnly = true)
    public List<Job> getAllJobs() {
        return jobRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<Job> getJobsByStatus(JobStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Job status must not be null");
        }
        return jobRepository.findByStatus(status);
    }

    @Transactional(readOnly = true)
    public List<Job> getJobsByEmploymentType(EmploymentType employmentType) {
        if (employmentType == null) {
            throw new IllegalArgumentException("Employment type must not be null");
        }
        return jobRepository.findByEmploymentType(employmentType);
    }

    @Transactional(readOnly = true)
    public List<Job> getJobsByLocation(String location) {
        if (location == null || location.isBlank()) {
            throw new IllegalArgumentException("Location must not be blank");
        }
        return jobRepository.findByLocationIgnoreCase(location);
    }

    @Transactional(readOnly = true)
    public List<Job> getJobsByStatusAndEmploymentType(JobStatus status, EmploymentType employmentType) {
        if (status == null || employmentType == null) {
            throw new IllegalArgumentException("Status and employment type must not be null");
        }
        return jobRepository.findByStatusAndEmploymentType(status, employmentType);
    }

    @Transactional
    public Job updateJob(Long jobId, String title, String description, String location, EmploymentType employmentType, JobStatus status) {
        validateJobFields(title, description, location, employmentType, status);
        Job job = getJob(jobId);

        validateStateTransition(job.getStatus(), status);

        job.setTitle(title);
        job.setDescription(description);
        job.setLocation(location);
        job.setEmploymentType(employmentType);
        job.setStatus(status);

        Job savedJob = jobRepository.save(job);
        log.info("Updated job vacancy: jobId={}, status={}", savedJob.getId(), savedJob.getStatus());
        return savedJob;
    }

    @Transactional
    public Job openJob(Long jobId) {
        Job job = getJob(jobId);
        validateStateTransition(job.getStatus(), JobStatus.OPEN);
        job.setStatus(JobStatus.OPEN);
        Job savedJob = jobRepository.save(job);
        log.info("Opened job vacancy: jobId={}", jobId);
        return savedJob;
    }

    @Transactional
    public Job closeJob(Long jobId) {
        Job job = getJob(jobId);
        validateStateTransition(job.getStatus(), JobStatus.CLOSED);
        job.setStatus(JobStatus.CLOSED);
        Job savedJob = jobRepository.save(job);
        log.info("Closed job vacancy: jobId={}", jobId);
        return savedJob;
    }

    private void validateJobFields(String title, String description, String location, EmploymentType employmentType, JobStatus status) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Title is required and must not be blank");
        }
        if (title.length() > 150) {
            throw new IllegalArgumentException("Title must not exceed 150 characters");
        }
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Description is required and must not be blank");
        }
        if (location != null && location.length() > 150) {
            throw new IllegalArgumentException("Location must not exceed 150 characters");
        }
        if (employmentType == null) {
            throw new IllegalArgumentException("Employment type is required");
        }
        if (status == null) {
            throw new IllegalArgumentException("Job status is required");
        }
    }

    private void validateStateTransition(JobStatus currentStatus, JobStatus newStatus) {
        if (currentStatus == newStatus) {
            return;
        }
        if (currentStatus == JobStatus.DRAFT && newStatus == JobStatus.CLOSED) {
            throw new IllegalStateException("Cannot transition job directly from DRAFT to CLOSED");
        }
    }
}
