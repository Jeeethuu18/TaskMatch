import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import CandidateDashboard from '../candidate/CandidateDashboard';
import RecommendedJobsPage from '../candidate/RecommendedJobsPage';
import MyApplicationsPage from '../applications/MyApplicationsPage';
import ProfilePage from '../profile/ProfilePage';
import { useAuth } from '../../context/AuthContext';
import applicationService from '../../services/applicationService';
import profileService from '../../services/profileService';
import recommendationService from '../../services/recommendationService';

vi.mock('../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

describe('Candidate role pages', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuth.mockReturnValue({
      user: { id: 10, email: 'candidate@taskmatch.com', role: 'CANDIDATE' },
      isAuthenticated: true,
      loading: false,
    });
  });

  describe('CandidateDashboard', () => {
    it('renders loading indicator, then live application and completeness metrics', async () => {
      vi.spyOn(applicationService, 'getMyApplications').mockResolvedValue([
        { id: 1, status: 'APPLIED' },
        { id: 2, status: 'SHORTLISTED' },
        { id: 3, status: 'ACCEPTED' },
      ]);
      vi.spyOn(profileService, 'getMyProfile').mockResolvedValue({
        phone: '9876543210',
        location: 'Bengaluru',
        bio: 'Java developer',
        yearsOfExperience: 4,
        githubUrl: 'https://github.com/candidate',
      });
      vi.spyOn(profileService, 'getMySkills').mockResolvedValue([
        { id: 1, skillName: 'Java', proficiency: 4 },
        { id: 2, skillName: 'Spring Boot', proficiency: 4 },
        { id: 3, skillName: 'React', proficiency: 3 },
      ]);

      render(
        <MemoryRouter>
          <CandidateDashboard />
        </MemoryRouter>
      );

      expect(screen.getByRole('status')).toHaveTextContent('Fetching candidate metrics...');

      expect(await screen.findByText('100%')).toBeInTheDocument();
      expect(screen.getByText('3 verified skills configured')).toBeInTheDocument();
      expect(screen.getByText('candidate@taskmatch.com')).toBeInTheDocument();
      expect(screen.getAllByRole('link', { name: /recommended jobs/i })[0]).toHaveAttribute(
        'href',
        '/jobs/recommended'
      );
    });

    it('renders ErrorState when all metric calls fail and retries on Try Again', async () => {
      const user = userEvent.setup();
      const appsSpy = vi
        .spyOn(applicationService, 'getMyApplications')
        .mockRejectedValueOnce({ data: { error: 'Metrics service offline' } })
        .mockResolvedValueOnce([]);
      vi.spyOn(profileService, 'getMyProfile')
        .mockRejectedValueOnce(new Error('Network fail'))
        .mockResolvedValueOnce(null);
      vi.spyOn(profileService, 'getMySkills')
        .mockRejectedValueOnce(new Error('Network fail'))
        .mockResolvedValueOnce([]);

      render(
        <MemoryRouter>
          <CandidateDashboard />
        </MemoryRouter>
      );

      const alert = await screen.findByRole('alert');
      expect(alert).toHaveTextContent('Metrics service offline');

      await user.click(screen.getByRole('button', { name: 'Try Again' }));
      await waitFor(() => expect(appsSpy).toHaveBeenCalledTimes(2));
      expect(await screen.findByText('0%')).toBeInTheDocument();
    });
  });

  describe('RecommendedJobsPage', () => {
    it('renders ranked assessed and unassessed jobs, skill breakdown, onboarding banner, and limit change', async () => {
      const user = userEvent.setup();
      const recSpy = vi
        .spyOn(recommendationService, 'getMyRecommendedJobs')
        .mockResolvedValueOnce({
          totalEvaluated: 2,
          returnedCount: 2,
          recommendations: [
            {
              jobId: 101,
              rank: 1,
              title: 'Senior Java Engineer',
              employmentType: 'FULL_TIME',
              location: 'Bengaluru',
              score: 86.5,
              assessmentStatus: 'ASSESSED',
              skillCoverage: 'COMPLETE',
              matchedSkills: ['Java', 'Spring Boot'],
              deficientSkills: [],
              missingSkills: [],
              candidateExperience: 4,
              requiredExperience: 3,
              explanation: 'Matched Java and Spring Boot requirements.',
            },
            {
              jobId: 102,
              rank: 2,
              title: 'Operations Coordinator',
              employmentType: 'CONTRACT',
              location: 'Remote',
              score: null,
              assessmentStatus: 'INSUFFICIENT_REQUIREMENTS',
              skillCoverage: null,
              matchedSkills: [],
              deficientSkills: [],
              missingSkills: [],
              candidateExperience: 4,
              requiredExperience: 0,
            },
          ],
        })
        .mockResolvedValueOnce({
          totalEvaluated: 2,
          returnedCount: 1,
          recommendations: [
            {
              jobId: 101,
              rank: 1,
              title: 'Senior Java Engineer',
              employmentType: 'FULL_TIME',
              score: 86.5,
              assessmentStatus: 'ASSESSED',
              skillCoverage: 'PARTIAL',
              matchedSkills: ['Java'],
              deficientSkills: ['Docker'],
              missingSkills: ['Kubernetes'],
              candidateExperience: 1,
              requiredExperience: 2,
            },
          ],
        });

      vi.spyOn(profileService, 'getMySkills').mockResolvedValue([]);

      render(
        <MemoryRouter>
          <RecommendedJobsPage />
        </MemoryRouter>
      );

      expect(await screen.findByText('Senior Java Engineer')).toBeInTheDocument();
      expect(screen.getByText('Match: 86.5%')).toBeInTheDocument();
      expect(screen.getByText('Complete skill match')).toBeInTheDocument();
      expect(screen.getByText('Not enough information to calculate a match')).toBeInTheDocument();
      expect(screen.getByText('Unassessed requirements')).toBeInTheDocument();
      expect(screen.getByRole('note')).toHaveTextContent(
        'Add skills to your profile for personalized job matching'
      );

      await user.selectOptions(
        screen.getByLabelText('Maximum number of recommended jobs to show'),
        '20'
      );

      await waitFor(() => expect(recSpy).toHaveBeenLastCalledWith({ limit: 20 }));
      expect(await screen.findByText('Partial skill match')).toBeInTheDocument();
      expect(screen.getByText(/Below req: Docker/)).toBeInTheDocument();
      expect(screen.getByText(/Missing: Kubernetes/)).toBeInTheDocument();
    });

    it('renders empty state and error retry state cleanly', async () => {
      const user = userEvent.setup();
      const recSpy = vi
        .spyOn(recommendationService, 'getMyRecommendedJobs')
        .mockRejectedValueOnce({ message: 'Recommendation engine unavailable' })
        .mockResolvedValueOnce({ totalEvaluated: 0, returnedCount: 0, recommendations: [] });
      vi.spyOn(profileService, 'getMySkills').mockResolvedValue([{ id: 1, skillName: 'Java' }]);

      render(
        <MemoryRouter>
          <RecommendedJobsPage />
        </MemoryRouter>
      );

      expect(await screen.findByRole('alert')).toHaveTextContent('Recommendation engine unavailable');

      await user.click(screen.getByRole('button', { name: 'Try Again' }));
      await waitFor(() => expect(recSpy).toHaveBeenCalledTimes(2));

      expect(
        await screen.findByRole('heading', { name: 'No Open Jobs Available' })
      ).toBeInTheDocument();
    });
  });

  describe('MyApplicationsPage', () => {
    it('renders empty state and withdraws an active application after confirmation', async () => {
      const user = userEvent.setup();
      const confirmSpy = vi.spyOn(window, 'confirm');

      vi.spyOn(applicationService, 'getMyApplications').mockResolvedValueOnce([]);
      const { unmount } = render(
        <MemoryRouter>
          <MyApplicationsPage />
        </MemoryRouter>
      );

      expect(
        await screen.findByRole('heading', { name: 'No applications submitted yet' })
      ).toBeInTheDocument();
      unmount();

      vi.spyOn(applicationService, 'getMyApplications').mockResolvedValueOnce([
        {
          id: 55,
          jobId: 9,
          jobTitle: 'Backend Developer',
          status: 'APPLIED',
          appliedAt: '2026-10-01T10:00:00Z',
          updatedAt: '2026-10-01T10:00:00Z',
        },
      ]);
      const withdrawSpy = vi
        .spyOn(applicationService, 'withdrawApplication')
        .mockResolvedValueOnce({
          id: 55,
          jobId: 9,
          jobTitle: 'Backend Developer',
          status: 'WITHDRAWN',
          appliedAt: '2026-10-01T10:00:00Z',
          updatedAt: '2026-10-02T10:00:00Z',
        });

      render(
        <MemoryRouter>
          <MyApplicationsPage />
        </MemoryRouter>
      );

      expect(await screen.findByText('Backend Developer')).toBeInTheDocument();

      confirmSpy.mockReturnValueOnce(false);
      await user.click(screen.getByRole('button', { name: 'Withdraw Application' }));
      expect(withdrawSpy).not.toHaveBeenCalled();

      confirmSpy.mockReturnValueOnce(true);
      await user.click(screen.getByRole('button', { name: 'Withdraw Application' }));

      await waitFor(() => expect(withdrawSpy).toHaveBeenCalledWith(55));
      expect(await screen.findByRole('status')).toHaveTextContent(
        'Application has been successfully withdrawn.'
      );
      expect(screen.queryByRole('button', { name: 'Withdraw Application' })).not.toBeInTheDocument();
    });
  });

  describe('ProfilePage', () => {
    it('initializes missing profile and toggles personal info editing', async () => {
      const user = userEvent.setup();
      vi.spyOn(profileService, 'getMyProfile').mockResolvedValue(null);
      vi.spyOn(profileService, 'getMySkills').mockResolvedValue([]);
      vi.spyOn(profileService, 'getAvailableSkills').mockResolvedValue([]);
      const createSpy = vi.spyOn(profileService, 'createProfile').mockResolvedValue({
        id: 1,
        email: 'candidate@taskmatch.com',
        role: 'CANDIDATE',
        firstName: null,
        lastName: null,
        phone: null,
        location: null,
      });

      render(
        <MemoryRouter>
          <ProfilePage />
        </MemoryRouter>
      );

      expect(
        await screen.findByRole('heading', { name: 'Workforce Profile Not Initialized' })
      ).toBeInTheDocument();

      await user.click(screen.getByRole('button', { name: 'Initialize Profile Now' }));
      await waitFor(() => expect(createSpy).toHaveBeenCalledTimes(1));

      expect(await screen.findByRole('status')).toHaveTextContent('Profile created successfully!');
      expect(screen.getByRole('heading', { name: 'Personal & Contact Info' })).toBeInTheDocument();

      const editButtons = screen.getAllByRole('button', { name: 'Edit' });
      await user.click(editButtons[0]);
      expect(screen.getByRole('button', { name: 'Save Basic Details' })).toBeInTheDocument();
    });
  });
});
