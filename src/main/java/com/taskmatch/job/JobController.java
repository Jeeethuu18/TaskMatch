package com.taskmatch.job;

import com.taskmatch.job.dto.JobCreateRequest;
import com.taskmatch.job.dto.JobResponse;
import com.taskmatch.job.dto.JobUpdateRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/jobs")
public class JobController {

    private final JobService jobService;

    public JobController(JobService jobService) {
        this.jobService = jobService;
    }

    @GetMapping
    public ResponseEntity<List<JobResponse>> getAllJobs() {
        List<Job> jobs = jobService.getAllJobs();
        return ResponseEntity.ok(jobs.stream().map(JobResponse::from).toList());
    }

    @GetMapping("/{jobId}")
    public ResponseEntity<JobResponse> getJobById(@PathVariable Long jobId) {
        Job job = jobService.getJob(jobId);
        return ResponseEntity.ok(JobResponse.from(job));
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<List<JobResponse>> getJobsByStatus(@PathVariable JobStatus status) {
        List<Job> jobs = jobService.getJobsByStatus(status);
        return ResponseEntity.ok(jobs.stream().map(JobResponse::from).toList());
    }

    @GetMapping("/employment-type/{employmentType}")
    public ResponseEntity<List<JobResponse>> getJobsByEmploymentType(@PathVariable EmploymentType employmentType) {
        List<Job> jobs = jobService.getJobsByEmploymentType(employmentType);
        return ResponseEntity.ok(jobs.stream().map(JobResponse::from).toList());
    }

    @GetMapping("/location/{location}")
    public ResponseEntity<List<JobResponse>> getJobsByLocation(@PathVariable String location) {
        List<Job> jobs = jobService.getJobsByLocation(location);
        return ResponseEntity.ok(jobs.stream().map(JobResponse::from).toList());
    }

    @GetMapping("/filter")
    public ResponseEntity<List<JobResponse>> filterJobs(
            @RequestParam(required = false) JobStatus status,
            @RequestParam(required = false) EmploymentType employmentType
    ) {
        List<Job> jobs;
        if (status != null && employmentType != null) {
            jobs = jobService.getJobsByStatusAndEmploymentType(status, employmentType);
        } else if (status != null) {
            jobs = jobService.getJobsByStatus(status);
        } else if (employmentType != null) {
            jobs = jobService.getJobsByEmploymentType(employmentType);
        } else {
            jobs = jobService.getAllJobs();
        }
        return ResponseEntity.ok(jobs.stream().map(JobResponse::from).toList());
    }

    @PostMapping
    public ResponseEntity<JobResponse> createJob(@Valid @RequestBody JobCreateRequest request) {
        Job job = jobService.createJob(
                request.getTitle(),
                request.getDescription(),
                request.getLocation(),
                request.getEmploymentType(),
                request.getStatus()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(JobResponse.from(job));
    }

    @PutMapping("/{jobId}")
    public ResponseEntity<JobResponse> updateJob(
            @PathVariable Long jobId,
            @Valid @RequestBody JobUpdateRequest request
    ) {
        Job job = jobService.updateJob(
                jobId,
                request.getTitle(),
                request.getDescription(),
                request.getLocation(),
                request.getEmploymentType(),
                request.getStatus()
        );
        return ResponseEntity.ok(JobResponse.from(job));
    }

    @PutMapping("/{jobId}/open")
    public ResponseEntity<JobResponse> openJob(@PathVariable Long jobId) {
        Job job = jobService.openJob(jobId);
        return ResponseEntity.ok(JobResponse.from(job));
    }

    @PutMapping("/{jobId}/close")
    public ResponseEntity<JobResponse> closeJob(@PathVariable Long jobId) {
        Job job = jobService.closeJob(jobId);
        return ResponseEntity.ok(JobResponse.from(job));
    }
}
