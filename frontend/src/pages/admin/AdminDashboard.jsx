import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import StatCard from '../../components/ui/StatCard';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import Button from '../../components/Button';
import { analyticsService } from '../../services/analyticsService';
import api from '../../services/api';

/**
 * System Administration Dashboard (Stage 12.6A)
 * Connected directly to live backend endpoints:
 * - GET /api/analytics/overview (cross-domain system totals: workforce, jobs, apps, projects, tasks)
 * - GET /api/health/ready (application and PostgreSQL readiness probe)
 */
export default function AdminDashboard() {
  const { user } = useAuth();

  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);
  const [metrics, setMetrics] = useState({
    totalUsers: 0,
    totalEmployees: 0,
    totalCandidates: 0,
    totalProjects: 0,
    activeProjects: 0,
    totalJobs: 0,
    openJobs: 0,
    totalTasks: 0,
    totalApplications: 0,
    systemHealthy: true,
    databaseHealthy: true,
  });

  const loadDashboardData = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const [overviewRes, healthRes] = await Promise.allSettled([
        analyticsService.getOverviewAnalytics(),
        api.get('/api/health/ready'),
      ]);

      if (overviewRes.status === 'rejected' && healthRes.status === 'rejected') {
        throw new Error(
          overviewRes.reason?.data?.error ||
          overviewRes.reason?.message ||
          'Failed to load administrator dashboard metrics.'
        );
      }

      const overview = overviewRes.status === 'fulfilled' && overviewRes.value
        ? overviewRes.value
        : {
            workforce: { totalUsers: 0, totalEmployees: 0, totalCandidates: 0 },
            projects: { totalProjects: 0, activeProjects: 0 },
            jobs: { totalJobs: 0, openJobs: 0 },
            tasks: { totalTasks: 0 },
            applications: { totalApplications: 0 },
          };

      const health = healthRes.status === 'fulfilled' && healthRes.value
        ? healthRes.value
        : { status: 'UNKNOWN', components: { database: 'UNKNOWN' } };

      const isSysHealthy = health.status === 'UP';
      const isDbHealthy = health.components?.database === 'UP';

      setMetrics({
        totalUsers: overview.workforce?.totalUsers || 0,
        totalEmployees: overview.workforce?.totalEmployees || 0,
        totalCandidates: overview.workforce?.totalCandidates || 0,
        totalProjects: overview.projects?.totalProjects || 0,
        activeProjects: overview.projects?.activeProjects || 0,
        totalJobs: overview.jobs?.totalJobs || 0,
        openJobs: overview.jobs?.openJobs || 0,
        totalTasks: overview.tasks?.totalTasks || 0,
        totalApplications: overview.applications?.totalApplications || 0,
        systemHealthy: isSysHealthy,
        databaseHealthy: isDbHealthy,
      });
    } catch (err) {
      setError(
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Unable to load administrator metrics. Please verify network connectivity.'
      );
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    loadDashboardData();
  }, [loadDashboardData]);

  return (
    <PageContainer>
      <PageHeader
        title="System Administration Dashboard"
        description="Comprehensive platform management, system readiness overview, user access administration, and organizational analytics."
        badge="Super Admin"
        badgeType="admin"
        actions={
          <div className="flex flex-wrap items-center gap-2 sm:gap-3">
            <Link to="/admin/users">
              <Button variant="primary" size="sm">
                User Management
              </Button>
            </Link>
            <Link to="/analytics">
              <Button variant="outline" size="sm">
                System Analytics
              </Button>
            </Link>
            <Link to="/recommendations">
              <Button variant="outline" size="sm">
                Intelligence Governance
              </Button>
            </Link>
          </div>
        }
      />

      {/* Loading & Error States */}
      {isLoading ? (
        <LoadingState message="Fetching system administration metrics..." />
      ) : error ? (
        <ErrorState
          title="Dashboard Data Unavailable"
          message={error}
          onRetry={loadDashboardData}
        />
      ) : (
        <>
          {/* Metric Cards (Live Data) */}
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-5">
            <StatCard
              title="Platform Users"
              value={metrics.totalUsers}
              description={`${metrics.totalEmployees} employees, ${metrics.totalCandidates} candidates`}
              badge="5 Roles"
              badgeType="info"
              icon={
                <svg className="w-4 h-4 text-rose-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M12 4.354a4 4 0 110 5.292M15 21H3v-1a6 6 0 0112 0v1zm0 0h6v-1a6 6 0 00-9-5.197M13 7a4 4 0 11-8 0 4 4 0 018 0z" />
                </svg>
              }
            />

            <StatCard
              title="System Services"
              value={metrics.systemHealthy ? "Operational" : "Degraded"}
              description={metrics.databaseHealthy ? "PostgreSQL & Spring Boot UP" : "Database Service Degraded"}
              badge={metrics.systemHealthy ? "Healthy" : "Alert"}
              badgeType={metrics.systemHealthy ? "success" : "danger"}
              icon={
                <svg className="w-4 h-4 text-emerald-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M9 12l2 2 4-4m6 2a9 9 0 11-18 0 9 9 0 0118 0z" />
                </svg>
              }
            />

            <StatCard
              title="Active Projects"
              value={metrics.activeProjects}
              description={`${metrics.totalProjects} total projects, ${metrics.totalTasks} tasks`}
              badge="Portfolio"
              badgeType={metrics.activeProjects > 0 ? "info" : "neutral"}
              icon={
                <svg className="w-4 h-4 text-brand-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M19 11H5m14 0a2 2 0 012 2v6a2 2 0 01-2 2H5a2 2 0 01-2-2v-6a2 2 0 012-2m14 0V9a2 2 0 00-2-2M5 11V9a2 2 0 012-2m0 0V5a2 2 0 012-2h6a2 2 0 012 2v2M7 7h10" />
                </svg>
              }
            />

            <StatCard
              title="Talent Operations"
              value={metrics.totalApplications}
              description={`${metrics.totalJobs} job openings (${metrics.openJobs} active)`}
              badge="Enforced"
              badgeType="success"
              icon={
                <svg className="w-4 h-4 text-amber-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M9 12l2 2 4-4m5.618-4.016A11.955 11.955 0 0112 2.944a11.955 11.955 0 01-8.618 3.04A12.02 12.02 0 003 9c0 5.591 3.824 10.29 9 11.622 5.176-1.332 9-6.03 9-11.622 0-1.042-.133-2.052-.382-3.016z" />
                </svg>
              }
            />
          </div>

          {/* Quick Actions & Workspace Context */}
          <div className="mt-8 bg-white rounded-xl border border-gray-200 p-6 shadow-sm">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 pb-4 border-b border-gray-100">
              <div className="min-w-0">
                <h2 className="text-base font-bold text-gray-900">Administrator System Control</h2>
                <p className="text-xs text-gray-500 mt-0.5 break-all">
                  Authenticated session: <span className="font-mono text-gray-700">{user?.email}</span>
                </p>
              </div>
              <Link to="/analytics" className="text-xs font-semibold text-brand-600 hover:text-brand-700 shrink-0">
                View Cross-Domain Analytics &rarr;
              </Link>
            </div>

            <div className="mt-5 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-5">
              <div className="p-4 rounded-xl bg-gray-50 border border-gray-200">
                <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-1">
                  User & Role Governance
                </h3>
                <p className="text-xs text-gray-600 leading-relaxed">
                  Search directory, promote or demote user roles with last-admin safeguards, and manage active status.
                </p>
                <div className="mt-3">
                  <Link to="/admin/users" className="text-xs font-medium text-brand-600 hover:underline">
                    Manage platform users &rarr;
                  </Link>
                </div>
              </div>

              <div className="p-4 rounded-xl bg-gray-50 border border-gray-200">
                <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-1">
                  Cross-Platform Analytics
                </h3>
                <p className="text-xs text-gray-600 leading-relaxed">
                  Query aggregate operational metrics across workforce headcount, job postings, application pipelines, projects, and capacity.
                </p>
                <div className="mt-3">
                  <Link to="/analytics" className="text-xs font-medium text-brand-600 hover:underline">
                    Inspect platform metrics &rarr;
                  </Link>
                </div>
              </div>

              <div className="p-4 rounded-xl bg-gray-50 border border-gray-200">
                <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-1">
                  AI Governance & Readiness
                </h3>
                <p className="text-xs text-gray-600 leading-relaxed">
                  Evaluate machine-learning recommendation models against heuristic baseline benchmarks before production activation.
                </p>
                <div className="mt-3">
                  <Link to="/recommendations?tab=readiness" className="text-xs font-medium text-brand-600 hover:underline">
                    Review strategy readiness &rarr;
                  </Link>
                </div>
              </div>

              <div className="p-4 rounded-xl bg-gray-50 border border-gray-200">
                <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-1">
                  System Health & Audit
                </h3>
                <p className="text-xs text-gray-600 leading-relaxed">
                  Verify decoupled liveness and database readiness probes, and inspect correlation ID propagation.
                </p>
                <div className="mt-3">
                  <a href="/api/health/ready" target="_blank" rel="noopener noreferrer" className="text-xs font-medium text-brand-600 hover:underline">
                    Inspect readiness endpoint &rarr;
                  </a>
                </div>
              </div>
            </div>
          </div>
        </>
      )}
    </PageContainer>
  );
}
