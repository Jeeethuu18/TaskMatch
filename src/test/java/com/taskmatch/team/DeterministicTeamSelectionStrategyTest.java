package com.taskmatch.team;

import com.taskmatch.workload.AvailabilityStatus;
import com.taskmatch.workload.CapacityStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeterministicTeamSelectionStrategyTest {

    private TeamSelectionScoringPolicy scoringPolicy;
    private DeterministicTeamSelectionStrategy strategy;

    @BeforeEach
    void setUp() {
        scoringPolicy = new TeamSelectionScoringPolicy();
        strategy = new DeterministicTeamSelectionStrategy(scoringPolicy);
    }

    @Test
    @DisplayName("Strategy throws IllegalArgumentException when pool size is smaller than target")
    void testStrategyPoolSmallerThanTargetThrows() {
        TeamSelectionMember m1 = createMember(1L, List.of(10L), 20.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);

        assertThatThrownBy(() -> strategy.selectTeam(List.of(m1), Set.of(10L), 2, 100))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("smaller than requested team size");

        assertThatThrownBy(() -> strategy.selectTeam(null, Set.of(10L), 2, 100))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("smaller than requested team size");
    }

    @Test
    @DisplayName("Strategy throws IllegalArgumentException when target size is non-positive")
    void testStrategyTargetNonPositiveThrows() {
        TeamSelectionMember m1 = createMember(1L, List.of(10L), 20.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);

        assertThatThrownBy(() -> strategy.selectTeam(List.of(m1), Set.of(10L), 0, 100))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Target team size must be positive");
    }

    @Test
    @DisplayName("Strategy evaluates exactly 1 candidate team when pool size equals target size")
    void testStrategyPoolEqualsTargetSingleEvaluation() {
        TeamSelectionMember m1 = createMember(1L, List.of(10L), 20.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);
        TeamSelectionMember m2 = createMember(2L, List.of(20L), 30.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);

        ScoredCandidateTeam result = strategy.selectTeam(List.of(m1, m2), Set.of(10L, 20L), 2, 100);

        assertThat(result.getMembers()).hasSize(2);
        assertThat(result.getEvaluatedTeamCount()).isEqualTo(1);
        assertThat(result.getCoveredSkillCount()).isEqualTo(2);
        assertThat(result.getSkillCoveragePercentage()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("Strategy selects complementary skills to maximize collective coverage")
    void testStrategyMarginalComplementarySkillsGreedySeed() {
        // Required skills: 10, 20
        // m1: [10]
        // m2: [20]
        // m3: [10]
        TeamSelectionMember m1 = createMember(1L, List.of(10L), 20.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);
        TeamSelectionMember m2 = createMember(2L, List.of(20L), 20.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);
        TeamSelectionMember m3 = createMember(3L, List.of(10L), 20.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);

        ScoredCandidateTeam result = strategy.selectTeam(List.of(m1, m2, m3), Set.of(10L, 20L), 2, 100);

        assertThat(result.getSortedEmployeeIds()).containsExactly(1L, 2L);
        assertThat(result.getCoveredSkillCount()).isEqualTo(2);
        assertThat(result.getSkillCoveragePercentage()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("Strategy selects healthier workload when candidate skills are identical")
    void testStrategyWorkloadPriorityWhenSkillsIdentical() {
        // m1: Skill 10, 15% util
        // m2: Skill 10, 85% util (NEAR_CAPACITY)
        TeamSelectionMember m1 = createMember(1L, List.of(10L), 15.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);
        TeamSelectionMember m2 = createMember(2L, List.of(10L), 85.0, CapacityStatus.NEAR_CAPACITY, AvailabilityStatus.LIMITED);

        ScoredCandidateTeam result = strategy.selectTeam(List.of(m1, m2), Set.of(10L), 1, 100);

        assertThat(result.getSortedEmployeeIds()).containsExactly(1L);
    }

    @Test
    @DisplayName("Strategy penalizes over-capacity member and selects available alternative")
    void testStrategyPenalizesOverCapacityMember() {
        // m1: Skill 10, 20, 120% util (OVER_CAPACITY)
        // m2: Skill 10, 10% util
        // m3: Skill 20, 10% util
        TeamSelectionMember m1 = createMember(1L, List.of(10L, 20L), 120.0, CapacityStatus.OVER_CAPACITY, AvailabilityStatus.OVER_CAPACITY);
        TeamSelectionMember m2 = createMember(2L, List.of(10L), 10.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);
        TeamSelectionMember m3 = createMember(3L, List.of(20L), 10.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);

        ScoredCandidateTeam result = strategy.selectTeam(List.of(m1, m2, m3), Set.of(10L, 20L), 2, 100);

        assertThat(result.getSortedEmployeeIds()).containsExactly(2L, 3L);
        assertThat(result.getWorkloadSummary().getOverCapacityMemberCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("Strategy respects max candidates budget upper bound")
    void testStrategyRespectsMaxBudgetConstraint() {
        TeamSelectionMember m1 = createMember(1L, List.of(10L), 10.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);
        TeamSelectionMember m2 = createMember(2L, List.of(20L), 20.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);
        TeamSelectionMember m3 = createMember(3L, List.of(30L), 30.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);
        TeamSelectionMember m4 = createMember(4L, List.of(40L), 40.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);

        ScoredCandidateTeam result = strategy.selectTeam(List.of(m1, m2, m3, m4), Set.of(10L, 20L, 30L, 40L), 2, 2);

        assertThat(result.getEvaluatedTeamCount()).isLessThanOrEqualTo(2);
    }

    @Test
    @DisplayName("Strategy selects healthiest workload candidates when requirements are empty")
    void testStrategyEmptyRequiredSkillsSelectsHealthiestWorkload() {
        TeamSelectionMember m1 = createMember(1L, Collections.emptyList(), 80.0, CapacityStatus.NEAR_CAPACITY, AvailabilityStatus.LIMITED);
        TeamSelectionMember m2 = createMember(2L, Collections.emptyList(), 10.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);
        TeamSelectionMember m3 = createMember(3L, Collections.emptyList(), 15.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);

        ScoredCandidateTeam result = strategy.selectTeam(List.of(m1, m2, m3), Collections.emptySet(), 2, 100);

        assertThat(result.getSortedEmployeeIds()).containsExactly(2L, 3L);
        assertThat(result.getSkillCoveragePercentage()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("Strategy execution is 100% deterministic and repeatable")
    void testStrategyDeterministicRepeatability() {
        TeamSelectionMember m1 = createMember(1L, List.of(10L), 25.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);
        TeamSelectionMember m2 = createMember(2L, List.of(20L), 25.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);
        TeamSelectionMember m3 = createMember(3L, List.of(10L, 20L), 75.0, CapacityStatus.NEAR_CAPACITY, AvailabilityStatus.LIMITED);
        TeamSelectionMember m4 = createMember(4L, List.of(30L), 10.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);

        List<TeamSelectionMember> pool = List.of(m4, m1, m3, m2);
        Set<Long> reqSkills = Set.of(10L, 20L, 30L);

        ScoredCandidateTeam base = strategy.selectTeam(pool, reqSkills, 2, 50);

        for (int i = 0; i < 5; i++) {
            ScoredCandidateTeam repeated = strategy.selectTeam(pool, reqSkills, 2, 50);
            assertThat(repeated.getSortedEmployeeIds()).isEqualTo(base.getSortedEmployeeIds());
            assertThat(repeated.getOptimizationScore()).isEqualTo(base.getOptimizationScore());
            assertThat(repeated.getEvaluatedTeamCount()).isEqualTo(base.getEvaluatedTeamCount());
        }
    }

    private TeamSelectionMember createMember(Long id, List<Long> skills, double util, CapacityStatus capStatus, AvailabilityStatus availStatus) {
        double hours = 40.0 * (util / 100.0);
        double avail = Math.max(0.0, 40.0 - hours);
        return new TeamSelectionMember(
                id, "First" + id, "Last" + id, hours, 40.0, avail, util, capStatus, availStatus, skills
        );
    }
}
