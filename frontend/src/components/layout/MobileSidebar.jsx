import React, { useEffect } from 'react';
import Sidebar from './Sidebar';
import { useAccessibleDialog } from '../../hooks/useAccessibleDialog';

/**
 * MobileSidebar Component
 * Provides responsive modal drawer navigation for mobile and tablet devices.
 */
export default function MobileSidebar({ isOpen, onClose }) {
  const dialogRef = useAccessibleDialog({ isOpen, onClose });

  // Prevent background body scroll when open
  useEffect(() => {
    if (isOpen) {
      document.body.style.overflow = 'hidden';
    } else {
      document.body.style.overflow = '';
    }
    return () => {
      document.body.style.overflow = '';
    };
  }, [isOpen]);

  if (!isOpen) return null;

  return (
    <div
      id="mobile-navigation-drawer"
      ref={dialogRef}
      tabIndex={-1}
      className="fixed inset-0 z-50 md:hidden"
      role="dialog"
      aria-modal="true"
      aria-label="Mobile navigation menu"
    >
      {/* Backdrop */}
      <div
        className="fixed inset-0 bg-gray-900/50 backdrop-blur-xs transition-opacity"
        onClick={onClose}
        aria-hidden="true"
      />

      {/* Drawer */}
      <div className="fixed inset-y-0 left-0 max-w-xs w-full bg-white shadow-xl flex flex-col z-10 animate-in slide-in-from-left duration-200">
        {/* Close Button Header */}
        <div className="absolute top-3 right-3 z-20">
          <button
            type="button"
            onClick={onClose}
            aria-label="Close sidebar navigation"
            className="p-1.5 rounded-lg text-gray-600 hover:text-gray-800 hover:bg-gray-100 focus:outline-none focus:ring-2 focus:ring-brand-500"
          >
            <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M6 18L18 6M6 6l12 12" />
            </svg>
          </button>
        </div>

        {/* Sidebar content */}
        <Sidebar onNavigate={onClose} navLabel="Mobile workspace navigation" className="h-full border-r-0" />
      </div>
    </div>
  );
}
