import React, { useState } from 'react';
import Button from '../Button';
import ErrorMessage from '../ErrorMessage';
import profileService from '../../services/profileService';

/**
 * ProfessionalInfoForm Component
 * Edits professional background, job title, and education via PUT /api/profile/professional.
 */
export default function ProfessionalInfoForm({ profile, onSaveSuccess, onCancel }) {
  const [formData, setFormData] = useState({
    currentJobTitle: profile?.currentJobTitle || '',
    yearsOfExperience: profile?.yearsOfExperience !== null && profile?.yearsOfExperience !== undefined
      ? profile.yearsOfExperience
      : '',
    education: profile?.education || '',
  });

  const [validationErrors, setValidationErrors] = useState({});
  const [serverError, setServerError] = useState(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const validate = () => {
    const errors = {};
    if (formData.currentJobTitle && formData.currentJobTitle.length > 100) {
      errors.currentJobTitle = 'Current job title must not exceed 100 characters';
    }
    if (formData.education && formData.education.length > 200) {
      errors.education = 'Education details must not exceed 200 characters';
    }
    if (
      formData.yearsOfExperience !== '' &&
      formData.yearsOfExperience !== null &&
      Number(formData.yearsOfExperience) < 0
    ) {
      errors.yearsOfExperience = 'Years of experience must be non-negative';
    }

    setValidationErrors(errors);
    return Object.keys(errors).length === 0;
  };

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
    if (validationErrors[name]) {
      setValidationErrors((prev) => ({ ...prev, [name]: null }));
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setServerError(null);

    if (!validate()) {
      return;
    }

    setIsSubmitting(true);
    try {
      const parsedExperience =
        formData.yearsOfExperience !== '' && formData.yearsOfExperience !== null
          ? parseInt(formData.yearsOfExperience, 10)
          : null;

      const updatedProfile = await profileService.updateProfessionalInfo({
        currentJobTitle: formData.currentJobTitle.trim() || null,
        yearsOfExperience: parsedExperience,
        education: formData.education.trim() || null,
      });

      onSaveSuccess(updatedProfile, 'Professional experience details updated successfully.');
    } catch (err) {
      const errorMsg =
        err?.data?.error ||
        err?.message ||
        'Failed to update professional profile information.';
      setServerError(errorMsg);
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <form onSubmit={handleSubmit} className="space-y-4" noValidate>
      {serverError && (
        <ErrorMessage
          title="Update Error"
          message={serverError}
          onDismiss={() => setServerError(null)}
          className="text-xs mb-3"
        />
      )}

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        {/* Current Job Title */}
        <div>
          <label htmlFor="pro-jobTitle" className="block text-xs font-semibold text-gray-700 mb-1">
            Current / Target Role Title
          </label>
          <input
            id="pro-jobTitle"
            name="currentJobTitle"
            type="text"
            maxLength={100}
            value={formData.currentJobTitle}
            onChange={handleChange}
            disabled={isSubmitting}
            placeholder="e.g. Senior Software Engineer"
            aria-invalid={Boolean(validationErrors.currentJobTitle)}
            aria-describedby={validationErrors.currentJobTitle ? 'pro-jobTitle-error' : undefined}
            className="w-full px-3 py-2 text-sm rounded-lg border border-gray-300 focus:ring-brand-500 focus:border-brand-500 focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900"
          />
          {validationErrors.currentJobTitle && (
            <p id="pro-jobTitle-error" role="alert" className="mt-1 text-2xs text-red-600">{validationErrors.currentJobTitle}</p>
          )}
        </div>

        {/* Years of Experience */}
        <div>
          <label htmlFor="pro-experience" className="block text-xs font-semibold text-gray-700 mb-1">
            Years of Experience
          </label>
          <input
            id="pro-experience"
            name="yearsOfExperience"
            type="number"
            min={0}
            max={70}
            value={formData.yearsOfExperience}
            onChange={handleChange}
            disabled={isSubmitting}
            placeholder="e.g. 5"
            aria-invalid={Boolean(validationErrors.yearsOfExperience)}
            aria-describedby={validationErrors.yearsOfExperience ? 'pro-experience-error' : undefined}
            className="w-full px-3 py-2 text-sm rounded-lg border border-gray-300 focus:ring-brand-500 focus:border-brand-500 focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900"
          />
          {validationErrors.yearsOfExperience && (
            <p id="pro-experience-error" role="alert" className="mt-1 text-2xs text-red-600">{validationErrors.yearsOfExperience}</p>
          )}
        </div>
      </div>

      {/* Education */}
      <div>
        <label htmlFor="pro-education" className="block text-xs font-semibold text-gray-700 mb-1">
          Education & Credentials
        </label>
        <input
          id="pro-education"
          name="education"
          type="text"
          maxLength={200}
          value={formData.education}
          onChange={handleChange}
          disabled={isSubmitting}
          placeholder="e.g. B.S. in Computer Science, University of Technology"
          aria-invalid={Boolean(validationErrors.education)}
          aria-describedby={validationErrors.education ? 'pro-education-error' : undefined}
          className="w-full px-3 py-2 text-sm rounded-lg border border-gray-300 focus:ring-brand-500 focus:border-brand-500 focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900"
        />
        {validationErrors.education && (
          <p id="pro-education-error" role="alert" className="mt-1 text-2xs text-red-600">{validationErrors.education}</p>
        )}
      </div>

      {/* Actions */}
      <div className="flex items-center justify-end space-x-3 pt-3 border-t border-gray-100">
        {onCancel && (
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={onCancel}
            disabled={isSubmitting}
          >
            Cancel
          </Button>
        )}
        <Button
          type="submit"
          variant="primary"
          size="sm"
          isLoading={isSubmitting}
          disabled={isSubmitting}
        >
          {isSubmitting ? 'Saving...' : 'Save Professional Details'}
        </Button>
      </div>
    </form>
  );
}
