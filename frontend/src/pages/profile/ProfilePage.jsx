import React, { useState, useEffect, useCallback } from 'react';
import { useAuth } from '../../context/AuthContext';
import { getRoleLabel } from '../../utils/roles';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import EmptyState from '../../components/ui/EmptyState';
import Button from '../../components/Button';
import ProfileHeader from '../../components/profile/ProfileHeader';
import BasicInfoForm from '../../components/profile/BasicInfoForm';
import ProfessionalInfoForm from '../../components/profile/ProfessionalInfoForm';
import SkillsSection from '../../components/profile/SkillsSection';
import profileService from '../../services/profileService';

/**
 * ProfilePage Component (Stage 11.4)
 * Complete Profile Management experience for CANDIDATE and EMPLOYEE roles.
 * Connects directly to backend UserProfileController (/api/profile)
 * and UserSkillController (/api/profile/skills).
 */
export default function ProfilePage() {
  const { user } = useAuth();

  const [profile, setProfile] = useState(null);
  const [skills, setSkills] = useState([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);

  const [isInitializing, setIsInitializing] = useState(false);
  const [initError, setInitError] = useState(null);

  const [isEditingBasic, setIsEditingBasic] = useState(false);
  const [isEditingProfessional, setIsEditingProfessional] = useState(false);
  const [successMessage, setSuccessMessage] = useState(null);

  const loadData = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const [profileData, skillsData] = await Promise.all([
        profileService.getMyProfile(),
        profileService.getMySkills(),
      ]);
      setProfile(profileData);
      setSkills(skillsData || []);
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.message ||
        'Failed to retrieve profile data from the server.';
      setError(msg);
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleInitializeProfile = async () => {
    setIsInitializing(true);
    setInitError(null);
    try {
      const newProfile = await profileService.createProfile();
      setProfile(newProfile);
      setSuccessMessage('Profile created successfully! You can now update your details.');
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.message ||
        'Failed to initialize profile. Please try again.';
      setInitError(msg);
    } finally {
      setIsInitializing(false);
    }
  };

  const handleBasicSuccess = (updatedProfile, message) => {
    setProfile(updatedProfile);
    setIsEditingBasic(false);
    setSuccessMessage(message || 'Personal details updated successfully.');
  };

  const handleProfessionalSuccess = (updatedProfile, message) => {
    setProfile(updatedProfile);
    setIsEditingProfessional(false);
    setSuccessMessage(message || 'Professional details updated successfully.');
  };

  const handleSkillsUpdated = async (message) => {
    try {
      const refreshedSkills = await profileService.getMySkills();
      setSkills(refreshedSkills || []);
      if (message) {
        setSuccessMessage(message);
      }
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.message ||
        'Failed to refresh skill proficiencies.';
      setError(msg);
    }
  };

  const badgeType = user?.role ? user.role.toLowerCase() : 'brand';

  return (
    <PageContainer>
      <PageHeader
        title="My Profile"
        description="Manage your workforce profile, professional experience, contact details, and skills."
        badge={getRoleLabel(user?.role)}
        badgeType={badgeType}
      />

      {/* Success Notification Alert */}
      {successMessage && (
        <div
          role="status"
          className="mb-6 p-4 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs sm:text-sm flex items-center justify-between shadow-xs transition"
        >
          <div className="flex items-center space-x-2">
            <svg className="w-5 h-5 text-emerald-600 flex-shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M5 13l4 4L19 7" />
            </svg>
            <span>{successMessage}</span>
          </div>
          <button
            type="button"
            onClick={() => setSuccessMessage(null)}
            className="text-emerald-600 hover:text-emerald-900 font-bold ml-4 text-xs"
            aria-label="Dismiss message"
          >
            ✕
          </button>
        </div>
      )}

      {/* Main Content Loading / Error / Empty / Loaded States */}
      {isLoading ? (
        <LoadingState message="Loading workforce profile and skills..." />
      ) : error ? (
        <ErrorState
          title="Profile Service Error"
          message={error}
          onRetry={loadData}
        />
      ) : !profile ? (
        <div className="space-y-6">
          <EmptyState
            title="Workforce Profile Not Initialized"
            message="Your account does not have an active workforce profile record yet. Initialize your profile to begin managing contact information, professional experience, and technical skill proficiencies."
            icon={
              <svg className="w-8 h-8 text-brand-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  strokeWidth="1.5"
                  d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z"
                />
              </svg>
            }
            action={
              <Button
                variant="primary"
                size="md"
                onClick={handleInitializeProfile}
                isLoading={isInitializing}
                disabled={isInitializing}
              >
                {isInitializing ? 'Initializing Profile...' : 'Initialize Profile Now'}
              </Button>
            }
          />
          {initError && (
            <div className="p-3 bg-red-50 border border-red-200 rounded-lg text-xs text-red-700 text-center">
              {initError}
            </div>
          )}
        </div>
      ) : (
        <div className="space-y-6">
          {/* Visual Profile Banner */}
          <ProfileHeader profile={profile} />

          {/* Grid layout for Basic Information & Professional Background */}
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            {/* 1. Basic / Contact Information */}
            <div className="bg-white rounded-2xl border border-gray-200 p-6 sm:p-8 shadow-sm flex flex-col justify-between">
              <div>
                <div className="flex items-center justify-between pb-4 mb-4 border-b border-gray-100">
                  <div>
                    <h2 className="text-base font-bold text-gray-900">Personal & Contact Info</h2>
                    <p className="text-xs text-gray-500 mt-0.5">
                      Your identity and primary contact channels.
                    </p>
                  </div>
                  {!isEditingBasic && (
                    <Button
                      variant="outline"
                      size="sm"
                      onClick={() => setIsEditingBasic(true)}
                    >
                      Edit
                    </Button>
                  )}
                </div>

                {isEditingBasic ? (
                  <BasicInfoForm
                    profile={profile}
                    onSaveSuccess={handleBasicSuccess}
                    onCancel={() => setIsEditingBasic(false)}
                  />
                ) : (
                  <dl className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs">
                    <div>
                      <dt className="text-gray-600 font-semibold uppercase tracking-wider text-2xs">
                        First Name
                      </dt>
                      <dd className="mt-1 font-medium text-gray-800">
                        {profile.firstName || <span className="text-gray-600 italic">Not specified</span>}
                      </dd>
                    </div>

                    <div>
                      <dt className="text-gray-600 font-semibold uppercase tracking-wider text-2xs">
                        Last Name
                      </dt>
                      <dd className="mt-1 font-medium text-gray-800">
                        {profile.lastName || <span className="text-gray-600 italic">Not specified</span>}
                      </dd>
                    </div>

                    <div>
                      <dt className="text-gray-600 font-semibold uppercase tracking-wider text-2xs">
                        Phone Number
                      </dt>
                      <dd className="mt-1 font-medium text-gray-800 font-mono">
                        {profile.phone || <span className="text-gray-600 italic">Not specified</span>}
                      </dd>
                    </div>

                    <div>
                      <dt className="text-gray-600 font-semibold uppercase tracking-wider text-2xs">
                        Location / City
                      </dt>
                      <dd className="mt-1 font-medium text-gray-800">
                        {profile.location || <span className="text-gray-600 italic">Not specified</span>}
                      </dd>
                    </div>

                    <div className="sm:col-span-2 pt-2 border-t border-gray-50">
                      <dt className="text-gray-600 font-semibold uppercase tracking-wider text-2xs">
                        Bio / Summary
                      </dt>
                      <dd className="mt-1 text-gray-700 whitespace-pre-line leading-relaxed">
                        {profile.bio || <span className="text-gray-600 italic">No summary added yet. Click edit to introduce your background.</span>}
                      </dd>
                    </div>
                  </dl>
                )}
              </div>
            </div>

            {/* 2. Professional Details */}
            <div className="bg-white rounded-2xl border border-gray-200 p-6 sm:p-8 shadow-sm flex flex-col justify-between">
              <div>
                <div className="flex items-center justify-between pb-4 mb-4 border-b border-gray-100">
                  <div>
                    <h2 className="text-base font-bold text-gray-900">Professional Background</h2>
                    <p className="text-xs text-gray-500 mt-0.5">
                      Career title, experience, and educational background.
                    </p>
                  </div>
                  {!isEditingProfessional && (
                    <Button
                      variant="outline"
                      size="sm"
                      onClick={() => setIsEditingProfessional(true)}
                    >
                      Edit
                    </Button>
                  )}
                </div>

                {isEditingProfessional ? (
                  <ProfessionalInfoForm
                    profile={profile}
                    onSaveSuccess={handleProfessionalSuccess}
                    onCancel={() => setIsEditingProfessional(false)}
                  />
                ) : (
                  <dl className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs">
                    <div>
                      <dt className="text-gray-600 font-semibold uppercase tracking-wider text-2xs">
                        Job Title
                      </dt>
                      <dd className="mt-1 font-medium text-gray-800">
                        {profile.currentJobTitle || <span className="text-gray-600 italic">Not specified</span>}
                      </dd>
                    </div>

                    <div>
                      <dt className="text-gray-600 font-semibold uppercase tracking-wider text-2xs">
                        Years of Experience
                      </dt>
                      <dd className="mt-1 font-medium text-gray-800 font-mono">
                        {profile.yearsOfExperience !== null && profile.yearsOfExperience !== undefined ? (
                          `${profile.yearsOfExperience} years`
                        ) : (
                          <span className="text-gray-600 italic">Not specified</span>
                        )}
                      </dd>
                    </div>

                    <div className="sm:col-span-2 pt-2 border-t border-gray-50">
                      <dt className="text-gray-600 font-semibold uppercase tracking-wider text-2xs">
                        Education & Credentials
                      </dt>
                      <dd className="mt-1 text-gray-700 leading-relaxed">
                        {profile.education || <span className="text-gray-600 italic">No education credentials specified.</span>}
                      </dd>
                    </div>
                  </dl>
                )}
              </div>
            </div>
          </div>

          {/* 3. Verified Skills & Proficiencies */}
          <SkillsSection
            skills={skills}
            onSkillsUpdated={handleSkillsUpdated}
          />
        </div>
      )}
    </PageContainer>
  );
}
