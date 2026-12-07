import React from 'react';
import { describe, it, expect, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { AuthProvider, useAuth } from '../../context/AuthContext';
import { setToken, clearToken } from '../api';
import profileService from '../profileService';
import recommendationService from '../recommendationService';
import applicationService from '../applicationService';
import taskService from '../taskService';
import projectService from '../projectService';
import jobService from '../jobService';
import { analyticsService } from '../analyticsService';
import teamFormationService from '../teamFormationService';
import workforceIntelligenceService from '../workforceIntelligenceService';
import adminUserService from '../adminUserService';
import { mswServer, API_ORIGIN, installMswLifecycle } from '../../test/mswServer';

installMswLifecycle();

describe('Frontend service modules HTTP integration (all five roles)', () => {
  beforeEach(() => {
    clearToken();
    setToken('integration-jwt-token');
  });

  it('AuthProvider initializes current user from GET /api/auth/me and executes login/register', async () => {
    let loginAuthHeader = 'uncalled';
    let registerBody = null;

    mswServer.use(
      http.get(`${API_ORIGIN}/api/auth/me`, ({ request }) => {
        expect(request.headers.get('authorization')).toBe('Bearer integration-jwt-token');
        return HttpResponse.json({ email: 'cand@example.test', role: 'CANDIDATE' });
      }),
      http.post(`${API_ORIGIN}/api/auth/login`, async ({ request }) => {
        loginAuthHeader = request.headers.get('authorization');
        return HttpResponse.json({
          token: 'fresh-jwt-token',
          email: 'hr@example.test',
          role: 'HR',
          id: 30,
        });
      }),
      http.post(`${API_ORIGIN}/api/auth/register`, async ({ request }) => {
        registerBody = await request.json();
        return HttpResponse.json({ email: registerBody.email, role: registerBody.role }, { status: 201 });
      })
    );

    let authApiRef = null;
    function AuthProbe() {
      authApiRef = useAuth();
      return (
        <div>
          <span data-testid="auth-state">{authApiRef.loading ? 'loading' : authApiRef.user?.email || 'anon'}</span>
        </div>
      );
    }

    render(
      <AuthProvider>
        <AuthProbe />
      </AuthProvider>
    );

    expect(await screen.findByText('cand@example.test')).toBeInTheDocument();

    await authApiRef.register('newemp@example.test', 'TestPass123!', 'EMPLOYEE');
    expect(registerBody).toEqual({
      email: 'newemp@example.test',
      password: 'TestPass123!',
      role: 'EMPLOYEE',
    });

    await authApiRef.login('hr@example.test', 'TestPass123!');
    expect(loginAuthHeader).toBeNull();
    await waitFor(() => expect(screen.getByText('hr@example.test')).toBeInTheDocument());
  });

  it('Candidate services verify profile 404 fallback, basic info PUT, skill POST coercion, recommended jobs query, and applications', async () => {
    let capturedAddSkillBody = null;
    let capturedRecommendedUrl = null;
    let capturedApplyBody = null;

    mswServer.use(
      http.get(`${API_ORIGIN}/api/profile`, () => {
        return HttpResponse.json({ message: 'Profile missing' }, { status: 404 });
      }),
      http.put(`${API_ORIGIN}/api/profile/basic`, async ({ request }) => {
        const body = await request.json();
        return HttpResponse.json({ ...body, id: 1 });
      }),
      http.post(`${API_ORIGIN}/api/profile/skills`, async ({ request }) => {
        capturedAddSkillBody = await request.json();
        return HttpResponse.json({ id: 9, ...capturedAddSkillBody }, { status: 201 });
      }),
      http.get(`${API_ORIGIN}/api/recommendations/jobs/my`, ({ request }) => {
        capturedRecommendedUrl = new URL(request.url);
        return HttpResponse.json({ totalEvaluated: 3, returnedCount: 1, recommendations: [{ jobId: 11 }] });
      }),
      http.post(`${API_ORIGIN}/api/applications`, async ({ request }) => {
        capturedApplyBody = await request.json();
        return HttpResponse.json({ id: 55, jobId: capturedApplyBody.jobId, status: 'APPLIED' }, { status: 201 });
      }),
      http.put(`${API_ORIGIN}/api/applications/55/withdraw`, () => {
        return HttpResponse.json({ id: 55, status: 'WITHDRAWN' });
      })
    );

    const profile = await profileService.getMyProfile();
    expect(profile).toBeNull();

    const updatedProfile = await profileService.updateBasicInfo({ firstName: 'Riya', location: 'Pune' });
    expect(updatedProfile).toEqual({ id: 1, firstName: 'Riya', location: 'Pune' });

    await profileService.addSkill('7', '4');
    expect(capturedAddSkillBody).toEqual({ skillId: 7, proficiency: 4 });

    const recs = await recommendationService.getMyRecommendedJobs({ limit: 15 });
    expect(capturedRecommendedUrl.pathname).toBe('/api/recommendations/jobs/my');
    expect(capturedRecommendedUrl.searchParams.get('limit')).toBe('15');
    expect(capturedRecommendedUrl.searchParams.has('candidateId')).toBe(false);
    expect(recs.returnedCount).toBe(1);

    const app = await applicationService.applyToJob('11');
    expect(capturedApplyBody).toEqual({ jobId: 11 });
    expect(app.status).toBe('APPLIED');

    const withdrawn = await applicationService.withdrawApplication(55);
    expect(withdrawn.status).toBe('WITHDRAWN');
  });

  it('Employee services verify my tasks filter, workload query, task execution PUT, and my projects array normalization', async () => {
    let tasksUrl = null;
    let workloadUrl = null;
    let executionBody = null;

    mswServer.use(
      http.get(`${API_ORIGIN}/api/tasks/my`, ({ request }) => {
        tasksUrl = new URL(request.url);
        return HttpResponse.json([{ id: 71, status: 'IN_PROGRESS' }]);
      }),
      http.get(`${API_ORIGIN}/api/tasks/my/workload`, ({ request }) => {
        workloadUrl = new URL(request.url);
        return HttpResponse.json({ activeEstimatedHours: 32, capacityThreshold: 35, overloaded: false });
      }),
      http.put(`${API_ORIGIN}/api/tasks/71/execution`, async ({ request }) => {
        executionBody = await request.json();
        return HttpResponse.json({ id: 71, ...executionBody });
      }),
      http.get(`${API_ORIGIN}/api/projects/my`, () => {
        return HttpResponse.json([{ id: 14, name: 'Core Platform' }]);
      })
    );

    const tasks = await taskService.getMyTasks('IN_PROGRESS');
    expect(tasksUrl.searchParams.get('status')).toBe('IN_PROGRESS');
    expect(tasks).toHaveLength(1);

    const workload = await taskService.getMyWorkload(35);
    expect(workloadUrl.searchParams.get('capacityThreshold')).toBe('35');
    expect(workload.overloaded).toBe(false);

    const updatedTask = await taskService.updateTaskExecution(71, {
      status: 'COMPLETED',
      progressPercentage: 100,
    });
    expect(executionBody).toEqual({ status: 'COMPLETED', progressPercentage: 100 });
    expect(updatedTask.status).toBe('COMPLETED');

    const projects = await projectService.getMyProjects();
    expect(projects[0].name).toBe('Core Platform');
  });

  it('HR and Manager services verify job filters/lifecycle, recommendations, analytics, delivery risk, assignments, and team formation', async () => {
    let jobFilterUrl = null;
    let candidateRecUrl = null;
    let appAnalyticsUrl = null;
    let evalBody = null;
    let selectBody = null;

    mswServer.use(
      http.get(`${API_ORIGIN}/api/jobs`, () => HttpResponse.json([{ id: 1 }])),
      http.get(`${API_ORIGIN}/api/jobs/filter`, ({ request }) => {
        jobFilterUrl = new URL(request.url);
        return HttpResponse.json([{ id: 2, status: 'OPEN', employmentType: 'CONTRACT' }]);
      }),
      http.put(`${API_ORIGIN}/api/jobs/2/open`, () => HttpResponse.json({ id: 2, status: 'OPEN' })),
      http.get(`${API_ORIGIN}/api/recommendations/jobs/8/candidates`, ({ request }) => {
        candidateRecUrl = new URL(request.url);
        return HttpResponse.json({ items: [{ subjectId: 99, score: 92 }] });
      }),
      http.get(`${API_ORIGIN}/api/analytics/applications`, ({ request }) => {
        appAnalyticsUrl = new URL(request.url);
        return HttpResponse.json({ totalApplications: 12 });
      }),
      http.get(`${API_ORIGIN}/api/projects/managed/summary`, () => {
        return HttpResponse.json({ totalProjects: 3, activeProjects: 2 });
      }),
      http.get(`${API_ORIGIN}/api/tasks/delivery-risk/summary`, ({ request }) => {
        const u = new URL(request.url);
        expect(u.searchParams.get('capacityThreshold')).toBe('40');
        expect(u.searchParams.get('imminentDueDays')).toBe('3');
        return HttpResponse.json({ criticalRiskTasksCount: 1 });
      }),
      http.post(`${API_ORIGIN}/api/task-assignments`, async ({ request }) => {
        const body = await request.json();
        expect(body).toEqual({ taskId: 71, employeeId: 101 });
        return HttpResponse.json({ id: 300, ...body }, { status: 201 });
      }),
      http.post(`${API_ORIGIN}/api/projects/10/team-formation/evaluate`, async ({ request }) => {
        evalBody = await request.json();
        return HttpResponse.json({ eligibleCandidateCount: 4 });
      }),
      http.post(`${API_ORIGIN}/api/projects/10/team-formation/select`, async ({ request }) => {
        selectBody = await request.json();
        return HttpResponse.json({ selectionStatus: 'SELECTED', optimizationScore: 95 });
      })
    );

    expect(await jobService.filterJobs('ALL', 'ALL')).toEqual([{ id: 1 }]);
    const filteredJobs = await jobService.filterJobs('OPEN', 'CONTRACT');
    expect(jobFilterUrl.searchParams.get('status')).toBe('OPEN');
    expect(jobFilterUrl.searchParams.get('employmentType')).toBe('CONTRACT');
    expect(filteredJobs[0].status).toBe('OPEN');

    expect((await jobService.openJob(2)).status).toBe('OPEN');

    const recs = await recommendationService.getCandidateRecommendations(8, {
      limit: 5,
      minExperience: 3,
    });
    expect(candidateRecUrl.searchParams.get('limit')).toBe('5');
    expect(candidateRecUrl.searchParams.get('minExperience')).toBe('3');
    expect(recs.items[0].subjectId).toBe(99);

    const appAnalytics = await analyticsService.getApplicationAnalytics(8);
    expect(appAnalyticsUrl.searchParams.get('jobId')).toBe('8');
    expect(appAnalytics.totalApplications).toBe(12);

    expect((await projectService.getManagedSummary()).totalProjects).toBe(3);
    expect((await workforceIntelligenceService.getDeliveryRiskSummary(40, 3)).criticalRiskTasksCount).toBe(1);
    expect((await taskService.assignEmployeeToTask('71', '101')).id).toBe(300);

    const evalRes = await teamFormationService.evaluateTeamFormation('10', {
      requestedTeamSize: '3',
      minimumExperienceYears: '2',
      requiredSkillIds: [5],
      requiredSkillProficiencies: { 5: 4 },
    });
    expect(evalBody).toEqual({
      projectId: 10,
      requestedTeamSize: 3,
      requiredSkillIds: [5],
      requiredSkillProficiencies: { 5: 4 },
      minimumExperienceYears: 2,
    });
    expect(evalRes.eligibleCandidateCount).toBe(4);

    const selectRes = await teamFormationService.selectTeam(10, {
      requestedTeamSize: 2,
      requiredSkillIds: [5],
      requiredSkillProficiencies: { 5: 4 },
    });
    expect(selectBody).toEqual({
      projectId: 10,
      requestedTeamSize: 2,
      requiredSkillIds: [5],
      requiredSkillProficiencies: { 5: 4 },
      maximumCandidatesToEvaluate: 100,
    });
    expect(selectRes.selectionStatus).toBe('SELECTED');
  });

  it('Admin services verify directory pagination/query filtering, role/status updates, and 409 error propagation', async () => {
    let usersUrl = null;
    let roleBody = null;
    let statusBody = null;

    mswServer.use(
      http.get(`${API_ORIGIN}/api/analytics/overview`, () => {
        return HttpResponse.json({ workforce: { totalUsers: 45 } });
      }),
      http.get(`${API_ORIGIN}/api/admin/users`, ({ request }) => {
        usersUrl = new URL(request.url);
        return HttpResponse.json({ content: [{ id: 2, email: 'hr@example.test' }], totalElements: 1 });
      }),
      http.put(`${API_ORIGIN}/api/admin/users/2/role`, async ({ request }) => {
        roleBody = await request.json();
        return HttpResponse.json({ id: 2, role: roleBody.role });
      }),
      http.put(`${API_ORIGIN}/api/admin/users/1/role`, () => {
        return HttpResponse.json(
          { status: 409, message: 'Cannot demote the last active administrator.' },
          { status: 409 }
        );
      }),
      http.put(`${API_ORIGIN}/api/admin/users/2/status`, async ({ request }) => {
        statusBody = await request.json();
        return HttpResponse.json({ id: 2, enabled: statusBody.enabled });
      })
    );

    const overview = await analyticsService.getOverviewAnalytics();
    expect(overview.workforce.totalUsers).toBe(45);

    const page = await adminUserService.getUsers({
      page: 1,
      size: 25,
      sort: 'id,asc',
      search: '  hr  ',
      role: 'HR',
      status: 'ALL',
    });
    expect(usersUrl.searchParams.get('page')).toBe('1');
    expect(usersUrl.searchParams.get('size')).toBe('25');
    expect(usersUrl.searchParams.get('search')).toBe('hr');
    expect(usersUrl.searchParams.get('role')).toBe('HR');
    expect(usersUrl.searchParams.has('status')).toBe(false);
    expect(page.content[0].id).toBe(2);

    await adminUserService.updateUserRole(2, 'MANAGER');
    expect(roleBody).toEqual({ role: 'MANAGER' });

    await expect(adminUserService.updateUserRole(1, 'EMPLOYEE')).rejects.toMatchObject({
      status: 409,
      message: 'Cannot demote the last active administrator.',
    });

    await adminUserService.updateUserStatus(2, false);
    expect(statusBody).toEqual({ enabled: false });
  });
});
