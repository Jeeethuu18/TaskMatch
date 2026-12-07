import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
import LoginPage from '../LoginPage';
import { useAuth } from '../../context/AuthContext';

vi.mock('../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

describe('LoginPage component', () => {
  const loginMock = vi.fn();

  beforeEach(() => {
    vi.clearAllMocks();
    useAuth.mockReturnValue({ login: loginMock });
  });

  function renderLogin(initialEntry = '/login') {
    return render(
      <MemoryRouter initialEntries={[initialEntry]}>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/hr" element={<div>HR Workspace</div>} />
          <Route path="/candidate" element={<div>Candidate Workspace</div>} />
          <Route path="/projects" element={<div>Projects Workspace</div>} />
          <Route path="/register" element={<div>Register Screen</div>} />
        </Routes>
      </MemoryRouter>
    );
  }

  it('renders login form, toggles password visibility, and validates required and email formats', async () => {
    const user = userEvent.setup();
    renderLogin();

    expect(screen.getByRole('heading', { name: 'Sign In to TaskMatch' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Register now' })).toHaveAttribute('href', '/register');

    await user.click(screen.getByRole('button', { name: 'Sign In' }));

    expect(screen.getByText('Email is required')).toBeInTheDocument();
    expect(screen.getByText('Password is required')).toBeInTheDocument();
    expect(loginMock).not.toHaveBeenCalled();

    const emailInput = screen.getByLabelText(/email address/i);
    const passwordInput = screen.getByLabelText(/^password/i);
    const toggleCheckbox = screen.getByRole('checkbox', { name: /show password/i });

    await user.type(emailInput, 'not-an-email');
    await user.type(passwordInput, 'Secret123!');
    await user.click(toggleCheckbox);
    expect(passwordInput).toHaveAttribute('type', 'text');

    await user.click(screen.getByRole('button', { name: 'Sign In' }));
    expect(screen.getByText('Please enter a valid email address')).toBeInTheDocument();
    expect(loginMock).not.toHaveBeenCalled();
  });

  it('shows disabled loading state during submission and displays server error alert on failure', async () => {
    const user = userEvent.setup();
    let rejectLogin;
    loginMock.mockImplementationOnce(
      () =>
        new Promise((_, reject) => {
          rejectLogin = reject;
        })
    );

    renderLogin();

    await user.type(screen.getByLabelText(/email address/i), '  user@taskmatch.com ');
    await user.type(screen.getByLabelText(/^password/i), 'WrongPass123');
    await user.click(screen.getByRole('button', { name: 'Sign In' }));

    expect(loginMock).toHaveBeenCalledWith('user@taskmatch.com', 'WrongPass123');
    const loadingBtn = screen.getByRole('button', { name: 'Authenticating...' });
    expect(loadingBtn).toBeDisabled();
    expect(screen.getByLabelText(/email address/i)).toBeDisabled();

    rejectLogin({ data: { message: 'Bad credentials' } });

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Authentication Failed');
    expect(alert).toHaveTextContent('Bad credentials');
    expect(screen.getByRole('button', { name: 'Sign In' })).toBeEnabled();

    await user.click(screen.getByRole('button', { name: 'Dismiss error' }));
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('redirects to the role dashboard after successful login, or preserves previous destination', async () => {
    const user = userEvent.setup();
    loginMock.mockResolvedValueOnce({ role: 'HR', email: 'hr@taskmatch.com', token: 'jwt' });

    renderLogin();

    await user.type(screen.getByLabelText(/email address/i), 'hr@taskmatch.com');
    await user.type(screen.getByLabelText(/^password/i), 'ValidPass123!');
    await user.click(screen.getByRole('button', { name: 'Sign In' }));

    await waitFor(() => {
      expect(screen.getByText('HR Workspace')).toBeInTheDocument();
    });

    loginMock.mockResolvedValueOnce({ role: 'CANDIDATE', email: 'cand@taskmatch.com', token: 'jwt' });
    renderLogin({ pathname: '/login', state: { from: { pathname: '/projects' } } });

    const emailInputs = screen.getAllByLabelText(/email address/i);
    const passInputs = screen.getAllByLabelText(/^password/i);
    const submitButtons = screen.getAllByRole('button', { name: 'Sign In' });

    await user.type(emailInputs[emailInputs.length - 1], 'cand@taskmatch.com');
    await user.type(passInputs[passInputs.length - 1], 'ValidPass123!');
    await user.click(submitButtons[submitButtons.length - 1]);

    await waitFor(() => {
      expect(screen.getByText('Projects Workspace')).toBeInTheDocument();
    });
  });
});
