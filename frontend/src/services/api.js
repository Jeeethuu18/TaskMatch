/**
 * TaskMatch API Service Foundation
 * Provides a standardized Fetch API wrapper for Spring Boot backend integration.
 * Centralizes JWT token storage and Bearer header injection.
 */

const API_BASE_URL =
  (typeof import.meta !== 'undefined' && import.meta.env?.VITE_API_BASE_URL) ||
  'http://localhost:8080';
const TOKEN_KEY = 'taskmatch_token';

// Callbacks for unauthorized (401) events
let unauthorizedListeners = [];

export function getToken() {
  if (typeof window === 'undefined') return null;
  return localStorage.getItem(TOKEN_KEY);
}

export function setToken(token) {
  if (typeof window === 'undefined') return;
  if (token) {
    localStorage.setItem(TOKEN_KEY, token);
  } else {
    localStorage.removeItem(TOKEN_KEY);
  }
}

export function clearToken() {
  if (typeof window === 'undefined') return;
  localStorage.removeItem(TOKEN_KEY);
}

export function onUnauthorized(callback) {
  unauthorizedListeners.push(callback);
  return () => {
    unauthorizedListeners = unauthorizedListeners.filter((cb) => cb !== callback);
  };
}

function notifyUnauthorized() {
  clearToken();
  unauthorizedListeners.forEach((listener) => {
    try {
      listener();
    } catch (e) {
      console.error('Error in onUnauthorized listener', e);
    }
  });
}

class ApiError extends Error {
  constructor(message, status, data = null) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.data = data;
  }
}

/**
 * Cleanly constructs an API request URL by joining baseUrl and endpoint,
 * preventing duplicate /api prefixes when baseUrl already ends with /api.
 */
export function buildApiUrl(baseUrl, endpoint) {
  const cleanBase = (baseUrl || '').replace(/\/+$/, '');
  const normalizedEndpoint = endpoint.startsWith('/') ? endpoint : `/${endpoint}`;

  if (
    cleanBase.endsWith('/api') &&
    (normalizedEndpoint === '/api' ||
      normalizedEndpoint.startsWith('/api/') ||
      normalizedEndpoint.startsWith('/api?'))
  ) {
    return `${cleanBase.slice(0, -4)}${normalizedEndpoint}`;
  }
  return `${cleanBase}${normalizedEndpoint}`;
}

async function request(endpoint, options = {}) {
  const {
    method = 'GET',
    headers = {},
    body,
    token,
    skipAuth = false,
    ...customConfig
  } = options;

  // Cleanly construct endpoint URL preventing duplicate /api prefixes
  const normalizedEndpoint = endpoint.startsWith('/') ? endpoint : `/${endpoint}`;
  const url = buildApiUrl(API_BASE_URL, normalizedEndpoint);

  const defaultHeaders = {
    Accept: 'application/json',
    ...headers,
  };

  // Attach token if available and auth is not explicitly skipped
  if (!skipAuth) {
    const authToken = token || getToken();
    if (authToken) {
      defaultHeaders['Authorization'] = `Bearer ${authToken}`;
    }
  }

  const config = {
    method,
    headers: defaultHeaders,
    ...customConfig,
  };

  if (body !== undefined && body !== null) {
    if (typeof body === 'object' && !(body instanceof FormData)) {
      defaultHeaders['Content-Type'] = 'application/json';
      config.body = JSON.stringify(body);
    } else {
      config.body = body;
    }
  }

  try {
    const response = await fetch(url, config);

    const contentType = response.headers.get('content-type');
    let responseData = null;

    if (contentType && contentType.includes('application/json')) {
      responseData = await response.json().catch(() => null);
    } else {
      const text = await response.text().catch(() => null);
      responseData = text ? { message: text } : null;
    }

    if (!response.ok) {
      // If 401 on an authenticated endpoint (exclude login endpoint where 401 is bad credentials)
      const isLoginEndpoint = normalizedEndpoint === '/api/auth/login' || normalizedEndpoint === '/auth/login';
      if (response.status === 401 && !isLoginEndpoint) {
        notifyUnauthorized();
      }

      const errorMessage =
        responseData?.message ||
        responseData?.error ||
        `Request failed with status ${response.status}: ${response.statusText}`;
      throw new ApiError(errorMessage, response.status, responseData);
    }

    return responseData;
  } catch (error) {
    if (error instanceof ApiError) {
      throw error;
    }
    throw new ApiError(error.message || 'Network request failed', 0, null);
  }
}

export const api = {
  get: (endpoint, options = {}) => request(endpoint, { ...options, method: 'GET' }),
  post: (endpoint, body, options = {}) => request(endpoint, { ...options, method: 'POST', body }),
  put: (endpoint, body, options = {}) => request(endpoint, { ...options, method: 'PUT', body }),
  patch: (endpoint, body, options = {}) => request(endpoint, { ...options, method: 'PATCH', body }),
  delete: (endpoint, options = {}) => request(endpoint, { ...options, method: 'DELETE' }),
  request,
  buildUrl: (endpoint) => buildApiUrl(API_BASE_URL, endpoint),
  getBaseUrl: () => API_BASE_URL,
  getToken,
  setToken,
  clearToken,
  onUnauthorized,
};

export { ApiError };
export default api;
