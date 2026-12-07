import React from 'react';

/**
 * RecommendationScoreBadge Component
 * Displays match score percentage with intuitive color scale.
 * Note: score can be 0.0 to 1.0 (from standard engine) or 0 to 100 (from KNN engine).
 */
export default function RecommendationScoreBadge({ score, showBar = false, className = '' }) {
  if (score == null || isNaN(score)) {
    return <span className="text-2xs text-gray-600">N/A</span>;
  }

  // Normalize score: if score <= 1.0, treat as ratio (0.85 -> 85%), otherwise treat as 0-100
  const normalized = score <= 1.0 ? score * 100 : score;
  const rounded = Math.round(normalized * 10) / 10;

  let colorClass = 'text-emerald-700 bg-emerald-50 border-emerald-200';
  let barColorClass = 'bg-emerald-500';

  if (rounded < 50) {
    colorClass = 'text-rose-700 bg-rose-50 border-rose-200';
    barColorClass = 'bg-rose-500';
  } else if (rounded < 75) {
    colorClass = 'text-amber-700 bg-amber-50 border-amber-200';
    barColorClass = 'bg-amber-500';
  } else if (rounded < 90) {
    colorClass = 'text-blue-700 bg-blue-50 border-blue-200';
    barColorClass = 'bg-blue-500';
  }

  return (
    <div className={`inline-flex flex-col items-start gap-1 ${className}`}>
      <span
        className={`inline-flex items-center px-2 py-0.5 rounded-full text-xs font-bold border ${colorClass}`}
      >
        {rounded}% Match
      </span>
      {showBar && (
        <div className="w-20 bg-gray-100 rounded-full h-1.5 overflow-hidden">
          <div
            className={`h-1.5 rounded-full ${barColorClass}`}
            style={{ width: `${Math.min(100, Math.max(0, rounded))}%` }}
          />
        </div>
      )}
    </div>
  );
}
