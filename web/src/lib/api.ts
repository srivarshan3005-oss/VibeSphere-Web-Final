import axios, { type InternalAxiosRequestConfig } from 'axios';
import { API_BASE_URL, API_ORIGIN } from './config';
import { clearTokens, getAccessToken, getRefreshToken, setTokens } from './session';

export type User = {
  id: number;
  username: string;
  displayName: string;
  email?: string;
  bio?: string | null;
  avatarUrl?: string | null;
  createdAt?: string;
};
export type PublicUser = { id: number; username: string; displayName: string; bio?: string | null; avatarUrl?: string | null };
export type Profile = PublicUser & {
  createdAt: string;
  postsCount: number;
  followersCount: number;
  followingCount: number;
  followedByMe: boolean;
  isMe: boolean;
};
export type Post = {
  id: number;
  userId: number;
  username: string;
  displayName: string;
  avatarUrl?: string | null;
  caption: string;
  mediaUrl: string;
  mediaType: string;
  visibility: string;
  createdAt: string;
  likesCount: number;
  commentsCount: number;
  likedByMe: boolean;
};
export type PostComment = {
  id: number;
  postId: number;
  parentId: number | null;
  userId: number;
  username: string;
  displayName: string;
  avatarUrl?: string | null;
  body: string;
  createdAt: string;
};
export type Story = {
  id: number;
  userId: number;
  username: string;
  displayName: string;
  caption?: string | null;
  mediaUrl: string;
  createdAt: string;
  expiresAt: string;
};

/**
 * Authentication uses a short-lived bearer access token held in memory (see ./session) plus a rotating refresh token.
 * The token is attached only to requests that go to OUR API, never to third-party absolute URLs.
 * No cookies are used (`withCredentials` is off), so this works from a different site such as GitHub Pages.
 */
export const api = axios.create({
  baseURL: API_BASE_URL,
  timeout: 12000,
});

/** Endpoints that must not carry (or trigger a refresh for) a bearer token. */
const TOKEN_FREE_PATHS = ['/auth/login', '/auth/register', '/auth/refresh'];

function isOwnApi(url: string): boolean {
  return !/^https?:\/\//i.test(url) || url.startsWith(API_ORIGIN);
}

api.interceptors.request.use(config => {
  const token = getAccessToken();
  const url = String(config.url ?? '');
  if (token && isOwnApi(url) && !TOKEN_FREE_PATHS.some(p => url.startsWith(p))) {
    config.headers.set('Authorization', `Bearer ${token}`);
  }
  return config;
});

let unauthorizedHandler: (() => void) | null = null;
/** AuthContext registers a callback so an expired/invalid session signs the user out everywhere. */
export function setUnauthorizedHandler(fn: (() => void) | null) {
  unauthorizedHandler = fn;
}

type RefreshOutcome = 'ok' | 'rejected' | 'transient';
type AuthTokens = { token: string; refreshToken?: string | null };
type Retryable = InternalAxiosRequestConfig & { _retried?: boolean };

async function doRefresh(): Promise<RefreshOutcome> {
  const rt = getRefreshToken();
  if (!rt) return 'rejected';
  try {
    const res = await api.post<AuthTokens>('/auth/refresh', { refreshToken: rt });
    setTokens(res.data.token, res.data.refreshToken ?? null);
    return 'ok';
  } catch (e) {
    const status = (e as { response?: { status?: number } })?.response?.status;
    // Offline, rate-limited or server trouble: keep the session and let the caller retry later.
    return !status || status === 429 || status >= 500 ? 'transient' : 'rejected';
  }
}

let inflightRefresh: Promise<RefreshOutcome> | null = null;
/** Single-flight: parallel 401s share ONE refresh call (a rotated token can only be used once). */
function refreshOnce(): Promise<RefreshOutcome> {
  if (!inflightRefresh) {
    inflightRefresh = doRefresh().finally(() => {
      inflightRefresh = null;
    });
  }
  return inflightRefresh;
}

api.interceptors.response.use(
  res => res,
  async error => {
    const config = error?.config as Retryable | undefined;
    const url = String(config?.url ?? '');
    // A 401 on /auth/* just means "wrong password"; anywhere else it means the access token is no longer valid.
    if (error?.response?.status === 401 && config && !url.startsWith('/auth/')) {
      if (!config._retried && getRefreshToken()) {
        config._retried = true;
        const outcome = await refreshOnce();
        if (outcome === 'ok') return api.request(config);
        if (outcome === 'transient') return Promise.reject(error);
      }
      clearTokens();
      unauthorizedHandler?.();
    }
    return Promise.reject(error);
  },
);

export function isNetworkError(e: unknown): boolean {
  return axios.isAxiosError(e) && !e.response;
}

export function getErrorMessage(e: unknown, fallback = 'Something went wrong. Please try again.'): string {
  const data = (e as { response?: { data?: { message?: string; fieldErrors?: Record<string, string> } } })?.response?.data;
  const fieldErrors = data?.fieldErrors ? Object.values(data.fieldErrors) : [];
  if (fieldErrors.length > 0) return fieldErrors[0];
  if (data?.message) return data.message;
  if (isNetworkError(e)) return 'Cannot reach the server. Check your connection and that the API is running.';
  return fallback;
}

export async function uploadImage(file: File): Promise<string> {
  const form = new FormData();
  form.append('file', file);
  const res = await api.post<{ url: string }>('/uploads', form, { timeout: 30000 });
  return res.data.url;
}
