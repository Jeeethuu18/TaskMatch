import React from 'react';
import RecommendationScoreBadge from './RecommendationScoreBadge';
import Button from '../Button';

/**
 * EmployeeRecommendationCard Component
 * Displays ranked employee recommendations for a task with one-click assignment.
 */
export default function EmployeeRecommendationCard({
  employee,
  onAssign,
  isAssigning = false,
  isAlreadyAssigned = false,
  onRecordFeedback,
  className = '',
}) {
  const rank = employee.rank || 1;
  const employeeId = employee.subjectId || employee.employeeId || employee.id;
  const rawName = employee.subjectName || employee.employeeName || employee.fullName || employee.name;
  const hasValidName = Boolean(
    rawName &&
    typeof rawName === 'string' &&
    rawName.trim().length > 0 &&
    !rawName.trim().toLowerCase().startsWith('employee #')
  );
  const primaryName = hasValidName ? rawName.trim() : `Employee #${employeeId}`;
  const secondaryIdentifier = hasValidName ? `Employee #${employeeId}` : null;
  const title = employee.subjectTitle || employee.title;
  const score = employee.score;
  const explanation = employee.explanation;

  return (
    <div
      className={`bg-white rounded-2xl border border-gray-200 p-5 shadow-xs hover:border-brand-300 transition flex flex-col justify-between ${className}`}
    >
      <div>
        {/* Top Header: Rank & Score */}
        <div className="flex flex-wrap sm:flex-nowrap items-start justify-between gap-3 mb-3">
          <div className="flex items-start sm:items-center gap-2.5 flex-1 min-w-0">
            <span className="w-7 h-7 rounded-xl bg-purple-50 text-purple-700 border border-purple-200 font-bold text-xs flex items-center justify-center shrink-0">
              #{rank}
            </span>
            <div className="min-w-0 flex-1">
              <h3 className="text-sm font-bold text-gray-900 leading-snug break-all">
                {primaryName}
              </h3>
              {secondaryIdentifier && (
                <p className="text-2xs text-gray-600 font-medium">{secondaryIdentifier}</p>
              )}
              {title && (
                <p className="text-2xs text-gray-600 font-medium break-words">{title}</p>
              )}
            </div>
          </div>

          <RecommendationScoreBadge score={score} showBar={true} className="shrink-0" />
        </div>

        {/* Explanation / Rationale */}
        {explanation && (
          <div className="p-3 bg-gray-50 rounded-xl border border-gray-100 text-xs text-gray-600 mb-3 leading-relaxed">
            <span className="font-semibold text-gray-700 block mb-0.5 text-2xs uppercase tracking-wider">
              Workforce Match Rationale
            </span>
            {explanation}
          </div>
        )}
      </div>

      {/* Action Footer */}
      <div className="pt-3 border-t border-gray-100 flex flex-wrap items-center justify-between gap-2">
        <span className="text-2xs text-gray-600">Employee ID: {employeeId}</span>

        <div className="flex items-center gap-2">
          {onRecordFeedback && (
            <button
              type="button"
              onClick={() => onRecordFeedback(employee)}
              className="text-2xs text-gray-500 hover:text-gray-700 font-medium transition"
            >
              Feedback
            </button>
          )}

          {onAssign && (
            <Button
              type="button"
              variant={isAlreadyAssigned ? 'outline' : 'primary'}
              size="sm"
              onClick={() => onAssign(employeeId)}
              disabled={isAssigning || isAlreadyAssigned}
              isLoading={isAssigning}
              className={isAlreadyAssigned ? 'text-gray-600 border-gray-200 cursor-not-allowed' : ''}
            >
              {isAlreadyAssigned ? 'Assigned' : 'Assign to Task'}
            </Button>
          )}
        </div>
      </div>
    </div>
  );
}
