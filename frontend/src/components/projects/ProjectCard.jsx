import React from 'react';
import { Link } from 'react-router-dom';
import ProjectStatusBadge from './ProjectStatusBadge';
import ProjectMembershipRoleBadge from './ProjectMembershipRoleBadge';
import { formatDate } from '../../utils/formatters';
import { useAuth } from '../../context/AuthContext';

/**
 * ProjectCard Component
 * Displays summary card for a project.
 * Supports both directory views (all projects) and employee enrolled project views.
 */
export default function ProjectCard({ project, membershipRole }) {
  const { user } = useAuth();
  const canManage = user?.role === 'HR' || user?.role === 'MANAGER' || user?.role === 'ADMIN';

  // Support both ProjectResponse (id) and ProjectMembershipResponse (projectId)
  const projectId = project.projectId || project.id;
  const projectName = project.projectName || project.name;

  const descriptionSnippet =
    project.description && project.description.length > 120
      ? `${project.description.slice(0, 120)}...`
      : project.description || 'No project description provided.';

  return (
    <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-2xs hover:shadow-sm hover:border-gray-300 transition flex flex-col justify-between">
      <div>
        {/* Header: Title and Status */}
        <div className="flex items-start justify-between gap-3 mb-2">
          <div>
            <h3 className="text-base font-bold text-gray-900 group">
              <Link
                to={`/projects/${projectId}`}
                className="hover:text-brand-600 transition"
              >
                {projectName}
              </Link>
            </h3>
            <span className="text-2xs text-gray-600 font-mono">Project #{projectId}</span>
          </div>
          {project.status && <ProjectStatusBadge status={project.status} />}
        </div>

        {/* Membership or Manager chips */}
        <div className="flex flex-wrap items-center gap-2 my-3 text-xs text-gray-600">
          {membershipRole && (
            <ProjectMembershipRoleBadge role={membershipRole} />
          )}

          {project.managerEmail ? (
            <span className="inline-flex items-center px-2 py-0.5 rounded-md bg-gray-100 text-gray-700 font-medium text-2xs truncate max-w-[200px]" title={project.managerEmail}>
              👤 {project.managerEmail}
            </span>
          ) : project.managerId ? (
            <span className="inline-flex items-center px-2 py-0.5 rounded-md bg-gray-100 text-gray-700 font-medium text-2xs">
              👤 Manager #{project.managerId}
            </span>
          ) : null}

          {project.startDate && (
            <span className="inline-flex items-center px-2 py-0.5 rounded-md bg-gray-50 text-gray-600 border border-gray-200 text-2xs">
              🗓️ Start: {formatDate(project.startDate)}
            </span>
          )}

          {project.targetEndDate && (
            <span className="inline-flex items-center px-2 py-0.5 rounded-md bg-gray-50 text-gray-600 border border-gray-200 text-2xs">
              🎯 Due: {formatDate(project.targetEndDate)}
            </span>
          )}
        </div>

        {/* Description */}
        <p className="text-xs text-gray-600 leading-relaxed line-clamp-3 mb-4">
          {descriptionSnippet}
        </p>
      </div>

      {/* Footer */}
      <div className="pt-4 border-t border-gray-100 flex items-center justify-between text-xs">
        <span className="text-2xs text-gray-600">
          {project.createdAt ? `Created ${formatDate(project.createdAt)}` : ''}
        </span>

        <div className="flex items-center space-x-3">
          {canManage && (
            <Link
              to={`/projects/${projectId}/edit`}
              className="text-gray-500 hover:text-gray-800 font-medium transition"
            >
              Edit
            </Link>
          )}
          <Link
            to={`/projects/${projectId}`}
            className="text-brand-600 hover:text-brand-800 font-semibold transition"
          >
            Project Details →
          </Link>
        </div>
      </div>
    </div>
  );
}
