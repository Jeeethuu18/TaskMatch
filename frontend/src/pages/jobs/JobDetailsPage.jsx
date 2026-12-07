import React, { useState, useEffect, useCallback } from 'react';
import { useParams, Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import Button from '../../components/Button';
import JobStatusBadge from '../../components/jobs/JobStatusBadge';
import ApplicationStatusBadge from '../../components/applications/ApplicationStatusBadge';
import jobService, {
  JOB_STATUSES,
  getEmploymentTypeLabel,
} from '../../services/jobService';
import applicationService, {
  canWithdrawApplication,
} from '../../services/applicationService';
import recommendationService from '../../services/recommendationService';
import CandidateRecommendationCard from '../../components/recommendations/CandidateRecommendationCard';
import { formatDate } from '../../utils/formatters';

/**
 * JobDetailsPage Component (Stage 11.5)
 * Displays full job vacancy information, candidate application flow, and HR/Manager lifecycle management.
 */
export default function JobDetailsPage() {
  const { jobId } = useParams();
  const navigate = useNavigate();
  const { user } = useAuth();

  const isCandidate = user?.role === 'CANDIDATE';
  const canManageJob = user?.role === 'HR' || user?.role === 'ADMIN';

  const [job, setJob] = useState(null);
  const [candidateApplication, setCandidateApplication] = useState(null);
  const [recommendations, setRecommendations] = useState(null);
  const [isLoadingRecs, setIsLoadingRecs] = useState(false);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);

  const [isApplying, setIsApplying] = useState(false);
  const [isWithdrawing, setIsWithdrawing] = useState(false);
  const [isUpdatingLifecycle, setIsUpdatingLifecycle] = useState(false);
  const [feedbackMessage, setFeedbackMessage] = useState(null);
  const [actionError, setActionError] = useState(null);

  const loadJobData = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const [jobData, appData, recsData] = await Promise.all([
        jobService.getJobById(jobId),
        isCandidate ? applicationService.getMyApplicationForJob(jobId) : Promise.resolve(null),
        canManageJob
          ? recommendationService.getCandidateRecommendations(jobId, { limit: 5 }).catch(() => null)
          : Promise.resolve(null),
      ]);
      setJob(jobData);
      setCandidateApplication(appData);
      setRecommendations(recsData);
    } catch (err) {
      const msg =
        err?.status === 404
          ? `Job position #${jobId} was not found.`
          : err?.data?.error || err?.message || 'Failed to load job details.';
      setError(msg);
    } finally {
      setIsLoading(false);
    }
  }, [jobId, isCandidate, canManageJob]);

  useEffect(() => {
    loadJobData();
  }, [loadJobData]);

  // Candidate Application Flow
  const handleApply = async () => {
    if (!window.confirm(`Submit your application for "${job.title}"?`)) {
      return;
    }

    setIsApplying(true);
    setActionError(null);
    setFeedbackMessage(null);
    try {
      const application = await applicationService.applyToJob(job.id);
      setCandidateApplication(application);
      setFeedbackMessage('Your application was submitted successfully!');
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to submit job application.';
      setActionError(msg);
    } finally {
      setIsApplying(false);
    }
  };

  // Candidate Withdraw Flow
  const handleWithdraw = async () => {
    if (
      !window.confirm(
        'Are you sure you want to withdraw your application? This action cannot be undone.'
      )
    ) {
      return;
    }

    setIsWithdrawing(true);
    setActionError(null);
    setFeedbackMessage(null);
    try {
      const updatedApp = await applicationService.withdrawApplication(candidateApplication.id);
      setCandidateApplication(updatedApp);
      setFeedbackMessage('Your application has been withdrawn.');
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to withdraw application.';
      setActionError(msg);
    } finally {
      setIsWithdrawing(false);
    }
  };

  // HR / Manager Lifecycle Management
  const handleOpenJob = async () => {
    setIsUpdatingLifecycle(true);
    setActionError(null);
    setFeedbackMessage(null);
    try {
      const updated = await jobService.openJob(job.id);
      setJob(updated);
      setFeedbackMessage('Job status updated to OPEN. Candidates may now submit applications.');
    } catch (err) {
      const msg = err?.data?.error || err?.message || 'Failed to open job.';
      setActionError(msg);
    } finally {
      setIsUpdatingLifecycle(false);
    }
  };

  const handleCloseJob = async () => {
    if (
      !window.confirm(
        'Close this job vacancy? Candidates will no longer be able to apply.'
      )
    ) {
      return;
    }

    setIsUpdatingLifecycle(true);
    setActionError(null);
    setFeedbackMessage(null);
    try {
      const updated = await jobService.closeJob(job.id);
      setJob(updated);
      setFeedbackMessage('Job status updated to CLOSED.');
    } catch (err) {
      const msg = err?.data?.error || err?.message || 'Failed to close job.';
      setActionError(msg);
    } finally {
      setIsUpdatingLifecycle(false);
    }
  };

  if (isLoading) {
    return (
      <PageContainer>
        <LoadingState message="Loading job details..." />
      </PageContainer>
    );
  }

  if (error || !job) {
    return (
      <PageContainer>
        <ErrorState
          title="Job Not Available"
          message={error || 'The requested job could not be retrieved.'}
          onRetry={loadJobData}
        />
        <div className="mt-4 text-center">
          <Link to="/jobs">
            <Button variant="outline" size="sm">
              ← Return to Job Listings
            </Button>
          </Link>
        </div>
      </PageContainer>
    );
  }

  const isJobOpen = job.status === JOB_STATUSES.OPEN;

  return (
    <PageContainer>
      {/* Navigation Breadcrumb */}
      <div className="mb-4">
        <Link
          to="/jobs"
          className="text-xs font-semibold text-brand-600 hover:text-brand-800 transition inline-flex items-center space-x-1"
        >
          <span>← Back to Job Opportunities</span>
        </Link>
      </div>

      {/* Success Notification */}
      {feedbackMessage && (
        <div
          role="status"
          className="mb-6 p-4 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs sm:text-sm flex items-center justify-between shadow-xs transition"
        >
          <div className="flex items-center space-x-2">
            <svg className="w-5 h-5 text-emerald-600 flex-shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M5 13l4 4L19 7" />
            </svg>
            <span>{feedbackMessage}</span>
          </div>
          <button
            type="button"
            onClick={() => setFeedbackMessage(null)}
            className="text-emerald-600 hover:text-emerald-900 font-bold ml-4 text-xs"
          >
            ✕
          </button>
        </div>
      )}

      {/* Action Error Notification */}
      {actionError && (
        <div
          role="alert"
          className="mb-6 p-4 rounded-xl bg-red-50 border border-red-200 text-red-800 text-xs sm:text-sm flex items-center justify-between shadow-xs transition"
        >
          <div className="flex items-center space-x-2">
            <svg className="w-5 h-5 text-red-600 flex-shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z" />
            </svg>
            <span>{actionError}</span>
          </div>
          <button
            type="button"
            onClick={() => setActionError(null)}
            className="text-red-600 hover:text-red-900 font-bold ml-4 text-xs"
          >
            ✕
          </button>
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Main Job Overview Card (2 cols) */}
        <div className="lg:col-span-2 space-y-6">
          <div className="bg-white rounded-2xl border border-gray-200 p-6 sm:p-8 shadow-sm">
            <div className="flex flex-col sm:flex-row sm:items-start justify-between gap-4 pb-6 border-b border-gray-100">
              <div>
                <span className="text-2xs font-mono text-gray-600 block mb-1">
                  Vacancy ID #{job.id}
                </span>
                <h1 className="text-xl sm:text-2xl font-bold text-gray-900">
                  {job.title}
                </h1>
                <div className="flex flex-wrap items-center gap-2 mt-3">
                  <JobStatusBadge status={job.status} />
                  <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold bg-gray-100 text-gray-700">
                    💼 {getEmploymentTypeLabel(job.employmentType)}
                  </span>
                  {job.location && (
                    <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold bg-gray-50 text-gray-600 border border-gray-200">
                      📍 {job.location}
                    </span>
                  )}
                </div>
              </div>
            </div>

            {/* Description Body */}
            <div className="pt-6">
              <h2 className="text-xs font-bold uppercase tracking-wider text-gray-600 mb-3">
                Role Description & Requirements
              </h2>
              <div className="text-sm text-gray-800 leading-relaxed whitespace-pre-line space-y-4">
                {job.description}
              </div>
            </div>
          </div>

          {/* Recommended Candidates Section (HR / ADMIN) */}
          {canManageJob && (
            <div className="bg-white rounded-2xl border border-gray-200 p-6 sm:p-8 shadow-sm space-y-4">
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 pb-4 border-b border-gray-100">
                <div className="min-w-0">
                  <h2 className="text-base font-bold text-gray-900">
                    Recommended Candidates (AI Matching)
                  </h2>
                  <p className="text-xs text-gray-500 mt-0.5">
                    Scored and ranked by the TaskMatch recommendation engine based on vacancy requirements.
                  </p>
                </div>
                <Link
                  to={`/recommendations?tab=candidates&jobId=${job.id}`}
                  className="text-xs font-semibold text-brand-600 hover:text-brand-800 transition shrink-0"
                >
                  Explore in Hub →
                </Link>
              </div>

              {recommendations?.items && recommendations.items.length > 0 ? (
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4 pt-2">
                  {recommendations.items.map((cand) => (
                    <CandidateRecommendationCard
                      key={cand.subjectId}
                      candidate={cand}
                    />
                  ))}
                </div>
              ) : (
                <div className="p-6 text-center text-xs text-gray-500 bg-gray-50 rounded-xl border border-gray-100">
                  No automated candidate recommendations currently recorded for this position.
                </div>
              )}
            </div>
          )}
        </div>

        {/* Sidebar Actions & Details (1 col) */}
        <div className="space-y-6">
          {/* Candidate Application Action Card */}
          {isCandidate && (
            <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-sm">
              <h2 className="text-sm font-bold text-gray-900 mb-3">
                Candidate Application
              </h2>

              {candidateApplication ? (
                <div className="space-y-4">
                  <div className="p-4 bg-gray-50 rounded-xl border border-gray-200 text-xs space-y-2">
                    <div className="flex items-center justify-between">
                      <span className="text-gray-500 font-medium">Status:</span>
                      <ApplicationStatusBadge status={candidateApplication.status} />
                    </div>
                    <div className="flex items-center justify-between text-2xs text-gray-500">
                      <span>Submitted:</span>
                      <span>{formatDate(candidateApplication.appliedAt)}</span>
                    </div>
                    <div className="flex items-center justify-between text-2xs text-gray-500">
                      <span>Updated:</span>
                      <span>{formatDate(candidateApplication.updatedAt)}</span>
                    </div>
                  </div>

                  {canWithdrawApplication(candidateApplication.status) && (
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={handleWithdraw}
                      isLoading={isWithdrawing}
                      disabled={isWithdrawing}
                      className="w-full text-xs text-red-600 hover:text-red-700 border-red-200"
                    >
                      Withdraw Application
                    </Button>
                  )}

                  <Link to="/applications" className="block text-center text-xs text-brand-600 hover:text-brand-800 font-semibold mt-2">
                    View in My Applications →
                  </Link>
                </div>
              ) : isJobOpen ? (
                <div className="space-y-3">
                  <p className="text-xs text-gray-600 leading-relaxed">
                    This position is actively accepting candidate applications. Review the requirements and submit your application.
                  </p>
                  <Button
                    type="button"
                    variant="primary"
                    size="md"
                    onClick={handleApply}
                    isLoading={isApplying}
                    disabled={isApplying}
                    className="w-full"
                  >
                    Apply for this Position
                  </Button>
                </div>
              ) : (
                <div className="p-4 bg-amber-50 rounded-xl border border-amber-200 text-xs text-amber-800">
                  <p className="font-semibold mb-1">Applications Unavailable</p>
                  <p>This position is currently in {job.status} status and is not accepting candidate applications.</p>
                </div>
              )}
            </div>
          )}

          {/* HR / Admin Management Card */}
          {canManageJob && (
            <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-sm space-y-4">
              <h2 className="text-sm font-bold text-gray-900">
                Job Management Actions
              </h2>

              <div className="space-y-2">
                <Link to={`/jobs/${job.id}/edit`} className="block">
                  <Button variant="outline" size="sm" className="w-full">
                    ✏️ Edit Position Details
                  </Button>
                </Link>

                <Link to={`/recommendations?tab=candidates&jobId=${job.id}`} className="block">
                  <Button variant="outline" size="sm" className="w-full text-brand-700 border-brand-200 hover:bg-brand-50">
                    ✨ AI Candidate Matching
                  </Button>
                </Link>

                {/* Lifecycle operations */}
                {job.status === JOB_STATUSES.DRAFT && (
                  <Button
                    type="button"
                    variant="primary"
                    size="sm"
                    onClick={handleOpenJob}
                    isLoading={isUpdatingLifecycle}
                    disabled={isUpdatingLifecycle}
                    className="w-full"
                  >
                    🚀 Publish Vacancy (Open)
                  </Button>
                )}

                {job.status === JOB_STATUSES.OPEN && (
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={handleCloseJob}
                    isLoading={isUpdatingLifecycle}
                    disabled={isUpdatingLifecycle}
                    className="w-full text-rose-600 border-rose-200 hover:bg-rose-50"
                  >
                    🛑 Close Vacancy
                  </Button>
                )}

                {job.status === JOB_STATUSES.CLOSED && (
                  <Button
                    type="button"
                    variant="primary"
                    size="sm"
                    onClick={handleOpenJob}
                    isLoading={isUpdatingLifecycle}
                    disabled={isUpdatingLifecycle}
                    className="w-full"
                  >
                    🔄 Reopen Vacancy (Open)
                  </Button>
                )}
              </div>
            </div>
          )}

          {/* Posting Metadata Card */}
          <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-sm text-xs space-y-3">
            <h2 className="font-bold text-gray-900 pb-2 border-b border-gray-100">
              Vacancy Overview
            </h2>

            <div className="flex justify-between text-gray-600">
              <span className="text-gray-600">Published Date</span>
              <span className="font-medium text-gray-800">{formatDate(job.createdAt)}</span>
            </div>

            <div className="flex justify-between text-gray-600">
              <span className="text-gray-600">Last Revised</span>
              <span className="font-medium text-gray-800">{formatDate(job.updatedAt)}</span>
            </div>

            <div className="flex justify-between text-gray-600">
              <span className="text-gray-600">Employment Type</span>
              <span className="font-medium text-gray-800">{getEmploymentTypeLabel(job.employmentType)}</span>
            </div>

            {job.location && (
              <div className="flex justify-between text-gray-600">
                <span className="text-gray-600">Workplace Location</span>
                <span className="font-medium text-gray-800">{job.location}</span>
              </div>
            )}
          </div>
        </div>
      </div>
    </PageContainer>
  );
}
