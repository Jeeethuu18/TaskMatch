import React, { useState, useEffect } from 'react';
import { useParams, useNavigate, Link } from 'react-router-dom';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import ProjectForm from '../../components/projects/ProjectForm';
import projectService from '../../services/projectService';

/**
 * EditProjectPage Component (Stage 11.6)
 * Modifies an existing project (HR / MANAGER / ADMIN).
 */
export default function EditProjectPage() {
  const { projectId } = useParams();
  const navigate = useNavigate();

  const [project, setProject] = useState(null);
  const [isLoading, setIsLoading] = useState(true);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState(null);

  useEffect(() => {
    async function fetchProject() {
      setIsLoading(true);
      setError(null);
      try {
        const data = await projectService.getProjectById(projectId);
        setProject(data);
      } catch (err) {
        const msg =
          err?.status === 404
            ? `Project #${projectId} was not found.`
            : err?.data?.error || err?.message || 'Failed to load project details.';
        setError(msg);
      } finally {
        setIsLoading(false);
      }
    }
    fetchProject();
  }, [projectId]);

  const handleSubmit = async (payload) => {
    setIsSubmitting(true);
    setError(null);
    try {
      await projectService.updateProject(projectId, payload);
      navigate(`/projects/${projectId}`);
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to update project.';
      setError(msg);
      setIsSubmitting(false);
    }
  };

  if (isLoading) {
    return (
      <PageContainer>
        <LoadingState message="Loading project for editing..." />
      </PageContainer>
    );
  }

  if (error && !project) {
    return (
      <PageContainer>
        <ErrorState
          title="Project Not Found"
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
          to={`/projects/${projectId}`}
          className="text-xs font-semibold text-brand-600 hover:text-brand-800 transition inline-flex items-center space-x-1"
        >
          <span>← Back to Project Details</span>
        </Link>
      </div>

      <PageHeader
        title={`Edit Project: ${project.name}`}
        description="Update project milestones, operational scope, and managerial assignment."
      />

      {error && (
        <div className="mb-6 p-4 rounded-xl bg-red-50 border border-red-200 text-red-800 text-xs sm:text-sm">
          {error}
        </div>
      )}

      <div className="max-w-2xl bg-white rounded-2xl border border-gray-200 p-6 sm:p-8 shadow-xs">
        <ProjectForm
          initialData={project}
          onSubmit={handleSubmit}
          isSubmitting={isSubmitting}
          submitLabel="Save Changes"
          onCancel={() => navigate(`/projects/${projectId}`)}
        />
      </div>
    </PageContainer>
  );
}
