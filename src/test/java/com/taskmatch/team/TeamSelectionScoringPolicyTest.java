package com.taskmatch.team;

import com.taskmatch.workload.AvailabilityStatus;
import com.taskmatch.workload.CapacityStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TeamSelectionScoringPolicyTest {

    private TeamSelectionScoringPolicy policy;

    @BeforeEach
    void setUp() {
        policy = new TeamSelectionScoringPolicy();
    }

    @Test
    @DisplayName("calculateSkillCoveragePercentage returns 100.0 when no required skills")
    void testCalculateSkillCoveragePercentageEmptyRequirements() {
        assertThat(policy.calculateSkillCoveragePercentage(0, 0)).isEqualTo(100.0);
        assertThat(policy.calculateSkillCoveragePercentage(3, 0)).isEqualTo(100.0);
        assertThat(policy.calculateSkillCoveragePercentage(0, -1)).isEqualTo(100.0);
    }

    @Test
    @DisplayName("calculateSkillCoveragePercentage correctly rounds to one decimal")
    void testCalculateSkillCoveragePercentageNormal() {
        assertThat(policy.calculateSkillCoveragePercentage(3, 4)).isEqualTo(75.0);
        assertThat(policy.calculateSkillCoveragePercentage(1, 3)).isEqualTo(33.3);
        assertThat(policy.calculateSkillCoveragePercentage(0, 5)).isEqualTo(0.0);
        assertThat(policy.calculateSkillCoveragePercentage(5, 5)).isEqualTo(100.0);
    }

    @Test
    @DisplayName("calculateMemberWorkloadScore penalizes over-capacity and at-capacity")
    void testCalculateMemberWorkloadScore() {
        assertThat(policy.calculateMemberWorkloadScore(120.0, CapacityStatus.OVER_CAPACITY)).isEqualTo(0.0);
        assertThat(policy.calculateMemberWorkloadScore(105.0, CapacityStatus.AVAILABLE)).isEqualTo(0.0);
        assertThat(policy.calculateMemberWorkloadScore(100.0, CapacityStatus.AT_CAPACITY)).isEqualTo(20.0);
        assertThat(policy.calculateMemberWorkloadScore(100.0, CapacityStatus.AVAILABLE)).isEqualTo(20.0);
        assertThat(policy.calculateMemberWorkloadScore(0.0, CapacityStatus.AVAILABLE)).isEqualTo(100.0);
        assertThat(policy.calculateMemberWorkloadScore(40.0, CapacityStatus.AVAILABLE)).isEqualTo(60.0);
        assertThat(policy.calculateMemberWorkloadScore(80.0, CapacityStatus.NEAR_CAPACITY)).isEqualTo(20.0);
    }

    @Test
    @DisplayName("calculateTeamWorkloadScore averages member scores")
    void testCalculateTeamWorkloadScore() {
        assertThat(policy.calculateTeamWorkloadScore(Collections.emptyList())).isEqualTo(0.0);
        assertThat(policy.calculateTeamWorkloadScore(null)).isEqualTo(0.0);

        TeamSelectionMember m1 = createMember(1L, 0.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE); // 100.0
        TeamSelectionMember m2 = createMember(2L, 50.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE); // 50.0

        double score = policy.calculateTeamWorkloadScore(List.of(m1, m2));
        assertThat(score).isEqualTo(75.0);
    }

    @Test
    @DisplayName("calculateMemberAvailabilityScore follows priority order AVAILABLE > LIMITED > UNAVAILABLE > OVER_CAPACITY")
    void testCalculateMemberAvailabilityScore() {
        assertThat(policy.calculateMemberAvailabilityScore(AvailabilityStatus.AVAILABLE)).isEqualTo(100.0);
        assertThat(policy.calculateMemberAvailabilityScore(AvailabilityStatus.LIMITED)).isEqualTo(60.0);
        assertThat(policy.calculateMemberAvailabilityScore(AvailabilityStatus.UNAVAILABLE)).isEqualTo(20.0);
        assertThat(policy.calculateMemberAvailabilityScore(AvailabilityStatus.OVER_CAPACITY)).isEqualTo(0.0);
        assertThat(policy.calculateMemberAvailabilityScore(null)).isEqualTo(100.0);
    }

    @Test
    @DisplayName("calculateTeamAvailabilityScore averages member availability")
    void testCalculateTeamAvailabilityScore() {
        assertThat(policy.calculateTeamAvailabilityScore(Collections.emptyList())).isEqualTo(0.0);
        assertThat(policy.calculateTeamAvailabilityScore(null)).isEqualTo(0.0);

        TeamSelectionMember m1 = createMember(1L, 0.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE); // 100
        TeamSelectionMember m2 = createMember(2L, 80.0, CapacityStatus.NEAR_CAPACITY, AvailabilityStatus.LIMITED); // 60

        assertThat(policy.calculateTeamAvailabilityScore(List.of(m1, m2))).isEqualTo(80.0);
    }

    @Test
    @DisplayName("calculateOptimizationScore applies 60/25/15 weighting")
    void testCalculateOptimizationScore() {
        assertThat(policy.calculateOptimizationScore(100.0, 100.0, 100.0)).isEqualTo(100.0);
        assertThat(policy.calculateOptimizationScore(0.0, 0.0, 0.0)).isEqualTo(0.0);

        // 0.60 * 80.0 (48.0) + 0.25 * 60.0 (15.0) + 0.15 * 100.0 (15.0) = 78.0
        assertThat(policy.calculateOptimizationScore(80.0, 60.0, 100.0)).isEqualTo(78.0);
    }

    @Test
    @DisplayName("buildWorkloadSummary aggregates metrics accurately")
    void testBuildWorkloadSummary() {
        assertThat(policy.buildWorkloadSummary(Collections.emptyList())).isEqualTo(TeamWorkloadSummary.empty());

        TeamSelectionMember m1 = new TeamSelectionMember(1L, "Alice", "A", 10.0, 40.0, 30.0, 25.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE, List.of());
        TeamSelectionMember m2 = new TeamSelectionMember(2L, "Bob", "B", 45.0, 40.0, 0.0, 112.5, CapacityStatus.OVER_CAPACITY, AvailabilityStatus.OVER_CAPACITY, List.of());

        TeamWorkloadSummary summary = policy.buildWorkloadSummary(List.of(m1, m2));

        assertThat(summary.getTotalWorkloadHours()).isEqualTo(55.0);
        assertThat(summary.getTotalCapacityHours()).isEqualTo(80.0);
        assertThat(summary.getTotalAvailableCapacityHours()).isEqualTo(30.0);
        assertThat(summary.getAverageUtilizationPercentage()).isEqualTo(68.8);
        assertThat(summary.getMaximumUtilizationPercentage()).isEqualTo(112.5);
        assertThat(summary.getOverCapacityMemberCount()).isEqualTo(1);
        assertThat(summary.getUnavailableMemberCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("buildAvailabilitySummary counts availability categories accurately")
    void testBuildAvailabilitySummary() {
        assertThat(policy.buildAvailabilitySummary(Collections.emptyList())).isEqualTo(TeamAvailabilitySummary.empty());

        TeamSelectionMember m1 = createMember(1L, 20.0, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE);
        TeamSelectionMember m2 = createMember(2L, 80.0, CapacityStatus.NEAR_CAPACITY, AvailabilityStatus.LIMITED);
        TeamSelectionMember m3 = createMember(3L, 100.0, CapacityStatus.AT_CAPACITY, AvailabilityStatus.UNAVAILABLE);
        TeamSelectionMember m4 = createMember(4L, 110.0, CapacityStatus.OVER_CAPACITY, AvailabilityStatus.OVER_CAPACITY);

        TeamAvailabilitySummary summary = policy.buildAvailabilitySummary(List.of(m1, m2, m3, m4));

        assertThat(summary.getAvailableMemberCount()).isEqualTo(1);
        assertThat(summary.getLimitedMemberCount()).isEqualTo(1);
        assertThat(summary.getUnavailableMemberCount()).isEqualTo(1);
        assertThat(summary.getOverCapacityMemberCount()).isEqualTo(1);
        assertThat(summary.getAvailabilityScore()).isEqualTo(45.0); // (100 + 60 + 20 + 0) / 4 = 45.0
    }

    @Test
    @DisplayName("teamComparator tie-breaker: Tier 1 - higher optimization score wins")
    void testTeamComparatorTier1Score() {
        Comparator<ScoredCandidateTeam> cmp = policy.teamComparator();

        ScoredCandidateTeam t1 = buildScoredTeam(List.of(1L, 2L), 85.0, 100.0, 40.0, 50.0, 100.0, 50.0);
        ScoredCandidateTeam t2 = buildScoredTeam(List.of(1L, 2L), 80.0, 100.0, 40.0, 50.0, 100.0, 50.0);

        assertThat(cmp.compare(t1, t2)).isNegative(); // t1 beats t2
        assertThat(cmp.compare(t2, t1)).isPositive();
    }

    @Test
    @DisplayName("teamComparator tie-breaker: Tier 2 - higher skill coverage percentage wins")
    void testTeamComparatorTier2SkillCoverage() {
        Comparator<ScoredCandidateTeam> cmp = policy.teamComparator();

        ScoredCandidateTeam t1 = buildScoredTeam(List.of(1L, 2L), 80.0, 100.0, 40.0, 50.0, 100.0, 50.0);
        ScoredCandidateTeam t2 = buildScoredTeam(List.of(1L, 2L), 80.0, 90.0, 40.0, 50.0, 100.0, 50.0);

        assertThat(cmp.compare(t1, t2)).isNegative();
    }

    @Test
    @DisplayName("teamComparator tie-breaker: Tier 3 - higher available capacity hours wins")
    void testTeamComparatorTier3AvailableCapacity() {
        Comparator<ScoredCandidateTeam> cmp = policy.teamComparator();

        ScoredCandidateTeam t1 = buildScoredTeam(List.of(1L, 2L), 80.0, 100.0, 50.0, 50.0, 100.0, 50.0);
        ScoredCandidateTeam t2 = buildScoredTeam(List.of(1L, 2L), 80.0, 100.0, 40.0, 50.0, 100.0, 50.0);

        assertThat(cmp.compare(t1, t2)).isNegative();
    }

    @Test
    @DisplayName("teamComparator tie-breaker: Tier 4 - lower average utilization wins")
    void testTeamComparatorTier4AverageUtilization() {
        Comparator<ScoredCandidateTeam> cmp = policy.teamComparator();

        ScoredCandidateTeam t1 = buildScoredTeam(List.of(1L, 2L), 80.0, 100.0, 40.0, 45.0, 100.0, 50.0);
        ScoredCandidateTeam t2 = buildScoredTeam(List.of(1L, 2L), 80.0, 100.0, 40.0, 55.0, 100.0, 50.0);

        assertThat(cmp.compare(t1, t2)).isNegative();
    }

    @Test
    @DisplayName("teamComparator tie-breaker: Tier 5 - higher availability score wins")
    void testTeamComparatorTier5AvailabilityScore() {
        Comparator<ScoredCandidateTeam> cmp = policy.teamComparator();

        ScoredCandidateTeam t1 = buildScoredTeam(List.of(1L, 2L), 80.0, 100.0, 40.0, 50.0, 90.0, 50.0);
        ScoredCandidateTeam t2 = buildScoredTeam(List.of(1L, 2L), 80.0, 100.0, 40.0, 50.0, 80.0, 50.0);

        assertThat(cmp.compare(t1, t2)).isNegative();
    }

    @Test
    @DisplayName("teamComparator tie-breaker: Tier 6 - lower max utilization wins")
    void testTeamComparatorTier6MaxUtilization() {
        Comparator<ScoredCandidateTeam> cmp = policy.teamComparator();

        ScoredCandidateTeam t1 = buildScoredTeam(List.of(1L, 2L), 80.0, 100.0, 40.0, 50.0, 80.0, 45.0);
        ScoredCandidateTeam t2 = buildScoredTeam(List.of(1L, 2L), 80.0, 100.0, 40.0, 50.0, 80.0, 60.0);

        assertThat(cmp.compare(t1, t2)).isNegative();
    }

    @Test
    @DisplayName("teamComparator tie-breaker: Tier 7 - lexicographically smaller employee ID list wins")
    void testTeamComparatorTier7LexicographicalIds() {
        Comparator<ScoredCandidateTeam> cmp = policy.teamComparator();

        ScoredCandidateTeam t1 = buildScoredTeam(List.of(1L, 3L), 80.0, 100.0, 40.0, 50.0, 80.0, 50.0);
        ScoredCandidateTeam t2 = buildScoredTeam(List.of(1L, 4L), 80.0, 100.0, 40.0, 50.0, 80.0, 50.0);

        assertThat(cmp.compare(t1, t2)).isNegative(); // [1, 3] beats [1, 4]
        assertThat(cmp.compare(t2, t1)).isPositive();
    }

    private TeamSelectionMember createMember(Long id, double util, CapacityStatus capStatus, AvailabilityStatus availStatus) {
        return new TeamSelectionMember(
                id, "User" + id, "Test", 40.0 * (util / 100.0), 40.0, 40.0 * (1.0 - util / 100.0),
                util, capStatus, availStatus, List.of()
        );
    }

    private ScoredCandidateTeam buildScoredTeam(List<Long> memberIds,
                                               double score,
                                               double skillCoverage,
                                               double availCapacityHours,
                                               double avgUtil,
                                               double availScore,
                                               double maxUtil) {
        List<TeamSelectionMember> members = memberIds.stream()
                .map(id -> createMember(id, avgUtil, CapacityStatus.AVAILABLE, AvailabilityStatus.AVAILABLE))
                .toList();
        TeamWorkloadSummary wSummary = new TeamWorkloadSummary(80.0, 80.0, availCapacityHours, avgUtil, maxUtil, 0, 0);
        TeamAvailabilitySummary aSummary = new TeamAvailabilitySummary(2, 0, 0, 0, availScore);
        return new ScoredCandidateTeam(members, score, skillCoverage, 2, 70.0, availScore, wSummary, aSummary, 1);
    }
}
