import React, { useState, useEffect, useCallback } from 'react';
import { useParams, useNavigate, Link } from 'react-router-dom';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import JobForm from '../../components/jobs/JobForm';
import jobService from '../../services/jobService';

/**
 * EditJobPage Component (Stage 11.5)
 * Protected page for HR and MANAGER roles to edit job details.
 */
export default function EditJobPage() {
  const { jobId } = useParams();
  const navigate = useNavigate();

  const [job, setJob] = useState(null);
  const [isLoading, setIsLoading] = useState(true);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState(null);

  const loadJob = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const data = await jobService.getJobById(jobId);
      setJob(data);
    } catch (err) {
      const msg =
        err?.status === 404
          ? `Job #${jobId} was not found.`
          : err?.data?.error || err?.message || 'Failed to load job details for editing.';
      setError(msg);
    } finally {
      setIsLoading(false);
    }
  }, [jobId]);

  useEffect(() => {
    loadJob();
  }, [loadJob]);

  const handleSubmit = async (formData) => {
    setIsSubmitting(true);
    try {
      const updatedJob = await jobService.updateJob(jobId, formData);
      navigate(`/jobs/${updatedJob.id}`);
    } finally {
      setIsSubmitting(false);
    }
  };

  if (isLoading) {
    return (
      <PageContainer>
        <LoadingState message="Loading position details for editing..." />
      </PageContainer>
    );
  }

  if (error || !job) {
    return (
      <PageContainer>
        <ErrorState
          title="Cannot Edit Position"
          message={error || 'Job not found.'}
          onRetry={loadJob}
        />
      </PageContainer>
    );
  }

  return (
    <PageContainer>
      <div className="mb-4">
        <Link
          to={`/jobs/${job.id}`}
          className="text-xs font-semibold text-brand-600 hover:text-brand-800 transition inline-flex items-center space-x-1"
        >
          <span>← Back to Position #{job.id}</span>
        </Link>
      </div>

      <PageHeader
        title={`Edit Vacancy: ${job.title}`}
        description="Update role requirements, location, employment type, or vacancy lifecycle status."
        badge={`Job #${job.id}`}
        badgeType="info"
      />

      <div className="max-w-3xl bg-white rounded-2xl border border-gray-200 p-6 sm:p-8 shadow-sm">
        <JobForm
          initialData={job}
          onSubmit={handleSubmit}
          isSubmitting={isSubmitting}
          submitLabel="Save Changes"
          onCancel={() => navigate(`/jobs/${job.id}`)}
        />
      </div>
    </PageContainer>
  );
}
