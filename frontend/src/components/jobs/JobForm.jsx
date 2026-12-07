import React, { useState } from 'react';
import Button from '../Button';
import ErrorMessage from '../ErrorMessage';
import {
  JOB_STATUSES,
  EMPLOYMENT_TYPES,
  EMPLOYMENT_TYPE_LABELS,
  getJobStatusLabel,
} from '../../services/jobService';

/**
 * JobForm Component
 * Shared form for creating and updating job vacancies (HR / MANAGER).
 * Validates strictly against backend JobCreateRequest / JobUpdateRequest constraints.
 */
export default function JobForm({
  initialData = {},
  onSubmit,
  isSubmitting = false,
  submitLabel = 'Save Job',
  onCancel,
}) {
  const [formData, setFormData] = useState({
    title: initialData.title || '',
    description: initialData.description || '',
    location: initialData.location || '',
    employmentType: initialData.employmentType || EMPLOYMENT_TYPES.FULL_TIME,
    status: initialData.status || JOB_STATUSES.OPEN,
  });

  const [validationErrors, setValidationErrors] = useState({});
  const [generalError, setGeneralError] = useState(null);

  const validate = () => {
    const errors = {};

    if (!formData.title || !formData.title.trim()) {
      errors.title = 'Title is required and must not be blank';
    } else if (formData.title.length > 150) {
      errors.title = 'Title must not exceed 150 characters';
    }

    if (!formData.description || !formData.description.trim()) {
      errors.description = 'Description is required and must not be blank';
    }

    if (formData.location && formData.location.length > 150) {
      errors.location = 'Location must not exceed 150 characters';
    }

    if (!formData.employmentType) {
      errors.employmentType = 'Employment type is required';
    }

    if (!formData.status) {
      errors.status = 'Job status is required';
    }

    // Backend constraint check: cannot transition directly from DRAFT to CLOSED
    if (
      initialData.status === JOB_STATUSES.DRAFT &&
      formData.status === JOB_STATUSES.CLOSED
    ) {
      errors.status = 'Cannot transition directly from DRAFT to CLOSED. Set status to OPEN first.';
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
    setGeneralError(null);

    if (!validate()) {
      return;
    }

    try {
      await onSubmit({
        title: formData.title.trim(),
        description: formData.description.trim(),
        location: formData.location.trim() || null,
        employmentType: formData.employmentType,
        status: formData.status,
      });
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to save job vacancy.';
      setGeneralError(msg);
    }
  };

  return (
    <form onSubmit={handleSubmit} className="space-y-6" noValidate>
      {generalError && (
        <ErrorMessage
          title="Submission Error"
          message={generalError}
          onDismiss={() => setGeneralError(null)}
          className="text-xs mb-4"
        />
      )}

      {/* Job Title */}
      <div>
        <label htmlFor="job-title" className="block text-xs font-semibold text-gray-700 mb-1">
          Job Title <span className="text-red-500" aria-hidden="true">*</span>
        </label>
        <input
          id="job-title"
          name="title"
          type="text"
          maxLength={150}
          required
          aria-invalid={Boolean(validationErrors.title)}
          aria-describedby={validationErrors.title ? 'job-title-error' : undefined}
          value={formData.title}
          onChange={handleChange}
          disabled={isSubmitting}
          placeholder="e.g. Senior Backend Engineer"
          className="w-full px-3 py-2 text-sm rounded-lg border border-gray-300 focus:ring-brand-500 focus:border-brand-500 focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900"
        />
        {validationErrors.title && (
          <p id="job-title-error" role="alert" className="mt-1 text-2xs text-red-600">{validationErrors.title}</p>
        )}
      </div>

      {/* Grid: Employment Type & Status */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        {/* Employment Type */}
        <div>
          <label htmlFor="job-employmentType" className="block text-xs font-semibold text-gray-700 mb-1">
            Employment Type <span className="text-red-500" aria-hidden="true">*</span>
          </label>
          <select
            id="job-employmentType"
            name="employmentType"
            aria-invalid={Boolean(validationErrors.employmentType)}
            aria-describedby={validationErrors.employmentType ? 'job-employmentType-error' : undefined}
            value={formData.employmentType}
            onChange={handleChange}
            disabled={isSubmitting}
            className="w-full px-3 py-2 text-sm rounded-lg border border-gray-300 focus:ring-brand-500 focus:border-brand-500 focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900 bg-white"
          >
            {Object.entries(EMPLOYMENT_TYPES).map(([key, val]) => (
              <option key={key} value={val}>
                {EMPLOYMENT_TYPE_LABELS[val] || val}
              </option>
            ))}
          </select>
          {validationErrors.employmentType && (
            <p id="job-employmentType-error" role="alert" className="mt-1 text-2xs text-red-600">{validationErrors.employmentType}</p>
          )}
        </div>

        {/* Status */}
        <div>
          <label htmlFor="job-status" className="block text-xs font-semibold text-gray-700 mb-1">
            Initial Status <span className="text-red-500" aria-hidden="true">*</span>
          </label>
          <select
            id="job-status"
            name="status"
            aria-invalid={Boolean(validationErrors.status)}
            aria-describedby={validationErrors.status ? 'job-status-error' : undefined}
            value={formData.status}
            onChange={handleChange}
            disabled={isSubmitting}
            className="w-full px-3 py-2 text-sm rounded-lg border border-gray-300 focus:ring-brand-500 focus:border-brand-500 focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900 bg-white"
          >
            {Object.values(JOB_STATUSES).map((status) => (
              <option key={status} value={status}>
                {getJobStatusLabel(status)}
              </option>
            ))}
          </select>
          {validationErrors.status && (
            <p id="job-status-error" role="alert" className="mt-1 text-2xs text-red-600">{validationErrors.status}</p>
          )}
        </div>
      </div>

      {/* Location */}
      <div>
        <label htmlFor="job-location" className="block text-xs font-semibold text-gray-700 mb-1">
          Location
        </label>
        <input
          id="job-location"
          name="location"
          type="text"
          maxLength={150}
          aria-invalid={Boolean(validationErrors.location)}
          aria-describedby={validationErrors.location ? 'job-location-error' : undefined}
          value={formData.location}
          onChange={handleChange}
          disabled={isSubmitting}
          placeholder="e.g. Remote / New York, NY"
          className="w-full px-3 py-2 text-sm rounded-lg border border-gray-300 focus:ring-brand-500 focus:border-brand-500 focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900"
        />
        {validationErrors.location && (
          <p id="job-location-error" role="alert" className="mt-1 text-2xs text-red-600">{validationErrors.location}</p>
        )}
      </div>

      {/* Description */}
      <div>
        <div className="flex justify-between items-center mb-1">
          <label htmlFor="job-description" className="block text-xs font-semibold text-gray-700">
            Job Description <span className="text-red-500" aria-hidden="true">*</span>
          </label>
        </div>
        <textarea
          id="job-description"
          name="description"
          rows={6}
          required
          aria-invalid={Boolean(validationErrors.description)}
          aria-describedby={validationErrors.description ? 'job-description-error' : undefined}
          value={formData.description}
          onChange={handleChange}
          disabled={isSubmitting}
          placeholder="Describe the role requirements, team context, daily responsibilities, and qualifications..."
          className="w-full px-3 py-2 text-sm rounded-lg border border-gray-300 focus:ring-brand-500 focus:border-brand-500 focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900"
        />
        {validationErrors.description && (
          <p id="job-description-error" role="alert" className="mt-1 text-2xs text-red-600">{validationErrors.description}</p>
        )}
      </div>

      {/* Actions */}
      <div className="flex items-center justify-end space-x-3 pt-4 border-t border-gray-100">
        {onCancel && (
          <Button
            type="button"
            variant="outline"
            size="md"
            onClick={onCancel}
            disabled={isSubmitting}
          >
            Cancel
          </Button>
        )}
        <Button
          type="submit"
          variant="primary"
          size="md"
          isLoading={isSubmitting}
          disabled={isSubmitting}
        >
          {submitLabel}
        </Button>
      </div>
    </form>
  );
}
