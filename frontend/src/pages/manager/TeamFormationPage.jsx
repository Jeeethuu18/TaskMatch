import React, { useState, useEffect, useCallback, useMemo } from 'react';
import { useSearchParams, Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import StatCard from '../../components/ui/StatCard';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import EmptyState from '../../components/ui/EmptyState';
import Button from '../../components/Button';
import ProjectStatusBadge from '../../components/projects/ProjectStatusBadge';
import projectService, { getEmployeeDisplayName } from '../../services/projectService';
import taskService from '../../services/taskService';
import skillService from '../../services/skillService';
import teamFormationService from '../../services/teamFormationService';
import { useAccessibleDialog } from '../../hooks/useAccessibleDialog';

/**
 * Manager Team Formation Interface (Stage 12.6B)
 * Provides comprehensive project team evaluation, skill coverage analysis,
 * and automated, explainable team selection.
 */
export default function TeamFormationPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const initialProjectId = searchParams.get('projectId');

  // Projects list
  const [projects, setProjects] = useState([]);
  const [isLoadingProjects, setIsLoadingProjects] = useState(true);
  const [projectsError, setProjectsError] = useState(null);

  // Selected project context
  const [selectedProjectId, setSelectedProjectId] = useState(initialProjectId ? Number(initialProjectId) : null);
  const [selectedProject, setSelectedProject] = useState(null);
  const [projectMembers, setProjectMembers] = useState([]);
  const [projectTasks, setProjectTasks] = useState([]);
  const [isLoadingProjectDetails, setIsLoadingProjectDetails] = useState(false);

  // System skills
  const [allSkills, setAllSkills] = useState([]);
  const [isLoadingSkills, setIsLoadingSkills] = useState(false);

  // Requirements configuration state
  const [requestedTeamSize, setRequestedTeamSize] = useState(3);
  const [minimumExperienceYears, setMinimumExperienceYears] = useState(0);
  const [selectedSkillIds, setSelectedSkillIds] = useState([]);
  const [skillProficiencies, setSkillProficiencies] = useState({});
  const [skillSearchQuery, setSkillSearchQuery] = useState('');
  const [isSkillDropdownOpen, setIsSkillDropdownOpen] = useState(false);
  const [evaluationBudget, setEvaluationBudget] = useState(100);

  // Evaluation state
  const [isEvaluating, setIsEvaluating] = useState(false);
  const [evaluationResult, setEvaluationResult] = useState(null);
  const [evaluationError, setEvaluationError] = useState(null);

  // Selection state
  const [isSelecting, setIsSelecting] = useState(false);
  const [selectionResult, setSelectionResult] = useState(null);
  const [selectionError, setSelectionError] = useState(null);
  const [showConfirmModal, setShowConfirmModal] = useState(false);

  const confirmDialogRef = useAccessibleDialog({
    isOpen: showConfirmModal,
    onClose: () => setShowConfirmModal(false),
    disabled: isSelecting,
  });

  // Map of skills for fast name lookup
  const skillsMap = useMemo(() => {
    const map = new Map();
    for (const skill of allSkills) {
      map.set(skill.id, skill.name);
    }
    return map;
  }, [allSkills]);

  // Load manager's accessible projects
  const loadProjects = useCallback(async () => {
    setIsLoadingProjects(true);
    setProjectsError(null);
    try {
      const data = await projectService.getAllProjects();
      const allList = Array.isArray(data) ? data : [];
      // Filter to manager's projects if MANAGER, allow all if ADMIN
      let filtered = allList;
      if (user?.role === 'MANAGER') {
        filtered = allList.filter((p) => {
          const mgrId = p.managerId || p.manager?.id;
          if (user.id != null && mgrId != null) {
            return Number(mgrId) === Number(user.id);
          }
          const mgrEmail = p.managerEmail || p.manager?.email;
          if (user.email && mgrEmail) {
            return mgrEmail.toLowerCase() === user.email.toLowerCase();
          }
          return false;
        });
      }
      setProjects(filtered);

      // Auto-select initial or first project
      if (initialProjectId) {
        const found = filtered.find((p) => Number(p.id) === Number(initialProjectId));
        if (found) {
          setSelectedProjectId(Number(initialProjectId));
        } else if (filtered.length > 0) {
          setSelectedProjectId(filtered[0].id);
        }
      } else if (filtered.length > 0 && !selectedProjectId) {
        setSelectedProjectId(filtered[0].id);
      }
    } catch (err) {
      setProjectsError(
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to load projects. Please try again.'
      );
    } finally {
      setIsLoadingProjects(false);
    }
  }, [user, initialProjectId]);

  // Load canonical skills
  const loadSkills = useCallback(async () => {
    setIsLoadingSkills(true);
    try {
      const data = await skillService.getSkills();
      setAllSkills(Array.isArray(data) ? data : []);
    } catch (err) {
      console.error('Failed to load system skills:', err);
    } finally {
      setIsLoadingSkills(false);
    }
  }, []);

  useEffect(() => {
    loadProjects();
    loadSkills();
  }, [loadProjects, loadSkills]);

  // Load selected project details, members, and tasks
  useEffect(() => {
    if (!selectedProjectId) {
      setSelectedProject(null);
      setProjectMembers([]);
      setProjectTasks([]);
      return;
    }

    let isMounted = true;
    setIsLoadingProjectDetails(true);
    setEvaluationResult(null);
    setSelectionResult(null);
    setEvaluationError(null);
    setSelectionError(null);

    Promise.all([
      projectService.getProjectById(selectedProjectId),
      projectService.getProjectMembers(selectedProjectId).catch(() => []),
      taskService.getProjectTasks(selectedProjectId).catch(() => []),
    ])
      .then(([projData, membersData, tasksData]) => {
        if (!isMounted) return;
        setSelectedProject(projData);
        setProjectMembers(Array.isArray(membersData) ? membersData : []);
        setProjectTasks(Array.isArray(tasksData) ? tasksData : []);

        // Update URL query param cleanly
        setSearchParams({ projectId: selectedProjectId }, { replace: true });
      })
      .catch((err) => {
        if (!isMounted) return;
        setProjectsError(
          err?.data?.error ||
          err?.data?.message ||
          err?.message ||
          'Failed to load project details.'
        );
      })
      .finally(() => {
        if (isMounted) setIsLoadingProjectDetails(false);
      });

    return () => {
      isMounted = false;
    };
  }, [selectedProjectId, setSearchParams]);

  // Project selection handler
  const handleSelectProject = (projectId) => {
    setSelectedProjectId(Number(projectId));
  };

  // Add skill to requirements
  const handleAddSkill = (skillId) => {
    if (!selectedSkillIds.includes(skillId)) {
      setSelectedSkillIds((prev) => [...prev, skillId]);
      setSkillProficiencies((prev) => ({ ...prev, [skillId]: 3 })); // Default level 3
    }
    setSkillSearchQuery('');
    setIsSkillDropdownOpen(false);
  };

  // Remove skill from requirements
  const handleRemoveSkill = (skillId) => {
    setSelectedSkillIds((prev) => prev.filter((id) => id !== skillId));
    setSkillProficiencies((prev) => {
      const copy = { ...prev };
      delete copy[skillId];
      return copy;
    });
  };

  // Update proficiency for a skill
  const handleProficiencyChange = (skillId, level) => {
    const parsed = Math.max(1, Math.min(5, Number(level)));
    setSkillProficiencies((prev) => ({
      ...prev,
      [skillId]: parsed,
    }));
  };

  // Auto-import skills from project tasks
  const handleImportTaskSkills = () => {
    const taskSkillIds = new Set();
    const taskSkillProf = {};

    for (const task of projectTasks) {
      if (Array.isArray(task.skills)) {
        for (const ts of task.skills) {
          const sId = ts.skillId || ts.id;
          if (sId) {
            taskSkillIds.add(sId);
            const minProf = ts.minimumProficiency || 3;
            taskSkillProf[sId] = Math.max(taskSkillProf[sId] || 1, minProf);
          }
        }
      }
    }

    if (taskSkillIds.size === 0) {
      alert('No required skills are currently defined across tasks in this project.');
      return;
    }

    const merged = Array.from(new Set([...selectedSkillIds, ...taskSkillIds]));
    setSelectedSkillIds(merged);
    setSkillProficiencies((prev) => ({
      ...prev,
      ...taskSkillProf,
    }));
  };

  // Handle Team Evaluation Submission
  const handleEvaluate = async (e) => {
    if (e) e.preventDefault();
    if (!selectedProjectId) return;
    if (requestedTeamSize <= 0) {
      setEvaluationError('Requested team size must be at least 1.');
      return;
    }
    if (minimumExperienceYears < 0) {
      setEvaluationError('Minimum experience years must be non-negative.');
      return;
    }

    setIsEvaluating(true);
    setEvaluationError(null);
    setSelectionResult(null);

    try {
      const payload = {
        requestedTeamSize: Number(requestedTeamSize),
        minimumExperienceYears: Number(minimumExperienceYears),
        requiredSkillIds: selectedSkillIds,
        requiredSkillProficiencies: skillProficiencies,
      };

      const evalData = await teamFormationService.evaluateTeamFormation(selectedProjectId, payload);
      setEvaluationResult(evalData);
    } catch (err) {
      setEvaluationError(
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Team evaluation failed. Please verify project requirements.'
      );
    } finally {
      setIsEvaluating(false);
    }
  };

  // Open selection confirmation modal
  const handleOpenSelectModal = () => {
    setSelectionError(null);
    setShowConfirmModal(true);
  };

  // Handle Confirmed Team Selection
  const handleConfirmSelect = async () => {
    if (!selectedProjectId) return;

    setIsSelecting(true);
    setSelectionError(null);

    try {
      const payload = {
        requestedTeamSize: Number(requestedTeamSize),
        requiredSkillIds: selectedSkillIds,
        requiredSkillProficiencies: skillProficiencies,
        maximumCandidatesToEvaluate: Number(evaluationBudget) || 100,
      };

      const result = await teamFormationService.selectTeam(selectedProjectId, payload);
      setSelectionResult(result);
      setShowConfirmModal(false);
    } catch (err) {
      setSelectionError(
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Team selection optimization failed.'
      );
      setShowConfirmModal(false);
    } finally {
      setIsSelecting(false);
    }
  };

  // Filter skills for dropdown search
  const filteredSkills = useMemo(() => {
    if (!skillSearchQuery.trim()) return allSkills.slice(0, 15);
    const q = skillSearchQuery.toLowerCase();
    return allSkills.filter((s) => s.name.toLowerCase().includes(q)).slice(0, 15);
  }, [allSkills, skillSearchQuery]);

  // Selected employees IDs from selection result
  const selectedEmployeeIds = useMemo(() => {
    if (!selectionResult?.selectedEmployees) return new Set();
    return new Set(selectionResult.selectedEmployees.map((m) => m.employeeId));
  }, [selectionResult]);

  return (
    <PageContainer>
      <PageHeader
        title="Project Team Formation"
        description="Evaluate employee candidate suitability, simulate multi-dimensional skill coverage, and generate optimized team recommendations."
        badge="Manager Workspace"
        badgeType="manager"
        actions={
          <div className="flex items-center space-x-3">
            {selectedProjectId && (
              <Link to={`/projects/${selectedProjectId}`}>
                <Button variant="outline" size="sm">
                  &larr; Project Workspace
                </Button>
              </Link>
            )}
            <Link to="/manager">
              <Button variant="secondary" size="sm">
                Manager Dashboard
              </Button>
            </Link>
          </div>
        }
      />

      {/* Loading & Error States for Projects */}
      {isLoadingProjects ? (
        <LoadingState message="Loading projects portfolio..." />
      ) : projectsError ? (
        <ErrorState
          title="Projects Unavailable"
          message={projectsError}
          onRetry={loadProjects}
        />
      ) : projects.length === 0 ? (
        <EmptyState
          title="No Managed Projects Found"
          message="You currently do not manage any projects. Create a new project initiative before evaluating team formation."
          action={
            <Link to="/projects/new">
              <Button variant="primary" size="sm">
                + Create Project
              </Button>
            </Link>
          }
        />
      ) : (
        <div className="space-y-8">
          {/* Section A: Project Selection */}
          <div className="bg-white rounded-xl border border-gray-200 p-6 shadow-sm">
            <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 pb-4 border-b border-gray-100">
              <div>
                <h2 className="text-base font-bold text-gray-900">1. Target Project Initiative</h2>
                <p className="text-xs text-gray-500 mt-0.5">
                  Select a managed project to evaluate candidate availability and optimize team staffing.
                </p>
              </div>
              <div className="w-full md:w-80">
                <label htmlFor="project-selector" className="sr-only">Select Project</label>
                <select
                  id="project-selector"
                  value={selectedProjectId || ''}
                  onChange={(e) => handleSelectProject(e.target.value)}
                  className="w-full px-3 py-2 text-sm bg-white border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-brand-500 font-medium text-gray-900"
                >
                  {projects.map((proj) => (
                    <option key={proj.id} value={proj.id}>
                      {proj.name} ({proj.status})
                    </option>
                  ))}
                </select>
              </div>
            </div>

            {/* Selected Project Overview Pill / Summary */}
            {isLoadingProjectDetails ? (
              <div className="py-6 text-center text-xs text-gray-500">
                Loading project specifications...
              </div>
            ) : selectedProject ? (
              <div className="mt-4 grid grid-cols-1 md:grid-cols-4 gap-4 p-4 rounded-xl bg-gray-50 border border-gray-200">
                <div>
                  <span className="text-[11px] font-semibold text-gray-500 uppercase tracking-wider block">Project Name</span>
                  <span className="text-sm font-bold text-gray-900 mt-0.5 block">{selectedProject.name}</span>
                </div>
                <div>
                  <span className="text-[11px] font-semibold text-gray-500 uppercase tracking-wider block">Status</span>
                  <div className="mt-1">
                    <ProjectStatusBadge status={selectedProject.status} />
                  </div>
                </div>
                <div>
                  <span className="text-[11px] font-semibold text-gray-500 uppercase tracking-wider block">Enrolled Members</span>
                  <span className="text-sm font-bold text-gray-900 mt-0.5 block">
                    {projectMembers.length} {projectMembers.length === 1 ? 'member' : 'members'}
                  </span>
                </div>
                <div>
                  <span className="text-[11px] font-semibold text-gray-500 uppercase tracking-wider block">Associated Tasks</span>
                  <span className="text-sm font-bold text-gray-900 mt-0.5 block">
                    {projectTasks.length} {projectTasks.length === 1 ? 'task' : 'tasks'}
                  </span>
                </div>
                {selectedProject.description && (
                  <div className="md:col-span-4 mt-1 pt-2 border-t border-gray-200">
                    <span className="text-xs text-gray-600 line-clamp-2">{selectedProject.description}</span>
                  </div>
                )}
              </div>
            ) : null}
          </div>

          {/* Section B: Team Formation Requirements Form */}
          <div className="bg-white rounded-xl border border-gray-200 p-6 shadow-sm">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-4 border-b border-gray-100">
              <div>
                <h2 className="text-base font-bold text-gray-900">2. Configure Team Requirements</h2>
                <p className="text-xs text-gray-500 mt-0.5">
                  Define requested team headcount, minimum experience threshold, and mandatory skill proficiencies.
                </p>
              </div>
              {projectTasks.length > 0 && (
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={handleImportTaskSkills}
                  className="self-start sm:self-auto text-xs"
                >
                  ⚡ Import Task Skills
                </Button>
              )}
            </div>

            <form onSubmit={handleEvaluate} className="mt-6 space-y-6">
              <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
                {/* Requested Team Size */}
                <div>
                  <label htmlFor="team-size-input" className="block text-xs font-bold text-gray-700 uppercase tracking-wider mb-1">
                    Target Team Size *
                  </label>
                  <input
                    id="team-size-input"
                    type="number"
                    min="1"
                    max="100"
                    value={requestedTeamSize}
                    onChange={(e) => setRequestedTeamSize(Number(e.target.value))}
                    required
                    className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-brand-500"
                  />
                  <p className="text-[11px] text-gray-500 mt-1">Number of employees needed on this team.</p>
                </div>

                {/* Minimum Experience */}
                <div>
                  <label htmlFor="min-exp-input" className="block text-xs font-bold text-gray-700 uppercase tracking-wider mb-1">
                    Minimum Experience (Years)
                  </label>
                  <input
                    id="min-exp-input"
                    type="number"
                    min="0"
                    step="0.5"
                    value={minimumExperienceYears}
                    onChange={(e) => setMinimumExperienceYears(Number(e.target.value))}
                    className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-brand-500"
                  />
                  <p className="text-[11px] text-gray-500 mt-1">Seniority baseline for eligible candidates.</p>
                </div>

                {/* Search Budget */}
                <div>
                  <label htmlFor="eval-budget-input" className="block text-xs font-bold text-gray-700 uppercase tracking-wider mb-1">
                    Algorithm Search Budget
                  </label>
                  <input
                    id="eval-budget-input"
                    type="number"
                    min="10"
                    max="500"
                    value={evaluationBudget}
                    onChange={(e) => setEvaluationBudget(Number(e.target.value))}
                    className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-brand-500"
                  />
                  <p className="text-[11px] text-gray-500 mt-1">Maximum candidate combinations evaluated (default: 100).</p>
                </div>
              </div>

              {/* Required Skills Selection */}
              <div className="pt-4 border-t border-gray-100">
                <label htmlFor="team-skill-search" className="block text-xs font-bold text-gray-700 uppercase tracking-wider mb-2">
                  Required Competencies & Skills
                </label>

                {/* Searchable Skill Selector */}
                <div className="relative mb-4">
                  <input
                    id="team-skill-search"
                    type="text"
                    value={skillSearchQuery}
                    onChange={(e) => {
                      setSkillSearchQuery(e.target.value);
                      setIsSkillDropdownOpen(true);
                    }}
                    onFocus={() => setIsSkillDropdownOpen(true)}
                    placeholder="Search canonical skills (e.g., Java, React, PostgreSQL)..."
                    className="w-full px-3 py-2 text-sm border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-brand-500"
                  />

                  {/* Dropdown Menu */}
                  {isSkillDropdownOpen && filteredSkills.length > 0 && (
                    <div className="absolute z-20 mt-1 w-full bg-white border border-gray-200 rounded-lg shadow-lg max-h-56 overflow-y-auto">
                      {filteredSkills.map((skill) => {
                        const isSelected = selectedSkillIds.includes(skill.id);
                        return (
                          <button
                            key={skill.id}
                            type="button"
                            onClick={() => handleAddSkill(skill.id)}
                            disabled={isSelected}
                            className={`w-full text-left px-4 py-2 text-xs flex items-center justify-between transition-colors ${
                              isSelected
                                ? 'bg-gray-100 text-gray-600 cursor-not-allowed'
                                : 'hover:bg-brand-50 text-gray-700'
                            }`}
                          >
                            <span>{skill.name}</span>
                            {isSelected && <span className="text-[11px] font-semibold text-brand-600">Added</span>}
                          </button>
                        );
                      })}
                    </div>
                  )}
                </div>

                {/* Selected Skills Chips with Proficiency Sliders */}
                {selectedSkillIds.length === 0 ? (
                  <p className="text-xs text-gray-500 italic">
                    No specific skill requirements configured. (Project tasks can be imported above, or evaluate general capacity).
                  </p>
                ) : (
                  <div className="space-y-3">
                    {selectedSkillIds.map((skillId) => {
                      const skillName = skillsMap.get(skillId) || `Skill #${skillId}`;
                      const prof = skillProficiencies[skillId] || 3;
                      return (
                        <div
                          key={skillId}
                          className="flex flex-wrap items-center justify-between gap-2 p-3 rounded-lg bg-gray-50 border border-gray-200 text-xs"
                        >
                          <div className="flex flex-wrap items-center gap-2 sm:gap-3 min-w-0">
                            <span className="font-bold text-gray-800">{skillName}</span>
                            <span className="hidden sm:inline text-gray-500" aria-hidden="true">|</span>
                            <label htmlFor={`skill-prof-${skillId}`} className="text-gray-600">
                              Min Proficiency:
                            </label>
                            <select
                              id={`skill-prof-${skillId}`}
                              aria-label={`Minimum proficiency for ${skillName}`}
                              value={prof}
                              onChange={(e) => handleProficiencyChange(skillId, e.target.value)}
                              className="px-2 py-1 bg-white border border-gray-300 rounded text-xs focus:outline-none focus:ring-2 focus:ring-brand-500 font-semibold"
                            >
                              <option value="1">1 - Novice</option>
                              <option value="2">2 - Beginner</option>
                              <option value="3">3 - Intermediate</option>
                              <option value="4">4 - Advanced</option>
                              <option value="5">5 - Expert</option>
                            </select>
                          </div>
                          <button
                            type="button"
                            onClick={() => handleRemoveSkill(skillId)}
                            aria-label={`Remove ${skillName}`}
                            className="text-red-600 hover:text-red-800 font-bold px-2 py-1 rounded focus:outline-none focus:ring-2 focus:ring-red-500"
                            title="Remove skill"
                          >
                            <span aria-hidden="true">&times;</span>
                          </button>
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>

              {/* Validation / Action Errors */}
              {evaluationError && (
                <div className="p-3 bg-red-50 border border-red-200 rounded-lg text-xs text-red-700">
                  {evaluationError}
                </div>
              )}

              {/* Evaluation Action Button */}
              <div className="pt-2 flex items-center justify-end space-x-4">
                <Button
                  type="submit"
                  variant="primary"
                  disabled={isEvaluating || !selectedProjectId}
                >
                  {isEvaluating ? 'Evaluating Team Readiness...' : 'Evaluate Team Readiness'}
                </Button>
              </div>
            </form>
          </div>

          {/* Section C: Evaluation Results */}
          {evaluationResult && (
            <div className="bg-white rounded-xl border border-gray-200 p-6 shadow-sm space-y-6">
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-4 border-b border-gray-100">
                <div>
                  <h2 className="text-base font-bold text-gray-900">3. Team Readiness & Candidate Snapshot</h2>
                  <p className="text-xs text-gray-500 mt-0.5">
                    Evaluation of eligible candidates enrolled in this project against configured criteria.
                  </p>
                </div>
                <Button
                  type="button"
                  variant="primary"
                  onClick={handleOpenSelectModal}
                  disabled={isSelecting || evaluationResult.eligibleCandidateCount === 0}
                  className="bg-emerald-600 hover:bg-emerald-700 text-white"
                >
                  ⚡ Optimize & Select Team
                </Button>
              </div>

              {/* Evaluation KPI Cards */}
              <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
                <StatCard
                  title="Candidate Pool"
                  value={evaluationResult.eligibleCandidateCount}
                  description={`${evaluationResult.requestedTeamSize} target members`}
                  badge={evaluationResult.sufficientCandidates ? "Sufficient" : "Candidate Deficit"}
                  badgeType={evaluationResult.sufficientCandidates ? "success" : "warning"}
                />

                <StatCard
                  title="Skill Coverage"
                  value={`${evaluationResult.skillCoveragePercentage.toFixed(1)}%`}
                  description={`${evaluationResult.coveredSkillCount} of ${evaluationResult.requiredSkillCount} required skills`}
                  badge={evaluationResult.skillCoveragePercentage >= 80 ? "High Coverage" : "Gaps Present"}
                  badgeType={evaluationResult.skillCoveragePercentage >= 80 ? "success" : "warning"}
                />

                <StatCard
                  title="Avg Experience"
                  value={`${evaluationResult.averageCandidateExperience.toFixed(1)} yrs`}
                  description="Average across eligible pool"
                  badge="Experience"
                  badgeType="info"
                />

                <StatCard
                  title="Avg Utilization"
                  value={`${evaluationResult.averageCandidateUtilization.toFixed(1)}%`}
                  description="Current workload distribution"
                  badge={evaluationResult.averageCandidateUtilization < 80 ? "Capacity Available" : "High Utilization"}
                  badgeType={evaluationResult.averageCandidateUtilization < 80 ? "success" : "warning"}
                />
              </div>

              {/* Candidates Table */}
              <div className="mt-4">
                <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-3">
                  Eligible Candidate Breakdown ({evaluationResult.candidates.length})
                </h3>

                {evaluationResult.candidates.length === 0 ? (
                  <div className="p-6 text-center rounded-xl bg-gray-50 border border-gray-200">
                    <p className="text-xs text-gray-600">
                      No enrolled employee candidates found in this project.
                    </p>
                    <p className="text-xs text-gray-500 mt-1">
                      Add project members via the Project Staffing view to expand the eligible candidate pool.
                    </p>
                    <div className="mt-3">
                      <Link to={`/projects/${selectedProjectId}`}>
                        <Button variant="outline" size="sm">
                          Go to Project Staffing &rarr;
                        </Button>
                      </Link>
                    </div>
                  </div>
                ) : (
                  <div className="overflow-x-auto rounded-lg border border-gray-200">
                    <table className="min-w-full divide-y divide-gray-200 text-xs">
                      <thead className="bg-gray-50 text-gray-600 font-semibold uppercase text-[11px]">
                        <tr>
                          <th className="px-4 py-3 text-left">Employee</th>
                          <th className="px-4 py-3 text-left">Experience</th>
                          <th className="px-4 py-3 text-left">Skill Match</th>
                          <th className="px-4 py-3 text-left">Coverage</th>
                          <th className="px-4 py-3 text-left">Workload / Capacity</th>
                          <th className="px-4 py-3 text-left">Availability</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-gray-200 bg-white">
                        {evaluationResult.candidates.map((cand) => (
                          <tr key={cand.employeeId} className="hover:bg-gray-50/80 transition-colors">
                            <td className="px-4 py-3">
                              <span className="font-bold text-gray-900 block">
                                {getEmployeeDisplayName(cand)}
                              </span>
                              <span className="text-[11px] text-gray-500 font-mono">
                                {cand.employeeEmail}
                              </span>
                            </td>
                            <td className="px-4 py-3">
                              <span className="font-medium text-gray-900">
                                {cand.yearsOfExperience.toFixed(1)} yrs
                              </span>
                              {cand.experienceSatisfied ? (
                                <span className="ml-2 inline-block px-1.5 py-0.5 text-[10px] font-semibold bg-green-50 text-green-700 rounded border border-green-200">
                                  Satisfied
                                </span>
                              ) : (
                                <span className="ml-2 inline-block px-1.5 py-0.5 text-[10px] font-semibold bg-amber-50 text-amber-700 rounded border border-amber-200">
                                  Under
                                </span>
                              )}
                            </td>
                            <td className="px-4 py-3">
                              <span className="font-semibold text-gray-800">
                                {cand.matchedSkillCount} / {cand.requiredSkillCount}
                              </span>
                              <span className="text-gray-600 text-[11px] ml-1">
                                ({cand.skillCount} total)
                              </span>
                            </td>
                            <td className="px-4 py-3">
                              <span className="font-semibold text-brand-700">
                                {cand.skillCoveragePercentage.toFixed(1)}%
                              </span>
                            </td>
                            <td className="px-4 py-3">
                              <span className="text-gray-900 font-medium">
                                {cand.workloadHours.toFixed(1)}h / {cand.capacityHours.toFixed(1)}h
                              </span>
                              <span className="text-gray-500 text-[11px] ml-1">
                                ({cand.utilizationPercentage.toFixed(0)}%)
                              </span>
                            </td>
                            <td className="px-4 py-3">
                              <span
                                className={`inline-block px-2 py-0.5 rounded text-[11px] font-semibold border ${
                                  cand.availabilityStatus === 'AVAILABLE'
                                    ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                                    : cand.availabilityStatus === 'LIMITED_CAPACITY'
                                    ? 'bg-amber-50 text-amber-700 border-amber-200'
                                    : 'bg-red-50 text-red-700 border-red-200'
                                }`}
                              >
                                {cand.availabilityStatus}
                              </span>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            </div>
          )}

          {/* Section D & E: Optimized Team Selection Results */}
          {selectionResult && (
            <div className="bg-white rounded-xl border border-gray-200 p-6 shadow-sm space-y-6">
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-4 border-b border-gray-100">
                <div>
                  <div className="flex items-center space-x-3">
                    <h2 className="text-base font-bold text-gray-900">4. Recommended Team Selection</h2>
                    <span
                      className={`px-2.5 py-0.5 rounded-full text-xs font-bold uppercase tracking-wider border ${
                        selectionResult.selectionStatus === 'SELECTED'
                          ? 'bg-emerald-100 text-emerald-800 border-emerald-300'
                          : selectionResult.selectionStatus === 'EMPTY_REQUIREMENTS'
                          ? 'bg-blue-100 text-blue-800 border-blue-300'
                          : 'bg-amber-100 text-amber-800 border-amber-300'
                      }`}
                    >
                      {selectionResult.selectionStatus}
                    </span>
                  </div>
                  <p className="text-xs text-gray-500 mt-1">
                    Multi-objective optimization balancing skill match, capacity availability, and workload constraints.
                  </p>
                </div>
                <div className="text-right">
                  <span className="text-xs text-gray-500 uppercase tracking-wider block">Optimization Score</span>
                  <span className="text-xl font-extrabold text-brand-600 block">
                    {selectionResult.optimizationScore.toFixed(1)} / 100
                  </span>
                </div>
              </div>

              {/* Selection Explanation Banner */}
              {selectionResult.explanation && (
                <div className="p-4 rounded-xl bg-brand-50/70 border border-brand-200 text-xs text-brand-900 leading-relaxed">
                  <strong className="font-bold block mb-1">Algorithm Rationale:</strong>
                  {selectionResult.explanation}
                </div>
              )}

              {/* Selected Members Cards */}
              <div>
                <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-3">
                  Recommended Team Members ({selectionResult.selectedEmployees.length})
                </h3>

                {selectionResult.selectedEmployees.length === 0 ? (
                  <p className="text-xs text-gray-500 italic p-4 bg-gray-50 rounded-lg border border-gray-200">
                    No candidates could be selected under current constraints.
                  </p>
                ) : (
                  <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
                    {selectionResult.selectedEmployees.map((member) => (
                      <div
                        key={member.employeeId}
                        className="p-4 rounded-xl border border-emerald-200 bg-emerald-50/30 shadow-xs flex flex-col justify-between"
                      >
                        <div>
                          <div className="flex items-center justify-between">
                            <span className="font-bold text-gray-900 text-sm">
                              {getEmployeeDisplayName(member)}
                            </span>
                            <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-emerald-100 text-emerald-800 border border-emerald-300">
                              Selected
                            </span>
                          </div>

                          <div className="mt-3 space-y-1.5 text-xs text-gray-600">
                            <div className="flex justify-between">
                              <span className="text-gray-500">Utilization:</span>
                              <span className="font-semibold text-gray-800">{member.utilizationPercentage.toFixed(0)}%</span>
                            </div>
                            <div className="flex justify-between">
                              <span className="text-gray-500">Workload:</span>
                              <span className="font-medium text-gray-800">{member.workloadHours.toFixed(1)}h / {member.capacityHours.toFixed(1)}h</span>
                            </div>
                            <div className="flex justify-between">
                              <span className="text-gray-500">Availability:</span>
                              <span className="font-semibold text-emerald-700">{member.availabilityStatus}</span>
                            </div>
                          </div>

                          {/* Contributed Skills */}
                          <div className="mt-3 pt-3 border-t border-emerald-100">
                            <span className="text-[10px] font-bold uppercase tracking-wider text-gray-500 block mb-1">
                              Contributed Skills ({member.contributedSkillIds?.length || 0}):
                            </span>
                            <div className="flex flex-wrap gap-1">
                              {(member.contributedSkillIds || []).map((sId) => (
                                <span
                                  key={sId}
                                  className="px-2 py-0.5 text-[10px] font-semibold bg-white text-gray-800 rounded border border-gray-200 shadow-2xs"
                                >
                                  {skillsMap.get(sId) || `Skill #${sId}`}
                                </span>
                              ))}
                            </div>
                          </div>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              {/* Skill Contributions Matrix */}
              {selectionResult.skillContributions?.length > 0 && (
                <div>
                  <h3 className="text-xs font-bold uppercase tracking-wider text-gray-700 mb-2">
                    Skill Requirement Coverage Matrix
                  </h3>
                  <div className="overflow-x-auto rounded-lg border border-gray-200">
                    <table className="min-w-full divide-y divide-gray-200 text-xs">
                      <thead className="bg-gray-50 font-semibold text-[11px] text-gray-600 uppercase">
                        <tr>
                          <th className="px-4 py-2.5 text-left">Requirement</th>
                          <th className="px-4 py-2.5 text-left">Min Level</th>
                          <th className="px-4 py-2.5 text-left">Status</th>
                          <th className="px-4 py-2.5 text-left">Covered By</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-gray-200 bg-white">
                        {selectionResult.skillContributions.map((contrib) => (
                          <tr key={contrib.skillId}>
                            <td className="px-4 py-2.5 font-bold text-gray-900">{contrib.skillName}</td>
                            <td className="px-4 py-2.5 text-gray-600">Level {contrib.requiredProficiency}</td>
                            <td className="px-4 py-2.5">
                              {contrib.covered ? (
                                <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-green-50 text-green-700 border border-green-200">
                                  Covered
                                </span>
                              ) : (
                                <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-red-50 text-red-700 border border-red-200">
                                  Missing
                                </span>
                              )}
                            </td>
                            <td className="px-4 py-2.5 text-gray-700 font-mono text-[11px]">
                              {contrib.contributingEmployeeIds?.length > 0
                                ? contrib.contributingEmployeeIds.map((id) => `#${id}`).join(', ')
                                : '—'}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>
              )}

              {/* Section F: Project Staffing Integration */}
              <div className="pt-4 border-t border-gray-100 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
                <div className="text-xs text-gray-600">
                  <span className="font-semibold text-gray-800">Staffing Status:</span> Selected team members reflect active project staffing.
                </div>
                <div className="flex flex-wrap items-center gap-2 sm:gap-3">
                  <Link to={`/projects/${selectedProjectId}`}>
                    <Button variant="primary" size="sm">
                      Inspect Project Staffing View &rarr;
                    </Button>
                  </Link>
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={() => {
                      setSelectionResult(null);
                      setEvaluationResult(null);
                    }}
                  >
                    Adjust Parameters
                  </Button>
                </div>
              </div>
            </div>
          )}

          {/* Selection Confirmation Modal */}
          {showConfirmModal && (
            <div
              ref={confirmDialogRef}
              tabIndex={-1}
              role="dialog"
              aria-modal="true"
              aria-labelledby="confirm-team-modal-title"
              className="fixed inset-0 z-50 overflow-y-auto flex items-start sm:items-center justify-center p-4 bg-gray-900/50 backdrop-blur-xs"
            >
              <div className="bg-white rounded-xl shadow-xl max-w-md w-full my-auto max-h-[90vh] overflow-y-auto p-6 border border-gray-200 animate-in fade-in zoom-in-95 duration-150">
                <h2 id="confirm-team-modal-title" className="text-base font-bold text-gray-900 mb-2">
                  Confirm Team Selection Optimization
                </h2>
                <p className="text-xs text-gray-600 leading-relaxed mb-4">
                  Run algorithmic team selection for <strong className="text-gray-900">{selectedProject?.name}</strong> with target team size of <strong className="text-gray-900">{requestedTeamSize}</strong>?
                </p>
                <div className="bg-gray-50 rounded-lg p-3 text-xs text-gray-600 mb-4 space-y-1">
                  <div>Required Skills: <span className="font-semibold">{selectedSkillIds.length}</span></div>
                  <div>Search Budget: <span className="font-semibold">{evaluationBudget} combinations</span></div>
                </div>

                <div className="flex items-center justify-end space-x-3">
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={() => setShowConfirmModal(false)}
                    disabled={isSelecting}
                  >
                    Cancel
                  </Button>
                  <Button
                    type="button"
                    variant="primary"
                    size="sm"
                    onClick={handleConfirmSelect}
                    disabled={isSelecting}
                    className="bg-emerald-600 hover:bg-emerald-700 text-white"
                  >
                    {isSelecting ? 'Selecting Optimal Team...' : 'Confirm & Select'}
                  </Button>
                </div>
              </div>
            </div>
          )}
        </div>
      )}
    </PageContainer>
  );
}
