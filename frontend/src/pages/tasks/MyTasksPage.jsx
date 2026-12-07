import React, { useState, useEffect, useCallback } from 'react';
import { useAuth } from '../../context/AuthContext';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import EmptyState from '../../components/ui/EmptyState';
import StatCard from '../../components/ui/StatCard';
import TaskCard from '../../components/tasks/TaskCard';
import TaskExecutionModal from '../../components/tasks/TaskExecutionModal';
import taskService, {
  TASK_STATUSES,
  getTaskStatusLabel,
} from '../../services/taskService';

/**
 * MyTasksPage Component (Stage 11.6)
 * Employee personal task workbench.
 * Displays tasks allocated to the logged-in employee (/api/tasks/my)
 * and allows direct execution updates (status & progress percentage).
 */
export default function MyTasksPage() {
  const { user } = useAuth();
  const [tasks, setTasks] = useState([]);
  const [selectedStatus, setSelectedStatus] = useState('ALL');
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);

  // Execution Modal
  const [executingTask, setExecutingTask] = useState(null);
  const [isSavingExecution, setIsSavingExecution] = useState(false);

  const loadMyTasks = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const data = await taskService.getMyTasks(
        selectedStatus !== 'ALL' ? selectedStatus : undefined
      );
      setTasks(data);
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to load assigned tasks from server.';
      setError(msg);
    } finally {
      setIsLoading(false);
    }
  }, [selectedStatus]);

  useEffect(() => {
    loadMyTasks();
  }, [loadMyTasks]);

  const handleSaveExecution = async (payload) => {
    if (!executingTask) return;
    setIsSavingExecution(true);
    try {
      await taskService.updateTaskExecution(executingTask.id, payload);
      setExecutingTask(null);
      loadMyTasks();
    } catch (err) {
      alert(err?.data?.error || err?.message || 'Failed to update task progress.');
    } finally {
      setIsSavingExecution(false);
    }
  };

  // Metrics
  const todoCount = tasks.filter((t) => t.status === 'TODO').length;
  const inProgressCount = tasks.filter((t) => t.status === 'IN_PROGRESS').length;
  const completedCount = tasks.filter((t) => t.status === 'COMPLETED').length;
  const totalHours = tasks.reduce((acc, t) => acc + (t.estimatedHours || 0), 0);

  return (
    <PageContainer>
      <PageHeader
        title="My Tasks"
        description="Track your personal task assignments, update execution progress, and manage daily milestones."
      />

      {/* Metrics Row */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 mb-6">
        <StatCard
          title="Assigned Tasks"
          value={tasks.length}
          description="Total work items assigned"
          badge={`${totalHours}h Estimated`}
          badgeType="info"
        />
        <StatCard
          title="In Progress"
          value={inProgressCount}
          description="Currently active assignments"
          badge="In Progress"
          badgeType="warning"
        />
        <StatCard
          title="Pending Todo"
          value={todoCount}
          description="Awaiting commencement"
          badge="To Do"
          badgeType="neutral"
        />
        <StatCard
          title="Completed"
          value={completedCount}
          description="Delivered work items"
          badge="Completed"
          badgeType="success"
        />
      </div>

      {/* Filter Bar */}
      <div className="bg-white rounded-xl border border-gray-200 p-4 mb-6 shadow-2xs">
        <div className="flex flex-wrap items-center gap-1.5">
          <span className="text-xs font-semibold text-gray-500 mr-1">Status:</span>
          {['ALL', ...Object.values(TASK_STATUSES)].map((st) => (
            <button
              key={st}
              type="button"
              onClick={() => setSelectedStatus(st)}
              className={`px-3 py-1.5 rounded-lg text-xs font-medium transition ${
                selectedStatus === st
                  ? 'bg-brand-600 text-white font-semibold shadow-xs'
                  : 'bg-gray-50 text-gray-700 hover:bg-gray-100 border border-gray-200'
              }`}
            >
              {st === 'ALL' ? 'All Assignments' : getTaskStatusLabel(st)}
            </button>
          ))}
        </div>
      </div>

      {/* Content States */}
      {isLoading ? (
        <LoadingState message="Fetching your tasks..." />
      ) : error ? (
        <ErrorState
          title="Tasks Unavailable"
          message={error}
          onRetry={loadMyTasks}
        />
      ) : tasks.length === 0 ? (
        <EmptyState
          title={
            selectedStatus !== 'ALL'
              ? `No ${getTaskStatusLabel(selectedStatus)} Tasks`
              : 'No Tasks Assigned'
          }
          message={
            selectedStatus !== 'ALL'
              ? 'None of your assigned tasks match the selected status filter.'
              : 'You do not have any tasks assigned to your employee account currently.'
          }
          action={
            selectedStatus !== 'ALL' ? (
              <button
                type="button"
                onClick={() => setSelectedStatus('ALL')}
                className="text-xs text-brand-600 hover:text-brand-800 font-semibold"
              >
                Clear Status Filter
              </button>
            ) : null
          }
        />
      ) : (
        <div>
          <div className="flex items-center justify-between mb-4">
            <span className="text-xs text-gray-500">
              Showing <span className="font-bold text-gray-900">{tasks.length}</span> assigned task{tasks.length !== 1 ? 's' : ''}
            </span>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
            {tasks.map((task) => (
              <TaskCard
                key={task.id}
                task={task}
                onOpenExecution={(t) => setExecutingTask(t)}
              />
            ))}
          </div>
        </div>
      )}

      {/* Execution Progress Modal */}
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
