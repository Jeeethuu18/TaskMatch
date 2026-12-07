import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import Sidebar from '../layout/Sidebar';
import Topbar from '../layout/Topbar';
import MobileSidebar from '../layout/MobileSidebar';
import { useAuth } from '../../context/AuthContext';
import { notificationService } from '../../services/notificationService';

vi.mock('../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

vi.mock('../../services/notificationService', () => ({
  notificationService: {
    getUnreadCount: vi.fn(),
  },
}));

describe('Layout and navigation components', () => {
  const logoutMock = vi.fn();

  beforeEach(() => {
    vi.clearAllMocks();
    notificationService.getUnreadCount.mockResolvedValue({ unreadCount: 0 });
  });

  describe('Sidebar', () => {
    it('renders role-specific navigation links for CANDIDATE and handles Sign Out', async () => {
      const user = userEvent.setup();
      const onNavigate = vi.fn();
      useAuth.mockReturnValue({
        user: { email: 'cand@taskmatch.com', role: 'CANDIDATE' },
        logout: logoutMock,
      });

      render(
        <MemoryRouter initialEntries={['/candidate']}>
          <Sidebar onNavigate={onNavigate} />
        </MemoryRouter>
      );

      expect(screen.getByText('cand@taskmatch.com')).toBeInTheDocument();
      expect(screen.getByText('Candidate')).toBeInTheDocument();
      expect(screen.getByRole('link', { name: 'Recommended Jobs' })).toHaveAttribute('href', '/jobs/recommended');
      expect(screen.getByRole('link', { name: 'My Applications' })).toHaveAttribute('href', '/applications');
      expect(screen.queryByRole('link', { name: 'Team Formation' })).not.toBeInTheDocument();
      expect(screen.queryByRole('link', { name: 'User Management' })).not.toBeInTheDocument();

      await user.click(screen.getByRole('button', { name: 'Sign Out' }));
      expect(onNavigate).toHaveBeenCalledTimes(1);
      expect(logoutMock).toHaveBeenCalledTimes(1);
    });

    it('renders ADMIN and MANAGER role-specific links accurately', () => {
      useAuth.mockReturnValue({
        user: { email: 'mgr@taskmatch.com', role: 'MANAGER' },
        logout: logoutMock,
      });

      const { rerender } = render(
        <MemoryRouter initialEntries={['/manager']}>
          <Sidebar />
        </MemoryRouter>
      );

      expect(screen.getByRole('link', { name: 'Team Formation' })).toHaveAttribute('href', '/team-formation');
      expect(screen.queryByRole('link', { name: 'User Management' })).not.toBeInTheDocument();

      useAuth.mockReturnValue({
        user: { email: 'admin@taskmatch.com', role: 'ADMIN' },
        logout: logoutMock,
      });

      rerender(
        <MemoryRouter initialEntries={['/admin']}>
          <Sidebar />
        </MemoryRouter>
      );

      expect(screen.getByRole('link', { name: 'User Management' })).toHaveAttribute('href', '/admin/users');
      expect(screen.getByRole('link', { name: 'Team Formation' })).toHaveAttribute('href', '/team-formation');
    });
  });

  describe('Topbar', () => {
    it('displays user details, unread notification badge, and interactive controls', async () => {
      const user = userEvent.setup();
      const onOpenMobileSidebar = vi.fn();
      useAuth.mockReturnValue({
        user: { email: 'hr@taskmatch.com', role: 'HR' },
        logout: logoutMock,
      });
      notificationService.getUnreadCount.mockResolvedValue({ unreadCount: 120 });

      render(
        <MemoryRouter>
          <Topbar title="Recruitment Hub" onOpenMobileSidebar={onOpenMobileSidebar} />
        </MemoryRouter>
      );

      expect(screen.getByText('Recruitment Hub')).toBeInTheDocument();
      expect(screen.getByText('hr@taskmatch.com')).toBeInTheDocument();

      const badge = await screen.findByTestId('unread-badge');
      expect(badge).toHaveTextContent('99+');

      await user.click(screen.getByRole('button', { name: 'Open sidebar navigation' }));
      expect(onOpenMobileSidebar).toHaveBeenCalledTimes(1);

      await user.click(screen.getByRole('button', { name: 'Sign out of platform' }));
      expect(logoutMock).toHaveBeenCalledTimes(1);
    });

    it('hides unread badge when unreadCount is zero', async () => {
      useAuth.mockReturnValue({
        user: { email: 'emp@taskmatch.com', role: 'EMPLOYEE' },
        logout: logoutMock,
      });
      notificationService.getUnreadCount.mockResolvedValue({ unreadCount: 0 });

      render(
        <MemoryRouter>
          <Topbar />
        </MemoryRouter>
      );

      await waitFor(() => expect(notificationService.getUnreadCount).toHaveBeenCalledTimes(1));
      expect(screen.queryByTestId('unread-badge')).not.toBeInTheDocument();
    });
  });

  describe('MobileSidebar', () => {
    it('renders dialog only when open and closes via button or Escape key', async () => {
      const user = userEvent.setup();
      const onClose = vi.fn();
      useAuth.mockReturnValue({
        user: { email: 'emp@taskmatch.com', role: 'EMPLOYEE' },
        logout: logoutMock,
      });

      const { rerender } = render(
        <MemoryRouter>
          <MobileSidebar isOpen={false} onClose={onClose} />
        </MemoryRouter>
      );

      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();

      rerender(
        <MemoryRouter>
          <MobileSidebar isOpen={true} onClose={onClose} />
        </MemoryRouter>
      );

      expect(screen.getByRole('dialog')).toBeInTheDocument();

      await user.keyboard('{Escape}');
      expect(onClose).toHaveBeenCalledTimes(1);

      await user.click(screen.getByRole('button', { name: 'Close sidebar navigation' }));
      expect(onClose).toHaveBeenCalledTimes(2);
    });
  });
});
