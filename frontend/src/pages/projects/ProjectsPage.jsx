import React, { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import EmptyState from '../../components/ui/EmptyState';
import Button from '../../components/Button';
import ProjectCard from '../../components/projects/ProjectCard';
import projectService, { PROJECT_STATUSES, getProjectStatusLabel } from '../../services/projectService';

/**
 * ProjectsPage Component (Stage 11.6)
 * Lists workforce projects for authenticated users.
 * For EMPLOYEE: shows enrolled projects from /api/projects/my.
 * For HR / MANAGER / ADMIN: shows directory of all projects from /api/projects with status filter.
 */
export default function ProjectsPage() {
  const { user } = useAuth();
  const isEmployee = user?.role === 'EMPLOYEE';
  const canCreate = user?.role === 'MANAGER' || user?.role === 'ADMIN';

  const [projects, setProjects] = useState([]);
  const [selectedStatus, setSelectedStatus] = useState('ALL');
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);

  const loadProjects = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      if (isEmployee) {
        // Enrolled projects for employee
        const data = await projectService.getMyProjects();
        setProjects(data);
      } else {
        // All projects with status filter
        const data = await projectService.getAllProjects({
          status: selectedStatus !== 'ALL' ? selectedStatus : undefined,
        });
        setProjects(data);
      }
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to load projects from server.';
      setError(msg);
    } finally {
      setIsLoading(false);
    }
  }, [isEmployee, selectedStatus]);

  useEffect(() => {
    loadProjects();
  }, [loadProjects]);

  return (
    <PageContainer>
      <PageHeader
        title={isEmployee ? 'My Enrolled Projects' : 'Workforce Projects'}
        description={
          isEmployee
            ? 'Review the workforce projects where you participate as an assigned team member or lead.'
            : 'Explore, manage, and coordinate operational workforce projects and milestone initiatives.'
        }
        action={
          canCreate && (
            <Link to="/projects/new">
              <Button variant="primary" size="md">
                + Create Project
              </Button>
            </Link>
          )
        }
      />

      {/* Filter Bar (for HR / MANAGER / ADMIN) */}
      {!isEmployee && (
        <div className="bg-white rounded-xl border border-gray-200 p-4 mb-6 shadow-2xs">
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-xs font-semibold text-gray-500 mr-1">Status:</span>
            {['ALL', ...Object.values(PROJECT_STATUSES)].map((status) => (
              <button
                key={status}
                type="button"
                onClick={() => setSelectedStatus(status)}
                className={`px-3 py-1.5 rounded-lg text-xs font-medium transition ${
                  selectedStatus === status
                    ? 'bg-brand-600 text-white shadow-xs font-semibold'
                    : 'bg-gray-50 text-gray-700 hover:bg-gray-100 border border-gray-200'
                }`}
              >
                {status === 'ALL' ? 'All Projects' : getProjectStatusLabel(status)}
              </button>
            ))}
          </div>
        </div>
      )}

      {/* Content States */}
      {isLoading ? (
        <LoadingState message="Fetching projects..." />
      ) : error ? (
        <ErrorState
          title="Projects Directory Unavailable"
          message={error}
          onRetry={loadProjects}
        />
      ) : projects.length === 0 ? (
        <EmptyState
          title={
            isEmployee
              ? 'No Enrolled Projects'
              : selectedStatus !== 'ALL'
              ? `No ${getProjectStatusLabel(selectedStatus)} Projects`
              : 'No Projects Found'
          }
          message={
            isEmployee
              ? 'You have not been assigned to any workforce projects yet. Project memberships will appear here once allocated.'
              : selectedStatus !== 'ALL'
              ? 'Try selecting a different status filter or clear filters to view all projects.'
              : 'There are currently no operational projects in the platform.'
          }
          action={
            !isEmployee && selectedStatus !== 'ALL' ? (
              <Button variant="outline" size="sm" onClick={() => setSelectedStatus('ALL')}>
                Show All Projects
              </Button>
            ) : canCreate ? (
              <Link to="/projects/new">
                <Button variant="primary" size="sm">
                  Create First Project
                </Button>
              </Link>
            ) : null
          }
        />
      ) : (
        <div>
          <div className="flex items-center justify-between mb-4">
            <span className="text-xs text-gray-500">
              Showing <span className="font-bold text-gray-900">{projects.length}</span> project{projects.length !== 1 ? 's' : ''}
            </span>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
            {projects.map((proj) => (
              <ProjectCard
                key={proj.id || proj.projectId}
                project={proj}
                membershipRole={isEmployee ? proj.membershipRole : undefined}
              />
            ))}
          </div>
        </div>
      )}
    </PageContainer>
  );
}
