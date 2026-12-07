package com.taskmatch.application;

import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.job.EmploymentType;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.job.JobStatus;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.user.UserProfileRepository;
import com.taskmatch.user.UserSkillRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class JobApplicationRepositoryTest {

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JobRepository jobRepository;

    @Autowired(required = false)
    private UserSkillRepository userSkillRepository;

    @Autowired(required = false)
    private UserProfileRepository userProfileRepository;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @BeforeEach
    void setUp() {
        jobApplicationRepository.deleteAll();
        if (userProfileRepository != null) {
            userProfileRepository.deleteAll();
        }
        if (userSkillRepository != null) {
            userSkillRepository.deleteAll();
        }
        jobRepository.deleteAll();
        userRepository.deleteAll();
    }

    private User createUser(String email) {
        User user = new User(email, "hashedPassword123", Role.CANDIDATE);
        return userRepository.saveAndFlush(user);
    }

    private Job createJob(String title) {
        Job job = new Job(title, "Description for " + title, "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN);
        return jobRepository.saveAndFlush(job);
    }

    @Test
    @DisplayName("1. Should persist application successfully with valid user, job, status, and timestamps")
    void shouldPersistApplicationSuccessfully() {
        User user = createUser("candidate1@example.com");
        Job job = createJob("Software Engineer");

        JobApplication application = new JobApplication(user, job, ApplicationStatus.APPLIED);
        JobApplication saved = jobApplicationRepository.saveAndFlush(application);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getUser().getId()).isEqualTo(user.getId());
        assertThat(saved.getJob().getId()).isEqualTo(job.getId());
        assertThat(saved.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(saved.getAppliedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("2. Should retrieve application by ID")
    void shouldRetrieveApplicationById() {
        User user = createUser("candidate2@example.com");
        Job job = createJob("Backend Engineer");

        JobApplication saved = jobApplicationRepository.saveAndFlush(
                new JobApplication(user, job, ApplicationStatus.APPLIED)
        );

        Optional<JobApplication> retrieved = jobApplicationRepository.findById(saved.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getId()).isEqualTo(saved.getId());
        assertThat(retrieved.get().getStatus()).isEqualTo(ApplicationStatus.APPLIED);
    }

    @Test
    @DisplayName("3. Should persist application with correct User and Job associations")
    void shouldPersistApplicationWithCorrectUserAndJob() {
        User user = createUser("candidate3@example.com");
        Job job = createJob("Frontend Engineer");

        JobApplication saved = jobApplicationRepository.saveAndFlush(
                new JobApplication(user, job, ApplicationStatus.APPLIED)
        );

        Optional<JobApplication> found = jobApplicationRepository.findById(saved.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getUser().getId()).isEqualTo(user.getId());
        assertThat(found.get().getUser().getEmail()).isEqualTo("candidate3@example.com");
        assertThat(found.get().getJob().getId()).isEqualTo(job.getId());
        assertThat(found.get().getJob().getTitle()).isEqualTo("Frontend Engineer");
    }

    @Test
    @DisplayName("4. Should find applications by User ID")
    void shouldFindByUserId() {
        User user1 = createUser("user1@example.com");
        User user2 = createUser("user2@example.com");
        Job job1 = createJob("Job 1");
        Job job2 = createJob("Job 2");
        Job job3 = createJob("Job 3");

        jobApplicationRepository.saveAndFlush(new JobApplication(user1, job1, ApplicationStatus.APPLIED));
        jobApplicationRepository.saveAndFlush(new JobApplication(user1, job2, ApplicationStatus.UNDER_REVIEW));
        jobApplicationRepository.saveAndFlush(new JobApplication(user2, job3, ApplicationStatus.SHORTLISTED));

        List<JobApplication> user1Apps = jobApplicationRepository.findByUserId(user1.getId());
        assertThat(user1Apps).hasSize(2);
        assertThat(user1Apps).extracting(app -> app.getJob().getTitle())
                .containsExactlyInAnyOrder("Job 1", "Job 2");

        List<JobApplication> user2Apps = jobApplicationRepository.findByUserId(user2.getId());
        assertThat(user2Apps).hasSize(1);
        assertThat(user2Apps.get(0).getJob().getTitle()).isEqualTo("Job 3");
    }

    @Test
    @DisplayName("5. Should find applications by Job ID")
    void shouldFindByJobId() {
        User user1 = createUser("applicant1@example.com");
        User user2 = createUser("applicant2@example.com");
        User user3 = createUser("applicant3@example.com");
        Job job1 = createJob("DevOps Engineer");
        Job job2 = createJob("Security Engineer");

        jobApplicationRepository.saveAndFlush(new JobApplication(user1, job1, ApplicationStatus.APPLIED));
        jobApplicationRepository.saveAndFlush(new JobApplication(user2, job1, ApplicationStatus.SHORTLISTED));
        jobApplicationRepository.saveAndFlush(new JobApplication(user3, job2, ApplicationStatus.APPLIED));

        List<JobApplication> job1Apps = jobApplicationRepository.findByJobId(job1.getId());
        assertThat(job1Apps).hasSize(2);
        assertThat(job1Apps).extracting(app -> app.getUser().getEmail())
                .containsExactlyInAnyOrder("applicant1@example.com", "applicant2@example.com");

        List<JobApplication> job2Apps = jobApplicationRepository.findByJobId(job2.getId());
        assertThat(job2Apps).hasSize(1);
        assertThat(job2Apps.get(0).getUser().getEmail()).isEqualTo("applicant3@example.com");
    }

    @Test
    @DisplayName("6. Should find application by User ID and Job ID")
    void shouldFindByUserIdAndJobId() {
        User user = createUser("candidate6@example.com");
        Job job = createJob("Data Engineer");

        jobApplicationRepository.saveAndFlush(new JobApplication(user, job, ApplicationStatus.APPLIED));

        Optional<JobApplication> found = jobApplicationRepository.findByUserIdAndJobId(user.getId(), job.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getUser().getId()).isEqualTo(user.getId());
        assertThat(found.get().getJob().getId()).isEqualTo(job.getId());

        Optional<JobApplication> notFound = jobApplicationRepository.findByUserIdAndJobId(user.getId(), 99999L);
        assertThat(notFound).isEmpty();
    }

    @Test
    @DisplayName("7. Should check exists by User ID and Job ID")
    void shouldCheckExistsByUserIdAndJobId() {
        User user = createUser("candidate7@example.com");
        Job appliedJob = createJob("QA Engineer");
        Job unappliedJob = createJob("Cloud Architect");

        jobApplicationRepository.saveAndFlush(new JobApplication(user, appliedJob, ApplicationStatus.APPLIED));

        boolean existsApplied = jobApplicationRepository.existsByUserIdAndJobId(user.getId(), appliedJob.getId());
        boolean existsUnapplied = jobApplicationRepository.existsByUserIdAndJobId(user.getId(), unappliedJob.getId());

        assertThat(existsApplied).isTrue();
        assertThat(existsUnapplied).isFalse();
    }

    @Test
    @DisplayName("8. Should find applications by status")
    void shouldFindByStatus() {
        User user1 = createUser("status1@example.com");
        User user2 = createUser("status2@example.com");
        User user3 = createUser("status3@example.com");
        Job job1 = createJob("Role 1");
        Job job2 = createJob("Role 2");
        Job job3 = createJob("Role 3");

        jobApplicationRepository.saveAndFlush(new JobApplication(user1, job1, ApplicationStatus.APPLIED));
        jobApplicationRepository.saveAndFlush(new JobApplication(user2, job2, ApplicationStatus.APPLIED));
        jobApplicationRepository.saveAndFlush(new JobApplication(user3, job3, ApplicationStatus.REJECTED));

        List<JobApplication> appliedList = jobApplicationRepository.findByStatus(ApplicationStatus.APPLIED);
        assertThat(appliedList).hasSize(2);
        assertThat(appliedList).allMatch(app -> app.getStatus() == ApplicationStatus.APPLIED);

        List<JobApplication> rejectedList = jobApplicationRepository.findByStatus(ApplicationStatus.REJECTED);
        assertThat(rejectedList).hasSize(1);
        assertThat(rejectedList.get(0).getStatus()).isEqualTo(ApplicationStatus.REJECTED);

        List<JobApplication> acceptedList = jobApplicationRepository.findByStatus(ApplicationStatus.ACCEPTED);
        assertThat(acceptedList).isEmpty();
    }

    @Test
    @DisplayName("9. Should find applications by Job ID and status")
    void shouldFindByJobIdAndStatus() {
        User user1 = createUser("jobstat1@example.com");
        User user2 = createUser("jobstat2@example.com");
        User user3 = createUser("jobstat3@example.com");
        Job job1 = createJob("Target Job");
        Job job2 = createJob("Other Job");

        jobApplicationRepository.saveAndFlush(new JobApplication(user1, job1, ApplicationStatus.SHORTLISTED));
        jobApplicationRepository.saveAndFlush(new JobApplication(user2, job1, ApplicationStatus.APPLIED));
        jobApplicationRepository.saveAndFlush(new JobApplication(user3, job2, ApplicationStatus.SHORTLISTED));

        List<JobApplication> shortlistedForJob1 = jobApplicationRepository.findByJobIdAndStatus(
                job1.getId(), ApplicationStatus.SHORTLISTED
        );
        assertThat(shortlistedForJob1).hasSize(1);
        assertThat(shortlistedForJob1.get(0).getUser().getEmail()).isEqualTo("jobstat1@example.com");
    }

    @Test
    @DisplayName("10. Should reject duplicate user and job application due to unique constraint")
    void shouldRejectDuplicateUserJobApplication() {
        User user = createUser("unique.applicant@example.com");
        Job job = createJob("Unique Job");

        jobApplicationRepository.saveAndFlush(new JobApplication(user, job, ApplicationStatus.APPLIED));

        JobApplication duplicate = new JobApplication(user, job, ApplicationStatus.UNDER_REVIEW);
        assertThatThrownBy(() -> jobApplicationRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("11. Should update application status successfully")
    void shouldUpdateApplicationStatus() {
        User user = createUser("update.status@example.com");
        Job job = createJob("Status Test Job");

        JobApplication saved = jobApplicationRepository.saveAndFlush(
                new JobApplication(user, job, ApplicationStatus.APPLIED)
        );

        saved.updateStatus(ApplicationStatus.UNDER_REVIEW);
        JobApplication updated = jobApplicationRepository.saveAndFlush(saved);

        assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.UNDER_REVIEW);

        Optional<JobApplication> refetched = jobApplicationRepository.findById(saved.getId());
        assertThat(refetched).isPresent();
        assertThat(refetched.get().getStatus()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
    }

    @Test
    @DisplayName("12. Should create and refresh timestamps on update")
    void shouldCreateAndRefreshTimestamps() throws InterruptedException {
        User user = createUser("timestamps@example.com");
        Job job = createJob("Timestamp Job");

        JobApplication saved = jobApplicationRepository.saveAndFlush(
                new JobApplication(user, job, ApplicationStatus.APPLIED)
        );

        LocalDateTime initialAppliedAt = saved.getAppliedAt();
        LocalDateTime initialUpdatedAt = saved.getUpdatedAt();

        assertThat(initialAppliedAt).isNotNull();
        assertThat(initialUpdatedAt).isNotNull();

        Thread.sleep(25);

        saved.updateStatus(ApplicationStatus.SHORTLISTED);
        JobApplication updated = jobApplicationRepository.saveAndFlush(saved);

        assertThat(updated.getAppliedAt()).isEqualTo(initialAppliedAt);
        assertThat(updated.getUpdatedAt()).isAfterOrEqualTo(initialUpdatedAt);
    }

    @Test
    @DisplayName("13. Should validate null user through Bean Validation")
    void shouldValidateNullUser() {
        Job job = createJob("Validation Job");
        JobApplication nullUserApp = new JobApplication(null, job, ApplicationStatus.APPLIED);

        Set<ConstraintViolation<JobApplication>> violations = validator.validate(nullUserApp);
        assertThat(violations).isNotEmpty();
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("user"));
    }

    @Test
    @DisplayName("14. Should validate null job through Bean Validation")
    void shouldValidateNullJob() {
        User user = createUser("nulljob@example.com");
        JobApplication nullJobApp = new JobApplication(user, null, ApplicationStatus.APPLIED);

        Set<ConstraintViolation<JobApplication>> violations = validator.validate(nullJobApp);
        assertThat(violations).isNotEmpty();
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("job"));
    }

    @Test
    @DisplayName("15. Should validate null status through Bean Validation")
    void shouldValidateNullStatus() {
        User user = createUser("nullstatus@example.com");
        Job job = createJob("Null Status Job");
        JobApplication nullStatusApp = new JobApplication(user, job, null);

        Set<ConstraintViolation<JobApplication>> violations = validator.validate(nullStatusApp);
        assertThat(violations).isNotEmpty();
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("status"));
    }

    @Test
    @DisplayName("16. Should satisfy equals, hashCode, and toString safely without recursive loops")
    void shouldSatisfyEqualsHashCodeAndToString() {
        User user = createUser("equals@example.com");
        Job job = createJob("Equals Job");

        JobApplication app1 = jobApplicationRepository.saveAndFlush(
                new JobApplication(user, job, ApplicationStatus.APPLIED)
        );
        JobApplication app2 = jobApplicationRepository.findById(app1.getId()).orElseThrow();

        assertThat(app1).isEqualTo(app2);
        assertThat(app1.hashCode()).isEqualTo(app2.hashCode());

        String toStringResult = app1.toString();
        assertThat(toStringResult).contains("JobApplication{");
        assertThat(toStringResult).contains("id=" + app1.getId());
        assertThat(toStringResult).contains("userId=" + user.getId());
        assertThat(toStringResult).contains("jobId=" + job.getId());
        assertThat(toStringResult).contains("status=APPLIED");
    }

    @Test
    @DisplayName("17. Should paginate applications by Job ID correctly with Pageable")
    void shouldPaginateApplicationsByJobId() {
        Job targetJob = createJob("Paginated Job");
        for (int i = 1; i <= 5; i++) {
            User user = createUser("pagejob" + i + "@example.com");
            jobApplicationRepository.saveAndFlush(new JobApplication(user, targetJob, ApplicationStatus.APPLIED));
        }

        Pageable page0 = PageRequest.of(0, 2, Sort.by(Sort.Direction.ASC, "id"));
        Page<JobApplication> result0 = jobApplicationRepository.findByJobId(targetJob.getId(), page0);
        assertThat(result0.getContent()).hasSize(2);
        assertThat(result0.getTotalElements()).isEqualTo(5);
        assertThat(result0.getTotalPages()).isEqualTo(3);
        assertThat(result0.getNumber()).isEqualTo(0);

        Pageable page1 = PageRequest.of(1, 2, Sort.by(Sort.Direction.ASC, "id"));
        Page<JobApplication> result1 = jobApplicationRepository.findByJobId(targetJob.getId(), page1);
        assertThat(result1.getContent()).hasSize(2);
        assertThat(result1.getNumber()).isEqualTo(1);

        Pageable page2 = PageRequest.of(2, 2, Sort.by(Sort.Direction.ASC, "id"));
        Page<JobApplication> result2 = jobApplicationRepository.findByJobId(targetJob.getId(), page2);
        assertThat(result2.getContent()).hasSize(1);
        assertThat(result2.getNumber()).isEqualTo(2);

        Pageable page3 = PageRequest.of(3, 2, Sort.by(Sort.Direction.ASC, "id"));
        Page<JobApplication> result3 = jobApplicationRepository.findByJobId(targetJob.getId(), page3);
        assertThat(result3.getContent()).isEmpty();
        assertThat(result3.getTotalElements()).isEqualTo(5);
    }

    @Test
    @DisplayName("18. Should paginate applications by status correctly with Pageable")
    void shouldPaginateApplicationsByStatus() {
        Job job = createJob("Status Paginated Job");
        for (int i = 1; i <= 4; i++) {
            User user = createUser("pagestat" + i + "@example.com");
            jobApplicationRepository.saveAndFlush(new JobApplication(user, job, ApplicationStatus.SHORTLISTED));
        }

        Pageable pageable = PageRequest.of(0, 3, Sort.by(Sort.Direction.ASC, "id"));
        Page<JobApplication> result = jobApplicationRepository.findByStatus(ApplicationStatus.SHORTLISTED, pageable);
        assertThat(result.getContent()).hasSize(3);
        assertThat(result.getTotalElements()).isEqualTo(4);
        assertThat(result.getTotalPages()).isEqualTo(2);
        assertThat(result.getContent()).allMatch(app -> app.getStatus() == ApplicationStatus.SHORTLISTED);
    }

    @Test
    @DisplayName("19. Should return empty page when no applications match jobId or status")
    void shouldReturnEmptyPageWhenNoApplicationsMatch() {
        Page<JobApplication> emptyJobPage = jobApplicationRepository.findByJobId(99999L, PageRequest.of(0, 10));
        assertThat(emptyJobPage.getContent()).isEmpty();
        assertThat(emptyJobPage.getTotalElements()).isEqualTo(0);

        Page<JobApplication> emptyStatusPage = jobApplicationRepository.findByStatus(ApplicationStatus.ACCEPTED, PageRequest.of(0, 10));
        assertThat(emptyStatusPage.getContent()).isEmpty();
        assertThat(emptyStatusPage.getTotalElements()).isEqualTo(0);
    }
}
