import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import StatCard from '../../components/ui/StatCard';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import Button from '../../components/Button';
import applicationService from '../../services/applicationService';
import profileService from '../../services/profileService';

/**
 * Calculates candidate profile completeness based on actual profile attributes and skills.
 */
function calculateProfileCompleteness(profile, skills) {
  if (!profile) return 0;
  let score = 0;
  if (profile.phone && profile.phone.trim().length > 0) score += 15;
  if (profile.location && profile.location.trim().length > 0) score += 15;
  if (profile.bio && profile.bio.trim().length > 0) score += 20;
  if (profile.yearsOfExperience != null && profile.yearsOfExperience > 0) score += 15;
  if ((profile.githubUrl && profile.githubUrl.trim().length > 0) || (profile.linkedinUrl && profile.linkedinUrl.trim().length > 0)) {
    score += 15;
  }
  const skillsCount = Array.isArray(skills) ? skills.length : 0;
  if (skillsCount >= 3) {
    score += 20;
  } else if (skillsCount > 0) {
    score += skillsCount * 6;
  }
  return Math.min(100, score);
}

/**
 * Candidate Dashboard (Stage 12.6A)
 * Connected directly to live backend endpoints:
 * - GET /api/applications/my (candidate application status pipeline)
 * - GET /api/profile (candidate personal and professional details)
 * - GET /api/profile/skills (candidate skill proficiencies)
 */
