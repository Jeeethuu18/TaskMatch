import React, { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import Button from '../Button';
import { getRoleLabel } from '../../utils/roles';
import { notificationService } from '../../services/notificationService';

/**
 * Topbar Component
 * Provides responsive top header, hamburger trigger for mobile, notification bell, and user session controls.
 */
export default function Topbar({
  onOpenMobileSidebar,
  isMobileSidebarOpen = false,
  title = 'Workspace',
}) {
  const { user, logout } = useAuth();
  const [unreadCount, setUnreadCount] = useState(0);

  useEffect(() => {
    let isMounted = true;
    async function fetchCount() {
      if (!user) return;
      try {
        const res = await notificationService.getUnreadCount();
        if (isMounted && res?.unreadCount != null) {
          setUnreadCount(res.unreadCount);
        }
      } catch {
        // Non-critical, fail silently in header
      }
    }
    fetchCount();
    return () => {
      isMounted = false;
    };
  }, [user]);

  return (
    <header className="sticky top-0 z-20 h-16 bg-white border-b border-gray-200 flex items-center justify-between gap-2 px-4 sm:px-6 lg:px-8 min-w-0">
      {/* Left: Mobile Menu Toggle & Title */}
      <div className="flex items-center space-x-2 sm:space-x-3 min-w-0">
        {/* Mobile Hamburger Button */}
        <button
          type="button"
          onClick={onOpenMobileSidebar}
          aria-label="Open sidebar navigation"
          aria-expanded={isMobileSidebarOpen}
          aria-controls="mobile-navigation-drawer"
          className="md:hidden inline-flex items-center justify-center p-2 rounded-lg text-gray-600 hover:text-gray-800 hover:bg-gray-100 focus:outline-none focus:ring-2 focus:ring-brand-500 shrink-0"
        >
          <svg className="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M4 6h16M4 12h16M4 18h16" />
          </svg>
        </button>

        {/* Workspace Title */}
        <div className="flex items-center space-x-2 min-w-0">
          <span className="font-semibold text-gray-900 text-sm sm:text-base truncate">{title}</span>
          <span className="hidden sm:inline-block text-xs px-2 py-0.5 rounded-full bg-gray-100 text-gray-700 font-mono shrink-0">
            {getRoleLabel(user?.role)}
          </span>
        </div>
      </div>

      {/* Right: Notifications, User Information & Logout */}
      <div className="flex items-center space-x-2 sm:space-x-4 shrink-0">
        {/* Notifications Bell */}
        <Link
          to="/notifications"
          className="relative p-2 text-gray-600 hover:text-gray-800 hover:bg-gray-100 rounded-lg transition focus:outline-none focus:ring-2 focus:ring-brand-500"
          title="Notification Center"
        >
          <span className="sr-only">
            {unreadCount > 0 ? 'Notifications, unread count: ' : 'Notifications'}
          </span>
          <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
            <path
              strokeLinecap="round"
              strokeLinejoin="round"
              strokeWidth="2"
              d="M15 17h5l-1.405-1.405A2.032 2.032 0 0118 14.158V11a6.002 6.002 0 00-4-5.659V5a2 2 0 10-4 0v.341C7.67 6.165 6 8.388 6 11v3.159c0 .538-.214 1.055-.595 1.436L4 17h5m6 0v1a3 3 0 11-6 0v-1m6 0H9"
            />
          </svg>
          {unreadCount > 0 && (
            <span
              data-testid="unread-badge"
              className="absolute top-1 right-1 flex items-center justify-center min-w-[18px] h-[18px] px-1 text-2xs font-bold text-white bg-brand-600 rounded-full shadow-xs"
            >
              {unreadCount > 99 ? '99+' : unreadCount}
            </span>
          )}
        </Link>

        <div className="text-right hidden sm:block md:hidden lg:block">
          <p className="text-xs font-semibold text-gray-800 truncate max-w-[180px] xl:max-w-[220px]">{user?.email}</p>
          <p className="text-2xs text-gray-600 font-mono uppercase">{user?.role}</p>
        </div>

        <Button
          variant="outline"
          size="sm"
          onClick={logout}
          aria-label="Sign out of platform"
          className="whitespace-nowrap"
        >
          Sign Out
        </Button>
      </div>
    </header>
  );
}
