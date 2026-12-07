package com.taskmatch.task;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface TaskAssignmentRepository extends JpaRepository<TaskAssignment, Long> {

    List<TaskAssignment> findByTaskId(Long taskId);

    List<TaskAssignment> findByTaskIdIn(Collection<Long> taskIds);

    List<TaskAssignment> findByEmployeeId(Long employeeId);

    List<TaskAssignment> findByEmployeeIdIn(Collection<Long> employeeIds);

    @Query("SELECT ta FROM TaskAssignment ta JOIN FETCH ta.task WHERE ta.employee.id IN :employeeIds")
    List<TaskAssignment> findByEmployeeIdInWithTask(@Param("employeeIds") Collection<Long> employeeIds);

    Optional<TaskAssignment> findByTaskIdAndEmployeeId(Long taskId, Long employeeId);

    boolean existsByTaskIdAndEmployeeId(Long taskId, Long employeeId);

    @Query("SELECT ta FROM TaskAssignment ta JOIN FETCH ta.task t LEFT JOIN FETCH t.project WHERE ta.employee.id = :employeeId ORDER BY ta.id ASC")
    List<TaskAssignment> findByEmployeeIdWithTaskAndProject(@Param("employeeId") Long employeeId);

    @Query("SELECT ta FROM TaskAssignment ta JOIN FETCH ta.employee JOIN FETCH ta.task WHERE ta.task.id IN :taskIds")
    List<TaskAssignment> findByTaskIdInWithEmployeeAndTask(@Param("taskIds") Collection<Long> taskIds);

    @Query("SELECT ta FROM TaskAssignment ta JOIN FETCH ta.employee JOIN FETCH ta.task WHERE ta.employee.role = :role")
    List<TaskAssignment> findByEmployeeRoleWithEmployeeAndTask(@Param("role") com.taskmatch.entity.Role role);
}
