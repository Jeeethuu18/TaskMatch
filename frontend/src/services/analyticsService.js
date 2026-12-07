import api from './api.js';

/**
 * TaskMatch Workforce & Operational Analytics Service (Stage 11.8)
 * Connects directly to AnalyticsController endpoints (/api/analytics/**):
 * - Comprehensive Operational Overview
 * - Workforce Headcount by Roles
 * - Job Postings & Lifecycle Analytics
 * - Candidate Application Pipeline Analytics
 * - Project Portfolio Analytics
 * - Task Execution & Progress Analytics
 * - Employee Workload & Capacity Analytics
 */

export const analyticsService = {
  /**
   * Retrieves comprehensive aggregate operational overview across all major domains.
   * Access: HR, MANAGER, ADMIN
   * @returns {Promise<Object>} AnalyticsOverviewResponse
   */
  async getOverviewAnalytics() {
    return api.get('/api/analytics/overview');
  },

  /**
   * Retrieves workforce headcount metrics broken down by organizational roles.
   * Access: HR, MANAGER, ADMIN
   * @returns {Promise<Object>} WorkforceAnalytics
   */
  async getWorkforceAnalytics() {
    return api.get('/api/analytics/workforce');
  },

  /**
   * Retrieves job postings metrics and publication lifecycle counts.
   * Access: HR, MANAGER, ADMIN
   * @returns {Promise<Object>} JobAnalytics
   */
  async getJobAnalytics() {
    return api.get('/api/analytics/jobs');
  },

  /**
   * Retrieves candidate job application pipeline metrics, optionally filtered by job ID.
   * Access: HR, MANAGER, ADMIN
   * @param {number|string} [jobId] - Optional job ID to filter applications
   * @returns {Promise<Object>} ApplicationAnalytics
   */
  async getApplicationAnalytics(jobId) {
    const endpoint = jobId != null && jobId !== ''
      ? `/api/analytics/applications?jobId=${encodeURIComponent(jobId)}`
      : '/api/analytics/applications';
    return api.get(endpoint);
  },

  /**
   * Retrieves project portfolio metrics and lifecycle status distribution.
   * Access: HR, MANAGER, ADMIN
   * @returns {Promise<Object>} ProjectAnalytics
   */
  async getProjectAnalytics() {
    return api.get('/api/analytics/projects');
  },

  /**
   * Retrieves task execution metrics, completion rates, and overdue counts,
   * optionally filtered by project ID.
   * Access: HR, MANAGER, ADMIN
   * @param {number|string} [projectId] - Optional project ID to filter tasks
   * @returns {Promise<Object>} TaskAnalytics
   */
  async getTaskAnalytics(projectId) {
    const endpoint = projectId != null && projectId !== ''
      ? `/api/analytics/tasks?projectId=${encodeURIComponent(projectId)}`
      : '/api/analytics/tasks';
    return api.get(endpoint);
  },

  /**
   * Retrieves aggregate employee workload and capacity utilization metrics,
   * optionally filtered by project ID.
   * Access: HR, MANAGER, ADMIN
   * @param {number|string} [projectId] - Optional project ID to filter workload
   * @returns {Promise<Object>} WorkloadAnalytics
   */
  async getWorkloadAnalytics(projectId) {
    const endpoint = projectId != null && projectId !== ''
      ? `/api/analytics/workload?projectId=${encodeURIComponent(projectId)}`
      : '/api/analytics/workload';
    return api.get(endpoint);
  },
};

export default analyticsService;
