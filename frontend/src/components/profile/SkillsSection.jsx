import React, { useState } from 'react';
import Button from '../Button';
import ErrorMessage from '../ErrorMessage';
import EmptyState from '../ui/EmptyState';
import profileService, { PROFICIENCY_LEVELS, getProficiencyLabel } from '../../services/profileService';
import skillService from '../../services/skillService';
import { useAuth } from '../../context/AuthContext';

/**
 * SkillsSection Component
 * Manages user skills via /api/profile/skills.
 * Supports viewing skills, selecting available system skills by name, updating proficiency (1-5), and deletion.
 * Roles: CANDIDATE & EMPLOYEE use proficiency levels (1-5) and meters;
 * HR, MANAGER, ADMIN use simple skills without proficiency selection/meters/edit.
 */
export default function SkillsSection({ skills, onSkillsUpdated }) {
  const { user } = useAuth();
  const isProficiencyRole = user?.role === 'CANDIDATE' || user?.role === 'EMPLOYEE';

  const [isAdding, setIsAdding] = useState(false);
  const [editingSkillId, setEditingSkillId] = useState(null);
  const [editProficiency, setEditProficiency] = useState(3);

  const [availableSkills, setAvailableSkills] = useState([]);
  const [isLoadingSkills, setIsLoadingSkills] = useState(false);
  const [loadSkillsError, setLoadSkillsError] = useState(null);

  const [selectedSkillId, setSelectedSkillId] = useState('');
  const [newProficiency, setNewProficiency] = useState(3);

  const [formError, setFormError] = useState(null);
  const [actionError, setActionError] = useState(null);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [deletingId, setDeletingId] = useState(null);

  const loadAvailableSkills = async () => {
    setIsLoadingSkills(true);
    setLoadSkillsError(null);
    try {
      const data = await skillService.getSkills();
      setAvailableSkills(Array.isArray(data) ? data : []);
    } catch (err) {
      setLoadSkillsError(
        err?.data?.error ||
        err?.message ||
        'Failed to load available system skills. Please try again.'
      );
    } finally {
      setIsLoadingSkills(false);
    }
  };

  const handleOpenAddForm = () => {
    setIsAdding(true);
    setFormError(null);
    setSelectedSkillId('');
    setNewProficiency(isProficiencyRole ? 3 : 1);
    loadAvailableSkills();
  };

  // Proficiency color badge mapper
  const getProficiencyBadgeStyle = (level) => {
    switch (Number(level)) {
      case 5:
        return 'bg-purple-100 text-purple-800 border-purple-200';
      case 4:
        return 'bg-emerald-100 text-emerald-800 border-emerald-200';
      case 3:
        return 'bg-blue-100 text-brand-800 border-blue-200';
      case 2:
        return 'bg-amber-100 text-amber-800 border-amber-200';
      case 1:
      default:
        return 'bg-gray-100 text-gray-800 border-gray-200';
    }
  };

  const handleAddSkill = async (e) => {
    e.preventDefault();
    setFormError(null);
    setActionError(null);

    const parsedId = Number(selectedSkillId);
    if (!selectedSkillId || isNaN(parsedId) || parsedId <= 0) {
      setFormError('Please select a skill from the list.');
      return;
    }

    setIsSubmitting(true);
    try {
      const profToSend = isProficiencyRole ? Number(newProficiency) : 1;
      await profileService.addSkill(parsedId, profToSend);
      setSelectedSkillId('');
      setNewProficiency(isProficiencyRole ? 3 : 1);
      setIsAdding(false);
      onSkillsUpdated('Skill added successfully.');
    } catch (err) {
      if (err?.status === 401) {
        setFormError('Your session has expired. Please sign in again.');
      } else if (err?.status === 403) {
        setFormError('You are not authorized to modify this profile.');
      } else {
        const errorMsg =
          err?.data?.error ||
          err?.message ||
          'Failed to add skill. Please try again.';
        setFormError(errorMsg);
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleUpdateProficiency = async (skillId) => {
    setActionError(null);
    setIsSubmitting(true);
    try {
      await profileService.updateSkillProficiency(skillId, Number(editProficiency));
      setEditingSkillId(null);
      onSkillsUpdated('Skill proficiency updated successfully.');
    } catch (err) {
      if (err?.status === 401) {
        setActionError('Your session has expired. Please sign in again.');
      } else if (err?.status === 403) {
        setActionError('You are not authorized to modify this profile.');
      } else {
        const errorMsg =
          err?.data?.error ||
          err?.message ||
          'Failed to update skill proficiency.';
        setActionError(errorMsg);
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleDeleteSkill = async (skillId) => {
    if (!window.confirm('Are you sure you want to remove this skill from your profile?')) {
      return;
    }

    setActionError(null);
    setDeletingId(skillId);
    try {
      await profileService.removeSkill(skillId);
      onSkillsUpdated('Skill removed successfully.');
    } catch (err) {
      if (err?.status === 401) {
        setActionError('Your session has expired. Please sign in again.');
      } else if (err?.status === 403) {
        setActionError('You are not authorized to modify this profile.');
      } else {
        const errorMsg =
          err?.data?.error ||
          err?.message ||
          'Failed to remove skill from profile.';
        setActionError(errorMsg);
      }
    } finally {
      setDeletingId(null);
    }
  };

  return (
    <div className="bg-white rounded-2xl border border-gray-200 p-6 sm:p-8 shadow-sm">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between pb-5 border-b border-gray-200 gap-4">
        <div>
          <div className="flex items-center space-x-2">
            <h2 className="text-lg font-bold text-gray-900">
              {isProficiencyRole ? 'Verified Technical Skills' : 'Skills'}
            </h2>
            <span className="text-xs font-semibold px-2 py-0.5 rounded-full bg-gray-100 text-gray-700">
              {skills.length}
            </span>
          </div>
          <p className="text-xs text-gray-500 mt-1">
            {isProficiencyRole
              ? 'Proficiencies range from Level 1 (Beginner) to Level 5 (Expert) used by TaskMatch recommendation algorithms.'
              : 'Manage professional skills and areas of expertise.'}
          </p>
        </div>

        {!isAdding && (
          <Button
            variant="primary"
            size="sm"
            onClick={handleOpenAddForm}
          >
            + Add Skill
          </Button>
        )}
      </div>

      {actionError && (
        <ErrorMessage
          title="Skill Action Error"
          message={actionError}
          onDismiss={() => setActionError(null)}
          className="text-xs my-4"
        />
      )}

      {/* Add Skill Form Container */}
      {isAdding && (
        <div className="my-6 p-5 rounded-xl bg-gray-50 border border-brand-200 shadow-xs">
          <div className="flex items-center justify-between mb-3">
            <h3 className="text-xs font-bold uppercase tracking-wider text-brand-800">
              Add Skill to Profile
            </h3>
            <button
              type="button"
              onClick={() => setIsAdding(false)}
              className="text-gray-600 hover:text-gray-600 text-xs"
            >
              ✕ Cancel
            </button>
          </div>

          {loadSkillsError && (
            <div className="mb-4">
              <ErrorMessage
                title="Failed to Load Skills"
                message={loadSkillsError}
                onDismiss={() => setLoadSkillsError(null)}
                className="text-xs mb-2"
              />
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={loadAvailableSkills}
              >
                Retry Loading Skills
              </Button>
            </div>
          )}

          {formError && (
            <ErrorMessage
              title="Add Skill Error"
              message={formError}
              onDismiss={() => setFormError(null)}
              className="text-xs mb-3"
            />
          )}

          {isLoadingSkills ? (
            <div className="py-8 flex flex-col items-center justify-center space-y-2 text-xs text-gray-500">
              <svg className="animate-spin h-5 w-5 text-brand-600" fill="none" viewBox="0 0 24 24">
                <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
                <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z" />
              </svg>
              <span>Loading available system skills...</span>
            </div>
          ) : availableSkills.length === 0 ? (
            <div className="p-4 rounded-lg bg-amber-50 border border-amber-200 text-amber-800 text-xs space-y-1">
              <p className="font-semibold">No skills are currently available.</p>
              <p className="text-amber-700">
                Please contact an administrator or add skills through the appropriate skill-management workflow.
              </p>
            </div>
          ) : (() => {
            const existingSkillIds = new Set((skills || []).map((s) => Number(s.skillId)));
            const unaddedSkills = availableSkills.filter((s) => !existingSkillIds.has(Number(s.id)));

            if (unaddedSkills.length === 0) {
              return (
                <div className="p-4 rounded-lg bg-blue-50 border border-blue-200 text-blue-800 text-xs space-y-1">
                  <p className="font-semibold">All available skills added.</p>
                  <p className="text-blue-700">
                    You have already added all available system skills to your profile.
                  </p>
                </div>
              );
            }

            return (
              <form onSubmit={handleAddSkill} className="space-y-4">
                <div className={`grid grid-cols-1 ${isProficiencyRole ? 'sm:grid-cols-2' : ''} gap-4`}>
                  <div>
                    <label htmlFor="select-skill" className="block text-xs font-semibold text-gray-700 mb-1">
                      Skill <span className="text-red-500">*</span>
                    </label>
                    <select
                      id="select-skill"
                      required
                      value={selectedSkillId}
                      onChange={(e) => {
                        setSelectedSkillId(e.target.value);
                        if (formError) setFormError(null);
                      }}
                      disabled={isSubmitting}
                      className="w-full px-3 py-2 text-sm rounded-lg border border-gray-300 focus:ring-brand-500 focus:border-brand-500 focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900 bg-white"
                    >
                      <option value="">Search or select a skill...</option>
                      {unaddedSkills.map((skill) => (
                        <option key={skill.id} value={skill.id}>
                          {skill.name}
                        </option>
                      ))}
                    </select>
                  </div>

                  {isProficiencyRole && (
                    <div>
                      <label htmlFor="new-proficiency" className="block text-xs font-semibold text-gray-700 mb-1">
                        Proficiency Level <span className="text-red-500">*</span>
                      </label>
                      <select
                        id="new-proficiency"
                        value={newProficiency}
                        onChange={(e) => setNewProficiency(Number(e.target.value))}
                        disabled={isSubmitting}
                        className="w-full px-3 py-2 text-sm rounded-lg border border-gray-300 focus:ring-brand-500 focus:border-brand-500 focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900 bg-white"
                      >
                        {PROFICIENCY_LEVELS.map((level) => (
                          <option key={level.value} value={level.value}>
                            {level.label}
                          </option>
                        ))}
                      </select>
                      <p className="mt-1 text-2xs text-gray-500">
                        Scale: 1 (Beginner) to 5 (Expert).
                      </p>
                    </div>
                  )}
                </div>

                <div className="flex items-center justify-end space-x-3 pt-2">
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={() => setIsAdding(false)}
                    disabled={isSubmitting}
                  >
                    Cancel
                  </Button>
                  <Button
                    type="submit"
                    variant="primary"
                    size="sm"
                    isLoading={isSubmitting}
                    disabled={isSubmitting || !selectedSkillId}
                  >
                    {isSubmitting ? 'Adding...' : 'Add Skill'}
                  </Button>
                </div>
              </form>
            );
          })()}
        </div>
      )}

      {/* Skills List */}
      <div className="mt-6">
        {skills.length === 0 ? (
          <EmptyState
            title="No skills registered"
            message={
              isProficiencyRole
                ? 'You have not added any skills to your profile yet. Add your verified technical proficiencies to improve task matches.'
                : 'You have not added any skills to your profile yet. Add your professional skills to enhance your profile.'
            }
            action={
              !isAdding && (
                <Button variant="primary" size="sm" onClick={() => setIsAdding(true)}>
                  + Add Your First Skill
                </Button>
              )
            }
          />
        ) : (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
            {skills.map((userSkill) => {
              const isEditingThis = isProficiencyRole && editingSkillId === userSkill.skillId;

              return (
                <div
                  key={userSkill.skillId}
                  className="p-4 rounded-xl border border-gray-200 bg-white shadow-xs hover:border-gray-300 transition flex flex-col justify-between"
                >
                  <div>
                    <div className="flex items-start justify-between gap-2 mb-2">
                      <div>
                        <h4 className="text-sm font-bold text-gray-900">
                          {userSkill.skillName || `Skill #${userSkill.skillId}`}
                        </h4>
                        <span className="text-2xs text-gray-600 font-mono">
                          ID: {userSkill.skillId}
                        </span>
                      </div>

                      {isProficiencyRole && (
                        <span
                          className={`text-2xs font-semibold px-2 py-0.5 rounded-full border ${getProficiencyBadgeStyle(
                            userSkill.proficiency
                          )}`}
                        >
                          {getProficiencyLabel(userSkill.proficiency)}
                        </span>
                      )}
                    </div>

                    {/* Visual Proficiency Meter (CANDIDATE & EMPLOYEE only) */}
                    {isProficiencyRole && (
                      <div className="flex items-center space-x-1 my-3">
                        {[1, 2, 3, 4, 5].map((step) => (
                          <div
                            key={step}
                            className={`h-1.5 flex-1 rounded-full ${
                              step <= userSkill.proficiency ? 'bg-brand-600' : 'bg-gray-100'
                            }`}
                          />
                        ))}
                      </div>
                    )}
                  </div>

                  {/* Inline Edit Form (CANDIDATE & EMPLOYEE only) */}
                  {isProficiencyRole && isEditingThis ? (
                    <div className="mt-3 pt-3 border-t border-gray-100 space-y-2">
                      <label
                        htmlFor={`edit-prof-${userSkill.skillId}`}
                        className="block text-2xs font-semibold text-gray-600"
                      >
                        Change Proficiency (1-5):
                      </label>
                      <select
                        id={`edit-prof-${userSkill.skillId}`}
                        value={editProficiency}
                        onChange={(e) => setEditProficiency(Number(e.target.value))}
                        disabled={isSubmitting}
                        className="w-full text-xs px-2 py-1.5 rounded border border-gray-300 bg-white"
                      >
                        {PROFICIENCY_LEVELS.map((lvl) => (
                          <option key={lvl.value} value={lvl.value}>
                            {lvl.label}
                          </option>
                        ))}
                      </select>
                      <div className="flex justify-end space-x-2 pt-1">
                        <Button
                          size="sm"
                          variant="outline"
                          onClick={() => setEditingSkillId(null)}
                          disabled={isSubmitting}
                          className="text-xs px-2 py-1"
                        >
                          Cancel
                        </Button>
                        <Button
                          size="sm"
                          variant="primary"
                          onClick={() => handleUpdateProficiency(userSkill.skillId)}
                          isLoading={isSubmitting}
                          disabled={isSubmitting}
                          className="text-xs px-2 py-1"
                        >
                          Update
                        </Button>
                      </div>
                    </div>
                  ) : (
                    <div className={`mt-3 pt-3 border-t border-gray-100 flex items-center ${isProficiencyRole ? 'justify-between' : 'justify-end'} text-xs`}>
                      {isProficiencyRole && (
                        <button
                          type="button"
                          onClick={() => {
                            setEditingSkillId(userSkill.skillId);
                            setEditProficiency(userSkill.proficiency);
                          }}
                          className="text-brand-600 hover:text-brand-800 font-semibold rounded focus:outline-none focus:ring-2 focus:ring-brand-500"
                        >
                          Edit Level
                        </button>
                      )}

                      <button
                        type="button"
                        onClick={() => handleDeleteSkill(userSkill.skillId)}
                        disabled={deletingId === userSkill.skillId}
                        className="text-red-600 hover:text-red-800 font-medium rounded focus:outline-none focus:ring-2 focus:ring-red-500 disabled:opacity-50"
                      >
                        {deletingId === userSkill.skillId ? 'Removing...' : 'Remove'}
                      </button>
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
}
