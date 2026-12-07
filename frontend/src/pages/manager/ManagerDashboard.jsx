import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import StatCard from '../../components/ui/StatCard';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import Button from '../../components/Button';
import projectService from '../../services/projectService';
import workforceIntelligenceService from '../../services/workforceIntelligenceService';

/**
 * Manager Dashboard (Stage 12.6A)
 * Connected directly to live backend endpoints:
 * - GET /api/projects/managed/summary (strictly scoped to projects managed by authenticated manager)
 * - GET /api/tasks/delivery-risk/summary (portfolio delivery risk assessment)
 */
export default function ManagerDashboard() {
  const { user } = useAuth();

  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);
  const [metrics, setMetrics] = useState({
    totalProjects: 0,
    activeProjects: 0,
    totalTasks: 0,
    openTasks: 0,
    completedTasks: 0,
    totalMembers: 0,
    deliveryRiskLevel: 'LOW',
    deliveryRiskBadge: 'Stable',
    deliveryRiskBadgeType: 'success',
    elevatedRiskTasksCount: 0,
  });

  const loadDashboardData = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const [summaryRes, riskRes] = await Promise.allSettled([
        projectService.getManagedSummary(),
        workforceIntelligenceService.getDeliveryRiskSummary(40, 3),
      ]);

      if (summaryRes.status === 'rejected' && riskRes.status === 'rejected') {
        throw new Error(
          summaryRes.reason?.data?.error ||
          summaryRes.reason?.message ||
          'Failed to load manager dashboard metrics.'
        );
      }

      const summary = summaryRes.status === 'fulfilled' && summaryRes.value
        ? summaryRes.value
        : {
            totalProjects: 0,
            activeProjects: 0,
            totalTasks: 0,
            openTasks: 0,
            completedTasks: 0,
            totalMembers: 0,
          };

      const risk = riskRes.status === 'fulfilled' && riskRes.value
        ? riskRes.value
        : {
            criticalRiskTasksCount: 0,
            highRiskTasksCount: 0,
            mediumRiskTasksCount: 0,
            lowRiskTasksCount: 0,
          };

      const critical = risk.criticalRiskTasksCount || 0;
      const high = risk.highRiskTasksCount || 0;
      const medium = risk.mediumRiskTasksCount || 0;
      const elevated = critical + high;

      let riskLevel = 'LOW';
      let riskBadge = 'Stable';
      let riskBadgeType = 'success';

      if (critical > 0) {
        riskLevel = 'CRITICAL';
        riskBadge = 'Critical';
        riskBadgeType = 'danger';
      } else if (high > 0) {
        riskLevel = 'HIGH';
        riskBadge = 'Elevated';
        riskBadgeType = 'warning';
      } else if (medium > 0) {
        riskLevel = 'MEDIUM';
        riskBadge = 'Moderate';
        riskBadgeType = 'warning';
      }

      setMetrics({
        totalProjects: summary.totalProjects || 0,
        activeProjects: summary.activeProjects || 0,
        totalTasks: summary.totalTasks || 0,
        openTasks: summary.openTasks || 0,
        completedTasks: summary.completedTasks || 0,
        totalMembers: summary.totalMembers || 0,
        deliveryRiskLevel: riskLevel,
        deliveryRiskBadge: riskBadge,
        deliveryRiskBadgeType: riskBadgeType,
        elevatedRiskTasksCount: elevated,
      });
    } catch (err) {
      setError(
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Unable to load manager metrics. Please verify network connectivity.'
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
        title="Manager Dashboard"
        description="Oversee project delivery, manage task assignments, evaluate team staffing, and monitor operational delivery risk."
        badge="Management Workspace"
        badgeType="manager"
        actions={
          <div className="flex flex-wrap items-center gap-2 sm:gap-3">
            <Link to="/team-formation">
              <Button variant="outline" size="sm">
                ⚡ Team Formation
              </Button>
            </Link>
            <Link to="/projects/new">
              <Button variant="primary" size="sm">
                + Create Project
              </Button>
            </Link>
            <Link to="/tasks/new">
              <Button variant="outline" size="sm">
                + Create Task
              </Button>
            </Link>
          </div>
        }
      />

      {/* Loading & Error States */}
      {isLoading ? (
        <LoadingState message="Fetching manager delivery metrics..." />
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
              title="Active Projects"
              value={metrics.activeProjects}
              description={`${metrics.totalProjects} total managed projects`}
              badge={metrics.activeProjects > 0 ? "In Delivery" : "Planning"}
              badgeType={metrics.activeProjects > 0 ? "info" : "neutral"}
              icon={
                <svg className="w-4 h-4 text-amber-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M19 11H5m14 0a2 2 0 012 2v6a2 2 0 01-2 2H5a2 2 0 01-2-2v-6a2 2 0 012-2m14 0V9a2 2 0 00-2-2M5 11V9a2 2 0 012-2m0 0V5a2 2 0 012-2h6a2 2 0 012 2v2M7 7h10" />
                </svg>
              }
            />

            <StatCard
              title="Project Tasks"
              value={metrics.totalTasks}
              description={`${metrics.openTasks} open & in-progress`}
              badge={metrics.totalTasks > 0 ? `${metrics.completedTasks} Done` : "No Tasks"}
              badgeType={metrics.completedTasks > 0 ? "success" : "neutral"}
              icon={
                <svg className="w-4 h-4 text-brand-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2m-3 7h3m-3 4h3m-6-4h.01M9 16h.01" />
                </svg>
              }
            />

            <StatCard
              title="Team Staffing"
              value={metrics.totalMembers}
              description="Assigned project members"
              badge={metrics.totalMembers > 0 ? "Staffed" : "Unstaffed"}
              badgeType={metrics.totalMembers > 0 ? "success" : "neutral"}
              icon={
                <svg className="w-4 h-4 text-purple-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M12 4.354a4 4 0 110 5.292M15 21H3v-1a6 6 0 0112 0v1zm0 0h6v-1a6 6 0 00-9-5.197M13 7a4 4 0 11-8 0 4 4 0 018 0z" />
                </svg>
              }
            />

            <StatCard
              title="Delivery Risk"
              value={metrics.deliveryRiskLevel}
              description={metrics.elevatedRiskTasksCount > 0 ? `${metrics.elevatedRiskTasksCount} tasks at risk` : "Schedule & capacity stable"}
              badge={metrics.deliveryRiskBadge}
              badgeType={metrics.deliveryRiskBadgeType}
              icon={
                <svg className="w-4 h-4 text-emerald-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M9 12l2 2 4-4m5.618-4.016A11.955 11.955 0 0112 2.944a11.955 11.955 0 01-8.618 3.04A12.02 12.02 0 003 9c0 5.591 3.824 10.29 9 11.622 5.176-1.332 9-6.03 9-11.622 0-1.042-.133-2.052-.382-3.016z" />
                </svg>
              }
            />
          </div>

          {/* Quick Actions & Workspace Context */}
          <div className="mt-8 bg-white rounded-xl border border-gray-200 p-6 shadow-sm">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 pb-4 border-b border-gray-100">
              <div className="min-w-0">
                <h2 className="text-base font-bold text-gray-900">Manager Operational Workspace</h2>
                <p className="text-xs text-gray-500 mt-0.5 break-all">
                  Authenticated session: <span className="font-mono text-gray-700">{user?.email}</span>
                </p>
              </div>
              <Link to="/projects" className="text-xs font-semibold text-brand-600 hover:text-brand-700 shrink-0">
                View All Projects &rarr;
              </Link>
            </div>

            <div className="mt-5 grid grid-cols-1 md:grid-cols-3 gap-5">
              <div className="p-4 rounded-xl bg-gray-50 border border-gray-200">
                <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-1">
                  Project Portfolio
                </h3>
                <p className="text-xs text-gray-600 leading-relaxed">
                  Monitor delivery milestones, track project status lifecycles, and coordinate tasks across your managed initiatives.
                </p>
                <div className="mt-3">
                  <Link to="/projects" className="text-xs font-medium text-brand-600 hover:underline">
                    Manage initiatives &rarr;
                  </Link>
                </div>
              </div>

              <div className="p-4 rounded-xl bg-gray-50 border border-gray-200">
                <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-1">
                  Task Staffing & Suitability
                </h3>
                <p className="text-xs text-gray-600 leading-relaxed">
                  Assign employees to tasks balancing 70% skill proficiency coverage against 30% weekly workload capacity limits.
                </p>
                <div className="mt-3">
                  <Link to="/tasks" className="text-xs font-medium text-brand-600 hover:underline">
                    Inspect task backlog &rarr;
                  </Link>
                </div>
              </div>

              <div className="p-4 rounded-xl bg-gray-50 border border-gray-200">
                <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-1">
                  Risk & Delivery Intelligence
                </h3>
                <p className="text-xs text-gray-600 leading-relaxed">
                  Simulate task reassignments and evaluate delivery risk factors (overdue, imminent deadlines, overloaded assignees).
                </p>
                <div className="mt-3">
                  <Link to="/recommendations?tab=health" className="text-xs font-medium text-brand-600 hover:underline">
                    View delivery risk &rarr;
                  </Link>
                </div>
              </div>
            </div>
          </div>
        </>
      )}
    </PageContainer>
  );
}
