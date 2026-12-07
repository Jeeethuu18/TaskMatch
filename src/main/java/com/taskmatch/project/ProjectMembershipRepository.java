package com.taskmatch.project;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectMembershipRepository extends JpaRepository<ProjectMembership, Long> {

    List<ProjectMembership> findByProjectId(Long projectId);

    List<ProjectMembership> findByEmployeeId(Long employeeId);

    Optional<ProjectMembership> findByProjectIdAndEmployeeId(Long projectId, Long employeeId);

    boolean existsByProjectIdAndEmployeeId(Long projectId, Long employeeId);

    @Query("SELECT pm FROM ProjectMembership pm JOIN FETCH pm.employee WHERE pm.project.id = :projectId")
    List<ProjectMembership> findByProjectIdWithEmployee(@Param("projectId") Long projectId);

    @Query("SELECT pm FROM ProjectMembership pm JOIN FETCH pm.project p JOIN FETCH p.manager WHERE pm.employee.id = :employeeId")
    List<ProjectMembership> findByEmployeeIdWithProjectAndManager(@Param("employeeId") Long employeeId);

    long countByProjectId(Long projectId);

    @Query("SELECT COUNT(DISTINCT pm.employee.id) FROM ProjectMembership pm WHERE pm.project.manager.id = :managerId")
    long countDistinctEmployeesByProjectManagerId(@Param("managerId") Long managerId);
}
