import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
import ProtectedRoute from '../ProtectedRoute';
import RoleRoute from '../RoleRoute';
import { useAuth } from '../../context/AuthContext';

vi.mock('../../context/AuthContext', () => ({
  useAuth: vi.fn(),
}));

describe('Route authorization guards', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  describe('ProtectedRoute', () => {
    it('renders loading indicator while authentication is initializing', () => {
      useAuth.mockReturnValue({ isAuthenticated: false, loading: true });

      render(
        <MemoryRouter initialEntries={['/dashboard']}>
          <Routes>
            <Route element={<ProtectedRoute />}>
              <Route path="/dashboard" element={<div>Protected Content</div>} />
            </Route>
          </Routes>
        </MemoryRouter>
      );

      expect(screen.getByRole('status')).toHaveTextContent('Checking authentication...');
      expect(screen.queryByText('Protected Content')).not.toBeInTheDocument();
    });

    it('redirects unauthenticated users to /login', () => {
      useAuth.mockReturnValue({ isAuthenticated: false, loading: false });

      render(
        <MemoryRouter initialEntries={['/dashboard']}>
          <Routes>
            <Route path="/login" element={<div>Login Screen</div>} />
            <Route element={<ProtectedRoute />}>
              <Route path="/dashboard" element={<div>Protected Content</div>} />
            </Route>
          </Routes>
        </MemoryRouter>
      );

      expect(screen.getByText('Login Screen')).toBeInTheDocument();
      expect(screen.queryByText('Protected Content')).not.toBeInTheDocument();
    });

    it('renders child routes when user is authenticated', () => {
      useAuth.mockReturnValue({ isAuthenticated: true, loading: false });

      render(
        <MemoryRouter initialEntries={['/dashboard']}>
          <Routes>
            <Route path="/login" element={<div>Login Screen</div>} />
            <Route element={<ProtectedRoute />}>
              <Route path="/dashboard" element={<div>Protected Content</div>} />
            </Route>
          </Routes>
        </MemoryRouter>
      );

      expect(screen.getByText('Protected Content')).toBeInTheDocument();
    });
  });

  describe('RoleRoute', () => {
    it('renders verifying message when auth state is loading', () => {
      useAuth.mockReturnValue({ user: null, isAuthenticated: false, loading: true });

      render(
        <MemoryRouter initialEntries={['/admin/users']}>
          <Routes>
            <Route
              path="/admin/users"
              element={
                <RoleRoute allowedRoles={['ADMIN']}>
                  <div>Admin Users Screen</div>
                </RoleRoute>
              }
            />
          </Routes>
        </MemoryRouter>
      );

      expect(screen.getByRole('status')).toHaveTextContent('Verifying role permissions...');
      expect(screen.queryByText('Admin Users Screen')).not.toBeInTheDocument();
    });

    it('redirects authenticated users lacking required role to /unauthorized', () => {
      useAuth.mockReturnValue({
        user: { email: 'candidate@taskmatch.com', role: 'CANDIDATE' },
        isAuthenticated: true,
        loading: false,
      });

      render(
        <MemoryRouter initialEntries={['/admin/users']}>
          <Routes>
            <Route path="/unauthorized" element={<div>Access Denied</div>} />
            <Route
              path="/admin/users"
              element={
                <RoleRoute allowedRoles={['ADMIN']}>
                  <div>Admin Users Screen</div>
                </RoleRoute>
              }
            />
          </Routes>
        </MemoryRouter>
      );

      expect(screen.getByText('Access Denied')).toBeInTheDocument();
      expect(screen.queryByText('Admin Users Screen')).not.toBeInTheDocument();
    });

    it('renders protected component when user has an allowed role', () => {
      useAuth.mockReturnValue({
        user: { email: 'admin@taskmatch.com', role: 'ADMIN' },
        isAuthenticated: true,
        loading: false,
      });

      render(
        <MemoryRouter initialEntries={['/admin/users']}>
          <Routes>
            <Route path="/unauthorized" element={<div>Access Denied</div>} />
            <Route
              path="/admin/users"
              element={
                <RoleRoute allowedRoles={['ADMIN']}>
                  <div>Admin Users Screen</div>
                </RoleRoute>
              }
            />
          </Routes>
        </MemoryRouter>
      );

      expect(screen.getByText('Admin Users Screen')).toBeInTheDocument();
    });
  });
});
