import '@testing-library/jest-dom/vitest';
import { cleanup, configure } from '@testing-library/react';
import { afterEach } from 'vitest';
import { clearTokens } from '../lib/session';

// Default 1s is too tight when CI/loaded machines render slowly; this was the cause of an intermittent
// failure in worlds.test.tsx (reproduced under CPU contention). Tests that need failure fast use explicit timeouts.
configure({ asyncUtilTimeout: 5000 });

/**
 * Node 25+ ships its own experimental Web Storage globals. Without --localstorage-file, `localStorage` is undefined and
 * shadows jsdom's, which crashed every test that calls localStorage.clear(). If a storage global is not usable, replace
 * it with the one from the jsdom window (or, failing that, a small in-memory Storage).
 */
function ensureStorage(name: 'localStorage' | 'sessionStorage'): void {
  const g = globalThis as unknown as Record<string, unknown>;
  const usable = (s: unknown): s is Storage => {
    try {
      return !!s && typeof (s as Storage).clear === 'function' && typeof (s as Storage).getItem === 'function';
    } catch {
      return false;
    }
  };
  let current: unknown;
  try {
    current = g[name];
  } catch {
    current = undefined;
  }
  if (usable(current)) return;
  let replacement: unknown;
  try {
    replacement = (g.jsdom as { window?: Record<string, unknown> } | undefined)?.window?.[name];
  } catch {
    replacement = undefined;
  }
  if (!usable(replacement)) {
    const data = new Map<string, string>();
    replacement = {
      get length() {
        return data.size;
      },
      clear: () => data.clear(),
      getItem: (k: string) => (data.has(k) ? (data.get(k) as string) : null),
      key: (i: number) => Array.from(data.keys())[i] ?? null,
      removeItem: (k: string) => void data.delete(k),
      setItem: (k: string, v: string) => void data.set(k, String(v)),
    } as Storage;
  }
  for (const target of [globalThis, typeof window !== 'undefined' ? window : undefined]) {
    if (target) Object.defineProperty(target, name, { value: replacement, configurable: true, writable: true });
  }
}
ensureStorage('localStorage');
ensureStorage('sessionStorage');

afterEach(() => {
  cleanup();
  clearTokens(); // tokens are module-level state: never leak a session between tests
});

// jsdom has no <dialog> modal support; emulate the parts the app relies on.
if (typeof HTMLDialogElement !== 'undefined' && !HTMLDialogElement.prototype.showModal) {
  HTMLDialogElement.prototype.showModal = function showModal(this: HTMLDialogElement) {
    this.setAttribute('open', '');
  };
  HTMLDialogElement.prototype.close = function close(this: HTMLDialogElement) {
    this.removeAttribute('open');
    this.dispatchEvent(new Event('close'));
  };
}

if (!window.matchMedia) {
  window.matchMedia = (query: string) =>
    ({
      matches: false,
      media: query,
      onchange: null,
      addEventListener: () => {},
      removeEventListener: () => {},
      addListener: () => {},
      removeListener: () => {},
      dispatchEvent: () => false,
    }) as MediaQueryList;
}

if (!URL.createObjectURL) {
  URL.createObjectURL = () => 'blob:test';
  URL.revokeObjectURL = () => {};
}
