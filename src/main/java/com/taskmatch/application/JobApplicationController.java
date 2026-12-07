package com.taskmatch.application;

import com.taskmatch.application.dto.ApplyJobRequest;
import com.taskmatch.application.dto.JobApplicationResponse;
import com.taskmatch.application.dto.UpdateApplicationStatusRequest;
import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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
@RequestMapping("/api/applications")
public class JobApplicationController {

    private final JobApplicationService jobApplicationService;
    private final UserRepository userRepository;

    public JobApplicationController(JobApplicationService jobApplicationService,
                                    UserRepository userRepository) {
        this.jobApplicationService = jobApplicationService;
        this.userRepository = userRepository;
    }

    private User getAuthenticatedUser(Authentication authentication) {
        if (authentication == null) {
            throw new AccessDeniedException("Authentication is required");
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof User user) {
            return user;
        }
        String email;
        if (principal instanceof org.springframework.security.core.userdetails.UserDetails userDetails) {
            email = userDetails.getUsername();
        } else if (principal instanceof String emailStr) {
            email = emailStr;
        } else {
            email = authentication.getName();
        }
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }

    @PostMapping
    public ResponseEntity<JobApplicationResponse> apply(
            Authentication authentication,
            @Valid @RequestBody ApplyJobRequest request
    ) {
        User user = getAuthenticatedUser(authentication);
        JobApplication application = jobApplicationService.apply(user.getId(), request.getJobId());
        return ResponseEntity.status(HttpStatus.CREATED).body(JobApplicationResponse.from(application));
    }

    @GetMapping("/my")
    public ResponseEntity<List<JobApplicationResponse>> getMyApplications(Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        List<JobApplication> applications = jobApplicationService.getApplicationsByUser(user.getId());
        List<JobApplicationResponse> response = applications.stream()
                .map(JobApplicationResponse::from)
                .toList();
        return ResponseEntity.ok(response);
    }

    @GetMapping("/my/job/{jobId}")
    public ResponseEntity<JobApplicationResponse> getMyApplicationForJob(
            Authentication authentication,
            @PathVariable Long jobId
    ) {
        User user = getAuthenticatedUser(authentication);
        JobApplication application = jobApplicationService.getApplicationByUserAndJob(user.getId(), jobId);
        return ResponseEntity.ok(JobApplicationResponse.from(application));
    }

    @PutMapping("/{applicationId}/withdraw")
    public ResponseEntity<JobApplicationResponse> withdrawMyApplication(
            Authentication authentication,
            @PathVariable Long applicationId
    ) {
        User user = getAuthenticatedUser(authentication);
        JobApplication application = jobApplicationService.getApplication(applicationId);

        if (application.getUser() == null || !application.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You can only withdraw your own applications");
        }

        JobApplication withdrawn = jobApplicationService.withdrawApplication(applicationId);
        return ResponseEntity.ok(JobApplicationResponse.from(withdrawn));
    }

    @GetMapping("/{applicationId}")
    public ResponseEntity<JobApplicationResponse> getApplicationById(@PathVariable Long applicationId) {
        JobApplication application = jobApplicationService.getApplication(applicationId);
        return ResponseEntity.ok(JobApplicationResponse.from(application));
    }

    @GetMapping("/job/{jobId}")
    public ResponseEntity<?> getApplicationsByJob(
            @PathVariable Long jobId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort
    ) {
        if (page != null || size != null) {
            Pageable pageable = createPageable(page, size, sort);
            Page<JobApplication> paged = jobApplicationService.getApplicationsByJob(jobId, pageable);
            return ResponseEntity.ok(paged.map(JobApplicationResponse::from));
        }
        List<JobApplication> applications = jobApplicationService.getApplicationsByJob(jobId);
        List<JobApplicationResponse> response = applications.stream()
                .map(JobApplicationResponse::from)
                .toList();
        return ResponseEntity.ok(response);
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<?> getApplicationsByStatus(
            @PathVariable ApplicationStatus status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort
    ) {
        if (page != null || size != null) {
            Pageable pageable = createPageable(page, size, sort);
            Page<JobApplication> paged = jobApplicationService.getApplicationsByStatus(status, pageable);
            return ResponseEntity.ok(paged.map(JobApplicationResponse::from));
        }
        List<JobApplication> applications = jobApplicationService.getApplicationsByStatus(status);
        List<JobApplicationResponse> response = applications.stream()
                .map(JobApplicationResponse::from)
                .toList();
        return ResponseEntity.ok(response);
    }

    private Pageable createPageable(Integer page, Integer size, String sort) {
        int pageNum = (page != null) ? page : 0;
        int pageSize = (size != null) ? size : 20;

        if (pageNum < 0) {
            throw new IllegalArgumentException("Page index must not be less than zero");
        }
        if (pageSize <= 0 || pageSize > 100) {
            throw new IllegalArgumentException("Page size must be between 1 and 100");
        }

        Sort sortObj = Sort.by(Sort.Direction.DESC, "appliedAt");
        if (sort != null && !sort.isBlank()) {
            String[] parts = sort.split(",");
            String property = parts[0].trim();
            if (!java.util.Set.of("id", "appliedAt", "updatedAt", "status").contains(property)) {
                throw new IllegalArgumentException("Unsupported sort property: " + property);
            }
            Sort.Direction direction = (parts.length > 1 && parts[1].trim().equalsIgnoreCase("asc"))
                    ? Sort.Direction.ASC
                    : Sort.Direction.DESC;
            sortObj = Sort.by(direction, property);
        }

        return PageRequest.of(pageNum, pageSize, sortObj);
    }

    @PutMapping("/{applicationId}/status")
    public ResponseEntity<JobApplicationResponse> updateStatus(
            @PathVariable Long applicationId,
            @Valid @RequestBody UpdateApplicationStatusRequest request
    ) {
        JobApplication updated = jobApplicationService.updateStatus(applicationId, request.getStatus());
        return ResponseEntity.ok(JobApplicationResponse.from(updated));
    }
}
