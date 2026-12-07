import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import RecommendationFeedbackModal from '../recommendations/RecommendationFeedbackModal';
import {
  RECOMMENDATION_FEEDBACK_STATUSES,
  recommendationService,
} from '../../services/recommendationService';

vi.mock('../../services/recommendationService', () => ({
  RECOMMENDATION_FEEDBACK_STATUSES: {
    NONE: 'NONE',
    ACCEPTED: 'ACCEPTED',
    REJECTED: 'REJECTED',
    IGNORED: 'IGNORED',
  },
  recommendationService: {
    submitRecommendationFeedback: vi.fn(),
  },
}));

describe('RecommendationFeedbackModal component', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('does not render dialog when isOpen is false', () => {
    render(
      <RecommendationFeedbackModal
        isOpen={false}
        onClose={vi.fn()}
        historyId={42}
      />
    );

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('submits selected evaluation decision and notes, then invokes callbacks', async () => {
    const user = userEvent.setup();
    const onClose = vi.fn();
    const onFeedbackSaved = vi.fn();
    const updatedRecord = { id: 42, feedbackStatus: 'REJECTED', feedbackComment: 'Needs Spring Boot experience' };
    recommendationService.submitRecommendationFeedback.mockResolvedValue(updatedRecord);

    render(
      <RecommendationFeedbackModal
        isOpen={true}
        onClose={onClose}
        historyId={42}
        currentStatus={RECOMMENDATION_FEEDBACK_STATUSES.NONE}
        onFeedbackSaved={onFeedbackSaved}
      />
    );

    expect(screen.getByRole('dialog')).toBeInTheDocument();
    expect(screen.getByText('History Record #42')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /reject/i }));

    const textarea = screen.getByPlaceholderText(/strong backend skills/i);
    await user.type(textarea, '  Needs Spring Boot experience  ');
    expect(screen.getByText('32 / 1000 characters')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Submit Feedback' }));

    await waitFor(() => {
      expect(recommendationService.submitRecommendationFeedback).toHaveBeenCalledWith(42, {
        status: 'REJECTED',
        comment: 'Needs Spring Boot experience',
      });
    });

    expect(onFeedbackSaved).toHaveBeenCalledWith(updatedRecord);
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('displays API error message and keeps modal open when submission fails', async () => {
    const user = userEvent.setup();
    const onClose = vi.fn();
    recommendationService.submitRecommendationFeedback.mockRejectedValue({
      data: { message: 'Feedback window expired.' },
    });

    render(
      <RecommendationFeedbackModal
        isOpen={true}
        onClose={onClose}
        historyId={99}
      />
    );

    await user.click(screen.getByRole('button', { name: 'Submit Feedback' }));

    expect(await screen.findByText('Feedback window expired.')).toBeInTheDocument();
    expect(onClose).not.toHaveBeenCalled();
  });
});
