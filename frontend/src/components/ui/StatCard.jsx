import React from 'react';

/**
 * Reusable StatCard Component
 * Displays operational metric cards across all platform dashboards.
 */
export default function StatCard({
  title,
  value,
  description,
  icon,
  badge,
  badgeType = 'neutral',
  isLoading = false,
  className = '',
}) {
  const badgeStyles = {
    neutral: 'bg-gray-100 text-gray-700 border-gray-200',
    success: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    info: 'bg-blue-50 text-brand-700 border-blue-200',
    warning: 'bg-amber-50 text-amber-700 border-amber-200',
    danger: 'bg-rose-50 text-rose-700 border-rose-200',
  };

  return (
    <div
      className={`min-w-0 bg-white rounded-xl border border-gray-200 p-5 shadow-sm transition hover:shadow-md ${className}`}
    >
      <div className="flex items-center justify-between gap-2">
        <span className="text-xs font-semibold text-gray-500 uppercase tracking-wider truncate">
          {title}
        </span>
        {icon && (
          <div className="w-8 h-8 rounded-lg bg-gray-50 flex items-center justify-center text-gray-600 border border-gray-100 flex-shrink-0">
            {icon}
          </div>
        )}
      </div>

      <div className="mt-3">
        {isLoading ? (
          <div className="h-8 w-24 bg-gray-200 animate-pulse rounded my-1" />
        ) : (
          <div className="flex flex-wrap items-baseline gap-2">
            <span className="text-xl sm:text-2xl font-bold tracking-tight text-gray-900 break-words">{value}</span>
            {badge && (
              <span
                className={`text-2xs font-semibold px-2 py-0.5 rounded-full border ${
                  badgeStyles[badgeType] || badgeStyles.neutral
                }`}
              >
                {badge}
              </span>
            )}
          </div>
        )}

        {description && (
          <p className="mt-1 text-xs text-gray-500 truncate">{description}</p>
        )}
      </div>
    </div>
  );
}
