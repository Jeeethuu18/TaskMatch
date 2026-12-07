import React from 'react';
import { describe, it, expect, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import JobFilters from '../jobs/JobFilters';

describe('JobFilters component', () => {
  it('renders filter dropdowns and triggers change handlers', async () => {
    const user = userEvent.setup();
    const onStatusChange = vi.fn();
    const onEmploymentTypeChange = vi.fn();
    const onReset = vi.fn();

    render(
      <JobFilters
        selectedStatus="ALL"
        selectedEmploymentType="ALL"
        onStatusChange={onStatusChange}
        onEmploymentTypeChange={onEmploymentTypeChange}
        onReset={onReset}
      />
    );

    const statusSelect = screen.getByLabelText('Status:');
    const typeSelect = screen.getByLabelText('Type:');

    expect(statusSelect).toHaveValue('ALL');
    expect(typeSelect).toHaveValue('ALL');
    expect(screen.queryByRole('button', { name: /clear filters/i })).not.toBeInTheDocument();

    await user.selectOptions(statusSelect, 'OPEN');
    expect(onStatusChange).toHaveBeenCalledWith('OPEN');

    await user.selectOptions(typeSelect, 'CONTRACT');
    expect(onEmploymentTypeChange).toHaveBeenCalledWith('CONTRACT');
  });

  it('shows Clear Filters button when filters are active and resets on click', async () => {
    const user = userEvent.setup();
    const onReset = vi.fn();

    render(
      <JobFilters
        selectedStatus="OPEN"
        selectedEmploymentType="ALL"
        onStatusChange={vi.fn()}
        onEmploymentTypeChange={vi.fn()}
        onReset={onReset}
      />
    );

    const clearBtn = screen.getByRole('button', { name: /clear filters/i });
    expect(clearBtn).toBeInTheDocument();

    await user.click(clearBtn);
    expect(onReset).toHaveBeenCalledTimes(1);
  });
});
