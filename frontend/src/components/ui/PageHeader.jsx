import React from 'react';

/**
 * Reusable PageHeader Component
 * Provides clean header hierarchy, title, description, and action slots for pages.
 */
export default function PageHeader({
  title,
  description,
  badge,
  badgeType = 'brand',
  actions,
  action,
  className = '',
}) {
  const headerActions = actions || action;
  const badgeColors = {
    brand: 'bg-brand-50 text-brand-700 border-brand-200',
    candidate: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    employee: 'bg-blue-50 text-brand-700 border-blue-200',
    hr: 'bg-purple-50 text-purple-700 border-purple-200',
    manager: 'bg-amber-50 text-amber-700 border-amber-200',
    admin: 'bg-rose-50 text-rose-700 border-rose-200',
  };

  return (
    <div
      className={`flex flex-col sm:flex-row sm:items-center sm:justify-between pb-6 border-b border-gray-200 gap-4 ${className}`}
    >
      <div>
        {badge && (
          <span
            className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold border mb-2 ${
              badgeColors[badgeType] || badgeColors.brand
            }`}
          >
            {badge}
          </span>
        )}
        <h1 className="text-2xl font-bold tracking-tight text-gray-900">{title}</h1>
        {description && (
          <p className="mt-1 text-sm text-gray-500 max-w-2xl">{description}</p>
        )}
      </div>

      {headerActions && <div className="flex items-center space-x-3">{headerActions}</div>}
    </div>
  );
}
