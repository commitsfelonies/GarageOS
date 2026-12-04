import { useState, type FormEvent } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Bluetooth, Cpu, Plus, Trash2, X } from 'lucide-react';
import { ApiClientError } from '../../api/client';
import { obdApi } from '../../api/endpoints';
import type { ObdAdapterType } from '../../api/types';
import { ModalPortal } from '../../components/ModalPortal';

interface ObdPanelProps {
  vehicleId: string;
  currentOdometer: number;
}

const ADAPTER_TYPES: ObdAdapterType[] = [
  'ELM327_BLE',
  'ELM327_WIFI',
  'MANUAL_SCANNER',
  'COMPANION_IMPORT',
];

export function ObdPanel({ vehicleId, currentOdometer }: ObdPanelProps) {
  const queryClient = useQueryClient();
  const [modalOpen, setModalOpen] = useState(false);
  const [adapter, setAdapter] = useState<ObdAdapterType>('MANUAL_SCANNER');
  const [rpm, setRpm] = useState('');
  const [coolantTempC, setCoolantTempC] = useState('');
  const [batteryVoltage, setBatteryVoltage] = useState('');
  const [engineLoadPct, setEngineLoadPct] = useState('');
  const [odometerKm, setOdometerKm] = useState('');
  const [dtcInput, setDtcInput] = useState('');
  const [notes, setNotes] = useState('');
  const [bleStatus, setBleStatus] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const { data: snapshots = [], isLoading } = useQuery({
    queryKey: ['obd-telemetry', vehicleId],
    queryFn: () => obdApi.listSnapshots(vehicleId),
  });

  const handleBleConnect = async () => {
    const navWithBt = navigator as Navigator & {
      bluetooth?: { requestDevice: (opts: unknown) => Promise<{ name?: string }> };
    };
    if (!navWithBt.bluetooth) {
      setBleStatus(
        'Web Bluetooth is unavailable in this browser (common on iOS Safari/Firefox). Pair via Android Chrome or log scanner/companion telemetry manually below.',
      );
      return;
    }
    try {
      const device = await navWithBt.bluetooth.requestDevice({
        acceptAllDevices: true,
        optionalServices: ['0000fff0-0000-1000-8000-00805f9b34fb', '0000ffe0-0000-1000-8000-00805f9b34fb'],
      });
      setAdapter('ELM327_BLE');
      setBleStatus(`Connected BLE adapter: ${device.name || 'ELM327 OBD Adapter'}. Enter/confirm read values below.`);
      setModalOpen(true);
    } catch (err) {
      setBleStatus(
        err instanceof Error ? `BLE selection cancelled/unavailable: ${err.message}` : 'BLE connection cancelled.',
      );
    }
  };

  const handleSave = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setSaving(true);
    try {
      const dtcCodes = dtcInput
        .split(/[,\s]+/)
        .map((s) => s.trim().toUpperCase())
        .filter(Boolean);
      await obdApi.recordSnapshot(vehicleId, {
        sourceAdapter: adapter,
        rpm: rpm ? Number(rpm) : undefined,
        coolantTempC: coolantTempC ? Number(coolantTempC) : undefined,
        batteryVoltage: batteryVoltage ? Number(batteryVoltage) : undefined,
        engineLoadPct: engineLoadPct ? Number(engineLoadPct) : undefined,
        odometerKm: odometerKm ? Number(odometerKm) : undefined,
        dtcCodes,
        notes: notes.trim() || undefined,
      });
      setModalOpen(false);
      setDtcInput('');
      setNotes('');
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['obd-telemetry', vehicleId] }),
        queryClient.invalidateQueries({ queryKey: ['vehicle', vehicleId] }),
        queryClient.invalidateQueries({ queryKey: ['odometer-logs', vehicleId] }),
      ]);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Could not record OBD telemetry');
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async (snapshotId: string) => {
    await obdApi.deleteSnapshot(vehicleId, snapshotId);
    await queryClient.invalidateQueries({ queryKey: ['obd-telemetry', vehicleId] });
  };

  const latest = snapshots[0];

  return (
    <section className="space-y-4 rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-[#A6A0B5]">
          <Cpu className="h-4 w-4 text-cyan-400" />
          <h3 className="text-sm font-semibold uppercase tracking-wider">
            OBD-II Telemetry &amp; DTC Diagnostics
          </h3>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => void handleBleConnect()}
            className="inline-flex items-center gap-1.5 rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-1.5 text-xs font-medium text-[#F8F7FC] hover:border-cyan-400"
          >
            <Bluetooth className="h-3.5 w-3.5 text-cyan-400" />
            Pair BLE Dongle
          </button>
          <button
            type="button"
            onClick={() => {
              setOdometerKm(String(currentOdometer));
              setError(null);
              setModalOpen(true);
            }}
            className="inline-flex items-center gap-1 rounded-xl bg-cyan-500 px-3 py-1.5 text-xs font-semibold text-white hover:bg-cyan-400"
          >
            <Plus className="h-3.5 w-3.5" />
            Record Scan
          </button>
        </div>
      </div>

      {bleStatus && (
        <p className="rounded-xl border border-cyan-500/30 bg-cyan-500/10 px-3 py-2 text-xs text-cyan-200">
          {bleStatus}
        </p>
      )}

      {isLoading ? (
        <p className="text-xs text-[#A6A0B5]">Loading OBD telemetry...</p>
      ) : snapshots.length === 0 ? (
        <p className="text-xs text-[#A6A0B5]">
          No OBD-II scans logged yet. Pair a BLE ELM327 dongle on supported browsers or enter trouble codes and live PIDs manually.
        </p>
      ) : (
        <div className="space-y-3">
          {latest && (
            <div className="grid gap-2 sm:grid-cols-4">
              <div className="rounded-xl border border-[#762BFF]/25 bg-[#111426] p-3">
                <div className="text-[11px] text-[#A6A0B5]">Battery Voltage</div>
                <div className="mt-0.5 text-sm font-bold text-[#F8F7FC]">
                  {latest.batteryVoltage != null ? `${latest.batteryVoltage} V` : '—'}
                </div>
              </div>
              <div className="rounded-xl border border-[#762BFF]/25 bg-[#111426] p-3">
                <div className="text-[11px] text-[#A6A0B5]">Coolant Temp</div>
                <div className="mt-0.5 text-sm font-bold text-[#F8F7FC]">
                  {latest.coolantTempC != null ? `${latest.coolantTempC} °C` : '—'}
                </div>
              </div>
              <div className="rounded-xl border border-[#762BFF]/25 bg-[#111426] p-3">
                <div className="text-[11px] text-[#A6A0B5]">Engine RPM</div>
                <div className="mt-0.5 text-sm font-bold text-[#F8F7FC]">
                  {latest.rpm != null ? latest.rpm.toLocaleString() : '—'}
                </div>
              </div>
              <div className="rounded-xl border border-[#762BFF]/25 bg-[#111426] p-3">
                <div className="text-[11px] text-[#A6A0B5]">Trouble Codes</div>
                <div className="mt-0.5 text-sm font-bold text-[#FFB547]">
                  {latest.dtcCodes.length > 0 ? latest.dtcCodes.join(', ') : 'None (Clean)'}
                </div>
              </div>
            </div>
          )}

          <div className="space-y-2">
            {snapshots.slice(0, 4).map((snap) => (
              <div
                key={snap.id}
                className="rounded-xl border border-[#762BFF]/25 bg-[#111426] p-3 text-xs"
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <span className="font-medium text-[#F8F7FC]">{snap.sourceAdapter}</span>
                    <span className="ml-2 text-[#A6A0B5]">
                      {new Date(snap.capturedAt).toLocaleString()}
                    </span>
                    {snap.notes && <p className="mt-0.5 text-[#A6A0B5]">{snap.notes}</p>}
                  </div>
                  <button
                    type="button"
                    onClick={() => void handleDelete(snap.id)}
                    aria-label="Delete OBD snapshot"
                    className="text-[#A6A0B5] hover:text-[#FF4D68]"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </div>
                {snap.decodedDtcs.length > 0 && (
                  <ul className="mt-2 space-y-1 border-t border-[#762BFF]/25 pt-2">
                    {snap.decodedDtcs.map((d) => (
                      <li key={d.code} className="text-[11px] text-[#A6A0B5]">
                        <span className="mr-1.5 rounded bg-[#FFB547]/15 px-1.5 py-0.5 font-mono font-semibold text-[#FFB547]">
                          {d.code}
                        </span>
                        <span className="font-medium text-[#F8F7FC]">{d.description}</span>
                        <span className="block text-[#A6A0B5]">{d.guidance}</span>
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            ))}
          </div>
        </div>
      )}

      {modalOpen && (
        <ModalPortal>
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-[#09070F]/80 p-3 backdrop-blur-sm sm:p-4"
          role="dialog"
          aria-modal="true"
          aria-label="Record OBD-II Telemetry"
        >
          <div className="max-h-[90dvh] w-full max-w-md overflow-y-auto overscroll-contain rounded-2xl border border-[#762BFF]/25 bg-[#111426] p-5 shadow-2xl sm:p-6">
            <div className="mb-4 flex items-center justify-between">
              <h4 className="text-base font-semibold text-[#F8F7FC]">Record OBD-II Scan</h4>
              <button
                type="button"
                onClick={() => setModalOpen(false)}
                aria-label="Close modal"
                className="rounded-lg p-1 text-[#A6A0B5] hover:bg-[#171027] hover:text-[#F8F7FC]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <form onSubmit={handleSave} className="grid grid-cols-2 gap-3 text-xs">
              <div className="col-span-2">
                <label className="mb-1 block text-[#A6A0B5]">Source Adapter</label>
                <select
                  value={adapter}
                  onChange={(e) => setAdapter(e.target.value as ObdAdapterType)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                >
                  {ADAPTER_TYPES.map((t) => (
                    <option key={t} value={t}>
                      {t}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="mb-1 block text-[#A6A0B5]">RPM</label>
                <input
                  type="number"
                  min={0}
                  value={rpm}
                  onChange={(e) => setRpm(e.target.value)}
                  placeholder="780"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-[#A6A0B5]">Coolant (°C)</label>
                <input
                  type="number"
                  value={coolantTempC}
                  onChange={(e) => setCoolantTempC(e.target.value)}
                  placeholder="90"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-[#A6A0B5]">Battery (V)</label>
                <input
                  type="number"
                  step="0.1"
                  value={batteryVoltage}
                  onChange={(e) => setBatteryVoltage(e.target.value)}
                  placeholder="12.6"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-[#A6A0B5]">Engine Load (%)</label>
                <input
                  type="number"
                  min={0}
                  max={100}
                  value={engineLoadPct}
                  onChange={(e) => setEngineLoadPct(e.target.value)}
                  placeholder="28"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-[#A6A0B5]">Odometer (km)</label>
                <input
                  type="number"
                  min={0}
                  value={odometerKm}
                  onChange={(e) => setOdometerKm(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div className="col-span-2">
                <label className="mb-1 block text-[#A6A0B5]">DTC Codes (comma-separated)</label>
                <input
                  value={dtcInput}
                  onChange={(e) => setDtcInput(e.target.value)}
                  placeholder="P0300, P0420"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 font-mono text-sm text-[#F8F7FC]"
                />
              </div>
              <div className="col-span-2">
                <label className="mb-1 block text-[#A6A0B5]">Notes</label>
                <input
                  value={notes}
                  onChange={(e) => setNotes(e.target.value)}
                  placeholder="Cold-start scan check"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              {error && <p className="col-span-2 text-[#FF4D68]">{error}</p>}
              <div className="col-span-2 flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setModalOpen(false)}
                  className="rounded-xl border border-[#762BFF]/40 px-4 py-2 text-[#A6A0B5]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={saving}
                  className="rounded-xl bg-cyan-500 px-4 py-2 font-semibold text-white"
                >
                  {saving ? 'Saving...' : 'Save Scan'}
                </button>
              </div>
            </form>
          </div>
        </div>
        </ModalPortal>
      )}
    </section>
  );
}
