import React from 'react';

/**
 * Reusable EmptyState Component
 * Displays helpful placeholders when no records or data are available.
 */
export default function EmptyState({
  title = 'No records found',
  message = 'There is currently no information available in this section.',
  action,
  icon,
  className = '',
}) {
  return (
    <div
      className={`py-12 px-4 rounded-xl border border-dashed border-gray-300 bg-white text-center flex flex-col items-center justify-center ${className}`}
    >
      <div className="w-12 h-12 rounded-xl bg-gray-50 flex items-center justify-center text-gray-600 mb-3 border border-gray-100">
        {icon || (
          <svg className="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
            <path
              strokeLinecap="round"
              strokeLinejoin="round"
              strokeWidth="1.5"
              d="M20 13V6a2 2 0 00-2-2H6a2 2 0 00-2 2v7m16 0v5a2 2 0 01-2 2H6a2 2 0 01-2-2v-5m16 0h-2.586a1 1 0 00-.707.293l-2.414 2.414a1 1 0 01-.707.293h-3.172a1 1 0 01-.707-.293l-2.414-2.414A1 1 0 006.586 13H4"
            />
          </svg>
        )}
      </div>

      <h3 className="text-sm font-semibold text-gray-900">{title}</h3>
      <p className="mt-1 text-xs text-gray-500 max-w-sm">{message}</p>

      {action && <div className="mt-4">{action}</div>}
    </div>
  );
}
