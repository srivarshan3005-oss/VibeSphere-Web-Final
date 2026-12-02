/**
 * Session tokens.
 *
 * - The short-lived ACCESS token lives only in this module's memory (never in any browser storage).
 * - The rotating REFRESH token is also kept in sessionStorage so a page reload can silently obtain a new access token
 *   instead of signing the user out. sessionStorage is per-tab and is cleared when the tab closes, so tabs never share
 *   (and never race to rotate) the same refresh token, and nothing outlives the browsing session.
 *
 * Trade-off (see docs/MILESTONE_1.md): script running on the page (XSS) could read the refresh token. Rotation, reuse
 * detection, the 30-day family cap and server-side revocation on sign-out limit what a stolen token is worth.
 */
const REFRESH_KEY = 'vs_rt';

let accessToken: string | null = null;
let refreshToken: string | null = null;

function readStored(): string | null {
  try {
    return window.sessionStorage.getItem(REFRESH_KEY);
  } catch {
    return null; // storage blocked (private mode / policy): fall back to a memory-only session
  }
}
function writeStored(value: string | null): void {
  try {
    if (value) window.sessionStorage.setItem(REFRESH_KEY, value);
    else window.sessionStorage.removeItem(REFRESH_KEY);
  } catch {
    /* memory-only session */
  }
}

/** Re-reads the persisted refresh token (what a page reload does). The access token is never persisted. */
export function loadPersistedSession(): void {
  accessToken = null;
  refreshToken = readStored();
}
loadPersistedSession();

export function getAccessToken(): string | null {
  return accessToken;
}
export function getRefreshToken(): string | null {
  return refreshToken;
}
export function setTokens(access: string | null, refresh: string | null): void {
  accessToken = access;
  refreshToken = refresh;
  writeStored(refresh);
}
export function clearTokens(): void {
  accessToken = null;
  refreshToken = null;
  writeStored(null);
}
export function hasSession(): boolean {
  return accessToken !== null || refreshToken !== null;
}
