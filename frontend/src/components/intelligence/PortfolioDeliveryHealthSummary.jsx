import React from 'react';

/**
 * PortfolioDeliveryHealthSummary Component
 * Displays executive-level workforce delivery health metrics and risk distribution.
 */
export default function PortfolioDeliveryHealthSummary({ summary, className = '' }) {
  if (!summary) return null;

  const healthScore = Math.round((summary.healthIndexScore || 0) * 10) / 10;

  let healthColor = 'text-emerald-700 bg-emerald-50 border-emerald-200';
  if (healthScore < 50) {
    healthColor = 'text-rose-700 bg-rose-50 border-rose-200';
  } else if (healthScore < 75) {
    healthColor = 'text-amber-700 bg-amber-50 border-amber-200';
  }

  return (
    <div className={`bg-white rounded-2xl border border-gray-200 p-6 shadow-xs ${className}`}>
      <div className="flex flex-wrap items-center justify-between gap-4 pb-4 border-b border-gray-100">
        <div>
          <h3 className="text-base font-bold text-gray-900">
            Workforce Portfolio Delivery Health
          </h3>
          <p className="text-xs text-gray-500 mt-0.5">
            Real-time delivery risk assessment across all active tasks
          </p>
        </div>

        <div className={`px-3 py-1.5 rounded-xl border text-center ${healthColor}`}>
          <div className="text-2xs font-semibold uppercase tracking-wider">Health Index</div>
          <div className="text-lg font-black">{healthScore}%</div>
        </div>
      </div>

      {/* Risk Distribution Meters */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 mt-4 text-xs">
        <div className="p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-900">
          <div className="flex items-center justify-between mb-1">
            <span className="text-2xs font-bold uppercase tracking-wider text-rose-700">Critical</span>
            <span className="text-xs">🔴</span>
          </div>
          <div className="text-xl font-bold">{summary.criticalRiskTasksCount || 0}</div>
          <div className="text-3xs text-rose-600 mt-0.5">Immediate intervention required</div>
        </div>

        <div className="p-3.5 rounded-xl bg-amber-50 border border-amber-200 text-amber-900">
          <div className="flex items-center justify-between mb-1">
            <span className="text-2xs font-bold uppercase tracking-wider text-amber-700">High Risk</span>
            <span className="text-xs">🟠</span>
          </div>
          <div className="text-xl font-bold">{summary.highRiskTasksCount || 0}</div>
          <div className="text-3xs text-amber-600 mt-0.5">Mitigation action recommended</div>
        </div>

        <div className="p-3.5 rounded-xl bg-yellow-50 border border-yellow-200 text-yellow-900">
          <div className="flex items-center justify-between mb-1">
            <span className="text-2xs font-bold uppercase tracking-wider text-yellow-700">Medium Risk</span>
            <span className="text-xs">🟡</span>
          </div>
          <div className="text-xl font-bold">{summary.mediumRiskTasksCount || 0}</div>
          <div className="text-3xs text-yellow-700 mt-0.5">Monitor progress closely</div>
        </div>

        <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-900">
          <div className="flex items-center justify-between mb-1">
            <span className="text-2xs font-bold uppercase tracking-wider text-emerald-700">Low Risk</span>
            <span className="text-xs">🟢</span>
          </div>
          <div className="text-xl font-bold">{summary.lowRiskTasksCount || 0}</div>
          <div className="text-3xs text-emerald-700 mt-0.5">Delivery on schedule</div>
        </div>
      </div>

      {/* Operational Vulnerabilities Breakdown */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 mt-4 pt-4 border-t border-gray-100 text-2xs">
        <div className="p-2.5 rounded-lg bg-gray-50 border border-gray-100">
          <span className="text-gray-600 block">Total Active Tasks</span>
          <span className="text-sm font-bold text-gray-800">{summary.totalActiveTasks || 0}</span>
        </div>

        <div className="p-2.5 rounded-lg bg-gray-50 border border-gray-100">
          <span className="text-gray-600 block">Overdue Tasks</span>
          <span className={`text-sm font-bold ${(summary.overdueTasksCount || 0) > 0 ? 'text-rose-600' : 'text-gray-800'}`}>
            {summary.overdueTasksCount || 0}
          </span>
        </div>

        <div className="p-2.5 rounded-lg bg-gray-50 border border-gray-100">
          <span className="text-gray-600 block">Unassigned At-Risk</span>
          <span className={`text-sm font-bold ${(summary.unassignedAtRiskTasksCount || 0) > 0 ? 'text-amber-600' : 'text-gray-800'}`}>
            {summary.unassignedAtRiskTasksCount || 0}
          </span>
        </div>

        <div className="p-2.5 rounded-lg bg-gray-50 border border-gray-100">
          <span className="text-gray-600 block">Overloaded Assignees</span>
          <span className={`text-sm font-bold ${(summary.overloadedAssigneeTasksCount || 0) > 0 ? 'text-rose-600' : 'text-gray-800'}`}>
            {summary.overloadedAssigneeTasksCount || 0}
          </span>
        </div>
      </div>
    </div>
  );
}
