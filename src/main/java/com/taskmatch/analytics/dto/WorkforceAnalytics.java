package com.taskmatch.analytics.dto;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable analytics representation of workforce headcount by organizational roles.
 */
public class WorkforceAnalytics {

    private final long totalUsers;
    private final long totalEmployees;
    private final long totalCandidates;
    private final long totalHr;
    private final long totalManagers;
    private final long totalAdmins;
    private final Map<String, Long> countByRole;

    public WorkforceAnalytics(long totalUsers,
                              long totalEmployees,
                              long totalCandidates,
                              long totalHr,
                              long totalManagers,
                              long totalAdmins,
                              Map<String, Long> countByRole) {
        this.totalUsers = totalUsers;
        this.totalEmployees = totalEmployees;
        this.totalCandidates = totalCandidates;
        this.totalHr = totalHr;
        this.totalManagers = totalManagers;
        this.totalAdmins = totalAdmins;
        this.countByRole = countByRole != null ? Map.copyOf(countByRole) : Collections.emptyMap();
    }

    public static WorkforceAnalytics empty() {
        return new WorkforceAnalytics(0, 0, 0, 0, 0, 0, Collections.emptyMap());
    }

    public long getTotalUsers() {
        return totalUsers;
    }

    public long getTotalEmployees() {
        return totalEmployees;
    }

    public long getTotalCandidates() {
        return totalCandidates;
    }

    public long getTotalHr() {
        return totalHr;
    }

    public long getTotalManagers() {
        return totalManagers;
    }

    public long getTotalAdmins() {
        return totalAdmins;
    }

    public Map<String, Long> getCountByRole() {
        return countByRole;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof WorkforceAnalytics that)) return false;
        return totalUsers == that.totalUsers
                && totalEmployees == that.totalEmployees
                && totalCandidates == that.totalCandidates
                && totalHr == that.totalHr
                && totalManagers == that.totalManagers
                && totalAdmins == that.totalAdmins
                && Objects.equals(countByRole, that.countByRole);
    }

    @Override
    public int hashCode() {
        return Objects.hash(totalUsers, totalEmployees, totalCandidates, totalHr, totalManagers, totalAdmins, countByRole);
    }

    @Override
    public String toString() {
        return "WorkforceAnalytics{" +
                "totalUsers=" + totalUsers +
                ", totalEmployees=" + totalEmployees +
                ", totalCandidates=" + totalCandidates +
                ", totalHr=" + totalHr +
                ", totalManagers=" + totalManagers +
                ", totalAdmins=" + totalAdmins +
                ", countByRole=" + countByRole +
                '}';
    }
}
