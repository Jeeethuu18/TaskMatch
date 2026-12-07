import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import Button from '../components/Button';
import ErrorMessage from '../components/ErrorMessage';
import PasswordInput from '../components/PasswordInput';
import { ROLES, ALL_ROLES, ROLE_LABELS } from '../utils/roles';

/**
 * TaskMatch Registration Page
 * Connects directly to backend POST /api/auth/register.
 */
export default function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();

  const [formData, setFormData] = useState({
    email: '',
    password: '',
    role: ROLES.CANDIDATE,
  });

  const [validationErrors, setValidationErrors] = useState({});
  const [serverError, setServerError] = useState(null);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [successMessage, setSuccessMessage] = useState(null);

  const validate = () => {
    const errors = {};
    const trimmedEmail = formData.email.trim();

    if (!trimmedEmail) {
      errors.email = 'Email is required';
    } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmedEmail)) {
      errors.email = 'Please enter a valid email address';
    }

    if (!formData.password) {
      errors.password = 'Password is required';
    } else if (formData.password.length < 6) {
      errors.password = 'Password must be at least 6 characters long';
    }

    if (!formData.role) {
      errors.role = 'Role selection is required';
    } else if (!ALL_ROLES.includes(formData.role)) {
      errors.role = 'Please select a valid role';
    }

    setValidationErrors(errors);
    return Object.keys(errors).length === 0;
  };

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
    if (validationErrors[name]) {
      setValidationErrors((prev) => ({ ...prev, [name]: null }));
    }
    if (serverError) {
      setServerError(null);
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setServerError(null);
    setSuccessMessage(null);

    if (!validate()) {
      return;
    }

    setIsSubmitting(true);
    try {
      const response = await register(
        formData.email.trim(),
        formData.password,
        formData.role
      );

      // Successfully registered
      setSuccessMessage(
        `Account successfully registered for ${response?.email || formData.email}. You can now proceed to sign in.`
      );
      // Clear sensitive form state without storing password
      setFormData({
        email: '',
        password: '',
        role: ROLES.CANDIDATE,
      });
      setValidationErrors({});
    } catch (err) {
      // Backend error (e.g. duplicate email, validation)
      const errorMsg =
        err?.data?.message ||
        err?.data?.error ||
        err?.message ||
        'Registration failed. Please verify your information and try again.';
      setServerError(errorMsg);
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="max-w-md mx-auto my-10 px-4 sm:px-6">
      <div className="bg-white p-8 rounded-2xl border border-gray-200 shadow-sm">
        {/* Header */}
        <div className="text-center mb-6">
          <div className="w-12 h-12 rounded-xl bg-brand-50 text-brand-600 mx-auto flex items-center justify-center font-bold text-xl mb-3 shadow-sm border border-brand-100" aria-hidden="true">
            📝
          </div>
          <h1 className="text-2xl font-bold text-gray-900">Create TaskMatch Account</h1>
          <p className="mt-1 text-xs text-gray-600">
            Register to access workforce matching and intelligence
          </p>
        </div>

        {/* Success Alert */}
        {successMessage && (
          <div
            role="status"
            className="mb-6 p-4 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-sm"
          >
            <div className="flex items-start">
              <svg
                className="w-5 h-5 text-emerald-600 mt-0.5 mr-2 flex-shrink-0"
                fill="none"
                stroke="currentColor"
                viewBox="0 0 24 24"
                aria-hidden="true"
              >
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M5 13l4 4L19 7" />
              </svg>
              <div>
                <p className="font-semibold">Registration Successful!</p>
                <p className="text-xs mt-1 text-emerald-700">{successMessage}</p>
                <div className="mt-3">
                  <Button
                    size="sm"
                    variant="primary"
                    onClick={() => navigate('/login')}
                  >
                    Proceed to Sign In
                  </Button>
                </div>
              </div>
            </div>
          </div>
        )}

        {/* Server Error Alert */}
        {serverError && (
          <ErrorMessage
            title="Registration Error"
            message={serverError}
            onDismiss={() => setServerError(null)}
            className="mb-6 text-xs"
          />
        )}

        {/* Registration Form */}
        <form onSubmit={handleSubmit} className="space-y-5" noValidate>
          {/* Email Field */}
          <div>
            <label htmlFor="register-email" className="block text-xs font-semibold text-gray-700 mb-1">
              Email Address <span className="text-red-500" aria-hidden="true">*</span>
            </label>
            <input
              id="register-email"
              name="email"
              type="email"
              autoComplete="email"
              required
              aria-invalid={Boolean(validationErrors.email)}
              aria-describedby={validationErrors.email ? 'register-email-error' : undefined}
              value={formData.email}
              onChange={handleChange}
              disabled={isSubmitting}
              placeholder="name@example.com"
              className={`w-full px-3.5 py-2 text-sm rounded-lg border ${
                validationErrors.email ? 'border-red-400 focus:ring-red-500 focus:border-red-500' : 'border-gray-300 focus:ring-brand-500 focus:border-brand-500'
              } focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900`}
            />
            {validationErrors.email && (
              <p id="register-email-error" className="mt-1 text-xs text-red-600" role="alert">
                {validationErrors.email}
              </p>
            )}
          </div>

          {/* Password Field */}
          <PasswordInput
            id="register-password"
            name="password"
            label="Password"
            required
            autoComplete="new-password"
            value={formData.password}
            onChange={handleChange}
            disabled={isSubmitting}
            placeholder="Minimum 6 characters"
            error={validationErrors.password}
          />

          {/* Role Selection Field */}
          <div>
            <label htmlFor="register-role" className="block text-xs font-semibold text-gray-700 mb-1">
              Account Role <span className="text-red-500" aria-hidden="true">*</span>
            </label>
            <select
              id="register-role"
              name="role"
              aria-invalid={Boolean(validationErrors.role)}
              aria-describedby={
                validationErrors.role ? 'register-role-error register-role-help' : 'register-role-help'
              }
              value={formData.role}
              onChange={handleChange}
              disabled={isSubmitting}
              className={`w-full px-3.5 py-2 text-sm rounded-lg border ${
                validationErrors.role ? 'border-red-400 focus:ring-red-500 focus:border-red-500' : 'border-gray-300 focus:ring-brand-500 focus:border-brand-500'
              } focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900 bg-white`}
            >
              {ALL_ROLES.map((roleKey) => (
                <option key={roleKey} value={roleKey}>
                  {ROLE_LABELS[roleKey]} ({roleKey})
                </option>
              ))}
            </select>
            {validationErrors.role && (
              <p id="register-role-error" className="mt-1 text-xs text-red-600" role="alert">
                {validationErrors.role}
              </p>
            )}
            <p id="register-role-help" className="mt-1 text-2xs text-gray-600">
              Select the initial role. Role-based routing enforces access boundaries.
            </p>
          </div>

          {/* Submit Button */}
          <Button
            type="submit"
            variant="primary"
            isLoading={isSubmitting}
            disabled={isSubmitting}
            className="w-full mt-2"
          >
            {isSubmitting ? 'Registering Account...' : 'Create Account'}
          </Button>
        </form>

        {/* Footer Link */}
        <div className="mt-6 pt-6 border-t border-gray-100 text-center">
          <p className="text-xs text-gray-600">
            Already have a TaskMatch account?{' '}
            <Link to="/login" className="text-brand-600 font-semibold hover:underline">
              Sign In
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}
