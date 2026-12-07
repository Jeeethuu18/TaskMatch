import React, { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import ProjectForm from '../../components/projects/ProjectForm';
import projectService from '../../services/projectService';

/**
 * CreateProjectPage Component (Stage 11.6)
 * Creates a new workforce project (HR / MANAGER / ADMIN).
 */
export default function CreateProjectPage() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState(null);

  const handleSubmit = async (payload) => {
    setIsSubmitting(true);
    setError(null);
    try {
      const created = await projectService.createProject(payload);
      navigate(`/projects/${created.id}`);
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to create project.';
      setError(msg);
      setIsSubmitting(false);
    }
  };

  return (
    <PageContainer>
      <div className="mb-4">
        <Link
          to="/projects"
          className="text-xs font-semibold text-brand-600 hover:text-brand-800 transition inline-flex items-center space-x-1"
        >
          <span>← Back to Projects</span>
        </Link>
      </div>

      <PageHeader
        title="Create New Project"
        description="Establish an operational workforce project, designate leadership, and set target milestones."
      />

      {error && (
        <div className="mb-6 p-4 rounded-xl bg-red-50 border border-red-200 text-red-800 text-xs sm:text-sm">
          {error}
        </div>
      )}

      <div className="max-w-2xl bg-white rounded-2xl border border-gray-200 p-6 sm:p-8 shadow-xs">
        <ProjectForm
          initialData={{
            managerId: user?.id || '',
          }}
          onSubmit={handleSubmit}
          isSubmitting={isSubmitting}
          submitLabel="Create Project"
          onCancel={() => navigate('/projects')}
        />
      </div>
    </PageContainer>
  );
}
