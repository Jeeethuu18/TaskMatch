import React from 'react';
import { describe, it, expect, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import TaskExecutionModal from '../tasks/TaskExecutionModal';

describe('TaskExecutionModal component', () => {
  const sampleTask = {
    id: 11,
    title: 'Implement OAuth Callback',
    status: 'TODO',
    progressPercentage: 0,
  };

  it('does not render when closed or missing task', () => {
    render(
      <TaskExecutionModal
        task={sampleTask}
        isOpen={false}
        onClose={vi.fn()}
        onSave={vi.fn()}
      />
    );

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('syncs preset progress buttons and status selection before saving', async () => {
    const user = userEvent.setup();
    const onSave = vi.fn();
    const onClose = vi.fn();

    render(
      <TaskExecutionModal
        task={sampleTask}
        isOpen={true}
        onClose={onClose}
        onSave={onSave}
      />
    );

    expect(screen.getByRole('dialog')).toBeInTheDocument();
    expect(screen.getByText('Implement OAuth Callback')).toBeInTheDocument();

    const statusSelect = screen.getByLabelText('Task Status');
    expect(statusSelect).toHaveValue('TODO');

    await user.click(screen.getByRole('button', { name: '50%' }));
    expect(statusSelect).toHaveValue('IN_PROGRESS');
    expect(screen.getByText('50%', { selector: 'span' })).toBeInTheDocument();

    await user.selectOptions(statusSelect, 'COMPLETED');
    expect(screen.getByText('100%', { selector: 'span' })).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Save Execution Progress' }));
    expect(onSave).toHaveBeenCalledWith({
      status: 'COMPLETED',
      progressPercentage: 100,
    });
  });

  it('closes on Escape key and Cancel click', async () => {
    const user = userEvent.setup();
    const onClose = vi.fn();

    render(
      <TaskExecutionModal
        task={sampleTask}
        isOpen={true}
        onClose={onClose}
        onSave={vi.fn()}
      />
    );

    await user.keyboard('{Escape}');
    expect(onClose).toHaveBeenCalledTimes(1);

    await user.click(screen.getByRole('button', { name: 'Cancel' }));
    expect(onClose).toHaveBeenCalledTimes(2);
  });
});
