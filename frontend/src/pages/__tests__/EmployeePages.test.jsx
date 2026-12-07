import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import EmployeeDashboard from '../employee/EmployeeDashboard';
import MyTasksPage from '../tasks/MyTasksPage';
import ProjectsPage from '../projects/ProjectsPage';
import { useAuth } from '../../context/AuthContext';
import taskService from '../../services/taskService';
import projectService from '../../services/projectService';

vi.mock('../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

describe('Employee role pages', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuth.mockReturnValue({
      user: { id: 20, email: 'employee@taskmatch.com', role: 'EMPLOYEE' },
      isAuthenticated: true,
      loading: false,
    });
  });

  describe('EmployeeDashboard', () => {
    it('displays workload capacity metrics including OVER_CAPACITY badge and retry on failure', async () => {
      const user = userEvent.setup();
      const workloadSpy = vi
        .spyOn(taskService, 'getMyWorkload')
        .mockRejectedValueOnce({ message: 'Workload API down' })
        .mockResolvedValueOnce({
          totalAssignedTasks: 5,
          activeTasksCount: 4,
          completedTasksCount: 1,
          activeEstimatedHours: 48,
          capacityThreshold: 40,
          overloaded: true,
        });
      vi.spyOn(projectService, 'getMyProjects')
        .mockRejectedValueOnce(new Error('Network error'))
        .mockResolvedValueOnce([{ id: 1, name: 'Core Platform' }]);

      render(
        <MemoryRouter>
          <EmployeeDashboard />
        </MemoryRouter>
      );

      expect(await screen.findByRole('alert')).toHaveTextContent('Workload API down');

      await user.click(screen.getByRole('button', { name: 'Try Again' }));
      await waitFor(() => expect(workloadSpy).toHaveBeenCalledTimes(2));

      expect(await screen.findByText('OVER_CAPACITY')).toBeInTheDocument();
      expect(screen.getByText('Overloaded')).toBeInTheDocument();
      expect(screen.getByText('48.0h')).toBeInTheDocument();
      expect(screen.getByText('employee@taskmatch.com')).toBeInTheDocument();
    });
  });

  describe('MyTasksPage', () => {
    it('loads tasks, filters by status, updates execution via modal, and handles filtered empty state', async () => {
      const user = userEvent.setup();
      const getTasksSpy = vi
        .spyOn(taskService, 'getMyTasks')
        .mockResolvedValueOnce([
          {
            id: 71,
            title: 'Build Analytics Endpoint',
            status: 'TODO',
            priority: 'HIGH',
            progressPercentage: 10,
            estimatedHours: 8,
            projectId: 3,
            projectName: 'Analytics Suite',
          },
        ])
        .mockResolvedValueOnce([
          {
            id: 71,
            title: 'Build Analytics Endpoint',
            status: 'IN_PROGRESS',
            priority: 'HIGH',
            progressPercentage: 50,
            estimatedHours: 8,
            projectId: 3,
            projectName: 'Analytics Suite',
          },
        ])
        .mockResolvedValueOnce([]);

      const execSpy = vi.spyOn(taskService, 'updateTaskExecution').mockResolvedValueOnce({});

      render(
        <MemoryRouter>
          <MyTasksPage />
        </MemoryRouter>
      );

      expect(await screen.findByText('Build Analytics Endpoint')).toBeInTheDocument();

      await user.click(screen.getByRole('button', { name: /update progress/i }));
      expect(screen.getByRole('dialog')).toBeInTheDocument();

      await user.click(screen.getByRole('button', { name: '50%' }));
      await user.click(screen.getByRole('button', { name: 'Save Execution Progress' }));

      await waitFor(() => {
        expect(execSpy).toHaveBeenCalledWith(71, {
          status: 'IN_PROGRESS',
          progressPercentage: 50,
        });
      });

      await waitFor(() => expect(getTasksSpy).toHaveBeenCalledTimes(2));

      await user.click(screen.getByRole('button', { name: 'Cancelled' }));
      await waitFor(() => expect(getTasksSpy).toHaveBeenLastCalledWith('CANCELLED'));

      expect(
        await screen.findByRole('heading', { name: 'No Cancelled Tasks' })
      ).toBeInTheDocument();
    });
  });

  describe('ProjectsPage as EMPLOYEE', () => {
    it('loads enrolled employee projects and renders empty state when unassigned', async () => {
      const myProjectsSpy = vi
        .spyOn(projectService, 'getMyProjects')
        .mockResolvedValueOnce([
          {
            id: 14,
            name: 'Recommendation Engine v2',
            status: 'ACTIVE',
            membershipRole: 'LEAD',
            description: 'Workforce optimization initiative',
          },
        ])
        .mockResolvedValueOnce([]);

      const { unmount } = render(
        <MemoryRouter>
          <ProjectsPage />
        </MemoryRouter>
      );

      expect(screen.getByRole('heading', { name: 'My Enrolled Projects' })).toBeInTheDocument();
      expect(screen.queryByRole('link', { name: '+ Create Project' })).not.toBeInTheDocument();
      expect(await screen.findByText('Recommendation Engine v2')).toBeInTheDocument();
      expect(myProjectsSpy).toHaveBeenCalledTimes(1);
      unmount();

      render(
        <MemoryRouter>
          <ProjectsPage />
        </MemoryRouter>
      );

      expect(
        await screen.findByRole('heading', { name: 'No Enrolled Projects' })
      ).toBeInTheDocument();
    });
  });
});
