import React from 'react';
import { useAuth } from '../../context/AuthContext';
import { getRoleLabel } from '../../utils/roles';
import { formatDate } from '../../utils/formatters';

/**
 * ProfileHeader Component
 * Visual profile banner with avatar initials, role badge, user contact chips, and timestamps.
 */
export default function ProfileHeader({ profile }) {
  const { user } = useAuth();

  const fullName = [profile?.firstName, profile?.lastName].filter(Boolean).join(' ');
  const displayName = fullName || user?.email?.split('@')[0] || 'User Profile';
  const initials = displayName
    .split(' ')
    .map((n) => n[0])
    .slice(0, 2)
    .join('')
    .toUpperCase();

  const isCandidate = user?.role === 'CANDIDATE';

  return (
    <div className="bg-white rounded-2xl border border-gray-200 p-6 sm:p-8 shadow-sm">
      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-6">
        <div className="flex items-start sm:items-center gap-4 sm:gap-5 w-full min-w-0">
          {/* Avatar Initials */}
          <div className="w-14 h-14 sm:w-20 sm:h-20 rounded-2xl bg-brand-600 text-white font-bold text-xl sm:text-2xl flex items-center justify-center shadow-md shadow-brand-500/20 flex-shrink-0">
            {initials}
          </div>

          <div className="flex-1 min-w-0">
            <div className="flex flex-wrap items-center gap-2 mb-1">
              <h1 className="text-xl sm:text-2xl font-bold text-gray-900 break-words">{displayName}</h1>
              <span
                className={`text-xs font-semibold px-2.5 py-0.5 rounded-full border ${
                  user?.role === 'CANDIDATE'
                    ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                    : user?.role === 'HR'
                    ? 'bg-purple-50 text-purple-700 border-purple-200'
                    : user?.role === 'MANAGER'
                    ? 'bg-amber-50 text-amber-700 border-amber-200'
                    : user?.role === 'ADMIN'
                    ? 'bg-rose-50 text-rose-700 border-rose-200'
                    : 'bg-blue-50 text-brand-700 border-blue-200'
                }`}
              >
                {getRoleLabel(user?.role)}
              </span>
              {profile ? (
                <span className="text-2xs font-semibold px-2 py-0.5 rounded-full bg-gray-100 text-gray-700 border border-gray-200">
                  Profile Active
                </span>
              ) : (
                <span className="text-2xs font-semibold px-2 py-0.5 rounded-full bg-amber-50 text-amber-700 border border-amber-200">
                  Not Initialized
                </span>
              )}
            </div>

            <p className="text-xs text-gray-500 font-mono break-all">{user?.email}</p>

            {profile?.currentJobTitle && (
              <p className="text-xs font-medium text-gray-700 mt-1">
                {profile.currentJobTitle}
                {profile?.yearsOfExperience !== null && profile?.yearsOfExperience !== undefined && (
                  <span className="text-gray-600 font-normal"> • {profile.yearsOfExperience} yrs exp</span>
                )}
              </p>
            )}
          </div>
        </div>

        {/* Quick Meta Details */}
        {profile && (
          <div className="w-full sm:w-auto grid grid-cols-2 sm:flex sm:flex-col gap-2 text-xs text-gray-500 sm:text-right border-t sm:border-t-0 pt-4 sm:pt-0 border-gray-100">
            {profile.location && (
              <div className="flex items-center sm:justify-end space-x-1">
                <span>📍</span>
                <span className="font-medium text-gray-700">{profile.location}</span>
              </div>
            )}
            {profile.phone && (
              <div className="flex items-center sm:justify-end space-x-1">
                <span>📞</span>
                <span className="font-medium text-gray-700">{profile.phone}</span>
              </div>
            )}
            <div className="text-2xs text-gray-600">
              Updated: {formatDate(profile.updatedAt)}
            </div>
          </div>
        )}
      </div>

      {profile?.bio && (
        <div className="mt-6 pt-6 border-t border-gray-100">
          <h2 className="text-xs font-bold uppercase tracking-wider text-gray-600 mb-1">
            Summary & Bio
          </h2>
          <p className="text-xs sm:text-sm text-gray-700 leading-relaxed whitespace-pre-line">
            {profile.bio}
          </p>
        </div>
      )}
    </div>
  );
}
