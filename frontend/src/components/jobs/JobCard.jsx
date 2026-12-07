import React from 'react';
import { Link } from 'react-router-dom';
import JobStatusBadge from './JobStatusBadge';
import { getEmploymentTypeLabel } from '../../services/jobService';
import { formatDate } from '../../utils/formatters';
import { useAuth } from '../../context/AuthContext';

/**
 * JobCard Component
 * Displays summary information for a single job vacancy.
 * Only displays fields explicitly supported by JobResponse DTO.
 */
export default function JobCard({ job, hasApplied = false }) {
  const { user } = useAuth();
  const canManageJob = user?.role === 'HR' || user?.role === 'ADMIN';

  const descriptionSnippet =
    job.description && job.description.length > 130
      ? `${job.description.slice(0, 130)}...`
      : job.description || 'No description provided.';

  return (
    <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-2xs hover:shadow-sm hover:border-gray-300 transition flex flex-col justify-between">
      <div>
        {/* Header: Title and Status */}
        <div className="flex items-start justify-between gap-3 mb-2">
          <div>
            <h3 className="text-base font-bold text-gray-900 group">
              <Link
                to={`/jobs/${job.id}`}
                className="hover:text-brand-600 transition"
              >
                {job.title}
              </Link>
            </h3>
            <span className="text-2xs text-gray-600 font-mono">Job #{job.id}</span>
          </div>
          <JobStatusBadge status={job.status} />
        </div>

        {/* Metadata Chips: Employment Type, Location */}
        <div className="flex flex-wrap items-center gap-2 my-3 text-xs text-gray-600">
          <span className="inline-flex items-center px-2 py-0.5 rounded-md bg-gray-100 text-gray-700 font-medium">
            💼 {getEmploymentTypeLabel(job.employmentType)}
          </span>
          {job.location && (
            <span className="inline-flex items-center px-2 py-0.5 rounded-md bg-gray-50 text-gray-600 border border-gray-200">
              📍 {job.location}
            </span>
          )}
          {hasApplied && (
            <span className="inline-flex items-center px-2 py-0.5 rounded-md bg-blue-50 text-brand-700 border border-blue-200 font-semibold text-2xs">
              ✓ Applied
            </span>
          )}
        </div>

        {/* Description Excerpt */}
        <p className="text-xs text-gray-600 leading-relaxed line-clamp-3 mb-4">
          {descriptionSnippet}
        </p>
      </div>

      {/* Footer: Date and Action Links */}
      <div className="pt-4 border-t border-gray-100 flex items-center justify-between text-xs">
        <span className="text-2xs text-gray-600">
          Posted {formatDate(job.createdAt)}
        </span>

        <div className="flex items-center space-x-3">
          {canManageJob && (
            <Link
              to={`/jobs/${job.id}/edit`}
              className="text-gray-500 hover:text-gray-800 font-medium transition"
            >
              Edit
            </Link>
          )}
          <Link
            to={`/jobs/${job.id}`}
            className="text-brand-600 hover:text-brand-800 font-semibold transition"
          >
            View Details →
          </Link>
        </div>
      </div>
    </div>
  );
}
