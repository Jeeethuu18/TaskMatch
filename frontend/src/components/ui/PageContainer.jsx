import React from 'react';

/**
 * Reusable PageContainer Component
 * Standard layout wrapper for dashboard pages with consistent enterprise padding and widths.
 */
export default function PageContainer({ children, className = '' }) {
  return (
    <div className={`max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-6 space-y-6 ${className}`}>
      {children}
    </div>
  );
}
