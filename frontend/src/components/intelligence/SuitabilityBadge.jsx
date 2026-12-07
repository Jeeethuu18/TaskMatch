import React from 'react';
import {
  SUITABILITY_STATUSES,
  getSuitabilityBadgeClass,
} from '../../services/workforceIntelligenceService';

export default function SuitabilityBadge({ status, className = '' }) {
  if (!status) return null;

  const badgeClass = getSuitabilityBadgeClass(status);

  let label = status;
  switch (status) {
    case SUITABILITY_STATUSES.SUITABLE:
      label = 'Suitable';
      break;
    case SUITABILITY_STATUSES.CAPACITY_CONSTRAINED:
      label = 'Capacity Constrained';
      break;
    case SUITABILITY_STATUSES.SKILL_DEFICIENT:
      label = 'Skill Deficient';
      break;
    case SUITABILITY_STATUSES.ALREADY_ASSIGNED:
      label = 'Already Assigned';
      break;
    case SUITABILITY_STATUSES.UNSUITABLE:
      label = 'Unsuitable';
      break;
    default:
      label = status;
  }

  return (
    <span
      className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold border ${badgeClass} ${className}`}
    >
      {label}
    </span>
  );
}
