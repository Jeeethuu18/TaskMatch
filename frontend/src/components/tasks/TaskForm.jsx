import React, { useState } from 'react';
import Button from '../Button';
import { TASK_STATUSES, TASK_PRIORITIES } from '../../services/taskService';

/**
 * TaskForm Component
 * Reusable form for Task creation and updates.
 * Strictly adheres to TaskCreateRequest and TaskUpdateRequest DTOs.
 */
export default function TaskForm({
  initialData = {},
  onSubmit,
  isSubmitting = false,
  submitLabel = 'Save Task',
  onCancel,
  fixedProjectId = null,
}) {
  const [formData, setFormData] = useState({
    title: initialData.title || '',
    description: initialData.description || '',
    status: initialData.status || TASK_STATUSES.TODO,
    priority: initialData.priority || TASK_PRIORITIES.MEDIUM,
    estimatedHours:
      initialData.estimatedHours !== undefined && initialData.estimatedHours !== null
        ? String(initialData.estimatedHours)
        : '',
    dueDate: initialData.dueDate || '',
    projectId:
      fixedProjectId !== null
        ? String(fixedProjectId)
        : initialData.projectId !== undefined && initialData.projectId !== null
        ? String(initialData.projectId)
        : '',
  });

  const [errors, setErrors] = useState({});

  const validate = () => {
    const errs = {};
    if (!formData.title.trim()) {
      errs.title = 'Title is required';
    } else if (formData.title.length > 150) {
      errs.title = 'Title must not exceed 150 characters';
    }

    if (!formData.status) {
      errs.status = 'Status is required';
    }

    if (!formData.priority) {
      errs.priority = 'Priority is required';
    }

    if (formData.estimatedHours.trim() !== '') {
      const hoursNum = Number(formData.estimatedHours);
      if (isNaN(hoursNum) || hoursNum < 0 || !Number.isInteger(hoursNum)) {
        errs.estimatedHours = 'Estimated hours must be a non-negative integer';
      }
    }

    if (fixedProjectId === null && formData.projectId.trim() !== '') {
      const projIdNum = Number(formData.projectId);
      if (isNaN(projIdNum) || projIdNum <= 0) {
        errs.projectId = 'Project ID must be a valid positive integer';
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
      title: formData.title.trim(),
      description: formData.description.trim() || null,
      status: formData.status,
      priority: formData.priority,
      estimatedHours: formData.estimatedHours.trim() !== '' ? Number(formData.estimatedHours) : null,
      dueDate: formData.dueDate || null,
    };

    const targetProjectId = fixedProjectId !== null ? Number(fixedProjectId) : formData.projectId.trim() !== '' ? Number(formData.projectId) : null;
    if (targetProjectId !== null) {
      payload.projectId = targetProjectId;
    }

    onSubmit(payload);
  };

  return (
    <form onSubmit={handleSubmit} className="space-y-6">
      {/* Title */}
      <div>
        <label htmlFor="title" className="block text-xs font-bold text-gray-700 uppercase tracking-wider mb-1">
          Task Title <span className="text-red-500">*</span>
        </label>
        <input
          id="title"
          name="title"
          type="text"
          maxLength={150}
          value={formData.title}
          onChange={handleChange}
          placeholder="e.g. Implement OAuth2 client credentials grant"
          className={`w-full px-3.5 py-2.5 text-sm rounded-xl border bg-white focus:outline-none focus:ring-2 focus:ring-brand-500 transition ${
            errors.title ? 'border-red-400 bg-red-50/30' : 'border-gray-300'
          }`}
          disabled={isSubmitting}
        />
        {errors.title && <p className="mt-1 text-xs text-red-600 font-medium">{errors.title}</p>}
      </div>

      {/* Status & Priority Row */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label htmlFor="status" className="block text-xs font-bold text-gray-700 uppercase tracking-wider mb-1">
            Status <span className="text-red-500">*</span>
          </label>
          <select
            id="status"
            name="status"
            value={formData.status}
            onChange={handleChange}
            className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-gray-300 bg-white focus:outline-none focus:ring-2 focus:ring-brand-500 transition"
            disabled={isSubmitting}
          >
            <option value={TASK_STATUSES.TODO}>To Do</option>
            <option value={TASK_STATUSES.IN_PROGRESS}>In Progress</option>
            <option value={TASK_STATUSES.COMPLETED}>Completed</option>
            <option value={TASK_STATUSES.CANCELLED}>Cancelled</option>
          </select>
          {errors.status && <p className="mt-1 text-xs text-red-600 font-medium">{errors.status}</p>}
        </div>

        <div>
          <label htmlFor="priority" className="block text-xs font-bold text-gray-700 uppercase tracking-wider mb-1">
            Priority <span className="text-red-500">*</span>
          </label>
          <select
            id="priority"
            name="priority"
            value={formData.priority}
            onChange={handleChange}
            className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-gray-300 bg-white focus:outline-none focus:ring-2 focus:ring-brand-500 transition"
            disabled={isSubmitting}
          >
            <option value={TASK_PRIORITIES.LOW}>Low</option>
            <option value={TASK_PRIORITIES.MEDIUM}>Medium</option>
            <option value={TASK_PRIORITIES.HIGH}>High</option>
            <option value={TASK_PRIORITIES.CRITICAL}>Critical</option>
          </select>
          {errors.priority && <p className="mt-1 text-xs text-red-600 font-medium">{errors.priority}</p>}
        </div>
      </div>

      {/* Estimated Hours & Due Date */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label htmlFor="estimatedHours" className="block text-xs font-bold text-gray-700 uppercase tracking-wider mb-1">
            Estimated Hours
          </label>
          <input
            id="estimatedHours"
            name="estimatedHours"
            type="number"
            min="0"
            step="1"
            value={formData.estimatedHours}
            onChange={handleChange}
            placeholder="e.g. 16"
            className={`w-full px-3.5 py-2.5 text-sm rounded-xl border bg-white focus:outline-none focus:ring-2 focus:ring-brand-500 transition ${
              errors.estimatedHours ? 'border-red-400 bg-red-50/30' : 'border-gray-300'
            }`}
            disabled={isSubmitting}
          />
          {errors.estimatedHours && <p className="mt-1 text-xs text-red-600 font-medium">{errors.estimatedHours}</p>}
        </div>

        <div>
          <label htmlFor="dueDate" className="block text-xs font-bold text-gray-700 uppercase tracking-wider mb-1">
            Due Date
          </label>
          <input
            id="dueDate"
            name="dueDate"
            type="date"
            value={formData.dueDate}
            onChange={handleChange}
            className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-gray-300 bg-white focus:outline-none focus:ring-2 focus:ring-brand-500 transition"
            disabled={isSubmitting}
          />
        </div>
      </div>

      {/* Project ID (if not pre-locked by fixedProjectId) */}
      {fixedProjectId === null && (
        <div>
          <label htmlFor="projectId" className="block text-xs font-bold text-gray-700 uppercase tracking-wider mb-1">
            Associated Project ID
          </label>
          <input
            id="projectId"
            name="projectId"
            type="number"
            min="1"
            step="1"
            value={formData.projectId}
            onChange={handleChange}
            placeholder="e.g. 1 (Optional)"
            className={`w-full px-3.5 py-2.5 text-sm rounded-xl border bg-white focus:outline-none focus:ring-2 focus:ring-brand-500 transition ${
              errors.projectId ? 'border-red-400 bg-red-50/30' : 'border-gray-300'
            }`}
            disabled={isSubmitting}
          />
          <p className="mt-1 text-2xs text-gray-600">Leave blank if this task is not tied to a specific project.</p>
          {errors.projectId && <p className="mt-1 text-xs text-red-600 font-medium">{errors.projectId}</p>}
        </div>
      )}

      {/* Description */}
      <div>
        <label htmlFor="description" className="block text-xs font-bold text-gray-700 uppercase tracking-wider mb-1">
          Description
        </label>
        <textarea
          id="description"
          name="description"
          rows={4}
          value={formData.description}
          onChange={handleChange}
          placeholder="Describe implementation details, acceptance criteria, dependencies, and expected outcomes..."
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
