package com.taskmatch.task.repository;

import com.taskmatch.task.entity.TaskSkill;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface TaskSkillRepository extends JpaRepository<TaskSkill, Long> {

    @EntityGraph(attributePaths = {"skill"})
    List<TaskSkill> findByTaskId(Long taskId);

    List<TaskSkill> findByTaskIdIn(Collection<Long> taskIds);

    @org.springframework.data.jpa.repository.Query("SELECT ts FROM TaskSkill ts JOIN FETCH ts.skill WHERE ts.task.id IN :taskIds")
    List<TaskSkill> findByTaskIdInWithSkill(@org.springframework.data.repository.query.Param("taskIds") Collection<Long> taskIds);

    Optional<TaskSkill> findByTaskIdAndSkillId(Long taskId, Long skillId);

    boolean existsByTaskIdAndSkillId(Long taskId, Long skillId);

    void deleteByTaskId(Long taskId);
}
