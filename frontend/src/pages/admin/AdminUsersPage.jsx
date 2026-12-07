import React, { useState, useEffect, useCallback } from 'react';
import { useAuth } from '../../context/AuthContext';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import EmptyState from '../../components/ui/EmptyState';
import Button from '../../components/Button';
import adminUserService from '../../services/adminUserService';
import { ROLES } from '../../utils/roles';
import { useAccessibleDialog } from '../../hooks/useAccessibleDialog';

const ROLE_OPTIONS = [
  { value: 'ALL', label: 'All Roles' },
  { value: ROLES.CANDIDATE, label: 'Candidate' },
  { value: ROLES.EMPLOYEE, label: 'Employee' },
  { value: ROLES.HR, label: 'HR' },
  { value: ROLES.MANAGER, label: 'Manager' },
  { value: ROLES.ADMIN, label: 'Admin' },
];

const STATUS_OPTIONS = [
  { value: 'ALL', label: 'All Statuses' },
  { value: 'ACTIVE', label: 'Active' },
  { value: 'DEACTIVATED', label: 'Deactivated' },
];

function RoleBadge({ role }) {
  const styles = {
    [ROLES.ADMIN]: 'bg-purple-100 text-purple-800 border-purple-200',
    [ROLES.MANAGER]: 'bg-blue-100 text-blue-800 border-blue-200',
    [ROLES.HR]: 'bg-amber-100 text-amber-800 border-amber-200',
    [ROLES.EMPLOYEE]: 'bg-emerald-100 text-emerald-800 border-emerald-200',
    [ROLES.CANDIDATE]: 'bg-gray-100 text-gray-800 border-gray-200',
  };

  return (
    <span
      className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold border ${
        styles[role] || 'bg-gray-100 text-gray-800 border-gray-200'
      }`}
    >
      {role}
    </span>
  );
}

function StatusBadge({ enabled, status }) {
  const isActive = enabled ?? status === 'ACTIVE';
  return (
    <span
      className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-semibold border ${
        isActive
          ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
          : 'bg-rose-50 text-rose-700 border-rose-200'
      }`}
    >
      <span
        className={`w-1.5 h-1.5 rounded-full ${
          isActive ? 'bg-emerald-500' : 'bg-rose-500'
        }`}
      />
      {isActive ? 'Active' : 'Deactivated'}
    </span>
  );
}

