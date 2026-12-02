import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { api, isNetworkError, setUnauthorizedHandler, type User } from '../lib/api';
import { clearTokens, getRefreshToken, hasSession, setTokens } from '../lib/session';
import { AuthContext, type AuthMode, type AuthStatus, type Credentials } from './authContext';

/**
 * Session state for the whole app. The access token is held in memory and the refresh token in sessionStorage
 * (lib/session), so after a reload the first "who am I?" call (GET /users/me) gets a 401, the API client silently
 * exchanges the stored refresh token for a new access token, and the user stays signed in.
 */
export default function AuthProvider({ children }: { children: ReactNode }) {
  const [status, setStatus] = useState<AuthStatus>(() => (hasSession() ? 'loading' : 'signedOut'));
  const [user, setUser] = useState<User | null>(null);
  const [sessionExpired, setSessionExpired] = useState(false);
  const [attempt, setAttempt] = useState(0);
  const statusRef = useRef<AuthStatus>(status);
  statusRef.current = status;

  const signOut = useCallback(async () => {
    const refreshToken = getRefreshToken();
    clearTokens(); // forget the tokens first so nothing can reuse them while the server call is in flight
    statusRef.current = 'signedOut';
    setUser(null);
    setStatus('signedOut');
    try {
      await api.post('/auth/logout', { refreshToken }); // revokes this session's refresh-token family on the server
    } catch {
      /* already signed out locally; the refresh token expires on its own */
    }
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(() => {
      // A late 401 (e.g. a request that started after the user already signed out) must not show "session expired".
      if (statusRef.current !== 'signedIn') return;
      setSessionExpired(true);
      statusRef.current = 'signedOut';
      setUser(null);
      setStatus('signedOut');
    });
    return () => setUnauthorizedHandler(null);
  }, []);

  useEffect(() => {
    let alive = true;
    if (!hasSession()) {
      setStatus('signedOut'); // nothing in memory (fresh load or after sign-out): show the sign-in page
      return;
    }
    setStatus('loading');
    api
      .get<User>('/users/me')
      .then(res => {
        if (!alive) return;
        setUser(res.data);
        setStatus('signedIn');
      })
      .catch(e => {
        if (!alive) return;
        // A 401 means the stored session is no longer valid. No response, a 429 or a 5xx means the server is down or
        // busy: keep the stored refresh token and offer a retry instead of signing the user out.
        // When the refresh attempt failed transiently the API client rejects with the original 401 but keeps the tokens,
        // whereas a rejected session has already cleared them: hasSession() tells the two apart.
        const code = (e as { response?: { status?: number } })?.response?.status;
        const serverTrouble = isNetworkError(e) || code === 429 || (code !== undefined && code >= 500) || hasSession();
        setStatus(serverTrouble ? 'unreachable' : 'signedOut');
      });
    return () => {
      alive = false;
    };
  }, [attempt]);

  const signIn = useCallback(async (mode: AuthMode, creds: Credentials) => {
    const body =
      mode === 'register'
        ? { username: creds.username?.trim(), displayName: creds.displayName?.trim(), email: creds.email.trim(), password: creds.password }
        : { email: creds.email.trim(), password: creds.password };
    const res = await api.post<{ token: string; refreshToken?: string | null; user: User }>(`/auth/${mode}`, body);
    setTokens(res.data.token, res.data.refreshToken ?? null);
    setUser(res.data.user);
    setSessionExpired(false);
    setStatus('signedIn');
  }, []);

  const retry = useCallback(() => setAttempt(n => n + 1), []);
  const value = useMemo(
    () => ({ status, user, sessionExpired, signIn, signOut, updateUser: setUser, retry }),
    [status, user, sessionExpired, signIn, signOut, retry],
  );
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
