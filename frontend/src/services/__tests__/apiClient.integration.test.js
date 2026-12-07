import { describe, it, expect, vi, beforeEach } from 'vitest';
import { http, HttpResponse } from 'msw';
import api, {
  buildApiUrl,
  getToken,
  setToken,
  clearToken,
  onUnauthorized,
  ApiError,
} from '../api';
import { mswServer, API_ORIGIN, installMswLifecycle } from '../../test/mswServer';

installMswLifecycle();

describe('API client integration (real api.js + MSW network boundary)', () => {
  beforeEach(() => {
    clearToken();
    vi.clearAllMocks();
  });

  it('resolves base URL and avoids duplicate /api prefixes', () => {
    expect(api.getBaseUrl()).toBe(API_ORIGIN);
    expect(api.buildUrl('/api/jobs')).toBe(`${API_ORIGIN}/api/jobs`);
    expect(api.buildUrl('api/jobs')).toBe(`${API_ORIGIN}/api/jobs`);

    expect(buildApiUrl('http://localhost:8080/api/', '/api/jobs')).toBe(
      'http://localhost:8080/api/jobs'
    );
    expect(buildApiUrl('http://localhost:8080/api', '/api?page=0')).toBe(
      'http://localhost:8080/api?page=0'
    );
    expect(buildApiUrl('http://localhost:8080/', 'api/health')).toBe(
      'http://localhost:8080/api/health'
    );
  });

  it('attaches Authorization Bearer header when token exists and omits when absent or skipAuth is true', async () => {
    const capturedHeaders = [];

    mswServer.use(
      http.get(`${API_ORIGIN}/api/ping`, ({ request }) => {
        capturedHeaders.push({
          auth: request.headers.get('authorization'),
          accept: request.headers.get('accept'),
        });
        return HttpResponse.json({ ok: true });
      })
    );

    // 1. No token stored
    await api.get('/api/ping');
    expect(capturedHeaders[0]).toEqual({
      auth: null,
      accept: 'application/json',
    });

    // 2. Stored token attached automatically
    setToken('synthetic-jwt-sample');
    await api.get('/api/ping');
    expect(capturedHeaders[1].auth).toBe('Bearer synthetic-jwt-sample');

    // 3. Explicit token option overrides stored token
    await api.get('/api/ping', { token: 'explicit-override-jwt' });
    expect(capturedHeaders[2].auth).toBe('Bearer explicit-override-jwt');

    // 4. skipAuth suppresses Authorization header even when stored token exists
    await api.get('/api/ping', { skipAuth: true });
    expect(capturedHeaders[3].auth).toBeNull();
  });

  it('serializes JSON request bodies and handles HTTP methods and empty responses', async () => {
    let capturedRequest = null;

    mswServer.use(
      http.post(`${API_ORIGIN}/api/items`, async ({ request }) => {
        capturedRequest = {
          method: request.method,
          contentType: request.headers.get('content-type'),
          body: await request.json(),
        };
        return HttpResponse.json({ id: 101, created: true }, { status: 201 });
      }),
      http.put(`${API_ORIGIN}/api/items/101`, async ({ request }) => {
        return HttpResponse.json({ id: 101, updated: await request.json() });
      }),
      http.patch(`${API_ORIGIN}/api/items/101/read`, () => {
        return HttpResponse.json({ id: 101, read: true });
      }),
      http.delete(`${API_ORIGIN}/api/items/101`, () => {
        return new HttpResponse(null, { status: 204 });
      })
    );

    const created = await api.post('/api/items', { name: 'Vector Index', count: 3 });
    expect(capturedRequest).toEqual({
      method: 'POST',
      contentType: 'application/json',
      body: { name: 'Vector Index', count: 3 },
    });
    expect(created).toEqual({ id: 101, created: true });

    const updated = await api.put('/api/items/101', { status: 'ACTIVE' });
    expect(updated).toEqual({ id: 101, updated: { status: 'ACTIVE' } });

    const patched = await api.patch('/api/items/101/read');
    expect(patched).toEqual({ id: 101, read: true });

    const deleted = await api.delete('/api/items/101');
    expect(deleted).toBeNull();
  });

  it('preserves standardized ApiErrorResponse details, field validation errors, and correlationId', async () => {
    const backendErrorPayload = {
      timestamp: '2026-11-26T14:50:00Z',
      status: 400,
      error: 'Bad Request',
      message: 'Validation failed for request payload',
      path: '/api/jobs',
      correlationId: 'corr-9f8e7d6c',
      fieldErrors: {
        title: 'Job title must not be blank',
        employmentType: 'Invalid employment type',
      },
    };

    mswServer.use(
      http.post(`${API_ORIGIN}/api/jobs`, () => {
        return HttpResponse.json(backendErrorPayload, { status: 400 });
      })
    );

    let caughtError = null;
    try {
      await api.post('/api/jobs', { title: '' });
    } catch (err) {
      caughtError = err;
    }

    expect(caughtError).toBeInstanceOf(ApiError);
    expect(caughtError.status).toBe(400);
    expect(caughtError.message).toBe('Validation failed for request payload');
    expect(caughtError.data).toEqual(backendErrorPayload);
    expect(caughtError.data.correlationId).toBe('corr-9f8e7d6c');
    expect(caughtError.data.fieldErrors.title).toBe('Job title must not be blank');
  });

  it('triggers unauthorized listeners and clears token on non-login 401, but preserves state on /api/auth/login 401', async () => {
    const unauthorizedListener = vi.fn();
    const unsubscribe = onUnauthorized(unauthorizedListener);

    mswServer.use(
      http.post(`${API_ORIGIN}/api/auth/login`, () => {
        return HttpResponse.json({ message: 'Invalid credentials' }, { status: 401 });
      }),
      http.get(`${API_ORIGIN}/api/profile`, () => {
        return HttpResponse.json({ message: 'Token expired' }, { status: 401 });
      })
    );

    setToken('active-jwt-token');

    await expect(
      api.post('/api/auth/login', { email: 'user@example.test', password: 'wrong' }, { skipAuth: true })
    ).rejects.toMatchObject({ status: 401, message: 'Invalid credentials' });

    expect(unauthorizedListener).not.toHaveBeenCalled();
    expect(getToken()).toBe('active-jwt-token');

    await expect(api.get('/api/profile')).rejects.toMatchObject({
      status: 401,
      message: 'Token expired',
    });

    expect(unauthorizedListener).toHaveBeenCalledTimes(1);
    expect(getToken()).toBeNull();
    unsubscribe();
  });

  it('handles non-JSON text errors, malformed JSON payloads, and network errors cleanly', async () => {
    mswServer.use(
      http.get(`${API_ORIGIN}/api/text-fail`, () => {
        return HttpResponse.text('Upstream Gateway Timeout', { status: 504 });
      }),
      http.get(`${API_ORIGIN}/api/bad-json`, () => {
        return new HttpResponse('{broken-json', {
          status: 502,
          statusText: 'Bad Gateway',
          headers: { 'Content-Type': 'application/json' },
        });
      }),
      http.get(`${API_ORIGIN}/api/network-down`, () => {
        return HttpResponse.error();
      })
    );

    await expect(api.get('/api/text-fail')).rejects.toMatchObject({
      status: 504,
      message: 'Upstream Gateway Timeout',
    });

    await expect(api.get('/api/bad-json')).rejects.toMatchObject({
      status: 502,
      data: null,
    });

    await expect(api.get('/api/network-down')).rejects.toMatchObject({
      status: 0,
      data: null,
    });
  });
});
