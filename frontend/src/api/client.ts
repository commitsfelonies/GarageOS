/**
 * GarageOS HTTP client.
 *
 * Security invariant:
 * - Short-lived JWT access tokens are held ONLY in module memory.
 * - Never persist access tokens in localStorage or sessionStorage.
 * - Refresh tokens are managed exclusively via HttpOnly, SameSite=Strict cookies
 *   transmitted automatically when credentials: 'include' is enabled.
 */

import { desktopFetchResponse, isTauriDesktop } from '../desktop/tauriBridge';

const DESKTOP_BACKEND_URL_KEY = 'garageos.desktop.backend_url';
export const DEFAULT_DESKTOP_BACKEND_URL = 'http://localhost:8080';

async function transportFetch(url: string, init: RequestInit = {}): Promise<Response> {
  if (isTauriDesktop()) {
    return desktopFetchResponse(url, init);
  }
  return fetch(url, init);
}

let inMemoryAccessToken: string | null = null;
let refreshInFlight: Promise<string | null> | null = null;

export function setAccessToken(token: string | null): void {
  inMemoryAccessToken = token;
}

export function getAccessToken(): string | null {
  return inMemoryAccessToken;
}

export function clearAccessToken(): void {
  inMemoryAccessToken = null;
}

export function normalizeBackendBaseUrl(rawUrl: string): string {
  const trimmed = rawUrl.trim().replace(/\/+$/, '');
  if (!trimmed) {
    return '';
  }
  const parsed = new URL(trimmed);
  if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
    throw new Error('Backend URL must start with http:// or https://');
  }
  return `${parsed.protocol}//${parsed.host}`;
}

export function getApiBaseUrl(): string {
  const envBase = import.meta.env.VITE_API_BASE_URL as string | undefined;
  if (envBase && envBase.trim()) {
    try {
      return normalizeBackendBaseUrl(envBase);
    } catch {
      return '';
    }
  }
  if (isTauriDesktop() && typeof window !== 'undefined') {
    const saved = window.localStorage.getItem(DESKTOP_BACKEND_URL_KEY);
    if (saved) {
      try {
        return normalizeBackendBaseUrl(saved);
      } catch {
        return DEFAULT_DESKTOP_BACKEND_URL;
      }
    }
    return DEFAULT_DESKTOP_BACKEND_URL;
  }
  return '';
}

export function setDesktopBackendUrl(rawUrl: string): string {
  const normalized = normalizeBackendBaseUrl(rawUrl);
  if (!normalized) {
    throw new Error('Enter a valid backend URL such as http://localhost:8080');
  }
  if (typeof window !== 'undefined') {
    window.localStorage.setItem(DESKTOP_BACKEND_URL_KEY, normalized);
  }
  return normalized;
}

export function resetDesktopBackendUrl(): string {
  if (typeof window !== 'undefined') {
    window.localStorage.removeItem(DESKTOP_BACKEND_URL_KEY);
  }
  return DEFAULT_DESKTOP_BACKEND_URL;
}

export function resolveApiUrl(path: string): string {
  if (/^https?:\/\//i.test(path)) {
    return path;
  }
  const base = getApiBaseUrl();
  if (!base) {
    return path;
  }
  return `${base}${path.startsWith('/') ? path : `/${path}`}`;
}

export interface ApiErrorPayload {
  title?: string;
  status?: number;
  detail?: string;
  errors?: Record<string, string>;
}

export class ApiClientError extends Error {
  readonly status: number;
  readonly payload?: ApiErrorPayload;

  constructor(message: string, status: number, payload?: ApiErrorPayload) {
    super(message);
    this.name = 'ApiClientError';
    this.status = status;
    this.payload = payload;
  }
}

function createNetworkUnavailableError(): ApiClientError {
  const target = getApiBaseUrl() || window.location.origin;
  return new ApiClientError(
    `Cannot reach GarageOS backend at ${target}. Make sure the Spring Boot backend (Docker Compose or local server) is running.`,
    0,
  );
}

