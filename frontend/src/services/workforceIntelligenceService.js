import api from './api.js';

/**
 * TaskMatch Workforce Intelligence Service (Stage 11.7)
 * Connects directly to backend workforce intelligence controllers:
 * - TaskSuitabilityController (/api/tasks/...)
 * - TaskDeliveryRiskController & TaskDeliveryRiskRemediationController
 * - TaskSkillMatchController & TaskSkillCoverageController
 * - TaskRebalanceController
 * - WorkloadController (/api/workload/...)
 */

export const DELIVERY_RISK_LEVELS = Object.freeze({
  CRITICAL: 'CRITICAL',
  HIGH: 'HIGH',
  MEDIUM: 'MEDIUM',
  LOW: 'LOW',
});

export const SUITABILITY_STATUSES = Object.freeze({
  SUITABLE: 'SUITABLE',
  CAPACITY_CONSTRAINED: 'CAPACITY_CONSTRAINED',
  SKILL_DEFICIENT: 'SKILL_DEFICIENT',
  UNSUITABLE: 'UNSUITABLE',
  ALREADY_ASSIGNED: 'ALREADY_ASSIGNED',
});

export const CAPACITY_STATUSES = Object.freeze({
  AVAILABLE: 'AVAILABLE',
  NEAR_CAPACITY: 'NEAR_CAPACITY',
  AT_CAPACITY: 'AT_CAPACITY',
  OVER_CAPACITY: 'OVER_CAPACITY',
});

export const AVAILABILITY_STATUSES = Object.freeze({
  AVAILABLE: 'AVAILABLE',
  LIMITED: 'LIMITED',
  UNAVAILABLE: 'UNAVAILABLE',
  OVER_CAPACITY: 'OVER_CAPACITY',
});

export function getDeliveryRiskBadgeClass(level) {
  switch (level) {
    case DELIVERY_RISK_LEVELS.CRITICAL:
      return 'bg-rose-100 text-rose-800 border-rose-300';
    case DELIVERY_RISK_LEVELS.HIGH:
      return 'bg-amber-100 text-amber-800 border-amber-300';
    case DELIVERY_RISK_LEVELS.MEDIUM:
      return 'bg-yellow-100 text-yellow-800 border-yellow-300';
    case DELIVERY_RISK_LEVELS.LOW:
    default:
      return 'bg-emerald-100 text-emerald-800 border-emerald-300';
  }
}

export function getSuitabilityBadgeClass(status) {
  switch (status) {
    case SUITABILITY_STATUSES.SUITABLE:
      return 'bg-emerald-100 text-emerald-800 border-emerald-300';
    case SUITABILITY_STATUSES.CAPACITY_CONSTRAINED:
      return 'bg-amber-100 text-amber-800 border-amber-300';
    case SUITABILITY_STATUSES.SKILL_DEFICIENT:
      return 'bg-orange-100 text-orange-800 border-orange-300';
    case SUITABILITY_STATUSES.ALREADY_ASSIGNED:
      return 'bg-blue-100 text-blue-800 border-blue-300';
    case SUITABILITY_STATUSES.UNSUITABLE:
    default:
      return 'bg-rose-100 text-rose-800 border-rose-300';
  }
}

export function getCapacityBadgeClass(status) {
  switch (status) {
    case CAPACITY_STATUSES.AVAILABLE:
      return 'bg-emerald-100 text-emerald-800 border-emerald-300';
    case CAPACITY_STATUSES.NEAR_CAPACITY:
      return 'bg-yellow-100 text-yellow-800 border-yellow-300';
    case CAPACITY_STATUSES.AT_CAPACITY:
      return 'bg-amber-100 text-amber-800 border-amber-300';
    case CAPACITY_STATUSES.OVER_CAPACITY:
    default:
      return 'bg-rose-100 text-rose-800 border-rose-300';
  }
}

export function getAvailabilityBadgeClass(status) {
  switch (status) {
    case AVAILABILITY_STATUSES.AVAILABLE:
      return 'bg-emerald-100 text-emerald-800 border-emerald-300';
    case AVAILABILITY_STATUSES.LIMITED:
      return 'bg-yellow-100 text-yellow-800 border-yellow-300';
    case AVAILABILITY_STATUSES.UNAVAILABLE:
      return 'bg-amber-100 text-amber-800 border-amber-300';
    case AVAILABILITY_STATUSES.OVER_CAPACITY:
    default:
      return 'bg-rose-100 text-rose-800 border-rose-300';
  }
}

