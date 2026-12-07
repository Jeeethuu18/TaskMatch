import React from 'react';
import { PROJECT_MEMBERSHIP_ROLES, getProjectMembershipRoleLabel } from '../../services/projectService';

/**
 * ProjectMembershipRoleBadge Component
 * Displays role badges for project members (LEAD, MEMBER, CONTRIBUTOR).
 */
export default function ProjectMembershipRoleBadge({ role, className = '' }) {
  const getBadgeStyle = (val) => {
    switch (val) {
      case PROJECT_MEMBERSHIP_ROLES.LEAD:
        return 'bg-purple-50 text-purple-700 border-purple-200';
      case PROJECT_MEMBERSHIP_ROLES.MEMBER:
        return 'bg-blue-50 text-blue-700 border-blue-200';
      case PROJECT_MEMBERSHIP_ROLES.CONTRIBUTOR:
        return 'bg-teal-50 text-teal-700 border-teal-200';
      default:
        return 'bg-gray-50 text-gray-700 border-gray-200';
    }
  };

  return (
    <span
      className={`inline-flex items-center px-2 py-0.5 rounded-md text-xs font-semibold border ${getBadgeStyle(
        role
      )} ${className}`}
    >
      {getProjectMembershipRoleLabel(role)}
    </span>
  );
}
