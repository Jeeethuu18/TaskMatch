import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import BasicInfoForm from '../profile/BasicInfoForm';
import profileService from '../../services/profileService';

vi.mock('../../services/profileService', () => ({
  default: {
    updateBasicInfo: vi.fn(),
  },
}));

describe('BasicInfoForm component', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('validates 10-digit phone number and required location before submission', async () => {
    const user = userEvent.setup();
    const onSaveSuccess = vi.fn();

    render(
      <BasicInfoForm
        profile={{ firstName: 'Asha', lastName: 'Rao', phone: '', location: '', bio: '' }}
        onSaveSuccess={onSaveSuccess}
        onCancel={vi.fn()}
      />
    );

    await user.type(screen.getByLabelText(/phone number/i), 'abc12345');
    expect(screen.getByLabelText(/phone number/i)).toHaveValue('12345');

    await user.click(screen.getByRole('button', { name: 'Save Basic Details' }));

    expect(screen.getByText('Phone number must contain exactly 10 digits.')).toBeInTheDocument();
    expect(screen.getByText('Please select a location.')).toBeInTheDocument();
    expect(profileService.updateBasicInfo).not.toHaveBeenCalled();
    expect(onSaveSuccess).not.toHaveBeenCalled();
  });

  it('submits valid sanitized details and handles server error cleanly', async () => {
    const user = userEvent.setup();
    const onSaveSuccess = vi.fn();
    profileService.updateBasicInfo.mockRejectedValueOnce({
      data: { error: 'Phone number already in use.' },
    });

    render(
      <BasicInfoForm
        profile={{ firstName: 'Asha', lastName: 'Rao', phone: '', location: '', bio: '' }}
        onSaveSuccess={onSaveSuccess}
        onCancel={vi.fn()}
      />
    );

    await user.type(screen.getByLabelText(/phone number/i), '9876543210');
    await user.selectOptions(screen.getByLabelText(/location \/ city/i), 'Bengaluru');
    await user.type(screen.getByLabelText(/professional bio/i), 'Backend developer');

    await user.click(screen.getByRole('button', { name: 'Save Basic Details' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Phone number already in use.');

    const updated = {
      firstName: 'Asha',
      lastName: 'Rao',
      phone: '9876543210',
      location: 'Bengaluru',
      bio: 'Backend developer',
    };
    profileService.updateBasicInfo.mockResolvedValueOnce(updated);

    await user.click(screen.getByRole('button', { name: 'Save Basic Details' }));

    await waitFor(() => {
      expect(profileService.updateBasicInfo).toHaveBeenLastCalledWith(updated);
    });
    expect(onSaveSuccess).toHaveBeenCalledWith(updated, 'Basic profile details updated successfully.');
  });
});
