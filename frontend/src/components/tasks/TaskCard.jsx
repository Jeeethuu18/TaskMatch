import React from 'react';
import { Link } from 'react-router-dom';
import TaskStatusBadge from './TaskStatusBadge';
import TaskPriorityBadge from './TaskPriorityBadge';
import { formatDate } from '../../utils/formatters';
import { useAuth } from '../../context/AuthContext';
import Button from '../Button';

/**
 * TaskCard Component
 * Displays summary card for a workforce task.
 * Supports task execution progress visualization and action triggers.
 */
export default function TaskCard({
  task,
  onOpenExecution,
  showProjectLink = true,
}) {
  const { user } = useAuth();
  const canManageTask = user?.role === 'MANAGER' || user?.role === 'ADMIN';
  const progress = task.progressPercentage !== null && task.progressPercentage !== undefined ? task.progressPercentage : 0;

  const descriptionSnippet =
    task.description && task.description.length > 110
      ? `${task.description.slice(0, 110)}...`
      : task.description || 'No description provided.';

  return (
    <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-2xs hover:shadow-sm hover:border-gray-300 transition flex flex-col justify-between">
      <div>
        {/* Header: Title and Badges */}
        <div className="flex flex-wrap items-start justify-between gap-2 mb-2">
          <div className="flex-1 min-w-0">
            <h3 className="text-sm font-bold text-gray-900 group break-words">
              <Link
                to={`/tasks/${task.id}`}
                className="hover:text-brand-600 transition"
              >
                {task.title}
              </Link>
            </h3>
            <div className="flex flex-wrap items-center gap-2 mt-0.5">
              <span className="text-2xs text-gray-600 font-mono">Task #{task.id}</span>
              {showProjectLink && task.projectId && (
                <Link
                  to={`/projects/${task.projectId}`}
                  className="text-2xs text-brand-600 hover:text-brand-800 font-medium truncate max-w-[150px]"
                  title={task.projectName || `Project #${task.projectId}`}
                >
                  📁 {task.projectName || `Project #${task.projectId}`}
                </Link>
              )}
            </div>
          </div>
          <div className="flex flex-wrap items-center gap-1.5 flex-shrink-0">
            <TaskPriorityBadge priority={task.priority} />
            <TaskStatusBadge status={task.status} />
          </div>
        </div>

        {/* Progress Bar */}
        <div className="my-3">
          <div className="flex items-center justify-between text-2xs mb-1">
            <span className="text-gray-500 font-medium">Progress</span>
            <span className="font-bold text-gray-700">{progress}%</span>
          </div>
          <div className="w-full bg-gray-100 rounded-full h-2 overflow-hidden">
            <div
              className={`h-full rounded-full transition-all duration-300 ${
                task.status === 'COMPLETED'
                  ? 'bg-emerald-500'
                  : progress > 75
                  ? 'bg-brand-600'
                  : progress > 25
                  ? 'bg-sky-500'
                  : 'bg-amber-400'
              }`}
              style={{ width: `${Math.min(Math.max(progress, 0), 100)}%` }}
            />
          </div>
        </div>

        {/* Description Excerpt */}
        <p className="text-xs text-gray-600 leading-relaxed line-clamp-2 mb-3">
          {descriptionSnippet}
        </p>

        {/* Meta Chips: Due Date, Estimated Hours */}
        <div className="flex flex-wrap items-center gap-2 text-2xs text-gray-600 mb-3">
          {task.estimatedHours !== null && task.estimatedHours !== undefined && (
            <span className="inline-flex items-center px-2 py-0.5 rounded-md bg-gray-100 text-gray-700 font-medium">
              ⏱️ {task.estimatedHours} hrs
            </span>
          )}
          {task.dueDate && (
            <span className="inline-flex items-center px-2 py-0.5 rounded-md bg-gray-50 text-gray-600 border border-gray-200">
              🗓️ Due: {formatDate(task.dueDate)}
            </span>
          )}
        </div>
      </div>

      {/* Footer Actions */}
      <div className="pt-3 border-t border-gray-100 flex flex-wrap items-center justify-between gap-2 text-xs">
        <div>
          {onOpenExecution && (
            <button
              type="button"
              onClick={() => onOpenExecution(task)}
              className="text-xs font-semibold text-brand-600 hover:text-brand-800 transition py-1"
            >
              ⚡ Update Progress
            </button>
          )}
        </div>

        <div className="flex items-center space-x-3">
          {canManageTask && (
            <Link
              to={`/tasks/${task.id}/edit`}
              className="text-gray-500 hover:text-gray-800 font-medium transition text-xs"
            >
              Edit
            </Link>
          )}
          <Link
            to={`/tasks/${task.id}`}
            className="text-brand-600 hover:text-brand-800 font-semibold transition text-xs"
          >
            Details →
          </Link>
        </div>
      </div>
    </div>
  );
}
