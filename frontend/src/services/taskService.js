import api from './api.js';

/**
 * TaskMatch Task Service (Stage 11.6)
 * Connects directly to TaskController, ProjectTaskController, and TaskAssignmentController.
 */

export const TASK_STATUSES = Object.freeze({
  TODO: 'TODO',
  IN_PROGRESS: 'IN_PROGRESS',
  COMPLETED: 'COMPLETED',
  CANCELLED: 'CANCELLED',
});

export const TASK_PRIORITIES = Object.freeze({
  LOW: 'LOW',
  MEDIUM: 'MEDIUM',
  HIGH: 'HIGH',
  CRITICAL: 'CRITICAL',
});

export function getTaskStatusLabel(status) {
  switch (status) {
    case TASK_STATUSES.TODO:
      return 'To Do';
    case TASK_STATUSES.IN_PROGRESS:
      return 'In Progress';
    case TASK_STATUSES.COMPLETED:
      return 'Completed';
    case TASK_STATUSES.CANCELLED:
      return 'Cancelled';
    default:
      return status || 'Unknown';
  }
}

export function getTaskPriorityLabel(priority) {
  switch (priority) {
    case TASK_PRIORITIES.LOW:
      return 'Low';
    case TASK_PRIORITIES.MEDIUM:
      return 'Medium';
    case TASK_PRIORITIES.HIGH:
      return 'High';
    case TASK_PRIORITIES.CRITICAL:
      return 'Critical';
    default:
      return priority || 'Medium';
  }
}

