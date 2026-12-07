import React, { useState, useEffect, useCallback, useMemo } from 'react';
import { useAuth } from '../../context/AuthContext';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import StatCard from '../../components/ui/StatCard';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import { analyticsService } from '../../services/analyticsService';
import { jobService } from '../../services/jobService';
import { projectService } from '../../services/projectService';
import { formatPercentage } from '../../utils/formatters';
import { handleTabListKeyDown } from '../../utils/tabKeyboard';

export default function AnalyticsPage() {
  const { user } = useAuth();
  const role = user?.role;

  const visibleTabs = useMemo(() => {
    if (role === 'HR') {
      return [
        { id: 'workforce', label: 'Workforce Headcount' },
        { id: 'jobs', label: 'Jobs & Applications' },
        { id: 'overview', label: 'Operational Overview' },
      ];
    }
    if (role === 'MANAGER') {
      return [
        { id: 'projects', label: 'Projects & Tasks' },
        { id: 'workload', label: 'Workload & Capacity' },
        { id: 'overview', label: 'Operational Overview' },
      ];
    }
    return [
      { id: 'overview', label: 'Operational Overview' },
      { id: 'workforce', label: 'Workforce Headcount' },
      { id: 'jobs', label: 'Jobs & Applications' },
      { id: 'projects', label: 'Projects & Tasks' },
      { id: 'workload', label: 'Workload & Capacity' },
    ];
  }, [role]);

  const defaultTab = role === 'HR' ? 'workforce' : role === 'MANAGER' ? 'projects' : 'overview';
  const [activeTab, setActiveTab] = useState(defaultTab);

  useEffect(() => {
    if (!visibleTabs.some((t) => t.id === activeTab)) {
      setActiveTab(defaultTab);
    }
  }, [visibleTabs, defaultTab, activeTab]);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  // Data states
  const [overviewData, setOverviewData] = useState(null);
  const [workforceData, setWorkforceData] = useState(null);
  const [jobData, setJobData] = useState(null);
  const [applicationData, setApplicationData] = useState(null);
  const [projectData, setProjectData] = useState(null);
  const [taskData, setTaskData] = useState(null);
  const [workloadData, setWorkloadData] = useState(null);

  // Dropdown selector state
  const [jobsList, setJobsList] = useState([]);
  const [projectsList, setProjectsList] = useState([]);
  const [selectedJobId, setSelectedJobId] = useState('');
  const [selectedProjectId, setSelectedProjectId] = useState('');
  const [selectedWorkloadProjectId, setSelectedWorkloadProjectId] = useState('');

  // Fetch filter options (jobs and projects) once
  useEffect(() => {
    async function loadFilterOptions() {
      try {
        const promises = [];
        if (role !== 'MANAGER') {
          promises.push(
            jobService
              .getAllJobs()
              .then((data) => setJobsList(data || []))
              .catch(() => {})
          );
        }
        if (role !== 'HR') {
          promises.push(
            projectService
              .getAllProjects()
              .then((data) => setProjectsList(data || []))
              .catch(() => {})
          );
        }
        await Promise.allSettled(promises);
      } catch {
        // Non-critical, filter dropdowns will just be empty
      }
    }
    loadFilterOptions();
  }, [role]);

  // Fetch tab data
  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      if (activeTab === 'overview') {
        const data = await analyticsService.getOverviewAnalytics();
        setOverviewData(data);
      } else if (activeTab === 'workforce') {
        const data = await analyticsService.getWorkforceAnalytics();
        setWorkforceData(data);
      } else if (activeTab === 'jobs') {
        const [jobs, apps] = await Promise.all([
          analyticsService.getJobAnalytics(),
          analyticsService.getApplicationAnalytics(selectedJobId || null),
        ]);
        setJobData(jobs);
        setApplicationData(apps);
      } else if (activeTab === 'projects') {
        const [projects, tasks] = await Promise.all([
          analyticsService.getProjectAnalytics(),
          analyticsService.getTaskAnalytics(selectedProjectId || null),
        ]);
        setProjectData(projects);
        setTaskData(tasks);
      } else if (activeTab === 'workload') {
        const data = await analyticsService.getWorkloadAnalytics(
          selectedWorkloadProjectId || null
        );
        setWorkloadData(data);
      }
    } catch (err) {
      setError(err?.message || 'Failed to load analytics telemetry.');
    } finally {
      setLoading(false);
    }
  }, [activeTab, selectedJobId, selectedProjectId, selectedWorkloadProjectId]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  return (
    <PageContainer>
      <PageHeader
        title="Workforce & Operational Analytics"
        description="Comprehensive real-time telemetry and aggregate reporting across workforce headcount, recruitment, projects, execution, and capacity."
      />

      {/* Tabs */}
      <div className="mt-6 border-b border-gray-200">
        <div
          role="tablist"
          aria-label="Analytics tabs"
          className="flex space-x-4 overflow-x-auto pb-1"
        >
          {visibleTabs.map((tab) => {
            const isActive = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                type="button"
                role="tab"
                aria-selected={isActive}
                onClick={() => setActiveTab(tab.id)}
                onKeyDown={(e) =>
                  handleTabListKeyDown(e, visibleTabs, activeTab, setActiveTab)
                }
                className={`whitespace-nowrap px-4 py-2.5 text-sm font-medium border-b-2 focus:outline-none focus:ring-2 focus:ring-brand-500 transition ${
                  isActive
                    ? 'border-brand-600 text-brand-600 font-semibold'
                    : 'border-transparent text-gray-600 hover:text-gray-800 hover:border-gray-300'
                }`}
              >
                {tab.label}
              </button>
            );
          })}
        </div>
      </div>

      {/* Content Area */}
      <div className="mt-6">
        {loading ? (
          <LoadingState message="Aggregating operational analytics..." />
        ) : error ? (
          <ErrorState message={error} onRetry={loadData} />
        ) : (
          <>
            {/* TAB 1: OVERVIEW */}
            {activeTab === 'overview' && overviewData && (
              <div className="space-y-8">
                {/* Workforce Snapshot */}
                <div>
                  <h2 className="text-sm font-bold uppercase tracking-wider text-gray-600 mb-3">
                    Workforce Headcount Overview
                  </h2>
                  <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
                    <StatCard
                      title="Total Users"
                      value={overviewData.workforce?.totalUsers ?? 0}
                      description="Registered across all roles"
                      badge="Workforce"
                      badgeType="info"
                    />
                    <StatCard
                      title="Total Employees"
                      value={overviewData.workforce?.totalEmployees ?? 0}
                      description="Active organization staff"
                      badge="Staff"
                      badgeType="success"
                    />
                    <StatCard
                      title="Total Candidates"
                      value={overviewData.workforce?.totalCandidates ?? 0}
                      description="Active talent applicants"
                      badge="Talent Pool"
                      badgeType="neutral"
                    />
                    <StatCard
                      title="Leadership & HR"
                      value={
                        (overviewData.workforce?.totalHr ?? 0) +
                        (overviewData.workforce?.totalManagers ?? 0) +
                        (overviewData.workforce?.totalAdmins ?? 0)
                      }
                      description="HR, Managers & Admins"
                      badge="Governance"
                      badgeType="warning"
                    />
                  </div>
                </div>

                {/* Recruitment Pipeline Snapshot */}
                {(role === 'HR' || role === 'ADMIN' || !role) && (
                  <div>
                    <h2 className="text-sm font-bold uppercase tracking-wider text-gray-600 mb-3">
                      Jobs & Recruitment Pipeline Overview
                    </h2>
                    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
                      <StatCard
                        title="Total Job Postings"
                        value={overviewData.jobs?.totalJobs ?? 0}
                        description={`${overviewData.jobs?.openJobs ?? 0} active openings`}
                        badge={`${overviewData.jobs?.openJobs ?? 0} Open`}
                        badgeType="success"
                      />
                      <StatCard
                        title="Total Applications"
                        value={overviewData.applications?.totalApplications ?? 0}
                        description="Candidate submissions"
                        badge="Pipeline"
                        badgeType="info"
                      />
                      <StatCard
                        title="Accepted Hires"
                        value={overviewData.applications?.acceptedCount ?? 0}
                        description={`${overviewData.applications?.shortlistedCount ?? 0} currently shortlisted`}
                        badge="Converted"
                        badgeType="success"
                      />
                      <StatCard
                        title="Avg Applications / Job"
                        value={Number(overviewData.applications?.averageApplicationsPerJob ?? 0).toFixed(1)}
                        description="Candidate response density"
                        badge="Ratio"
                        badgeType="neutral"
                      />
                    </div>
                  </div>
                )}

                {/* Projects & Execution Snapshot */}
                {(role === 'MANAGER' || role === 'ADMIN' || !role) && (
                  <div>
                    <h2 className="text-sm font-bold uppercase tracking-wider text-gray-600 mb-3">
                      Projects & Operational Execution Overview
                    </h2>
                    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
                      <StatCard
                        title="Total Projects"
                        value={overviewData.projects?.totalProjects ?? 0}
                        description={`${overviewData.projects?.activeProjects ?? 0} currently active`}
                        badge={`${overviewData.projects?.activeProjects ?? 0} Active`}
                        badgeType="info"
                      />
                      <StatCard
                        title="Total Tasks"
                        value={overviewData.tasks?.totalTasks ?? 0}
                        description={`${overviewData.tasks?.inProgressTasks ?? 0} in progress`}
                        badge={`${overviewData.tasks?.completedTasks ?? 0} Done`}
                        badgeType="success"
                      />
                      <StatCard
                        title="Task Completion Rate"
                        value={formatPercentage(overviewData.tasks?.completionRatePercentage)}
                        description="Delivery progress rate"
                        badge={
                          (overviewData.tasks?.completionRatePercentage ?? 0) >= 70
                            ? 'Healthy'
                            : 'In Progress'
                        }
                        badgeType={
                          (overviewData.tasks?.completionRatePercentage ?? 0) >= 70
                            ? 'success'
                            : 'warning'
                        }
                      />
                      <StatCard
                        title="Overdue Tasks"
                        value={overviewData.tasks?.overdueTasks ?? 0}
                        description="Past scheduled delivery date"
                        badge={overviewData.tasks?.overdueTasks > 0 ? 'Action Needed' : 'On Track'}
                        badgeType={overviewData.tasks?.overdueTasks > 0 ? 'danger' : 'success'}
                      />
                    </div>
                  </div>
                )}

                {/* Workload & Utilization Snapshot */}
                {(role === 'MANAGER' || role === 'ADMIN' || !role) && (
                  <div>
                    <h2 className="text-sm font-bold uppercase tracking-wider text-gray-600 mb-3">
                      Workload & Capacity Health Overview
                    </h2>
                    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
                      <StatCard
                        title="Employees Evaluated"
                        value={overviewData.workload?.totalEmployeesEvaluated ?? 0}
                        description={`${overviewData.workload?.availableCount ?? 0} with open bandwidth`}
                        badge={`${overviewData.workload?.availableCount ?? 0} Available`}
                        badgeType="success"
                      />
                      <StatCard
                        title="Avg Utilization"
                        value={formatPercentage(overviewData.workload?.averageUtilizationPercentage)}
                        description="Workforce load factor"
                        badge={
                          (overviewData.workload?.averageUtilizationPercentage ?? 0) > 100
                            ? 'Overloaded'
                            : 'Optimal'
                        }
                        badgeType={
                          (overviewData.workload?.averageUtilizationPercentage ?? 0) > 100
                            ? 'danger'
                            : 'info'
                        }
                      />
                      <StatCard
                        title="Over Capacity Staff"
                        value={overviewData.workload?.overCapacityCount ?? 0}
                        description="Exceeding weekly work limits"
                        badge={overviewData.workload?.overCapacityCount > 0 ? 'Overallocated' : 'None'}
                        badgeType={overviewData.workload?.overCapacityCount > 0 ? 'danger' : 'success'}
                      />
                      <StatCard
                        title="Available Capacity"
                        value={`${Math.round(overviewData.workload?.totalAvailableCapacityHours ?? 0)}h`}
                        description={`Avg ${Number(overviewData.workload?.averageAvailableCapacityHours ?? 0).toFixed(1)}h / staff`}
                        badge="Buffer"
                        badgeType="neutral"
                      />
                    </div>
                  </div>
                )}
              </div>
            )}

            {/* TAB 2: WORKFORCE HEADCOUNT */}
            {activeTab === 'workforce' && workforceData && (
              <div className="space-y-6">
                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
                  <StatCard
                    title="Total Registered Users"
                    value={workforceData.totalUsers}
                    description="Aggregate accounts in platform"
                    badge="Total"
                    badgeType="info"
                  />
                  <StatCard
                    title="Employees"
                    value={workforceData.totalEmployees}
                    description="Internal operational staff"
                    badge="Staff"
                    badgeType="success"
                  />
                  <StatCard
                    title="Candidates"
                    value={workforceData.totalCandidates}
                    description="External job candidates"
                    badge="Talent"
                    badgeType="neutral"
                  />
                  <StatCard
                    title="Human Resources (HR)"
                    value={workforceData.totalHr}
                    description="Recruitment & staffing managers"
                    badge="HR"
                    badgeType="warning"
                  />
                  <StatCard
                    title="Project Managers"
                    value={workforceData.totalManagers}
                    description="Project & task leadership"
                    badge="Manager"
                    badgeType="warning"
                  />
                  <StatCard
                    title="System Administrators"
                    value={workforceData.totalAdmins}
                    description="Platform administrators"
                    badge="Admin"
                    badgeType="info"
                  />
                </div>

                {/* Role Breakdown Distribution */}
                <div className="bg-white rounded-xl border border-gray-200 p-6 shadow-sm">
                  <h2 className="text-sm font-bold uppercase tracking-wider text-gray-700 mb-4">
                    Role Breakdown & Distribution
                  </h2>
                  <div className="space-y-4">
                    {Object.entries(workforceData.countByRole || {}).map(([role, count]) => {
                      const total = workforceData.totalUsers || 1;
                      const pct = Math.round((count / total) * 100);
                      return (
                        <div key={role}>
                          <div className="flex justify-between text-xs font-semibold text-gray-700 mb-1">
                            <span>{role}</span>
                            <span>
                              {count} ({pct}%)
                            </span>
                          </div>
                          <div className="w-full bg-gray-100 rounded-full h-2.5 overflow-hidden">
                            <div
                              className="bg-brand-600 h-2.5 rounded-full transition-all duration-300"
                              style={{ width: `${pct}%` }}
                            />
                          </div>
                        </div>
                      );
                    })}
                  </div>
                </div>
              </div>
            )}

            {/* TAB 3: JOBS & APPLICATIONS */}
            {activeTab === 'jobs' && (
              <div className="space-y-8">
                {/* Jobs Section */}
                {jobData && (
                  <div>
                    <h2 className="text-sm font-bold uppercase tracking-wider text-gray-700 mb-3">
                      Job Postings Metrics
                    </h2>
                    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
                      <StatCard
                        title="Total Postings"
                        value={jobData.totalJobs}
                        description="All created postings"
                        badge="Catalog"
                        badgeType="info"
                      />
                      <StatCard
                        title="Open Jobs"
                        value={jobData.openJobs}
                        description="Actively accepting applicants"
                        badge="Live"
                        badgeType="success"
                      />
                      <StatCard
                        title="Draft Jobs"
                        value={jobData.draftJobs}
                        description="Unpublished drafts"
                        badge="Draft"
                        badgeType="warning"
                      />
                      <StatCard
                        title="Closed Jobs"
                        value={jobData.closedJobs}
                        description="Archived or fulfilled"
                        badge="Closed"
                        badgeType="neutral"
                      />
                    </div>
                  </div>
                )}

                {/* Applications Section with Job Filter */}
                <div>
                  <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 mb-3">
                    <h2 className="text-sm font-bold uppercase tracking-wider text-gray-700">
                      Application Pipeline Metrics
                    </h2>

                    {/* Filter Dropdown */}
                    <div className="flex items-center space-x-2">
                      <label htmlFor="job-filter" className="text-xs text-gray-500 whitespace-nowrap">
                        Scope by Job:
                      </label>
                      <select
                        id="job-filter"
                        value={selectedJobId}
                        onChange={(e) => setSelectedJobId(e.target.value)}
                        className="text-xs border border-gray-300 rounded-lg px-2.5 py-1.5 bg-white text-gray-800 focus:outline-none focus:ring-2 focus:ring-brand-500 max-w-[220px] truncate"
                      >
                        <option value="">All Jobs (Global)</option>
                        {jobsList.map((job) => (
                          <option key={job.id} value={job.id}>
                            #{job.id} - {job.title}
                          </option>
                        ))}
                      </select>
                    </div>
                  </div>

                  {applicationData && (
                    <div className="space-y-6">
                      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
                        <StatCard
                          title="Total Applications"
                          value={applicationData.totalApplications}
                          description="Candidate submissions"
                          badge="Total"
                          badgeType="info"
                        />
                        <StatCard
                          title="Under Review"
                          value={applicationData.underReviewCount}
                          description="Currently evaluating"
                          badge="In Review"
                          badgeType="warning"
                        />
                        <StatCard
                          title="Shortlisted"
                          value={applicationData.shortlistedCount}
                          description="Qualified for next round"
                          badge="Shortlisted"
                          badgeType="info"
                        />
                        <StatCard
                          title="Accepted / Hired"
                          value={applicationData.acceptedCount}
                          description="Offers extended & accepted"
                          badge="Accepted"
                          badgeType="success"
                        />
                        <StatCard
                          title="Initial Submissions"
                          value={applicationData.appliedCount}
                          description="Awaiting initial screening"
                          badge="Applied"
                          badgeType="neutral"
                        />
                        <StatCard
                          title="Rejected"
                          value={applicationData.rejectedCount}
                          description="Did not meet requirements"
                          badge="Rejected"
                          badgeType="neutral"
                        />
                        <StatCard
                          title="Withdrawn"
                          value={applicationData.withdrawnCount}
                          description="Withdrawn by candidate"
                          badge="Withdrawn"
                          badgeType="neutral"
                        />
                        <StatCard
                          title="Avg Apps / Job"
                          value={Number(applicationData.averageApplicationsPerJob || 0).toFixed(1)}
                          description="Candidate volume ratio"
                          badge="Ratio"
                          badgeType="neutral"
                        />
                      </div>

                      {/* Application Stage Breakdown */}
                      <div className="bg-white rounded-xl border border-gray-200 p-6 shadow-sm">
                        <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-4">
                          Recruitment Funnel Breakdown
                        </h3>
                        <div className="space-y-3">
                          {Object.entries(applicationData.countByStatus || {}).map(([st, cnt]) => {
                            const total = applicationData.totalApplications || 1;
                            const pct = Math.round((cnt / total) * 100);
                            return (
                              <div key={st}>
                                <div className="flex justify-between text-xs font-semibold text-gray-700 mb-1">
                                  <span>{st.replace(/_/g, ' ')}</span>
                                  <span>
                                    {cnt} ({pct}%)
                                  </span>
                                </div>
                                <div className="w-full bg-gray-100 rounded-full h-2 overflow-hidden">
                                  <div
                                    className="bg-emerald-500 h-2 rounded-full transition-all duration-300"
                                    style={{ width: `${pct}%` }}
                                  />
                                </div>
                              </div>
                            );
                          })}
                        </div>
                      </div>
                    </div>
                  )}
                </div>
              </div>
            )}

            {/* TAB 4: PROJECTS & TASKS */}
            {activeTab === 'projects' && (
              <div className="space-y-8">
                {/* Projects Section */}
                {projectData && (
                  <div>
                    <h2 className="text-sm font-bold uppercase tracking-wider text-gray-700 mb-3">
                      Project Portfolio Metrics
                    </h2>
                    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
                      <StatCard
                        title="Total Projects"
                        value={projectData.totalProjects}
                        description="Organization initiatives"
                        badge="Portfolio"
                        badgeType="info"
                      />
                      <StatCard
                        title="Active Projects"
                        value={projectData.activeProjects}
                        description="Under active execution"
                        badge="Active"
                        badgeType="success"
                      />
                      <StatCard
                        title="Planning Projects"
                        value={projectData.planningProjects}
                        description="In scoping phase"
                        badge="Planning"
                        badgeType="warning"
                      />
                      <StatCard
                        title="Completed Projects"
                        value={projectData.completedProjects}
                        description="Successfully delivered"
                        badge="Delivered"
                        badgeType="neutral"
                      />
                      <StatCard
                        title="On Hold"
                        value={projectData.onHoldProjects}
                        description="Temporarily paused"
                        badge="Paused"
                        badgeType="neutral"
                      />
                      <StatCard
                        title="Cancelled"
                        value={projectData.cancelledProjects}
                        description="Terminated initiatives"
                        badge="Cancelled"
                        badgeType="neutral"
                      />
                      <StatCard
                        title="Total Memberships"
                        value={projectData.totalProjectMemberships}
                        description="Staff assignments across projects"
                        badge="Memberships"
                        badgeType="info"
                      />
                      <StatCard
                        title="Avg Members / Project"
                        value={Number(projectData.averageMembersPerProject || 0).toFixed(1)}
                        description="Team size density"
                        badge="Density"
                        badgeType="neutral"
                      />
                    </div>
                  </div>
                )}

                {/* Tasks Section with Project Filter */}
                <div>
                  <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 mb-3">
                    <h2 className="text-sm font-bold uppercase tracking-wider text-gray-700">
                      Task Execution & Progress Metrics
                    </h2>

                    {/* Filter Dropdown */}
                    <div className="flex items-center space-x-2">
                      <label htmlFor="project-filter" className="text-xs text-gray-500 whitespace-nowrap">
                        Scope by Project:
                      </label>
                      <select
                        id="project-filter"
                        value={selectedProjectId}
                        onChange={(e) => setSelectedProjectId(e.target.value)}
                        className="text-xs border border-gray-300 rounded-lg px-2.5 py-1.5 bg-white text-gray-800 focus:outline-none focus:ring-2 focus:ring-brand-500 max-w-[220px] truncate"
                      >
                        <option value="">All Projects (Global)</option>
                        {projectsList.map((proj) => (
                          <option key={proj.id} value={proj.id}>
                            #{proj.id} - {proj.name}
                          </option>
                        ))}
                      </select>
                    </div>
                  </div>

                  {taskData && (
                    <div className="space-y-6">
                      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
                        <StatCard
                          title="Total Tasks"
                          value={taskData.totalTasks}
                          description="Work items"
                          badge="Tasks"
                          badgeType="info"
                        />
                        <StatCard
                          title="Completion Rate"
                          value={formatPercentage(taskData.completionRatePercentage)}
                          description="Overall delivery progress"
                          badge="Rate"
                          badgeType={
                            taskData.completionRatePercentage >= 70 ? 'success' : 'warning'
                          }
                        />
                        <StatCard
                          title="In Progress"
                          value={taskData.inProgressTasks}
                          description="Under active execution"
                          badge="Working"
                          badgeType="info"
                        />
                        <StatCard
                          title="Overdue Tasks"
                          value={taskData.overdueTasks}
                          description="Past target end date"
                          badge={taskData.overdueTasks > 0 ? 'Urgent' : 'Clear'}
                          badgeType={taskData.overdueTasks > 0 ? 'danger' : 'success'}
                        />
                        <StatCard
                          title="To Do"
                          value={taskData.todoTasks}
                          description="Pending assignment or start"
                          badge="Backlog"
                          badgeType="neutral"
                        />
                        <StatCard
                          title="Completed"
                          value={taskData.completedTasks}
                          description="Verified finished items"
                          badge="Finished"
                          badgeType="success"
                        />
                        <StatCard
                          title="Cancelled"
                          value={taskData.cancelledTasks}
                          description="Deprioritized or cancelled"
                          badge="Cancelled"
                          badgeType="neutral"
                        />
                      </div>

                      {/* Task Status Breakdown */}
                      <div className="bg-white rounded-xl border border-gray-200 p-6 shadow-sm">
                        <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-4">
                          Task Status Distribution
                        </h3>
                        <div className="space-y-3">
                          {Object.entries(taskData.countByStatus || {}).map(([st, cnt]) => {
                            const total = taskData.totalTasks || 1;
                            const pct = Math.round((cnt / total) * 100);
                            return (
                              <div key={st}>
                                <div className="flex justify-between text-xs font-semibold text-gray-700 mb-1">
                                  <span>{st.replace(/_/g, ' ')}</span>
                                  <span>
                                    {cnt} ({pct}%)
                                  </span>
                                </div>
                                <div className="w-full bg-gray-100 rounded-full h-2 overflow-hidden">
                                  <div
                                    className="bg-brand-500 h-2 rounded-full transition-all duration-300"
                                    style={{ width: `${pct}%` }}
                                  />
                                </div>
                              </div>
                            );
                          })}
                        </div>
                      </div>
                    </div>
                  )}
                </div>
              </div>
            )}

            {/* TAB 5: WORKLOAD & CAPACITY */}
            {activeTab === 'workload' && (
              <div className="space-y-6">
                <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
                  <h2 className="text-sm font-bold uppercase tracking-wider text-gray-700">
                    Workload & Capacity Health
                  </h2>

                  {/* Filter Dropdown */}
                  <div className="flex items-center space-x-2">
                    <label htmlFor="workload-filter" className="text-xs text-gray-500 whitespace-nowrap">
                      Scope by Project:
                    </label>
                    <select
                      id="workload-filter"
                      value={selectedWorkloadProjectId}
                      onChange={(e) => setSelectedWorkloadProjectId(e.target.value)}
                      className="text-xs border border-gray-300 rounded-lg px-2.5 py-1.5 bg-white text-gray-800 focus:outline-none focus:ring-2 focus:ring-brand-500 max-w-[220px] truncate"
                    >
                      <option value="">All Projects (Global)</option>
                      {projectsList.map((proj) => (
                        <option key={proj.id} value={proj.id}>
                          #{proj.id} - {proj.name}
                        </option>
                      ))}
                    </select>
                  </div>
                </div>

                {workloadData && (
                  <div className="space-y-6">
                    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
                      <StatCard
                        title="Employees Evaluated"
                        value={workloadData.totalEmployeesEvaluated}
                        description="Staff members included"
                        badge="Staff"
                        badgeType="info"
                      />
                      <StatCard
                        title="Average Utilization"
                        value={formatPercentage(workloadData.averageUtilizationPercentage)}
                        description="Workforce load ratio"
                        badge={
                          workloadData.averageUtilizationPercentage > 100
                            ? 'Overloaded'
                            : 'Healthy'
                        }
                        badgeType={
                          workloadData.averageUtilizationPercentage > 100 ? 'danger' : 'success'
                        }
                      />
                      <StatCard
                        title="Available Staff"
                        value={workloadData.availableCount}
                        description="Healthy capacity buffer"
                        badge="Available"
                        badgeType="success"
                      />
                      <StatCard
                        title="Over Capacity Staff"
                        value={workloadData.overCapacityCount}
                        description="Exceeding weekly threshold"
                        badge={workloadData.overCapacityCount > 0 ? 'Risk' : 'Clear'}
                        badgeType={workloadData.overCapacityCount > 0 ? 'danger' : 'success'}
                      />
                      <StatCard
                        title="Near Capacity"
                        value={workloadData.nearCapacityCount}
                        description="80% - 99% bandwidth"
                        badge="Near Limit"
                        badgeType="warning"
                      />
                      <StatCard
                        title="At Capacity"
                        value={workloadData.atCapacityCount}
                        description="Exactly 100% bandwidth"
                        badge="Full"
                        badgeType="neutral"
                      />
                      <StatCard
                        title="Total Workload"
                        value={`${Math.round(workloadData.totalWorkloadHours)}h`}
                        description="Assigned task hours"
                        badge="Allocated"
                        badgeType="info"
                      />
                      <StatCard
                        title="Available Capacity"
                        value={`${Math.round(workloadData.totalAvailableCapacityHours)}h`}
                        description={`Avg ${Number(workloadData.averageAvailableCapacityHours || 0).toFixed(1)}h / staff`}
                        badge="Buffer"
                        badgeType="neutral"
                      />
                    </div>

                    {/* Capacity Status Breakdown */}
                    <div className="bg-white rounded-xl border border-gray-200 p-6 shadow-sm">
                      <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-4">
                        Capacity Distribution
                      </h3>
                      <div className="space-y-3">
                        {Object.entries(workloadData.countByCapacityStatus || {}).map(([st, cnt]) => {
                          const total = workloadData.totalEmployeesEvaluated || 1;
                          const pct = Math.round((cnt / total) * 100);
                          const isOver = st === 'OVER_CAPACITY';
                          return (
                            <div key={st}>
                              <div className="flex justify-between text-xs font-semibold text-gray-700 mb-1">
                                <span>{st.replace(/_/g, ' ')}</span>
                                <span>
                                  {cnt} ({pct}%)
                                </span>
                              </div>
                              <div className="w-full bg-gray-100 rounded-full h-2.5 overflow-hidden">
                                <div
                                  className={`h-2.5 rounded-full transition-all duration-300 ${
                                    isOver ? 'bg-rose-500' : 'bg-brand-500'
                                  }`}
                                  style={{ width: `${pct}%` }}
                                />
                              </div>
                            </div>
                          );
                        })}
                      </div>
                    </div>
                  </div>
                )}
              </div>
            )}
          </>
        )}
      </div>
    </PageContainer>
  );
}
