import { useState, type FormEvent } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Fuel, Pencil, Plus, Trash2, TrendingUp, X } from 'lucide-react';
import { ApiClientError } from '../../api/client';
import { fuelApi } from '../../api/endpoints';
import type { FuelLog, FuelTrendPoint } from '../../api/types';
import { ModalPortal } from '../../components/ModalPortal';

interface FuelPanelProps {
  vehicleId: string;
  currentOdometer: number;
  currencyCode: string;
  distanceUnit: string;
  volumeUnit: string;
}

function toLocalDateTimeInput(iso?: string): string {
  const date = iso ? new Date(iso) : new Date();
  const offsetMs = date.getTimezoneOffset() * 60_000;
  return new Date(date.getTime() - offsetMs).toISOString().slice(0, 16);
}

function EfficiencyTrendChart({
  points,
  distanceUnit,
  volumeUnit,
}: {
  points: FuelTrendPoint[];
  distanceUnit: string;
  volumeUnit: string;
}) {
  const validPoints = points.filter((p) => p.calculatedEfficiency !== null);
  if (validPoints.length === 0) {
    return (
      <div className="rounded-xl border border-dashed border-[#762BFF]/25 bg-[#09070F]/75 p-6 text-center text-xs text-[#A6A0B5]">
        Log at least two <strong>Full Tank</strong> refuels to plot your {distanceUnit}/{volumeUnit} trend.
      </div>
    );
  }

  const values = validPoints.map((p) => Number(p.calculatedEfficiency));
  const maxVal = Math.max(...values);
  const minVal = Math.min(...values);
  const range = maxVal - minVal || 1;

  return (
    <div className="rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-4">
      <div className="mb-3 flex items-center justify-between text-xs text-[#A6A0B5]">
        <span className="inline-flex items-center gap-1.5 font-medium text-[#F8F7FC]">
          <TrendingUp className="h-3.5 w-3.5 text-[#FF278B]" />
          Fuel Efficiency Trend ({distanceUnit}/{volumeUnit})
        </span>
        <span>
          Range: {minVal.toFixed(1)} – {maxVal.toFixed(1)} {distanceUnit}/{volumeUnit}
        </span>
      </div>

      <div className="flex h-36 items-end gap-2 pt-4">
        {validPoints.slice(-14).map((point) => {
          const val = Number(point.calculatedEfficiency);
          const heightPct = Math.max(18, Math.round(((val - minVal) / range) * 80 + 20));
          return (
            <div key={point.fuelLogId} className="group flex flex-1 flex-col items-center gap-1.5">
              <span className="text-[10px] font-medium text-[#FF278B] opacity-85 group-hover:opacity-100">
                {val.toFixed(1)}
              </span>
              <div className="flex h-24 w-full items-end">
                <div
                  style={{ height: `${heightPct}%` }}
                  title={`${val.toFixed(2)} ${distanceUnit}/${volumeUnit} on ${new Date(point.fueledAt).toLocaleDateString()}`}
                  className="w-full rounded-t-md bg-gradient-to-r from-[#FF278B] to-[#762BFF]/75 transition group-hover:brightness-110"
                />
              </div>
              <span className="text-[10px] text-[#A6A0B5]">
                {new Date(point.fueledAt).toLocaleDateString(undefined, {
                  month: 'short',
                  day: 'numeric',
                })}
              </span>
            </div>
          );
        })}
      </div>
    </div>
  );
}