export const taskService = {
  /**
   * Fetch all tasks across projects (authenticated).
   * @returns {Promise<Array>} List of TaskResponse
   */
  async getAllTasks() {
    const data = await api.get('/api/tasks');
    return Array.isArray(data) ? data : [];
  },

  /**
   * Filter tasks by status and/or priority (authenticated).
   * @param {{ status?: string, priority?: string }} [filters]
   * @returns {Promise<Array>} List of TaskResponse
   */
  async filterTasks(filters = {}) {
    const params = new URLSearchParams();
    if (filters.status && filters.status !== 'ALL') {
      params.append('status', filters.status);
    }
    if (filters.priority && filters.priority !== 'ALL') {
      params.append('priority', filters.priority);
    }
    const query = params.toString();
    const endpoint = query ? `/api/tasks/filter?${query}` : '/api/tasks';
    const data = await api.get(endpoint);
    return Array.isArray(data) ? data : [];
  },

  /**
   * Fetch unassigned tasks (authenticated).
   * @returns {Promise<Array>} List of TaskResponse
   */
  async getUnassignedTasks() {
    const data = await api.get('/api/tasks/unassigned');
    return Array.isArray(data) ? data : [];
  },

  /**
   * Fetch a single task by ID (authenticated).
   * @param {number|string} taskId
   * @returns {Promise<Object>} TaskResponse
   */
  async getTaskById(taskId) {
    return api.get(`/api/tasks/${taskId}`);
  },

  /**
   * Fetch tasks for a specific project (authenticated).
   * @param {number|string} projectId
   * @param {string} [status]
   * @returns {Promise<Array>} List of TaskResponse
   */
  async getProjectTasks(projectId, status) {
    const params = new URLSearchParams();
    if (status && status !== 'ALL') {
      params.append('status', status);
    }
    const query = params.toString();
    const endpoint = query
      ? `/api/projects/${projectId}/tasks?${query}`
      : `/api/projects/${projectId}/tasks`;
    const data = await api.get(endpoint);
    return Array.isArray(data) ? data : [];
  },

  /**
   * Create a task scoped to a project (HR / MANAGER / ADMIN).
   * @param {number|string} projectId
   * @param {{ title: string, description?: string, status: string, priority: string, estimatedHours?: number, dueDate?: string }} payload
   * @returns {Promise<Object>} TaskResponse
   */
  async createProjectTask(projectId, payload) {
    return api.post(`/api/projects/${projectId}/tasks`, payload);
  },

  /**
   * Create a task directly (HR / MANAGER).
   * @param {{ title: string, description?: string, status: string, priority: string, estimatedHours?: number, dueDate?: string, projectId?: number }} payload
   * @returns {Promise<Object>} TaskResponse
   */
  async createTask(payload) {
    return api.post('/api/tasks', payload);
  },

  /**
   * Update an existing task (HR / MANAGER).
   * @param {number|string} taskId
   * @param {{ title: string, description?: string, status: string, priority: string, estimatedHours?: number, dueDate?: string, projectId?: number }} payload
   * @returns {Promise<Object>} TaskResponse
   */
  async updateTask(taskId, payload) {
    return api.put(`/api/tasks/${taskId}`, payload);
  },

  /**
   * Update task status (HR / MANAGER).
   * @param {number|string} taskId
   * @param {string} status
   * @returns {Promise<Object>} TaskResponse
   */
  async updateTaskStatus(taskId, status) {
    return api.put(`/api/tasks/${taskId}/status`, { status });
  },

  /**
   * Update task execution progress and status (EMPLOYEE / HR / MANAGER / ADMIN).
   * @param {number|string} taskId
   * @param {{ status: string, progressPercentage?: number }} payload
   * @returns {Promise<Object>} TaskResponse
   */
  async updateTaskExecution(taskId, payload) {
    return api.put(`/api/tasks/${taskId}/execution`, payload);
  },

  /**
   * Delete a task (HR / MANAGER).
   * @param {number|string} taskId
   * @returns {Promise<void>}
   */
  async deleteTask(taskId) {
    return api.delete(`/api/tasks/${taskId}`);
  },

  /**
   * Fetch assigned tasks for the authenticated employee (EMPLOYEE).
   * @param {string} [status]
   * @returns {Promise<Array>} List of EmployeeTaskResponse
   */
  async getMyTasks(status) {
    const params = new URLSearchParams();
    if (status && status !== 'ALL') {
      params.append('status', status);
    }
    const query = params.toString();
    const endpoint = query ? `/api/tasks/my?${query}` : '/api/tasks/my';
    const data = await api.get(endpoint);
    return Array.isArray(data) ? data : [];
  },

  /**
   * Fetch authenticated employee's workload summary (EMPLOYEE).
   * @param {number} [capacityThreshold=40]
   * @returns {Promise<Object>} EmployeeWorkloadResponse
   */
  async getMyWorkload(capacityThreshold = 40) {
    return api.get(`/api/tasks/my/workload?capacityThreshold=${capacityThreshold}`);
  },

  /**
   * Quick status update for employee's own task (EMPLOYEE).
   * @param {number|string} taskId
   * @param {string} status
   * @returns {Promise<Object>} EmployeeTaskResponse
   */
  async updateMyTaskStatus(taskId, status) {
    return api.put(`/api/tasks/my/${taskId}/status`, { status });
  },

  /**
   * Fetch assignments for a task (authenticated).
   * @param {number|string} taskId
   * @returns {Promise<Array>} List of TaskAssignmentResponse
   */
  async getTaskAssignments(taskId) {
    const data = await api.get(`/api/task-assignments/task/${taskId}`);
    return Array.isArray(data) ? data : [];
  },

  /**
   * Assign an employee to a task (HR / MANAGER).
   * @param {number|string} taskId
   * @param {number|string} employeeId
   * @returns {Promise<Object>} TaskAssignmentResponse
   */
  async assignEmployeeToTask(taskId, employeeId) {
    return api.post('/api/task-assignments', {
      taskId: Number(taskId),
      employeeId: Number(employeeId),
    });
  },

  /**
   * Unassign an employee from a task (HR / MANAGER).
   * @param {number|string} taskId
   * @param {number|string} employeeId
   * @returns {Promise<void>}
   */
  async unassignEmployeeFromTask(taskId, employeeId) {
    return api.delete(`/api/task-assignments/task/${taskId}/employee/${employeeId}`);
  },
};

export default taskService;
