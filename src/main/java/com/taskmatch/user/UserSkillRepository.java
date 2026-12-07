package com.taskmatch.user;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserSkillRepository extends JpaRepository<UserSkill, Long> {

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"skill"})
    List<UserSkill> findByUserId(Long userId);

    List<UserSkill> findByUserIdIn(Collection<Long> userIds);

    @org.springframework.data.jpa.repository.Query("SELECT us FROM UserSkill us JOIN FETCH us.skill WHERE us.user.id IN :userIds")
    List<UserSkill> findByUserIdInWithSkill(@org.springframework.data.repository.query.Param("userIds") Collection<Long> userIds);

    List<UserSkill> findBySkillId(Long skillId);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"skill"})
    Optional<UserSkill> findByUserIdAndSkillId(Long userId, Long skillId);

    boolean existsByUserIdAndSkillId(Long userId, Long skillId);
}
