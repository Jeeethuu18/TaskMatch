package com.taskmatch.team;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Deterministic workforce team selection strategy.
 * Employs a bounded multi-seed heuristic search (greedy marginal skill coverage, capacity-first,
 * and balanced ranking) combined with bounded local 1-swap hill climbing to produce an optimal,
 * explainable, and fully reproducible team.
 */
@Component
public class DeterministicTeamSelectionStrategy implements TeamSelectionStrategy {

    private final TeamSelectionScoringPolicy scoringPolicy;

    @Autowired
    public DeterministicTeamSelectionStrategy(TeamSelectionScoringPolicy scoringPolicy) {
        this.scoringPolicy = Objects.requireNonNull(scoringPolicy, "scoringPolicy cannot be null");
    }

    @Override
    public ScoredCandidateTeam selectTeam(List<TeamSelectionMember> candidatePool,
                                          Set<Long> requiredSkillIds,
                                          int targetTeamSize,
                                          int maxCandidatesToEvaluate) {
        if (candidatePool == null || candidatePool.size() < targetTeamSize) {
            throw new IllegalArgumentException("Candidate pool size (" +
                    (candidatePool == null ? 0 : candidatePool.size()) +
                    ") is smaller than requested team size (" + targetTeamSize + ")");
        }
        if (targetTeamSize <= 0) {
            throw new IllegalArgumentException("Target team size must be positive: " + targetTeamSize);
        }

        int maxBudget = Math.max(1, maxCandidatesToEvaluate);
        Set<Long> reqSkills = requiredSkillIds != null ? requiredSkillIds : Collections.emptySet();

        // If candidate pool exactly equals target size, evaluate the single possible team
        if (candidatePool.size() == targetTeamSize) {
            return evaluateTeam(candidatePool, reqSkills, 1);
        }

        Set<Set<Long>> evaluatedTeamKeySet = new HashSet<>();
        int[] evalCounter = new int[]{0};
        Comparator<ScoredCandidateTeam> teamComparator = scoringPolicy.teamComparator();
        ScoredCandidateTeam bestTeam = null;

        // --- Phase 1: Heuristic Seeds ---

        // Seed 1: Greedy marginal skill coverage (prioritizing complementary skills)
        List<TeamSelectionMember> seed1 = buildMarginalSkillSeed(candidatePool, reqSkills, targetTeamSize);
        bestTeam = evaluateAndRecord(seed1, reqSkills, evalCounter, evaluatedTeamKeySet);

        // Seed 2: Workload & available capacity priority
        if (evalCounter[0] < maxBudget) {
            List<TeamSelectionMember> seed2 = buildWorkloadPrioritySeed(candidatePool, targetTeamSize);
            ScoredCandidateTeam candidateSeed2 = evaluateAndRecord(seed2, reqSkills, evalCounter, evaluatedTeamKeySet);
            if (candidateSeed2 != null && teamComparator.compare(candidateSeed2, bestTeam) < 0) {
                bestTeam = candidateSeed2;
            }
        }

        // Seed 3: Balanced individual composite ranking
        if (evalCounter[0] < maxBudget) {
            List<TeamSelectionMember> seed3 = buildCompositeRankSeed(candidatePool, reqSkills, targetTeamSize);
            ScoredCandidateTeam candidateSeed3 = evaluateAndRecord(seed3, reqSkills, evalCounter, evaluatedTeamKeySet);
            if (candidateSeed3 != null && teamComparator.compare(candidateSeed3, bestTeam) < 0) {
                bestTeam = candidateSeed3;
            }
        }

        // --- Phase 2: Bounded Local 1-Swap Improvement ---
        boolean searchExhausted = false;
        while (evalCounter[0] < maxBudget && !searchExhausted) {
            boolean improved = false;
            List<TeamSelectionMember> currentBestMembers = new ArrayList<>(bestTeam.getMembers());
            Set<Long> currentMemberIds = new HashSet<>(bestTeam.getSortedEmployeeIds());

            List<TeamSelectionMember> unusedCandidates = candidatePool.stream()
                    .filter(c -> !currentMemberIds.contains(c.getEmployeeId()))
                    .sorted(Comparator.comparingDouble((TeamSelectionMember c) ->
                                    computeCandidateIndividualScore(c, reqSkills)).reversed()
                            .thenComparing(TeamSelectionMember::getEmployeeId))
                    .toList();

            // Order team members by individual composite score ascending (try replacing weakest member first)
            List<TeamSelectionMember> membersToTryReplace = currentBestMembers.stream()
                    .sorted(Comparator.comparingDouble((TeamSelectionMember c) ->
                                    computeCandidateIndividualScore(c, reqSkills))
                            .thenComparing(TeamSelectionMember::getEmployeeId))
                    .toList();

            for (TeamSelectionMember memberToRemove : membersToTryReplace) {
                if (evalCounter[0] >= maxBudget) {
                    break;
                }
                for (TeamSelectionMember candidateToAdd : unusedCandidates) {
                    if (evalCounter[0] >= maxBudget) {
                        break;
                    }

                    List<TeamSelectionMember> swappedTeam = new ArrayList<>(currentBestMembers);
                    swappedTeam.remove(memberToRemove);
                    swappedTeam.add(candidateToAdd);

                    ScoredCandidateTeam scoredCandidate = evaluateAndRecord(swappedTeam, reqSkills, evalCounter, evaluatedTeamKeySet);
                    if (scoredCandidate != null && teamComparator.compare(scoredCandidate, bestTeam) < 0) {
                        bestTeam = scoredCandidate;
                        improved = true;
                        break; // Step to new team
                    }
                }
                if (improved) {
                    break;
                }
            }

            if (!improved) {
                searchExhausted = true;
            }
        }

        return new ScoredCandidateTeam(
                bestTeam.getMembers(),
                bestTeam.getOptimizationScore(),
                bestTeam.getSkillCoveragePercentage(),
                bestTeam.getCoveredSkillCount(),
                bestTeam.getWorkloadScore(),
                bestTeam.getAvailabilityScore(),
                bestTeam.getWorkloadSummary(),
                bestTeam.getAvailabilitySummary(),
                evalCounter[0]
        );
    }

