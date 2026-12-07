import React from 'react';
import { Link } from 'react-router-dom';
import ApplicationStatusBadge from './ApplicationStatusBadge';
import { canWithdrawApplication } from '../../services/applicationService';
import { formatDate } from '../../utils/formatters';
import Button from '../Button';

/**
 * ApplicationCard Component
 * Displays candidate's individual application record with status and withdraw action.
 */
export default function ApplicationCard({
  application,
  onWithdraw,
  isWithdrawing = false,
}) {
  const eligibleToWithdraw = canWithdrawApplication(application.status);

  return (
    <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-2xs hover:border-gray-300 transition flex flex-col justify-between">
      <div>
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 mb-3">
          <div>
            <h3 className="text-base font-bold text-gray-900">
              <Link
                to={`/jobs/${application.jobId}`}
                className="hover:text-brand-600 transition"
              >
                {application.jobTitle || `Job #${application.jobId}`}
              </Link>
            </h3>
            <div className="flex items-center space-x-2 text-2xs text-gray-600 font-mono mt-0.5">
              <span>Application #{application.id}</span>
              <span>•</span>
              <span>Job #{application.jobId}</span>
            </div>
          </div>

          <ApplicationStatusBadge status={application.status} />
        </div>

        {/* Timestamps */}
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 my-3 p-3 bg-gray-50 rounded-xl text-xs text-gray-600">
          <div>
            <span className="text-gray-600 block text-2xs font-semibold uppercase">Applied Date</span>
            <span className="font-medium text-gray-800">{formatDate(application.appliedAt)}</span>
          </div>
          <div>
            <span className="text-gray-600 block text-2xs font-semibold uppercase">Last Updated</span>
            <span className="font-medium text-gray-800">{formatDate(application.updatedAt)}</span>
          </div>
        </div>
      </div>

      {/* Footer Actions */}
      <div className="pt-4 border-t border-gray-100 flex flex-wrap items-center justify-between gap-2">
        <Link
          to={`/jobs/${application.jobId}`}
          className="text-xs text-brand-600 hover:text-brand-800 font-semibold transition"
        >
          View Position Details →
        </Link>

        {eligibleToWithdraw && (
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => onWithdraw(application.id)}
            isLoading={isWithdrawing}
            disabled={isWithdrawing}
            className="text-xs text-red-600 hover:text-red-700 hover:bg-red-50 border-red-200"
          >
            Withdraw Application
          </Button>
        )}
      </div>
    </div>
  );
}
