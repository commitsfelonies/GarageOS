import { useState, type FormEvent } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Bell, CheckCircle2, Clock, Plus, X, XCircle } from 'lucide-react';
import { ApiClientError } from '../../api/client';
import { remindersApi } from '../../api/endpoints';
import type { ReminderStatus, ReminderType, TriggerMode } from '../../api/types';
import { ModalPortal } from '../../components/ModalPortal';

interface RemindersPanelProps {
  vehicleId: string;
  currentOdometer: number;
  distanceUnit: string;
}

function statusBadge(status: ReminderStatus): string {
  switch (status) {
    case 'DUE':
      return 'bg-[#FF4D68]/15 text-[#FF4D68]';
    case 'ACTIVE':
      return 'bg-[#FF278B]/15 text-[#FF278B]';
    case 'SNOOZED':
      return 'bg-[#FFB547]/15 text-[#FFB547]';
    case 'COMPLETED':
      return 'bg-[#FF278B]/15 text-[#FF278B]';
    case 'DISMISSED':
      return 'bg-[#171027] text-[#A6A0B5]';
  }
}

export function RemindersPanel({
  vehicleId,
  currentOdometer,
  distanceUnit,
}: RemindersPanelProps) {
  const queryClient = useQueryClient();
  const [modalOpen, setModalOpen] = useState(false);
  const [title, setTitle] = useState('');
  const [reminderType, setReminderType] = useState<ReminderType>('MAINTENANCE');
  const [triggerMode, setTriggerMode] = useState<TriggerMode>('BOTH');
  const [dueOdometer, setDueOdometer] = useState(String(currentOdometer + 5000));
  const [dueDate, setDueDate] = useState('');
  const [intervalDistance, setIntervalDistance] = useState('');
  const [intervalDays, setIntervalDays] = useState('');
  const [error, setError] = useState<string | null>(null);

  const { data: reminders = [] } = useQuery({
    queryKey: ['reminders', vehicleId],
    queryFn: () => remindersApi.listForVehicle(vehicleId),
  });

  const invalidate = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['reminders', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['upcoming-reminders'] }),
    ]);
  };

  const handleCreate = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    try {
      await remindersApi.create(vehicleId, {
        title: title.trim(),
        reminderType,
        triggerMode,
        dueOdometer:
          triggerMode === 'ODOMETER' || triggerMode === 'BOTH'
            ? Number(dueOdometer)
            : undefined,
        dueDate:
          triggerMode === 'DATE' || triggerMode === 'BOTH' ? dueDate || undefined : undefined,
        intervalDistance: intervalDistance ? Number(intervalDistance) : undefined,
        intervalDays: intervalDays ? Number(intervalDays) : undefined,
      });
      setModalOpen(false);
      setTitle('');
      await invalidate();
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to create reminder');
    }
  };

  const handleAction = async (reminderId: string, action: 'COMPLETE' | 'SNOOZE' | 'DISMISS') => {
    await remindersApi.updateStatus(reminderId, {
      action,
      snoozeDays: action === 'SNOOZE' ? 7 : undefined,
      snoozeDistance: action === 'SNOOZE' ? 500 : undefined,
    });
    await invalidate();
  };

  return (
    <section className="rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-5">
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-[#A6A0B5]">
          <Bell className="h-4 w-4 text-[#FF4D68]" />
          <h3 className="text-sm font-semibold uppercase tracking-wider">Reminders</h3>
        </div>

        <button
          type="button"
          onClick={() => {
            setDueOdometer(String(currentOdometer + 5000));
            setError(null);
            setModalOpen(true);
          }}
          className="inline-flex items-center gap-1 rounded-xl border border-[#762BFF]/40 bg-[#111426] px-2.5 py-1.5 text-xs font-medium text-[#F8F7FC] hover:border-rose-400"
        >
          <Plus className="h-3.5 w-3.5 text-[#FF4D68]" />
          Add
        </button>
      </div>

      {reminders.length === 0 ? (
        <p className="mt-3 text-xs text-[#A6A0B5]">
          No reminders configured yet. Set odometer/date intervals or add insurance/PUC records.
        </p>
      ) : (
        <ul className="mt-4 space-y-2.5">
          {reminders.map((rem) => {
            const isOpen = rem.status === 'ACTIVE' || rem.status === 'DUE' || rem.status === 'SNOOZED';
            return (
              <li
                key={rem.id}
                className="rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-3 text-xs"
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <div className="flex flex-wrap items-center gap-1.5">
                      <span className={`rounded px-1.5 py-0.5 text-[10px] font-medium ${statusBadge(rem.status)}`}>
                        {rem.status}
                      </span>
                      <span className="font-medium text-[#F8F7FC]">{rem.title}</span>
                    </div>
                    <p className="mt-1 text-[11px] text-[#A6A0B5]">
                      {rem.dueDate ? `Date: ${rem.dueDate}` : ''}
                      {rem.dueDate && rem.dueOdometer != null ? ' · ' : ''}
                      {rem.dueOdometer != null
                        ? `Odo: ${rem.dueOdometer.toLocaleString()} ${distanceUnit.toLowerCase()}`
                        : ''}
                    </p>
                    {(rem.predictedDueDateByUsage || rem.estimatedDailyKm != null) && (
                      <p className="mt-0.5 text-[11px] text-[#FF278B]">
                        {rem.predictedDueDateByUsage
                          ? `Usage ETA: ${rem.predictedDueDateByUsage}`
                          : ''}
                        {rem.predictedDueDateByUsage && rem.estimatedDailyKm != null ? ' · ' : ''}
                        {rem.estimatedDailyKm != null
                          ? `~${Number(rem.estimatedDailyKm).toFixed(1)} ${distanceUnit.toLowerCase()}/day`
                          : ''}
                      </p>
                    )}
                  </div>
                </div>

                {isOpen && (
                  <div className="mt-2.5 flex items-center gap-2 border-t border-[#762BFF]/25/80 pt-2">
                    <button
                      type="button"
                      onClick={() => handleAction(rem.id, 'COMPLETE')}
                      className="inline-flex items-center gap-1 rounded-md bg-[#FF278B]/15 px-2 py-1 text-[11px] text-[#FF278B] hover:bg-[#FF278B]/25"
                    >
                      <CheckCircle2 className="h-3 w-3" />
                      Done
                    </button>
                    <button
                      type="button"
                      onClick={() => handleAction(rem.id, 'SNOOZE')}
                      className="inline-flex items-center gap-1 rounded-md bg-[#FFB547]/15 px-2 py-1 text-[11px] text-[#FFB547] hover:bg-[#FFB547]/150/25"
                    >
                      <Clock className="h-3 w-3" />
                      Snooze
                    </button>
                    <button
                      type="button"
                      onClick={() => handleAction(rem.id, 'DISMISS')}
                      className="inline-flex items-center gap-1 rounded-md bg-[#171027] px-2 py-1 text-[11px] text-[#A6A0B5] hover:bg-slate-700"
                    >
                      <XCircle className="h-3 w-3" />
                      Dismiss
                    </button>
                  </div>
                )}
              </li>
            );
          })}
        </ul>
      )}

      {modalOpen && (
        <ModalPortal>
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#09070F]/80 p-3 backdrop-blur-sm sm:p-4">
          <div className="max-h-[90dvh] w-full max-w-md overflow-y-auto overscroll-contain rounded-2xl border border-[#762BFF]/25 bg-[#111426] p-5 shadow-2xl sm:p-6">
            <div className="mb-4 flex items-center justify-between">
              <h4 className="text-base font-semibold text-[#F8F7FC]">Create Vehicle Reminder</h4>
              <button
                type="button"
                onClick={() => setModalOpen(false)}
                className="rounded-lg p-1 text-[#A6A0B5] hover:bg-[#171027] hover:text-[#F8F7FC]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <form onSubmit={handleCreate} className="space-y-3.5">
              <div>
                <div className="mb-1.5 text-[11px] font-medium text-[#A6A0B5]">
                  Quick OEM Maintenance Presets
                </div>
                <div className="flex flex-wrap gap-1.5">
                  {[
                    { label: 'Oil Change (10k km)', title: 'Engine Oil & Filter Change', km: 10000, days: 365 },
                    { label: 'Brake Check', title: 'Brake Pads & Fluid Inspection', km: 10000, days: 180 },
                    { label: 'Coolant Flush', title: 'Coolant System Inspection / Flush', km: 20000, days: 730 },
                    { label: 'Tyre Rotation', title: 'Tyre Rotation & Wheel Alignment', km: 5000, days: 180 },
                    { label: 'Battery Check', title: '12V Battery Health & Terminal Check', km: 15000, days: 365 },
                  ].map((preset) => (
                    <button
                      key={preset.label}
                      type="button"
                      onClick={() => {
                        setTitle(preset.title);
                        setReminderType('MAINTENANCE');
                        setTriggerMode('BOTH');
                        setDueOdometer(String(currentOdometer + preset.km));
                        const targetDate = new Date();
                        targetDate.setDate(targetDate.getDate() + preset.days);
                        setDueDate(targetDate.toISOString().slice(0, 10));
                        setIntervalDistance(String(preset.km));
                        setIntervalDays(String(preset.days));
                      }}
                      className="rounded-lg border border-[#762BFF]/40 bg-[#111426] px-2 py-1 text-[11px] text-[#F8F7FC] hover:border-rose-400 hover:text-[#F8F7FC]"
                    >
                      {preset.label}
                    </button>
                  ))}
                </div>
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Reminder Title *</label>
                <input
                  required
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder="Engine Oil & Filter Change"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block text-xs text-[#A6A0B5]">Type</label>
                  <select
                    value={reminderType}
                    onChange={(e) => setReminderType(e.target.value as ReminderType)}
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  >
                    <option value="MAINTENANCE">MAINTENANCE</option>
                    <option value="INSURANCE_EXPIRY">INSURANCE_EXPIRY</option>
                    <option value="PUC_EXPIRY">PUC_EXPIRY</option>
                    <option value="REGISTRATION_EXPIRY">REGISTRATION_EXPIRY</option>
                  </select>
                </div>

                <div>
                  <label className="mb-1 block text-xs text-[#A6A0B5]">Trigger Mode</label>
                  <select
                    value={triggerMode}
                    onChange={(e) => setTriggerMode(e.target.value as TriggerMode)}
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  >
                    <option value="BOTH">BOTH</option>
                    <option value="ODOMETER">ODOMETER</option>
                    <option value="DATE">DATE</option>
                  </select>
                </div>
              </div>

              {(triggerMode === 'ODOMETER' || triggerMode === 'BOTH') && (
                <div>
                  <label className="mb-1 block text-xs text-[#A6A0B5]">
                    Due Odometer ({distanceUnit.toLowerCase()}) *
                  </label>
                  <input
                    type="number"
                    required
                    min={0}
                    value={dueOdometer}
                    onChange={(e) => setDueOdometer(e.target.value)}
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
              )}

              {(triggerMode === 'DATE' || triggerMode === 'BOTH') && (
                <div>
                  <label className="mb-1 block text-xs text-[#A6A0B5]">Due Date *</label>
                  <input
                    type="date"
                    required
                    value={dueDate}
                    onChange={(e) => setDueDate(e.target.value)}
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
              )}

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block text-xs text-[#A6A0B5]">
                    Repeat Every ({distanceUnit.toLowerCase()})
                  </label>
                  <input
                    type="number"
                    min={1}
                    value={intervalDistance}
                    onChange={(e) => setIntervalDistance(e.target.value)}
                    placeholder="10000"
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs text-[#A6A0B5]">Repeat Every (days)</label>
                  <input
                    type="number"
                    min={1}
                    value={intervalDays}
                    onChange={(e) => setIntervalDays(e.target.value)}
                    placeholder="365"
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
              </div>

              {error && (
                <div className="rounded-xl border border-[#FF4D68]/40 bg-[#FF4D68]/15 px-3 py-2 text-xs text-[#FF4D68]">
                  {error}
                </div>
              )}

              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setModalOpen(false)}
                  className="rounded-xl border border-[#762BFF]/40 px-4 py-2 text-xs text-[#A6A0B5] hover:bg-[#171027]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="rounded-xl bg-[#FF4D68]/150 px-4 py-2 text-xs font-semibold text-[#F8F7FC] hover:bg-rose-400"
                >
                  Save Reminder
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
