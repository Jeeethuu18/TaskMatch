import api from './api.js';

/**
 * TaskMatch Team Formation Service (Stage 12.6B)
 * Integrates directly with backend TeamFormationController:
 * - POST /api/projects/{projectId}/team-formation/evaluate
 * - POST /api/projects/{projectId}/team-formation/select
 * - GET  /api/projects/{projectId}/team-formation/candidates
 * - POST /api/projects/{projectId}/team-formation/composition
 */
export const teamFormationService = {
  /**
   * Evaluate team formation readiness, candidate eligibility, and skill coverage.
   * @param {number|string} projectId - Project ID
   * @param {{
   *   requestedTeamSize?: number,
   *   requiredSkillIds?: number[],
   *   requiredSkillProficiencies?: Record<number, number>,
   *   minimumExperienceYears?: number
   * }} payload
   * @returns {Promise<Object>} TeamFormationEvaluation
   */
  async evaluateTeamFormation(projectId, payload = {}) {
    if (!projectId) {
      throw new Error('Project ID is required to evaluate team formation');
    }
    const requestBody = {
      projectId: Number(projectId),
      requestedTeamSize: payload.requestedTeamSize != null ? Number(payload.requestedTeamSize) : null,
      requiredSkillIds: Array.isArray(payload.requiredSkillIds) ? payload.requiredSkillIds : [],
      requiredSkillProficiencies: payload.requiredSkillProficiencies || {},
      minimumExperienceYears: payload.minimumExperienceYears != null ? Number(payload.minimumExperienceYears) : null,
    };
    return api.post(`/api/projects/${projectId}/team-formation/evaluate`, requestBody);
  },

  /**
   * Select and optimize an explainable project team.
   * @param {number|string} projectId - Project ID
   * @param {{
   *   requestedTeamSize: number,
   *   requiredSkillIds?: number[],
   *   requiredSkillProficiencies?: Record<number, number>,
   *   maximumCandidatesToEvaluate?: number
   * }} payload
   * @returns {Promise<Object>} TeamSelectionResult
   */
  async selectTeam(projectId, payload = {}) {
    if (!projectId) {
      throw new Error('Project ID is required for team selection');
    }
    if (payload.requestedTeamSize == null || Number(payload.requestedTeamSize) <= 0) {
      throw new Error('Requested team size must be positive');
    }
    const requestBody = {
      projectId: Number(projectId),
      requestedTeamSize: Number(payload.requestedTeamSize),
      requiredSkillIds: Array.isArray(payload.requiredSkillIds) ? payload.requiredSkillIds : [],
      requiredSkillProficiencies: payload.requiredSkillProficiencies || {},
      maximumCandidatesToEvaluate: payload.maximumCandidatesToEvaluate != null ? Number(payload.maximumCandidatesToEvaluate) : 100,
    };
    return api.post(`/api/projects/${projectId}/team-formation/select`, requestBody);
  },

  /**
   * Retrieve eligible employee candidate snapshots for a project.
   * @param {number|string} projectId
   * @returns {Promise<Array>} List of TeamFormationCandidate
   */
  async getEligibleCandidates(projectId) {
    if (!projectId) {
      throw new Error('Project ID is required to retrieve candidates');
    }
    const data = await api.get(`/api/projects/${projectId}/team-formation/candidates`);
    return Array.isArray(data) ? data : [];
  },

  /**
   * Evaluate team-level composition for a proposed set of employees.
   * @param {number|string} projectId
   * @param {{
   *   employeeIds: number[],
   *   requiredSkillIds?: number[],
   *   requiredSkillProficiencies?: Record<number, number>,
   *   capacityThreshold?: number
   * }} payload
   * @returns {Promise<Object>} TeamCompositionEvaluation
   */
  async evaluateComposition(projectId, payload = {}) {
    if (!projectId) {
      throw new Error('Project ID is required to evaluate composition');
    }
    const requestBody = {
      projectId: Number(projectId),
      employeeIds: Array.isArray(payload.employeeIds) ? payload.employeeIds : [],
      requiredSkillIds: Array.isArray(payload.requiredSkillIds) ? payload.requiredSkillIds : [],
      requiredSkillProficiencies: payload.requiredSkillProficiencies || {},
      capacityThreshold: payload.capacityThreshold != null ? Number(payload.capacityThreshold) : 40,
    };
    return api.post(`/api/projects/${projectId}/team-formation/composition`, requestBody);
  },
};

export default teamFormationService;
