import React from 'react';
import { TASK_STATUSES, getTaskStatusLabel } from '../../services/taskService';

/**
 * TaskStatusBadge Component
 * Displays color-coded status badge for tasks (TODO, IN_PROGRESS, COMPLETED, CANCELLED).
 */
export default function TaskStatusBadge({ status, className = '' }) {
  const getBadgeStyle = (val) => {
    switch (val) {
      case TASK_STATUSES.TODO:
        return 'bg-slate-100 text-slate-700 border-slate-300';
      case TASK_STATUSES.IN_PROGRESS:
        return 'bg-sky-50 text-sky-700 border-sky-200';
      case TASK_STATUSES.COMPLETED:
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case TASK_STATUSES.CANCELLED:
        return 'bg-rose-50 text-rose-700 border-rose-200';
      default:
        return 'bg-gray-50 text-gray-700 border-gray-200';
    }
  };

  const getDotStyle = (val) => {
    switch (val) {
      case TASK_STATUSES.TODO:
        return 'bg-slate-500';
      case TASK_STATUSES.IN_PROGRESS:
        return 'bg-sky-500';
      case TASK_STATUSES.COMPLETED:
        return 'bg-emerald-500';
      case TASK_STATUSES.CANCELLED:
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
      {getTaskStatusLabel(status)}
    </span>
  );
}