export const workforceIntelligenceService = {
  /**
   * Retrieves candidate suitability assessments for a task (HR / MANAGER / ADMIN).
   * @param {number|string} taskId
   * @param {Object} [options]
   * @param {number} [options.capacityThreshold=40]
   * @param {boolean} [options.availableOnly=false]
   * @param {boolean} [options.fullyQualifiedOnly=false]
   * @param {number} [options.minMatchPercentage]
   * @returns {Promise<Array>} List of TaskAssignmentSuitabilityResponse
   */
  async getTaskCandidateSuitability(taskId, options = {}) {
    const params = new URLSearchParams();
    if (options.capacityThreshold != null) params.append('capacityThreshold', options.capacityThreshold);
    if (options.availableOnly) params.append('availableOnly', 'true');
    if (options.fullyQualifiedOnly) params.append('fullyQualifiedOnly', 'true');
    if (options.minMatchPercentage != null) params.append('minMatchPercentage', options.minMatchPercentage);
    const query = params.toString();
    const endpoint = query
      ? `/api/tasks/${taskId}/suitability?${query}`
      : `/api/tasks/${taskId}/suitability`;
    const data = await api.get(endpoint);
    return Array.isArray(data) ? data : [];
  },

  /**
   * Retrieves current authenticated employee's suitability for a specific task (EMPLOYEE).
   * @param {number|string} taskId
   * @param {number} [capacityThreshold=40]
   * @returns {Promise<Object>} TaskAssignmentSuitabilityResponse
   */
  async getMyTaskSuitability(taskId, capacityThreshold = 40) {
    return api.get(`/api/tasks/${taskId}/suitability/my?capacityThreshold=${capacityThreshold}`);
  },

  /**
   * Retrieves current authenticated employee's suitability across tasks (EMPLOYEE).
   * @param {Object} [options]
   * @returns {Promise<Array>} List of EmployeeTaskSuitabilityResponse
   */
  async getMyAllTasksSuitability(options = {}) {
    const params = new URLSearchParams();
    if (options.capacityThreshold != null) params.append('capacityThreshold', options.capacityThreshold);
    if (options.status) params.append('status', options.status);
    if (options.priority) params.append('priority', options.priority);
    if (options.unassignedOnly) params.append('unassignedOnly', 'true');
    if (options.fitsCapacityOnly) params.append('fitsCapacityOnly', 'true');
    if (options.fullyQualifiedOnly) params.append('fullyQualifiedOnly', 'true');
    if (options.minMatchPercentage != null) params.append('minMatchPercentage', options.minMatchPercentage);
    const query = params.toString();
    const endpoint = query
      ? `/api/tasks/my/suitability?${query}`
      : '/api/tasks/my/suitability';
    const data = await api.get(endpoint);
    return Array.isArray(data) ? data : [];
  },

  /**
   * Retrieves delivery risk assessment for a specific task (HR / MANAGER / ADMIN).
   * @param {number|string} taskId
   * @param {number} [capacityThreshold=40]
   * @param {number} [imminentDueDays=3]
   * @returns {Promise<Object>} TaskDeliveryRiskResponse
   */
  async getTaskDeliveryRisk(taskId, capacityThreshold = 40, imminentDueDays = 3) {
    return api.get(
      `/api/tasks/${taskId}/delivery-risk?capacityThreshold=${capacityThreshold}&imminentDueDays=${imminentDueDays}`
    );
  },

  /**
   * Retrieves delivery risk for all active tasks with optional filters (HR / MANAGER / ADMIN).
   * @param {Object} [options]
   * @returns {Promise<Array>} List of TaskDeliveryRiskResponse
   */
  async getAllTasksDeliveryRisk(options = {}) {
    const params = new URLSearchParams();
    if (options.riskLevel) params.append('riskLevel', options.riskLevel);
    if (options.priority) params.append('priority', options.priority);
    if (options.assigned != null) params.append('assigned', options.assigned);
    if (options.capacityThreshold != null) params.append('capacityThreshold', options.capacityThreshold);
    if (options.imminentDueDays != null) params.append('imminentDueDays', options.imminentDueDays);
    const query = params.toString();
    const endpoint = query
      ? `/api/tasks/delivery-risk?${query}`
      : '/api/tasks/delivery-risk';
    const data = await api.get(endpoint);
    return Array.isArray(data) ? data : [];
  },

  /**
   * Retrieves portfolio delivery health summary (HR / MANAGER / ADMIN).
   * @param {number} [capacityThreshold=40]
   * @param {number} [imminentDueDays=3]
   * @returns {Promise<Object>} PortfolioDeliveryHealthSummaryResponse
   */
  async getDeliveryRiskSummary(capacityThreshold = 40, imminentDueDays = 3) {
    return api.get(
      `/api/tasks/delivery-risk/summary?capacityThreshold=${capacityThreshold}&imminentDueDays=${imminentDueDays}`
    );
  },

  /**
   * Retrieves remediation plan options for a task at delivery risk (HR / MANAGER / ADMIN).
   * @param {number|string} taskId
   * @returns {Promise<Object>} TaskRiskRemediationPlanResponse
   */
  async getTaskDeliveryRiskRemediation(taskId) {
    return api.get(`/api/tasks/${taskId}/delivery-risk/remediation`);
  },

  /**
   * Retrieves skill match details for authenticated employee on a task (EMPLOYEE).
   * @param {number|string} taskId
   * @returns {Promise<Object>} TaskSkillMatchResponse
   */
  async getMyTaskSkillMatch(taskId) {
    return api.get(`/api/tasks/${taskId}/match/my`);
  },

  /**
   * Retrieves skill match details for a specific employee on a task (HR / MANAGER / ADMIN).
   * @param {number|string} taskId
   * @param {number|string} employeeId
   * @returns {Promise<Object>} TaskSkillMatchResponse
   */
  async getEmployeeTaskSkillMatch(taskId, employeeId) {
    return api.get(`/api/tasks/${taskId}/match/${employeeId}`);
  },

  /**
   * Finds matching employees for a task based on skill requirements (HR / MANAGER / ADMIN).
   * @param {number|string} taskId
   * @param {Object} [options]
   * @returns {Promise<Array>} List of TaskSkillMatchResponse
   */
  async getTaskMatchingEmployees(taskId, options = {}) {
    const params = new URLSearchParams();
    if (options.minMatchPercentage != null) params.append('minMatchPercentage', options.minMatchPercentage);
    if (options.fullyQualifiedOnly) params.append('fullyQualifiedOnly', 'true');
    const query = params.toString();
    const endpoint = query
      ? `/api/tasks/${taskId}/matches?${query}`
      : `/api/tasks/${taskId}/matches`;
    const data = await api.get(endpoint);
    return Array.isArray(data) ? data : [];
  },

  /**
   * Retrieves workload capacity metrics for a specific employee (HR / MANAGER / ADMIN).
   * @param {number|string} employeeId
   * @returns {Promise<Object>} EmployeeWorkloadCapacity
   */
  async getEmployeeWorkload(employeeId) {
    return api.get(`/api/workload/employees/${employeeId}`);
  },

  /**
   * Retrieves bulk workload capacity snapshots for all employees (HR / MANAGER / ADMIN).
   * @returns {Promise<Array>} List of EmployeeWorkloadCapacity
   */
  async getAllEmployeeWorkloads() {
    const data = await api.get('/api/workload/employees');
    return Array.isArray(data) ? data : [];
  },

  /**
   * Retrieves current availability metrics for a specific employee (HR / MANAGER / ADMIN).
   * @param {number|string} employeeId
   * @returns {Promise<Object>} EmployeeAvailability
   */
  async getEmployeeAvailability(employeeId) {
    return api.get(`/api/workload/employees/${employeeId}/availability`);
  },

  /**
   * Retrieves bulk availability snapshots for all employees (HR / MANAGER / ADMIN).
   * @returns {Promise<Array>} List of EmployeeAvailability
   */
  async getAllEmployeeAvailability() {
    const data = await api.get('/api/workload/employees/availability');
    return Array.isArray(data) ? data : [];
  },

  /**
   * Retrieves skill coverage analysis across tasks (HR / MANAGER / ADMIN).
   * @param {number} [capacityThreshold=40]
   * @returns {Promise<Array>} List of SkillCoverageResponse
   */
  async getSkillCoverage(capacityThreshold = 40) {
    const data = await api.get(`/api/tasks/skills/coverage?capacityThreshold=${capacityThreshold}`);
    return Array.isArray(data) ? data : [];
  },

  /**
   * Retrieves unstaffable tasks requiring attention (HR / MANAGER / ADMIN).
   * @returns {Promise<Array>} List of UnstaffableTaskResponse
   */
  async getUnstaffableTasks() {
    const data = await api.get('/api/tasks/unstaffable');
    return Array.isArray(data) ? data : [];
  },
};

export default workforceIntelligenceService;
