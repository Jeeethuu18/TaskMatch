package com.taskmatch.task;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {

    @Override
    @EntityGraph(attributePaths = {"project", "project.manager"})
    Optional<Task> findById(Long id);

    List<Task> findByStatus(TaskStatus status);

    List<Task> findByStatusIn(Collection<TaskStatus> statuses);

    List<Task> findByPriority(TaskPriority priority);

    List<Task> findByStatusAndPriority(TaskStatus status, TaskPriority priority);

    @Query("SELECT t FROM Task t WHERE NOT EXISTS (SELECT 1 FROM TaskAssignment ta WHERE ta.task.id = t.id) ORDER BY t.id ASC")
    List<Task> findUnassignedTasks();

    @Query("SELECT t FROM Task t WHERE t.status IN (com.taskmatch.task.TaskStatus.TODO, com.taskmatch.task.TaskStatus.IN_PROGRESS) AND t.dueDate IS NOT NULL AND t.dueDate < :today")
    List<Task> findOverdueTasks(@Param("today") LocalDate today);

    @Query("SELECT t FROM Task t WHERE t.status IN (com.taskmatch.task.TaskStatus.TODO, com.taskmatch.task.TaskStatus.IN_PROGRESS) AND t.priority = :priority AND t.dueDate IS NOT NULL AND t.dueDate < :today")
    List<Task> findOverdueTasksByPriority(@Param("today") LocalDate today, @Param("priority") TaskPriority priority);

    @Query("SELECT t FROM Task t WHERE t.status IN (com.taskmatch.task.TaskStatus.TODO, com.taskmatch.task.TaskStatus.IN_PROGRESS) AND t.dueDate IS NOT NULL AND t.dueDate >= :startDate AND t.dueDate <= :endDate")
    List<Task> findTasksDueBetween(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    List<Task> findByProjectId(Long projectId);

    @Query("SELECT t FROM Task t JOIN FETCH t.project WHERE t.project.id = :projectId AND t.status = :status")
    List<Task> findByProjectIdAndStatus(@Param("projectId") Long projectId, @Param("status") TaskStatus status);

    @Query("SELECT t FROM Task t JOIN FETCH t.project WHERE t.project.id = :projectId")
    List<Task> findByProjectIdWithProject(@Param("projectId") Long projectId);

    boolean existsByProjectId(Long projectId);

    long countByStatus(TaskStatus status);

    long countByProjectId(Long projectId);

    long countByProjectIdAndStatus(Long projectId, TaskStatus status);

    @Query("SELECT COUNT(t) FROM Task t WHERE t.status IN (com.taskmatch.task.TaskStatus.TODO, com.taskmatch.task.TaskStatus.IN_PROGRESS) AND t.dueDate IS NOT NULL AND t.dueDate < :today")
    long countOverdueTasks(@Param("today") LocalDate today);

    @Query("SELECT COUNT(t) FROM Task t WHERE t.project.id = :projectId AND t.status IN (com.taskmatch.task.TaskStatus.TODO, com.taskmatch.task.TaskStatus.IN_PROGRESS) AND t.dueDate IS NOT NULL AND t.dueDate < :today")
    long countOverdueTasksByProjectId(@Param("projectId") Long projectId, @Param("today") LocalDate today);

    @Query("SELECT COUNT(t) FROM Task t WHERE t.project.manager.id = :managerId")
    long countByProjectManagerId(@Param("managerId") Long managerId);

    @Query("SELECT COUNT(t) FROM Task t WHERE t.project.manager.id = :managerId AND t.status IN (com.taskmatch.task.TaskStatus.TODO, com.taskmatch.task.TaskStatus.IN_PROGRESS)")
    long countOpenTasksByProjectManagerId(@Param("managerId") Long managerId);

    @Query("SELECT COUNT(t) FROM Task t WHERE t.project.manager.id = :managerId AND t.status = :status")
    long countByProjectManagerIdAndStatus(@Param("managerId") Long managerId, @Param("status") TaskStatus status);

    @Query("SELECT t FROM Task t WHERE t.project.manager.id = :managerId AND t.status = :status")
    List<Task> findByProjectManagerIdAndStatus(@Param("managerId") Long managerId, @Param("status") TaskStatus status);

    @Query("SELECT t FROM Task t WHERE t.project.manager.id = :managerId AND t.status IN :statuses")
    List<Task> findByProjectManagerIdAndStatusIn(@Param("managerId") Long managerId, @Param("statuses") Collection<TaskStatus> statuses);
}
