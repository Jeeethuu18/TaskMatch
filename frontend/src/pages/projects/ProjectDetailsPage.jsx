import React, { useState, useEffect, useCallback, useMemo } from 'react';
import { useParams, Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import EmptyState from '../../components/ui/EmptyState';
import StatCard from '../../components/ui/StatCard';
import Button from '../../components/Button';
import ProjectStatusBadge from '../../components/projects/ProjectStatusBadge';
import ProjectMembershipRoleBadge from '../../components/projects/ProjectMembershipRoleBadge';
import EmployeeSelector from '../../components/projects/EmployeeSelector';
import TaskCard from '../../components/tasks/TaskCard';
import TaskExecutionModal from '../../components/tasks/TaskExecutionModal';
import projectService, {
  PROJECT_STATUSES,
  PROJECT_MEMBERSHIP_ROLES,
  getProjectStatusLabel,
  getProjectMembershipRoleLabel,
} from '../../services/projectService';
import taskService, { TASK_STATUSES, getTaskStatusLabel } from '../../services/taskService';
import { formatDate, formatDateTime } from '../../utils/formatters';

/**
 * ProjectDetailsPage Component (Stage 11.6)
 * Comprehensive project workspace with Overview, Tasks, and Team Members tabs.
 */
export default function ProjectDetailsPage() {
  const { projectId } = useParams();
  const navigate = useNavigate();
  const { user } = useAuth();

  const canManage = user?.role === 'HR' || user?.role === 'MANAGER' || user?.role === 'ADMIN';

  const [activeTab, setActiveTab] = useState('overview'); // 'overview' | 'tasks' | 'members'
  const [project, setProject] = useState(null);
  const [members, setMembers] = useState([]);
  const [tasks, setTasks] = useState([]);
  const [taskStatusFilter, setTaskStatusFilter] = useState('ALL');

  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);

  // Status Lifecycle Update State
  const [isUpdatingStatus, setIsUpdatingStatus] = useState(false);
  const [statusFeedback, setStatusFeedback] = useState(null);

  // Member Management State
  const [isAddingMember, setIsAddingMember] = useState(false);
  const [showAddMemberModal, setShowAddMemberModal] = useState(false);
  const [newMemberData, setNewMemberData] = useState({
    employeeId: '',
    membershipRole: PROJECT_MEMBERSHIP_ROLES.MEMBER,
  });
  const [memberActionError, setMemberActionError] = useState(null);

  // Available employees for Add Member modal
  const [availableEmployees, setAvailableEmployees] = useState([]);
  const [isLoadingEmployees, setIsLoadingEmployees] = useState(false);
  const [loadEmployeesError, setLoadEmployeesError] = useState(null);

  // Set of enrolled employee IDs
  const enrolledEmployeeIds = useMemo(() => {
    return new Set((members || []).map((m) => Number(m.employeeId)));
  }, [members]);

  const loadAvailableEmployees = useCallback(async () => {
    setIsLoadingEmployees(true);
    setLoadEmployeesError(null);
    try {
      const data = await projectService.getAvailableEmployees();
      setAvailableEmployees(Array.isArray(data) ? data : []);
    } catch (err) {
      setLoadEmployeesError(
        err?.data?.error ||
        err?.message ||
        'Failed to load available employees. Please try again.'
      );
    } finally {
      setIsLoadingEmployees(false);
    }
  }, []);

  useEffect(() => {
    if (showAddMemberModal) {
      loadAvailableEmployees();
    }
  }, [showAddMemberModal, loadAvailableEmployees]);

  const handleOpenAddMemberModal = () => {
    setNewMemberData({
      employeeId: '',
      membershipRole: PROJECT_MEMBERSHIP_ROLES.MEMBER,
    });
    setMemberActionError(null);
    setShowAddMemberModal(true);
  };

  // Task Execution Modal State
  const [executingTask, setExecutingTask] = useState(null);
  const [isSavingExecution, setIsSavingExecution] = useState(false);

  const loadProjectData = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const [projData, membersData, tasksData] = await Promise.all([
        projectService.getProjectById(projectId),
        projectService.getProjectMembers(projectId).catch(() => []),
        taskService.getProjectTasks(projectId).catch(() => []),
      ]);

      setProject(projData);
      setMembers(membersData || []);
      setTasks(tasksData || []);
    } catch (err) {
      const msg =
        err?.status === 404
          ? `Project #${projectId} was not found.`
          : err?.data?.error || err?.message || 'Failed to load project details.';
      setError(msg);
    } finally {
      setIsLoading(false);
    }
  }, [projectId]);

  useEffect(() => {
    loadProjectData();
  }, [loadProjectData]);

  // Project Lifecycle Status Update
  const handleStatusChange = async (newStatus) => {
    if (newStatus === project.status) return;
    setIsUpdatingStatus(true);
    setStatusFeedback(null);
    try {
      const updated = await projectService.updateProjectStatus(projectId, newStatus);
      setProject(updated);
      setStatusFeedback(`Project status updated to ${getProjectStatusLabel(newStatus)}.`);
    } catch (err) {
      const msg = err?.data?.error || err?.message || 'Failed to update project status.';
      setStatusFeedback(`Error: ${msg}`);
    } finally {
      setIsUpdatingStatus(false);
    }
  };

  // Project Deletion
  const handleDeleteProject = async () => {
    if (
      !window.confirm(
        `Are you sure you want to delete project "${project.name}"? This action cannot be undone.`
      )
    ) {
      return;
    }
    try {
      await projectService.deleteProject(projectId);
      navigate('/projects');
    } catch (err) {
      alert(err?.data?.error || err?.message || 'Failed to delete project.');
    }
  };

  // Add Member
  const handleAddMember = async (e) => {
    e.preventDefault();
    const empIdNum = Number(newMemberData.employeeId);
    if (!newMemberData.employeeId || isNaN(empIdNum) || empIdNum <= 0) {
      setMemberActionError('Please select an employee.');
      return;
    }

    setIsAddingMember(true);
    setMemberActionError(null);
    try {
      await projectService.addProjectMember(projectId, {
        employeeId: empIdNum,
        membershipRole: newMemberData.membershipRole,
      });
      setShowAddMemberModal(false);
      setNewMemberData({
        employeeId: '',
        membershipRole: PROJECT_MEMBERSHIP_ROLES.MEMBER,
      });
      // Refresh members
      const updatedMembers = await projectService.getProjectMembers(projectId);
      setMembers(Array.isArray(updatedMembers) ? updatedMembers : []);
      setStatusFeedback('Project member enrolled successfully.');
    } catch (err) {
      const msg = err?.data?.error || err?.message || 'Failed to add project member.';
      setMemberActionError(msg);
    } finally {
      setIsAddingMember(false);
    }
  };

  // Change Member Role
  const handleUpdateMemberRole = async (membershipId, newRole) => {
    try {
      await projectService.updateProjectMember(projectId, membershipId, {
        membershipRole: newRole,
      });
      const updatedMembers = await projectService.getProjectMembers(projectId);
      setMembers(updatedMembers);
    } catch (err) {
      alert(err?.data?.error || err?.message || 'Failed to update member role.');
    }
  };

  // Remove Member
  const handleRemoveMember = async (membershipId, memberEmail, employeeId) => {
    if (
      !window.confirm(
        `Remove member ${memberEmail || `#${employeeId}`} from this project?`
      )
    ) {
      return;
    }
    try {
      await projectService.removeProjectMember(projectId, membershipId);
      const updatedMembers = await projectService.getProjectMembers(projectId);
      setMembers(updatedMembers);
    } catch (err) {
      alert(err?.data?.error || err?.message || 'Failed to remove member.');
    }
  };

  // Task Execution Save
  const handleSaveExecution = async (payload) => {
    if (!executingTask) return;
    setIsSavingExecution(true);
    try {
      await taskService.updateTaskExecution(executingTask.id, payload);
      setExecutingTask(null);
      // Refresh tasks
      const updatedTasks = await taskService.getProjectTasks(projectId);
      setTasks(updatedTasks);
    } catch (err) {
      alert(err?.data?.error || err?.message || 'Failed to update task progress.');
    } finally {
      setIsSavingExecution(false);
    }
  };

  if (isLoading) {
    return (
      <PageContainer>
        <LoadingState message="Loading project workspace..." />
      </PageContainer>
    );
  }

  if (error || !project) {
    return (
      <PageContainer>
        <ErrorState
          title="Project Unavailable"
          message={error || 'The requested project could not be loaded.'}
          onRetry={loadProjectData}
        />
        <div className="mt-4 text-center">
          <Link to="/projects">
            <Button variant="outline" size="sm">
              ← Return to Projects
            </Button>
          </Link>
        </div>
      </PageContainer>
    );
  }

  // Calculated Metrics
  const totalTasksCount = tasks.length;
  const completedTasksCount = tasks.filter((t) => t.status === 'COMPLETED').length;
  const inProgressTasksCount = tasks.filter((t) => t.status === 'IN_PROGRESS').length;
  const totalHours = tasks.reduce((acc, t) => acc + (t.estimatedHours || 0), 0);
  const averageProgress =
    totalTasksCount > 0
      ? Math.round(
          tasks.reduce((acc, t) => acc + (t.progressPercentage || 0), 0) / totalTasksCount
        )
      : 0;

  const filteredTasks =
    taskStatusFilter === 'ALL'
      ? tasks
      : tasks.filter((t) => t.status === taskStatusFilter);

  return (
    <PageContainer>
      {/* Breadcrumb */}
      <div className="mb-4">
        <Link
          to="/projects"
          className="text-xs font-semibold text-brand-600 hover:text-brand-800 transition inline-flex items-center space-x-1"
        >
          <span>← Back to Projects</span>
        </Link>
      </div>

      {/* Status Feedback Notice */}
      {statusFeedback && (
        <div className="mb-6 p-4 rounded-xl bg-blue-50 border border-blue-200 text-blue-900 text-xs flex items-center justify-between">
          <span>{statusFeedback}</span>
          <button
            type="button"
            onClick={() => setStatusFeedback(null)}
            className="text-blue-600 hover:text-blue-900 font-bold ml-2"
          >
            ✕
          </button>
        </div>
      )}

      {/* Project Header Card */}
      <div className="bg-white rounded-2xl border border-gray-200 p-6 sm:p-8 mb-6 shadow-xs">
        <div className="flex flex-col md:flex-row md:items-start justify-between gap-4 pb-6 border-b border-gray-100">
          <div>
            <div className="flex items-center gap-2 mb-1">
              <span className="text-2xs font-mono text-gray-600">Project #{project.id}</span>
              <ProjectStatusBadge status={project.status} />
            </div>
            <h1 className="text-2xl font-bold text-gray-900">{project.name}</h1>
            <div className="flex flex-wrap items-center gap-3 mt-3 text-xs text-gray-600">
              {project.managerEmail ? (
                <span className="inline-flex items-center px-2.5 py-0.5 rounded-md bg-gray-100 text-gray-700 font-medium">
                  👤 Manager: {project.managerEmail}
                </span>
              ) : (
                <span className="inline-flex items-center px-2.5 py-0.5 rounded-md bg-gray-100 text-gray-700 font-medium">
                  👤 Manager ID: #{project.managerId}
                </span>
              )}
              {project.startDate && (
                <span className="inline-flex items-center px-2.5 py-0.5 rounded-md bg-gray-50 border border-gray-200">
                  🗓️ Start: {formatDate(project.startDate)}
                </span>
              )}
              {project.targetEndDate && (
                <span className="inline-flex items-center px-2.5 py-0.5 rounded-md bg-gray-50 border border-gray-200">
                  🎯 Target End: {formatDate(project.targetEndDate)}
                </span>
              )}
            </div>
          </div>

          {/* Manager Action Bar */}
          {canManage && (
            <div className="flex flex-wrap items-center gap-2">
              {/* Lifecycle Dropdown */}
              <div className="relative">
                <select
                  aria-label="Project status"
                  value={project.status}
                  onChange={(e) => handleStatusChange(e.target.value)}
                  disabled={isUpdatingStatus}
                  className="px-3 py-2 text-xs font-semibold rounded-xl border border-gray-300 bg-white hover:bg-gray-50 focus:outline-none focus:ring-2 focus:ring-brand-500 transition cursor-pointer"
                >
                  {Object.values(PROJECT_STATUSES).map((st) => (
                    <option key={st} value={st}>
                      Status: {getProjectStatusLabel(st)}
                    </option>
                  ))}
                </select>
              </div>

              <Link to={`/projects/${project.id}/edit`}>
                <Button variant="outline" size="sm">
                  ✏️ Edit
                </Button>
              </Link>

              <Button
                variant="outline"
                size="sm"
                onClick={handleDeleteProject}
                className="text-rose-600 border-rose-200 hover:bg-rose-50"
              >
                Delete
              </Button>
            </div>
          )}
        </div>

        {/* Tab Navigation */}
        <div className="flex border-b border-gray-200 -mb-6 mt-4">
          <button
            type="button"
            onClick={() => setActiveTab('overview')}
            className={`py-3 px-5 text-xs font-semibold border-b-2 transition ${
              activeTab === 'overview'
                ? 'border-brand-600 text-brand-700 font-bold'
                : 'border-transparent text-gray-500 hover:text-gray-800'
            }`}
          >
            Overview
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('tasks')}
            className={`py-3 px-5 text-xs font-semibold border-b-2 transition ${
              activeTab === 'tasks'
                ? 'border-brand-600 text-brand-700 font-bold'
                : 'border-transparent text-gray-500 hover:text-gray-800'
            }`}
          >
            Tasks ({tasks.length})
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('members')}
            className={`py-3 px-5 text-xs font-semibold border-b-2 transition ${
              activeTab === 'members'
                ? 'border-brand-600 text-brand-700 font-bold'
                : 'border-transparent text-gray-500 hover:text-gray-800'
            }`}
          >
            Team Members ({members.length})
          </button>
        </div>
      </div>

      {/* Tab 1: Overview */}
      {activeTab === 'overview' && (
        <div className="space-y-6">
          {/* Metrics Grid */}
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
            <StatCard
              title="Total Tasks"
              value={totalTasksCount}
              description={`${totalHours} total estimated hours`}
              badge={`${completedTasksCount} Completed`}
              badgeType={completedTasksCount > 0 ? 'success' : 'neutral'}
            />
            <StatCard
              title="Execution Progress"
              value={`${averageProgress}%`}
              description="Mean completion across tasks"
              badge={project.status}
              badgeType="info"
            />
            <StatCard
              title="Active Work"
              value={inProgressTasksCount}
              description="Tasks currently in progress"
              badge={`${tasks.filter((t) => t.status === 'TODO').length} Todo`}
              badgeType="neutral"
            />
            <StatCard
              title="Team Size"
              value={members.length}
              description="Allocated project members"
              badge={members.length > 0 ? 'Staffed' : 'Unstaffed'}
              badgeType={members.length > 0 ? 'success' : 'warning'}
            />
          </div>

          {/* Description & Overview Details */}
          <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-xs space-y-4">
            <h2 className="text-sm font-bold text-gray-900 uppercase tracking-wider">
              Project Scope & Objectives
            </h2>
            <p className="text-sm text-gray-700 leading-relaxed whitespace-pre-line">
              {project.description || 'No detailed scope description provided for this project.'}
            </p>
          </div>
        </div>
      )}

      {/* Tab 2: Tasks */}
      {activeTab === 'tasks' && (
        <div className="space-y-6">
          {/* Action Bar & Filter */}
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 bg-white rounded-xl border border-gray-200 p-4 shadow-2xs">
            <div className="flex flex-wrap items-center gap-1.5">
              <span className="text-xs font-semibold text-gray-500 mr-1">Filter:</span>
              {['ALL', ...Object.values(TASK_STATUSES)].map((st) => (
                <button
                  key={st}
                  type="button"
                  onClick={() => setTaskStatusFilter(st)}
                  className={`px-2.5 py-1 text-xs rounded-lg font-medium transition ${
                    taskStatusFilter === st
                      ? 'bg-brand-600 text-white font-semibold'
                      : 'bg-gray-50 text-gray-700 hover:bg-gray-100 border border-gray-200'
                  }`}
                >
                  {st === 'ALL' ? 'All Tasks' : getTaskStatusLabel(st)}
                </button>
              ))}
            </div>

            {canManage && (
              <Link to={`/projects/${project.id}/tasks/new`}>
                <Button variant="primary" size="sm">
                  + Add Project Task
                </Button>
              </Link>
            )}
          </div>

          {/* Task Grid */}
          {filteredTasks.length === 0 ? (
            <EmptyState
              title={taskStatusFilter !== 'ALL' ? 'No tasks match filter' : 'No Tasks Created Yet'}
              message={
                taskStatusFilter !== 'ALL'
                  ? 'No tasks in this project currently match the chosen status.'
                  : 'Start breaking down this project deliverables by adding tasks.'
              }
              action={
                canManage ? (
                  <Link to={`/projects/${project.id}/tasks/new`}>
                    <Button variant="primary" size="sm">
                      Create First Task
                    </Button>
                  </Link>
                ) : null
              }
            />
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
              {filteredTasks.map((task) => (
                <TaskCard
                  key={task.id}
                  task={task}
                  showProjectLink={false}
                  onOpenExecution={(t) => setExecutingTask(t)}
                />
              ))}
            </div>
          )}
        </div>
      )}

      {/* Tab 3: Team Members */}
      {activeTab === 'members' && (
        <div className="space-y-6">
          {/* Header Action */}
          <div className="flex items-center justify-between bg-white rounded-xl border border-gray-200 p-4 shadow-2xs">
            <div>
              <h3 className="text-sm font-bold text-gray-900">Project Staffing</h3>
              <p className="text-xs text-gray-500">Enrolled employees and team allocations</p>
            </div>
            {canManage && (
              <div className="flex items-center space-x-2">
                <Link to={`/team-formation?projectId=${project.id}`}>
                  <Button variant="outline" size="sm">
                    ⚡ Team Formation
                  </Button>
                </Link>
                <Button
                  variant="primary"
                  size="sm"
                  onClick={handleOpenAddMemberModal}
                >
                  + Add Member
                </Button>
              </div>
            )}
          </div>

          {/* Members Table */}
          {members.length === 0 ? (
            <EmptyState
              title="No Team Members Enrolled"
              message="No employees have been allocated to this project yet. Add team members to delegate work."
              action={
                canManage ? (
                  <Button variant="primary" size="sm" onClick={handleOpenAddMemberModal}>
                    Add First Member
                  </Button>
                ) : null
              }
            />
          ) : (
            <div className="bg-white rounded-2xl border border-gray-200 overflow-hidden shadow-xs">
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="bg-gray-50 text-gray-500 font-semibold border-b border-gray-200">
                    <tr>
                      <th className="px-6 py-3">Employee</th>
                      <th className="px-6 py-3">Membership Role</th>
                      <th className="px-6 py-3">Enrolled At</th>
                      {canManage && <th className="px-6 py-3 text-right">Actions</th>}
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-gray-100">
                    {members.map((m) => (
                      <tr key={m.id} className="hover:bg-gray-50/50 transition">
                        <td className="px-6 py-4">
                          <div className="font-semibold text-gray-900">
                            {m.employeeEmail || `Employee #${m.employeeId}`}
                          </div>
                          <div className="text-2xs text-gray-600 font-mono">
                            ID: #{m.employeeId}
                          </div>
                        </td>
                        <td className="px-6 py-4">
                          {canManage ? (
                            <select
                              aria-label={`Project role for ${m.employeeEmail || `Employee #${m.employeeId}`}`}
                              value={m.membershipRole}
                              onChange={(e) => handleUpdateMemberRole(m.id, e.target.value)}
                              className="px-2.5 py-1 text-xs rounded-lg border border-gray-200 bg-white font-medium focus:ring-2 focus:ring-brand-500"
                            >
                              {Object.values(PROJECT_MEMBERSHIP_ROLES).map((role) => (
                                <option key={role} value={role}>
                                  {getProjectMembershipRoleLabel(role)}
                                </option>
                              ))}
                            </select>
                          ) : (
                            <ProjectMembershipRoleBadge role={m.membershipRole} />
                          )}
                        </td>
                        <td className="px-6 py-4 text-gray-500">
                          {formatDate(m.joinedAt || m.createdAt)}
                        </td>
                        {canManage && (
                          <td className="px-6 py-4 text-right">
                            <button
                              type="button"
                              onClick={() => handleRemoveMember(m.id, m.employeeEmail, m.employeeId)}
                              className="text-xs font-semibold text-rose-600 hover:text-rose-800 transition"
                            >
                              Remove
                            </button>
                          </td>
                        )}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </div>
      )}

      {/* Add Member Modal */}
      {showAddMemberModal && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-gray-900/60 backdrop-blur-xs animate-in fade-in duration-150"
          role="dialog"
          aria-modal="true"
        >
          <div className="bg-white rounded-2xl shadow-xl max-w-md w-full border border-gray-200 overflow-hidden">
            <div className="px-6 py-4 border-b border-gray-100 flex items-center justify-between">
              <h3 className="text-base font-bold text-gray-900">Add Project Member</h3>
              <button
                type="button"
                onClick={() => setShowAddMemberModal(false)}
                className="text-gray-600 hover:text-gray-600"
              >
                ✕
              </button>
            </div>

            <form onSubmit={handleAddMember} className="p-6 space-y-4">
              {memberActionError && (
                <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-xs text-red-700">
                  {memberActionError}
                </div>
              )}

              <EmployeeSelector
                employees={availableEmployees}
                selectedEmployeeId={newMemberData.employeeId}
                onSelectEmployee={(empId) => {
                  setNewMemberData((prev) => ({ ...prev, employeeId: empId }));
                  if (memberActionError) setMemberActionError(null);
                }}
                enrolledEmployeeIds={enrolledEmployeeIds}
                isLoading={isLoadingEmployees}
                loadError={loadEmployeesError}
                onRetry={loadAvailableEmployees}
                disabled={isAddingMember}
              />

              <div>
                <label htmlFor="modal-emp-role" className="block text-xs font-bold text-gray-700 uppercase tracking-wider mb-1">
                  Membership Role <span className="text-red-500">*</span>
                </label>
                <select
                  id="modal-emp-role"
                  value={newMemberData.membershipRole}
                  onChange={(e) =>
                    setNewMemberData((prev) => ({ ...prev, membershipRole: e.target.value }))
                  }
                  className="w-full px-3.5 py-2 text-sm rounded-xl border border-gray-300 bg-white focus:outline-none focus:ring-2 focus:ring-brand-500"
                >
                  <option value={PROJECT_MEMBERSHIP_ROLES.LEAD}>Team Lead</option>
                  <option value={PROJECT_MEMBERSHIP_ROLES.MEMBER}>Team Member</option>
                  <option value={PROJECT_MEMBERSHIP_ROLES.CONTRIBUTOR}>Contributor</option>
                </select>
              </div>

              <div className="flex items-center justify-end space-x-3 pt-4 border-t border-gray-100">
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => setShowAddMemberModal(false)}
                >
                  Cancel
                </Button>
                <Button
                  type="submit"
                  variant="primary"
                  size="sm"
                  isLoading={isAddingMember}
                  disabled={isAddingMember || !newMemberData.employeeId}
                >
                  Enroll Member
                </Button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Task Execution Modal */}
      <TaskExecutionModal
        task={executingTask}
        isOpen={Boolean(executingTask)}
        onClose={() => setExecutingTask(null)}
        onSave={handleSaveExecution}
        isSaving={isSavingExecution}
      />
    </PageContainer>
  );
}
