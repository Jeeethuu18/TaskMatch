import React, { useState } from 'react';

/**
 * Reusable PasswordInput component with an accessible "Show password" checkbox.
 *
 * Features:
 * - Default masked state (type="password")
 * - Accessible "Show password" checkbox that toggles type between "password" and "text"
 * - Clicking the text label toggles the checkbox
 * - Keyboard accessible (Tab focus, Space to toggle)
 * - Retains password value across toggling
 * - Preserves existing Tailwind styling, validation states, and accessible roles
 */
export default function PasswordInput({
  id = 'password',
  name = 'password',
  label = 'Password',
  value = '',
  onChange,
  required = false,
  disabled = false,
  placeholder = 'Enter password',
  autoComplete = 'current-password',
  error = null,
  showPasswordLabel = 'Show password',
  checkboxId,
  className = '',
  inputClassName = '',
  ...props
}) {
  const [showPassword, setShowPassword] = useState(false);

  const toggleCheckboxId = checkboxId || `${id}-show-toggle`;
  const errorId = `${id}-error`;

  return (
    <div className={className}>
      {label && (
        <label htmlFor={id} className="block text-xs font-semibold text-gray-700 mb-1">
          {label} {required && <span className="text-red-500">*</span>}
        </label>
      )}

      <input
        id={id}
        name={name}
        type={showPassword ? 'text' : 'password'}
        value={value}
        onChange={onChange}
        disabled={disabled}
        placeholder={placeholder}
        autoComplete={autoComplete}
        required={required}
        aria-invalid={Boolean(error)}
        aria-describedby={error ? errorId : undefined}
        className={`w-full px-3.5 py-2 text-sm rounded-lg border ${
          error
            ? 'border-red-400 focus:ring-red-500 focus:border-red-500'
            : 'border-gray-300 focus:ring-brand-500 focus:border-brand-500'
        } focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900 ${inputClassName}`}
        {...props}
      />

      {/* Show Password Toggle Checkbox */}
      <div className="mt-2 flex items-center">
        <input
          id={toggleCheckboxId}
          type="checkbox"
          checked={showPassword}
          onChange={(e) => setShowPassword(e.target.checked)}
          disabled={disabled}
          className="h-4 w-4 rounded border-gray-300 text-brand-600 focus:ring-brand-500 cursor-pointer disabled:cursor-not-allowed"
        />
        <label
          htmlFor={toggleCheckboxId}
          className="ml-2 block text-xs text-gray-700 cursor-pointer select-none"
        >
          {showPasswordLabel}
        </label>
      </div>

      {error && (
        <p id={errorId} className="mt-1 text-xs text-red-600" role="alert">
          {error}
        </p>
      )}
    </div>
  );
}
