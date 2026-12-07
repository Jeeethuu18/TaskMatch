import React, { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import JobForm from '../../components/jobs/JobForm';
import jobService from '../../services/jobService';

/**
 * CreateJobPage Component (Stage 11.5)
 * Protected page for HR and MANAGER roles to publish new job opportunities.
 */
export default function CreateJobPage() {
  const navigate = useNavigate();
  const [isSubmitting, setIsSubmitting] = useState(false);

  const handleSubmit = async (formData) => {
    setIsSubmitting(true);
    try {
      const createdJob = await jobService.createJob(formData);
      navigate(`/jobs/${createdJob.id}`);
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <PageContainer>
      <div className="mb-4">
        <Link
          to="/jobs"
          className="text-xs font-semibold text-brand-600 hover:text-brand-800 transition inline-flex items-center space-x-1"
        >
          <span>← Back to Job Opportunities</span>
        </Link>
      </div>

      <PageHeader
        title="Create Job Vacancy"
        description="Publish a new career opportunity for candidate discovery and qualification matching."
        badge="Recruitment"
        badgeType="info"
      />

      <div className="max-w-3xl bg-white rounded-2xl border border-gray-200 p-6 sm:p-8 shadow-sm">
        <JobForm
          onSubmit={handleSubmit}
          isSubmitting={isSubmitting}
          submitLabel="Publish Job Vacancy"
          onCancel={() => navigate('/jobs')}
        />
      </div>
    </PageContainer>
  );
}
