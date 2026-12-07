import React from 'react';
import {
  APPLICATION_STATUSES,
  getApplicationStatusLabel,
} from '../../services/applicationService';

/**
 * ApplicationStatusBadge Component
 * Maps backend ApplicationStatus enum to visual colors and accessible labels.
 */
export default function ApplicationStatusBadge({ status, className = '' }) {
  const getBadgeStyle = (val) => {
    switch (val) {
      case APPLICATION_STATUSES.APPLIED:
        return 'bg-blue-50 text-blue-700 border-blue-200';
      case APPLICATION_STATUSES.UNDER_REVIEW:
        return 'bg-amber-50 text-amber-700 border-amber-200';
      case APPLICATION_STATUSES.SHORTLISTED:
        return 'bg-purple-50 text-purple-700 border-purple-200';
      case APPLICATION_STATUSES.ACCEPTED:
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case APPLICATION_STATUSES.REJECTED:
        return 'bg-rose-50 text-rose-700 border-rose-200';
      case APPLICATION_STATUSES.WITHDRAWN:
        return 'bg-gray-100 text-gray-600 border-gray-200';
      default:
        return 'bg-gray-50 text-gray-700 border-gray-200';
    }
  };

  const getDotStyle = (val) => {
    switch (val) {
      case APPLICATION_STATUSES.APPLIED:
        return 'bg-blue-500';
      case APPLICATION_STATUSES.UNDER_REVIEW:
        return 'bg-amber-500';
      case APPLICATION_STATUSES.SHORTLISTED:
        return 'bg-purple-500';
      case APPLICATION_STATUSES.ACCEPTED:
        return 'bg-emerald-500';
      case APPLICATION_STATUSES.REJECTED:
        return 'bg-rose-500';
      case APPLICATION_STATUSES.WITHDRAWN:
        return 'bg-gray-400';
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
      {getApplicationStatusLabel(status)}
    </span>
  );
}