export async function checkBackendHealth(timeoutMs = 3500): Promise<{
  ok: boolean;
  targetUrl: string;
  message?: string;
}> {
  const targetUrl = getApiBaseUrl() || window.location.origin;
  const controller = new AbortController();
  const timer = window.setTimeout(() => controller.abort(), timeoutMs);
  try {
    const res = await transportFetch(resolveApiUrl('/api/v1/health'), {
      method: 'GET',
      credentials: 'include',
      signal: controller.signal,
    });
    if (!res.ok) {
      return {
        ok: false,
        targetUrl,
        message: `Backend responded with HTTP ${res.status}`,
      };
    }
    return { ok: true, targetUrl };
  } catch {
    return {
      ok: false,
      targetUrl,
      message: `Backend unreachable at ${targetUrl}`,
    };
  } finally {
    window.clearTimeout(timer);
  }
}

async function refreshAccessToken(): Promise<string | null> {
  if (refreshInFlight) {
    return refreshInFlight;
  }

  refreshInFlight = (async () => {
    try {
      const response = await transportFetch(resolveApiUrl('/api/v1/auth/refresh'), {
        method: 'POST',
        credentials: 'include',
        headers: { 'Content-Type': 'application/json' },
      });

      if (!response.ok) {
        clearAccessToken();
        return null;
      }

      const data = (await response.json()) as { accessToken?: string };
      const nextToken = data.accessToken ?? null;
      setAccessToken(nextToken);
      return nextToken;
    } catch {
      clearAccessToken();
      return null;
    } finally {
      refreshInFlight = null;
    }
  })();

  return refreshInFlight;
}

export async function apiRequest<T>(
  path: string,
  options: RequestInit = {},
  retryOnUnauthorized = true,
): Promise<T> {
  const headers = new Headers(options.headers);
  if (!headers.has('Content-Type') && options.body) {
    headers.set('Content-Type', 'application/json');
  }
  if (inMemoryAccessToken) {
    headers.set('Authorization', `Bearer ${inMemoryAccessToken}`);
  }

  let response: Response;
  try {
    response = await transportFetch(resolveApiUrl(path), {
      ...options,
      headers,
      credentials: 'include',
    });
  } catch {
    throw createNetworkUnavailableError();
  }

  if (response.status === 401 && retryOnUnauthorized) {
    const refreshed = await refreshAccessToken();
    if (refreshed) {
      return apiRequest<T>(path, options, false);
    }
  }

  if (!response.ok) {
    let payload: ApiErrorPayload | undefined;
    let rawText = '';
    try {
      rawText = (await response.text()).trim();
      payload = rawText ? (JSON.parse(rawText) as ApiErrorPayload) : undefined;
    } catch {
      payload = undefined;
    }
    throw new ApiClientError(
      payload?.detail ??
        (rawText && !rawText.startsWith('<') ? rawText : `Request failed with status ${response.status}`),
      response.status,
      payload,
    );
  }

  if (response.status === 204) {
    return undefined as T;
  }

  return (await response.json()) as T;
}

export async function downloadAuthorizedBlob(path: string, filename: string): Promise<void> {
  const headers = new Headers();
  if (inMemoryAccessToken) {
    headers.set('Authorization', `Bearer ${inMemoryAccessToken}`);
  }

  let response: Response;
  try {
    response = await transportFetch(resolveApiUrl(path), {
      headers,
      credentials: 'include',
    });
  } catch {
    throw createNetworkUnavailableError();
  }

  if (response.status === 401) {
    const refreshed = await refreshAccessToken();
    if (refreshed) {
      headers.set('Authorization', `Bearer ${refreshed}`);
      response = await transportFetch(resolveApiUrl(path), {
        headers,
        credentials: 'include',
      });
    }
  }

  if (!response.ok) {
    throw new ApiClientError(`Download failed with status ${response.status}`, response.status);
  }

  const blob = await response.blob();
  const objectUrl = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = objectUrl;
  link.download = filename;
  link.click();
  URL.revokeObjectURL(objectUrl);
}

export async function uploadPresignedFile(uploadUrl: string, file: File): Promise<Response> {
  const contentType = file.type || 'application/octet-stream';
  return transportFetch(uploadUrl, {
    method: 'PUT',
    headers: { 'Content-Type': contentType },
    body: file,
  });
}
