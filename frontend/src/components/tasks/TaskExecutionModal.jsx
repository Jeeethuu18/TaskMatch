import React, { useState, useEffect } from 'react';
import Button from '../Button';
import { TASK_STATUSES } from '../../services/taskService';
import { useAccessibleDialog } from '../../hooks/useAccessibleDialog';

/**
 * TaskExecutionModal Component
 * Allows authenticated employees or managers to update task execution progress
 * and lifecycle status (PUT /api/tasks/{taskId}/execution).
 */
export default function TaskExecutionModal({
  task,
  isOpen,
  onClose,
  onSave,
  isSaving = false,
}) {
  const [status, setStatus] = useState(TASK_STATUSES.TODO);
  const [progressPercentage, setProgressPercentage] = useState(0);
  const dialogRef = useAccessibleDialog({
    isOpen: Boolean(isOpen && task),
    onClose,
    disabled: isSaving,
  });

  useEffect(() => {
    if (task) {
      setStatus(task.status || TASK_STATUSES.TODO);
      setProgressPercentage(
        task.progressPercentage !== null && task.progressPercentage !== undefined
          ? task.progressPercentage
          : 0
      );
    }
  }, [task]);

  if (!isOpen || !task) return null;

  const handleSliderChange = (e) => {
    const val = Number(e.target.value);
    setProgressPercentage(val);
    if (val === 100 && status !== TASK_STATUSES.COMPLETED) {
      setStatus(TASK_STATUSES.COMPLETED);
    } else if (val > 0 && val < 100 && status === TASK_STATUSES.TODO) {
      setStatus(TASK_STATUSES.IN_PROGRESS);
    }
  };

  const handleStatusChange = (e) => {
    const newStatus = e.target.value;
    setStatus(newStatus);
    if (newStatus === TASK_STATUSES.COMPLETED && progressPercentage < 100) {
      setProgressPercentage(100);
    } else if (newStatus === TASK_STATUSES.TODO && progressPercentage > 0) {
      setProgressPercentage(0);
    }
  };

  const setPresetProgress = (val) => {
    setProgressPercentage(val);
    if (val === 100) {
      setStatus(TASK_STATUSES.COMPLETED);
    } else if (val > 0 && status === TASK_STATUSES.TODO) {
      setStatus(TASK_STATUSES.IN_PROGRESS);
    }
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    onSave({
      status,
      progressPercentage: Number(progressPercentage),
    });
  };

  return (
    <div
      ref={dialogRef}
      tabIndex={-1}
      className="fixed inset-0 z-50 overflow-y-auto flex items-start sm:items-center justify-center p-4 bg-gray-900/60 backdrop-blur-xs animate-in fade-in duration-150"
      role="dialog"
      aria-modal="true"
      aria-labelledby="task-execution-modal-title"
    >
      <div className="bg-white rounded-2xl shadow-xl max-w-md w-full my-auto max-h-[90vh] overflow-y-auto border border-gray-200">
        {/* Header */}
        <div className="px-6 py-4 border-b border-gray-100 flex items-center justify-between">
          <div>
            <h2 id="task-execution-modal-title" className="text-base font-bold text-gray-900">
              Log Task Execution
            </h2>
            <p className="text-xs text-gray-600 truncate max-w-xs" title={task.title}>
              {task.title}
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            disabled={isSaving}
            aria-label="Close task execution modal"
            className="text-gray-600 hover:text-gray-800 p-1.5 rounded-lg hover:bg-gray-100 focus:outline-none focus:ring-2 focus:ring-brand-500 transition"
          >
            <span aria-hidden="true">✕</span>
          </button>
        </div>

        {/* Form Body */}
        <form onSubmit={handleSubmit} className="p-6 space-y-5">
          {/* Status Selection */}
          <div>
            <label htmlFor="exec-status" className="block text-xs font-bold text-gray-700 uppercase tracking-wider mb-1.5">
              Task Status
            </label>
            <select
              id="exec-status"
              value={status}
              onChange={handleStatusChange}
              disabled={isSaving}
              className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-gray-300 bg-white focus:outline-none focus:ring-2 focus:ring-brand-500 transition font-medium"
            >
              <option value={TASK_STATUSES.TODO}>To Do</option>
              <option value={TASK_STATUSES.IN_PROGRESS}>In Progress</option>
              <option value={TASK_STATUSES.COMPLETED}>Completed</option>
              <option value={TASK_STATUSES.CANCELLED}>Cancelled</option>
            </select>
          </div>

          {/* Progress Percentage */}
          <div>
            <div className="flex items-center justify-between mb-1.5">
              <label htmlFor="exec-progress" className="text-xs font-bold text-gray-700 uppercase tracking-wider">
                Progress Percentage
              </label>
              <span className="text-sm font-bold text-brand-600 bg-brand-50 px-2 py-0.5 rounded-lg border border-brand-200">
                {progressPercentage}%
              </span>
            </div>

            <input
              id="exec-progress"
              type="range"
              min="0"
              max="100"
              step="5"
              value={progressPercentage}
              onChange={handleSliderChange}
              disabled={isSaving}
              className="w-full h-2 bg-gray-200 rounded-lg appearance-none cursor-pointer accent-brand-600"
            />

            {/* Quick Presets */}
            <div className="flex items-center justify-between gap-1 mt-3" role="group" aria-label="Progress percentage presets">
              {[0, 25, 50, 75, 100].map((preset) => (
                <button
                  key={preset}
                  type="button"
                  onClick={() => setPresetProgress(preset)}
                  disabled={isSaving}
                  aria-pressed={progressPercentage === preset}
                  className={`px-2 py-1 text-2xs font-semibold rounded-lg border focus:outline-none focus:ring-2 focus:ring-brand-500 transition ${
                    progressPercentage === preset
                      ? 'bg-brand-600 text-white border-brand-600'
                      : 'bg-gray-50 text-gray-700 border-gray-200 hover:bg-gray-100'
                  }`}
                >
                  {preset}%
                </button>
              ))}
            </div>
          </div>

          {/* Modal Actions */}
          <div className="flex items-center justify-end space-x-3 pt-4 border-t border-gray-100">
            <Button
              type="button"
              variant="outline"
              size="md"
              onClick={onClose}
              disabled={isSaving}
            >
              Cancel
            </Button>
            <Button
              type="submit"
              variant="primary"
              size="md"
              isLoading={isSaving}
              disabled={isSaving}
            >
              Save Execution Progress
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
}