export function FuelPanel({
  vehicleId,
  currentOdometer,
  currencyCode,
  distanceUnit,
  volumeUnit,
}: FuelPanelProps) {
  const queryClient = useQueryClient();
  const [modalOpen, setModalOpen] = useState(false);
  const [editingLog, setEditingLog] = useState<FuelLog | null>(null);

  const [odometerReading, setOdometerReading] = useState(String(currentOdometer));
  const [quantity, setQuantity] = useState('');
  const [unitPrice, setUnitPrice] = useState('');
  const [totalAmount, setTotalAmount] = useState('');
  const [isFullTank, setIsFullTank] = useState(true);
  const [fuelGrade, setFuelGrade] = useState('');
  const [stationName, setStationName] = useState('');
  const [fueledAt, setFueledAt] = useState(toLocalDateTimeInput());
  const [notes, setNotes] = useState('');
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const { data: logs = [], isLoading } = useQuery({
    queryKey: ['fuel-logs', vehicleId],
    queryFn: () => fuelApi.list(vehicleId),
  });

  const { data: trends } = useQuery({
    queryKey: ['fuel-trends', vehicleId],
    queryFn: () => fuelApi.trends(vehicleId),
  });

  const openCreateModal = () => {
    setEditingLog(null);
    setOdometerReading(String(currentOdometer));
    setQuantity('');
    setUnitPrice('');
    setTotalAmount('');
    setIsFullTank(true);
    setFuelGrade('');
    setStationName('');
    setFueledAt(toLocalDateTimeInput());
    setNotes('');
    setFormError(null);
    setModalOpen(true);
  };

  const openEditModal = (log: FuelLog) => {
    setEditingLog(log);
    setOdometerReading(String(log.odometerReading));
    setQuantity(String(log.quantity));
    setUnitPrice(String(log.unitPrice));
    setTotalAmount(String(log.totalAmount));
    setIsFullTank(log.isFullTank);
    setFuelGrade(log.fuelGrade ?? '');
    setStationName(log.stationName ?? '');
    setFueledAt(toLocalDateTimeInput(log.fueledAt));
    setNotes(log.notes ?? '');
    setFormError(null);
    setModalOpen(true);
  };

  const handleQuantityChange = (val: string) => {
    setQuantity(val);
    const q = Number(val);
    const up = Number(unitPrice);
    if (q > 0 && up > 0) {
      setTotalAmount((q * up).toFixed(2));
    }
  };

  const handleUnitPriceChange = (val: string) => {
    setUnitPrice(val);
    const q = Number(quantity);
    const up = Number(val);
    if (q > 0 && up >= 0 && val !== '') {
      setTotalAmount((q * up).toFixed(2));
    }
  };

  const handleTotalAmountChange = (val: string) => {
    setTotalAmount(val);
    const q = Number(quantity);
    const tot = Number(val);
    if (q > 0 && tot >= 0 && val !== '') {
      setUnitPrice((tot / q).toFixed(3));
    }
  };

  const invalidateAll = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['fuel-logs', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['fuel-trends', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['vehicle', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['odometer-logs', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['vehicles'] }),
    ]);
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setFormError(null);
    setSubmitting(true);

    try {
      const payload = {
        odometerReading: Number(odometerReading),
        quantity: Number(quantity),
        unitPrice: unitPrice ? Number(unitPrice) : undefined,
        totalAmount: totalAmount ? Number(totalAmount) : undefined,
        isFullTank,
        fuelGrade: fuelGrade.trim() || undefined,
        stationName: stationName.trim() || undefined,
        fueledAt: fueledAt ? new Date(fueledAt).toISOString() : undefined,
        notes: notes.trim() || undefined,
      };

      if (editingLog) {
        await fuelApi.update(vehicleId, editingLog.id, payload);
      } else {
        await fuelApi.create(vehicleId, payload);
      }

      setModalOpen(false);
      await invalidateAll();
    } catch (err) {
      setFormError(err instanceof ApiClientError ? err.message : 'Failed to save fuel log');
    } finally {
      setSubmitting(false);
    }
  };

  const handleDelete = async (logId: string) => {
    await fuelApi.delete(vehicleId, logId);
    await invalidateAll();
  };

  const unitSuffix = `${distanceUnit.toLowerCase()}/${volumeUnit}`;

  return (
    <section className="space-y-5 rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2">
          <Fuel className="h-4 w-4 text-[#FF278B]" />
          <h3 className="text-sm font-semibold uppercase tracking-wider text-[#A6A0B5]">
            Fuel Management &amp; Efficiency
          </h3>
        </div>

        <button
          type="button"
          onClick={openCreateModal}
          className="inline-flex items-center gap-1.5 rounded-xl bg-gradient-to-r from-[#FF278B] to-[#762BFF] px-3.5 py-2 text-xs font-semibold text-white transition hover:brightness-110"
        >
          <Plus className="h-3.5 w-3.5" />
          Log Fuel
        </button>
      </div>

      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-xl border border-[#762BFF]/25 bg-[#111426] p-3.5">
          <div className="text-xs text-[#A6A0B5]">Average Efficiency</div>
          <div className="mt-1 text-xl font-bold text-[#FF278B]">
            {trends?.averageEfficiency != null ? `${Number(trends.averageEfficiency).toFixed(2)} ${unitSuffix}` : '—'}
          </div>
        </div>
        <div className="rounded-xl border border-[#762BFF]/25 bg-[#111426] p-3.5">
          <div className="text-xs text-[#A6A0B5]">Latest / Best</div>
          <div className="mt-1 text-xl font-bold text-[#F8F7FC]">
            {trends?.latestEfficiency != null ? Number(trends.latestEfficiency).toFixed(1) : '—'}
            <span className="ml-1.5 text-xs font-normal text-[#A6A0B5]">
              (Best {trends?.bestEfficiency != null ? Number(trends.bestEfficiency).toFixed(1) : '—'})
            </span>
          </div>
        </div>
        <div className="rounded-xl border border-[#762BFF]/25 bg-[#111426] p-3.5">
          <div className="text-xs text-[#A6A0B5]">Total Fuel Spend</div>
          <div className="mt-1 text-xl font-bold text-[#F8F7FC]">
            {currencyCode} {trends ? Number(trends.totalFuelSpend).toLocaleString() : '0'}
          </div>
        </div>
        <div className="rounded-xl border border-[#762BFF]/25 bg-[#111426] p-3.5">
          <div className="text-xs text-[#A6A0B5]">Fuel Cost / {distanceUnit.toLowerCase()}</div>
          <div className="mt-1 text-xl font-bold text-[#FF278B]">
            {trends?.fuelCostPerKm != null
              ? `${currencyCode} ${Number(trends.fuelCostPerKm).toFixed(2)}`
              : '—'}
          </div>
        </div>
      </div>

      {trends && (
        <div className="space-y-4">
          <EfficiencyTrendChart
            points={trends.points}
            distanceUnit={distanceUnit.toLowerCase()}
            volumeUnit={volumeUnit}
          />

          {trends.anomalies && trends.anomalies.length > 0 && (
            <div className="rounded-xl border border-[#FFB547]/40 bg-[#FFB547]/15 p-3.5 text-xs text-[#FFB547]">
              <div className="font-semibold text-amber-100">
                Fuel Efficiency Anomalies Detected ({trends.anomalies.length})
              </div>
              <ul className="mt-1.5 space-y-1">
                {trends.anomalies.slice(0, 3).map((anomaly) => (
                  <li key={anomaly.fuelLogId} className="text-[#FFB547]/90">
                    {new Date(anomaly.fueledAt).toLocaleDateString()}: {anomaly.message} (
                    {Number(anomaly.efficiency).toFixed(1)} vs{' '}
                    {Number(anomaly.baselineEfficiency).toFixed(1)} {distanceUnit.toLowerCase()}/
                    {volumeUnit})
                  </li>
                ))}
              </ul>
            </div>
          )}

          {((trends.monthlyStats && trends.monthlyStats.length > 0) ||
            (trends.yearlyStats && trends.yearlyStats.length > 0)) && (
            <div className="grid gap-4 lg:grid-cols-2">
              {trends.monthlyStats && trends.monthlyStats.length > 0 && (
                <div className="rounded-xl border border-[#762BFF]/25 bg-[#111426] p-3.5">
                  <h4 className="mb-2 text-xs font-semibold uppercase tracking-wider text-[#A6A0B5]">
                    Monthly Fuel Breakdown
                  </h4>
                  <div className="space-y-1.5 text-xs">
                    {trends.monthlyStats.slice(-6).reverse().map((row) => (
                      <div
                        key={row.period}
                        className="flex items-center justify-between rounded-lg bg-[#111426] px-3 py-1.5"
                      >
                        <span className="font-medium text-[#F8F7FC]">{row.period}</span>
                        <span className="text-[#A6A0B5]">
                          {row.refuelCount} fills · {Number(row.totalQuantity).toFixed(1)} {volumeUnit} ·{' '}
                          {Number(row.totalSpend).toLocaleString()}
                        </span>
                        <span className="font-semibold text-[#FF278B]">
                          {row.averageEfficiency != null
                            ? `${Number(row.averageEfficiency).toFixed(1)} ${distanceUnit.toLowerCase()}/${volumeUnit}`
                            : '—'}
                        </span>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {trends.yearlyStats && trends.yearlyStats.length > 0 && (
                <div className="rounded-xl border border-[#762BFF]/25 bg-[#111426] p-3.5">
                  <h4 className="mb-2 text-xs font-semibold uppercase tracking-wider text-[#A6A0B5]">
                    Annual Fuel Summary
                  </h4>
                  <div className="space-y-1.5 text-xs">
                    {trends.yearlyStats.slice(-5).reverse().map((row) => (
                      <div
                        key={row.period}
                        className="flex items-center justify-between rounded-lg bg-[#111426] px-3 py-1.5"
                      >
                        <span className="font-medium text-[#F8F7FC]">{row.period}</span>
                        <span className="text-[#A6A0B5]">
                          {row.refuelCount} fills · {Number(row.totalQuantity).toFixed(1)} {volumeUnit} ·{' '}
                          {Number(row.totalSpend).toLocaleString()}
                        </span>
                        <span className="font-semibold text-[#FF278B]">
                          {row.averageEfficiency != null
                            ? `${Number(row.averageEfficiency).toFixed(1)} ${distanceUnit.toLowerCase()}/${volumeUnit}`
                            : '—'}
                        </span>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>
          )}
        </div>
      )}

      {isLoading ? (
        <p className="text-xs text-[#A6A0B5]">Loading fuel history...</p>
      ) : logs.length === 0 ? (
        <p className="text-sm text-[#A6A0B5]">
          No refuels recorded yet. Log your first full tank to establish an efficiency baseline.
        </p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-[#762BFF]/25 text-[#A6A0B5]">
              <tr>
                <th className="py-2 pr-3 font-medium">Date</th>
                <th className="py-2 pr-3 font-medium">Odometer</th>
                <th className="py-2 pr-3 font-medium">Qty</th>
                <th className="py-2 pr-3 font-medium">Total</th>
                <th className="py-2 pr-3 font-medium">Tank</th>
                <th className="py-2 pr-3 font-medium">Mileage</th>
                <th className="py-2 pr-3 font-medium">Station</th>
                <th className="py-2 text-right font-medium">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-white/10">
              {logs.map((log) => (
                <tr key={log.id} className="text-[#F8F7FC]">
                  <td className="py-2.5 pr-3 whitespace-nowrap">
                    {new Date(log.fueledAt).toLocaleDateString()}
                  </td>
                  <td className="py-2.5 pr-3 font-mono">
                    {log.odometerReading.toLocaleString()} {distanceUnit.toLowerCase()}
                  </td>
                  <td className="py-2.5 pr-3">
                    {Number(log.quantity).toFixed(2)} {volumeUnit}
                  </td>
                  <td className="py-2.5 pr-3">
                    {currencyCode} {Number(log.totalAmount).toFixed(2)}
                  </td>
                  <td className="py-2.5 pr-3">
                    <span
                      className={`rounded-md px-1.5 py-0.5 text-[10px] font-medium ${
                        log.isFullTank
                          ? 'bg-[#FF278B]/15 text-[#FF278B]'
                          : 'bg-[#FFB547]/15 text-[#FFB547]'
                      }`}
                    >
                      {log.isFullTank ? 'FULL' : 'PARTIAL'}
                    </span>
                  </td>
                  <td className="py-2.5 pr-3 font-semibold text-[#FF278B]">
                    {log.calculatedEfficiency != null
                      ? `${Number(log.calculatedEfficiency).toFixed(2)} ${unitSuffix}`
                      : '—'}
                  </td>
                  <td className="py-2.5 pr-3 text-[#A6A0B5]">{log.stationName || '—'}</td>
                  <td className="py-2.5 text-right whitespace-nowrap">
                    <button
                      type="button"
                      onClick={() => openEditModal(log)}
                      className="mr-2 text-[#A6A0B5] hover:text-[#F8F7FC]"
                      title="Edit fuel log"
                    >
                      <Pencil className="inline h-3.5 w-3.5" />
                    </button>
                    <button
                      type="button"
                      onClick={() => handleDelete(log.id)}
                      className="text-[#A6A0B5] hover:text-[#FF4D68]"
                      title="Delete fuel log"
                    >
                      <Trash2 className="inline h-3.5 w-3.5" />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {modalOpen && (
        <ModalPortal>
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#09070F]/80 p-3 backdrop-blur-sm sm:p-4">
          <div className="max-h-[90dvh] w-full max-w-lg overflow-y-auto overscroll-contain rounded-2xl border border-[#762BFF]/25 bg-[#111426] p-5 shadow-2xl sm:p-6">
            <div className="mb-4 flex items-center justify-between">
              <h4 className="text-base font-semibold text-[#F8F7FC]">
                {editingLog ? 'Edit Fuel Log' : 'Log Refuel'}
              </h4>
              <button
                type="button"
                onClick={() => setModalOpen(false)}
                className="rounded-lg p-1 text-[#A6A0B5] hover:bg-[#171027] hover:text-[#F8F7FC]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <form onSubmit={handleSubmit} className="grid gap-3.5 sm:grid-cols-2">
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Odometer ({distanceUnit.toLowerCase()}) *
                </label>
                <input
                  type="number"
                  required
                  min={0}
                  value={odometerReading}
                  onChange={(e) => setOdometerReading(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Date &amp; Time</label>
                <input
                  type="datetime-local"
                  value={fueledAt}
                  onChange={(e) => setFueledAt(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Quantity ({volumeUnit}) *</label>
                <input
                  type="number"
                  required
                  min="0.001"
                  step="0.001"
                  value={quantity}
                  onChange={(e) => handleQuantityChange(e.target.value)}
                  placeholder="32.50"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Price / {volumeUnit} ({currencyCode})
                </label>
                <input
                  type="number"
                  min="0"
                  step="0.001"
                  value={unitPrice}
                  onChange={(e) => handleUnitPriceChange(e.target.value)}
                  placeholder="104.50"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Total Amount ({currencyCode}) *
                </label>
                <input
                  type="number"
                  required
                  min="0"
                  step="0.01"
                  value={totalAmount}
                  onChange={(e) => handleTotalAmountChange(e.target.value)}
                  placeholder="3396.25"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div className="flex items-end pb-2">
                <label className="flex cursor-pointer items-center gap-2 text-xs text-[#F8F7FC]">
                  <input
                    type="checkbox"
                    checked={isFullTank}
                    onChange={(e) => setIsFullTank(e.target.checked)}
                    className="h-4 w-4 rounded border-slate-600 bg-[#111426] accent-emerald-500"
                  />
                  Full Tank Fill-up
                </label>
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Station Name</label>
                <input
                  value={stationName}
                  onChange={(e) => setStationName(e.target.value)}
                  placeholder="IndianOil / Shell"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Fuel Grade</label>
                <input
                  value={fuelGrade}
                  onChange={(e) => setFuelGrade(e.target.value)}
                  placeholder="XP95 / Regular"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div className="sm:col-span-2">
                <label className="mb-1 block text-xs text-[#A6A0B5]">Notes</label>
                <input
                  value={notes}
                  onChange={(e) => setNotes(e.target.value)}
                  placeholder="Highway trip / city commute"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              {formError && (
                <div className="sm:col-span-2 rounded-xl border border-[#FF4D68]/40 bg-[#FF4D68]/15 px-3 py-2 text-xs text-[#FF4D68]">
                  {formError}
                </div>
              )}

              <div className="sm:col-span-2 flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setModalOpen(false)}
                  className="rounded-xl border border-[#762BFF]/40 px-4 py-2 text-xs text-[#A6A0B5] hover:bg-[#171027]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={submitting}
                  className="rounded-xl bg-gradient-to-r from-[#FF278B] to-[#762BFF] px-4 py-2 text-xs font-semibold text-white hover:brightness-110 disabled:opacity-60"
                >
                  {submitting ? 'Saving...' : editingLog ? 'Update Fuel Log' : 'Save Fuel Log'}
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
