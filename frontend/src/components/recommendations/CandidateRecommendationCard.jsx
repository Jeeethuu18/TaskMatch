import React from 'react';
import RecommendationScoreBadge from './RecommendationScoreBadge';

/**
 * CandidateRecommendationCard Component
 * Displays candidate recommendation details with ranking, score, match metrics, and rationale.
 * Supports standard recommendation items and experimental KNN recommendation items.
 */
export default function CandidateRecommendationCard({
  candidate,
  isKnn = false,
  onRecordFeedback,
  className = '',
}) {
  const rank = candidate.rank || 1;
  const candidateId = isKnn ? candidate.candidateId : (candidate.subjectId || candidate.candidateId || candidate.id);
  const rawName = candidate.subjectName || candidate.candidateName || candidate.fullName || candidate.name;
  const hasValidName = Boolean(
    rawName &&
    typeof rawName === 'string' &&
    rawName.trim().length > 0 &&
    !rawName.trim().toLowerCase().startsWith('candidate #')
  );
  const primaryName = hasValidName ? rawName.trim() : `Candidate #${candidateId}`;
  const secondaryIdentifier = hasValidName ? `Candidate #${candidateId}` : null;
  const title = candidate.subjectTitle || candidate.title;
  const score = isKnn ? candidate.similarityScore : candidate.score;
  const explanation = candidate.explanation || candidate.featureSummary;

  return (
    <div
      className={`bg-white rounded-2xl border border-gray-200 p-5 shadow-xs hover:border-brand-300 transition flex flex-col justify-between ${className}`}
    >
      <div>
        {/* Top Header: Rank & Score */}
        <div className="flex flex-wrap sm:flex-nowrap items-start justify-between gap-3 mb-3">
          <div className="flex items-start sm:items-center gap-2.5 flex-1 min-w-0">
            <span className="w-7 h-7 rounded-xl bg-brand-50 text-brand-700 border border-brand-200 font-bold text-xs flex items-center justify-center shrink-0">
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
                <p className="text-2xs text-gray-600 break-words">{title}</p>
              )}
            </div>
          </div>

          <RecommendationScoreBadge score={score} showBar={true} className="shrink-0" />
        </div>

        {/* Explanation / Feature Summary */}
        {explanation && (
          <div className="p-3 bg-gray-50 rounded-xl border border-gray-100 text-xs text-gray-600 mb-3 leading-relaxed">
            <span className="font-semibold text-gray-700 block mb-0.5 text-2xs uppercase tracking-wider">
              {isKnn ? 'KNN Feature Alignment' : 'Match Analysis'}
            </span>
            {explanation}
          </div>
        )}

        {/* 5D Feature Vector Breakdown for KNN */}
        {isKnn && (
          <div className="grid grid-cols-2 sm:grid-cols-3 gap-2 p-2.5 bg-brand-50/50 rounded-xl border border-brand-100/50 mb-3 text-3xs text-gray-600">
            {candidate.skillCoverage != null && (
              <div>
                <span className="text-gray-600 block">Skill Coverage:</span>
                <span className="font-semibold text-gray-800">
                  {Math.round(candidate.skillCoverage * 100)}%
                </span>
              </div>
            )}
            {candidate.skillProficiency != null && (
              <div>
                <span className="text-gray-600 block">Proficiency:</span>
                <span className="font-semibold text-gray-800">
                  {Math.round(candidate.skillProficiency * 100)}%
                </span>
              </div>
            )}
            {candidate.experienceAlignment != null && (
              <div>
                <span className="text-gray-600 block">Experience:</span>
                <span className="font-semibold text-gray-800">
                  {Math.round(candidate.experienceAlignment * 100)}%
                </span>
              </div>
            )}
            {candidate.locationAlignment != null && (
              <div>
                <span className="text-gray-600 block">Location:</span>
                <span className="font-semibold text-gray-800">
                  {Math.round(candidate.locationAlignment * 100)}%
                </span>
              </div>
            )}
            {candidate.keywordAlignment != null && (
              <div>
                <span className="text-gray-600 block">Keywords:</span>
                <span className="font-semibold text-gray-800">
                  {Math.round(candidate.keywordAlignment * 100)}%
                </span>
              </div>
            )}
          </div>
        )}
      </div>

      {/* Action Footer */}
      {onRecordFeedback && (
        <div className="pt-3 border-t border-gray-100 flex items-center justify-between text-2xs">
          <span className="text-gray-600">ID: {candidateId}</span>
          <button
            type="button"
            onClick={() => onRecordFeedback(candidate)}
            className="text-brand-600 hover:text-brand-800 font-semibold transition flex items-center gap-1"
          >
            <span>💬 Review & Feedback</span>
          </button>
        </div>
      )}
    </div>
  );
}
