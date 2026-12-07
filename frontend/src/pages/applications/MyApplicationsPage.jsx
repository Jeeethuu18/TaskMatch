import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import EmptyState from '../../components/ui/EmptyState';
import Button from '../../components/Button';
import ApplicationCard from '../../components/applications/ApplicationCard';
import applicationService from '../../services/applicationService';

/**
 * MyApplicationsPage Component (Stage 11.5)
 * Protected for CANDIDATE role to view own job applications and track status transitions.
 */
export default function MyApplicationsPage() {
  const [applications, setApplications] = useState([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);
  const [withdrawingId, setWithdrawingId] = useState(null);
  const [feedbackMessage, setFeedbackMessage] = useState(null);
  const [actionError, setActionError] = useState(null);

  const loadApplications = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const data = await applicationService.getMyApplications();
      setApplications(data || []);
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to retrieve job applications.';
      setError(msg);
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    loadApplications();
  }, [loadApplications]);

  const handleWithdraw = async (applicationId) => {
    if (
      !window.confirm(
        'Are you sure you want to withdraw this application? This action cannot be reversed.'
      )
    ) {
      return;
    }

    setWithdrawingId(applicationId);
    setActionError(null);
    setFeedbackMessage(null);
    try {
      const updatedApp = await applicationService.withdrawApplication(applicationId);
      setApplications((prev) =>
        prev.map((app) => (app.id === applicationId ? updatedApp : app))
      );
      setFeedbackMessage('Application has been successfully withdrawn.');
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to withdraw application.';
      setActionError(msg);
    } finally {
      setWithdrawingId(null);
    }
  };

  return (
    <PageContainer>
      <PageHeader
        title="My Job Applications"
        description="Track hiring pipeline stages, application reviews, and status updates for your submitted roles."
        badge="Candidate Submissions"
        badgeType="candidate"
        action={
          <Link to="/jobs">
            <Button variant="outline" size="sm">
              Browse More Jobs
            </Button>
          </Link>
        }
      />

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

      {/* Content States */}
      {isLoading ? (
        <LoadingState message="Loading your job applications..." />
      ) : error ? (
        <ErrorState
          title="Applications Unavailable"
          message={error}
          onRetry={loadApplications}
        />
      ) : applications.length === 0 ? (
        <EmptyState
          title="No applications submitted yet"
          message="You have not applied for any open positions. Browse available jobs and submit applications to begin your interview process."
          action={
            <Link to="/jobs">
              <Button variant="primary" size="sm">
                Explore Available Jobs
              </Button>
            </Link>
          }
        />
      ) : (
        <div>
          <div className="flex items-center justify-between mb-4">
            <span className="text-xs text-gray-500">
              Total applications: <span className="font-bold text-gray-900">{applications.length}</span>
            </span>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
            {applications.map((app) => (
              <ApplicationCard
                key={app.id}
                application={app}
                onWithdraw={handleWithdraw}
                isWithdrawing={withdrawingId === app.id}
              />
            ))}
          </div>
        </div>
      )}
    </PageContainer>
  );
}
