import React from 'react';
import { Link, Outlet } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import Button from '../components/Button';
import { getRoleDashboardRoute, getRoleLabel } from '../utils/roles';

/**
 * Public Layout for landing and unauthenticated pages.
 * Dynamically displays navigation based on authentication status.
 */
export default function PublicLayout() {
  const { user, isAuthenticated, logout } = useAuth();
  const dashboardRoute = getRoleDashboardRoute(user?.role);

  return (
    <div className="min-h-screen flex flex-col bg-gray-50 text-gray-900">
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:fixed focus:top-3 focus:left-3 focus:z-50 focus:px-4 focus:py-2 focus:bg-brand-700 focus:text-white focus:rounded-lg focus:text-sm focus:font-semibold focus:shadow-lg focus:outline-none focus:ring-2 focus:ring-white"
      >
        Skip to main content
      </a>

      {/* Header */}
      <header className="sticky top-0 z-30 bg-white/95 backdrop-blur border-b border-gray-200">
        <div className="max-w-7xl mx-auto px-3 sm:px-6 lg:px-8">
          <div className="flex flex-wrap justify-between items-center gap-2 min-h-[4rem] py-2 sm:py-0">
            {/* Brand Logo */}
            <Link to="/" className="flex items-center space-x-2 sm:space-x-3 group shrink-0">
              <div className="w-8 h-8 sm:w-10 sm:h-10 rounded-xl bg-brand-600 flex items-center justify-center text-white shadow-md shadow-brand-500/20 group-hover:bg-brand-700 transition">
                <svg className="w-5 h-5 sm:w-6 sm:h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M13 10V3L4 14h7v7l9-11h-7z" />
                </svg>
              </div>
              <span className="text-lg sm:text-xl font-bold tracking-tight text-gray-900">
                Task<span className="text-brand-600">Match</span>
              </span>
            </Link>

            {/* Navigation Links */}
            <nav aria-label="Primary navigation" className="flex flex-wrap items-center justify-end gap-2 sm:gap-4 min-w-0">
              <Link to="/" className="text-xs sm:text-sm font-medium text-gray-600 hover:text-brand-600 transition">
                Home
              </Link>

              {isAuthenticated && user ? (
                <>
                  <Link
                    to={dashboardRoute}
                    className="text-xs sm:text-sm font-medium text-brand-700 hover:text-brand-900 bg-brand-50 hover:bg-brand-100 px-2.5 sm:px-3 py-1 sm:py-1.5 rounded-lg border border-brand-200 transition whitespace-nowrap"
                  >
                    Dashboard ({getRoleLabel(user.role)})
                  </Link>
                  <span className="hidden md:inline-block text-xs text-gray-500 font-mono truncate max-w-[200px]">
                    {user.email}
                  </span>
                  <Button variant="outline" size="sm" onClick={logout}>
                    Sign Out
                  </Button>
                </>
              ) : (
                <>
                  <Link to="/login" className="text-xs sm:text-sm font-medium text-gray-600 hover:text-brand-600 transition whitespace-nowrap">
                    Sign In
                  </Link>
                  <Link
                    to="/register"
                    className="inline-flex items-center justify-center px-3 py-1.5 sm:px-4 sm:py-2 text-xs sm:text-sm font-medium rounded-lg text-white bg-brand-600 hover:bg-brand-700 transition shadow-sm whitespace-nowrap"
                  >
                    Register
                  </Link>
                </>
              )}
            </nav>
          </div>
        </div>
      </header>

      {/* Main Content Area */}
      <main id="main-content" tabIndex={-1} className="flex-1 focus:outline-none">
        <Outlet />
      </main>

      {/* Footer */}
      <footer className="bg-white border-t border-gray-200 mt-auto">
        <div className="max-w-7xl mx-auto py-8 px-4 sm:px-6 lg:px-8 text-center text-xs text-gray-600 space-y-2">
          <p className="font-semibold text-gray-700">TaskMatch — Intelligent Workforce Management Platform</p>
          <p>Recruitment • Task Assignment • Team Formation • Workforce Analytics</p>
          <p className="text-gray-600">© 2026 TaskMatch. All rights reserved.</p>
        </div>
      </footer>
    </div>
  );
}
