import { ROLES } from '../utils/roles.js';

/**
 * Centralized Role-Aware Navigation Configuration
 * Designed to easily support all platform workflows (Jobs, Applications, Projects, Tasks, Recommendations, Analytics, Notifications)
 * without hardcoding role logic across layout components.
 */

export const NAVIGATION_ITEMS = {
  [ROLES.CANDIDATE]: [
    {
      name: 'Dashboard',
      href: '/candidate',
      icon: 'dashboard',
    },
    {
      name: 'Profile',
      href: '/profile',
      icon: 'profile',
    },
    {
      name: 'Jobs',
      href: '/jobs',
      icon: 'jobs',
    },
    {
      name: 'Recommended Jobs',
      href: '/jobs/recommended',
      icon: 'recommendations',
    },
    {
      name: 'My Applications',
      href: '/applications',
      icon: 'applications',
    },
    {
      name: 'Notifications',
      href: '/notifications',
      icon: 'notifications',
    },
  ],
  [ROLES.EMPLOYEE]: [
    {
      name: 'Dashboard',
      href: '/employee',
      icon: 'dashboard',
    },
    {
      name: 'Profile',
      href: '/profile',
      icon: 'profile',
    },
    {
      name: 'Projects',
      href: '/projects',
      icon: 'projects',
    },
    {
      name: 'My Tasks',
      href: '/tasks/my',
      icon: 'tasks',
    },
    {
      name: 'Notifications',
      href: '/notifications',
      icon: 'notifications',
    },
  ],
  [ROLES.HR]: [
    {
      name: 'Dashboard',
      href: '/hr',
      icon: 'dashboard',
    },
    {
      name: 'Jobs',
      href: '/jobs',
      icon: 'jobs',
    },
    {
      name: 'Recommendations',
      href: '/recommendations',
      icon: 'recommendations',
    },
    {
      name: 'Analytics',
      href: '/analytics',
      icon: 'analytics',
    },
    {
      name: 'Notifications',
      href: '/notifications',
      icon: 'notifications',
    },
    {
      name: 'Profile',
      href: '/profile',
      icon: 'profile',
    },
  ],
  [ROLES.MANAGER]: [
    {
      name: 'Dashboard',
      href: '/manager',
      icon: 'dashboard',
    },
    {
      name: 'Projects',
      href: '/projects',
      icon: 'projects',
    },
    {
      name: 'Team Formation',
      href: '/team-formation',
      icon: 'team',
    },
    {
      name: 'Tasks',
      href: '/tasks',
      icon: 'tasks',
    },
    {
      name: 'Recommendations',
      href: '/recommendations',
      icon: 'recommendations',
    },
    {
      name: 'Analytics',
      href: '/analytics',
      icon: 'analytics',
    },
    {
      name: 'Notifications',
      href: '/notifications',
      icon: 'notifications',
    },
    {
      name: 'Profile',
      href: '/profile',
      icon: 'profile',
    },
  ],
  [ROLES.ADMIN]: [
    {
      name: 'Dashboard',
      href: '/admin',
      icon: 'dashboard',
    },
    {
      name: 'User Management',
      href: '/admin/users',
      icon: 'users',
    },
    {
      name: 'Jobs',
      href: '/jobs',
      icon: 'jobs',
    },
    {
      name: 'Projects',
      href: '/projects',
      icon: 'projects',
    },
    {
      name: 'Team Formation',
      href: '/team-formation',
      icon: 'team',
    },
    {
      name: 'Tasks',
      href: '/tasks',
      icon: 'tasks',
    },
    {
      name: 'Recommendations',
      href: '/recommendations',
      icon: 'recommendations',
    },
    {
      name: 'Analytics',
      href: '/analytics',
      icon: 'analytics',
    },
    {
      name: 'Notifications',
      href: '/notifications',
      icon: 'notifications',
    },
    {
      name: 'Profile',
      href: '/profile',
      icon: 'profile',
    },
  ],
};

/**
 * Returns navigation links configured for the given user role.
 * @param {string} role - Authenticated user role
 * @returns {Array<{ name: string, href: string, icon: string }>} Navigation items
 */
export function getNavigationForRole(role) {
  if (!role || !NAVIGATION_ITEMS[role]) {
    return [];
  }
  return NAVIGATION_ITEMS[role];
}
