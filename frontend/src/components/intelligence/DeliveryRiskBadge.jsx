import React from 'react';
import {
  DELIVERY_RISK_LEVELS,
  getDeliveryRiskBadgeClass,
} from '../../services/workforceIntelligenceService';

export default function DeliveryRiskBadge({ level, className = '' }) {
  if (!level) return null;

  const badgeClass = getDeliveryRiskBadgeClass(level);

  let icon = '🟢';
  if (level === DELIVERY_RISK_LEVELS.CRITICAL) icon = '🔴';
  else if (level === DELIVERY_RISK_LEVELS.HIGH) icon = '🟠';
  else if (level === DELIVERY_RISK_LEVELS.MEDIUM) icon = '🟡';

  return (
    <span
      className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-semibold border ${badgeClass} ${className}`}
    >
      <span className="text-2xs">{icon}</span>
      <span>{level} Risk</span>
    </span>
  );
}
