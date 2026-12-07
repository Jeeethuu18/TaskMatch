import React, { useState, useEffect } from 'react';
import { useParams, useNavigate, Link } from 'react-router-dom';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import TaskForm from '../../components/tasks/TaskForm';
import taskService from '../../services/taskService';

/**
 * EditTaskPage Component (Stage 11.6)
 * Modifies existing task specifications (HR / MANAGER).
 */
export default function EditTaskPage() {
  const { taskId } = useParams();
  const navigate = useNavigate();

  const [task, setTask] = useState(null);
  const [isLoading, setIsLoading] = useState(true);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState(null);

  useEffect(() => {
    async function fetchTask() {
      setIsLoading(true);
      setError(null);
      try {
        const data = await taskService.getTaskById(taskId);
        setTask(data);
      } catch (err) {
        const msg =
          err?.status === 404
            ? `Task #${taskId} was not found.`
            : err?.data?.error || err?.message || 'Failed to load task details.';
        setError(msg);
      } finally {
        setIsLoading(false);
      }
    }
    fetchTask();
  }, [taskId]);

  const handleSubmit = async (payload) => {
    setIsSubmitting(true);
    setError(null);
    try {
      await taskService.updateTask(taskId, payload);
      navigate(`/tasks/${taskId}`);
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to update task.';
      setError(msg);
      setIsSubmitting(false);
    }
  };

  if (isLoading) {
    return (
      <PageContainer>
        <LoadingState message="Loading task for editing..." />
      </PageContainer>
    );
  }

  if (error && !task) {
    return (
      <PageContainer>
        <ErrorState
          title="Task Not Found"
          message={error}
          onRetry={() => window.location.reload()}
        />
      </PageContainer>
    );
  }

  return (
    <PageContainer>
      <div className="mb-4">
        <Link
          to={`/tasks/${taskId}`}
          className="text-xs font-semibold text-brand-600 hover:text-brand-800 transition inline-flex items-center space-x-1"
        >
          <span>← Back to Task Details</span>
        </Link>
      </div>

      <PageHeader
        title={`Edit Task: ${task.title}`}
        description="Update task deliverables, priority level, estimated effort, and project affiliation."
      />

      {error && (
        <div className="mb-6 p-4 rounded-xl bg-red-50 border border-red-200 text-red-800 text-xs sm:text-sm">
          {error}
        </div>
      )}

      <div className="max-w-2xl bg-white rounded-2xl border border-gray-200 p-6 sm:p-8 shadow-xs">
        <TaskForm
          initialData={task}
          onSubmit={handleSubmit}
          isSubmitting={isSubmitting}
          submitLabel="Save Task Changes"
          onCancel={() => navigate(`/tasks/${taskId}`)}
        />
      </div>
    </PageContainer>
  );
}
