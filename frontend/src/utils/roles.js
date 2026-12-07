/**
 * TaskMatch User Roles & Route Mappings
 * Authoritative backend roles: CANDIDATE, EMPLOYEE, HR, MANAGER, ADMIN
 */

export const ROLES = Object.freeze({
  CANDIDATE: 'CANDIDATE',
  EMPLOYEE: 'EMPLOYEE',
  HR: 'HR',
  MANAGER: 'MANAGER',
  ADMIN: 'ADMIN',
});

export const ALL_ROLES = Object.freeze(Object.values(ROLES));

export const ROLE_LABELS = Object.freeze({
  [ROLES.CANDIDATE]: 'Candidate',
  [ROLES.EMPLOYEE]: 'Employee',
  [ROLES.HR]: 'HR Specialist',
  [ROLES.MANAGER]: 'Manager',
  [ROLES.ADMIN]: 'Administrator',
});

export const ROLE_DASHBOARD_ROUTES = Object.freeze({
  [ROLES.CANDIDATE]: '/candidate',
  [ROLES.EMPLOYEE]: '/employee',
  [ROLES.HR]: '/hr',
  [ROLES.MANAGER]: '/manager',
  [ROLES.ADMIN]: '/admin',
});

/**
 * Returns the default dashboard route for a given user role.
 * @param {string} role
 * @returns {string} Route path
 */
export function getRoleDashboardRoute(role) {
  if (!role) return '/';
  return ROLE_DASHBOARD_ROUTES[role] || '/';
}

/**
 * Returns a human-friendly display label for a role.
 * @param {string} role
 * @returns {string} Display label
 */
export function getRoleLabel(role) {
  if (!role) return '';
  return ROLE_LABELS[role] || role;
}
