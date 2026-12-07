import React from 'react';
import { TASK_PRIORITIES, getTaskPriorityLabel } from '../../services/taskService';

/**
 * TaskPriorityBadge Component
 * Displays priority badge for tasks (LOW, MEDIUM, HIGH, CRITICAL).
 */
export default function TaskPriorityBadge({ priority, className = '' }) {
  const getBadgeStyle = (val) => {
    switch (val) {
      case TASK_PRIORITIES.LOW:
        return 'bg-gray-100 text-gray-700 border-gray-200';
      case TASK_PRIORITIES.MEDIUM:
        return 'bg-blue-50 text-blue-700 border-blue-200';
      case TASK_PRIORITIES.HIGH:
        return 'bg-amber-50 text-amber-700 border-amber-200';
      case TASK_PRIORITIES.CRITICAL:
        return 'bg-red-50 text-red-700 border-red-200 font-bold';
      default:
        return 'bg-gray-50 text-gray-700 border-gray-200';
    }
  };

  const getPriorityIcon = (val) => {
    switch (val) {
      case TASK_PRIORITIES.CRITICAL:
        return '🔥';
      case TASK_PRIORITIES.HIGH:
        return '⚡';
      case TASK_PRIORITIES.MEDIUM:
        return '•';
      case TASK_PRIORITIES.LOW:
      default:
        return '↓';
    }
  };

  return (
    <span
      className={`inline-flex items-center px-2 py-0.5 rounded-md text-xs font-semibold border ${getBadgeStyle(
        priority
      )} ${className}`}
    >
      <span className="mr-1 text-2xs">{getPriorityIcon(priority)}</span>
      {getTaskPriorityLabel(priority)}
    </span>
  );
}
