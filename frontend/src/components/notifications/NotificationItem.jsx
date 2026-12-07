import React from 'react';
import { formatDateTime } from '../../utils/formatters';
import {
  getNotificationTypeLabel,
  getNotificationTypeBadgeClass,
  NOTIFICATION_TYPES,
} from '../../services/notificationService';

function renderTypeIcon(type) {
  switch (type) {
    case NOTIFICATION_TYPES.TASK_ASSIGNED:
      return (
        <svg className="w-5 h-5 text-blue-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
          <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2m-3 7h3m-3 4h3m-6-4h.01M9 16h.01" />
        </svg>
      );
    case NOTIFICATION_TYPES.TASK_STATUS_CHANGED:
      return (
        <svg className="w-5 h-5 text-indigo-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
          <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M4 4v5h.582m15.356 2A8.001 8.001 0 004.582 9m0 0H9m11 11v-5h-.581m0 0a8.003 8.003 0 01-15.357-2m15.357 2H15" />
        </svg>
      );
    case NOTIFICATION_TYPES.PROJECT_MEMBERSHIP_CHANGED:
      return (
        <svg className="w-5 h-5 text-purple-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
          <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M17 20h5v-2a3 3 0 00-5.356-1.857M17 20H7m10 0v-2c0-.656-.126-1.283-.356-1.857M7 20H2v-2a3 3 0 015.356-1.857M7 20v-2c0-.656.126-1.283.356-1.857m0 0a5.002 5.002 0 019.288 0M15 7a3 3 0 11-6 0 3 3 0 016 0zm6 3a2 2 0 11-4 0 2 2 0 014 0zM7 10a2 2 0 11-4 0 2 2 0 014 0z" />
        </svg>
      );
    case NOTIFICATION_TYPES.APPLICATION_STATUS_CHANGED:
      return (
        <svg className="w-5 h-5 text-emerald-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
          <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M9 12l2 2 4-4m6 2a9 9 0 11-18 0 9 9 0 0118 0z" />
        </svg>
      );
    case NOTIFICATION_TYPES.TEAM_SELECTED:
      return (
        <svg className="w-5 h-5 text-amber-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
          <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M11.049 2.927c.3-.921 1.603-.921 1.902 0l1.519 4.674a1 1 0 00.95.69h4.915c.969 0 1.371 1.24.588 1.81l-3.976 2.888a1 1 0 00-.363 1.118l1.518 4.674c.3.922-.755 1.688-1.538 1.118l-3.976-2.888a1 1 0 00-1.176 0l-3.976 2.888c-.783.57-1.838-.197-1.538-1.118l1.518-4.674a1 1 0 00-.363-1.118l-3.976-2.888c-.784-.57-.38-1.81.588-1.81h4.914a1 1 0 00.951-.69l1.519-4.674z" />
        </svg>
      );
    default:
      return (
        <svg className="w-5 h-5 text-gray-500" fill="none" stroke="currentColor" viewBox="0 0 24 24">
          <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M15 17h5l-1.405-1.405A2.032 2.032 0 0118 14.158V11a6.002 6.002 0 00-4-5.659V5a2 2 0 10-4 0v.341C7.67 6.165 6 8.388 6 11v3.159c0 .538-.214 1.055-.595 1.436L4 17h5m6 0v1a3 3 0 11-6 0v-1m6 0H9" />
        </svg>
      );
  }
}

/**
 * NotificationItem Component
 * Renders an operational notification card with status indicators and action controls.
 */
export default function NotificationItem({ notification, onMarkAsRead, isMarking = false }) {
  const isUnread = !notification.read;

  return (
    <div
      className={`p-4 sm:p-5 rounded-xl border transition ${
        isUnread
          ? 'bg-white border-brand-200 shadow-xs hover:border-brand-300'
          : 'bg-gray-50/60 border-gray-200 hover:bg-gray-50'
      }`}
    >
      <div className="flex items-start justify-between gap-4">
        {/* Left: Icon & Main Content */}
        <div className="flex items-start space-x-3.5 min-w-0">
          <div className="p-2 rounded-lg bg-gray-100 flex-shrink-0 mt-0.5" aria-hidden="true">
            {renderTypeIcon(notification.type)}
          </div>

          <div className="min-w-0">
            <div className="flex flex-wrap items-center gap-2 mb-1">
              <span
                className={`text-2xs font-semibold px-2 py-0.5 rounded-full border ${getNotificationTypeBadgeClass(
                  notification.type
                )}`}
              >
                {getNotificationTypeLabel(notification.type)}
              </span>

              {isUnread ? (
                <span className="inline-flex items-center text-2xs font-bold px-2 py-0.5 rounded-full bg-brand-50 text-brand-700 border border-brand-200">
                  <span className="w-1.5 h-1.5 rounded-full bg-brand-600 mr-1.5 animate-pulse" aria-hidden="true" />
                  Unread
                </span>
              ) : (
                <span className="text-2xs font-medium text-gray-600">
                  Read
                </span>
              )}

              <span className="text-2xs text-gray-600">
                {formatDateTime(notification.createdAt)}
              </span>
            </div>

            <h2
              className={`text-sm font-semibold truncate ${
                isUnread ? 'text-gray-900' : 'text-gray-700'
              }`}
            >
              {notification.title}
            </h2>

            <p className="mt-1 text-xs text-gray-600 whitespace-pre-line leading-relaxed">
              {notification.message}
            </p>
          </div>
        </div>

        {/* Right: Actions */}
        <div className="flex items-center space-x-2 flex-shrink-0">
          {isUnread && onMarkAsRead && (
            <button
              type="button"
              disabled={isMarking}
              onClick={() => onMarkAsRead(notification.id)}
              className="text-xs font-medium text-brand-600 hover:text-brand-800 bg-brand-50 hover:bg-brand-100 border border-brand-200 rounded-lg px-3 py-1.5 transition disabled:opacity-50"
              title="Mark this notification as read"
            >
              {isMarking ? 'Updating...' : 'Mark as read'}
            </button>
          )}
        </div>
      </div>
    </div>
  );
}
