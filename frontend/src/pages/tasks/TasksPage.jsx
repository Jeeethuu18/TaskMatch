import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import EmptyState from '../../components/ui/EmptyState';
import Button from '../../components/Button';
import TaskCard from '../../components/tasks/TaskCard';
import TaskExecutionModal from '../../components/tasks/TaskExecutionModal';
import taskService, {
  TASK_STATUSES,
  TASK_PRIORITIES,
  getTaskStatusLabel,
  getTaskPriorityLabel,
} from '../../services/taskService';

/**
 * TasksPage Component (Stage 11.6)
 * Global task management directory (HR / MANAGER / ADMIN).
 * Supports filtering by status and priority across all projects.
 */
export default function TasksPage() {
  const { user } = useAuth();
  const canCreate = user?.role === 'MANAGER' || user?.role === 'ADMIN';

  const [tasks, setTasks] = useState([]);
  const [selectedStatus, setSelectedStatus] = useState('ALL');
  const [selectedPriority, setSelectedPriority] = useState('ALL');
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);

  // Execution Modal
  const [executingTask, setExecutingTask] = useState(null);
  const [isSavingExecution, setIsSavingExecution] = useState(false);

  const loadTasks = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const data = await taskService.filterTasks({
        status: selectedStatus,
        priority: selectedPriority,
      });
      setTasks(data);
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to load tasks from server.';
      setError(msg);
    } finally {
      setIsLoading(false);
    }
  }, [selectedStatus, selectedPriority]);

  useEffect(() => {
    loadTasks();
  }, [loadTasks]);

  const handleResetFilters = () => {
    setSelectedStatus('ALL');
    setSelectedPriority('ALL');
  };

  const handleSaveExecution = async (payload) => {
    if (!executingTask) return;
    setIsSavingExecution(true);
    try {
      await taskService.updateTaskExecution(executingTask.id, payload);
      setExecutingTask(null);
      loadTasks();
    } catch (err) {
      alert(err?.data?.error || err?.message || 'Failed to update task progress.');
    } finally {
      setIsSavingExecution(false);
    }
  };

  const hasActiveFilters = selectedStatus !== 'ALL' || selectedPriority !== 'ALL';

  return (
    <PageContainer>
      <PageHeader
        title="Workforce Tasks"
        description="Monitor, coordinate, and track operational tasks across workforce projects."
        action={
          canCreate && (
            <Link to="/projects">
              <Button variant="primary" size="md">
                + Create Task via Project
              </Button>
            </Link>
          )
        }
      />

      {/* Filter Toolbar */}
      <div className="bg-white rounded-xl border border-gray-200 p-4 mb-6 shadow-2xs space-y-3">
        <div className="flex flex-wrap items-center gap-4">
          {/* Status Filters */}
          <div className="flex flex-wrap items-center gap-1.5">
            <span className="text-xs font-semibold text-gray-500 mr-1">Status:</span>
            {['ALL', ...Object.values(TASK_STATUSES)].map((st) => (
              <button
                key={st}
                type="button"
                onClick={() => setSelectedStatus(st)}
                className={`px-2.5 py-1 rounded-lg text-xs font-medium transition ${
                  selectedStatus === st
                    ? 'bg-brand-600 text-white font-semibold shadow-xs'
                    : 'bg-gray-50 text-gray-700 hover:bg-gray-100 border border-gray-200'
                }`}
              >
                {st === 'ALL' ? 'All' : getTaskStatusLabel(st)}
              </button>
            ))}
          </div>

          <div className="hidden sm:block h-4 w-px bg-gray-200" />

          {/* Priority Filters */}
          <div className="flex flex-wrap items-center gap-1.5">
            <span className="text-xs font-semibold text-gray-500 mr-1">Priority:</span>
            {['ALL', ...Object.values(TASK_PRIORITIES)].map((pr) => (
              <button
                key={pr}
                type="button"
                onClick={() => setSelectedPriority(pr)}
                className={`px-2.5 py-1 rounded-lg text-xs font-medium transition ${
                  selectedPriority === pr
                    ? 'bg-brand-600 text-white font-semibold shadow-xs'
                    : 'bg-gray-50 text-gray-700 hover:bg-gray-100 border border-gray-200'
                }`}
              >
                {pr === 'ALL' ? 'All' : getTaskPriorityLabel(pr)}
              </button>
            ))}
          </div>

          {hasActiveFilters && (
            <button
              type="button"
              onClick={handleResetFilters}
              className="text-xs text-brand-600 hover:text-brand-800 font-semibold ml-auto"
            >
              Reset Filters
            </button>
          )}
        </div>
      </div>

      {/* Content States */}
      {isLoading ? (
        <LoadingState message="Fetching workforce tasks..." />
      ) : error ? (
        <ErrorState
          title="Tasks Unavailable"
          message={error}
          onRetry={loadTasks}
        />
      ) : tasks.length === 0 ? (
        <EmptyState
          title={hasActiveFilters ? 'No tasks match filter criteria' : 'No Tasks Found'}
          message={
            hasActiveFilters
              ? 'Try relaxing status or priority filter parameters to see more tasks.'
              : 'There are currently no workforce tasks in the platform.'
          }
          action={
            hasActiveFilters ? (
              <Button variant="outline" size="sm" onClick={handleResetFilters}>
                Reset Filter Settings
              </Button>
            ) : null
          }
        />
      ) : (
        <div>
          <div className="flex items-center justify-between mb-4">
            <span className="text-xs text-gray-500">
              Showing <span className="font-bold text-gray-900">{tasks.length}</span> task{tasks.length !== 1 ? 's' : ''}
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
