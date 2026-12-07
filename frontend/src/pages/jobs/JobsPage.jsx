import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import EmptyState from '../../components/ui/EmptyState';
import Button from '../../components/Button';
import JobCard from '../../components/jobs/JobCard';
import JobFilters from '../../components/jobs/JobFilters';
import jobService from '../../services/jobService';
import applicationService from '../../services/applicationService';

/**
 * JobsPage Component (Stage 11.5)
 * Main job directory page accessible to authenticated users.
 * Supports backend filtering by status and employment type.
 */
export default function JobsPage() {
  const { user } = useAuth();
  const canCreateJob = user?.role === 'HR' || user?.role === 'ADMIN';
  const isCandidate = user?.role === 'CANDIDATE';

  const [jobs, setJobs] = useState([]);
  const [candidateAppliedJobIds, setCandidateAppliedJobIds] = useState(new Set());
  const [selectedStatus, setSelectedStatus] = useState('ALL');
  const [selectedEmploymentType, setSelectedEmploymentType] = useState('ALL');
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);

  const loadJobs = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const [jobsData, myAppsData] = await Promise.all([
        jobService.filterJobs(selectedStatus, selectedEmploymentType),
        isCandidate ? applicationService.getMyApplications().catch(() => []) : Promise.resolve([]),
      ]);

      setJobs(Array.isArray(jobsData) ? jobsData : []);
      if (isCandidate && Array.isArray(myAppsData)) {
        setCandidateAppliedJobIds(new Set(myAppsData.map((app) => app.jobId)));
      }
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to load job listings from server.';
      setError(msg);
    } finally {
      setIsLoading(false);
    }
  }, [selectedStatus, selectedEmploymentType, isCandidate]);

  useEffect(() => {
    loadJobs();
  }, [loadJobs]);

  const handleResetFilters = () => {
    setSelectedStatus('ALL');
    setSelectedEmploymentType('ALL');
  };

  const hasActiveFilters = selectedStatus !== 'ALL' || selectedEmploymentType !== 'ALL';

  return (
    <PageContainer>
      <PageHeader
        title="Job Opportunities"
        description="Explore active workforce openings, career roles, and employment opportunities."
        actions={
          canCreateJob && (
            <Link to="/jobs/new">
              <Button variant="primary" size="md">
                + Create Job
              </Button>
            </Link>
          )
        }
      />

      {/* Filter Bar */}
      <div className="mb-6">
        <JobFilters
          selectedStatus={selectedStatus}
          selectedEmploymentType={selectedEmploymentType}
          onStatusChange={setSelectedStatus}
          onEmploymentTypeChange={setSelectedEmploymentType}
          onReset={handleResetFilters}
        />
      </div>

      {/* Content States */}
      {isLoading ? (
        <LoadingState message="Fetching job vacancies..." />
      ) : error ? (
        <ErrorState
          title="Job Directory Unavailable"
          message={error}
          onRetry={loadJobs}
        />
      ) : jobs.length === 0 ? (
        <EmptyState
          title={hasActiveFilters ? 'No jobs match your filter' : 'No job vacancies found'}
          message={
            hasActiveFilters
              ? 'Try resetting your status or employment type filters to discover more open positions.'
              : 'There are currently no job positions published in the system.'
          }
          action={
            hasActiveFilters ? (
              <Button variant="outline" size="sm" onClick={handleResetFilters}>
                Reset Filter Settings
              </Button>
            ) : canCreateJob ? (
              <Link to="/jobs/new">
                <Button variant="primary" size="sm">
                  Create First Job Vacancy
                </Button>
              </Link>
            ) : null
          }
        />
      ) : (
        <div>
          <div className="flex items-center justify-between mb-4">
            <span className="text-xs text-gray-500">
              Showing <span className="font-bold text-gray-900">{jobs.length}</span> positions
            </span>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
            {jobs.map((job) => (
              <JobCard
                key={job.id}
                job={job}
                hasApplied={candidateAppliedJobIds.has(job.id)}
              />
            ))}
          </div>
        </div>
      )}
    </PageContainer>
  );
}
