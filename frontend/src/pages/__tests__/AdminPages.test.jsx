import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import AdminDashboard from '../admin/AdminDashboard';
import AdminUsersPage from '../admin/AdminUsersPage';
import { useAuth } from '../../context/AuthContext';
import { analyticsService } from '../../services/analyticsService';
import api from '../../services/api';
import adminUserService from '../../services/adminUserService';

vi.mock('../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

describe('Admin role pages', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuth.mockReturnValue({
      user: { id: 1, email: 'admin@taskmatch.com', role: 'ADMIN' },
      isAuthenticated: true,
      loading: false,
    });
  });

  describe('AdminDashboard', () => {
    it('displays system operational health and analytics overview metrics', async () => {
      const user = userEvent.setup();
      vi.spyOn(analyticsService, 'getOverviewAnalytics')
        .mockRejectedValueOnce({ message: 'Admin analytics unreachable' })
        .mockResolvedValueOnce({
          workforce: { totalUsers: 50, totalEmployees: 25, totalCandidates: 20 },
          projects: { totalProjects: 10, activeProjects: 6 },
          jobs: { totalJobs: 15, openJobs: 8 },
          tasks: { totalTasks: 42 },
          applications: { totalApplications: 64 },
        });
      vi.spyOn(api, 'get')
        .mockRejectedValueOnce(new Error('Down'))
        .mockResolvedValueOnce({ status: 'UP', components: { database: 'UP' } });

      render(
        <MemoryRouter>
          <AdminDashboard />
        </MemoryRouter>
      );

      expect(await screen.findByRole('alert')).toHaveTextContent('Admin analytics unreachable');

      await user.click(screen.getByRole('button', { name: 'Try Again' }));
      expect(await screen.findByText('Operational')).toBeInTheDocument();
      expect(screen.getByText('PostgreSQL & Spring Boot UP')).toBeInTheDocument();
      expect(screen.getByText('50')).toBeInTheDocument();
      expect(screen.getByRole('link', { name: 'User Management' })).toHaveAttribute(
        'href',
        '/admin/users'
      );
    });
  });

  describe('AdminUsersPage', () => {
    const samplePage1 = {
      content: [
        {
          id: 1,
          email: 'admin@taskmatch.com',
          displayName: 'Primary Admin',
          role: 'ADMIN',
          enabled: true,
          status: 'ACTIVE',
          jobTitle: 'System Admin',
          location: 'Bengaluru',
          createdAt: '2026-01-10T10:00:00Z',
        },
        {
          id: 2,
          email: 'recruiter@taskmatch.com',
          displayName: 'Priya Sharma',
          role: 'HR',
          enabled: true,
          status: 'ACTIVE',
          jobTitle: 'Talent Partner',
          location: 'Mumbai',
          createdAt: '2026-02-15T10:00:00Z',
        },
      ],
      totalPages: 2,
      totalElements: 12,
    };

    it('renders user directory, handles search, filtering, pagination, and self-deactivation guard', async () => {
      const user = userEvent.setup();
      const getUsersSpy = vi
        .spyOn(adminUserService, 'getUsers')
        .mockResolvedValue(samplePage1);

      render(
        <MemoryRouter>
          <AdminUsersPage />
        </MemoryRouter>
      );

      expect(await screen.findByText('Primary Admin')).toBeInTheDocument();
      expect(screen.getByText('You')).toBeInTheDocument();
      expect(screen.getByText('Priya Sharma')).toBeInTheDocument();

      const deactivateButtons = screen.getAllByRole('button', { name: 'Deactivate' });
      expect(deactivateButtons[0]).toBeDisabled();
      expect(deactivateButtons[1]).toBeEnabled();

      await user.click(screen.getByRole('button', { name: 'Next →' }));
      await waitFor(() =>
        expect(getUsersSpy).toHaveBeenCalledWith(
          expect.objectContaining({ page: 1, size: 10 })
        )
      );

      await user.type(screen.getByPlaceholderText('Search by email or name...'), 'priya');
      await user.click(screen.getByRole('button', { name: 'Search' }));

      await waitFor(() =>
        expect(getUsersSpy).toHaveBeenCalledWith(
          expect.objectContaining({ page: 0, search: 'priya' })
        )
      );

      const selectBoxes = screen.getAllByRole('combobox');
      await user.selectOptions(selectBoxes[0], 'HR');
      await waitFor(() =>
        expect(getUsersSpy).toHaveBeenCalledWith(
          expect.objectContaining({ role: 'HR', page: 0 })
        )
      );
    });

    it('opens details, role-change confirmation, and status deactivation confirmation modals', async () => {
      const user = userEvent.setup();
      vi.spyOn(adminUserService, 'getUsers').mockResolvedValue({
        ...samplePage1,
        totalPages: 1,
        totalElements: 2,
      });
      const detailsSpy = vi.spyOn(adminUserService, 'getUserDetails').mockResolvedValue({
        id: 2,
        displayName: 'Priya Sharma',
        email: 'recruiter@taskmatch.com',
        phone: '9988776655',
        location: 'Mumbai',
        currentJobTitle: 'Talent Partner',
        yearsOfExperience: 6,
        education: 'MBA',
      });
      const roleSpy = vi.spyOn(adminUserService, 'updateUserRole').mockResolvedValue({});
      const statusSpy = vi.spyOn(adminUserService, 'updateUserStatus').mockResolvedValue({});

      render(
        <MemoryRouter>
          <AdminUsersPage />
        </MemoryRouter>
      );

      expect(await screen.findByText('Priya Sharma')).toBeInTheDocument();

      const detailButtons = screen.getAllByRole('button', { name: 'Details' });
      await user.click(detailButtons[1]);
      await waitFor(() => expect(detailsSpy).toHaveBeenCalledWith(2));
      expect(await screen.findByText('User Administrative Details')).toBeInTheDocument();
      expect(screen.getByText('6 years')).toBeInTheDocument();
      await user.click(screen.getByRole('button', { name: 'Close' }));

      const roleButtons = screen.getAllByRole('button', { name: 'Role' });
      await user.click(roleButtons[1]);
      expect(screen.getByRole('heading', { name: 'Change User Role' })).toBeInTheDocument();

      const confirmRoleBtn = screen.getByRole('button', { name: 'Confirm Role Change' });
      expect(confirmRoleBtn).toBeDisabled();

      const selects = screen.getAllByRole('combobox');
      await user.selectOptions(selects[selects.length - 1], 'MANAGER');
      expect(confirmRoleBtn).toBeEnabled();

      await user.click(confirmRoleBtn);
      await waitFor(() => expect(roleSpy).toHaveBeenCalledWith(2, 'MANAGER'));
      expect(
        await screen.findByText('Successfully updated role for recruiter@taskmatch.com to MANAGER.')
      ).toBeInTheDocument();

      const deactivateButtons = screen.getAllByRole('button', { name: 'Deactivate' });
      await user.click(deactivateButtons[1]);
      expect(screen.getByRole('heading', { name: 'Deactivate Account' })).toBeInTheDocument();
      await user.click(screen.getByRole('button', { name: 'Confirm Deactivation' }));

      await waitFor(() => expect(statusSpy).toHaveBeenCalledWith(2, false));
      expect(
        await screen.findByText('Successfully deactivated account for recruiter@taskmatch.com.')
      ).toBeInTheDocument();
    });

    it('renders empty and error states with retry button', async () => {
      const user = userEvent.setup();
      const getUsersSpy = vi
        .spyOn(adminUserService, 'getUsers')
        .mockRejectedValueOnce({ data: { error: 'Forbidden access' } })
        .mockResolvedValue({ content: [], totalPages: 1, totalElements: 0 });

      render(
        <MemoryRouter>
          <AdminUsersPage />
        </MemoryRouter>
      );

      expect(await screen.findByRole('alert')).toHaveTextContent('Forbidden access');

      await user.click(screen.getByRole('button', { name: 'Try Again' }));
      await waitFor(() => expect(getUsersSpy).toHaveBeenCalledTimes(2));

      expect(await screen.findByRole('heading', { name: 'No Users Found' })).toBeInTheDocument();
      expect(
        screen.getByText('There are currently no user accounts registered in the system.')
      ).toBeInTheDocument();
      expect(
        screen.queryByText('There is currently no information available in this section.')
      ).not.toBeInTheDocument();

      await user.type(screen.getByPlaceholderText('Search by email or name...'), 'nonexistent');
      await user.click(screen.getByRole('button', { name: 'Search' }));

      expect(
        await screen.findByText('No registered users match your search or filter criteria.')
      ).toBeInTheDocument();
      expect(
        screen.queryByText('There is currently no information available in this section.')
      ).not.toBeInTheDocument();
    });
  });
});
