import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
import RegisterPage from '../RegisterPage';
import { useAuth } from '../../context/AuthContext';

vi.mock('../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

describe('RegisterPage component', () => {
  const registerMock = vi.fn();

  beforeEach(() => {
    vi.clearAllMocks();
    useAuth.mockReturnValue({ register: registerMock });
  });

  function renderRegister() {
    return render(
      <MemoryRouter initialEntries={['/register']}>
        <Routes>
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/login" element={<div>Sign In Screen</div>} />
        </Routes>
      </MemoryRouter>
    );
  }

  it('renders fields with CANDIDATE default role and enforces client-side validation', async () => {
    const user = userEvent.setup();
    renderRegister();

    expect(screen.getByRole('heading', { name: 'Create TaskMatch Account' })).toBeInTheDocument();
    const roleSelect = screen.getByLabelText(/account role/i);
    expect(roleSelect).toHaveValue('CANDIDATE');

    await user.click(screen.getByRole('button', { name: 'Create Account' }));
    expect(screen.getByText('Email is required')).toBeInTheDocument();
    expect(screen.getByText('Password is required')).toBeInTheDocument();

    await user.type(screen.getByLabelText(/email address/i), 'invalid');
    await user.type(screen.getByLabelText(/^password/i), '123');
    await user.click(screen.getByRole('button', { name: 'Create Account' }));

    expect(screen.getByText('Please enter a valid email address')).toBeInTheDocument();
    expect(screen.getByText('Password must be at least 6 characters long')).toBeInTheDocument();
    expect(registerMock).not.toHaveBeenCalled();
  });

  it('shows pending loading state and renders backend registration error', async () => {
    const user = userEvent.setup();
    let rejectRegister;
    registerMock.mockImplementationOnce(
      () =>
        new Promise((_, reject) => {
          rejectRegister = reject;
        })
    );

    renderRegister();

    await user.type(screen.getByLabelText(/email address/i), 'dup@taskmatch.com');
    await user.type(screen.getByLabelText(/^password/i), 'StrongPass123!');
    await user.selectOptions(screen.getByLabelText(/account role/i), 'EMPLOYEE');
    await user.click(screen.getByRole('button', { name: 'Create Account' }));

    expect(registerMock).toHaveBeenCalledWith('dup@taskmatch.com', 'StrongPass123!', 'EMPLOYEE');
    expect(screen.getByRole('button', { name: 'Registering Account...' })).toBeDisabled();

    rejectRegister({ data: { message: 'Email is already registered.' } });

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Registration Error');
    expect(alert).toHaveTextContent('Email is already registered.');
  });

  it('submits valid registration, resets form, shows success alert, and navigates to /login', async () => {
    const user = userEvent.setup();
    registerMock.mockResolvedValueOnce({ email: 'newuser@taskmatch.com', role: 'HR' });

    renderRegister();

    await user.type(screen.getByLabelText(/email address/i), 'newuser@taskmatch.com');
    await user.type(screen.getByLabelText(/^password/i), 'Password123!');
    await user.selectOptions(screen.getByLabelText(/account role/i), 'HR');
    await user.click(screen.getByRole('button', { name: 'Create Account' }));

    const status = await screen.findByRole('status');
    expect(status).toHaveTextContent('Registration Successful!');
    expect(status).toHaveTextContent('newuser@taskmatch.com');

    expect(screen.getByLabelText(/email address/i)).toHaveValue('');
    expect(screen.getByLabelText(/^password/i)).toHaveValue('');
    expect(screen.getByLabelText(/account role/i)).toHaveValue('CANDIDATE');

    await user.click(screen.getByRole('button', { name: 'Proceed to Sign In' }));
    await waitFor(() => {
      expect(screen.getByText('Sign In Screen')).toBeInTheDocument();
    });
  });
});
