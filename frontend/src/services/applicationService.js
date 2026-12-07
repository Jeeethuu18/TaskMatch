import api from './api.js';

/**
 * TaskMatch Job Application Service (Stage 11.5)
 * Connects directly to backend JobApplicationController (/api/applications).
 */

export const APPLICATION_STATUSES = Object.freeze({
  APPLIED: 'APPLIED',
  UNDER_REVIEW: 'UNDER_REVIEW',
  SHORTLISTED: 'SHORTLISTED',
  REJECTED: 'REJECTED',
  ACCEPTED: 'ACCEPTED',
  WITHDRAWN: 'WITHDRAWN',
});

export const APPLICATION_STATUS_LABELS = Object.freeze({
  APPLIED: 'Applied',
  UNDER_REVIEW: 'Under Review',
  SHORTLISTED: 'Shortlisted',
  REJECTED: 'Rejected',
  ACCEPTED: 'Accepted',
  WITHDRAWN: 'Withdrawn',
});

export function getApplicationStatusLabel(status) {
  return APPLICATION_STATUS_LABELS[status] || status || 'Unknown';
}

/**
 * Determines whether a candidate can withdraw an application.
 * As defined in backend JobApplicationService:
 * APPLIED, UNDER_REVIEW, and SHORTLISTED can transition to WITHDRAWN.
 * Terminal states (REJECTED, ACCEPTED, WITHDRAWN) cannot be withdrawn.
 */
export function canWithdrawApplication(status) {
  return (
    status === APPLICATION_STATUSES.APPLIED ||
    status === APPLICATION_STATUSES.UNDER_REVIEW ||
    status === APPLICATION_STATUSES.SHORTLISTED
  );
}

export const applicationService = {
  /**
   * Submit an application for an open job (CANDIDATE role only).
   * @param {number|string} jobId
   * @returns {Promise<Object>} JobApplicationResponse
   */
  async applyToJob(jobId) {
    return api.post('/api/applications', { jobId: Number(jobId) });
  },

  /**
   * Retrieve all applications submitted by the authenticated candidate.
   * @returns {Promise<Array>} List of JobApplicationResponse
   */
  async getMyApplications() {
    const data = await api.get('/api/applications/my');
    return Array.isArray(data) ? data : [];
  },

  /**
   * Check if candidate has applied for a specific job.
   * Returns null if 404 (candidate has not applied).
   * @param {number|string} jobId
   * @returns {Promise<Object|null>} JobApplicationResponse or null
   */
  async getMyApplicationForJob(jobId) {
    try {
      const data = await api.get(`/api/applications/my/job/${jobId}`);
      return data;
    } catch (err) {
      if (err.status === 404) {
        return null;
      }
      throw err;
    }
  },

  /**
   * Withdraw an active application (CANDIDATE role only).
   * @param {number|string} applicationId
   * @returns {Promise<Object>} JobApplicationResponse
   */
  async withdrawApplication(applicationId) {
    return api.put(`/api/applications/${applicationId}/withdraw`);
  },

  /**
   * Retrieve application by ID (HR / MANAGER / ADMIN).
   * @param {number|string} applicationId
   * @returns {Promise<Object>} JobApplicationResponse
   */
  async getApplicationById(applicationId) {
    return api.get(`/api/applications/${applicationId}`);
  },

  /**
   * Retrieve all applications for a specific job (HR / MANAGER / ADMIN).
   * @param {number|string} jobId
   * @returns {Promise<Array>} List of JobApplicationResponse
   */
  async getApplicationsByJob(jobId) {
    const data = await api.get(`/api/applications/job/${jobId}`);
    return Array.isArray(data) ? data : [];
  },

  /**
   * Update application status (HR / MANAGER).
   * @param {number|string} applicationId
   * @param {string} status
   * @returns {Promise<Object>} JobApplicationResponse
   */
  async updateApplicationStatus(applicationId, status) {
    return api.put(`/api/applications/${applicationId}/status`, { status });
  },
};

export default applicationService;
