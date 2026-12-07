package com.taskmatch.project;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

    List<Project> findByManagerId(Long managerId);

    List<Project> findByStatus(ProjectStatus status);

    @Query("SELECT p FROM Project p JOIN FETCH p.manager WHERE p.id = :id")
    Optional<Project> findByIdWithManager(@Param("id") Long id);

    @Query("SELECT p FROM Project p JOIN FETCH p.manager")
    List<Project> findAllWithManager();

    @Query("SELECT p FROM Project p JOIN FETCH p.manager WHERE p.manager.id = :managerId")
    List<Project> findByManagerIdWithManager(@Param("managerId") Long managerId);

    @Query("SELECT p FROM Project p JOIN FETCH p.manager WHERE p.status = :status")
    List<Project> findByStatusWithManager(@Param("status") ProjectStatus status);

    @Query("SELECT p FROM Project p JOIN FETCH p.manager WHERE p.manager.id = :managerId AND p.status = :status")
    List<Project> findByManagerIdAndStatusWithManager(@Param("managerId") Long managerId, @Param("status") ProjectStatus status);

    long countByStatus(ProjectStatus status);

    long countByManagerId(Long managerId);

    long countByManagerIdAndStatus(Long managerId, ProjectStatus status);
}
