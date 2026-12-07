import React, { useState, useEffect } from 'react';
import { useParams, useNavigate, Link } from 'react-router-dom';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import TaskForm from '../../components/tasks/TaskForm';
import taskService from '../../services/taskService';
import projectService from '../../services/projectService';

/**
 * CreateTaskPage Component (Stage 11.6)
 * Creates a new task scoped to a project or standalone (HR / MANAGER / ADMIN).
 */
export default function CreateTaskPage() {
  const { projectId } = useParams();
  const navigate = useNavigate();

  const [projectName, setProjectName] = useState(null);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState(null);

  useEffect(() => {
    if (projectId) {
      projectService
        .getProjectById(projectId)
        .then((p) => setProjectName(p.name))
        .catch(() => {});
    }
  }, [projectId]);

  const handleSubmit = async (payload) => {
    setIsSubmitting(true);
    setError(null);
    try {
      let created;
      if (projectId) {
        created = await taskService.createProjectTask(projectId, payload);
      } else {
        created = await taskService.createTask(payload);
      }
      navigate(`/tasks/${created.id}`);
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to create task.';
      setError(msg);
      setIsSubmitting(false);
    }
  };

  const cancelDestination = projectId ? `/projects/${projectId}` : '/tasks';

  return (
    <PageContainer>
      <div className="mb-4">
        <Link
          to={cancelDestination}
          className="text-xs font-semibold text-brand-600 hover:text-brand-800 transition inline-flex items-center space-x-1"
        >
          <span>← Back to {projectId ? (projectName ? `Project: ${projectName}` : 'Project') : 'Tasks'}</span>
        </Link>
      </div>

      <PageHeader
        title={projectId ? `New Task for ${projectName || `Project #${projectId}`}` : 'Create New Task'}
        description="Define task deliverables, priority, estimated effort, and target completion date."
      />

      {error && (
        <div className="mb-6 p-4 rounded-xl bg-red-50 border border-red-200 text-red-800 text-xs sm:text-sm">
          {error}
        </div>
      )}

      <div className="max-w-2xl bg-white rounded-2xl border border-gray-200 p-6 sm:p-8 shadow-xs">
        <TaskForm
          fixedProjectId={projectId || null}
          onSubmit={handleSubmit}
          isSubmitting={isSubmitting}
          submitLabel="Create Task"
          onCancel={() => navigate(cancelDestination)}
        />
      </div>
    </PageContainer>
  );
}
