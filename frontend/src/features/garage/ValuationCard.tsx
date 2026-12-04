import { useState, type FormEvent } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus, TrendingDown, X } from 'lucide-react';
import { ApiClientError } from '../../api/client';
import { vehiclesApi } from '../../api/endpoints';
import type { ValuationSource } from '../../api/types';
import { ModalPortal } from '../../components/ModalPortal';

interface ValuationCardProps {
  vehicleId: string;
  currencyCode: string;
}

export function ValuationCard({ vehicleId, currencyCode }: ValuationCardProps) {
  const queryClient = useQueryClient();
  const [modalOpen, setModalOpen] = useState(false);
  const [estimatedValue, setEstimatedValue] = useState('');
  const [valuationDate, setValuationDate] = useState(new Date().toISOString().slice(0, 10));
  const [valuationSource, setValuationSource] = useState<ValuationSource>('USER_ESTIMATED');
  const [providerName, setProviderName] = useState('');
  const [notes, setNotes] = useState('');
  const [error, setError] = useState<string | null>(null);

  const { data: summary } = useQuery({
    queryKey: ['vehicle-valuations', vehicleId],
    queryFn: () => vehiclesApi.getValuations(vehicleId),
  });

  const handleSave = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    try {
      await vehiclesApi.recordValuation(vehicleId, {
        estimatedValue: Number(estimatedValue),
        valuationDate,
        valuationSource,
        providerName: providerName.trim() || undefined,
        notes: notes.trim() || undefined,
      });
      setModalOpen(false);
      setEstimatedValue('');
      setNotes('');
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['vehicle-valuations', vehicleId] }),
        queryClient.invalidateQueries({ queryKey: ['vehicle-tco', vehicleId] }),
      ]);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to save valuation');
    }
  };

  const displayCurrentValue =
    summary?.latestRecordedValuation?.estimatedValue ?? summary?.heuristicEstimatedValue;

  return (
    <section className="rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-5">
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-[#A6A0B5]">
          <TrendingDown className="h-4 w-4 text-violet-400" />
          <h3 className="text-sm font-semibold uppercase tracking-wider">
            Valuation &amp; Depreciation
          </h3>
        </div>
        <button
          type="button"
          onClick={() => setModalOpen(true)}
          className="inline-flex items-center gap-1 rounded-lg border border-[#762BFF]/40 px-2.5 py-1 text-xs text-[#F8F7FC] hover:border-violet-400"
        >
          <Plus className="h-3 w-3" />
          Update Value
        </button>
      </div>

      {!summary ? (
        <p className="mt-3 text-xs text-[#A6A0B5]">Loading valuation summary...</p>
      ) : (
        <div className="mt-3 space-y-2.5 text-xs">
          <div className="grid grid-cols-2 gap-2.5">
            <div className="rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-3">
              <div className="text-[11px] text-[#A6A0B5]">Purchase Price</div>
              <div className="mt-0.5 text-sm font-bold text-[#F8F7FC]">
                {summary.purchasePrice != null
                  ? `${currencyCode} ${Number(summary.purchasePrice).toLocaleString()}`
                  : 'Not set'}
              </div>
            </div>
            <div className="rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-3">
              <div className="flex items-center justify-between gap-1 text-[11px] text-[#A6A0B5]">
                <span>Est. Value</span>
                <span className="rounded bg-[#171027] px-1 py-0.5 text-[9px] text-violet-300">
                  {summary.latestRecordedValuation
                    ? summary.latestRecordedValuation.valuationSource
                    : 'BOOK_ESTIMATE'}
                </span>
              </div>
              <div className="mt-0.5 text-sm font-bold text-violet-300">
                {displayCurrentValue != null
                  ? `${currencyCode} ${Number(displayCurrentValue).toLocaleString()}`
                  : 'Add purchase or valuation'}
              </div>
            </div>
          </div>

          {summary.totalDepreciation != null && (
            <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 px-3 py-2">
              <span className="text-[#A6A0B5]">Total Depreciation</span>
              <span className="font-semibold text-[#FF4D68]">
                {currencyCode} {Number(summary.totalDepreciation).toLocaleString()} (
                {summary.depreciationPercent}%)
              </span>
            </div>
          )}

          {summary.annualisedDepreciation != null && (
            <div className="flex items-center justify-between rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 px-3 py-2">
              <span className="text-[#A6A0B5]">Annualised Depreciation</span>
              <span className="font-medium text-[#F8F7FC]">
                {currencyCode} {Number(summary.annualisedDepreciation).toLocaleString()}/yr
              </span>
            </div>
          )}

          {summary.heuristicRangeMin != null && summary.heuristicRangeMax != null && (
            <div className="rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 px-3 py-2">
              <div className="flex items-center justify-between">
                <span className="text-[#A6A0B5]">Heuristic Band (+/-8%)</span>
                <span className="font-medium text-violet-200">
                  {currencyCode} {Number(summary.heuristicRangeMin).toLocaleString()} –{' '}
                  {Number(summary.heuristicRangeMax).toLocaleString()}
                </span>
              </div>
              {summary.heuristicBreakdown && (
                <div className="mt-1 text-[10px] text-[#A6A0B5]">
                  Age {summary.heuristicBreakdown.ageYears}y ({summary.heuristicBreakdown.ageFactor}x) ·
                  Mileage {summary.heuristicBreakdown.estimatedAnnualKm.toLocaleString()} km/yr (
                  {summary.heuristicBreakdown.mileageAdjustmentFactor}x)
                </div>
              )}
            </div>
          )}

          <p className="text-[11px] text-[#A6A0B5]">{summary.valuationNote}</p>
        </div>
      )}

      {modalOpen && (
        <ModalPortal>
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#09070F]/80 p-3 backdrop-blur-sm sm:p-4">
          <div className="max-h-[90dvh] w-full max-w-md overflow-y-auto overscroll-contain rounded-2xl border border-[#762BFF]/25 bg-[#111426] p-5 shadow-2xl sm:p-6">
            <div className="mb-4 flex items-center justify-between">
              <h4 className="text-base font-semibold text-[#F8F7FC]">Update Market Valuation</h4>
              <button
                type="button"
                onClick={() => setModalOpen(false)}
                className="rounded-lg p-1 text-[#A6A0B5] hover:bg-[#171027] hover:text-[#F8F7FC]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <form onSubmit={handleSave} className="space-y-3.5">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block text-xs text-[#A6A0B5]">
                    Estimated Value ({currencyCode}) *
                  </label>
                  <input
                    type="number"
                    required
                    min={0}
                    step="0.01"
                    value={estimatedValue}
                    onChange={(e) => setEstimatedValue(e.target.value)}
                    placeholder="620000"
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs text-[#A6A0B5]">Valuation Date *</label>
                  <input
                    type="date"
                    required
                    value={valuationDate}
                    onChange={(e) => setValuationDate(e.target.value)}
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Source Provenance</label>
                <select
                  value={valuationSource}
                  onChange={(e) => setValuationSource(e.target.value as ValuationSource)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                >
                  <option value="USER_ESTIMATED">USER_ESTIMATED (Owner Estimate)</option>
                  <option value="IMPORTED">IMPORTED (Dealer Quote / Reference)</option>
                </select>
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Reference / Dealer (Optional)
                </label>
                <input
                  value={providerName}
                  onChange={(e) => setProviderName(e.target.value)}
                  placeholder="e.g. Orange Book Value / Dealer quote"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Notes</label>
                <input
                  value={notes}
                  onChange={(e) => setNotes(e.target.value)}
                  placeholder="IDV reference or market listing check"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              {error && <p className="text-xs text-[#FF4D68]">{error}</p>}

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
                  className="rounded-xl bg-violet-500 px-4 py-2 text-xs font-semibold text-white hover:bg-violet-400"
                >
                  Save Valuation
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
