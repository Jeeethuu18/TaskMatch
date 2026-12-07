import React from 'react';
import {
  RECOMMENDATION_READINESS_STATUSES,
  getReadinessStatusBadgeClass,
} from '../../services/recommendationService';
import { formatDateTime } from '../../utils/formatters';

/**
 * ReadinessCard Component
 * Displays AI recommendation governance and production readiness evaluation.
 */
export default function ReadinessCard({ readiness, className = '' }) {
  if (!readiness) return null;

  const isReady = readiness.readinessStatus === RECOMMENDATION_READINESS_STATUSES.READY;
  const badgeClass = getReadinessStatusBadgeClass(readiness.readinessStatus);
  const overlapPct = Math.round((readiness.topKOverlapRate || 0) * 100);

  return (
    <div className={`bg-white rounded-2xl border border-gray-200 p-6 shadow-xs ${className}`}>
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-4 pb-4 border-b border-gray-100">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="text-base font-bold text-gray-900">
              Strategy Readiness Evaluation: {readiness.strategyName}
            </h2>
            <span
              className={`px-2.5 py-0.5 rounded-full text-xs font-bold border ${badgeClass}`}
            >
              {readiness.readinessStatus}
            </span>
          </div>
          <p className="text-xs text-gray-600 mt-1">
            Production baseline: <span className="font-semibold text-gray-700">{readiness.currentProductionStrategy}</span>
          </p>
        </div>

        {readiness.evaluatedAt && (
          <span className="text-2xs text-gray-600">
            Evaluated: {formatDateTime(readiness.evaluatedAt)}
          </span>
        )}
      </div>

      {/* Decision Summary */}
      <div className="mt-4 p-4 rounded-xl bg-gray-50 border border-gray-200 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <span className="text-2xs font-bold uppercase tracking-wider text-gray-600 block">
            Governance Decision
          </span>
          <span className="text-sm font-bold text-gray-900">
            {readiness.decision}
          </span>
        </div>
        <div className="text-2xs text-gray-600 sm:text-right">
          <div>Top Candidate Agreement: {readiness.topCandidateAgreement ? '✅ Yes' : '❌ No'}</div>
          <div>Avg Absolute Rank Diff: {Math.round((readiness.averageAbsoluteRankDifference || 0) * 10) / 10}</div>
        </div>
      </div>

      {/* Metrics Grid */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 mt-4 text-xs">
        <div className="p-3 rounded-xl bg-gray-50 border border-gray-100">
          <span className="text-2xs text-gray-600 block">Sample Size</span>
          <span className="text-sm font-bold text-gray-800">
            {readiness.evaluationSampleSize} candidates
          </span>
        </div>

        <div className="p-3 rounded-xl bg-gray-50 border border-gray-100">
          <span className="text-2xs text-gray-600 block">Top-K Evaluated</span>
          <span className="text-sm font-bold text-gray-800">
            K = {readiness.topK}
          </span>
        </div>

        <div className="p-3 rounded-xl bg-gray-50 border border-gray-100">
          <span className="text-2xs text-gray-600 block">Top-K Overlap</span>
          <span className="text-sm font-bold text-gray-800">
            {readiness.topKOverlap} ({overlapPct}%)
          </span>
        </div>

        <div className="p-3 rounded-xl bg-gray-50 border border-gray-100">
          <span className="text-2xs text-gray-600 block">Feedback Sample</span>
          <span className="text-sm font-bold text-gray-800">
            {readiness.feedbackSampleSize} records
          </span>
        </div>
      </div>

      {/* Readiness Criteria Checklist */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4 mt-5 pt-4 border-t border-gray-100 text-xs">
        {/* Passed Criteria */}
        <div>
          <h3 className="font-bold text-emerald-800 mb-2 flex items-center gap-1.5 text-xs">
            <span><span aria-hidden="true">✅ </span>Passed Governance Criteria</span>
            <span className="px-1.5 py-0.2 rounded-full bg-emerald-100 text-emerald-700 text-3xs font-semibold">
              {readiness.passedCriteria?.length || 0}
            </span>
          </h3>
          {readiness.passedCriteria && readiness.passedCriteria.length > 0 ? (
            <ul className="space-y-1.5">
              {readiness.passedCriteria.map((criterion, idx) => (
                <li
                  key={idx}
                  className="p-2 rounded-lg bg-emerald-50/50 border border-emerald-100 text-emerald-900 text-2xs flex items-center gap-2"
                >
                  <span className="text-emerald-600 font-bold" aria-hidden="true">✓</span>
                  <span>{criterion}</span>
                </li>
              ))}
            </ul>
          ) : (
            <p className="text-2xs text-gray-600 italic">No passed criteria reported.</p>
          )}
        </div>

        {/* Failed Criteria */}
        <div>
          <h3 className="font-bold text-rose-800 mb-2 flex items-center gap-1.5 text-xs">
            <span><span aria-hidden="true">⚠️ </span>Failed / Unmet Criteria</span>
            <span className="px-1.5 py-0.2 rounded-full bg-rose-100 text-rose-700 text-3xs font-semibold">
              {readiness.failedCriteria?.length || 0}
            </span>
          </h3>
          {readiness.failedCriteria && readiness.failedCriteria.length > 0 ? (
            <ul className="space-y-1.5">
              {readiness.failedCriteria.map((criterion, idx) => (
                <li
                  key={idx}
                  className="p-2 rounded-lg bg-rose-50/50 border border-rose-100 text-rose-900 text-2xs flex items-center gap-2"
                >
                  <span className="text-rose-600 font-bold" aria-hidden="true">✗</span>
                  <span>{criterion}</span>
                </li>
              ))}
            </ul>
          ) : (
            <p className="text-2xs text-gray-600 italic">All evaluated criteria passed!</p>
          )}
        </div>
      </div>
    </div>
  );
}
