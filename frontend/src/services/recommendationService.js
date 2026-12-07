import api from './api.js';

/**
 * TaskMatch Recommendation Service (Stage 11.7)
 * Connects directly to RecommendationController endpoints:
 * - Candidate recommendations for jobs (Standard & experimental KNN)
 * - Candidate recommendation evaluation & readiness
 * - Employee recommendations for tasks
 * - Recommendation history and feedback auditing
 */

export const RECOMMENDATION_FEEDBACK_STATUSES = Object.freeze({
  NONE: 'NONE',
  ACCEPTED: 'ACCEPTED',
  REJECTED: 'REJECTED',
  IGNORED: 'IGNORED',
});

export const RECOMMENDATION_TARGET_TYPES = Object.freeze({
  JOB: 'JOB',
  TASK: 'TASK',
  PROJECT: 'PROJECT',
});

export const RECOMMENDATION_SUBJECT_TYPES = Object.freeze({
  CANDIDATE: 'CANDIDATE',
  EMPLOYEE: 'EMPLOYEE',
});

export const RECOMMENDATION_READINESS_STATUSES = Object.freeze({
  READY: 'READY',
  NOT_READY: 'NOT_READY',
});

export const RECOMMENDATION_PRODUCTION_DECISIONS = Object.freeze({
  CURRENT_PRODUCTION: 'CURRENT_PRODUCTION',
  READY_FOR_CONTROLLED_PROMOTION_REVIEW: 'READY_FOR_CONTROLLED_PROMOTION_REVIEW',
  REMAIN_ON_CURRENT_PRODUCTION_STRATEGY: 'REMAIN_ON_CURRENT_PRODUCTION_STRATEGY',
  INSUFFICIENT_EVALUATION_DATA: 'INSUFFICIENT_EVALUATION_DATA',
});

export function getFeedbackStatusLabel(status) {
  switch (status) {
    case RECOMMENDATION_FEEDBACK_STATUSES.ACCEPTED:
      return 'Accepted';
    case RECOMMENDATION_FEEDBACK_STATUSES.REJECTED:
      return 'Rejected';
    case RECOMMENDATION_FEEDBACK_STATUSES.IGNORED:
      return 'Ignored';
    case RECOMMENDATION_FEEDBACK_STATUSES.NONE:
    default:
      return 'Pending Review';
  }
}

export function getFeedbackStatusBadgeClass(status) {
  switch (status) {
    case RECOMMENDATION_FEEDBACK_STATUSES.ACCEPTED:
      return 'bg-emerald-50 text-emerald-700 border-emerald-200';
    case RECOMMENDATION_FEEDBACK_STATUSES.REJECTED:
      return 'bg-rose-50 text-rose-700 border-rose-200';
    case RECOMMENDATION_FEEDBACK_STATUSES.IGNORED:
      return 'bg-gray-100 text-gray-700 border-gray-200';
    case RECOMMENDATION_FEEDBACK_STATUSES.NONE:
    default:
      return 'bg-amber-50 text-amber-700 border-amber-200';
  }
}

export function getReadinessStatusBadgeClass(status) {
  switch (status) {
    case RECOMMENDATION_READINESS_STATUSES.READY:
      return 'bg-emerald-100 text-emerald-800 border-emerald-300';
    case RECOMMENDATION_READINESS_STATUSES.NOT_READY:
    default:
      return 'bg-amber-100 text-amber-800 border-amber-300';
  }
}

