import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { RefreshCw, Server, Settings2, Wifi, WifiOff } from 'lucide-react';
import {
  checkBackendHealth,
  getApiBaseUrl,
  resetDesktopBackendUrl,
  setDesktopBackendUrl,
} from '../api/client';
import { isTauriDesktop } from './tauriBridge';

export function BackendConnectionBar({ compact = false }: { compact?: boolean }) {
  const inDesktop = isTauriDesktop();
  const [status, setStatus] = useState<'checking' | 'online' | 'offline'>('checking');
  const [targetUrl, setTargetUrl] = useState(() => getApiBaseUrl() || window.location.origin);
  const [editing, setEditing] = useState(false);
  const [urlInput, setUrlInput] = useState(() => getApiBaseUrl() || 'http://localhost:8080');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const probe = useCallback(async () => {
    setStatus('checking');
    const result = await checkBackendHealth();
    setTargetUrl(result.targetUrl);
    if (result.ok) {
      setStatus('online');
      setErrorMsg(null);
    } else {
      setStatus('offline');
      setErrorMsg(result.message ?? 'Backend unreachable');
    }
  }, []);

  useEffect(() => {
    void probe();
  }, [probe]);

  // On standard web browsers, stay invisible when healthy so the web UI stays unchanged.
  if (!inDesktop && status !== 'offline') {
    return null;
  }

  const handleSave = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    try {
      const normalized = setDesktopBackendUrl(urlInput);
      setUrlInput(normalized);
      setEditing(false);
      await probe();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Invalid backend URL');
    }
  };

  const handleReset = async () => {
    const def = resetDesktopBackendUrl();
    setUrlInput(def);
    setEditing(false);
    await probe();
  };

  return (
    <div
      className={`rounded-xl border text-xs backdrop-blur-md ${
        status === 'offline'
          ? 'border-[#FF4D68]/45 bg-[#FF4D68]/12 text-[#F8F7FC]'
          : 'border-[#762BFF]/30 bg-[#111426]/85 text-[#A6A0B5]'
      } ${compact ? 'px-3 py-2' : 'px-3.5 py-2.5'}`}
    >
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex min-w-0 items-center gap-2">
          {status === 'online' ? (
            <Wifi className="h-3.5 w-3.5 shrink-0 text-[#42D99A]" />
          ) : status === 'offline' ? (
            <WifiOff className="h-3.5 w-3.5 shrink-0 text-[#FF4D68]" />
          ) : (
            <Server className="h-3.5 w-3.5 shrink-0 text-[#35D9E8]" />
          )}
          <span className="truncate">
            {status === 'online' && (
              <>
                Desktop connected to <strong className="text-[#F8F7FC]">{targetUrl}</strong>
              </>
            )}
            {status === 'checking' && <>Checking backend at {targetUrl}...</>}
            {status === 'offline' && (
              <>
                <strong className="text-[#FF4D68]">Backend unavailable:</strong> {errorMsg}. Start Docker
                Compose (<code className="text-[#FFB17A]">infra/docker-compose.yml</code>) or update URL.
              </>
            )}
          </span>
        </div>

        <div className="flex shrink-0 items-center gap-1.5">
          <button
            type="button"
            onClick={() => void probe()}
            className="inline-flex items-center gap-1 rounded-lg border border-white/10 bg-[#171027] px-2 py-1 text-[11px] font-medium text-[#F8F7FC] hover:border-[#35D9E8]/50"
          >
            <RefreshCw className={`h-3 w-3 ${status === 'checking' ? 'animate-spin' : ''}`} />
            Retry
          </button>
          {inDesktop && (
            <button
              type="button"
              onClick={() => setEditing((v) => !v)}
              className="inline-flex items-center gap-1 rounded-lg border border-white/10 bg-[#171027] px-2 py-1 text-[11px] font-medium text-[#F8F7FC] hover:border-[#FF278B]/50"
            >
              <Settings2 className="h-3 w-3 text-[#FF278B]" />
              {editing ? 'Close' : 'Server URL'}
            </button>
          )}
        </div>
      </div>

      {editing && inDesktop && (
        <form onSubmit={handleSave} className="mt-2.5 flex flex-wrap items-center gap-2 border-t border-white/10 pt-2.5">
          <input
            type="url"
            required
            value={urlInput}
            onChange={(e) => setUrlInput(e.target.value)}
            placeholder="http://localhost:8080"
            className="min-w-48 flex-1 rounded-lg border border-[#762BFF]/40 bg-[#09070F] px-2.5 py-1.5 text-xs text-[#F8F7FC] focus:border-[#FF278B] focus:outline-none"
          />
          <button
            type="submit"
            className="rounded-lg px-3 py-1.5 text-[11px] font-semibold vc-btn-primary"
          >
            Save &amp; Test
          </button>
          <button
            type="button"
            onClick={() => void handleReset()}
            className="rounded-lg border border-white/15 bg-[#171027] px-2.5 py-1.5 text-[11px] text-[#A6A0B5] hover:text-[#F8F7FC]"
          >
            Reset Default
          </button>
        </form>
      )}
    </div>
  );
}
