/**
 * Thin runtime bridge for Tauri 2 Windows desktop capabilities.
 * Safely no-ops or falls back to standard browser APIs when running on the web.
 */

const ALLOWED_EXTERNAL_PROTOCOLS = new Set(['http:', 'https:']);

export function isTauriDesktop(): boolean {
  return typeof window !== 'undefined' && ('__TAURI_INTERNALS__' in window || '__TAURI__' in window);
}

/**
 * Validates that external URLs use HTTP(S) only before opening outside the WebView.
 */
export function validateExternalHttpUrl(rawUrl: string): string {
  const base = typeof window !== 'undefined' ? window.location.origin : 'http://localhost';
  const parsed = new URL(rawUrl, base);
  if (!ALLOWED_EXTERNAL_PROTOCOLS.has(parsed.protocol)) {
    throw new Error(`Blocked unsafe external URL protocol: ${parsed.protocol}`);
  }
  return parsed.toString();
}

function uint8ToBase64(bytes: Uint8Array): string {
  let binary = '';
  const chunkSize = 0x8000;
  for (let i = 0; i < bytes.length; i += chunkSize) {
    const chunk = bytes.subarray(i, i + chunkSize);
    binary += String.fromCharCode(...chunk);
  }
  return btoa(binary);
}

function base64ToUint8(encoded: string): Uint8Array<ArrayBuffer> {
  if (!encoded) return new Uint8Array(new ArrayBuffer(0));
  const binary = atob(encoded);
  const buffer = new ArrayBuffer(binary.length);
  const bytes = new Uint8Array(buffer);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

interface DesktopHttpResponsePayload {
  status: number;
  headers: Record<string, string>;
  bodyBase64: string;
}

/**
 * Executes HTTP(S) requests natively in Rust reqwest (with persistent HttpOnly cookie jar)
 * so WebView2 Private-Network-Access / CORS loopback restrictions never block desktop auth or S3.
 */
export async function desktopFetchResponse(url: string, init: RequestInit = {}): Promise<Response> {
  const safeUrl = validateExternalHttpUrl(url);
  const { invoke } = await import('@tauri-apps/api/core');

  const headerMap: Record<string, string> = {};
  if (init.headers) {
    new Headers(init.headers).forEach((value, key) => {
      headerMap[key] = value;
    });
  }

  let bodyBase64: string | null = null;
  if (init.body != null) {
    if (typeof init.body === 'string') {
      bodyBase64 = uint8ToBase64(new TextEncoder().encode(init.body));
    } else if (init.body instanceof Blob) {
      const ab = await init.body.arrayBuffer();
      bodyBase64 = uint8ToBase64(new Uint8Array(ab));
    } else if (init.body instanceof ArrayBuffer) {
      bodyBase64 = uint8ToBase64(new Uint8Array(init.body));
    } else if (ArrayBuffer.isView(init.body)) {
      bodyBase64 = uint8ToBase64(new Uint8Array(init.body.buffer, init.body.byteOffset, init.body.byteLength));
    }
  }

  const res = await invoke<DesktopHttpResponsePayload>('desktop_http_request', {
    request: {
      url: safeUrl,
      method: (init.method || 'GET').toUpperCase(),
      headers: headerMap,
      bodyBase64,
    },
  });

  const bodyBytes = base64ToUint8(res.bodyBase64);
  const responseHeaders = new Headers();
  Object.entries(res.headers).forEach(([k, v]) => {
    responseHeaders.set(k, v);
  });

  const noBodyStatus = res.status === 204 || res.status === 205 || res.status === 304;
  return new Response(noBodyStatus ? null : bodyBytes, {
    status: res.status,
    headers: responseHeaders,
  });
}

/**
 * Resolves a presigned document URL to an in-memory blob URL inside Tauri Desktop so inline
 * image/PDF previews work even when WebView2 blocks loopback S3 fetches.
 */
export async function resolveDesktopPreviewUrl(rawUrl: string): Promise<{ url: string; revoke: boolean }> {
  const safeUrl = validateExternalHttpUrl(rawUrl);
  if (!isTauriDesktop()) {
    return { url: safeUrl, revoke: false };
  }
  const response = await desktopFetchResponse(safeUrl, { method: 'GET' });
  if (!response.ok) {
    throw new Error(`Preview fetch failed with status ${response.status}`);
  }
  const blob = await response.blob();
  return { url: URL.createObjectURL(blob), revoke: true };
}

/**
 * Opens presigned S3 documents or external links via Tauri's allowlisted URL opener
 * on Windows desktop, or a standard new tab on web browsers.
 */
export async function openExternalSafeUrl(rawUrl: string): Promise<void> {
  const safeUrl = validateExternalHttpUrl(rawUrl);
  if (isTauriDesktop()) {
    const { openUrl } = await import('@tauri-apps/plugin-opener');
    await openUrl(safeUrl);
    return;
  }
  window.open(safeUrl, '_blank', 'noopener,noreferrer');
}

const sentNotificationKeys = new Set<string>();

/**
 * Sends a Windows desktop toast notification for due reminders when running inside Tauri 2.
 */
export async function notifyDesktopDueAlerts(dedupeKey: string, title: string, body: string): Promise<void> {
  if (!isTauriDesktop() || sentNotificationKeys.has(dedupeKey)) {
    return;
  }
  try {
    const notification = await import('@tauri-apps/plugin-notification');
    let granted = await notification.isPermissionGranted();
    if (!granted) {
      const permission = await notification.requestPermission();
      granted = permission === 'granted';
    }
    if (!granted) {
      return;
    }
    sentNotificationKeys.add(dedupeKey);
    notification.sendNotification({ title, body });
  } catch {
    // Notification permission denied or plugin unavailable outside desktop runtime
  }
}
