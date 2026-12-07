import api from './api.js';

/**
 * TaskMatch Job Service (Stage 11.5)
 * Connects directly to backend JobController (/api/jobs).
 */

export const JOB_STATUSES = Object.freeze({
  OPEN: 'OPEN',
  CLOSED: 'CLOSED',
  DRAFT: 'DRAFT',
});

export const EMPLOYMENT_TYPES = Object.freeze({
  FULL_TIME: 'FULL_TIME',
  PART_TIME: 'PART_TIME',
  CONTRACT: 'CONTRACT',
  INTERNSHIP: 'INTERNSHIP',
  FREELANCE: 'FREELANCE',
});

export const EMPLOYMENT_TYPE_LABELS = Object.freeze({
  FULL_TIME: 'Full-time',
  PART_TIME: 'Part-time',
  CONTRACT: 'Contract',
  INTERNSHIP: 'Internship',
  FREELANCE: 'Freelance',
});

export function getEmploymentTypeLabel(type) {
  return EMPLOYMENT_TYPE_LABELS[type] || type || 'Not specified';
}

export function getJobStatusLabel(status) {
  switch (status) {
    case JOB_STATUSES.OPEN:
      return 'Open';
    case JOB_STATUSES.CLOSED:
      return 'Closed';
    case JOB_STATUSES.DRAFT:
      return 'Draft';
    default:
      return status || 'Unknown';
  }
}

export const jobService = {
  /**
   * Fetch all jobs.
   * @returns {Promise<Array>} List of JobResponse
   */
  async getAllJobs() {
    const data = await api.get('/api/jobs');
    return Array.isArray(data) ? data : [];
  },

  /**
   * Fetch single job by ID.
   * @param {number|string} jobId
   * @returns {Promise<Object>} JobResponse
   */
  async getJobById(jobId) {
    return api.get(`/api/jobs/${jobId}`);
  },

  /**
   * Filter jobs by status and/or employment type using backend /api/jobs/filter.
   * @param {string} [status]
   * @param {string} [employmentType]
   * @returns {Promise<Array>} List of JobResponse
   */
  async filterJobs(status, employmentType) {
    const params = new URLSearchParams();
    if (status && status !== 'ALL') {
      params.append('status', status);
    }
    if (employmentType && employmentType !== 'ALL') {
      params.append('employmentType', employmentType);
    }

    const queryString = params.toString();
    const endpoint = queryString ? `/api/jobs/filter?${queryString}` : '/api/jobs';
    const data = await api.get(endpoint);
    return Array.isArray(data) ? data : [];
  },

  /**
   * Create a new job vacancy (HR / MANAGER).
   * @param {{ title: string, description: string, location?: string, employmentType: string, status: string }} payload
   * @returns {Promise<Object>} JobResponse
   */
  async createJob(payload) {
    return api.post('/api/jobs', payload);
  },

  /**
   * Update an existing job vacancy (HR / MANAGER).
   * @param {number|string} jobId
   * @param {{ title: string, description: string, location?: string, employmentType: string, status: string }} payload
   * @returns {Promise<Object>} JobResponse
   */
  async updateJob(jobId, payload) {
    return api.put(`/api/jobs/${jobId}`, payload);
  },

  /**
   * Transition job status to OPEN (HR / MANAGER).
   * @param {number|string} jobId
   * @returns {Promise<Object>} JobResponse
   */
  async openJob(jobId) {
    return api.put(`/api/jobs/${jobId}/open`);
  },

  /**
   * Transition job status to CLOSED (HR / MANAGER).
   * @param {number|string} jobId
   * @returns {Promise<Object>} JobResponse
   */
  async closeJob(jobId) {
    return api.put(`/api/jobs/${jobId}/close`);
  },
};

export default jobService;