export const recommendationService = {
  /**
   * Retrieves personalized, ranked recommended open jobs for the authenticated candidate (CANDIDATE).
   * Identity is derived strictly from the authenticated principal; no candidateId is transmitted.
   * @param {Object} [options]
   * @param {number} [options.limit=10]
   * @returns {Promise<Object>} CandidateJobRecommendationResult
   */
  async getMyRecommendedJobs(options = {}) {
    const params = new URLSearchParams();
    if (options.limit != null) params.append('limit', options.limit);
    const query = params.toString();
    const endpoint = query
      ? `/api/recommendations/jobs/my?${query}`
      : '/api/recommendations/jobs/my';
    return api.get(endpoint);
  },

  /**
   * Retrieves ranked candidate recommendations for a job (HR / MANAGER / ADMIN).
   * @param {number|string} jobId
   * @param {Object} [options]
   * @param {number} [options.limit]
   * @param {Array<string>} [options.skills]
   * @param {number} [options.minExperience]
   * @returns {Promise<Object>} RecommendationResult
   */
  async getCandidateRecommendations(jobId, options = {}) {
    const params = new URLSearchParams();
    if (options.limit) params.append('limit', options.limit);
    if (options.minExperience != null) params.append('minExperience', options.minExperience);
    if (options.skills && options.skills.length > 0) {
      options.skills.forEach((s) => params.append('skills', s));
    }
    const query = params.toString();
    const endpoint = query
      ? `/api/recommendations/jobs/${jobId}/candidates?${query}`
      : `/api/recommendations/jobs/${jobId}/candidates`;
    return api.get(endpoint);
  },

  /**
   * Retrieves experimental KNN-based candidate ranking for a job (HR / MANAGER / ADMIN).
   * @param {number|string} jobId
   * @param {Object} [options]
   * @param {number} [options.limit]
   * @param {Array<string>} [options.skills]
   * @param {number} [options.minExperience]
   * @param {string} [options.location]
   * @param {Array<string>} [options.keywords]
   * @returns {Promise<Object>} JobCandidateKnnRankingResult
   */
  async getKnnCandidateRecommendations(jobId, options = {}) {
    const params = new URLSearchParams();
    if (options.limit) params.append('limit', options.limit);
    if (options.minExperience != null) params.append('minExperience', options.minExperience);
    if (options.location) params.append('location', options.location);
    if (options.skills && options.skills.length > 0) {
      options.skills.forEach((s) => params.append('skills', s));
    }
    if (options.keywords && options.keywords.length > 0) {
      options.keywords.forEach((k) => params.append('keywords', k));
    }
    const query = params.toString();
    const endpoint = query
      ? `/api/recommendations/jobs/${jobId}/candidates/knn?${query}`
      : `/api/recommendations/jobs/${jobId}/candidates/knn`;
    return api.get(endpoint);
  },

  /**
   * Evaluates and compares production vs KNN candidate recommendations (HR / MANAGER / ADMIN).
   * @param {number|string} jobId
   * @param {number} [limit=10]
   * @returns {Promise<Object>} CandidateRecommendationEvaluationResult
   */
  async evaluateCandidateRecommendations(jobId, limit = 10) {
    const params = new URLSearchParams();
    if (limit) params.append('limit', limit);
    const query = params.toString();
    const endpoint = query
      ? `/api/recommendations/jobs/${jobId}/candidates/evaluation?${query}`
      : `/api/recommendations/jobs/${jobId}/candidates/evaluation`;
    return api.get(endpoint);
  },

  /**
   * Retrieves production readiness assessment for experimental recommendation strategies.
   * @param {Object} [options]
   * @param {string} [options.strategy='CANDIDATE_JOB_KNN']
   * @param {number|string} [options.jobId]
   * @param {number} [options.limit=10]
   * @returns {Promise<Object>} RecommendationStrategyReadinessResult
   */
  async getRecommendationReadiness(options = {}) {
    const params = new URLSearchParams();
    if (options.strategy) params.append('strategy', options.strategy);
    if (options.jobId) params.append('jobId', options.jobId);
    if (options.limit) params.append('limit', options.limit);
    const query = params.toString();
    const endpoint = query
      ? `/api/recommendations/readiness?${query}`
      : '/api/recommendations/readiness';
    return api.get(endpoint);
  },

  /**
   * Retrieves ranked employee recommendations for a task (HR / MANAGER / ADMIN).
   * @param {number|string} taskId
   * @param {number} [limit]
   * @returns {Promise<Object>} RecommendationResult
   */
  async getEmployeeTaskRecommendations(taskId, limit) {
    const params = new URLSearchParams();
    if (limit) params.append('limit', limit);
    const query = params.toString();
    const endpoint = query
      ? `/api/recommendations/tasks/${taskId}/employees?${query}`
      : `/api/recommendations/tasks/${taskId}/employees`;
    return api.get(endpoint);
  },

  /**
   * Retrieves recommendation history snapshot records with optional filtering (HR / MANAGER / ADMIN).
   * @param {Object} [filters]
   * @param {string} [filters.strategy]
   * @param {string} [filters.targetType]
   * @param {number|string} [filters.targetId]
   * @param {string} [filters.subjectType]
   * @param {number|string} [filters.subjectId]
   * @param {string} [filters.feedbackStatus]
   * @returns {Promise<Array>} List of RecommendationHistoryResponse
   */
  async getRecommendationHistory(filters = {}) {
    const params = new URLSearchParams();
    if (filters.strategy) params.append('strategy', filters.strategy);
    if (filters.targetType) params.append('targetType', filters.targetType);
    if (filters.targetId) params.append('targetId', filters.targetId);
    if (filters.subjectType) params.append('subjectType', filters.subjectType);
    if (filters.subjectId) params.append('subjectId', filters.subjectId);
    if (filters.feedbackStatus && filters.feedbackStatus !== 'ALL') {
      params.append('feedbackStatus', filters.feedbackStatus);
    }
    const query = params.toString();
    const endpoint = query
      ? `/api/recommendations/history?${query}`
      : '/api/recommendations/history';
    const data = await api.get(endpoint);
    return Array.isArray(data) ? data : [];
  },

  /**
   * Retrieves a single recommendation history record by ID (HR / MANAGER / ADMIN).
   * @param {number|string} historyId
   * @returns {Promise<Object>} RecommendationHistoryResponse
   */
  async getRecommendationHistoryById(historyId) {
    return api.get(`/api/recommendations/history/${historyId}`);
  },

  /**
   * Records or updates user evaluation feedback on an existing recommendation history record (HR / MANAGER / ADMIN).
   * @param {number|string} historyId
   * @param {Object} payload
   * @param {string} payload.status - 'ACCEPTED' | 'REJECTED' | 'IGNORED'
   * @param {string} [payload.comment]
   * @returns {Promise<Object>} RecommendationHistoryResponse
   */
  async submitRecommendationFeedback(historyId, payload) {
    return api.post(`/api/recommendations/history/${historyId}/feedback`, {
      status: payload.status,
      comment: payload.comment || null,
    });
  },

  /**
   * Retrieves recommendation quality and strategy analytics (HR / MANAGER / ADMIN).
   * @param {Object} [filters]
   * @returns {Promise<Object>} RecommendationAnalyticsResponse
   */
  async getRecommendationAnalytics(filters = {}) {
    const params = new URLSearchParams();
    if (filters.strategy) params.append('strategy', filters.strategy);
    if (filters.targetType) params.append('targetType', filters.targetType);
    if (filters.targetId) params.append('targetId', filters.targetId);
    if (filters.subjectType) params.append('subjectType', filters.subjectType);
    if (filters.subjectId) params.append('subjectId', filters.subjectId);
    if (filters.feedbackStatus) params.append('feedbackStatus', filters.feedbackStatus);
    const query = params.toString();
    const endpoint = query
      ? `/api/recommendations/analytics?${query}`
      : '/api/recommendations/analytics';
    return api.get(endpoint);
  },
};

export default recommendationService;
