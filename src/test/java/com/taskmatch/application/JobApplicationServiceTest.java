package com.taskmatch.application;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.job.EmploymentType;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.job.JobStatus;
import com.taskmatch.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobApplicationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private JobRepository jobRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @InjectMocks
    private JobApplicationService jobApplicationService;

    private User testUser;
    private Job testJob;
    private JobApplication testApplication;

    @BeforeEach
    void setUp() {
        testUser = new User("candidate@example.com", "passwordHash", Role.CANDIDATE);
        testUser.setId(10L);

        testJob = new Job("Backend Engineer", "Develop REST APIs", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN);
        testJob.setId(20L);

        testApplication = new JobApplication(testUser, testJob, ApplicationStatus.APPLIED);
        testApplication.setId(100L);
    }

    @Nested
    @DisplayName("apply Tests")
    class ApplyTests {

        @Test
        @DisplayName("1. Should apply successfully when user and job exist and no duplicate")
        void shouldApplySuccessfully() {
            when(userRepository.findById(10L)).thenReturn(Optional.of(testUser));
            when(jobRepository.findById(20L)).thenReturn(Optional.of(testJob));
            when(jobApplicationRepository.existsByUserIdAndJobId(10L, 20L)).thenReturn(false);
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> {
                JobApplication app = inv.getArgument(0);
                app.setId(101L);
                return app;
            });

            JobApplication result = jobApplicationService.apply(10L, 20L);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(101L);
            assertThat(result.getUser()).isEqualTo(testUser);
            assertThat(result.getJob()).isEqualTo(testJob);
            assertThat(result.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
            verify(jobApplicationRepository).save(any(JobApplication.class));
            verify(jobRepository, never()).save(any());
        }

        @Test
        @DisplayName("2. Should reject null userId with IllegalArgumentException")
        void shouldRejectNullUserId() {
            assertThatThrownBy(() -> jobApplicationService.apply(null, 20L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("User ID must not be null");

            verify(jobApplicationRepository, never()).save(any());
        }

        @Test
        @DisplayName("3. Should reject null jobId with IllegalArgumentException")
        void shouldRejectNullJobId() {
            assertThatThrownBy(() -> jobApplicationService.apply(10L, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Job ID must not be null");

            verify(jobApplicationRepository, never()).save(any());
        }

        @Test
        @DisplayName("4. Should reject when user not found with ResourceNotFoundException")
        void shouldRejectWhenUserNotFound() {
            when(userRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> jobApplicationService.apply(99L, 20L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("User not found with ID: 99");

            verify(jobApplicationRepository, never()).save(any());
        }

        @Test
        @DisplayName("5. Should reject when job not found with ResourceNotFoundException")
        void shouldRejectWhenJobNotFound() {
            when(userRepository.findById(10L)).thenReturn(Optional.of(testUser));
            when(jobRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> jobApplicationService.apply(10L, 99L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Job not found with ID: 99");

            verify(jobApplicationRepository, never()).save(any());
        }

        @Test
        @DisplayName("6. Should reject duplicate application with IllegalStateException")
        void shouldRejectDuplicateApplication() {
            when(userRepository.findById(10L)).thenReturn(Optional.of(testUser));
            when(jobRepository.findById(20L)).thenReturn(Optional.of(testJob));
            when(jobApplicationRepository.existsByUserIdAndJobId(10L, 20L)).thenReturn(true);

            assertThatThrownBy(() -> jobApplicationService.apply(10L, 20L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("User has already applied for this job");

            verify(jobApplicationRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("Retrieval Tests")
    class RetrievalTests {

        @Test
        @DisplayName("7. Should get application by ID")
        void shouldGetApplicationById() {
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));

            JobApplication result = jobApplicationService.getApplication(100L);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(100L);
            assertThat(result.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        }

        @Test
        @DisplayName("8. Should throw ResourceNotFoundException when application not found by ID")
        void shouldThrowWhenApplicationNotFound() {
            when(jobApplicationRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> jobApplicationService.getApplication(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Job application not found with ID: 999");
        }

        @Test
        @DisplayName("Should reject null applicationId for getApplication")
        void shouldRejectNullApplicationIdForGetApplication() {
            assertThatThrownBy(() -> jobApplicationService.getApplication(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Application ID must not be null");
        }

        @Test
        @DisplayName("9. Should get applications by user ID")
        void shouldGetApplicationsByUser() {
            when(userRepository.existsById(10L)).thenReturn(true);
            when(jobApplicationRepository.findByUserId(10L)).thenReturn(List.of(testApplication));

            List<JobApplication> results = jobApplicationService.getApplicationsByUser(10L);

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getId()).isEqualTo(100L);
        }

        @Test
        @DisplayName("10. Should reject when user not found for getApplicationsByUser")
        void shouldRejectWhenUserNotFoundForUserApplications() {
            when(userRepository.existsById(99L)).thenReturn(false);

            assertThatThrownBy(() -> jobApplicationService.getApplicationsByUser(99L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("User not found with ID: 99");

            verify(jobApplicationRepository, never()).findByUserId(any());
        }

        @Test
        @DisplayName("Should reject null userId for getApplicationsByUser")
        void shouldRejectNullUserIdForGetApplicationsByUser() {
            assertThatThrownBy(() -> jobApplicationService.getApplicationsByUser(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("User ID must not be null");
        }

        @Test
        @DisplayName("11. Should get applications by job ID")
        void shouldGetApplicationsByJob() {
            when(jobRepository.existsById(20L)).thenReturn(true);
            when(jobApplicationRepository.findByJobId(20L)).thenReturn(List.of(testApplication));

            List<JobApplication> results = jobApplicationService.getApplicationsByJob(20L);

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getId()).isEqualTo(100L);
        }

        @Test
        @DisplayName("12. Should reject when job not found for getApplicationsByJob")
        void shouldRejectWhenJobNotFoundForJobApplications() {
            when(jobRepository.existsById(99L)).thenReturn(false);

            assertThatThrownBy(() -> jobApplicationService.getApplicationsByJob(99L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Job not found with ID: 99");

            verify(jobApplicationRepository, never()).findByJobId(any());
        }

        @Test
        @DisplayName("Should reject null jobId for getApplicationsByJob")
        void shouldRejectNullJobIdForGetApplicationsByJob() {
            assertThatThrownBy(() -> jobApplicationService.getApplicationsByJob(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Job ID must not be null");
        }

        @Test
        @DisplayName("Should get paginated applications by job ID")
        void shouldGetPaginatedApplicationsByJob() {
            Pageable pageable = PageRequest.of(0, 10);
            Page<JobApplication> page = new PageImpl<>(List.of(testApplication), pageable, 1);
            when(jobRepository.existsById(20L)).thenReturn(true);
            when(jobApplicationRepository.findByJobId(20L, pageable)).thenReturn(page);

            Page<JobApplication> result = jobApplicationService.getApplicationsByJob(20L, pageable);

            assertThat(result).isNotNull();
            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getTotalElements()).isEqualTo(1);
            assertThat(result.getContent().get(0).getId()).isEqualTo(100L);
        }

        @Test
        @DisplayName("Should reject null jobId for paginated getApplicationsByJob")
        void shouldRejectNullJobIdForPaginatedApplicationsByJob() {
            Pageable pageable = PageRequest.of(0, 10);
            assertThatThrownBy(() -> jobApplicationService.getApplicationsByJob(null, pageable))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Job ID must not be null");
        }

        @Test
        @DisplayName("Should reject null pageable for getApplicationsByJob")
        void shouldRejectNullPageableForPaginatedApplicationsByJob() {
            assertThatThrownBy(() -> jobApplicationService.getApplicationsByJob(20L, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Pageable must not be null");
        }

        @Test
        @DisplayName("Should reject when job not found for paginated getApplicationsByJob")
        void shouldRejectWhenJobNotFoundForPaginatedApplicationsByJob() {
            Pageable pageable = PageRequest.of(0, 10);
            when(jobRepository.existsById(99L)).thenReturn(false);

            assertThatThrownBy(() -> jobApplicationService.getApplicationsByJob(99L, pageable))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Job not found with ID: 99");

            verify(jobApplicationRepository, never()).findByJobId(any(), any(Pageable.class));
        }

        @Test
        @DisplayName("13. Should get applications by status")
        void shouldGetApplicationsByStatus() {
            when(jobApplicationRepository.findByStatus(ApplicationStatus.APPLIED))
                    .thenReturn(List.of(testApplication));

            List<JobApplication> results = jobApplicationService.getApplicationsByStatus(ApplicationStatus.APPLIED);

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        }

        @Test
        @DisplayName("Should reject null status for getApplicationsByStatus")
        void shouldRejectNullStatusForGetApplicationsByStatus() {
            assertThatThrownBy(() -> jobApplicationService.getApplicationsByStatus(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Application status must not be null");
        }

        @Test
        @DisplayName("Should get paginated applications by status")
        void shouldGetPaginatedApplicationsByStatus() {
            Pageable pageable = PageRequest.of(0, 10);
            Page<JobApplication> page = new PageImpl<>(List.of(testApplication), pageable, 1);
            when(jobApplicationRepository.findByStatus(ApplicationStatus.APPLIED, pageable)).thenReturn(page);

            Page<JobApplication> result = jobApplicationService.getApplicationsByStatus(ApplicationStatus.APPLIED, pageable);

            assertThat(result).isNotNull();
            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getTotalElements()).isEqualTo(1);
            assertThat(result.getContent().get(0).getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        }

        @Test
        @DisplayName("Should reject null status for paginated getApplicationsByStatus")
        void shouldRejectNullStatusForPaginatedApplicationsByStatus() {
            Pageable pageable = PageRequest.of(0, 10);
            assertThatThrownBy(() -> jobApplicationService.getApplicationsByStatus(null, pageable))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Application status must not be null");
        }

        @Test
        @DisplayName("Should reject null pageable for paginated getApplicationsByStatus")
        void shouldRejectNullPageableForPaginatedApplicationsByStatus() {
            assertThatThrownBy(() -> jobApplicationService.getApplicationsByStatus(ApplicationStatus.APPLIED, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Pageable must not be null");
        }

        @Test
        @DisplayName("14. Should get application by user and job")
        void shouldGetApplicationByUserAndJob() {
            when(userRepository.existsById(10L)).thenReturn(true);
            when(jobRepository.existsById(20L)).thenReturn(true);
            when(jobApplicationRepository.findByUserIdAndJobId(10L, 20L)).thenReturn(Optional.of(testApplication));

            JobApplication result = jobApplicationService.getApplicationByUserAndJob(10L, 20L);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(100L);
        }

        @Test
        @DisplayName("15. Should throw ResourceNotFoundException when application by user and job not found")
        void shouldThrowWhenUserJobApplicationNotFound() {
            when(userRepository.existsById(10L)).thenReturn(true);
            when(jobRepository.existsById(20L)).thenReturn(true);
            when(jobApplicationRepository.findByUserIdAndJobId(10L, 20L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> jobApplicationService.getApplicationByUserAndJob(10L, 20L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Application not found for user ID: 10 and job ID: 20");
        }

        @Test
        @DisplayName("Should reject null IDs for getApplicationByUserAndJob")
        void shouldRejectNullIdsForGetApplicationByUserAndJob() {
            assertThatThrownBy(() -> jobApplicationService.getApplicationByUserAndJob(null, 20L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("User ID must not be null");

            assertThatThrownBy(() -> jobApplicationService.getApplicationByUserAndJob(10L, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Job ID must not be null");
        }

        @Test
        @DisplayName("Should reject when user not found for getApplicationByUserAndJob")
        void shouldRejectWhenUserNotFoundForGetApplicationByUserAndJob() {
            when(userRepository.existsById(99L)).thenReturn(false);

            assertThatThrownBy(() -> jobApplicationService.getApplicationByUserAndJob(99L, 20L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("User not found with ID: 99");
        }

        @Test
        @DisplayName("Should reject when job not found for getApplicationByUserAndJob")
        void shouldRejectWhenJobNotFoundForGetApplicationByUserAndJob() {
            when(userRepository.existsById(10L)).thenReturn(true);
            when(jobRepository.existsById(99L)).thenReturn(false);

            assertThatThrownBy(() -> jobApplicationService.getApplicationByUserAndJob(10L, 99L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Job not found with ID: 99");
        }
    }

    @Nested
    @DisplayName("Status Update Tests")
    class StatusUpdateTests {

        @Test
        @DisplayName("16. Should move APPLIED to UNDER_REVIEW")
        void shouldMoveAppliedToUnderReview() {
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

            JobApplication updated = jobApplicationService.updateStatus(100L, ApplicationStatus.UNDER_REVIEW);

            assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
            verify(jobApplicationRepository).save(testApplication);
        }

        @Test
        @DisplayName("17. Should move APPLIED to WITHDRAWN")
        void shouldMoveAppliedToWithdrawn() {
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

            JobApplication updated = jobApplicationService.updateStatus(100L, ApplicationStatus.WITHDRAWN);

            assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
            verify(jobApplicationRepository).save(testApplication);
        }

        @Test
        @DisplayName("18. Should move UNDER_REVIEW to SHORTLISTED")
        void shouldMoveUnderReviewToShortlisted() {
            testApplication.setStatus(ApplicationStatus.UNDER_REVIEW);
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

            JobApplication updated = jobApplicationService.updateStatus(100L, ApplicationStatus.SHORTLISTED);

            assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.SHORTLISTED);
            verify(jobApplicationRepository).save(testApplication);
        }

        @Test
        @DisplayName("19. Should move UNDER_REVIEW to REJECTED")
        void shouldMoveUnderReviewToRejected() {
            testApplication.setStatus(ApplicationStatus.UNDER_REVIEW);
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

            JobApplication updated = jobApplicationService.updateStatus(100L, ApplicationStatus.REJECTED);

            assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.REJECTED);
            verify(jobApplicationRepository).save(testApplication);
        }

        @Test
        @DisplayName("20. Should move UNDER_REVIEW to WITHDRAWN")
        void shouldMoveUnderReviewToWithdrawn() {
            testApplication.setStatus(ApplicationStatus.UNDER_REVIEW);
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

            JobApplication updated = jobApplicationService.updateStatus(100L, ApplicationStatus.WITHDRAWN);

            assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
            verify(jobApplicationRepository).save(testApplication);
        }

        @Test
        @DisplayName("21. Should move SHORTLISTED to ACCEPTED")
        void shouldMoveShortlistedToAccepted() {
            testApplication.setStatus(ApplicationStatus.SHORTLISTED);
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

            JobApplication updated = jobApplicationService.updateStatus(100L, ApplicationStatus.ACCEPTED);

            assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.ACCEPTED);
            verify(jobApplicationRepository).save(testApplication);
        }

        @Test
        @DisplayName("22. Should move SHORTLISTED to REJECTED")
        void shouldMoveShortlistedToRejected() {
            testApplication.setStatus(ApplicationStatus.SHORTLISTED);
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

            JobApplication updated = jobApplicationService.updateStatus(100L, ApplicationStatus.REJECTED);

            assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.REJECTED);
            verify(jobApplicationRepository).save(testApplication);
        }

        @Test
        @DisplayName("23. Should move SHORTLISTED to WITHDRAWN")
        void shouldMoveShortlistedToWithdrawn() {
            testApplication.setStatus(ApplicationStatus.SHORTLISTED);
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

            JobApplication updated = jobApplicationService.updateStatus(100L, ApplicationStatus.WITHDRAWN);

            assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
            verify(jobApplicationRepository).save(testApplication);
        }

        @Test
        @DisplayName("24. Should allow same status transition harmlessly for all statuses")
        void shouldAllowSameStatusTransition() {
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

            // APPLIED -> APPLIED
            JobApplication updated = jobApplicationService.updateStatus(100L, ApplicationStatus.APPLIED);
            assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.APPLIED);

            // UNDER_REVIEW -> UNDER_REVIEW
            testApplication.setStatus(ApplicationStatus.UNDER_REVIEW);
            updated = jobApplicationService.updateStatus(100L, ApplicationStatus.UNDER_REVIEW);
            assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.UNDER_REVIEW);

            // SHORTLISTED -> SHORTLISTED
            testApplication.setStatus(ApplicationStatus.SHORTLISTED);
            updated = jobApplicationService.updateStatus(100L, ApplicationStatus.SHORTLISTED);
            assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.SHORTLISTED);

            // ACCEPTED -> ACCEPTED
            testApplication.setStatus(ApplicationStatus.ACCEPTED);
            updated = jobApplicationService.updateStatus(100L, ApplicationStatus.ACCEPTED);
            assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.ACCEPTED);

            // REJECTED -> REJECTED
            testApplication.setStatus(ApplicationStatus.REJECTED);
            updated = jobApplicationService.updateStatus(100L, ApplicationStatus.REJECTED);
            assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.REJECTED);

            // WITHDRAWN -> WITHDRAWN
            testApplication.setStatus(ApplicationStatus.WITHDRAWN);
            updated = jobApplicationService.updateStatus(100L, ApplicationStatus.WITHDRAWN);
            assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);

            verify(jobRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should preserve parent Job state and never call jobRepository.save when updating status")
        void shouldPreserveParentJobWhenUpdatingStatus() {
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

            jobApplicationService.updateStatus(100L, ApplicationStatus.UNDER_REVIEW);

            assertThat(testJob.getStatus()).isEqualTo(JobStatus.OPEN);
            verify(jobRepository, never()).save(any());
        }

        @Test
        @DisplayName("25. Should reject invalid status transitions with IllegalStateException")
        void shouldRejectInvalidStatusTransition() {
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));

            // APPLIED -> SHORTLISTED
            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.SHORTLISTED))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from APPLIED to SHORTLISTED");

            // APPLIED -> ACCEPTED
            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.ACCEPTED))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from APPLIED to ACCEPTED");

            // APPLIED -> REJECTED
            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.REJECTED))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from APPLIED to REJECTED");

            testApplication.setStatus(ApplicationStatus.UNDER_REVIEW);
            // UNDER_REVIEW -> ACCEPTED
            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.ACCEPTED))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from UNDER_REVIEW to ACCEPTED");

            // UNDER_REVIEW -> APPLIED
            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.APPLIED))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from UNDER_REVIEW to APPLIED");

            testApplication.setStatus(ApplicationStatus.SHORTLISTED);
            // SHORTLISTED -> UNDER_REVIEW
            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.UNDER_REVIEW))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from SHORTLISTED to UNDER_REVIEW");

            // SHORTLISTED -> APPLIED
            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.APPLIED))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from SHORTLISTED to APPLIED");
        }

        @Test
        @DisplayName("26. Should reject any transition from REJECTED with IllegalStateException")
        void shouldRejectTransitionFromRejected() {
            testApplication.setStatus(ApplicationStatus.REJECTED);
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));

            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.APPLIED))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from REJECTED to APPLIED");

            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.UNDER_REVIEW))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from REJECTED to UNDER_REVIEW");

            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.SHORTLISTED))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from REJECTED to SHORTLISTED");

            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.ACCEPTED))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from REJECTED to ACCEPTED");

            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.WITHDRAWN))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from REJECTED to WITHDRAWN");
        }

        @Test
        @DisplayName("27. Should reject any transition from ACCEPTED with IllegalStateException")
        void shouldRejectTransitionFromAccepted() {
            testApplication.setStatus(ApplicationStatus.ACCEPTED);
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));

            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.APPLIED))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from ACCEPTED to APPLIED");

            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.UNDER_REVIEW))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from ACCEPTED to UNDER_REVIEW");

            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.SHORTLISTED))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from ACCEPTED to SHORTLISTED");

            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.REJECTED))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from ACCEPTED to REJECTED");

            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.WITHDRAWN))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from ACCEPTED to WITHDRAWN");
        }

        @Test
        @DisplayName("28. Should reject any transition from WITHDRAWN with IllegalStateException")
        void shouldRejectTransitionFromWithdrawn() {
            testApplication.setStatus(ApplicationStatus.WITHDRAWN);
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));

            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.APPLIED))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from WITHDRAWN to APPLIED");

            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.UNDER_REVIEW))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from WITHDRAWN to UNDER_REVIEW");

            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.SHORTLISTED))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from WITHDRAWN to SHORTLISTED");

            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.ACCEPTED))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from WITHDRAWN to ACCEPTED");

            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, ApplicationStatus.REJECTED))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from WITHDRAWN to REJECTED");
        }

        @Test
        @DisplayName("29. Should reject null newStatus with IllegalArgumentException")
        void shouldRejectNullNewStatus() {
            assertThatThrownBy(() -> jobApplicationService.updateStatus(100L, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("New application status must not be null");

            verify(jobApplicationRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject null applicationId for updateStatus")
        void shouldRejectNullApplicationIdForUpdateStatus() {
            assertThatThrownBy(() -> jobApplicationService.updateStatus(null, ApplicationStatus.UNDER_REVIEW))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Application ID must not be null");

            verify(jobApplicationRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("Withdraw Tests")
    class WithdrawTests {

        @Test
        @DisplayName("30. Should withdraw APPLIED application")
        void shouldWithdrawAppliedApplication() {
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

            JobApplication withdrawn = jobApplicationService.withdrawApplication(100L);

            assertThat(withdrawn.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
            verify(jobApplicationRepository).save(testApplication);
        }

        @Test
        @DisplayName("31. Should withdraw UNDER_REVIEW application")
        void shouldWithdrawUnderReviewApplication() {
            testApplication.setStatus(ApplicationStatus.UNDER_REVIEW);
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

            JobApplication withdrawn = jobApplicationService.withdrawApplication(100L);

            assertThat(withdrawn.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
            verify(jobApplicationRepository).save(testApplication);
        }

        @Test
        @DisplayName("32. Should withdraw SHORTLISTED application")
        void shouldWithdrawShortlistedApplication() {
            testApplication.setStatus(ApplicationStatus.SHORTLISTED);
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

            JobApplication withdrawn = jobApplicationService.withdrawApplication(100L);

            assertThat(withdrawn.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
            verify(jobApplicationRepository).save(testApplication);
        }

        @Test
        @DisplayName("33. Should reject withdraw from REJECTED with IllegalStateException")
        void shouldRejectWithdrawFromRejected() {
            testApplication.setStatus(ApplicationStatus.REJECTED);
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));

            assertThatThrownBy(() -> jobApplicationService.withdrawApplication(100L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from REJECTED to WITHDRAWN");

            verify(jobApplicationRepository, never()).save(any());
        }

        @Test
        @DisplayName("34. Should reject withdraw from ACCEPTED with IllegalStateException")
        void shouldRejectWithdrawFromAccepted() {
            testApplication.setStatus(ApplicationStatus.ACCEPTED);
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));

            assertThatThrownBy(() -> jobApplicationService.withdrawApplication(100L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition application status from ACCEPTED to WITHDRAWN");

            verify(jobApplicationRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should allow withdraw from WITHDRAWN application as harmless same-status transition")
        void shouldAllowWithdrawFromWithdrawnApplication() {
            testApplication.setStatus(ApplicationStatus.WITHDRAWN);
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

            JobApplication withdrawn = jobApplicationService.withdrawApplication(100L);

            assertThat(withdrawn.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
            verify(jobApplicationRepository).save(testApplication);
        }

        @Test
        @DisplayName("Should reject null applicationId for withdrawApplication")
        void shouldRejectNullApplicationIdForWithdrawApplication() {
            assertThatThrownBy(() -> jobApplicationService.withdrawApplication(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Application ID must not be null");

            verify(jobApplicationRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should preserve parent Job state and never call jobRepository.save when withdrawing")
        void shouldPreserveParentJobWhenWithdrawing() {
            when(jobApplicationRepository.findById(100L)).thenReturn(Optional.of(testApplication));
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

            jobApplicationService.withdrawApplication(100L);

            assertThat(testJob.getStatus()).isEqualTo(JobStatus.OPEN);
            verify(jobRepository, never()).save(any());
        }
    }
}