    private ScoredCandidateTeam evaluateAndRecord(List<TeamSelectionMember> members,
                                                 Set<Long> reqSkills,
                                                 int[] evalCounter,
                                                 Set<Set<Long>> evaluatedTeamKeySet) {
        Set<Long> key = members.stream().map(TeamSelectionMember::getEmployeeId).collect(Collectors.toSet());
        if (evaluatedTeamKeySet.contains(key)) {
            return null;
        }
        evaluatedTeamKeySet.add(key);
        evalCounter[0]++;
        return evaluateTeam(members, reqSkills, evalCounter[0]);
    }

    private ScoredCandidateTeam evaluateTeam(List<TeamSelectionMember> members,
                                            Set<Long> reqSkills,
                                            int evalCount) {
        Set<Long> coveredSkills = new HashSet<>();
        for (TeamSelectionMember m : members) {
            if (m.getContributedSkillIds() != null) {
                for (Long sId : m.getContributedSkillIds()) {
                    if (reqSkills.isEmpty() || reqSkills.contains(sId)) {
                        coveredSkills.add(sId);
                    }
                }
            }
        }

        int coveredCount = coveredSkills.size();
        double skillCoveragePercentage = scoringPolicy.calculateSkillCoveragePercentage(coveredCount, reqSkills.size());
        double workloadScore = scoringPolicy.calculateTeamWorkloadScore(members);
        double availabilityScore = scoringPolicy.calculateTeamAvailabilityScore(members);
        double optimizationScore = scoringPolicy.calculateOptimizationScore(skillCoveragePercentage, workloadScore, availabilityScore);
        TeamWorkloadSummary workloadSummary = scoringPolicy.buildWorkloadSummary(members);
        TeamAvailabilitySummary availabilitySummary = scoringPolicy.buildAvailabilitySummary(members);

        return new ScoredCandidateTeam(
                members,
                optimizationScore,
                skillCoveragePercentage,
                coveredCount,
                workloadScore,
                availabilityScore,
                workloadSummary,
                availabilitySummary,
                evalCount
        );
    }