export default function AdminUsersPage() {
  const { user: currentAdmin } = useAuth();

  // Directory State
  const [users, setUsers] = useState([]);
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(10);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);
  const [sort, setSort] = useState('id,asc');
  const [search, setSearch] = useState('');
  const [searchInput, setSearchInput] = useState('');
  const [selectedRole, setSelectedRole] = useState('ALL');
  const [selectedStatus, setSelectedStatus] = useState('ALL');

  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState(null);
  const [successMessage, setSuccessMessage] = useState(null);

  // Modals State
  const [selectedUser, setSelectedUser] = useState(null);
  const [userDetails, setUserDetails] = useState(null);
  const [isLoadingDetails, setIsLoadingDetails] = useState(false);
  const [showDetailsModal, setShowDetailsModal] = useState(false);

  const [showRoleModal, setShowRoleModal] = useState(false);
  const [targetRole, setTargetRole] = useState('');
  const [isUpdatingRole, setIsUpdatingRole] = useState(false);
  const [roleError, setRoleError] = useState(null);

  const [showStatusModal, setShowStatusModal] = useState(false);
  const [targetStatusAction, setTargetStatusAction] = useState(null); // true = activate, false = deactivate
  const [isUpdatingStatus, setIsUpdatingStatus] = useState(false);
  const [statusError, setStatusError] = useState(null);

  const detailsDialogRef = useAccessibleDialog({
    isOpen: Boolean(showDetailsModal && selectedUser),
    onClose: () => setShowDetailsModal(false),
  });
  const roleDialogRef = useAccessibleDialog({
    isOpen: Boolean(showRoleModal && selectedUser),
    onClose: () => setShowRoleModal(false),
    disabled: isUpdatingRole,
  });
  const statusDialogRef = useAccessibleDialog({
    isOpen: Boolean(showStatusModal && selectedUser),
    onClose: () => setShowStatusModal(false),
    disabled: isUpdatingStatus,
  });

  // Load Users
  const loadUsers = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const response = await adminUserService.getUsers({
        page,
        size,
        sort,
        search,
        role: selectedRole,
        status: selectedStatus,
      });

      const content = response?.content || (Array.isArray(response) ? response : []);
      setUsers(content);
      setTotalPages(response?.totalPages || 1);
      setTotalElements(response?.totalElements ?? content.length);
    } catch (err) {
      setError(
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to load user directory.'
      );
    } finally {
      setIsLoading(false);
    }
  }, [page, size, sort, search, selectedRole, selectedStatus]);

  useEffect(() => {
    loadUsers();
  }, [loadUsers]);

  // Clear success notification
  useEffect(() => {
    if (successMessage) {
      const timer = setTimeout(() => setSuccessMessage(null), 5000);
      return () => clearTimeout(timer);
    }
  }, [successMessage]);

  // Search handler
  const handleSearchSubmit = (e) => {
    e.preventDefault();
    setPage(0);
    setSearch(searchInput);
  };

  const handleClearSearch = () => {
    setSearchInput('');
    setSearch('');
    setPage(0);
  };

  // Inspect details
  const handleOpenDetails = async (u) => {
    setSelectedUser(u);
    setShowDetailsModal(true);
    setIsLoadingDetails(true);
    try {
      const details = await adminUserService.getUserDetails(u.id);
      setUserDetails(details);
    } catch (err) {
      setUserDetails(u);
    } finally {
      setIsLoadingDetails(false);
    }
  };

  // Open Role Modal
  const handleOpenRoleModal = (u) => {
    setSelectedUser(u);
    setTargetRole(u.role);
    setRoleError(null);
    setShowRoleModal(true);
  };

  // Execute Role Update
  const handleConfirmRoleUpdate = async () => {
    if (!selectedUser || !targetRole) return;
    setIsUpdatingRole(true);
    setRoleError(null);
    try {
      await adminUserService.updateUserRole(selectedUser.id, targetRole);
      setSuccessMessage(`Successfully updated role for ${selectedUser.email} to ${targetRole}.`);
      setShowRoleModal(false);
      loadUsers();
    } catch (err) {
      setRoleError(
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to update user role.'
      );
    } finally {
      setIsUpdatingRole(false);
    }
  };

  // Open Status Modal
  const handleOpenStatusModal = (u, shouldEnable) => {
    setSelectedUser(u);
    setTargetStatusAction(shouldEnable);
    setStatusError(null);
    setShowStatusModal(true);
  };

  // Execute Status Update
  const handleConfirmStatusUpdate = async () => {
    if (!selectedUser || targetStatusAction === null) return;
    setIsUpdatingStatus(true);
    setStatusError(null);
    try {
      await adminUserService.updateUserStatus(selectedUser.id, targetStatusAction);
      const actionLabel = targetStatusAction ? 'activated' : 'deactivated';
      setSuccessMessage(`Successfully ${actionLabel} account for ${selectedUser.email}.`);
      setShowStatusModal(false);
      loadUsers();
    } catch (err) {
      setStatusError(
        err?.data?.error ||
        err?.data?.message ||
        err?.message ||
        'Failed to update user account status.'
      );
    } finally {
      setIsUpdatingStatus(false);
    }
  };

  return (
    <PageContainer>
      <PageHeader
        title="User & Role Administration"
        subtitle="Manage user accounts, enforce role boundaries, and govern platform access."
      >
        <div className="flex items-center gap-3">
          <Button variant="secondary" onClick={loadUsers} disabled={isLoading}>
            <svg
              className={`w-4 h-4 mr-1.5 ${isLoading ? 'animate-spin' : ''}`}
              fill="none"
              stroke="currentColor"
              viewBox="0 0 24 24"
            >
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M4 4v5h.582m15.356 2A8.001 8.001 0 004.582 9m0 0H9m11 11v-5h-.581m0 0a8.003 8.003 0 01-15.357-2m15.357 2H15" />
            </svg>
            Refresh
          </Button>
        </div>
      </PageHeader>

      {/* Success Alert Banner */}
      {successMessage && (
        <div role="status" className="mb-6 p-4 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 flex items-center justify-between text-sm shadow-sm animate-fade-in">
          <div className="flex items-center gap-2.5">
            <svg className="w-5 h-5 text-emerald-600" fill="currentColor" viewBox="0 0 20 20" aria-hidden="true">
              <path fillRule="evenodd" d="M10 18a8 8 0 100-16 8 8 0 000 16zm3.707-9.293a1 1 0 00-1.414-1.414L9 10.586 7.707 9.293a1 1 0 00-1.414 1.414l2 2a1 1 0 001.414 0l4-4z" clipRule="evenodd" />
            </svg>
            <span className="font-medium">{successMessage}</span>
          </div>
          <button
            type="button"
            aria-label="Dismiss notification"
            onClick={() => setSuccessMessage(null)}
            className="text-emerald-700 hover:text-emerald-900 font-bold ml-4 rounded p-1 focus:outline-none focus:ring-2 focus:ring-emerald-600"
          >
            <span aria-hidden="true">&times;</span>
          </button>
        </div>
      )}

      {/* Filter and Search Bar */}
      <div className="bg-white rounded-xl border border-gray-200 p-5 mb-6 shadow-sm">
        <form onSubmit={handleSearchSubmit} className="grid grid-cols-1 md:grid-cols-12 gap-4 items-center">
          {/* Search Input */}
          <div className="md:col-span-5 relative">
            <div className="absolute inset-y-0 left-0 pl-3.5 flex items-center pointer-events-none" aria-hidden="true">
              <svg className="w-4 h-4 text-gray-500" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z" />
              </svg>
            </div>
            <input
              id="admin-users-search"
              type="text"
              aria-label="Search users by email or name"
              className="w-full pl-10 pr-9 py-2 text-sm border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-brand-500 focus:border-brand-500"
              placeholder="Search by email or name..."
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
            />
            {searchInput && (
              <button
                type="button"
                aria-label="Clear query"
                onClick={handleClearSearch}
                className="absolute inset-y-0 right-0 pr-3 flex items-center text-gray-600 hover:text-gray-800 focus:outline-none focus:ring-2 focus:ring-brand-500 rounded"
              >
                <span aria-hidden="true">&times;</span>
              </button>
            )}
          </div>

          {/* Role Filter */}
          <div className="md:col-span-3">
            <select
              id="admin-filter-role"
              aria-label="Filter users by role"
              value={selectedRole}
              onChange={(e) => {
                setSelectedRole(e.target.value);
                setPage(0);
              }}
              className="w-full py-2 px-3 text-sm border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-brand-500 focus:border-brand-500 bg-white"
            >
              {ROLE_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
          </div>

          {/* Status Filter */}
          <div className="md:col-span-2">
            <select
              id="admin-filter-status"
              aria-label="Filter users by account status"
              value={selectedStatus}
              onChange={(e) => {
                setSelectedStatus(e.target.value);
                setPage(0);
              }}
              className="w-full py-2 px-3 text-sm border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-brand-500 focus:border-brand-500 bg-white"
            >
              {STATUS_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
          </div>

          {/* Search Button */}
          <div className="md:col-span-2 flex gap-2">
            <Button type="submit" variant="primary" className="w-full justify-center">
              Search
            </Button>
          </div>
        </form>
      </div>

      {/* Main Content Area */}
      {isLoading ? (
        <LoadingState message="Loading registered workforce accounts..." />
      ) : error ? (
        <ErrorState message={error} onRetry={loadUsers} />
      ) : users.length === 0 ? (
        <EmptyState
          title="No Users Found"
          message={
            search || selectedRole !== 'ALL' || selectedStatus !== 'ALL'
              ? 'No registered users match your search or filter criteria.'
              : 'There are currently no user accounts registered in the system.'
          }
        />
      ) : (
        <div className="bg-white rounded-xl border border-gray-200 overflow-hidden shadow-sm">
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-gray-200">
              <thead className="bg-gray-50">
                <tr>
                  <th scope="col" className="px-6 py-3 text-left text-xs font-semibold text-gray-500 uppercase tracking-wider">
                    User / Display Name
                  </th>
                  <th scope="col" className="px-6 py-3 text-left text-xs font-semibold text-gray-500 uppercase tracking-wider">
                    Role
                  </th>
                  <th scope="col" className="px-6 py-3 text-left text-xs font-semibold text-gray-500 uppercase tracking-wider">
                    Account Status
                  </th>
                  <th scope="col" className="px-6 py-3 text-left text-xs font-semibold text-gray-500 uppercase tracking-wider">
                    Location / Title
                  </th>
                  <th scope="col" className="px-6 py-3 text-left text-xs font-semibold text-gray-500 uppercase tracking-wider">
                    Created Date
                  </th>
                  <th scope="col" className="px-6 py-3 text-right text-xs font-semibold text-gray-500 uppercase tracking-wider">
                    Administrative Actions
                  </th>
                </tr>
              </thead>
              <tbody className="bg-white divide-y divide-gray-200">
                {users.map((u) => {
                  const isCurrentAdmin = Number(u.id) === Number(currentAdmin?.id);
                  return (
                    <tr key={u.id} className="hover:bg-gray-50/80 transition-colors">
                      <td className="px-6 py-4 whitespace-nowrap">
                        <div className="flex items-center">
                          <div className="w-9 h-9 rounded-full bg-brand-50 border border-brand-200 flex items-center justify-center text-brand-700 font-bold text-xs uppercase flex-shrink-0">
                            {u.displayName ? u.displayName.charAt(0) : u.email.charAt(0)}
                          </div>
                          <div className="ml-3.5">
                            <div className="text-sm font-semibold text-gray-900 flex items-center gap-1.5">
                              {u.displayName || u.email}
                              {isCurrentAdmin && (
                                <span className="inline-flex items-center px-1.5 py-0.2 text-3xs font-bold rounded bg-gray-100 text-gray-600 border border-gray-200">
                                  You
                                </span>
                              )}
                            </div>
                            <div className="text-xs text-gray-500 font-mono mt-0.5">{u.email}</div>
                          </div>
                        </div>
                      </td>

                      <td className="px-6 py-4 whitespace-nowrap">
                        <RoleBadge role={u.role} />
                      </td>

                      <td className="px-6 py-4 whitespace-nowrap">
                        <StatusBadge enabled={u.enabled} status={u.status} />
                      </td>

                      <td className="px-6 py-4 whitespace-nowrap text-xs text-gray-600">
                        {u.jobTitle ? (
                          <div>
                            <span className="font-medium text-gray-800">{u.jobTitle}</span>
                            {u.location && <span className="text-gray-600"> • {u.location}</span>}
                          </div>
                        ) : u.location ? (
                          <span>{u.location}</span>
                        ) : (
                          <span className="text-gray-600 italic">No profile info</span>
                        )}
                      </td>

                      <td className="px-6 py-4 whitespace-nowrap text-xs text-gray-500">
                        {u.createdAt ? new Date(u.createdAt).toLocaleDateString() : '—'}
                      </td>

                      <td className="px-6 py-4 whitespace-nowrap text-right text-xs font-medium">
                        <div className="flex items-center justify-end gap-2">
                          <button
                            onClick={() => handleOpenDetails(u)}
                            className="px-2.5 py-1.5 rounded-lg border border-gray-200 text-gray-700 hover:bg-gray-100 transition-colors"
                            title="Inspect details"
                          >
                            Details
                          </button>
                          <button
                            onClick={() => handleOpenRoleModal(u)}
                            className="px-2.5 py-1.5 rounded-lg border border-brand-200 bg-brand-50 text-brand-700 hover:bg-brand-100 transition-colors font-semibold"
                            title="Modify Role"
                          >
                            Role
                          </button>
                          {u.enabled ? (
                            <button
                              onClick={() => handleOpenStatusModal(u, false)}
                              className="px-2.5 py-1.5 rounded-lg border border-rose-200 text-rose-700 hover:bg-rose-50 transition-colors"
                              title="Deactivate Account"
                              disabled={isCurrentAdmin}
                            >
                              Deactivate
                            </button>
                          ) : (
                            <button
                              onClick={() => handleOpenStatusModal(u, true)}
                              className="px-2.5 py-1.5 rounded-lg border border-emerald-200 text-emerald-700 hover:bg-emerald-50 transition-colors"
                              title="Activate Account"
                            >
                              Activate
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          {/* Pagination Toolbar */}
          <div className="px-6 py-4 bg-gray-50 border-t border-gray-200 flex flex-col sm:flex-row items-center justify-between gap-4">
            <div className="text-xs text-gray-600">
              Showing <span className="font-semibold text-gray-900">{page * size + 1}</span> to{' '}
              <span className="font-semibold text-gray-900">
                {Math.min((page + 1) * size, totalElements)}
              </span>{' '}
              of <span className="font-semibold text-gray-900">{totalElements}</span> users
            </div>

            <div className="flex items-center gap-3">
              <div className="flex items-center gap-1.5 text-xs text-gray-600">
                <label htmlFor="admin-users-per-page">Per page:</label>
                <select
                  id="admin-users-per-page"
                  value={size}
                  onChange={(e) => {
                    setSize(Number(e.target.value));
                    setPage(0);
                  }}
                  className="py-1 px-2 text-xs border border-gray-300 rounded bg-white focus:outline-none focus:ring-2 focus:ring-brand-500"
                >
                  <option value={10}>10</option>
                  <option value={25}>25</option>
                  <option value={50}>50</option>
                </select>
              </div>

              <div className="flex items-center gap-1">
                <Button
                  variant="secondary"
                  size="sm"
                  onClick={() => setPage((p) => Math.max(p - 1, 0))}
                  disabled={page === 0 || isLoading}
                >
                  &larr; Prev
                </Button>
                <span className="px-3 py-1 text-xs font-semibold text-gray-700">
                  {page + 1} of {Math.max(totalPages, 1)}
                </span>
                <Button
                  variant="secondary"
                  size="sm"
                  onClick={() => setPage((p) => Math.min(p + 1, totalPages - 1))}
                  disabled={page >= totalPages - 1 || isLoading}
                >
                  Next &rarr;
                </Button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* ------------------------------------------------------------------- */}
      {/* User Details Modal */}
      {/* ------------------------------------------------------------------- */}
      {showDetailsModal && selectedUser && (
        <div
          ref={detailsDialogRef}
          tabIndex={-1}
          role="dialog"
          aria-modal="true"
          aria-labelledby="admin-details-modal-title"
          className="fixed inset-0 z-50 overflow-y-auto bg-gray-900/60 backdrop-blur-sm flex items-start sm:items-center justify-center p-4"
        >
          <div className="bg-white rounded-2xl max-w-lg w-full my-auto max-h-[90vh] overflow-y-auto p-5 sm:p-6 shadow-2xl border border-gray-100 animate-scale-in">
            <div className="flex items-center justify-between pb-4 border-b border-gray-100">
              <h2 id="admin-details-modal-title" className="text-base font-bold text-gray-900">
                User Administrative Details
              </h2>
              <button
                type="button"
                aria-label="Dismiss modal"
                onClick={() => setShowDetailsModal(false)}
                className="text-gray-600 hover:text-gray-800 text-lg font-bold p-1 rounded focus:outline-none focus:ring-2 focus:ring-brand-500"
              >
                <span aria-hidden="true">&times;</span>
              </button>
            </div>

            {isLoadingDetails ? (
              <div className="py-8">
                <LoadingState message="Fetching profile details..." />
              </div>
            ) : (
              <div className="mt-4 space-y-4">
                <div className="flex items-center gap-3 p-3 bg-gray-50 rounded-xl border border-gray-200">
                  <div className="w-12 h-12 rounded-full bg-brand-100 text-brand-700 font-bold text-base flex items-center justify-center shrink-0">
                    {selectedUser.displayName ? selectedUser.displayName.charAt(0) : 'U'}
                  </div>
                  <div className="min-w-0">
                    <div className="text-base font-bold text-gray-900 break-words">
                      {userDetails?.displayName || selectedUser.displayName}
                    </div>
                    <div className="text-xs font-mono text-gray-600 break-all">{selectedUser.email}</div>
                  </div>
                </div>

                <div className="grid grid-cols-2 gap-3 text-xs">
                  <div className="p-3 bg-gray-50 rounded-lg">
                    <span className="block text-gray-600 font-medium">User ID</span>
                    <span className="font-mono text-gray-800 font-semibold">{selectedUser.id}</span>
                  </div>
                  <div className="p-3 bg-gray-50 rounded-lg">
                    <span className="block text-gray-600 font-medium">Assigned Role</span>
                    <RoleBadge role={selectedUser.role} />
                  </div>
                  <div className="p-3 bg-gray-50 rounded-lg">
                    <span className="block text-gray-600 font-medium">Account Status</span>
                    <StatusBadge enabled={selectedUser.enabled} status={selectedUser.status} />
                  </div>
                  <div className="p-3 bg-gray-50 rounded-lg">
                    <span className="block text-gray-600 font-medium">Registered Date</span>
                    <span className="text-gray-800 font-semibold">
                      {selectedUser.createdAt ? new Date(selectedUser.createdAt).toLocaleString() : '—'}
                    </span>
                  </div>
                </div>

                {/* Extended Professional Attributes */}
                <div className="pt-2 border-t border-gray-100">
                  <h3 className="text-xs font-bold uppercase tracking-wider text-gray-600 mb-2">
                    Profile Information
                  </h3>
                  <div className="space-y-2 text-xs">
                    <div className="flex justify-between py-1 border-b border-gray-50">
                      <span className="text-gray-500">Phone:</span>
                      <span className="text-gray-800 font-medium">{userDetails?.phone || '—'}</span>
                    </div>
                    <div className="flex justify-between py-1 border-b border-gray-50">
                      <span className="text-gray-500">Location:</span>
                      <span className="text-gray-800 font-medium">{userDetails?.location || '—'}</span>
                    </div>
                    <div className="flex justify-between py-1 border-b border-gray-50">
                      <span className="text-gray-500">Current Job Title:</span>
                      <span className="text-gray-800 font-medium">{userDetails?.currentJobTitle || '—'}</span>
                    </div>
                    <div className="flex justify-between py-1 border-b border-gray-50">
                      <span className="text-gray-500">Experience:</span>
                      <span className="text-gray-800 font-medium">
                        {userDetails?.yearsOfExperience !== undefined ? `${userDetails.yearsOfExperience} years` : '—'}
                      </span>
                    </div>
                    <div className="flex justify-between py-1 border-b border-gray-50">
                      <span className="text-gray-500">Education:</span>
                      <span className="text-gray-800 font-medium">{userDetails?.education || '—'}</span>
                    </div>
                    {userDetails?.bio && (
                      <div className="py-1">
                        <span className="text-gray-500 block mb-1">Biography:</span>
                        <p className="text-gray-700 bg-gray-50 p-2.5 rounded-lg leading-relaxed text-2xs">
                          {userDetails.bio}
                        </p>
                      </div>
                    )}
                  </div>
                </div>
              </div>
            )}

            <div className="mt-6 flex justify-end">
              <Button variant="secondary" onClick={() => setShowDetailsModal(false)}>
                Close
              </Button>
            </div>
          </div>
        </div>
      )}

      {/* ------------------------------------------------------------------- */}
      {/* Role Change Modal */}
      {/* ------------------------------------------------------------------- */}
      {showRoleModal && selectedUser && (
        <div
          ref={roleDialogRef}
          tabIndex={-1}
          role="dialog"
          aria-modal="true"
          aria-labelledby="admin-role-modal-title"
          className="fixed inset-0 z-50 overflow-y-auto bg-gray-900/60 backdrop-blur-sm flex items-start sm:items-center justify-center p-4"
        >
          <div className="bg-white rounded-2xl max-w-md w-full my-auto max-h-[90vh] overflow-y-auto p-5 sm:p-6 shadow-2xl border border-gray-100 animate-scale-in">
            <h2 id="admin-role-modal-title" className="text-base font-bold text-gray-900 mb-1">
              Change User Role
            </h2>
            <p className="text-xs text-gray-600 mb-4 break-all">
              Update platform access privileges for <span className="font-semibold text-gray-800">{selectedUser.email}</span>.
            </p>

            {roleError && (
              <div role="alert" className="mb-4 p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-xs">
                {roleError}
              </div>
            )}

            <div className="mb-4">
              <span className="block text-xs font-semibold text-gray-700 mb-1">Current Role</span>
              <div className="p-2.5 rounded-lg bg-gray-50 border border-gray-200">
                <RoleBadge role={selectedUser.role} />
              </div>
            </div>

            <div className="mb-5">
              <label htmlFor="admin-target-role" className="block text-xs font-semibold text-gray-700 mb-1">
                New Role
              </label>
              <select
                id="admin-target-role"
                value={targetRole}
                onChange={(e) => setTargetRole(e.target.value)}
                className="w-full py-2 px-3 text-sm border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-brand-500 focus:border-brand-500 bg-white"
                disabled={isUpdatingRole}
              >
                <option value={ROLES.CANDIDATE}>Candidate</option>
                <option value={ROLES.EMPLOYEE}>Employee</option>
                <option value={ROLES.HR}>HR</option>
                <option value={ROLES.MANAGER}>Manager</option>
                <option value={ROLES.ADMIN}>Admin</option>
              </select>
            </div>

            {selectedUser.role === ROLES.ADMIN && targetRole !== ROLES.ADMIN && (
              <div className="mb-4 p-3 rounded-lg bg-amber-50 border border-amber-200 text-amber-800 text-xs leading-relaxed">
                <span aria-hidden="true">⚠️ </span><strong>Administrator Demotion Warning:</strong> You are removing administrative privileges from this user. The platform strictly enforces that the last active administrator cannot be demoted.
              </div>
            )}

            <div className="flex items-center justify-end gap-3 pt-4 border-t border-gray-100">
              <Button
                variant="secondary"
                onClick={() => setShowRoleModal(false)}
                disabled={isUpdatingRole}
              >
                Cancel
              </Button>
              <Button
                variant="primary"
                onClick={handleConfirmRoleUpdate}
                disabled={isUpdatingRole || targetRole === selectedUser.role}
              >
                {isUpdatingRole ? 'Updating Role...' : 'Confirm Role Change'}
              </Button>
            </div>
          </div>
        </div>
      )}

      {/* ------------------------------------------------------------------- */}
      {/* Account Status Toggle Modal */}
      {/* ------------------------------------------------------------------- */}
      {showStatusModal && selectedUser && (
        <div
          ref={statusDialogRef}
          tabIndex={-1}
          role="dialog"
          aria-modal="true"
          aria-labelledby="admin-status-modal-title"
          className="fixed inset-0 z-50 overflow-y-auto bg-gray-900/60 backdrop-blur-sm flex items-start sm:items-center justify-center p-4"
        >
          <div className="bg-white rounded-2xl max-w-md w-full my-auto max-h-[90vh] overflow-y-auto p-5 sm:p-6 shadow-2xl border border-gray-100 animate-scale-in">
            <h2 id="admin-status-modal-title" className="text-base font-bold text-gray-900 mb-1">
              {targetStatusAction ? 'Activate Account' : 'Deactivate Account'}
            </h2>
            <p className="text-xs text-gray-600 mb-4 break-all">
              {targetStatusAction ? (
                <>Restore active authentication access for <span className="font-semibold text-gray-800">{selectedUser.email}</span>.</>
              ) : (
                <>Deactivate account access for <span className="font-semibold text-gray-800">{selectedUser.email}</span>.</>
              )}
            </p>

            {statusError && (
              <div role="alert" className="mb-4 p-3 rounded-lg bg-rose-50 border border-rose-200 text-rose-700 text-xs">
                {statusError}
              </div>
            )}

            {!targetStatusAction ? (
              <div className="p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-xs leading-relaxed mb-5">
                <span aria-hidden="true">⛔ </span><strong>Revocation Warning:</strong> Deactivating this user will immediately reject any future login attempts and invalidate all active session tokens on their next request. The user cannot access any protected endpoints until reactivated.
              </div>
            ) : (
              <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs leading-relaxed mb-5">
                <span aria-hidden="true">✅ </span><strong>Activation Notice:</strong> Activating this user will re-enable login and platform access according to their assigned role.
              </div>
            )}

            <div className="flex items-center justify-end gap-3 pt-4 border-t border-gray-100">
              <Button
                variant="secondary"
                onClick={() => setShowStatusModal(false)}
                disabled={isUpdatingStatus}
              >
                Cancel
              </Button>
              <Button
                variant={targetStatusAction ? 'primary' : 'danger'}
                onClick={handleConfirmStatusUpdate}
                disabled={isUpdatingStatus}
              >
                {isUpdatingStatus
                  ? 'Updating Status...'
                  : targetStatusAction
                  ? 'Confirm Activation'
                  : 'Confirm Deactivation'}
              </Button>
            </div>
          </div>
        </div>
      )}
    </PageContainer>
  );
}
