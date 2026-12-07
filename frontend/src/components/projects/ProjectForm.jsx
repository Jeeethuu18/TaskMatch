import React, { useState } from 'react';
import Button from '../Button';

/**
 * ProjectForm Component
 * Reusable form for Project creation and updates.
 * Exactly supports ProjectCreateRequest and ProjectUpdateRequest DTOs.
 */
export default function ProjectForm({
  initialData = {},
  onSubmit,
  isSubmitting = false,
  submitLabel = 'Save Project',
  onCancel,
}) {
  const [formData, setFormData] = useState({
    name: initialData.name || '',
    description: initialData.description || '',
    managerId: initialData.managerId !== undefined && initialData.managerId !== null ? String(initialData.managerId) : '',
    startDate: initialData.startDate || '',
    targetEndDate: initialData.targetEndDate || '',
  });

  const [errors, setErrors] = useState({});

  const validate = () => {
    const errs = {};
    if (!formData.name.trim()) {
      errs.name = 'Project name is required';
    } else if (formData.name.length > 150) {
      errs.name = 'Project name must not exceed 150 characters';
    }

    if (!formData.managerId.trim()) {
      errs.managerId = 'Manager ID is required';
    } else if (isNaN(Number(formData.managerId)) || Number(formData.managerId) <= 0) {
      errs.managerId = 'Manager ID must be a positive integer';
    }

    if (formData.startDate && formData.targetEndDate) {
      if (new Date(formData.startDate) > new Date(formData.targetEndDate)) {
        errs.targetEndDate = 'Target end date cannot precede start date';
      }
    }

    setErrors(errs);
    return Object.keys(errs).length === 0;
  };

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
    if (errors[name]) {
      setErrors((prev) => ({ ...prev, [name]: null }));
    }
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    if (!validate()) return;

    const payload = {
      name: formData.name.trim(),
      description: formData.description.trim() || null,
      managerId: Number(formData.managerId),
      startDate: formData.startDate || null,
      targetEndDate: formData.targetEndDate || null,
    };

    onSubmit(payload);
  };

  return (
    <form onSubmit={handleSubmit} className="space-y-6">
      {/* Project Name */}
      <div>
        <label htmlFor="name" className="block text-xs font-bold text-gray-700 uppercase tracking-wider mb-1">
          Project Name <span className="text-red-500">*</span>
        </label>
        <input
          id="name"
          name="name"
          type="text"
          maxLength={150}
          value={formData.name}
          onChange={handleChange}
          placeholder="e.g. Enterprise Cloud Migration"
          className={`w-full px-3.5 py-2.5 text-sm rounded-xl border bg-white focus:outline-none focus:ring-2 focus:ring-brand-500 transition ${
            errors.name ? 'border-red-400 bg-red-50/30' : 'border-gray-300'
          }`}
          disabled={isSubmitting}
        />
        {errors.name && <p className="mt-1 text-xs text-red-600 font-medium">{errors.name}</p>}
      </div>

      {/* Manager ID */}
      <div>
        <label htmlFor="managerId" className="block text-xs font-bold text-gray-700 uppercase tracking-wider mb-1">
          Manager User ID <span className="text-red-500">*</span>
        </label>
        <input
          id="managerId"
          name="managerId"
          type="number"
          min="1"
          step="1"
          value={formData.managerId}
          onChange={handleChange}
          placeholder="e.g. 1"
          className={`w-full px-3.5 py-2.5 text-sm rounded-xl border bg-white focus:outline-none focus:ring-2 focus:ring-brand-500 transition ${
            errors.managerId ? 'border-red-400 bg-red-50/30' : 'border-gray-300'
          }`}
          disabled={isSubmitting}
        />
        <p className="mt-1 text-2xs text-gray-600">Specify the numeric ID of the manager responsible for this project.</p>
        {errors.managerId && <p className="mt-1 text-xs text-red-600 font-medium">{errors.managerId}</p>}
      </div>

      {/* Date Range */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label htmlFor="startDate" className="block text-xs font-bold text-gray-700 uppercase tracking-wider mb-1">
            Start Date
          </label>
          <input
            id="startDate"
            name="startDate"
            type="date"
            value={formData.startDate}
            onChange={handleChange}
            className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-gray-300 bg-white focus:outline-none focus:ring-2 focus:ring-brand-500 transition"
            disabled={isSubmitting}
          />
        </div>

        <div>
          <label htmlFor="targetEndDate" className="block text-xs font-bold text-gray-700 uppercase tracking-wider mb-1">
            Target End Date
          </label>
          <input
            id="targetEndDate"
            name="targetEndDate"
            type="date"
            value={formData.targetEndDate}
            onChange={handleChange}
            className={`w-full px-3.5 py-2.5 text-sm rounded-xl border bg-white focus:outline-none focus:ring-2 focus:ring-brand-500 transition ${
              errors.targetEndDate ? 'border-red-400 bg-red-50/30' : 'border-gray-300'
            }`}
            disabled={isSubmitting}
          />
          {errors.targetEndDate && <p className="mt-1 text-xs text-red-600 font-medium">{errors.targetEndDate}</p>}
        </div>
      </div>

      {/* Description */}
      <div>
        <label htmlFor="description" className="block text-xs font-bold text-gray-700 uppercase tracking-wider mb-1">
          Project Description
        </label>
        <textarea
          id="description"
          name="description"
          rows={4}
          value={formData.description}
          onChange={handleChange}
          placeholder="Outline project scope, operational goals, key deliverables, and team expectations..."
          className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-gray-300 bg-white focus:outline-none focus:ring-2 focus:ring-brand-500 transition"
          disabled={isSubmitting}
        />
      </div>

      {/* Form Actions */}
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
