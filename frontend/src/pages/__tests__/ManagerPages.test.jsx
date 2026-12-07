import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import ManagerDashboard from '../manager/ManagerDashboard';
import TeamFormationPage from '../manager/TeamFormationPage';
import ProjectsPage from '../projects/ProjectsPage';
import { useAuth } from '../../context/AuthContext';
import projectService from '../../services/projectService';
import workforceIntelligenceService from '../../services/workforceIntelligenceService';
import taskService from '../../services/taskService';
import skillService from '../../services/skillService';
import teamFormationService from '../../services/teamFormationService';

vi.mock('../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

describe('Manager role pages', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuth.mockReturnValue({
      user: { id: 40, email: 'manager@taskmatch.com', role: 'MANAGER' },
      isAuthenticated: true,
      loading: false,
    });
  });

  describe('ManagerDashboard', () => {
    it('displays managed project summary, CRITICAL delivery risk state, and retry handling', async () => {
      const user = userEvent.setup();
      vi.spyOn(projectService, 'getManagedSummary')
        .mockRejectedValueOnce({ data: { error: 'Summary service timeout' } })
        .mockResolvedValueOnce({
          totalProjects: 4,
          activeProjects: 3,
          totalTasks: 16,
          openTasks: 6,
          completedTasks: 10,
          totalMembers: 9,
        });
      vi.spyOn(workforceIntelligenceService, 'getDeliveryRiskSummary')
        .mockRejectedValueOnce(new Error('Fail'))
        .mockResolvedValueOnce({
          criticalRiskTasksCount: 2,
          highRiskTasksCount: 1,
          mediumRiskTasksCount: 0,
          lowRiskTasksCount: 13,
        });

      render(
        <MemoryRouter>
          <ManagerDashboard />
        </MemoryRouter>
      );

      expect(await screen.findByRole('alert')).toHaveTextContent('Summary service timeout');

      await user.click(screen.getByRole('button', { name: 'Try Again' }));
      expect(await screen.findByText('CRITICAL')).toBeInTheDocument();
      expect(screen.getByText('3 tasks at risk')).toBeInTheDocument();
      expect(screen.getByRole('link', { name: /team formation/i })).toHaveAttribute(
        'href',
        '/team-formation'
      );
    });
  });

  describe('TeamFormationPage as MANAGER', () => {
    it('filters projects to manager ownership, evaluates readiness, and executes confirmed team selection', async () => {
      const user = userEvent.setup();
      vi.spyOn(projectService, 'getAllProjects').mockResolvedValue([
        { id: 10, name: 'Owned Cloud Migration', status: 'ACTIVE', managerId: 40 },
        { id: 99, name: 'Other Manager Project', status: 'ACTIVE', managerId: 888 },
      ]);
      vi.spyOn(projectService, 'getProjectById').mockResolvedValue({
        id: 10,
        name: 'Owned Cloud Migration',
        status: 'ACTIVE',
        description: 'Migrate microservices to Kubernetes',
      });
      vi.spyOn(projectService, 'getProjectMembers').mockResolvedValue([
        { employeeId: 101, fullName: 'Arjun Mehta' },
      ]);
      vi.spyOn(taskService, 'getProjectTasks').mockResolvedValue([]);
      vi.spyOn(skillService, 'getSkills').mockResolvedValue([
        { id: 5, name: 'Kubernetes' },
        { id: 6, name: 'Java' },
      ]);

      const evalSpy = vi.spyOn(teamFormationService, 'evaluateTeamFormation').mockResolvedValue({
        eligibleCandidateCount: 1,
        requestedTeamSize: 2,
        sufficientCandidates: false,
        skillCoveragePercentage: 100,
        coveredSkillCount: 1,
        requiredSkillCount: 1,
        averageCandidateExperience: 5,
        averageCandidateUtilization: 40,
        candidates: [
          {
            employeeId: 101,
            employeeName: 'Arjun Mehta',
            employeeEmail: 'arjun@taskmatch.com',
            yearsOfExperience: 5,
            experienceSatisfied: true,
            matchedSkillCount: 1,
            requiredSkillCount: 1,
            skillCount: 4,
            skillCoveragePercentage: 100,
            workloadHours: 16,
            capacityHours: 40,
            utilizationPercentage: 40,
            availabilityStatus: 'AVAILABLE',
          },
        ],
      });

      const selectSpy = vi.spyOn(teamFormationService, 'selectTeam').mockResolvedValue({
        selectionStatus: 'SELECTED',
        optimizationScore: 92.5,
        explanation: 'Selected optimal team covering Kubernetes.',
        selectedEmployees: [
          {
            employeeId: 101,
            employeeName: 'Arjun Mehta',
            utilizationPercentage: 40,
            workloadHours: 16,
            capacityHours: 40,
            availabilityStatus: 'AVAILABLE',
            contributedSkillIds: [5],
          },
        ],
        skillContributions: [
          {
            skillId: 5,
            skillName: 'Kubernetes',
            requiredProficiency: 3,
            covered: true,
            contributingEmployeeIds: [101],
          },
        ],
      });

      render(
        <MemoryRouter>
          <TeamFormationPage />
        </MemoryRouter>
      );

      expect(await screen.findByText('Migrate microservices to Kubernetes')).toBeInTheDocument();
      expect(screen.queryByRole('option', { name: /Other Manager Project/ })).not.toBeInTheDocument();

      const skillSearch = screen.getByPlaceholderText(/search canonical skills/i);
      await user.type(skillSearch, 'Kube');
      await user.click(await screen.findByRole('button', { name: 'Kubernetes' }));

      const sizeInput = screen.getByLabelText(/target team size/i);
      await user.clear(sizeInput);
      await user.type(sizeInput, '2');

      await user.click(screen.getByRole('button', { name: 'Evaluate Team Readiness' }));

      await waitFor(() =>
        expect(evalSpy).toHaveBeenCalledWith(10, {
          requestedTeamSize: 2,
          minimumExperienceYears: 0,
          requiredSkillIds: [5],
          requiredSkillProficiencies: { 5: 3 },
        })
      );

      expect(await screen.findByText('arjun@taskmatch.com')).toBeInTheDocument();

      await user.click(screen.getByRole('button', { name: /optimize & select team/i }));
      expect(
        screen.getByRole('heading', { name: 'Confirm Team Selection Optimization' })
      ).toBeInTheDocument();

      await user.click(screen.getByRole('button', { name: 'Confirm & Select' }));

      await waitFor(() =>
        expect(selectSpy).toHaveBeenCalledWith(10, {
          requestedTeamSize: 2,
          requiredSkillIds: [5],
          requiredSkillProficiencies: { 5: 3 },
          maximumCandidatesToEvaluate: 100,
        })
      );

      expect(await screen.findByText('92.5 / 100')).toBeInTheDocument();
      expect(screen.getByText('Selected optimal team covering Kubernetes.')).toBeInTheDocument();
    });

    it('renders empty state when manager has no accessible projects', async () => {
      vi.spyOn(projectService, 'getAllProjects').mockResolvedValue([]);
      vi.spyOn(skillService, 'getSkills').mockResolvedValue([]);

      render(
        <MemoryRouter>
          <TeamFormationPage />
        </MemoryRouter>
      );

      expect(
        await screen.findByRole('heading', { name: 'No Managed Projects Found' })
      ).toBeInTheDocument();
      expect(
        screen.getByText(
          'You currently do not manage any projects. Create a new project initiative before evaluating team formation.'
        )
      ).toBeInTheDocument();
      expect(
        screen.queryByText('There is currently no information available in this section.')
      ).not.toBeInTheDocument();

      const createLink = screen.getByRole('link', { name: '+ Create Project' });
      expect(createLink).toHaveAttribute('href', '/projects/new');
      expect(screen.getByRole('button', { name: '+ Create Project' })).toBeInTheDocument();
    });
  });

  describe('ProjectsPage as MANAGER', () => {
    it('renders manager status filters and triggers filtered API calls', async () => {
      const user = userEvent.setup();
      const getAllSpy = vi
        .spyOn(projectService, 'getAllProjects')
        .mockResolvedValueOnce([{ id: 1, name: 'Billing Revamp', status: 'PLANNING' }])
        .mockResolvedValueOnce([{ id: 2, name: 'Search Engine v3', status: 'ACTIVE' }]);

      render(
        <MemoryRouter>
          <ProjectsPage />
        </MemoryRouter>
      );

      expect(screen.getByRole('link', { name: '+ Create Project' })).toHaveAttribute(
        'href',
        '/projects/new'
      );
      expect(await screen.findByText('Billing Revamp')).toBeInTheDocument();

      await user.click(screen.getByRole('button', { name: 'Active' }));
      await waitFor(() => expect(getAllSpy).toHaveBeenLastCalledWith({ status: 'ACTIVE' }));
      expect(await screen.findByText('Search Engine v3')).toBeInTheDocument();
    });
  });
});
