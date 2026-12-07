import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import api, { getToken, setToken, clearToken, onUnauthorized } from '../services/api';

const AuthContext = createContext(null);

/**
 * TaskMatch Authentication Provider
 * Connects React frontend directly to Spring Boot JWT authentication APIs.
 * The backend remains the single source of truth for authentication and authorization.
 */
export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [token, setTokenState] = useState(() => getToken());
  const [loading, setLoading] = useState(true);

  // Synchronous reset of auth state
  const logout = useCallback(() => {
    clearToken();
    setTokenState(null);
    setUser(null);
  }, []);

  // Fetch current user from /api/auth/me
  const refreshUser = useCallback(async () => {
    const activeToken = getToken();
    if (!activeToken) {
      setUser(null);
      setTokenState(null);
      return null;
    }

    try {
      const data = await api.get('/api/auth/me');
      if (data && data.email && data.role) {
        const currentUser = { email: data.email, role: data.role };
        setUser(currentUser);
        setTokenState(activeToken);
        return currentUser;
      } else {
        logout();
        return null;
      }
    } catch (err) {
      // Invalid/expired token or server error
      logout();
      return null;
    }
  }, [logout]);

  // Initial authentication initialization on app mount
  useEffect(() => {
    let isMounted = true;

    async function initAuth() {
      const existingToken = getToken();
      if (!existingToken) {
        if (isMounted) {
          setUser(null);
          setTokenState(null);
          setLoading(false);
        }
        return;
      }

      try {
        const data = await api.get('/api/auth/me');
        if (isMounted && data && data.email && data.role) {
          setUser({ email: data.email, role: data.role });
          setTokenState(existingToken);
        } else if (isMounted) {
          logout();
        }
      } catch (err) {
        if (isMounted) {
          logout();
        }
      } finally {
        if (isMounted) {
          setLoading(false);
        }
      }
    }

    initAuth();

    // Listen for 401 unauthorized responses from any API call
    const unsubscribe = onUnauthorized(() => {
      if (isMounted) {
        setUser(null);
        setTokenState(null);
      }
    });

    return () => {
      isMounted = false;
      unsubscribe();
    };
  }, [logout]);

  // Authenticate user via POST /api/auth/login
  const login = useCallback(async (email, password) => {
    const data = await api.post('/api/auth/login', { email, password }, { skipAuth: true });
    if (!data || !data.token) {
      throw new Error('Authentication succeeded but no token was returned');
    }

    // Persist token in localStorage via centralized helper
    setToken(data.token);
    setTokenState(data.token);

    const authenticatedUser = {
      email: data.email,
      role: data.role,
      id: data.id,
    };
    setUser(authenticatedUser);

    return data;
  }, []);

  // Register user via POST /api/auth/register
  const register = useCallback(async (email, password, role) => {
    const data = await api.post('/api/auth/register', { email, password, role }, { skipAuth: true });
    return data;
  }, []);

  const value = {
    user,
    token,
    isAuthenticated: Boolean(user && token),
    loading,
    login,
    register,
    logout,
    refreshUser,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
}

export default AuthContext;
