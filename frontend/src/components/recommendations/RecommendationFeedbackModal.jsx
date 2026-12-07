import React, { useState } from 'react';
import Button from '../Button';
import {
  RECOMMENDATION_FEEDBACK_STATUSES,
  recommendationService,
} from '../../services/recommendationService';
import { useAccessibleDialog } from '../../hooks/useAccessibleDialog';

/**
 * RecommendationFeedbackModal Component
 * Allows HR/Managers to record evaluation feedback (ACCEPTED, REJECTED, IGNORED)
 * on a recommendation history record.
 */
export default function RecommendationFeedbackModal({
  isOpen,
  onClose,
  historyId,
  currentStatus = RECOMMENDATION_FEEDBACK_STATUSES.NONE,
  currentComment = '',
  onFeedbackSaved,
}) {
  const [status, setStatus] = useState(
    currentStatus !== RECOMMENDATION_FEEDBACK_STATUSES.NONE
      ? currentStatus
      : RECOMMENDATION_FEEDBACK_STATUSES.ACCEPTED
  );
  const [comment, setComment] = useState(currentComment || '');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState(null);
  const dialogRef = useAccessibleDialog({
    isOpen,
    onClose,
    disabled: isSubmitting,
  });

  if (!isOpen) return null;

  const handleSubmit = async (e) => {
    e.preventDefault();
    setIsSubmitting(true);
    setError(null);

    try {
      const updated = await recommendationService.submitRecommendationFeedback(historyId, {
        status,
        comment: comment.trim() || undefined,
      });
      if (onFeedbackSaved) {
        onFeedbackSaved(updated);
      }
      onClose();
    } catch (err) {
      const msg =
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to record feedback.';
      setError(msg);
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div
      ref={dialogRef}
      tabIndex={-1}
      role="dialog"
      aria-modal="true"
      aria-labelledby="feedback-modal-title"
      className="fixed inset-0 z-50 overflow-y-auto bg-black/50 backdrop-blur-xs flex items-start sm:items-center justify-center p-4"
    >
      <div className="bg-white rounded-2xl max-w-md w-full my-auto max-h-[90vh] overflow-y-auto p-5 sm:p-6 shadow-xl border border-gray-100 animate-in fade-in zoom-in-95 duration-150">
        <div className="flex items-center justify-between pb-4 border-b border-gray-100">
          <div>
            <h2 id="feedback-modal-title" className="text-base font-bold text-gray-900">
              Record Recommendation Feedback
            </h2>
            <p className="text-xs text-gray-600 mt-0.5">
              History Record #{historyId}
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="text-gray-600 hover:text-gray-800 p-1.5 rounded-lg hover:bg-gray-100 focus:outline-none focus:ring-2 focus:ring-brand-500 transition"
            aria-label="Close"
          >
            <span aria-hidden="true">✕</span>
          </button>
        </div>

        {error && (
          <div role="alert" className="mt-4 p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs text-rose-700">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="mt-4 space-y-4">
          <div>
            <span id="feedback-decision-label" className="block text-xs font-semibold text-gray-700 mb-1.5">
              Evaluation Decision <span className="text-rose-500" aria-hidden="true">*</span>
            </span>
            <div role="group" aria-labelledby="feedback-decision-label" className="grid grid-cols-3 gap-2">
              <button
                type="button"
                aria-pressed={status === RECOMMENDATION_FEEDBACK_STATUSES.ACCEPTED}
                onClick={() => setStatus(RECOMMENDATION_FEEDBACK_STATUSES.ACCEPTED)}
                className={`py-2 px-3 text-xs font-semibold rounded-xl border focus:outline-none focus:ring-2 focus:ring-brand-500 transition flex flex-col items-center gap-1 ${
                  status === RECOMMENDATION_FEEDBACK_STATUSES.ACCEPTED
                    ? 'bg-emerald-50 text-emerald-700 border-emerald-500 ring-2 ring-emerald-200'
                    : 'bg-white text-gray-700 border-gray-200 hover:bg-gray-50'
                }`}
              >
                <span><span aria-hidden="true">👍 </span>Accept</span>
                <span className="text-3xs font-normal text-gray-600">Good match</span>
              </button>

              <button
                type="button"
                aria-pressed={status === RECOMMENDATION_FEEDBACK_STATUSES.REJECTED}
                onClick={() => setStatus(RECOMMENDATION_FEEDBACK_STATUSES.REJECTED)}
                className={`py-2 px-3 text-xs font-semibold rounded-xl border focus:outline-none focus:ring-2 focus:ring-brand-500 transition flex flex-col items-center gap-1 ${
                  status === RECOMMENDATION_FEEDBACK_STATUSES.REJECTED
                    ? 'bg-rose-50 text-rose-700 border-rose-500 ring-2 ring-rose-200'
                    : 'bg-white text-gray-700 border-gray-200 hover:bg-gray-50'
                }`}
              >
                <span><span aria-hidden="true">👎 </span>Reject</span>
                <span className="text-3xs font-normal text-gray-600">Poor match</span>
              </button>

              <button
                type="button"
                aria-pressed={status === RECOMMENDATION_FEEDBACK_STATUSES.IGNORED}
                onClick={() => setStatus(RECOMMENDATION_FEEDBACK_STATUSES.IGNORED)}
                className={`py-2 px-3 text-xs font-semibold rounded-xl border focus:outline-none focus:ring-2 focus:ring-brand-500 transition flex flex-col items-center gap-1 ${
                  status === RECOMMENDATION_FEEDBACK_STATUSES.IGNORED
                    ? 'bg-gray-100 text-gray-800 border-gray-400 ring-2 ring-gray-200'
                    : 'bg-white text-gray-700 border-gray-200 hover:bg-gray-50'
                }`}
              >
                <span><span aria-hidden="true">⏭️ </span>Ignore</span>
                <span className="text-3xs font-normal text-gray-600">Skip review</span>
              </button>
            </div>
          </div>

          <div>
            <label htmlFor="feedback-comment" className="block text-xs font-semibold text-gray-700 mb-1.5">
              Feedback Notes (Optional)
            </label>
            <textarea
              id="feedback-comment"
              rows="3"
              value={comment}
              onChange={(e) => setComment(e.target.value)}
              placeholder="e.g. Strong backend skills, but insufficient experience in Kubernetes..."
              className="w-full px-3 py-2 text-xs border border-gray-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-brand-500 focus:border-brand-500"
              maxLength={1000}
            />
            <p className="text-2xs text-gray-600 mt-1 text-right">
              {comment.length} / 1000 characters
            </p>
          </div>

          <div className="flex justify-end gap-2 pt-2 border-t border-gray-100">
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={onClose}
              disabled={isSubmitting}
            >
              Cancel
            </Button>
            <Button
              type="submit"
              variant="primary"
              size="sm"
              isLoading={isSubmitting}
              disabled={isSubmitting}
            >
              Submit Feedback
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
}
