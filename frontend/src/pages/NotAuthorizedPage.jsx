import React from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import Button from '../components/Button';
import { getRoleDashboardRoute, getRoleLabel } from '../utils/roles';

/**
 * NotAuthorizedPage (403 Forbidden)
 * Rendered when an authenticated user attempts to access a role-restricted route.
 */
export default function NotAuthorizedPage() {
  const { user, logout } = useAuth();
  const ownDashboardRoute = getRoleDashboardRoute(user?.role);

  return (
    <div className="max-w-md mx-auto my-12 px-4 sm:px-6">
      <div className="bg-white p-8 rounded-2xl border border-amber-200 shadow-sm text-center">
        <div className="w-14 h-14 rounded-2xl bg-amber-50 text-amber-600 mx-auto flex items-center justify-center font-bold text-2xl mb-4 border border-amber-200">
          ⚠️
        </div>
        <h1 className="text-2xl font-bold text-gray-900">Access Restricted</h1>
        <p className="mt-2 text-sm text-gray-600">
          You do not have permission to view this resource with your current role.
        </p>

        {user && (
          <div className="mt-6 p-4 rounded-xl bg-gray-50 border border-gray-200 text-left">
            <h2 className="text-xs font-semibold uppercase tracking-wider text-gray-500 mb-2">
              Authenticated Session
            </h2>
            <div className="text-xs text-gray-700 space-y-1">
              <p>
                <span className="font-semibold text-gray-600">Account:</span> {user.email}
              </p>
              <p>
                <span className="font-semibold text-gray-600">Role:</span>{' '}
                <span className="font-semibold text-brand-600">{getRoleLabel(user.role)}</span>
              </p>
            </div>
          </div>
        )}

        <div className="mt-6 flex flex-col space-y-3">
          {user && (
            <Link to={ownDashboardRoute}>
              <Button variant="primary" className="w-full">
                Go to My Dashboard
              </Button>
            </Link>
          )}
          <Button variant="outline" className="w-full" onClick={logout}>
            Sign Out
          </Button>
          <Link to="/" className="text-xs text-gray-500 hover:text-brand-600 underline">
            Return to Home
          </Link>
        </div>
      </div>
    </div>
  );
}
