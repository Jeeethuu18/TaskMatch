import api from './api.js';

/**
 * Admin User Management Service
 * Communicates with /api/admin/users endpoints.
 * All endpoints require authenticated ADMIN role.
 */
export const adminUserService = {
  /**
   * Fetches paginated, searchable, and filtered user directory.
   * @param {Object} params
   * @param {number} [params.page=0] - 0-based page index
   * @param {number} [params.size=10] - page size (1-100)
   * @param {string} [params.sort='id,asc'] - sort property and direction
   * @param {string} [params.search] - search string (email or name)
   * @param {string} [params.role] - filter by Role enum
   * @param {string} [params.status] - filter by status (ACTIVE / DEACTIVATED)
   * @param {boolean} [params.enabled] - filter by enabled flag
   * @returns {Promise<Object>} Spring Data Page<AdminUserSummaryResponse>
   */
  async getUsers(params = {}) {
    const query = new URLSearchParams();
    if (params.page !== undefined) query.append('page', params.page);
    if (params.size !== undefined) query.append('size', params.size);
    if (params.sort) query.append('sort', params.sort);
    if (params.search && params.search.trim()) query.append('search', params.search.trim());
    if (params.role && params.role !== 'ALL') query.append('role', params.role);
    if (params.status && params.status !== 'ALL') query.append('status', params.status);
    if (params.enabled !== undefined) query.append('enabled', params.enabled);

    const qs = query.toString();
    const endpoint = qs ? `/api/admin/users?${qs}` : '/api/admin/users';
    return api.get(endpoint);
  },

  /**
   * Fetches administrative details for an individual user.
   * @param {number|string} id - user ID
   * @returns {Promise<Object>} AdminUserDetailsResponse
   */
  async getUserDetails(id) {
    if (!id) throw new Error('User ID is required');
    return api.get(`/api/admin/users/${id}`);
  },

  /**
   * Updates a user's role.
   * @param {number|string} id - target user ID
   * @param {string} role - new Role enum (CANDIDATE, EMPLOYEE, HR, MANAGER, ADMIN)
   * @returns {Promise<Object>} updated AdminUserSummaryResponse
   */
  async updateUserRole(id, role) {
    if (!id) throw new Error('User ID is required');
    if (!role) throw new Error('New role is required');
    return api.put(`/api/admin/users/${id}/role`, { role });
  },

  /**
   * Updates a user's enabled status (activation / deactivation).
   * @param {number|string} id - target user ID
   * @param {boolean} enabled - active (true) or deactivated (false)
   * @returns {Promise<Object>} updated AdminUserSummaryResponse
   */
  async updateUserStatus(id, enabled) {
    if (!id) throw new Error('User ID is required');
    if (enabled === undefined) throw new Error('Enabled status is required');
    return api.put(`/api/admin/users/${id}/status`, { enabled: Boolean(enabled) });
  },
};

export default adminUserService;
