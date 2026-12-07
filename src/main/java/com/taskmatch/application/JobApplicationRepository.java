package com.taskmatch.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {

    @EntityGraph(attributePaths = {"job", "user"})
    Optional<JobApplication> findById(Long id);

    @EntityGraph(attributePaths = {"job", "user"})
    List<JobApplication> findByUserId(Long userId);

    @EntityGraph(attributePaths = {"job", "user"})
    List<JobApplication> findByJobId(Long jobId);

    @EntityGraph(attributePaths = {"job", "user"})
    Page<JobApplication> findByJobId(Long jobId, Pageable pageable);

    @EntityGraph(attributePaths = {"job", "user"})
    Optional<JobApplication> findByUserIdAndJobId(Long userId, Long jobId);

    boolean existsByUserIdAndJobId(Long userId, Long jobId);

    @EntityGraph(attributePaths = {"job", "user"})
    List<JobApplication> findByStatus(ApplicationStatus status);

    @EntityGraph(attributePaths = {"job", "user"})
    Page<JobApplication> findByStatus(ApplicationStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"job", "user"})
    List<JobApplication> findByJobIdAndStatus(Long jobId, ApplicationStatus status);

    long countByStatus(ApplicationStatus status);

    long countByJobId(Long jobId);

    long countByJobIdAndStatus(Long jobId, ApplicationStatus status);
}