    private List<TeamSelectionMember> buildMarginalSkillSeed(List<TeamSelectionMember> pool,
                                                            Set<Long> reqSkills,
                                                            int targetTeamSize) {
        List<TeamSelectionMember> remaining = new ArrayList<>(pool);
        List<TeamSelectionMember> selected = new ArrayList<>();
        Set<Long> coveredSoFar = new HashSet<>();

        while (selected.size() < targetTeamSize && !remaining.isEmpty()) {
            final Set<Long> currentCovered = coveredSoFar;
            remaining.sort((c1, c2) -> {
                int marginal1 = countMarginalSkills(c1, currentCovered, reqSkills);
                int marginal2 = countMarginalSkills(c2, currentCovered, reqSkills);
                int c = Integer.compare(marginal2, marginal1);
                if (c != 0) return c;

                c = Double.compare(c2.getAvailableCapacityHours(), c1.getAvailableCapacityHours());
                if (c != 0) return c;

                c = Double.compare(c1.getUtilizationPercentage(), c2.getUtilizationPercentage());
                if (c != 0) return c;

                c = Double.compare(scoringPolicy.calculateMemberAvailabilityScore(c2.getAvailabilityStatus()),
                        scoringPolicy.calculateMemberAvailabilityScore(c1.getAvailabilityStatus()));
                if (c != 0) return c;

                return Long.compare(c1.getEmployeeId(), c2.getEmployeeId());
            });

            TeamSelectionMember chosen = remaining.remove(0);
            selected.add(chosen);
            if (chosen.getContributedSkillIds() != null) {
                for (Long sId : chosen.getContributedSkillIds()) {
                    if (reqSkills.isEmpty() || reqSkills.contains(sId)) {
                        coveredSoFar.add(sId);
                    }
                }
            }
        }

        return selected;
    }

    private int countMarginalSkills(TeamSelectionMember candidate, Set<Long> coveredSoFar, Set<Long> reqSkills) {
        if (candidate.getContributedSkillIds() == null) return 0;
        int count = 0;
        for (Long sId : candidate.getContributedSkillIds()) {
            if ((reqSkills.isEmpty() || reqSkills.contains(sId)) && !coveredSoFar.contains(sId)) {
                count++;
            }
        }
        return count;
    }

    private List<TeamSelectionMember> buildWorkloadPrioritySeed(List<TeamSelectionMember> pool, int targetTeamSize) {
        List<TeamSelectionMember> sorted = new ArrayList<>(pool);
        sorted.sort((c1, c2) -> {
            int c = Double.compare(c2.getAvailableCapacityHours(), c1.getAvailableCapacityHours());
            if (c != 0) return c;

            c = Double.compare(c1.getUtilizationPercentage(), c2.getUtilizationPercentage());
            if (c != 0) return c;

            c = Double.compare(scoringPolicy.calculateMemberAvailabilityScore(c2.getAvailabilityStatus()),
                    scoringPolicy.calculateMemberAvailabilityScore(c1.getAvailabilityStatus()));
            if (c != 0) return c;

            return Long.compare(c1.getEmployeeId(), c2.getEmployeeId());
        });

        return sorted.subList(0, Math.min(targetTeamSize, sorted.size()));
    }

    private List<TeamSelectionMember> buildCompositeRankSeed(List<TeamSelectionMember> pool,
                                                            Set<Long> reqSkills,
                                                            int targetTeamSize) {
        List<TeamSelectionMember> sorted = new ArrayList<>(pool);
        sorted.sort((c1, c2) -> {
            int c = Double.compare(computeCandidateIndividualScore(c2, reqSkills),
                    computeCandidateIndividualScore(c1, reqSkills));
            if (c != 0) return c;
            return Long.compare(c1.getEmployeeId(), c2.getEmployeeId());
        });

        return sorted.subList(0, Math.min(targetTeamSize, sorted.size()));
    }

    private double computeCandidateIndividualScore(TeamSelectionMember candidate, Set<Long> reqSkills) {
        int contributedCount = 0;
        if (candidate.getContributedSkillIds() != null) {
            for (Long sId : candidate.getContributedSkillIds()) {
                if (reqSkills.isEmpty() || reqSkills.contains(sId)) {
                    contributedCount++;
                }
            }
        }
        double skillRatio = reqSkills.isEmpty() ? 100.0 : ((double) contributedCount / reqSkills.size()) * 100.0;
        double workloadScore = scoringPolicy.calculateMemberWorkloadScore(candidate.getUtilizationPercentage(), candidate.getCapacityStatus());
        double availScore = scoringPolicy.calculateMemberAvailabilityScore(candidate.getAvailabilityStatus());

        return scoringPolicy.calculateOptimizationScore(skillRatio, workloadScore, availScore);
    }
}
