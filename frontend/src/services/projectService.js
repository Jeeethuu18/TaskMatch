import api from './api.js';

/**
 * TaskMatch Project Service (Stage 11.6)
 * Connects directly to backend ProjectController & ProjectMembershipController.
 */

export const PROJECT_STATUSES = Object.freeze({
  PLANNING: 'PLANNING',
  ACTIVE: 'ACTIVE',
  ON_HOLD: 'ON_HOLD',
  COMPLETED: 'COMPLETED',
  CANCELLED: 'CANCELLED',
});

export const PROJECT_MEMBERSHIP_ROLES = Object.freeze({
  LEAD: 'LEAD',
  MEMBER: 'MEMBER',
  CONTRIBUTOR: 'CONTRIBUTOR',
});

export function getProjectStatusLabel(status) {
  switch (status) {
    case PROJECT_STATUSES.PLANNING:
      return 'Planning';
    case PROJECT_STATUSES.ACTIVE:
      return 'Active';
    case PROJECT_STATUSES.ON_HOLD:
      return 'On Hold';
    case PROJECT_STATUSES.COMPLETED:
      return 'Completed';
    case PROJECT_STATUSES.CANCELLED:
      return 'Cancelled';
    default:
      return status || 'Unknown';
  }
}

export function getProjectMembershipRoleLabel(role) {
  switch (role) {
    case PROJECT_MEMBERSHIP_ROLES.LEAD:
      return 'Team Lead';
    case PROJECT_MEMBERSHIP_ROLES.MEMBER:
      return 'Team Member';
    case PROJECT_MEMBERSHIP_ROLES.CONTRIBUTOR:
      return 'Contributor';
    default:
      return role || 'Member';
  }
}

export const projectService = {
  /**
   * Fetch all projects (HR / MANAGER / ADMIN).
   * Supports optional filtering by managerId and/or status.
   * @param {{ managerId?: number|string, status?: string }} [filters]
   * @returns {Promise<Array>} List of ProjectResponse
   */
  async getAllProjects(filters = {}) {
    const params = new URLSearchParams();
    if (filters.managerId) {
      params.append('managerId', filters.managerId);
    }
    if (filters.status && filters.status !== 'ALL') {
      params.append('status', filters.status);
    }
    const query = params.toString();
    const endpoint = query ? `/api/projects?${query}` : '/api/projects';
    const data = await api.get(endpoint);
    return Array.isArray(data) ? data : [];
  },

  /**
   * Fetch projects enrolled by the authenticated employee (EMPLOYEE).
   * @returns {Promise<Array>} List of ProjectMembershipResponse
   */
  async getMyProjects() {
    const data = await api.get('/api/projects/my');
    return Array.isArray(data) ? data : [];
  },

  /**
   * Fetch aggregated project and task metrics for projects managed by the authenticated manager (MANAGER / ADMIN).
   * @returns {Promise<Object>} ManagerDashboardSummaryResponse
   */
  async getManagedSummary() {
    return api.get('/api/projects/managed/summary');
  },

  /**
   * Fetch project details by ID (authenticated).
   * @param {number|string} id
   * @returns {Promise<Object>} ProjectResponse
   */
  async getProjectById(id) {
    return api.get(`/api/projects/${id}`);
  },

  /**
   * Fetch project operational overview (HR / MANAGER / ADMIN).
   * @param {number|string} id
   * @returns {Promise<Object>} ProjectOperationalViewResponse
   */
  async getProjectOverview(id) {
    return api.get(`/api/projects/${id}/overview`);
  },

  /**
   * Create a new project (HR / MANAGER / ADMIN).
   * @param {{ name: string, description?: string, managerId: number, startDate?: string, targetEndDate?: string }} payload
   * @returns {Promise<Object>} ProjectResponse
   */
  async createProject(payload) {
    return api.post('/api/projects', payload);
  },

  /**
   * Update an existing project (HR / MANAGER / ADMIN).
   * @param {number|string} id
   * @param {{ name: string, description?: string, managerId: number, startDate?: string, targetEndDate?: string }} payload
   * @returns {Promise<Object>} ProjectResponse
   */
  async updateProject(id, payload) {
    return api.put(`/api/projects/${id}`, payload);
  },

  /**
   * Update project lifecycle status (HR / MANAGER / ADMIN).
   * @param {number|string} id
   * @param {string} status
   * @returns {Promise<Object>} ProjectResponse
   */
  async updateProjectStatus(id, status) {
    return api.put(`/api/projects/${id}/status`, { status });
  },

  /**
   * Delete project by ID (HR / MANAGER / ADMIN).
   * @param {number|string} id
   * @returns {Promise<void>}
   */
  async deleteProject(id) {
    return api.delete(`/api/projects/${id}`);
  },

  /**
   * Fetch project memberships (authenticated).
   * @param {number|string} projectId
   * @returns {Promise<Array>} List of ProjectMembershipResponse
   */
  async getProjectMembers(projectId) {
    const data = await api.get(`/api/projects/${projectId}/members`);
    return Array.isArray(data) ? data : [];
  },

  /**
   * Fetch a specific project membership by ID (authenticated).
   * @param {number|string} projectId
   * @param {number|string} membershipId
   * @returns {Promise<Object>} ProjectMembershipResponse
   */
  async getMemberById(projectId, membershipId) {
    return api.get(`/api/projects/${projectId}/members/${membershipId}`);
  },

  /**
   * Add a new member to a project (HR / MANAGER / ADMIN).
   * @param {number|string} projectId
   * @param {{ employeeId: number, membershipRole: string }} payload
   * @returns {Promise<Object>} ProjectMembershipResponse
   */
  async addProjectMember(projectId, payload) {
    return api.post(`/api/projects/${projectId}/members`, payload);
  },

  /**
   * Update member role in project (HR / MANAGER / ADMIN).
   * @param {number|string} projectId
   * @param {number|string} membershipId
   * @param {{ membershipRole: string }} payload
   * @returns {Promise<Object>} ProjectMembershipResponse
   */
  async updateProjectMember(projectId, membershipId, payload) {
    return api.put(`/api/projects/${projectId}/members/${membershipId}`, payload);
  },

  /**
   * Remove member from project (HR / MANAGER / ADMIN).
   * @param {number|string} projectId
   * @param {number|string} membershipId
   * @returns {Promise<void>}
   */
  async removeProjectMember(projectId, membershipId) {
    return api.delete(`/api/projects/${projectId}/members/${membershipId}`);
  },

  /**
   * Fetch all available employees in the system for staffing/assignment (HR / MANAGER / ADMIN).
   * @returns {Promise<Array>} List of employees with employeeId, employeeEmail, firstName, lastName
   */
  async getAvailableEmployees() {
    const data = await api.get('/api/workload/employees/availability');
    return Array.isArray(data) ? data : [];
  },
};

/**
 * Helper to compute an employee's display name from firstName and lastName,
 * falling back to the name part of their email or employee ID.
 * @param {Object} emp
 * @returns {string}
 */
export function getEmployeeDisplayName(emp) {
  if (!emp) return '';
  const first = (emp.firstName || '').trim();
  const last = (emp.lastName || '').trim();
  if (first && last) return `${first} ${last}`;
  if (first) return first;
  if (last) return last;
  if (emp.employeeEmail || emp.email) {
    const email = emp.employeeEmail || emp.email;
    const namePart = email.split('@')[0];
    return namePart.charAt(0).toUpperCase() + namePart.slice(1);
  }
  return `Employee #${emp.employeeId || emp.id}`;
}

export default projectService;
