import React from 'react';
import {
  JOB_STATUSES,
  EMPLOYMENT_TYPES,
  EMPLOYMENT_TYPE_LABELS,
  getJobStatusLabel,
} from '../../services/jobService';

/**
 * JobFilters Component
 * Allows filtering jobs by backend-supported criteria (status, employmentType).
 */
export default function JobFilters({
  selectedStatus,
  selectedEmploymentType,
  onStatusChange,
  onEmploymentTypeChange,
  onReset,
}) {
  const hasActiveFilters = selectedStatus !== 'ALL' || selectedEmploymentType !== 'ALL';

  return (
    <div className="bg-white rounded-xl border border-gray-200 p-4 shadow-2xs flex flex-wrap items-center justify-between gap-4">
      <div className="flex flex-wrap items-center gap-3">
        {/* Status Filter */}
        <div className="flex items-center space-x-2">
          <label htmlFor="filter-status" className="text-xs font-semibold text-gray-600">
            Status:
          </label>
          <select
            id="filter-status"
            value={selectedStatus}
            onChange={(e) => onStatusChange(e.target.value)}
            className="text-xs px-3 py-1.5 rounded-lg border border-gray-300 bg-white text-gray-800 focus:ring-2 focus:ring-brand-500 focus:border-brand-500 focus:outline-none"
          >
            <option value="ALL">All Statuses</option>
            {Object.values(JOB_STATUSES).map((status) => (
              <option key={status} value={status}>
                {getJobStatusLabel(status)}
              </option>
            ))}
          </select>
        </div>

        {/* Employment Type Filter */}
        <div className="flex items-center space-x-2">
          <label htmlFor="filter-type" className="text-xs font-semibold text-gray-600">
            Type:
          </label>
          <select
            id="filter-type"
            value={selectedEmploymentType}
            onChange={(e) => onEmploymentTypeChange(e.target.value)}
            className="text-xs px-3 py-1.5 rounded-lg border border-gray-300 bg-white text-gray-800 focus:ring-2 focus:ring-brand-500 focus:border-brand-500 focus:outline-none"
          >
            <option value="ALL">All Types</option>
            {Object.entries(EMPLOYMENT_TYPES).map(([key, val]) => (
              <option key={key} value={val}>
                {EMPLOYMENT_TYPE_LABELS[val] || val}
              </option>
            ))}
          </select>
        </div>
      </div>

      {hasActiveFilters && (
        <button
          type="button"
          onClick={onReset}
          className="text-xs text-brand-600 hover:text-brand-800 font-medium transition flex items-center space-x-1 rounded focus:outline-none focus:ring-2 focus:ring-brand-500"
        >
          <span aria-hidden="true">✕</span>
          <span>Clear Filters</span>
        </button>
      )}
    </div>
  );
}
