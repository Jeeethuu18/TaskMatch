import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
import HRDashboard from '../hr/HRDashboard';
import JobsPage from '../jobs/JobsPage';
import JobDetailsPage from '../jobs/JobDetailsPage';
import RecommendationsPage from '../recommendations/RecommendationsPage';
import { useAuth } from '../../context/AuthContext';
import { analyticsService } from '../../services/analyticsService';
import jobService from '../../services/jobService';
import recommendationService from '../../services/recommendationService';

vi.mock('../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

describe('HR role pages', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuth.mockReturnValue({
      user: { id: 30, email: 'hr@taskmatch.com', role: 'HR' },
      isAuthenticated: true,
      loading: false,
    });
  });

  describe('HRDashboard', () => {
    it('renders analytics metrics, quick actions, and retries on failure', async () => {
      const user = userEvent.setup();
      vi.spyOn(analyticsService, 'getJobAnalytics')
        .mockRejectedValueOnce({ data: { error: 'Analytics endpoint error' } })
        .mockResolvedValueOnce({ openJobs: 6, totalJobs: 12 });
      vi.spyOn(analyticsService, 'getApplicationAnalytics')
        .mockRejectedValueOnce(new Error('Fail'))
        .mockResolvedValueOnce({
          totalApplications: 40,
          appliedCount: 10,
          underReviewCount: 5,
          acceptedCount: 4,
          shortlistedCount: 8,
        });
      vi.spyOn(analyticsService, 'getWorkforceAnalytics')
        .mockRejectedValueOnce(new Error('Fail'))
        .mockResolvedValueOnce({ totalEmployees: 22, totalCandidates: 18 });

      render(
        <MemoryRouter>
          <HRDashboard />
        </MemoryRouter>
      );

      expect(await screen.findByRole('alert')).toHaveTextContent('Analytics endpoint error');

      await user.click(screen.getByRole('button', { name: 'Try Again' }));
      expect(await screen.findByText('12 total requisitions')).toBeInTheDocument();
      expect(screen.getByText('15')).toBeInTheDocument();
      expect(screen.getByText('8 shortlisted candidates')).toBeInTheDocument();
      expect(screen.getByRole('link', { name: '+ Create Job' })).toHaveAttribute('href', '/jobs/new');
    });
  });

  describe('JobsPage as HR', () => {
    it('renders Create Job action, filters jobs, and resets empty filtered results', async () => {
      const user = userEvent.setup();
      const filterSpy = vi
        .spyOn(jobService, 'filterJobs')
        .mockResolvedValueOnce([
          {
            id: 5,
            title: 'Cloud Architect',
            status: 'OPEN',
            employmentType: 'FULL_TIME',
            location: 'Pune',
            description: 'Design scalable cloud architectures.',
            createdAt: '2026-10-05T10:00:00Z',
          },
        ])
        .mockResolvedValueOnce([])
        .mockResolvedValueOnce([
          {
            id: 5,
            title: 'Cloud Architect',
            status: 'OPEN',
            employmentType: 'FULL_TIME',
            location: 'Pune',
            description: 'Design scalable cloud architectures.',
            createdAt: '2026-10-05T10:00:00Z',
          },
        ]);

      render(
        <MemoryRouter>
          <JobsPage />
        </MemoryRouter>
      );

      expect(screen.getByRole('link', { name: '+ Create Job' })).toHaveAttribute('href', '/jobs/new');
      expect(await screen.findByText('Cloud Architect')).toBeInTheDocument();

      await user.selectOptions(screen.getByLabelText('Status:'), 'CLOSED');
      await waitFor(() => expect(filterSpy).toHaveBeenCalledWith('CLOSED', 'ALL'));

      expect(
        await screen.findByRole('heading', { name: 'No jobs match your filter' })
      ).toBeInTheDocument();

      await user.click(screen.getByRole('button', { name: 'Reset Filter Settings' }));
      await waitFor(() => expect(filterSpy).toHaveBeenLastCalledWith('ALL', 'ALL'));
      expect(await screen.findByText('Cloud Architect')).toBeInTheDocument();
    });
  });

  describe('JobDetailsPage as HR', () => {
    it('loads job details with candidate recommendations and toggles job close lifecycle', async () => {
      const user = userEvent.setup();
      vi.spyOn(window, 'confirm').mockReturnValue(true);

      vi.spyOn(jobService, 'getJobById').mockResolvedValue({
        id: 12,
        title: 'Data Platform Engineer',
        status: 'OPEN',
        employmentType: 'FULL_TIME',
        location: 'Hyderabad',
        description: 'Build reliable data pipelines in Java and Spark.',
        createdAt: '2026-10-01T00:00:00Z',
      });
      const closeSpy = vi.spyOn(jobService, 'closeJob').mockResolvedValue({
        id: 12,
        title: 'Data Platform Engineer',
        status: 'CLOSED',
        employmentType: 'FULL_TIME',
        location: 'Hyderabad',
        description: 'Build reliable data pipelines in Java and Spark.',
        createdAt: '2026-10-01T00:00:00Z',
      });
      vi.spyOn(recommendationService, 'getCandidateRecommendations').mockResolvedValue({
        totalEvaluated: 1,
        items: [
          {
            subjectId: 401,
            subjectName: 'Kiran Patel',
            rank: 1,
            score: 91,
            explanation: 'Strong Java and Spark experience.',
          },
        ],
      });

      render(
        <MemoryRouter initialEntries={['/jobs/12']}>
          <Routes>
            <Route path="/jobs/:jobId" element={<JobDetailsPage />} />
          </Routes>
        </MemoryRouter>
      );

      expect(await screen.findByText('Data Platform Engineer')).toBeInTheDocument();
      expect(screen.getByText('Kiran Patel')).toBeInTheDocument();

      await user.click(screen.getByRole('button', { name: /close/i }));
      await waitFor(() => expect(closeSpy).toHaveBeenCalledWith(12));
      expect(await screen.findByText('Job status updated to CLOSED.')).toBeInTheDocument();
    });
  });

  describe('RecommendationsPage as HR', () => {
    it('renders HR-specific tabs and runs standard candidate recommendations for selected job', async () => {
      const user = userEvent.setup();
      vi.spyOn(jobService, 'getAllJobs').mockResolvedValue([
        { id: 8, title: 'QA Automation Lead', status: 'OPEN' },
      ]);
      const recSpy = vi
        .spyOn(recommendationService, 'getCandidateRecommendations')
        .mockResolvedValue({
          strategyName: 'SKILL_EXPERIENCE_WEIGHTED',
          totalEvaluated: 3,
          items: [
            {
              subjectId: 202,
              subjectName: 'Meera Nair',
              rank: 1,
              score: 88,
              explanation: 'Matches Playwright and Java proficiency.',
            },
          ],
        });

      render(
        <MemoryRouter initialEntries={['/recommendations']}>
          <RecommendationsPage />
        </MemoryRouter>
      );

      expect(screen.getByRole('button', { name: /candidate match/i })).toBeInTheDocument();
      expect(screen.getByRole('button', { name: /ai strategy readiness/i })).toBeInTheDocument();
      expect(screen.queryByRole('button', { name: /task staffing/i })).not.toBeInTheDocument();

      const jobOption = await screen.findByRole('option', { name: /#8 — QA Automation Lead/ });
      const jobSelect = jobOption.closest('select');
      await user.selectOptions(jobSelect, '8');

      await user.click(screen.getByRole('button', { name: 'Generate Recommendations' }));

      await waitFor(() =>
        expect(recSpy).toHaveBeenCalledWith('8', { limit: 5, minExperience: undefined })
      );
      expect(await screen.findByText('Meera Nair')).toBeInTheDocument();
    });
  });
});
