import React, { useState, useEffect, useCallback } from 'react';
import { useParams, Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import Button from '../../components/Button';
import TaskStatusBadge from '../../components/tasks/TaskStatusBadge';
import TaskPriorityBadge from '../../components/tasks/TaskPriorityBadge';
import TaskExecutionModal from '../../components/tasks/TaskExecutionModal';
import taskService, {
  TASK_STATUSES,
  getTaskStatusLabel,
} from '../../services/taskService';
import recommendationService from '../../services/recommendationService';
import workforceIntelligenceService from '../../services/workforceIntelligenceService';
import EmployeeRecommendationCard from '../../components/recommendations/EmployeeRecommendationCard';
import DeliveryRiskBadge from '../../components/intelligence/DeliveryRiskBadge';
import SuitabilityBadge from '../../components/intelligence/SuitabilityBadge';
import { formatDate, formatDateTime } from '../../utils/formatters';

/**
 * TaskDetailsPage Component (Stage 11.6)
 * Detailed task view with assignment management and execution logging.
 */
export default function TaskDetailsPage() {
  const { taskId } = useParams();
  const navigate = useNavigate();
  const { user } = useAuth();

  const isEmployee = user?.role === 'EMPLOYEE';
  const canManageTask = user?.role === 'MANAGER' || user?.role === 'ADMIN';
  const canUpdateExecution = true; // All authenticated roles can update execution if authorized

  const [task, setTask] = useState(null);
  const [assignments, setAssignments] = useState([]);
  const [deliveryRisk, setDeliveryRisk] = useState(null);
  const [recommendedEmployees, setRecommendedEmployees] = useState(null);
  const [mySuitability, setMySuitability] = useState(null);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);

  // Execution Modal
  const [isExecutionOpen, setIsExecutionOpen] = useState(false);
  const [isSavingExecution, setIsSavingExecution] = useState(false);

  // Assignment State
  const [newAssigneeEmployeeId, setNewAssigneeEmployeeId] = useState('');
  const [isAssigning, setIsAssigning] = useState(false);
  const [assigningRecommendedId, setAssigningRecommendedId] = useState(null);
  const [assignmentError, setAssignmentError] = useState(null);

  const loadTaskData = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const [taskData, assignmentsData, riskData, recsData, suitData] = await Promise.all([
        taskService.getTaskById(taskId),
        taskService.getTaskAssignments(taskId).catch(() => []),
        canManageTask
          ? workforceIntelligenceService.getTaskDeliveryRisk(taskId).catch(() => null)
          : Promise.resolve(null),
        canManageTask
          ? recommendationService.getEmployeeTaskRecommendations(taskId, 4).catch(() => null)
          : Promise.resolve(null),
        isEmployee
          ? workforceIntelligenceService.getMyTaskSuitability(taskId).catch(() => null)
          : Promise.resolve(null),
      ]);
      setTask(taskData);
      setAssignments(assignmentsData || []);
      setDeliveryRisk(riskData);
      setRecommendedEmployees(recsData);
      setMySuitability(suitData);
    } catch (err) {
      const msg =
        err?.status === 404
          ? `Task #${taskId} was not found.`
          : err?.data?.error || err?.message || 'Failed to load task details.';
      setError(msg);
    } finally {
      setIsLoading(false);
    }
  }, [taskId, canManageTask, isEmployee]);

  useEffect(() => {
    loadTaskData();
  }, [loadTaskData]);

  // Handle Execution Update
  const handleSaveExecution = async (payload) => {
    setIsSavingExecution(true);
    try {
      const updated = await taskService.updateTaskExecution(taskId, payload);
      setTask(updated);
      setIsExecutionOpen(false);
    } catch (err) {
      alert(err?.data?.error || err?.message || 'Failed to update task progress.');
    } finally {
      setIsSavingExecution(false);
    }
  };

  // Handle Assign Employee
  const handleAssignEmployee = async (e) => {
    e.preventDefault();
    if (!newAssigneeEmployeeId.trim()) return;

    setIsAssigning(true);
    setAssignmentError(null);
    try {
      await taskService.assignEmployeeToTask(taskId, Number(newAssigneeEmployeeId));
      setNewAssigneeEmployeeId('');
      // Refresh assignments
      const updatedAssignments = await taskService.getTaskAssignments(taskId);
      setAssignments(updatedAssignments);
    } catch (err) {
      const msg = err?.data?.error || err?.message || 'Failed to assign employee.';
      setAssignmentError(msg);
    } finally {
      setIsAssigning(false);
    }
  };

  // Handle Assign Recommended Employee
  const handleAssignRecommendedEmployee = async (employeeId) => {
    setAssigningRecommendedId(employeeId);
    setAssignmentError(null);
    try {
      await taskService.assignEmployeeToTask(taskId, Number(employeeId));
      const [updatedAssignments, updatedRisk] = await Promise.all([
        taskService.getTaskAssignments(taskId),
        workforceIntelligenceService.getTaskDeliveryRisk(taskId).catch(() => null),
      ]);
      setAssignments(updatedAssignments || []);
      setDeliveryRisk(updatedRisk);
    } catch (err) {
      setAssignmentError(err?.data?.error || err?.message || 'Failed to assign recommended employee.');
    } finally {
      setAssigningRecommendedId(null);
    }
  };

  // Handle Unassign Employee
  const handleUnassignEmployee = async (employeeId) => {
    if (!window.confirm(`Unassign employee #${employeeId} from this task?`)) {
      return;
    }
    try {
      await taskService.unassignEmployeeFromTask(taskId, employeeId);
      const updatedAssignments = await taskService.getTaskAssignments(taskId);
      setAssignments(updatedAssignments);
    } catch (err) {
      alert(err?.data?.error || err?.message || 'Failed to unassign employee.');
    }
  };

  // Handle Delete Task
  const handleDeleteTask = async () => {
    if (!window.confirm(`Delete task "${task.title}"? This cannot be undone.`)) {
      return;
    }
    try {
      await taskService.deleteTask(taskId);
      if (task.projectId) {
        navigate(`/projects/${task.projectId}`);
      } else {
        navigate('/tasks');
      }
    } catch (err) {
      alert(err?.data?.error || err?.message || 'Failed to delete task.');
    }
  };

  if (isLoading) {
    return (
      <PageContainer>
        <LoadingState message="Loading task details..." />
      </PageContainer>
    );
  }

  if (error || !task) {
    return (
      <PageContainer>
        <ErrorState
          title="Task Unavailable"
          message={error || 'The requested task could not be loaded.'}
          onRetry={loadTaskData}
        />
        <div className="mt-4 text-center">
          <Link to={isEmployee ? '/tasks/my' : '/tasks'}>
            <Button variant="outline" size="sm">
              ← Return to Tasks
            </Button>
          </Link>
        </div>
      </PageContainer>
    );
  }

  const progress = task.progressPercentage !== null && task.progressPercentage !== undefined ? task.progressPercentage : 0;

  return (
    <PageContainer>
      {/* Navigation Breadcrumb */}
      <div className="mb-4 flex items-center space-x-2 text-xs">
        {task.projectId ? (
          <Link
            to={`/projects/${task.projectId}`}
            className="text-brand-600 hover:text-brand-800 font-semibold"
          >
            ← Back to {task.projectName || `Project #${task.projectId}`}
          </Link>
        ) : (
          <Link
            to={isEmployee ? '/tasks/my' : '/tasks'}
            className="text-brand-600 hover:text-brand-800 font-semibold"
          >
            ← Back to Tasks
          </Link>
        )}
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Main Content (2 cols) */}
        <div className="lg:col-span-2 space-y-6">
          <div className="bg-white rounded-2xl border border-gray-200 p-6 sm:p-8 shadow-xs">
            {/* Header */}
            <div className="flex flex-col sm:flex-row sm:items-start justify-between gap-4 pb-6 border-b border-gray-100">
              <div>
                <div className="flex items-center gap-2 mb-1">
                  <span className="text-2xs font-mono text-gray-600">Task #{task.id}</span>
                  {task.projectId && (
                    <Link
                      to={`/projects/${task.projectId}`}
                      className="text-2xs font-semibold text-brand-600 hover:text-brand-800"
                    >
                      📁 {task.projectName || `Project #${task.projectId}`}
                    </Link>
                  )}
                </div>
                <h1 className="text-xl sm:text-2xl font-bold text-gray-900">{task.title}</h1>
                <div className="flex flex-wrap items-center gap-2 mt-3">
                  <TaskPriorityBadge priority={task.priority} />
                  <TaskStatusBadge status={task.status} />
                  {task.estimatedHours !== null && task.estimatedHours !== undefined && (
                    <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold bg-gray-100 text-gray-700">
                      ⏱️ {task.estimatedHours} hrs
                    </span>
                  )}
                  {task.dueDate && (
                    <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold bg-gray-50 text-gray-600 border border-gray-200">
                      🗓️ Due: {formatDate(task.dueDate)}
                    </span>
                  )}
                </div>
              </div>

              {/* Execution Trigger */}
              <div className="flex items-center gap-2">
                <Button
                  variant="primary"
                  size="sm"
                  onClick={() => setIsExecutionOpen(true)}
                >
                  ⚡ Log Progress
                </Button>
                {canManageTask && (
                  <>
                    <Link to={`/tasks/${task.id}/edit`}>
                      <Button variant="outline" size="sm">
                        ✏️ Edit
                      </Button>
                    </Link>
                    <Button
                      variant="outline"
                      size="sm"
                      onClick={handleDeleteTask}
                      className="text-rose-600 border-rose-200 hover:bg-rose-50"
                    >
                      Delete
                    </Button>
                  </>
                )}
              </div>
            </div>

            {/* Progress Bar Display */}
            <div className="py-6 border-b border-gray-100">
              <div className="flex items-center justify-between text-xs mb-2">
                <span className="text-gray-500 font-semibold uppercase tracking-wider text-2xs">
                  Execution Completion
                </span>
                <span className="font-bold text-sm text-brand-700">{progress}%</span>
              </div>
              <div className="w-full bg-gray-100 rounded-full h-2.5 overflow-hidden">
                <div
                  className={`h-full rounded-full transition-all duration-300 ${
                    task.status === 'COMPLETED'
                      ? 'bg-emerald-500'
                      : progress > 75
                      ? 'bg-brand-600'
                      : progress > 25
                      ? 'bg-sky-500'
                      : 'bg-amber-400'
                  }`}
                  style={{ width: `${Math.min(Math.max(progress, 0), 100)}%` }}
                />
              </div>
            </div>

            {/* Description */}
            <div className="pt-6">
              <h2 className="text-xs font-bold uppercase tracking-wider text-gray-600 mb-3">
                Task Description & Acceptance Scope
              </h2>
              <div className="text-sm text-gray-800 leading-relaxed whitespace-pre-line">
                {task.description || 'No detailed instructions or requirements documented.'}
              </div>
            </div>
          </div>

          {/* Delivery Risk Analysis (MANAGER / ADMIN) */}
          {canManageTask && deliveryRisk && (
            <div className="bg-white rounded-2xl border border-gray-200 p-6 sm:p-8 shadow-xs space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-3 pb-4 border-b border-gray-100">
                <div>
                  <h2 className="text-base font-bold text-gray-900">
                    Delivery Risk Analysis
                  </h2>
                  <p className="text-xs text-gray-500 mt-0.5">
                    Real-time operational delivery vulnerability detection
                  </p>
                </div>
                <DeliveryRiskBadge level={deliveryRisk.riskLevel} />
              </div>

              <div className="grid grid-cols-2 sm:grid-cols-3 gap-3 text-xs">
                <div className="p-3 rounded-xl bg-gray-50 border border-gray-100">
                  <span className="text-2xs text-gray-600 block">Staffing State</span>
                  <span className="font-bold text-gray-900">
                    {deliveryRisk.assigned ? '✅ Assigned' : '⚠️ Unassigned'}
                  </span>
                </div>
                <div className="p-3 rounded-xl bg-gray-50 border border-gray-100">
                  <span className="text-2xs text-gray-600 block">Suitable Candidates</span>
                  <span className="font-bold text-gray-900">
                    {deliveryRisk.suitableCandidateCount} available
                  </span>
                </div>
                <div className="p-3 rounded-xl bg-gray-50 border border-gray-100">
                  <span className="text-2xs text-gray-600 block">Estimated Effort</span>
                  <span className="font-bold text-gray-900">
                    {deliveryRisk.estimatedHours} hours
                  </span>
                </div>
              </div>

              {deliveryRisk.riskFactors && deliveryRisk.riskFactors.length > 0 && (
                <div>
                  <span className="text-2xs font-bold uppercase tracking-wider text-rose-700 block mb-2">
                    Detected Risk Factors ({deliveryRisk.riskFactors.length})
                  </span>
                  <div className="flex flex-wrap gap-2">
                    {deliveryRisk.riskFactors.map((factor, idx) => (
                      <span
                        key={idx}
                        className="px-2.5 py-1 rounded-lg bg-rose-50 border border-rose-200 text-rose-800 text-2xs font-medium"
                      >
                        ⚠️ {String(factor).replace(/_/g, ' ')}
                      </span>
                    ))}
                  </div>
                </div>
              )}
            </div>
          )}

          {/* Recommended Employees (MANAGER / ADMIN) */}
          {canManageTask && (
            <div className="bg-white rounded-2xl border border-gray-200 p-6 sm:p-8 shadow-xs space-y-4">
              <div className="flex items-center justify-between pb-4 border-b border-gray-100">
                <div>
                  <h2 className="text-base font-bold text-gray-900">
                    Recommended Assignees (AI Matching)
                  </h2>
                  <p className="text-xs text-gray-500 mt-0.5">
                    Ranked candidates based on skill compatibility and workload capacity.
                  </p>
                </div>
                <Link
                  to={`/recommendations?tab=employees&taskId=${task.id}`}
                  className="text-xs font-semibold text-brand-600 hover:text-brand-800 transition"
                >
                  Explore in Hub →
                </Link>
              </div>

              {recommendedEmployees?.items && recommendedEmployees.items.length > 0 ? (
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4 pt-2">
                  {recommendedEmployees.items.map((emp) => {
                    const isAlreadyAssigned = assignments.some(
                      (a) => a.employeeId === emp.subjectId
                    );
                    return (
                      <EmployeeRecommendationCard
                        key={emp.subjectId}
                        employee={emp}
                        onAssign={handleAssignRecommendedEmployee}
                        isAssigning={assigningRecommendedId === emp.subjectId}
                        isAlreadyAssigned={isAlreadyAssigned}
                      />
                    );
                  })}
                </div>
              ) : (
                <div className="p-6 text-center text-xs text-gray-500 bg-gray-50 rounded-xl border border-gray-100">
                  No automated employee recommendations currently available for this task.
                </div>
              )}
            </div>
          )}

          {/* Employee Suitability Assessment (EMPLOYEE) */}
          {isEmployee && mySuitability && (
            <div className="bg-white rounded-2xl border border-gray-200 p-6 sm:p-8 shadow-xs space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-3 pb-4 border-b border-gray-100">
                <div>
                  <h2 className="text-base font-bold text-gray-900">
                    My Task Assignment Suitability
                  </h2>
                  <p className="text-xs text-gray-500 mt-0.5">
                    Automated fit analysis based on your profile skills and active weekly workload
                  </p>
                </div>
                <SuitabilityBadge status={mySuitability.suitabilityStatus} />
              </div>

              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
                <div className="p-3 rounded-xl bg-gray-50 border border-gray-100">
                  <span className="text-2xs text-gray-600 block">Skill Match</span>
                  <span className="font-bold text-base text-gray-900">
                    {Math.round(mySuitability.matchPercentage)}%
                  </span>
                </div>
                <div className="p-3 rounded-xl bg-gray-50 border border-gray-100">
                  <span className="text-2xs text-gray-600 block">Qualification</span>
                  <span className="font-bold text-gray-900">
                    {mySuitability.fullyQualified ? '✅ Fully Qualified' : '⚠️ Skill Deficient'}
                  </span>
                </div>
                <div className="p-3 rounded-xl bg-gray-50 border border-gray-100">
                  <span className="text-2xs text-gray-600 block">Active Workload</span>
                  <span className="font-bold text-gray-900">
                    {mySuitability.currentActiveHours} / {mySuitability.capacityThreshold} hrs
                  </span>
                </div>
                <div className="p-3 rounded-xl bg-gray-50 border border-gray-100">
                  <span className="text-2xs text-gray-600 block">Remaining Capacity</span>
                  <span className="font-bold text-gray-900">
                    {mySuitability.remainingCapacityHours} hrs
                  </span>
                </div>
              </div>

              {mySuitability.skillBreakdowns && mySuitability.skillBreakdowns.length > 0 && (
                <div className="pt-2">
                  <span className="text-2xs font-bold uppercase tracking-wider text-gray-500 block mb-2">
                    Skill Requirements Breakdown
                  </span>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 text-2xs">
                    {mySuitability.skillBreakdowns.map((sk) => (
                      <div
                        key={sk.skillId}
                        className="p-2.5 rounded-lg border bg-gray-50 border-gray-200 flex items-center justify-between"
                      >
                        <span className="font-semibold text-gray-800">{sk.skillName}</span>
                        <div className="flex items-center gap-2">
                          <span className="text-gray-500">
                            Req: Lv.{sk.requiredProficiency} / Mine: Lv.{sk.employeeProficiency || 0}
                          </span>
                          <span
                            className={`px-1.5 py-0.2 rounded-full font-bold ${
                              sk.status === 'MATCHED'
                                ? 'bg-emerald-100 text-emerald-800'
                                : sk.status === 'DEFICIENT'
                                ? 'bg-amber-100 text-amber-800'
                                : 'bg-rose-100 text-rose-800'
                            }`}
                          >
                            {sk.status}
                          </span>
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>
          )}
        </div>

        {/* Sidebar Info & Assignments (1 col) */}
        <div className="space-y-6">
          {/* Assigned Personnel Card */}
          <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-xs space-y-4">
            <h2 className="text-sm font-bold text-gray-900 pb-2 border-b border-gray-100">
              Task Assignees ({assignments.length})
            </h2>

            {assignments.length === 0 ? (
              <p className="text-xs text-gray-500">
                No employees are currently assigned to execute this task.
              </p>
            ) : (
              <div className="space-y-2">
                {assignments.map((asgn) => (
                  <div
                    key={asgn.id}
                    className="p-3 rounded-xl bg-gray-50 border border-gray-200 flex items-center justify-between text-xs"
                  >
                    <div>
                      <div className="font-semibold text-gray-900">
                        Employee #{asgn.employeeId}
                      </div>
                      <div className="text-2xs text-gray-600">
                        Assigned {formatDate(asgn.assignedAt)}
                      </div>
                    </div>

                    {canManageTask && (
                      <button
                        type="button"
                        onClick={() => handleUnassignEmployee(asgn.employeeId)}
                        className="text-2xs font-semibold text-rose-600 hover:text-rose-800 transition"
                      >
                        Unassign
                      </button>
                    )}
                  </div>
                ))}
              </div>
            )}

            {/* Assign Employee Form (MANAGER / ADMIN) */}
            {canManageTask && (
              <form onSubmit={handleAssignEmployee} className="pt-3 border-t border-gray-100 space-y-2">
                <label
                  htmlFor="task-assign-employee-id"
                  className="block text-2xs font-bold text-gray-600 uppercase tracking-wider"
                >
                  Assign Employee
                </label>
                {assignmentError && (
                  <div role="alert" className="text-2xs text-red-600 bg-red-50 p-2 rounded-lg border border-red-200">
                    {assignmentError}
                  </div>
                )}
                <div className="flex gap-2">
                  <input
                    id="task-assign-employee-id"
                    type="number"
                    min="1"
                    placeholder="Emp ID (e.g. 2)"
                    value={newAssigneeEmployeeId}
                    onChange={(e) => setNewAssigneeEmployeeId(e.target.value)}
                    className="flex-1 px-3 py-1.5 text-xs rounded-lg border border-gray-300 focus:outline-none focus:ring-2 focus:ring-brand-500"
                  />
                  <Button
                    type="submit"
                    variant="primary"
                    size="sm"
                    isLoading={isAssigning}
                    disabled={isAssigning}
                  >
                    Assign
                  </Button>
                </div>
              </form>
            )}
          </div>

          {/* Timestamps & Lifecycle Card */}
          <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-xs text-xs space-y-3">
            <h2 className="font-bold text-gray-900 pb-2 border-b border-gray-100">
              Execution Timeline
            </h2>

            <div className="flex justify-between text-gray-600">
              <span className="text-gray-600">Status</span>
              <span className="font-semibold text-gray-900">{getTaskStatusLabel(task.status)}</span>
            </div>

            <div className="flex justify-between text-gray-600">
              <span className="text-gray-600">Started At</span>
              <span className="font-medium text-gray-800">{formatDateTime(task.startedAt)}</span>
            </div>

            <div className="flex justify-between text-gray-600">
              <span className="text-gray-600">Completed At</span>
              <span className="font-medium text-gray-800">{formatDateTime(task.completedAt)}</span>
            </div>

            <div className="flex justify-between text-gray-600">
              <span className="text-gray-600">Created</span>
              <span className="font-medium text-gray-800">{formatDate(task.createdAt)}</span>
            </div>

            <div className="flex justify-between text-gray-600">
              <span className="text-gray-600">Last Revised</span>
              <span className="font-medium text-gray-800">{formatDate(task.updatedAt)}</span>
            </div>
          </div>

          {/* AI Intelligence Shortcuts (MANAGER / ADMIN) */}
          {canManageTask && (
            <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-xs text-xs space-y-3">
              <h2 className="font-bold text-gray-900 pb-2 border-b border-gray-100">
                Workforce Intelligence
              </h2>
              <p className="text-2xs text-gray-500">
                Access deep recommendation analytics, KNN feature exploration, and team capacity balance.
              </p>
              <Link to={`/recommendations?tab=employees&taskId=${task.id}`} className="block">
                <Button variant="outline" size="sm" className="w-full text-brand-700 border-brand-200 hover:bg-brand-50">
                  ✨ Open Staffing Intelligence
                </Button>
              </Link>
            </div>
          )}
        </div>
      </div>

      {/* Execution Modal */}
      <TaskExecutionModal
        task={task}
        isOpen={isExecutionOpen}
        onClose={() => setIsExecutionOpen(false)}
        onSave={handleSaveExecution}
        isSaving={isSavingExecution}
      />
    </PageContainer>
  );
}
