import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import StatCard from '../../components/ui/StatCard';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import Button from '../../components/Button';
import taskService from '../../services/taskService';
import projectService from '../../services/projectService';

/**
 * Employee Dashboard (Stage 12.6A)
 * Connected directly to live backend endpoints:
 * - GET /api/tasks/my/workload (assigned tasks, active/completed counts, allocated hours, overload flag)
 * - GET /api/projects/my (enrolled project memberships)
 */
export default function EmployeeDashboard() {
  const { user } = useAuth();

  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);
  const [metrics, setMetrics] = useState({
    totalAssignedTasks: 0,
    activeTasksCount: 0,
    completedTasksCount: 0,
    projectMembershipsCount: 0,
    activeEstimatedHours: 0,
    capacityThreshold: 40,
    overloaded: false,
    utilizationPercentage: 0,
  });

  const loadDashboardData = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const [workloadRes, projectsRes] = await Promise.allSettled([
        taskService.getMyWorkload(40),
        projectService.getMyProjects(),
      ]);

      if (workloadRes.status === 'rejected' && projectsRes.status === 'rejected') {
        throw new Error(
          workloadRes.reason?.data?.error ||
          workloadRes.reason?.message ||
          'Failed to load employee dashboard metrics.'
        );
      }

      const workload = workloadRes.status === 'fulfilled' && workloadRes.value
        ? workloadRes.value
        : {
            totalAssignedTasks: 0,
            activeTasksCount: 0,
            completedTasksCount: 0,
            activeEstimatedHours: 0,
            capacityThreshold: 40,
            overloaded: false,
          };

      const projects = projectsRes.status === 'fulfilled' && Array.isArray(projectsRes.value)
        ? projectsRes.value
        : [];

      const threshold = workload.capacityThreshold || 40;
      const hours = workload.activeEstimatedHours || 0;
      const util = threshold > 0 ? ((hours / threshold) * 100).toFixed(1) : '0.0';

      setMetrics({
        totalAssignedTasks: workload.totalAssignedTasks || 0,
        activeTasksCount: workload.activeTasksCount || 0,
        completedTasksCount: workload.completedTasksCount || 0,
        projectMembershipsCount: projects.length,
        activeEstimatedHours: hours,
        capacityThreshold: threshold,
        overloaded: Boolean(workload.overloaded),
        utilizationPercentage: parseFloat(util),
      });
    } catch (err) {
      setError(
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Unable to load employee metrics. Please verify network connectivity.'
      );
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    loadDashboardData();
  }, [loadDashboardData]);

  // Derived capacity badge and label
  const getCapacityStatus = () => {
    if (metrics.overloaded) {
      return { label: 'OVER_CAPACITY', badge: 'Overloaded', badgeType: 'danger' };
    }
    if (metrics.activeEstimatedHours >= metrics.capacityThreshold) {
      return { label: 'AT_CAPACITY', badge: 'At Limit', badgeType: 'warning' };
    }
    if (metrics.activeEstimatedHours > metrics.capacityThreshold * 0.8) {
      return { label: 'NEAR_CAPACITY', badge: 'Near Limit', badgeType: 'warning' };
    }
    return { label: 'AVAILABLE', badge: 'Optimal', badgeType: 'success' };
  };

  const capacityStatus = getCapacityStatus();

  return (
    <PageContainer>
      <PageHeader
        title="Employee Dashboard"
        description="Monitor your assigned tasks, execution progress, project memberships, and weekly operational capacity."
        badge="Employee Workspace"
        badgeType="employee"
        actions={
          <div className="flex flex-wrap items-center gap-2 sm:gap-3">
            <Link to="/tasks/my">
              <Button variant="primary" size="sm">
                My Tasks
              </Button>
            </Link>
            <Link to="/projects">
              <Button variant="outline" size="sm">
                Enrolled Projects
              </Button>
            </Link>
          </div>
        }
      />

      {/* Loading & Error States */}
      {isLoading ? (
        <LoadingState message="Fetching employee metrics..." />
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
              title="Assigned Tasks"
              value={metrics.totalAssignedTasks}
              description={`${metrics.activeTasksCount} in-progress, ${metrics.completedTasksCount} completed`}
              badge={metrics.totalAssignedTasks > 0 ? "Active" : "No Tasks"}
              badgeType={metrics.totalAssignedTasks > 0 ? "success" : "neutral"}
              icon={
                <svg className="w-4 h-4 text-brand-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2m-6 9l2 2 4-4" />
                </svg>
              }
            />

            <StatCard
              title="Project Memberships"
              value={metrics.projectMembershipsCount}
              description="Enrolled workforce projects"
              badge={metrics.projectMembershipsCount > 0 ? "Enrolled" : "None"}
              badgeType={metrics.projectMembershipsCount > 0 ? "info" : "neutral"}
              icon={
                <svg className="w-4 h-4 text-purple-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M19 11H5m14 0a2 2 0 012 2v6a2 2 0 01-2 2H5a2 2 0 01-2-2v-6a2 2 0 012-2m14 0V9a2 2 0 00-2-2M5 11V9a2 2 0 012-2m0 0V5a2 2 0 012-2h6a2 2 0 012 2v2M7 7h10" />
                </svg>
              }
            />

            <StatCard
              title="Allocated Hours"
              value={`${metrics.activeEstimatedHours}.0h`}
              description={`${metrics.utilizationPercentage}% of ${metrics.capacityThreshold}h base`}
              badge={`${metrics.utilizationPercentage}%`}
              badgeType={metrics.overloaded ? "danger" : metrics.utilizationPercentage > 80 ? "warning" : "info"}
              icon={
                <svg className="w-4 h-4 text-amber-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z" />
                </svg>
              }
            />

            <StatCard
              title="Capacity Status"
              value={capacityStatus.label}
              description="Weekly allocation and availability"
              badge={capacityStatus.badge}
              badgeType={capacityStatus.badgeType}
              icon={
                <svg className="w-4 h-4 text-emerald-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M9 12l2 2 4-4m6 2a9 9 0 11-18 0 9 9 0 0118 0z" />
                </svg>
              }
            />
          </div>

          {/* Quick Actions & Workspace Context */}
          <div className="mt-8 bg-white rounded-xl border border-gray-200 p-6 shadow-sm">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 pb-4 border-b border-gray-100">
              <div className="min-w-0">
                <h2 className="text-base font-bold text-gray-900">Employee Workspace</h2>
                <p className="text-xs text-gray-500 mt-0.5 break-all">
                  Authenticated session: <span className="font-mono text-gray-700">{user?.email}</span>
                </p>
              </div>
              <Link to="/tasks/my" className="text-xs font-semibold text-brand-600 hover:text-brand-700 shrink-0">
                View Assigned Tasks &rarr;
              </Link>
            </div>

            <div className="mt-5 grid grid-cols-1 md:grid-cols-3 gap-5">
              <div className="p-4 rounded-xl bg-gray-50 border border-gray-200">
                <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-1">
                  Task Execution
                </h3>
                <p className="text-xs text-gray-600 leading-relaxed">
                  Update execution progress, transition task statuses (TODO, IN_PROGRESS, COMPLETED), and track completion milestones.
                </p>
                <div className="mt-3">
                  <Link to="/tasks/my" className="text-xs font-medium text-brand-600 hover:underline">
                    Manage active tasks &rarr;
                  </Link>
                </div>
              </div>

              <div className="p-4 rounded-xl bg-gray-50 border border-gray-200">
                <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-1">
                  Enrolled Projects
                </h3>
                <p className="text-xs text-gray-600 leading-relaxed">
                  Inspect projects where you are assigned as Team Lead, Member, or Contributor, and review team rosters.
                </p>
                <div className="mt-3">
                  <Link to="/projects" className="text-xs font-medium text-brand-600 hover:underline">
                    View project portfolio &rarr;
                  </Link>
                </div>
              </div>

              <div className="p-4 rounded-xl bg-gray-50 border border-gray-200">
                <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-1">
                  Skills & Proficiency
                </h3>
                <p className="text-xs text-gray-600 leading-relaxed">
                  Maintain your technical skill proficiencies to ensure optimal matching for incoming project initiatives.
                </p>
                <div className="mt-3">
                  <Link to="/profile" className="text-xs font-medium text-brand-600 hover:underline">
                    Update technical skills &rarr;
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
