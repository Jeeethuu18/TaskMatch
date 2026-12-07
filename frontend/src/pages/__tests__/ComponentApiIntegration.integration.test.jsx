import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
import { http, HttpResponse } from 'msw';
import { AuthProvider, useAuth } from '../../context/AuthContext';
import ProtectedRoute from '../../components/ProtectedRoute';
import RoleRoute from '../../components/RoleRoute';
import { setToken, clearToken } from '../../services/api';
import RecommendedJobsPage from '../candidate/RecommendedJobsPage';
import MyTasksPage from '../tasks/MyTasksPage';
import JobsPage from '../jobs/JobsPage';
import JobDetailsPage from '../jobs/JobDetailsPage';
import TeamFormationPage from '../manager/TeamFormationPage';
import AdminUsersPage from '../admin/AdminUsersPage';
import { mswServer, API_ORIGIN, installMswLifecycle } from '../../test/mswServer';

installMswLifecycle();

describe('Component-to-service HTTP integration across all five roles (real services + AuthProvider + MSW)', () => {
  beforeEach(() => {
    clearToken();
    vi.restoreAllMocks();
  });

  function renderWithRealAuth(ui, { route = '/' } = {}) {
    return render(
      <MemoryRouter initialEntries={[route]}>
        <AuthProvider>{ui}</AuthProvider>
      </MemoryRouter>
    );
  }

  it('Candidate workflow: RecommendedJobsPage handles API error retry and renders ranked recommendations', async () => {
    const user = userEvent.setup();
    setToken('cand-test-jwt');

    let attempt = 0;
    mswServer.use(
      http.get(`${API_ORIGIN}/api/auth/me`, ({ request }) => {
        expect(request.headers.get('authorization')).toBe('Bearer cand-test-jwt');
        return HttpResponse.json({ email: 'candidate@example.test', role: 'CANDIDATE' });
      }),
      http.get(`${API_ORIGIN}/api/profile/skills`, () => {
        return HttpResponse.json([{ id: 1, skillName: 'Java', proficiency: 4 }]);
      }),
      http.get(`${API_ORIGIN}/api/recommendations/jobs/my`, ({ request }) => {
        attempt += 1;
        expect(new URL(request.url).searchParams.get('limit')).toBe('10');
        if (attempt === 1) {
          return HttpResponse.json(
            { message: 'Recommendation backend temporarily overloaded' },
            { status: 503 }
          );
        }
        return HttpResponse.json({
          totalEvaluated: 1,
          returnedCount: 1,
          recommendations: [
            {
              jobId: 101,
              rank: 1,
              title: 'Principal Cloud Engineer',
              employmentType: 'FULL_TIME',
              location: 'Bengaluru',
              score: 89.0,
              assessmentStatus: 'ASSESSED',
              skillCoverage: 'COMPLETE',
              matchedSkills: ['Java'],
              deficientSkills: [],
              missingSkills: [],
              candidateExperience: 5,
              requiredExperience: 4,
              explanation: 'Matches Java requirement.',
            },
          ],
        });
      })
    );

    renderWithRealAuth(<RecommendedJobsPage />);

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Recommendation backend temporarily overloaded'
    );

    await user.click(screen.getByRole('button', { name: 'Try Again' }));
    expect(await screen.findByText('Principal Cloud Engineer')).toBeInTheDocument();
    expect(screen.getByText('Match: 89.0%')).toBeInTheDocument();
    expect(attempt).toBe(2);
  });

  it('Employee workflow: MyTasksPage loads tasks and dispatches PUT /api/tasks/:id/execution with progress payload', async () => {
    const user = userEvent.setup();
    setToken('emp-test-jwt');

    let currentProgress = 25;
    let currentStatus = 'IN_PROGRESS';
    let capturedExecutionBody = null;
    let capturedExecutionAuth = null;

    mswServer.use(
      http.get(`${API_ORIGIN}/api/auth/me`, () => {
        return HttpResponse.json({ email: 'emp@example.test', role: 'EMPLOYEE' });
      }),
      http.get(`${API_ORIGIN}/api/tasks/my`, () => {
        return HttpResponse.json([
          {
            id: 71,
            title: 'Implement Search Indexing',
            status: currentStatus,
            priority: 'HIGH',
            progressPercentage: currentProgress,
            estimatedHours: 8,
            projectId: 3,
            projectName: 'Platform Core',
          },
        ]);
      }),
      http.put(`${API_ORIGIN}/api/tasks/71/execution`, async ({ request }) => {
        capturedExecutionAuth = request.headers.get('authorization');
        capturedExecutionBody = await request.json();
        currentStatus = capturedExecutionBody.status;
        currentProgress = capturedExecutionBody.progressPercentage;
        return HttpResponse.json({ id: 71, ...capturedExecutionBody });
      })
    );

    renderWithRealAuth(<MyTasksPage />);

    expect(await screen.findByText('Implement Search Indexing')).toBeInTheDocument();
    expect(screen.getByText('25%')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /update progress/i }));
    await user.click(screen.getByRole('button', { name: '75%' }));
    await user.click(screen.getByRole('button', { name: 'Save Execution Progress' }));

    await waitFor(() => {
      expect(capturedExecutionAuth).toBe('Bearer emp-test-jwt');
      expect(capturedExecutionBody).toEqual({
        status: 'IN_PROGRESS',
        progressPercentage: 75,
      });
    });

    expect(await screen.findByText('75%')).toBeInTheDocument();
  });

  it('HR workflow: navigates from JobsPage to JobDetailsPage and closes vacancy via PUT /api/jobs/:id/close', async () => {
    const user = userEvent.setup();
    setToken('hr-test-jwt');
    vi.spyOn(window, 'confirm').mockReturnValue(true);

    let closeCalled = false;
    mswServer.use(
      http.get(`${API_ORIGIN}/api/auth/me`, () => {
        return HttpResponse.json({ email: 'hr@example.test', role: 'HR' });
      }),
      http.get(`${API_ORIGIN}/api/jobs`, () => {
        return HttpResponse.json([
          {
            id: 12,
            title: 'Staff Security Engineer',
            status: 'OPEN',
            employmentType: 'FULL_TIME',
            location: 'Mumbai',
            description: 'Own application security posture.',
            createdAt: '2026-10-10T00:00:00Z',
          },
        ]);
      }),
      http.get(`${API_ORIGIN}/api/jobs/12`, () => {
        return HttpResponse.json({
          id: 12,
          title: 'Staff Security Engineer',
          status: closeCalled ? 'CLOSED' : 'OPEN',
          employmentType: 'FULL_TIME',
          location: 'Mumbai',
          description: 'Own application security posture.',
          createdAt: '2026-10-10T00:00:00Z',
        });
      }),
      http.get(`${API_ORIGIN}/api/recommendations/jobs/12/candidates`, () => {
        return HttpResponse.json({ totalEvaluated: 0, items: [] });
      }),
      http.put(`${API_ORIGIN}/api/jobs/12/close`, ({ request }) => {
        expect(request.headers.get('authorization')).toBe('Bearer hr-test-jwt');
        closeCalled = true;
        return HttpResponse.json({
          id: 12,
          title: 'Staff Security Engineer',
          status: 'CLOSED',
          employmentType: 'FULL_TIME',
          location: 'Mumbai',
          description: 'Own application security posture.',
          createdAt: '2026-10-10T00:00:00Z',
        });
      })
    );

    renderWithRealAuth(
      <Routes>
        <Route path="/jobs" element={<JobsPage />} />
        <Route path="/jobs/:jobId" element={<JobDetailsPage />} />
      </Routes>,
      { route: '/jobs' }
    );

    expect(await screen.findByText('Staff Security Engineer')).toBeInTheDocument();
    await user.click(screen.getByRole('link', { name: 'View Details →' }));

    const closeBtn = await screen.findByRole('button', { name: /close vacancy/i });
    await user.click(closeBtn);

    await waitFor(() => expect(closeCalled).toBe(true));
    expect(await screen.findByRole('status')).toHaveTextContent('Job status updated to CLOSED.');
  });

  it('Manager workflow: authenticates via real AuthProvider.login and submits TeamFormationPage evaluation payload over HTTP', async () => {
    const user = userEvent.setup();
    let capturedEvalBody = null;

    mswServer.use(
      http.post(`${API_ORIGIN}/api/auth/login`, () => {
        return HttpResponse.json({
          token: 'mgr-test-jwt',
          email: 'manager@example.test',
          role: 'MANAGER',
          id: 40,
        });
      }),
      http.get(`${API_ORIGIN}/api/projects`, () => {
        return HttpResponse.json([
          { id: 10, name: 'AI Core Initiative', status: 'ACTIVE', managerId: 40 },
        ]);
      }),
      http.get(`${API_ORIGIN}/api/skills`, () => {
        return HttpResponse.json([{ id: 5, name: 'Kubernetes' }]);
      }),
      http.get(`${API_ORIGIN}/api/projects/10`, () => {
        return HttpResponse.json({
          id: 10,
          name: 'AI Core Initiative',
          status: 'ACTIVE',
          description: 'Production inference upgrade',
        });
      }),
      http.get(`${API_ORIGIN}/api/projects/10/members`, () => {
        return HttpResponse.json([{ employeeId: 101, fullName: 'Neha Verma' }]);
      }),
      http.get(`${API_ORIGIN}/api/projects/10/tasks`, () => {
        return HttpResponse.json([]);
      }),
      http.post(`${API_ORIGIN}/api/projects/10/team-formation/evaluate`, async ({ request }) => {
        expect(request.headers.get('authorization')).toBe('Bearer mgr-test-jwt');
        capturedEvalBody = await request.json();
        return HttpResponse.json({
          eligibleCandidateCount: 1,
          requestedTeamSize: capturedEvalBody.requestedTeamSize,
          sufficientCandidates: true,
          skillCoveragePercentage: 100,
          coveredSkillCount: 1,
          requiredSkillCount: 1,
          averageCandidateExperience: 6,
          averageCandidateUtilization: 30,
          candidates: [
            {
              employeeId: 101,
              employeeName: 'Neha Verma',
              employeeEmail: 'neha@example.test',
              yearsOfExperience: 6,
              experienceSatisfied: true,
              matchedSkillCount: 1,
              requiredSkillCount: 1,
              skillCount: 3,
              skillCoveragePercentage: 100,
              workloadHours: 12,
              capacityHours: 40,
              utilizationPercentage: 30,
              availabilityStatus: 'AVAILABLE',
            },
          ],
        });
      })
    );

    function ManagerHarness() {
      const { isAuthenticated, login } = useAuth();
      if (!isAuthenticated) {
        return (
          <button type="button" onClick={() => login('manager@example.test', 'TestPass123!')}>
            Sign In Manager
          </button>
        );
      }
      return <TeamFormationPage />;
    }

    renderWithRealAuth(<ManagerHarness />);

    await user.click(screen.getByRole('button', { name: 'Sign In Manager' }));
    expect(await screen.findByText('Production inference upgrade')).toBeInTheDocument();

    await user.type(screen.getByPlaceholderText(/search canonical skills/i), 'Kube');
    await user.click(await screen.findByRole('button', { name: 'Kubernetes' }));

    await user.click(screen.getByRole('button', { name: 'Evaluate Team Readiness' }));

    await waitFor(() => {
      expect(capturedEvalBody).toEqual({
        projectId: 10,
        requestedTeamSize: 3,
        requiredSkillIds: [5],
        requiredSkillProficiencies: { 5: 3 },
        minimumExperienceYears: 0,
      });
    });

    expect(await screen.findByText('neha@example.test')).toBeInTheDocument();
  });

  it('Admin workflow: AdminUsersPage loads directory and executes PUT /api/admin/users/:id/role after confirmation', async () => {
    const user = userEvent.setup();
    setToken('admin-test-jwt');

    let currentRole = 'HR';
    let capturedRolePayload = null;

    mswServer.use(
      http.get(`${API_ORIGIN}/api/auth/me`, () => {
        return HttpResponse.json({ email: 'admin@example.test', role: 'ADMIN' });
      }),
      http.get(`${API_ORIGIN}/api/admin/users`, ({ request }) => {
        expect(request.headers.get('authorization')).toBe('Bearer admin-test-jwt');
        return HttpResponse.json({
          content: [
            {
              id: 2,
              email: 'recruiter@example.test',
              displayName: 'Priya Sharma',
              role: currentRole,
              enabled: true,
              status: 'ACTIVE',
            },
          ],
          totalPages: 1,
          totalElements: 1,
        });
      }),
      http.put(`${API_ORIGIN}/api/admin/users/2/role`, async ({ request }) => {
        expect(request.headers.get('authorization')).toBe('Bearer admin-test-jwt');
        capturedRolePayload = await request.json();
        currentRole = capturedRolePayload.role;
        return HttpResponse.json({ id: 2, role: currentRole });
      })
    );

    renderWithRealAuth(<AdminUsersPage />);

    expect(await screen.findByText('Priya Sharma')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Role' }));
    const selects = screen.getAllByRole('combobox');
    await user.selectOptions(selects[selects.length - 1], 'MANAGER');
    await user.click(screen.getByRole('button', { name: 'Confirm Role Change' }));

    await waitFor(() => {
      expect(capturedRolePayload).toEqual({ role: 'MANAGER' });
    });

    expect(
      await screen.findByText('Successfully updated role for recruiter@example.test to MANAGER.')
    ).toBeInTheDocument();
  });

  it('Manager JWT bootstrap workflow: initializes session via GET /api/auth/me, filters owned projects by managerEmail, excludes other managers, and runs evaluation without calling login()', async () => {
    const user = userEvent.setup();
    window.localStorage.setItem('taskmatch_token', 'mgr-bootstrap-jwt');

    let capturedEvalBody = null;
    let meCalls = 0;

    mswServer.use(
      http.get(`${API_ORIGIN}/api/auth/me`, ({ request }) => {
        meCalls += 1;
        expect(request.headers.get('authorization')).toBe('Bearer mgr-bootstrap-jwt');
        // Actual backend AuthController /api/auth/me contract returns only email & role
        return HttpResponse.json({
          email: 'manager@example.test',
          role: 'MANAGER',
        });
      }),
      http.get(`${API_ORIGIN}/api/projects`, ({ request }) => {
        expect(request.headers.get('authorization')).toBe('Bearer mgr-bootstrap-jwt');
        return HttpResponse.json([
          {
            id: 10,
            name: 'Owned Alpha Initiative',
            status: 'ACTIVE',
            managerId: 40,
            managerEmail: 'manager@example.test',
          },
          {
            id: 11,
            name: 'Owned Beta Upgrade',
            status: 'PLANNING',
            managerId: 40,
            managerEmail: 'Manager@Example.Test',
          },
          {
            id: 99,
            name: 'Unauthorized Other Manager Project',
            status: 'ACTIVE',
            managerId: 888,
            managerEmail: 'other.manager@example.test',
          },
        ]);
      }),
      http.get(`${API_ORIGIN}/api/skills`, () => {
        return HttpResponse.json([{ id: 6, name: 'PostgreSQL' }]);
      }),
      http.get(`${API_ORIGIN}/api/projects/10`, () => {
        return HttpResponse.json({
          id: 10,
          name: 'Owned Alpha Initiative',
          status: 'ACTIVE',
          description: 'Alpha service rollout',
        });
      }),
      http.get(`${API_ORIGIN}/api/projects/11`, () => {
        return HttpResponse.json({
          id: 11,
          name: 'Owned Beta Upgrade',
          status: 'PLANNING',
          description: 'Beta PostgreSQL partitioning upgrade',
        });
      }),
      http.get(`${API_ORIGIN}/api/projects/:projectId/members`, () => {
        return HttpResponse.json([{ employeeId: 201, fullName: 'Rohan Das' }]);
      }),
      http.get(`${API_ORIGIN}/api/projects/:projectId/tasks`, () => {
        return HttpResponse.json([]);
      }),
      http.post(`${API_ORIGIN}/api/projects/11/team-formation/evaluate`, async ({ request }) => {
        expect(request.headers.get('authorization')).toBe('Bearer mgr-bootstrap-jwt');
        capturedEvalBody = await request.json();
        return HttpResponse.json({
          eligibleCandidateCount: 1,
          requestedTeamSize: capturedEvalBody.requestedTeamSize,
          sufficientCandidates: true,
          skillCoveragePercentage: 100,
          coveredSkillCount: 1,
          requiredSkillCount: 1,
          averageCandidateExperience: 5,
          averageCandidateUtilization: 25,
          candidates: [
            {
              employeeId: 201,
              employeeName: 'Rohan Das',
              employeeEmail: 'rohan@example.test',
              yearsOfExperience: 5,
              experienceSatisfied: true,
              matchedSkillCount: 1,
              requiredSkillCount: 1,
              skillCount: 2,
              skillCoveragePercentage: 100,
              workloadHours: 10,
              capacityHours: 40,
              utilizationPercentage: 25,
              availabilityStatus: 'AVAILABLE',
            },
          ],
        });
      })
    );

    function ManagerBootstrapProbe() {
      const { user: authUser, isAuthenticated } = useAuth();
      return (
        <div>
          <div data-testid="bootstrap-identity">
            {isAuthenticated ? `${authUser.email}|${authUser.role}` : 'unauthenticated'}
          </div>
          <TeamFormationPage />
        </div>
      );
    }

    renderWithRealAuth(
      <Routes>
        <Route path="/login" element={<div>Login Redirect</div>} />
        <Route path="/unauthorized" element={<div>Unauthorized</div>} />
        <Route element={<ProtectedRoute />}>
          <Route
            path="/team-formation"
            element={
              <RoleRoute allowedRoles={['MANAGER', 'ADMIN']}>
                <ManagerBootstrapProbe />
              </RoleRoute>
            }
          />
        </Route>
      </Routes>,
      { route: '/team-formation' }
    );

    expect(await screen.findByTestId('bootstrap-identity')).toHaveTextContent(
      'manager@example.test|MANAGER'
    );
    expect(meCalls).toBe(1);

    // Owned projects appear; other manager's project is excluded
    expect(await screen.findByText('Alpha service rollout')).toBeInTheDocument();
    expect(screen.getByRole('option', { name: 'Owned Alpha Initiative (ACTIVE)' })).toBeInTheDocument();
    expect(screen.getByRole('option', { name: 'Owned Beta Upgrade (PLANNING)' })).toBeInTheDocument();
    expect(
      screen.queryByRole('option', { name: /Unauthorized Other Manager Project/ })
    ).not.toBeInTheDocument();

    // Switch project to Owned Beta Upgrade (#11) and run Team Formation evaluation
    await user.selectOptions(screen.getByLabelText('Select Project'), '11');
    expect(await screen.findByText('Beta PostgreSQL partitioning upgrade')).toBeInTheDocument();

    await user.type(screen.getByPlaceholderText(/search canonical skills/i), 'Post');
    await user.click(await screen.findByRole('button', { name: 'PostgreSQL' }));
    await user.click(screen.getByRole('button', { name: 'Evaluate Team Readiness' }));

    await waitFor(() => {
      expect(capturedEvalBody).toEqual({
        projectId: 11,
        requestedTeamSize: 3,
        requiredSkillIds: [6],
        requiredSkillProficiencies: { 6: 3 },
        minimumExperienceYears: 0,
      });
    });

    expect(await screen.findByText('rohan@example.test')).toBeInTheDocument();
  });
});
