import api from './api.js';

/**
 * TaskMatch Notification Service (Stage 11.8)
 * Connects directly to NotificationController endpoints (/api/notifications/**):
 * - User Notifications List (Paginated)
 * - Unread Notifications List (Paginated)
 * - Unread Notifications Count
 * - Mark Notification as Read
 * - Mark All Notifications as Read
 * Access: Authenticated (all roles)
 */

export const NOTIFICATION_TYPES = Object.freeze({
  TASK_ASSIGNED: 'TASK_ASSIGNED',
  TASK_STATUS_CHANGED: 'TASK_STATUS_CHANGED',
  PROJECT_MEMBERSHIP_CHANGED: 'PROJECT_MEMBERSHIP_CHANGED',
  APPLICATION_STATUS_CHANGED: 'APPLICATION_STATUS_CHANGED',
  TEAM_SELECTED: 'TEAM_SELECTED',
});

export function getNotificationTypeLabel(type) {
  switch (type) {
    case NOTIFICATION_TYPES.TASK_ASSIGNED:
      return 'Task Assigned';
    case NOTIFICATION_TYPES.TASK_STATUS_CHANGED:
      return 'Task Status Updated';
    case NOTIFICATION_TYPES.PROJECT_MEMBERSHIP_CHANGED:
      return 'Project Membership';
    case NOTIFICATION_TYPES.APPLICATION_STATUS_CHANGED:
      return 'Application Status';
    case NOTIFICATION_TYPES.TEAM_SELECTED:
      return 'Team Selected';
    default:
      return type ? type.replace(/_/g, ' ') : 'General Alert';
  }
}

export function getNotificationTypeBadgeClass(type) {
  switch (type) {
    case NOTIFICATION_TYPES.TASK_ASSIGNED:
      return 'bg-blue-50 text-blue-700 border-blue-200';
    case NOTIFICATION_TYPES.TASK_STATUS_CHANGED:
      return 'bg-indigo-50 text-indigo-700 border-indigo-200';
    case NOTIFICATION_TYPES.PROJECT_MEMBERSHIP_CHANGED:
      return 'bg-purple-50 text-purple-700 border-purple-200';
    case NOTIFICATION_TYPES.APPLICATION_STATUS_CHANGED:
      return 'bg-emerald-50 text-emerald-700 border-emerald-200';
    case NOTIFICATION_TYPES.TEAM_SELECTED:
      return 'bg-amber-50 text-amber-700 border-amber-200';
    default:
      return 'bg-gray-100 text-gray-700 border-gray-200';
  }
}

export const notificationService = {
  /**
   * Retrieves paginated notifications for the authenticated user.
   * @param {Object} [options]
   * @param {number} [options.page=0]
   * @param {number} [options.size=20]
   * @returns {Promise<Object>} Spring Data Page<NotificationResponse>
   */
  async getNotifications({ page = 0, size = 20 } = {}) {
    const params = new URLSearchParams();
    if (page != null) params.append('page', page);
    if (size != null) params.append('size', size);
    return api.get(`/api/notifications?${params.toString()}`);
  },

  /**
   * Retrieves paginated unread notifications for the authenticated user.
   * @param {Object} [options]
   * @param {number} [options.page=0]
   * @param {number} [options.size=20]
   * @returns {Promise<Object>} Spring Data Page<NotificationResponse>
   */
  async getUnreadNotifications({ page = 0, size = 20 } = {}) {
    const params = new URLSearchParams();
    if (page != null) params.append('page', page);
    if (size != null) params.append('size', size);
    return api.get(`/api/notifications/unread?${params.toString()}`);
  },

  /**
   * Retrieves unread notification count for the authenticated user.
   * @returns {Promise<{ unreadCount: number }>} UnreadNotificationCountResponse
   */
  async getUnreadCount() {
    return api.get('/api/notifications/unread/count');
  },

  /**
   * Marks a specific notification as read.
   * @param {number|string} notificationId
   * @returns {Promise<Object>} NotificationResponse
   */
  async markAsRead(notificationId) {
    return api.patch(`/api/notifications/${notificationId}/read`);
  },

  /**
   * Marks all notifications as read for the authenticated user.
   * @returns {Promise<Object>} MarkNotificationReadResponse
   */
  async markAllAsRead() {
    return api.patch('/api/notifications/read-all');
  },
};

export default notificationService;
