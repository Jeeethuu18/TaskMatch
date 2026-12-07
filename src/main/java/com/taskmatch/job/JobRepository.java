package com.taskmatch.job;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface JobRepository extends JpaRepository<Job, Long> {

    List<Job> findByStatus(JobStatus status);

    List<Job> findByEmploymentType(EmploymentType employmentType);

    List<Job> findByLocationIgnoreCase(String location);

    List<Job> findByStatusAndEmploymentType(JobStatus status, EmploymentType employmentType);

    long countByStatus(JobStatus status);
}
