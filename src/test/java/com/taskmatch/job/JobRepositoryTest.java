package com.taskmatch.job;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class JobRepositoryTest {

    @Autowired
    private JobRepository jobRepository;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @BeforeEach
    void setUp() {
        jobRepository.deleteAll();
    }

    @Test
    @DisplayName("Should persist Job successfully and assign ID and timestamps")
    void shouldPersistJobSuccessfully() {
        Job job = new Job(
                "Senior Backend Engineer",
                "Design and develop robust scalable microservices.",
                "New York, NY",
                EmploymentType.FULL_TIME,
                JobStatus.OPEN
        );

        Job saved = jobRepository.saveAndFlush(job);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getTitle()).isEqualTo("Senior Backend Engineer");
        assertThat(saved.getDescription()).isEqualTo("Design and develop robust scalable microservices.");
        assertThat(saved.getLocation()).isEqualTo("New York, NY");
        assertThat(saved.getEmploymentType()).isEqualTo(EmploymentType.FULL_TIME);
        assertThat(saved.getStatus()).isEqualTo(JobStatus.OPEN);
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should retrieve a persisted job by ID")
    void shouldRetrieveJobById() {
        Job job = new Job(
                "Frontend Developer",
                "Build modern responsive web applications.",
                "San Francisco, CA",
                EmploymentType.CONTRACT,
                JobStatus.DRAFT
        );
        Job saved = jobRepository.saveAndFlush(job);

        Optional<Job> retrieved = jobRepository.findById(saved.getId());

        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getTitle()).isEqualTo("Frontend Developer");
        assertThat(retrieved.get().getEmploymentType()).isEqualTo(EmploymentType.CONTRACT);
        assertThat(retrieved.get().getStatus()).isEqualTo(JobStatus.DRAFT);
    }

    @Test
    @DisplayName("Should persist job with optional null location")
    void shouldPersistJobWithNullLocation() {
        Job job = new Job(
                "Remote DevOps Specialist",
                "Automate CI/CD pipelines and infrastructure.",
                null,
                EmploymentType.FULL_TIME,
                JobStatus.OPEN
        );

        Job saved = jobRepository.saveAndFlush(job);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getLocation()).isNull();

        Optional<Job> retrieved = jobRepository.findById(saved.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getLocation()).isNull();
    }

    @Test
    @DisplayName("Should filter jobs by status")
    void shouldFindByStatus() {
        jobRepository.saveAndFlush(new Job("Job 1", "Desc 1", "Location A", EmploymentType.FULL_TIME, JobStatus.OPEN));
        jobRepository.saveAndFlush(new Job("Job 2", "Desc 2", "Location B", EmploymentType.PART_TIME, JobStatus.OPEN));
        jobRepository.saveAndFlush(new Job("Job 3", "Desc 3", "Location C", EmploymentType.CONTRACT, JobStatus.CLOSED));

        List<Job> openJobs = jobRepository.findByStatus(JobStatus.OPEN);
        List<Job> closedJobs = jobRepository.findByStatus(JobStatus.CLOSED);
        List<Job> draftJobs = jobRepository.findByStatus(JobStatus.DRAFT);

        assertThat(openJobs).hasSize(2);
        assertThat(closedJobs).hasSize(1);
        assertThat(draftJobs).isEmpty();
    }

    @Test
    @DisplayName("Should filter jobs by employment type")
    void shouldFindByEmploymentType() {
        jobRepository.saveAndFlush(new Job("Job 1", "Desc 1", "Loc", EmploymentType.FULL_TIME, JobStatus.OPEN));
        jobRepository.saveAndFlush(new Job("Job 2", "Desc 2", "Loc", EmploymentType.INTERNSHIP, JobStatus.OPEN));
        jobRepository.saveAndFlush(new Job("Job 3", "Desc 3", "Loc", EmploymentType.INTERNSHIP, JobStatus.DRAFT));

        List<Job> internships = jobRepository.findByEmploymentType(EmploymentType.INTERNSHIP);
        List<Job> freelance = jobRepository.findByEmploymentType(EmploymentType.FREELANCE);

        assertThat(internships).hasSize(2);
        assertThat(freelance).isEmpty();
    }

    @Test
    @DisplayName("Should filter jobs by location case-insensitively")
    void shouldFindByLocationIgnoreCase() {
        jobRepository.saveAndFlush(new Job("Job 1", "Desc 1", "Austin, TX", EmploymentType.FULL_TIME, JobStatus.OPEN));
        jobRepository.saveAndFlush(new Job("Job 2", "Desc 2", "AUSTIN, TX", EmploymentType.CONTRACT, JobStatus.OPEN));
        jobRepository.saveAndFlush(new Job("Job 3", "Desc 3", "Boston, MA", EmploymentType.FULL_TIME, JobStatus.OPEN));

        List<Job> austinMatches = jobRepository.findByLocationIgnoreCase("austin, tx");
        List<Job> nonExistent = jobRepository.findByLocationIgnoreCase("Miami, FL");

        assertThat(austinMatches).hasSize(2);
        assertThat(nonExistent).isEmpty();
    }

    @Test
    @DisplayName("Should filter jobs by both status and employment type")
    void shouldFindByStatusAndEmploymentType() {
        jobRepository.saveAndFlush(new Job("Job 1", "Desc 1", "Loc", EmploymentType.FULL_TIME, JobStatus.OPEN));
        jobRepository.saveAndFlush(new Job("Job 2", "Desc 2", "Loc", EmploymentType.FULL_TIME, JobStatus.CLOSED));
        jobRepository.saveAndFlush(new Job("Job 3", "Desc 3", "Loc", EmploymentType.PART_TIME, JobStatus.OPEN));

        List<Job> openFullTime = jobRepository.findByStatusAndEmploymentType(JobStatus.OPEN, EmploymentType.FULL_TIME);
        List<Job> closedFullTime = jobRepository.findByStatusAndEmploymentType(JobStatus.CLOSED, EmploymentType.FULL_TIME);
        List<Job> closedPartTime = jobRepository.findByStatusAndEmploymentType(JobStatus.CLOSED, EmploymentType.PART_TIME);

        assertThat(openFullTime).hasSize(1);
        assertThat(openFullTime.get(0).getTitle()).isEqualTo("Job 1");
        assertThat(closedFullTime).hasSize(1);
        assertThat(closedFullTime.get(0).getTitle()).isEqualTo("Job 2");
        assertThat(closedPartTime).isEmpty();
    }

    @Test
    @DisplayName("Should update job and refresh updatedAt timestamp while keeping createdAt intact")
    void shouldUpdateJobAndRefreshUpdatedAt() throws InterruptedException {
        Job job = jobRepository.saveAndFlush(new Job(
                "Initial Title",
                "Initial Description",
                "Remote",
                EmploymentType.FULL_TIME,
                JobStatus.DRAFT
        ));

        LocalDateTime initialCreatedAt = job.getCreatedAt();
        LocalDateTime initialUpdatedAt = job.getUpdatedAt();

        Thread.sleep(20);
        job.setTitle("Updated Title");
        job.setStatus(JobStatus.OPEN);
        Job updated = jobRepository.saveAndFlush(job);

        assertThat(updated.getTitle()).isEqualTo("Updated Title");
        assertThat(updated.getStatus()).isEqualTo(JobStatus.OPEN);
        assertThat(updated.getCreatedAt()).isEqualTo(initialCreatedAt);
        assertThat(updated.getUpdatedAt()).isAfterOrEqualTo(initialUpdatedAt);
    }

    @Test
    @DisplayName("Should validate required and length constraints via Bean Validation")
    void shouldValidateJobConstraints() {
        // Blank title
        Job blankTitle = new Job("", "Valid description", "Valid loc", EmploymentType.FULL_TIME, JobStatus.OPEN);
        Set<ConstraintViolation<Job>> titleViolations = validator.validate(blankTitle);
        assertThat(titleViolations).anyMatch(v -> v.getPropertyPath().toString().equals("title"));

        // Null title
        Job nullTitle = new Job(null, "Valid description", "Valid loc", EmploymentType.FULL_TIME, JobStatus.OPEN);
        Set<ConstraintViolation<Job>> nullTitleViolations = validator.validate(nullTitle);
        assertThat(nullTitleViolations).anyMatch(v -> v.getPropertyPath().toString().equals("title"));

        // Over-length title (> 150)
        Job overLengthTitle = new Job("A".repeat(151), "Valid description", "Valid loc", EmploymentType.FULL_TIME, JobStatus.OPEN);
        Set<ConstraintViolation<Job>> overTitleViolations = validator.validate(overLengthTitle);
        assertThat(overTitleViolations).anyMatch(v -> v.getPropertyPath().toString().equals("title"));

        // Blank description
        Job blankDesc = new Job("Valid title", "", "Valid loc", EmploymentType.FULL_TIME, JobStatus.OPEN);
        Set<ConstraintViolation<Job>> descViolations = validator.validate(blankDesc);
        assertThat(descViolations).anyMatch(v -> v.getPropertyPath().toString().equals("description"));

        // Null description
        Job nullDesc = new Job("Valid title", null, "Valid loc", EmploymentType.FULL_TIME, JobStatus.OPEN);
        Set<ConstraintViolation<Job>> nullDescViolations = validator.validate(nullDesc);
        assertThat(nullDescViolations).anyMatch(v -> v.getPropertyPath().toString().equals("description"));

        // Over-length location (> 150)
        Job overLengthLoc = new Job("Valid title", "Valid description", "B".repeat(151), EmploymentType.FULL_TIME, JobStatus.OPEN);
        Set<ConstraintViolation<Job>> locViolations = validator.validate(overLengthLoc);
        assertThat(locViolations).anyMatch(v -> v.getPropertyPath().toString().equals("location"));

        // Null employmentType
        Job nullEmploymentType = new Job("Valid title", "Valid description", "Valid loc", null, JobStatus.OPEN);
        Set<ConstraintViolation<Job>> empViolations = validator.validate(nullEmploymentType);
        assertThat(empViolations).anyMatch(v -> v.getPropertyPath().toString().equals("employmentType"));

        // Null status
        Job nullStatus = new Job("Valid title", "Valid description", "Valid loc", EmploymentType.FULL_TIME, null);
        Set<ConstraintViolation<Job>> statusViolations = validator.validate(nullStatus);
        assertThat(statusViolations).anyMatch(v -> v.getPropertyPath().toString().equals("status"));

        // Valid job
        Job validJob = new Job("Valid title", "Valid description", "Valid loc", EmploymentType.FULL_TIME, JobStatus.OPEN);
        Set<ConstraintViolation<Job>> validViolations = validator.validate(validJob);
        assertThat(validViolations).isEmpty();
    }
}
