import React from 'react';
import { JOB_STATUSES, getJobStatusLabel } from '../../services/jobService';

/**
 * JobStatusBadge Component
 * Displays color-coded status badge for jobs (OPEN, CLOSED, DRAFT).
 */
export default function JobStatusBadge({ status, className = '' }) {
  const getBadgeStyle = (val) => {
    switch (val) {
      case JOB_STATUSES.OPEN:
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case JOB_STATUSES.CLOSED:
        return 'bg-rose-50 text-rose-700 border-rose-200';
      case JOB_STATUSES.DRAFT:
        return 'bg-amber-50 text-amber-700 border-amber-200';
      default:
        return 'bg-gray-50 text-gray-700 border-gray-200';
    }
  };

  return (
    <span
      className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold border ${getBadgeStyle(
        status
      )} ${className}`}
    >
      <span
        className={`w-1.5 h-1.5 mr-1.5 rounded-full ${
          status === JOB_STATUSES.OPEN
            ? 'bg-emerald-500'
            : status === JOB_STATUSES.CLOSED
            ? 'bg-rose-500'
            : 'bg-amber-500'
        }`}
      />
      {getJobStatusLabel(status)}
    </span>
  );
}
