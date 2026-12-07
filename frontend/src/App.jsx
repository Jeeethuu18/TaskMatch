import React from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import ProtectedRoute from './components/ProtectedRoute';
import RoleRoute from './components/RoleRoute';
import PublicLayout from './layouts/PublicLayout';
import AppLayout from './layouts/AppLayout';
import HomePage from './pages/HomePage';
import LoginPage from './pages/LoginPage';
import RegisterPage from './pages/RegisterPage';
import CandidatePage from './pages/CandidatePage';
import EmployeePage from './pages/EmployeePage';
import HrPage from './pages/HrPage';
import ManagerPage from './pages/ManagerPage';
import AdminPage from './pages/AdminPage';
import AdminUsersPage from './pages/admin/AdminUsersPage';
import NotAuthorizedPage from './pages/NotAuthorizedPage';
import ProfilePage from './pages/profile/ProfilePage';
import JobsPage from './pages/jobs/JobsPage';
import JobDetailsPage from './pages/jobs/JobDetailsPage';
import CreateJobPage from './pages/jobs/CreateJobPage';
import EditJobPage from './pages/jobs/EditJobPage';
import RecommendedJobsPage from './pages/candidate/RecommendedJobsPage';
import MyApplicationsPage from './pages/applications/MyApplicationsPage';
import ProjectsPage from './pages/projects/ProjectsPage';
import ProjectDetailsPage from './pages/projects/ProjectDetailsPage';
import CreateProjectPage from './pages/projects/CreateProjectPage';
import EditProjectPage from './pages/projects/EditProjectPage';
import TeamFormationPage from './pages/manager/TeamFormationPage';
import TasksPage from './pages/tasks/TasksPage';
import MyTasksPage from './pages/tasks/MyTasksPage';
import TaskDetailsPage from './pages/tasks/TaskDetailsPage';
import CreateTaskPage from './pages/tasks/CreateTaskPage';
import EditTaskPage from './pages/tasks/EditTaskPage';
import RecommendationsPage from './pages/recommendations/RecommendationsPage';
import AnalyticsPage from './pages/analytics/AnalyticsPage';
import NotificationsPage from './pages/notifications/NotificationsPage';
import { ROLES } from './utils/roles';

/**
 * TaskMatch Frontend Root Application Component
 * Coordinates routing, layout wrappers, authentication, and role authorization.
 */
