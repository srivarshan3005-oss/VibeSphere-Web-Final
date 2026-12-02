import { AxiosError } from 'axios';
import { describe, expect, it, vi } from 'vitest';
import { api, getErrorMessage, isNetworkError, setUnauthorizedHandler } from './api';
import { fail, mockApi, ok } from '../test/helpers';
import { clearTokens, getAccessToken, getRefreshToken, setTokens } from './session';

describe('api client', () => {
  it('uses bearer tokens, not cookies', () => {
    expect(api.defaults.withCredentials).toBeFalsy();
  });

  it('attaches the in-memory access token to API calls but not to login/register/refresh', async () => {
    setTokens('acc-1', 'ref-1');
    const seen: Record<string, string | undefined> = {};
    mockApi({
      'GET /posts': ({ config }) => ((seen.posts = config.headers.get('Authorization') as string | undefined), ok([])),
      'POST /auth/login': ({ config }) => ((seen.login = config.headers.get('Authorization') as string | undefined), ok({ token: 'x', user: {} })),
    });
    await api.get('/posts');
    await api.post('/auth/login', { email: 'a@b.co', password: 'x' });
    expect(seen.posts).toBe('Bearer acc-1');
    expect(seen.login).toBeUndefined();
  });

  it('never sends the token to a third-party absolute URL', async () => {
    setTokens('acc-1', 'ref-1');
    let auth: unknown = 'unset';
    mockApi({ 'GET https://evil.example/pic.jpg': ({ config }) => ((auth = config.headers.get('Authorization')), ok('x')) });
    await api.get('https://evil.example/pic.jpg');
    expect(auth).toBeFalsy();
  });

  it('keeps the access token out of browser storage and the refresh token only in sessionStorage', async () => {
    mockApi({ 'POST /auth/login': () => ok({ token: 'secret-jwt', refreshToken: 'secret-refresh', user: { id: 1 } }) });
    const res = await api.post<{ token: string; refreshToken: string }>('/auth/login', { email: 'a@b.co', password: 'x' });
    setTokens(res.data.token, res.data.refreshToken);
    expect(JSON.stringify({ ...localStorage })).not.toContain('secret');
    expect(JSON.stringify({ ...sessionStorage })).not.toContain('secret-jwt');
    expect(sessionStorage.getItem('vs_rt')).toBe('secret-refresh');
    clearTokens();
    expect(sessionStorage.getItem('vs_rt')).toBeNull();
  });

  it('signs out on a 401 from a normal endpoint but not from /auth/*', async () => {
    const handler = vi.fn();
    setUnauthorizedHandler(handler);
    mockApi({ 'GET /posts': () => fail(401, 'expired'), 'POST /auth/login': () => fail(401, 'Invalid email or password') });
    await expect(api.get('/posts')).rejects.toBeInstanceOf(AxiosError);
    expect(handler).toHaveBeenCalledTimes(1);
    await expect(api.post('/auth/login', {})).rejects.toBeInstanceOf(AxiosError);
    expect(handler).toHaveBeenCalledTimes(1);
    setUnauthorizedHandler(null);
  });
});

describe('token refresh', () => {
  it('refreshes once for parallel 401s, retries them with the new token and rotates the refresh token', async () => {
    setTokens('old-access', 'old-refresh');
    let refreshCalls = 0;
    const calls = mockApi({
      'POST /auth/refresh': ({ data }) => {
        refreshCalls++;
        expect(data).toEqual({ refreshToken: 'old-refresh' });
        return ok({ token: 'new-access', refreshToken: 'new-refresh', user: {} });
      },
      'GET /a': ({ config }) => (config.headers.get('Authorization') === 'Bearer new-access' ? ok('A') : fail(401, 'expired')),
      'GET /b': ({ config }) => (config.headers.get('Authorization') === 'Bearer new-access' ? ok('B') : fail(401, 'expired')),
    });
    const [a, b] = await Promise.all([api.get('/a'), api.get('/b')]);
    expect([a.data, b.data]).toEqual(['A', 'B']);
    expect(refreshCalls).toBe(1);
    expect(calls.filter(c => c.url === '/auth/refresh')).toHaveLength(1);
    expect(getAccessToken()).toBe('new-access');
    expect(getRefreshToken()).toBe('new-refresh');
  });

  it('signs out and clears memory when the refresh token is rejected', async () => {
    setTokens('old-access', 'stolen-or-expired');
    const handler = vi.fn();
    setUnauthorizedHandler(handler);
    mockApi({ 'GET /a': () => fail(401, 'expired'), 'POST /auth/refresh': () => fail(401, 'Session expired') });
    await expect(api.get('/a')).rejects.toBeInstanceOf(AxiosError);
    expect(handler).toHaveBeenCalledTimes(1);
    expect(getAccessToken()).toBeNull();
    expect(getRefreshToken()).toBeNull();
    setUnauthorizedHandler(null);
  });

  it('keeps the session when the refresh fails only because the network is down', async () => {
    setTokens('old-access', 'ref');
    const handler = vi.fn();
    setUnauthorizedHandler(handler);
    mockApi({ 'GET /a': () => fail(401, 'expired'), 'POST /auth/refresh': () => ({ network: true }) });
    await expect(api.get('/a')).rejects.toBeInstanceOf(AxiosError);
    expect(handler).not.toHaveBeenCalled();
    expect(getRefreshToken()).toBe('ref');
    setUnauthorizedHandler(null);
  });

  it('does not loop: a request that still gets 401 after a refresh is not retried again', async () => {
    setTokens('a', 'r');
    let refreshes = 0;
    mockApi({ 'GET /a': () => fail(401, 'nope'), 'POST /auth/refresh': () => ((refreshes++), ok({ token: 'b', refreshToken: 'r2', user: {} })) });
    await expect(api.get('/a')).rejects.toBeInstanceOf(AxiosError);
    expect(refreshes).toBe(1);
    clearTokens();
  });
});

describe('getErrorMessage', () => {
  it('prefers field errors, then the server message', async () => {
    mockApi({ 'GET /a': () => ({ status: 400, data: { message: 'Validation failed', fieldErrors: { email: 'must be a well-formed email address' } } }), 'GET /b': () => fail(409, 'Email is already registered') });
    expect(getErrorMessage(await api.get('/a').catch(e => e))).toBe('must be a well-formed email address');
    expect(getErrorMessage(await api.get('/b').catch(e => e))).toBe('Email is already registered');
  });
  it('explains a network failure and falls back otherwise', async () => {
    mockApi({ 'GET /a': () => ({ network: true }) });
    const e = await api.get('/a').catch(err => err);
    expect(isNetworkError(e)).toBe(true);
    expect(getErrorMessage(e)).toMatch(/cannot reach the server/i);
    expect(getErrorMessage(new Error('x'), 'Fallback')).toBe('Fallback');
  });
});
