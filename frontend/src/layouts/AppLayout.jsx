import React, { useState } from 'react';
import { Outlet } from 'react-router-dom';
import Sidebar from '../components/layout/Sidebar';
import Topbar from '../components/layout/Topbar';
import MobileSidebar from '../components/layout/MobileSidebar';

/**
 * Reusable Authenticated Application Layout (Stage 11.3)
 * Provides persistent desktop sidebar, responsive mobile drawer,
 * top navigation bar, and fluid workspace container.
 */
export default function AppLayout() {
  const [isMobileSidebarOpen, setIsMobileSidebarOpen] = useState(false);

  return (
    <div className="min-h-screen bg-gray-50 flex">
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:fixed focus:top-3 focus:left-3 focus:z-50 focus:px-4 focus:py-2 focus:bg-brand-700 focus:text-white focus:rounded-lg focus:text-sm focus:font-semibold focus:shadow-lg focus:outline-none focus:ring-2 focus:ring-white"
      >
        Skip to main content
      </a>

      {/* Desktop Persistent Sidebar */}
      <Sidebar className="hidden md:flex md:w-64 md:flex-col md:fixed md:inset-y-0 z-30" />

      {/* Mobile Drawer Navigation */}
      <MobileSidebar
        isOpen={isMobileSidebarOpen}
        onClose={() => setIsMobileSidebarOpen(false)}
      />

      {/* Main Workspace Column */}
      <div className="flex-1 flex flex-col md:pl-64 min-w-0 min-h-screen">
        {/* Topbar */}
        <Topbar
          onOpenMobileSidebar={() => setIsMobileSidebarOpen(true)}
          isMobileSidebarOpen={isMobileSidebarOpen}
        />

        {/* Dynamic Workspace Content */}
        <main id="main-content" tabIndex={-1} className="flex-1 pb-12 focus:outline-none">
          <Outlet />
        </main>

        {/* Footer */}
        <footer className="bg-white border-t border-gray-200 py-4 px-6 text-center text-xs text-gray-600">
          TaskMatch — Intelligent Workforce Management Platform
        </footer>
      </div>
    </div>
  );
}
