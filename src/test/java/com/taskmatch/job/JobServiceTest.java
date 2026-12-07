package com.taskmatch.job;

import com.taskmatch.common.ResourceNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobServiceTest {

    @Mock
    private JobRepository jobRepository;

    @InjectMocks
    private JobService jobService;

    @Nested
    @DisplayName("createJob Tests")
    class CreateJobTests {

        @Test
        @DisplayName("Should successfully create and save a valid job")
        void shouldCreateJobSuccessfully() {
            when(jobRepository.save(any(Job.class))).thenAnswer(inv -> {
                Job job = inv.getArgument(0);
                job.setId(1L);
                return job;
            });

            Job job = jobService.createJob(
                    "Senior Software Engineer",
                    "Build scalable microservices.",
                    "Remote",
                    EmploymentType.FULL_TIME,
                    JobStatus.OPEN
            );

            assertThat(job).isNotNull();
            assertThat(job.getId()).isEqualTo(1L);
            assertThat(job.getTitle()).isEqualTo("Senior Software Engineer");
            assertThat(job.getDescription()).isEqualTo("Build scalable microservices.");
            assertThat(job.getLocation()).isEqualTo("Remote");
            assertThat(job.getEmploymentType()).isEqualTo(EmploymentType.FULL_TIME);
            assertThat(job.getStatus()).isEqualTo(JobStatus.OPEN);
            verify(jobRepository).save(any(Job.class));
        }

        @Test
        @DisplayName("Should reject blank or null title with IllegalArgumentException")
        void shouldRejectBlankOrNullTitle() {
            assertThatThrownBy(() -> jobService.createJob("", "Desc", "Loc", EmploymentType.FULL_TIME, JobStatus.OPEN))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Title is required");

            assertThatThrownBy(() -> jobService.createJob(null, "Desc", "Loc", EmploymentType.FULL_TIME, JobStatus.OPEN))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Title is required");

            verify(jobRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject over-length title (> 150) with IllegalArgumentException")
        void shouldRejectOverLengthTitle() {
            assertThatThrownBy(() -> jobService.createJob("A".repeat(151), "Desc", "Loc", EmploymentType.FULL_TIME, JobStatus.OPEN))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Title must not exceed 150 characters");

            verify(jobRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject blank or null description with IllegalArgumentException")
        void shouldRejectBlankOrNullDescription() {
            assertThatThrownBy(() -> jobService.createJob("Title", "", "Loc", EmploymentType.FULL_TIME, JobStatus.OPEN))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Description is required");

            assertThatThrownBy(() -> jobService.createJob("Title", null, "Loc", EmploymentType.FULL_TIME, JobStatus.OPEN))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Description is required");

            verify(jobRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject over-length location (> 150) with IllegalArgumentException")
        void shouldRejectOverLengthLocation() {
            assertThatThrownBy(() -> jobService.createJob("Title", "Desc", "B".repeat(151), EmploymentType.FULL_TIME, JobStatus.OPEN))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Location must not exceed 150 characters");

            verify(jobRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject null employment type with IllegalArgumentException")
        void shouldRejectNullEmploymentType() {
            assertThatThrownBy(() -> jobService.createJob("Title", "Desc", "Loc", null, JobStatus.OPEN))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Employment type is required");

            verify(jobRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject null status with IllegalArgumentException")
        void shouldRejectNullStatus() {
            assertThatThrownBy(() -> jobService.createJob("Title", "Desc", "Loc", EmploymentType.FULL_TIME, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Job status is required");

            verify(jobRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("Retrieval Tests")
    class RetrievalTests {

        @Test
        @DisplayName("Should retrieve existing job by ID")
        void shouldRetrieveExistingJobById() {
            Job existing = new Job("Title", "Desc", "Loc", EmploymentType.FULL_TIME, JobStatus.OPEN);
            existing.setId(2L);
            when(jobRepository.findById(2L)).thenReturn(Optional.of(existing));

            Job found = jobService.getJob(2L);

            assertThat(found).isNotNull();
            assertThat(found.getId()).isEqualTo(2L);
            assertThat(found.getTitle()).isEqualTo("Title");
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when job does not exist")
        void shouldThrowWhenJobNotFound() {
            when(jobRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> jobService.getJob(99L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Job not found with ID: 99");
        }

        @Test
        @DisplayName("Should return all jobs from repository")
        void shouldReturnAllJobs() {
            List<Job> jobs = List.of(
                    new Job("Job 1", "Desc 1", "Loc 1", EmploymentType.FULL_TIME, JobStatus.OPEN),
                    new Job("Job 2", "Desc 2", "Loc 2", EmploymentType.CONTRACT, JobStatus.CLOSED)
            );
            when(jobRepository.findAll()).thenReturn(jobs);

            List<Job> results = jobService.getAllJobs();

            assertThat(results).hasSize(2).isEqualTo(jobs);
        }

        @Test
        @DisplayName("Should filter jobs by status")
        void shouldFilterJobsByStatus() {
            List<Job> openJobs = List.of(new Job("Job 1", "Desc 1", "Loc 1", EmploymentType.FULL_TIME, JobStatus.OPEN));
            when(jobRepository.findByStatus(JobStatus.OPEN)).thenReturn(openJobs);

            List<Job> results = jobService.getJobsByStatus(JobStatus.OPEN);

            assertThat(results).hasSize(1).isEqualTo(openJobs);
        }

        @Test
        @DisplayName("Should reject null status filter with IllegalArgumentException")
        void shouldRejectNullStatusFilter() {
            assertThatThrownBy(() -> jobService.getJobsByStatus(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Job status must not be null");
        }

        @Test
        @DisplayName("Should filter jobs by employment type")
        void shouldFilterJobsByEmploymentType() {
            List<Job> contractJobs = List.of(new Job("Job 1", "Desc 1", "Loc 1", EmploymentType.CONTRACT, JobStatus.OPEN));
            when(jobRepository.findByEmploymentType(EmploymentType.CONTRACT)).thenReturn(contractJobs);

            List<Job> results = jobService.getJobsByEmploymentType(EmploymentType.CONTRACT);

            assertThat(results).hasSize(1).isEqualTo(contractJobs);
        }

        @Test
        @DisplayName("Should reject null employment type filter with IllegalArgumentException")
        void shouldRejectNullEmploymentTypeFilter() {
            assertThatThrownBy(() -> jobService.getJobsByEmploymentType(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Employment type must not be null");
        }

        @Test
        @DisplayName("Should filter jobs by location case-insensitively")
        void shouldFilterJobsByLocation() {
            List<Job> austinJobs = List.of(new Job("Job 1", "Desc 1", "Austin, TX", EmploymentType.FULL_TIME, JobStatus.OPEN));
            when(jobRepository.findByLocationIgnoreCase("austin, tx")).thenReturn(austinJobs);

            List<Job> results = jobService.getJobsByLocation("austin, tx");

            assertThat(results).hasSize(1).isEqualTo(austinJobs);
        }

        @Test
        @DisplayName("Should reject blank location filter with IllegalArgumentException")
        void shouldRejectBlankLocationFilter() {
            assertThatThrownBy(() -> jobService.getJobsByLocation(""))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Location must not be blank");
        }

        @Test
        @DisplayName("Should filter jobs by status and employment type")
        void shouldFilterJobsByStatusAndEmploymentType() {
            List<Job> matching = List.of(new Job("Job 1", "Desc 1", "Loc", EmploymentType.FULL_TIME, JobStatus.OPEN));
            when(jobRepository.findByStatusAndEmploymentType(JobStatus.OPEN, EmploymentType.FULL_TIME)).thenReturn(matching);

            List<Job> results = jobService.getJobsByStatusAndEmploymentType(JobStatus.OPEN, EmploymentType.FULL_TIME);

            assertThat(results).hasSize(1).isEqualTo(matching);
        }

        @Test
        @DisplayName("Should reject null parameters in compound filter")
        void shouldRejectNullParametersInCompoundFilter() {
            assertThatThrownBy(() -> jobService.getJobsByStatusAndEmploymentType(null, EmploymentType.FULL_TIME))
                    .isInstanceOf(IllegalArgumentException.class);

            assertThatThrownBy(() -> jobService.getJobsByStatusAndEmploymentType(JobStatus.OPEN, null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("updateJob Tests")
    class UpdateJobTests {

        @Test
        @DisplayName("Should successfully update existing job")
        void shouldUpdateExistingJob() {
            Job existing = new Job("Old Title", "Old Desc", "Old Loc", EmploymentType.PART_TIME, JobStatus.DRAFT);
            existing.setId(5L);
            when(jobRepository.findById(5L)).thenReturn(Optional.of(existing));
            when(jobRepository.save(any(Job.class))).thenAnswer(inv -> inv.getArgument(0));

            Job updated = jobService.updateJob(
                    5L,
                    "New Title",
                    "New Desc",
                    "New Loc",
                    EmploymentType.FULL_TIME,
                    JobStatus.OPEN
            );

            assertThat(updated.getTitle()).isEqualTo("New Title");
            assertThat(updated.getDescription()).isEqualTo("New Desc");
            assertThat(updated.getLocation()).isEqualTo("New Loc");
            assertThat(updated.getEmploymentType()).isEqualTo(EmploymentType.FULL_TIME);
            assertThat(updated.getStatus()).isEqualTo(JobStatus.OPEN);
            verify(jobRepository).save(existing);
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when updating nonexistent job")
        void shouldThrowWhenUpdatingNonexistentJob() {
            when(jobRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> jobService.updateJob(999L, "Title", "Desc", "Loc", EmploymentType.FULL_TIME, JobStatus.OPEN))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Job not found with ID: 999");

            verify(jobRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject invalid fields on update")
        void shouldRejectInvalidFieldsOnUpdate() {
            assertThatThrownBy(() -> jobService.updateJob(1L, "", "Desc", "Loc", EmploymentType.FULL_TIME, JobStatus.OPEN))
                    .isInstanceOf(IllegalArgumentException.class);

            assertThatThrownBy(() -> jobService.updateJob(1L, "Title", "", "Loc", EmploymentType.FULL_TIME, JobStatus.OPEN))
                    .isInstanceOf(IllegalArgumentException.class);

            assertThatThrownBy(() -> jobService.updateJob(1L, "Title", "Desc", "Loc", null, JobStatus.OPEN))
                    .isInstanceOf(IllegalArgumentException.class);

            assertThatThrownBy(() -> jobService.updateJob(1L, "Title", "Desc", "Loc", EmploymentType.FULL_TIME, null))
                    .isInstanceOf(IllegalArgumentException.class);

            verify(jobRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("State Transition Tests")
    class StateTransitionTests {

        @Test
        @DisplayName("DRAFT to OPEN should succeed")
        void draftToOpenSucceeds() {
            Job job = new Job("Title", "Desc", "Loc", EmploymentType.FULL_TIME, JobStatus.DRAFT);
            job.setId(10L);
            when(jobRepository.findById(10L)).thenReturn(Optional.of(job));
            when(jobRepository.save(any(Job.class))).thenAnswer(inv -> inv.getArgument(0));

            Job opened = jobService.openJob(10L);

            assertThat(opened.getStatus()).isEqualTo(JobStatus.OPEN);
            verify(jobRepository).save(job);
        }

        @Test
        @DisplayName("OPEN to CLOSED should succeed")
        void openToClosedSucceeds() {
            Job job = new Job("Title", "Desc", "Loc", EmploymentType.FULL_TIME, JobStatus.OPEN);
            job.setId(11L);
            when(jobRepository.findById(11L)).thenReturn(Optional.of(job));
            when(jobRepository.save(any(Job.class))).thenAnswer(inv -> inv.getArgument(0));

            Job closed = jobService.closeJob(11L);

            assertThat(closed.getStatus()).isEqualTo(JobStatus.CLOSED);
            verify(jobRepository).save(job);
        }

        @Test
        @DisplayName("CLOSED to OPEN should succeed")
        void closedToOpenSucceeds() {
            Job job = new Job("Title", "Desc", "Loc", EmploymentType.FULL_TIME, JobStatus.CLOSED);
            job.setId(12L);
            when(jobRepository.findById(12L)).thenReturn(Optional.of(job));
            when(jobRepository.save(any(Job.class))).thenAnswer(inv -> inv.getArgument(0));

            Job reopened = jobService.openJob(12L);

            assertThat(reopened.getStatus()).isEqualTo(JobStatus.OPEN);
            verify(jobRepository).save(job);
        }

        @Test
        @DisplayName("OPEN to OPEN should be harmless/idempotent")
        void openToOpenIsHarmless() {
            Job job = new Job("Title", "Desc", "Loc", EmploymentType.FULL_TIME, JobStatus.OPEN);
            job.setId(13L);
            when(jobRepository.findById(13L)).thenReturn(Optional.of(job));
            when(jobRepository.save(any(Job.class))).thenAnswer(inv -> inv.getArgument(0));

            Job result = jobService.openJob(13L);

            assertThat(result.getStatus()).isEqualTo(JobStatus.OPEN);
            verify(jobRepository).save(job);
        }

        @Test
        @DisplayName("CLOSED to CLOSED should be harmless/idempotent")
        void closedToClosedIsHarmless() {
            Job job = new Job("Title", "Desc", "Loc", EmploymentType.FULL_TIME, JobStatus.CLOSED);
            job.setId(14L);
            when(jobRepository.findById(14L)).thenReturn(Optional.of(job));
            when(jobRepository.save(any(Job.class))).thenAnswer(inv -> inv.getArgument(0));

            Job result = jobService.closeJob(14L);

            assertThat(result.getStatus()).isEqualTo(JobStatus.CLOSED);
            verify(jobRepository).save(job);
        }

        @Test
        @DisplayName("DRAFT to CLOSED should throw IllegalStateException")
        void draftToClosedThrowsIllegalStateException() {
            Job job = new Job("Title", "Desc", "Loc", EmploymentType.FULL_TIME, JobStatus.DRAFT);
            job.setId(15L);
            when(jobRepository.findById(15L)).thenReturn(Optional.of(job));

            assertThatThrownBy(() -> jobService.closeJob(15L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot transition job directly from DRAFT to CLOSED");

            verify(jobRepository, never()).save(any());
        }

        @Test
        @DisplayName("DRAFT to DRAFT should be harmless/idempotent via updateJob")
        void draftToDraftIsHarmless() {
            Job job = new Job("Title", "Desc", "Loc", EmploymentType.FULL_TIME, JobStatus.DRAFT);
            job.setId(16L);
            when(jobRepository.findById(16L)).thenReturn(Optional.of(job));
            when(jobRepository.save(any(Job.class))).thenAnswer(inv -> inv.getArgument(0));

            Job result = jobService.updateJob(16L, "New Title", "Desc", "Loc", EmploymentType.FULL_TIME, JobStatus.DRAFT);

            assertThat(result.getStatus()).isEqualTo(JobStatus.DRAFT);
            verify(jobRepository).save(job);
        }

        @Test
        @DisplayName("openJob on missing job should throw ResourceNotFoundException")
        void openJobMissingThrowsResourceNotFoundException() {
            when(jobRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> jobService.openJob(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Job not found with ID: 999");
        }

        @Test
        @DisplayName("closeJob on missing job should throw ResourceNotFoundException")
        void closeJobMissingThrowsResourceNotFoundException() {
            when(jobRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> jobService.closeJob(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Job not found with ID: 999");
        }
    }
}
