import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import StatCard from '../../components/ui/StatCard';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import Button from '../../components/Button';
import { analyticsService } from '../../services/analyticsService';

/**
 * HR Administration Dashboard (Stage 12.6A)
 * Connected directly to live backend analytics endpoints:
 * - GET /api/analytics/jobs (total jobs, open jobs, closed jobs, draft jobs)
 * - GET /api/analytics/applications (total applications, applied/under-review pipeline, accepted hires)
 * - GET /api/analytics/workforce (employee headcount, candidate pool size)
 */
export default function HRDashboard() {
  const { user } = useAuth();

  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);
  const [metrics, setMetrics] = useState({
    openJobs: 0,
    totalJobs: 0,
    totalApplications: 0,
    awaitingReviewApplications: 0,
    acceptedHires: 0,
    shortlistedCandidates: 0,
    totalEmployees: 0,
    totalCandidates: 0,
  });

  const loadDashboardData = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const [jobsRes, appsRes, workforceRes] = await Promise.allSettled([
        analyticsService.getJobAnalytics(),
        analyticsService.getApplicationAnalytics(),
        analyticsService.getWorkforceAnalytics(),
      ]);

      if (
        jobsRes.status === 'rejected' &&
        appsRes.status === 'rejected' &&
        workforceRes.status === 'rejected'
      ) {
        throw new Error(
          jobsRes.reason?.data?.error ||
          jobsRes.reason?.message ||
          'Failed to load HR dashboard analytics.'
        );
      }

      const jobs = jobsRes.status === 'fulfilled' && jobsRes.value
        ? jobsRes.value
        : { openJobs: 0, totalJobs: 0 };

      const apps = appsRes.status === 'fulfilled' && appsRes.value
        ? appsRes.value
        : { totalApplications: 0, appliedCount: 0, underReviewCount: 0, acceptedCount: 0, shortlistedCount: 0 };

      const workforce = workforceRes.status === 'fulfilled' && workforceRes.value
        ? workforceRes.value
        : { totalEmployees: 0, totalCandidates: 0 };

      const awaitingReview = (apps.appliedCount || 0) + (apps.underReviewCount || 0);

      setMetrics({
        openJobs: jobs.openJobs || 0,
        totalJobs: jobs.totalJobs || 0,
        totalApplications: apps.totalApplications || 0,
        awaitingReviewApplications: awaitingReview,
        acceptedHires: apps.acceptedCount || 0,
        shortlistedCandidates: apps.shortlistedCount || 0,
        totalEmployees: workforce.totalEmployees || 0,
        totalCandidates: workforce.totalCandidates || 0,
      });
    } catch (err) {
      setError(
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Unable to load HR analytics. Please verify network connectivity.'
      );
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    loadDashboardData();
  }, [loadDashboardData]);

  return (
    <PageContainer>
      <PageHeader
        title="HR Administration Dashboard"
        description="Oversee recruitment pipelines, manage job postings, evaluate candidate applications, and inspect workforce metrics."
        badge="HR Management"
        badgeType="hr"
        actions={
          <div className="flex flex-wrap items-center gap-2 sm:gap-3">
            <Link to="/jobs/new">
              <Button variant="primary" size="sm">
                + Create Job
              </Button>
            </Link>
            <Link to="/recommendations">
              <Button variant="outline" size="sm">
                Candidate Recommendations
              </Button>
            </Link>
          </div>
        }
      />

      {/* Loading & Error States */}
      {isLoading ? (
        <LoadingState message="Fetching HR recruitment metrics..." />
      ) : error ? (
        <ErrorState
          title="Dashboard Data Unavailable"
          message={error}
          onRetry={loadDashboardData}
        />
      ) : (
        <>
          {/* Metric Cards (Live Data) */}
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-5">
            <StatCard
              title="Active Job Postings"
              value={metrics.openJobs}
              description={`${metrics.totalJobs} total requisitions`}
              badge={metrics.openJobs > 0 ? "Live" : "No Openings"}
              badgeType={metrics.openJobs > 0 ? "info" : "neutral"}
              icon={
                <svg className="w-4 h-4 text-purple-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M21 13.255A23.931 23.931 0 0112 15c-3.183 0-6.22-.62-9-1.745M16 6V4a2 2 0 00-2-2h-4a2 2 0 00-2 2v2m4 6h.01M5 20h14a2 2 0 002-2V8a2 2 0 00-2-2H5a2 2 0 00-2 2v10a2 2 0 002 2z" />
                </svg>
              }
            />

            <StatCard
              title="Applicant Pipeline"
              value={metrics.awaitingReviewApplications}
              description={`${metrics.totalApplications} total applications received`}
              badge={metrics.awaitingReviewApplications > 0 ? "Needs Review" : "Clear"}
              badgeType={metrics.awaitingReviewApplications > 0 ? "warning" : "success"}
              icon={
                <svg className="w-4 h-4 text-brand-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M17 20h5v-2a3 3 0 00-5.356-1.857M17 20H7m10 0v-2c0-.656-.126-1.283-.356-1.857M7 20H2v-2a3 3 0 015.356-1.857M7 20v-2c0-.656.126-1.283.356-1.857m0 0a5.002 5.002 0 019.288 0M15 7a3 3 0 11-6 0 3 3 0 016 0zm6 3a2 2 0 11-4 0 2 2 0 014 0zM7 10a2 2 0 11-4 0 2 2 0 014 0z" />
                </svg>
              }
            />

            <StatCard
              title="Accepted Applications"
              value={metrics.acceptedHires}
              description={`${metrics.shortlistedCandidates} shortlisted candidates`}
              badge={metrics.acceptedHires > 0 ? "Accepted" : "Pending"}
              badgeType={metrics.acceptedHires > 0 ? "success" : "neutral"}
              icon={
                <svg className="w-4 h-4 text-emerald-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M9 12l2 2 4-4m6 2a9 9 0 11-18 0 9 9 0 0118 0z" />
                </svg>
              }
            />

            <StatCard
              title="Workforce Headcount"
              value={metrics.totalEmployees}
              description={`${metrics.totalCandidates} registered candidates`}
              badge={metrics.totalEmployees > 0 ? "Staffed" : "None"}
              badgeType={metrics.totalEmployees > 0 ? "info" : "neutral"}
              icon={
                <svg className="w-4 h-4 text-amber-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M19 21V5a2 2 0 00-2-2H7a2 2 0 00-2 2v16m14 0h2m-2 0h-5m-9 0H3m2 0h5M9 7h1m-1 4h1m4-4h1m-1 4h1m-5 10v-5a1 1 0 011-1h2a1 1 0 011 1v5m-4 0h4" />
                </svg>
              }
            />
          </div>

          {/* Quick Actions & Workspace Context */}
          <div className="mt-8 bg-white rounded-xl border border-gray-200 p-6 shadow-sm">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 pb-4 border-b border-gray-100">
              <div className="min-w-0">
                <h2 className="text-base font-bold text-gray-900">HR Recruitment Workspace</h2>
                <p className="text-xs text-gray-500 mt-0.5 break-all">
                  Authenticated session: <span className="font-mono text-gray-700">{user?.email}</span>
                </p>
              </div>
              <Link to="/jobs" className="text-xs font-semibold text-brand-600 hover:text-brand-700 shrink-0">
                Manage Jobs &rarr;
              </Link>
            </div>

            <div className="mt-5 grid grid-cols-1 md:grid-cols-3 gap-5">
              <div className="p-4 rounded-xl bg-gray-50 border border-gray-200">
                <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-1">
                  Requisitions & Postings
                </h3>
                <p className="text-xs text-gray-600 leading-relaxed">
                  Author recruitment listings across DRAFT, OPEN, ON_HOLD, and CLOSED states with skill prerequisites.
                </p>
                <div className="mt-3">
                  <Link to="/jobs/new" className="text-xs font-medium text-brand-600 hover:underline">
                    Publish new job &rarr;
                  </Link>
                </div>
              </div>

              <div className="p-4 rounded-xl bg-gray-50 border border-gray-200">
                <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-1">
                  Candidate Matching (KNN)
                </h3>
                <p className="text-xs text-gray-600 leading-relaxed">
                  Run multi-dimensional KNN candidate recommendations using Cosine and Euclidean similarity across skill profiles.
                </p>
                <div className="mt-3">
                  <Link to="/recommendations?tab=candidates" className="text-xs font-medium text-brand-600 hover:underline">
                    Run candidate match &rarr;
                  </Link>
                </div>
              </div>

              <div className="p-4 rounded-xl bg-gray-50 border border-gray-200">
                <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-1">
                  Talent Analytics
                </h3>
                <p className="text-xs text-gray-600 leading-relaxed">
                  Inspect workforce distribution, application conversion rates, and recruitment funnel stages.
                </p>
                <div className="mt-3">
                  <Link to="/analytics" className="text-xs font-medium text-brand-600 hover:underline">
                    View analytics dashboard &rarr;
                  </Link>
                </div>
              </div>
            </div>
          </div>
        </>
      )}
    </PageContainer>
  );
}