export default function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          {/* Public Routes */}
          <Route path="/" element={<PublicLayout />}>
            <Route index element={<HomePage />} />
            <Route path="login" element={<LoginPage />} />
            <Route path="register" element={<RegisterPage />} />
          </Route>

          {/* Authenticated Workspace Routes */}
          <Route element={<ProtectedRoute />}>
            <Route element={<AppLayout />}>
              {/* Unauthorized Page (403 Forbidden) */}
              <Route path="unauthorized" element={<NotAuthorizedPage />} />

              {/* Role-Restricted Placeholder Dashboards */}
              <Route
                path="candidate"
                element={
                  <RoleRoute allowedRoles={[ROLES.CANDIDATE]}>
                    <CandidatePage />
                  </RoleRoute>
                }
              />
              <Route
                path="employee"
                element={
                  <RoleRoute allowedRoles={[ROLES.EMPLOYEE]}>
                    <EmployeePage />
                  </RoleRoute>
                }
              />
              <Route
                path="hr"
                element={
                  <RoleRoute allowedRoles={[ROLES.HR]}>
                    <HrPage />
                  </RoleRoute>
                }
              />
              <Route
                path="manager"
                element={
                  <RoleRoute allowedRoles={[ROLES.MANAGER]}>
                    <ManagerPage />
                  </RoleRoute>
                }
              />
              <Route
                path="admin"
                element={
                  <RoleRoute allowedRoles={[ROLES.ADMIN]}>
                    <AdminPage />
                  </RoleRoute>
                }
              />
              <Route
                path="admin/users"
                element={
                  <RoleRoute allowedRoles={[ROLES.ADMIN]}>
                    <AdminUsersPage />
                  </RoleRoute>
                }
              />

              {/* Profile Management Route (All Roles: CANDIDATE, EMPLOYEE, HR, MANAGER, ADMIN) */}
              <Route
                path="profile"
                element={
                  <RoleRoute allowedRoles={[ROLES.CANDIDATE, ROLES.EMPLOYEE, ROLES.HR, ROLES.MANAGER, ROLES.ADMIN]}>
                    <ProfilePage />
                  </RoleRoute>
                }
              />

              {/* Job Management Routes (Stage 11.5) */}
              <Route path="jobs" element={<JobsPage />} />
              <Route
                path="jobs/new"
                element={
                  <RoleRoute allowedRoles={[ROLES.HR, ROLES.ADMIN]}>
                    <CreateJobPage />
                  </RoleRoute>
                }
              />
              <Route
                path="jobs/recommended"
                element={
                  <RoleRoute allowedRoles={[ROLES.CANDIDATE]}>
                    <RecommendedJobsPage />
                  </RoleRoute>
                }
              />
              <Route path="jobs/:jobId" element={<JobDetailsPage />} />
              <Route
                path="jobs/:jobId/edit"
                element={
                  <RoleRoute allowedRoles={[ROLES.HR, ROLES.ADMIN]}>
                    <EditJobPage />
                  </RoleRoute>
                }
              />

              {/* Candidate Application Management Route (Stage 11.5) */}
              <Route
                path="applications"
                element={
                  <RoleRoute allowedRoles={[ROLES.CANDIDATE]}>
                    <MyApplicationsPage />
                  </RoleRoute>
                }
              />

              {/* Project Management Routes (Stage 11.6) */}
              <Route
                path="projects"
                element={
                  <RoleRoute allowedRoles={[ROLES.EMPLOYEE, ROLES.MANAGER, ROLES.ADMIN]}>
                    <ProjectsPage />
                  </RoleRoute>
                }
              />
              <Route
                path="projects/new"
                element={
                  <RoleRoute allowedRoles={[ROLES.MANAGER, ROLES.ADMIN]}>
                    <CreateProjectPage />
                  </RoleRoute>
                }
              />
              <Route
                path="projects/:projectId"
                element={
                  <RoleRoute allowedRoles={[ROLES.EMPLOYEE, ROLES.MANAGER, ROLES.ADMIN]}>
                    <ProjectDetailsPage />
                  </RoleRoute>
                }
              />
              <Route
                path="projects/:projectId/edit"
                element={
                  <RoleRoute allowedRoles={[ROLES.MANAGER, ROLES.ADMIN]}>
                    <EditProjectPage />
                  </RoleRoute>
                }
              />
              <Route
                path="projects/:projectId/tasks/new"
                element={
                  <RoleRoute allowedRoles={[ROLES.MANAGER, ROLES.ADMIN]}>
                    <CreateTaskPage />
                  </RoleRoute>
                }
              />

              {/* Project Team Formation Route (Stage 12.6B) */}
              <Route
                path="team-formation"
                element={
                  <RoleRoute allowedRoles={[ROLES.MANAGER, ROLES.ADMIN]}>
                    <TeamFormationPage />
                  </RoleRoute>
                }
              />

              {/* Task Management Routes (Stage 11.6) */}
              <Route
                path="tasks"
                element={
                  <RoleRoute allowedRoles={[ROLES.MANAGER, ROLES.ADMIN]}>
                    <TasksPage />
                  </RoleRoute>
                }
              />
              <Route
                path="tasks/my"
                element={
                  <RoleRoute allowedRoles={[ROLES.EMPLOYEE]}>
                    <MyTasksPage />
                  </RoleRoute>
                }
              />
              <Route
                path="tasks/:taskId"
                element={
                  <RoleRoute allowedRoles={[ROLES.EMPLOYEE, ROLES.MANAGER, ROLES.ADMIN]}>
                    <TaskDetailsPage />
                  </RoleRoute>
                }
              />
              <Route
                path="tasks/:taskId/edit"
                element={
                  <RoleRoute allowedRoles={[ROLES.MANAGER, ROLES.ADMIN]}>
                    <EditTaskPage />
                  </RoleRoute>
                }
              />

              {/* Recommendations & Workforce Intelligence Route (Stage 11.7) */}
              <Route
                path="recommendations"
                element={
                  <RoleRoute allowedRoles={[ROLES.HR, ROLES.MANAGER, ROLES.ADMIN]}>
                    <RecommendationsPage />
                  </RoleRoute>
                }
              />

              {/* Workforce & Operational Analytics Route (Stage 11.8) */}
              <Route
                path="analytics"
                element={
                  <RoleRoute allowedRoles={[ROLES.HR, ROLES.MANAGER, ROLES.ADMIN]}>
                    <AnalyticsPage />
                  </RoleRoute>
                }
              />

              {/* Notifications Center Route (Stage 11.8 - All Authenticated Roles) */}
              <Route path="notifications" element={<NotificationsPage />} />
            </Route>
          </Route>

          {/* Catch-all redirect */}
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  );
}
