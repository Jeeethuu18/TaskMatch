import React, { useState, useMemo } from 'react';
import { getEmployeeDisplayName } from '../../services/projectService';

export { getEmployeeDisplayName };

/**
 * Searchable Employee Selector Component for Project Staffing.
 *
 * Allows HR/Manager to search and select active organization employees by:
 * - First name
 * - Last name
 * - Full name
 * - Email
 *
 * Highlights enrolled status ("Already enrolled") and disables re-selection.
 */
export default function EmployeeSelector({
  employees = [],
  selectedEmployeeId = '',
  onSelectEmployee,
  enrolledEmployeeIds = new Set(),
  isLoading = false,
  loadError = null,
  onRetry,
  disabled = false,
}) {
  const [searchQuery, setSearchQuery] = useState('');

  // Enrolled IDs normalized as Set of Numbers
  const enrolledSet = useMemo(() => {
    if (enrolledEmployeeIds instanceof Set) {
      return enrolledEmployeeIds;
    }
    return new Set((enrolledEmployeeIds || []).map((id) => Number(id)));
  }, [enrolledEmployeeIds]);

  // Selected employee object lookup
  const selectedEmployee = useMemo(() => {
    if (!selectedEmployeeId) return null;
    return (
      employees.find(
        (emp) => Number(emp.employeeId || emp.id) === Number(selectedEmployeeId)
      ) || null
    );
  }, [employees, selectedEmployeeId]);

  // Filter employees case-insensitively by first name, last name, full name, or email
  const filteredEmployees = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return employees;

    return employees.filter((emp) => {
      const firstName = (emp.firstName || '').toLowerCase();
      const lastName = (emp.lastName || '').toLowerCase();
      const fullName = `${emp.firstName || ''} ${emp.lastName || ''}`
        .trim()
        .toLowerCase();
      const email = (emp.employeeEmail || emp.email || '').toLowerCase();

      return (
        firstName.includes(q) ||
        lastName.includes(q) ||
        fullName.includes(q) ||
        email.includes(q)
      );
    });
  }, [employees, searchQuery]);

  return (
    <div className="space-y-2" data-testid="employee-selector">
      <div className="flex items-center justify-between">
        <label
          htmlFor="employee-search"
          className="block text-xs font-bold text-gray-700 uppercase tracking-wider"
        >
          Employee <span className="text-red-500">*</span>
        </label>
        {selectedEmployee && (
          <span className="text-2xs text-brand-600 font-semibold">
            ID: #{selectedEmployee.employeeId || selectedEmployee.id}
          </span>
        )}
      </div>

      {/* Loading state */}
      {isLoading && (
        <div className="p-4 rounded-xl border border-gray-200 bg-gray-50 flex items-center justify-center space-x-2 text-xs text-gray-600">
          <svg
            className="animate-spin h-4 w-4 text-brand-600"
            xmlns="http://www.w3.org/2000/svg"
            fill="none"
            viewBox="0 0 24 24"
          >
            <circle
              className="opacity-25"
              cx="12"
              cy="12"
              r="10"
              stroke="currentColor"
              strokeWidth="4"
            ></circle>
            <path
              className="opacity-75"
              fill="currentColor"
              d="M4 12a8 8 0 018-8v8H4z"
            ></path>
          </svg>
          <span>Loading available employees...</span>
        </div>
      )}

      {/* Load error state with retry */}
      {!isLoading && loadError && (
        <div className="p-3 rounded-xl border border-red-200 bg-red-50 text-xs text-red-700 flex items-center justify-between">
          <span>{loadError}</span>
          {onRetry && (
            <button
              type="button"
              onClick={onRetry}
              className="text-xs font-semibold text-red-800 underline hover:text-red-900 ml-2"
            >
              Retry
            </button>
          )}
        </div>
      )}

      {/* Empty organization employees state */}
      {!isLoading && !loadError && employees.length === 0 && (
        <div className="p-4 rounded-xl border border-dashed border-gray-300 bg-gray-50 text-center text-xs text-gray-500">
          No employees are currently available in the organization.
        </div>
      )}

      {/* Main searchable selector */}
      {!isLoading && !loadError && employees.length > 0 && (
        <div className="space-y-2">
          {/* Search filter input */}
          <div className="relative">
            <input
              id="employee-search"
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Search by name or email..."
              disabled={disabled}
              className="w-full pl-9 pr-8 py-2 text-sm rounded-xl border border-gray-300 bg-white placeholder-gray-400 focus:outline-none focus:ring-2 focus:ring-brand-500 focus:border-brand-500 transition"
            />
            <div className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none text-gray-600">
              <svg
                className="w-4 h-4"
                fill="none"
                stroke="currentColor"
                viewBox="0 0 24 24"
              >
                <path
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  strokeWidth="2"
                  d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"
                />
              </svg>
            </div>
            {searchQuery && (
              <button
                type="button"
                onClick={() => setSearchQuery('')}
                className="absolute inset-y-0 right-0 pr-2.5 flex items-center text-gray-600 hover:text-gray-600"
                aria-label="Clear search"
              >
                ✕
              </button>
            )}
          </div>

          {/* Fallback accessible select for screen readers / automated forms */}
          <select
            id="select-employee"
            aria-label="Select Employee"
            value={selectedEmployeeId || ''}
            onChange={(e) => onSelectEmployee(e.target.value ? Number(e.target.value) : '')}
            className="sr-only"
            tabIndex={-1}
          >
            <option value="">-- Choose an employee --</option>
            {employees.map((emp) => {
              const empId = Number(emp.employeeId || emp.id);
              const isEnrolled = enrolledSet.has(empId);
              const displayName = getEmployeeDisplayName(emp);
              const email = emp.employeeEmail || emp.email;
              return (
                <option key={empId} value={empId} disabled={isEnrolled}>
                  {displayName} ({email}) {isEnrolled ? '- Already enrolled' : ''}
                </option>
              );
            })}
          </select>

          {/* Scrollable list of selectable employee options */}
          <div
            id="employee-list"
            role="listbox"
            aria-label="Available employees"
            className="max-h-52 overflow-y-auto rounded-xl border border-gray-200 bg-white divide-y divide-gray-100 shadow-2xs focus:outline-none"
          >
            {filteredEmployees.length === 0 ? (
              <div className="p-4 text-center text-xs text-gray-500">
                No employees match &ldquo;{searchQuery}&rdquo;
              </div>
            ) : (
              filteredEmployees.map((emp) => {
                const empId = Number(emp.employeeId || emp.id);
                const isEnrolled = enrolledSet.has(empId);
                const isSelected = Number(selectedEmployeeId) === empId;
                const displayName = getEmployeeDisplayName(emp);
                const email = emp.employeeEmail || emp.email;

                if (isEnrolled) {
                  return (
                    <div
                      key={empId}
                      role="option"
                      aria-selected={false}
                      aria-disabled="true"
                      className="px-3.5 py-2.5 flex items-center justify-between bg-gray-50/70 text-gray-600 cursor-not-allowed select-none transition"
                    >
                      <div className="min-w-0 pr-2">
                        <div className="font-semibold text-xs text-gray-500 truncate">
                          {displayName}
                        </div>
                        <div className="text-2xs text-gray-600 truncate">{email}</div>
                      </div>
                      <span className="shrink-0 text-2xs font-semibold px-2 py-0.5 rounded-full bg-gray-200 text-gray-600">
                        Already enrolled
                      </span>
                    </div>
                  );
                }

                return (
                  <button
                    type="button"
                    key={empId}
                    role="option"
                    aria-selected={isSelected}
                    onClick={() => onSelectEmployee(isSelected ? '' : empId)}
                    disabled={disabled}
                    className={`w-full text-left px-3.5 py-2.5 flex items-center justify-between transition ${
                      isSelected
                        ? 'bg-brand-50 border-l-4 border-brand-600'
                        : 'hover:bg-gray-50 focus:bg-gray-50 focus:outline-none'
                    }`}
                  >
                    <div className="min-w-0 pr-2">
                      <div
                        className={`text-xs font-semibold truncate ${
                          isSelected ? 'text-brand-900 font-bold' : 'text-gray-900'
                        }`}
                      >
                        {displayName}
                      </div>
                      <div
                        className={`text-2xs truncate ${
                          isSelected ? 'text-brand-700' : 'text-gray-500'
                        }`}
                      >
                        {email}
                      </div>
                    </div>
                    {isSelected ? (
                      <span className="shrink-0 text-xs font-bold text-brand-600 inline-flex items-center space-x-1">
                        <span>✓</span>
                        <span>Selected</span>
                      </span>
                    ) : (
                      <span className="shrink-0 text-2xs text-gray-600 opacity-0 group-hover:opacity-100 font-medium">
                        Select
                      </span>
                    )}
                  </button>
                );
              })
            )}
          </div>

          {/* Selected employee preview pill */}
          {selectedEmployee && (
            <div className="p-2.5 rounded-xl bg-brand-50 border border-brand-200 flex items-center justify-between text-xs text-brand-900">
              <div className="min-w-0 flex items-center space-x-2">
                <span className="font-bold">✓ Selected:</span>
                <span className="font-semibold truncate">
                  {getEmployeeDisplayName(selectedEmployee)}
                </span>
                <span className="text-2xs text-brand-700 truncate">
                  ({selectedEmployee.employeeEmail || selectedEmployee.email})
                </span>
              </div>
              <button
                type="button"
                onClick={() => onSelectEmployee('')}
                className="text-2xs font-semibold text-brand-700 hover:text-brand-900 underline ml-2 shrink-0"
              >
                Clear
              </button>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