export default function CandidateDashboard() {
  const { user } = useAuth();

  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);
  const [metrics, setMetrics] = useState({
    totalApplications: 0,
    pendingApplications: 0,
    acceptedApplications: 0,
    rejectedApplications: 0,
    profileCompleteness: 0,
    skillsCount: 0,
    recentApplications: [],
  });

  const loadDashboardData = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const [applicationsRes, profileRes, skillsRes] = await Promise.allSettled([
        applicationService.getMyApplications(),
        profileService.getMyProfile(),
        profileService.getMySkills(),
      ]);

      const applications = applicationsRes.status === 'fulfilled' && Array.isArray(applicationsRes.value)
        ? applicationsRes.value
        : [];
      const profile = profileRes.status === 'fulfilled' ? profileRes.value : null;
      const skills = skillsRes.status === 'fulfilled' && Array.isArray(skillsRes.value)
        ? skillsRes.value
        : [];

      // If all three failed, report error
      if (
        applicationsRes.status === 'rejected' &&
        profileRes.status === 'rejected' &&
        skillsRes.status === 'rejected'
      ) {
        throw new Error(
          applicationsRes.reason?.data?.error ||
          applicationsRes.reason?.message ||
          'Failed to load candidate dashboard metrics.'
        );
      }

      const total = applications.length;
      const pending = applications.filter((app) =>
        app.status === 'APPLIED' || app.status === 'UNDER_REVIEW' || app.status === 'SHORTLISTED'
      ).length;
      const accepted = applications.filter((app) => app.status === 'ACCEPTED').length;
      const rejected = applications.filter((app) => app.status === 'REJECTED').length;
      const completeness = calculateProfileCompleteness(profile, skills);

      setMetrics({
        totalApplications: total,
        pendingApplications: pending,
        acceptedApplications: accepted,
        rejectedApplications: rejected,
        profileCompleteness: completeness,
        skillsCount: skills.length,
        recentApplications: applications.slice(0, 5),
      });
    } catch (err) {
      setError(
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Unable to load candidate metrics. Please verify network connectivity.'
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
        title="Candidate Dashboard"
        description="Review your active job applications, maintain your skills profile, and track your recruitment journey."
        badge="Candidate Portal"
        badgeType="candidate"
        actions={
          <div className="flex flex-wrap items-center gap-2 sm:gap-3">
            <Link to="/jobs/recommended">
              <Button variant="primary" size="sm">
                Recommended Jobs
              </Button>
            </Link>
            <Link to="/jobs">
              <Button variant="outline" size="sm">
                Explore Jobs
              </Button>
            </Link>
            <Link to="/profile">
              <Button variant="outline" size="sm">
                Update Profile
              </Button>
            </Link>
          </div>
        }
      />

      {/* Loading & Error States */}
      {isLoading ? (
        <LoadingState message="Fetching candidate metrics..." />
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
              title="Submitted Applications"
              value={metrics.totalApplications}
              description="Active job submissions"
              badge={metrics.totalApplications > 0 ? "Tracked" : "None Yet"}
              badgeType={metrics.totalApplications > 0 ? "info" : "neutral"}
              icon={
                <svg className="w-4 h-4 text-emerald-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M9 12h6m-6 4h6m2 5H7a2 2 0 01-2-2V5a2 2 0 012-2h5.586a1 1 0 01.707.293l5.414 5.414a1 1 0 01.293.707V19a2 2 0 01-2 2z" />
                </svg>
              }
            />

            <StatCard
              title="Pending Review"
              value={metrics.pendingApplications}
              description="In recruitment review pipeline"
              badge={metrics.pendingApplications > 0 ? "Active" : "Up to Date"}
              badgeType={metrics.pendingApplications > 0 ? "warning" : "success"}
              icon={
                <svg className="w-4 h-4 text-amber-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z" />
                </svg>
              }
            />

            <StatCard
              title="Accepted Offers"
              value={metrics.acceptedApplications}
              description="Approved candidate submissions"
              badge={metrics.acceptedApplications > 0 ? "Accepted" : "Pending"}
              badgeType={metrics.acceptedApplications > 0 ? "success" : "neutral"}
              icon={
                <svg className="w-4 h-4 text-brand-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M9 12l2 2 4-4m6 2a9 9 0 11-18 0 9 9 0 0118 0z" />
                </svg>
              }
            />

            <StatCard
              title="Profile Completeness"
              value={`${metrics.profileCompleteness}%`}
              description={`${metrics.skillsCount} verified skills configured`}
              badge={metrics.profileCompleteness >= 80 ? "Complete" : "In Progress"}
              badgeType={metrics.profileCompleteness >= 80 ? "success" : "warning"}
              icon={
                <svg className="w-4 h-4 text-purple-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z" />
                </svg>
              }
            />
          </div>

          {/* Quick Actions & Workspace Context */}
          <div className="mt-8 bg-white rounded-xl border border-gray-200 p-6 shadow-sm">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 pb-4 border-b border-gray-100">
              <div className="min-w-0">
                <h2 className="text-base font-bold text-gray-900">Candidate Workspace</h2>
                <p className="text-xs text-gray-500 mt-0.5 break-all">
                  Authenticated session: <span className="font-mono text-gray-700">{user?.email}</span>
                </p>
              </div>
              <Link to="/applications" className="text-xs font-semibold text-brand-600 hover:text-brand-700 shrink-0">
                View All Applications &rarr;
              </Link>
            </div>

            <div className="mt-5 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-5">
              <div className="p-4 rounded-xl bg-emerald-50/60 border border-emerald-200">
                <div className="flex items-center justify-between mb-1">
                  <h3 className="text-xs font-bold uppercase tracking-wider text-emerald-900">
                    Recommended Jobs
                  </h3>
                  <span className="inline-flex items-center px-1.5 py-0.5 rounded text-2xs font-bold bg-emerald-100 text-emerald-800">
                    AI Match
                  </span>
                </div>
                <p className="text-xs text-gray-600 leading-relaxed">
                  Discover open job postings ranked by matching skills detected against your candidate profile.
                </p>
                <div className="mt-3">
                  <Link to="/jobs/recommended" className="text-xs font-semibold text-emerald-700 hover:text-emerald-900 hover:underline">
                    View matches &rarr;
                  </Link>
                </div>
              </div>

              <div className="p-4 rounded-xl bg-gray-50 border border-gray-200">
                <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-1">
                  Job Opportunities
                </h3>
                <p className="text-xs text-gray-600 leading-relaxed">
                  Browse published job openings, review qualification criteria, and apply to positions matching your competencies.
                </p>
                <div className="mt-3">
                  <Link to="/jobs" className="text-xs font-medium text-brand-600 hover:underline">
                    Browse open requisitions &rarr;
                  </Link>
                </div>
              </div>

              <div className="p-4 rounded-xl bg-gray-50 border border-gray-200">
                <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-1">
                  Application Tracker
                </h3>
                <p className="text-xs text-gray-600 leading-relaxed">
                  Monitor application review transitions (APPLIED, UNDER_REVIEW, SHORTLISTED, ACCEPTED, REJECTED) in real time.
                </p>
                <div className="mt-3">
                  <Link to="/applications" className="text-xs font-medium text-brand-600 hover:underline">
                    Manage active applications &rarr;
                  </Link>
                </div>
              </div>

              <div className="p-4 rounded-xl bg-gray-50 border border-gray-200">
                <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-1">
                  Skills & Qualifications
                </h3>
                <p className="text-xs text-gray-600 leading-relaxed">
                  Keep your technical proficiencies, work experience, and portfolio links updated for recruitment matching.
                </p>
                <div className="mt-3">
                  <Link to="/profile" className="text-xs font-medium text-brand-600 hover:underline">
                    Edit skills profile &rarr;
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
