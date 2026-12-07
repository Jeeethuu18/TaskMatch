import React from 'react';
import { PROJECT_STATUSES, getProjectStatusLabel } from '../../services/projectService';

/**
 * ProjectStatusBadge Component
 * Displays color-coded status badge for workforce projects.
 */
export default function ProjectStatusBadge({ status, className = '' }) {
  const getBadgeStyle = (val) => {
    switch (val) {
      case PROJECT_STATUSES.PLANNING:
        return 'bg-sky-50 text-sky-700 border-sky-200';
      case PROJECT_STATUSES.ACTIVE:
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case PROJECT_STATUSES.ON_HOLD:
        return 'bg-amber-50 text-amber-700 border-amber-200';
      case PROJECT_STATUSES.COMPLETED:
        return 'bg-indigo-50 text-indigo-700 border-indigo-200';
      case PROJECT_STATUSES.CANCELLED:
        return 'bg-rose-50 text-rose-700 border-rose-200';
      default:
        return 'bg-gray-50 text-gray-700 border-gray-200';
    }
  };

  const getDotStyle = (val) => {
    switch (val) {
      case PROJECT_STATUSES.PLANNING:
        return 'bg-sky-500';
      case PROJECT_STATUSES.ACTIVE:
        return 'bg-emerald-500';
      case PROJECT_STATUSES.ON_HOLD:
        return 'bg-amber-500';
      case PROJECT_STATUSES.COMPLETED:
        return 'bg-indigo-500';
      case PROJECT_STATUSES.CANCELLED:
        return 'bg-rose-500';
      default:
        return 'bg-gray-400';
    }
  };

  return (
    <span
      className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold border ${getBadgeStyle(
        status
      )} ${className}`}
    >
      <span className={`w-1.5 h-1.5 mr-1.5 rounded-full ${getDotStyle(status)}`} />
      {getProjectStatusLabel(status)}
    </span>
  );
}
