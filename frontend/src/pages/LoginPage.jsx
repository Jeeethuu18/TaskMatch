import React, { useState } from 'react';
import { Link, useNavigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import Button from '../components/Button';
import ErrorMessage from '../components/ErrorMessage';
import PasswordInput from '../components/PasswordInput';
import { getRoleDashboardRoute } from '../utils/roles';

/**
 * TaskMatch Login Page
 * Connects directly to backend POST /api/auth/login.
 * Extracts token, initializes user session, and redirects by user role.
 */
export default function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [validationErrors, setValidationErrors] = useState({});
  const [serverError, setServerError] = useState(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const validate = () => {
    const errors = {};
    const trimmedEmail = email.trim();

    if (!trimmedEmail) {
      errors.email = 'Email is required';
    } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmedEmail)) {
      errors.email = 'Please enter a valid email address';
    }

    if (!password) {
      errors.password = 'Password is required';
    }

    setValidationErrors(errors);
    return Object.keys(errors).length === 0;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setServerError(null);

    if (!validate()) {
      return;
    }

    setIsSubmitting(true);
    try {
      const authResponse = await login(email.trim(), password);

      // Determine redirect route based on returned role
      const userRole = authResponse?.role;
      const targetRoute = getRoleDashboardRoute(userRole);

      // Check if user was previously redirected from a protected route
      const fromPath = location.state?.from?.pathname;
      const destination = fromPath && fromPath !== '/login' && fromPath !== '/register' ? fromPath : targetRoute;

      navigate(destination, { replace: true });
    } catch (err) {
      const errorMsg =
        err?.data?.message ||
        err?.data?.error ||
        err?.message ||
        'Invalid email or password';
      setServerError(errorMsg);
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="max-w-md mx-auto my-12 px-4 sm:px-6">
      <div className="bg-white p-8 rounded-2xl border border-gray-200 shadow-sm">
        {/* Header */}
        <div className="text-center mb-6">
          <div className="w-12 h-12 rounded-xl bg-brand-50 text-brand-600 mx-auto flex items-center justify-center font-bold text-xl mb-3 shadow-sm border border-brand-100" aria-hidden="true">
            🔐
          </div>
          <h1 className="text-2xl font-bold text-gray-900">Sign In to TaskMatch</h1>
          <p className="mt-1 text-xs text-gray-600">
            Authenticate to access your workforce workspace
          </p>
        </div>

        {/* Server Error Alert */}
        {serverError && (
          <ErrorMessage
            title="Authentication Failed"
            message={serverError}
            onDismiss={() => setServerError(null)}
            className="mb-6 text-xs"
          />
        )}

        {/* Login Form */}
        <form onSubmit={handleSubmit} className="space-y-5" noValidate>
          {/* Email Field */}
          <div>
            <label htmlFor="login-email" className="block text-xs font-semibold text-gray-700 mb-1">
              Email Address <span className="text-red-500" aria-hidden="true">*</span>
            </label>
            <input
              id="login-email"
              name="email"
              type="email"
              autoComplete="email"
              required
              aria-invalid={Boolean(validationErrors.email)}
              aria-describedby={validationErrors.email ? 'login-email-error' : undefined}
              value={email}
              onChange={(e) => {
                setEmail(e.target.value);
                if (validationErrors.email) setValidationErrors((prev) => ({ ...prev, email: null }));
                if (serverError) setServerError(null);
              }}
              disabled={isSubmitting}
              placeholder="name@example.com"
              className={`w-full px-3.5 py-2 text-sm rounded-lg border ${
                validationErrors.email ? 'border-red-400 focus:ring-red-500 focus:border-red-500' : 'border-gray-300 focus:ring-brand-500 focus:border-brand-500'
              } focus:outline-none focus:ring-2 disabled:bg-gray-50 text-gray-900`}
            />
            {validationErrors.email && (
              <p id="login-email-error" className="mt-1 text-xs text-red-600" role="alert">
                {validationErrors.email}
              </p>
            )}
          </div>

          {/* Password Field */}
          <PasswordInput
            id="login-password"
            name="password"
            label="Password"
            required
            autoComplete="current-password"
            value={password}
            onChange={(e) => {
              setPassword(e.target.value);
              if (validationErrors.password) setValidationErrors((prev) => ({ ...prev, password: null }));
              if (serverError) setServerError(null);
            }}
            disabled={isSubmitting}
            placeholder="Enter your account password"
            error={validationErrors.password}
          />

          {/* Submit Button */}
          <Button
            type="submit"
            variant="primary"
            isLoading={isSubmitting}
            disabled={isSubmitting}
            className="w-full mt-2"
          >
            {isSubmitting ? 'Authenticating...' : 'Sign In'}
          </Button>
        </form>

        {/* Footer Link */}
        <div className="mt-6 pt-6 border-t border-gray-100 text-center">
          <p className="text-xs text-gray-600">
            Don't have an account yet?{' '}
            <Link to="/register" className="text-brand-600 font-semibold hover:underline">
              Register now
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}
