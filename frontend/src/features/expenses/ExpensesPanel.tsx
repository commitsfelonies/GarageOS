import { useState } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { FileText, FileUp, Pencil, Plus, Trash2, Wallet } from 'lucide-react';
import { analyticsApi, documentsApi, expensesApi } from '../../api/endpoints';
import type { ExpenseEntry } from '../../api/types';
import { openExternalSafeUrl } from '../../desktop/tauriBridge';
import { AddExpenseModal } from './AddExpenseModal';
import { FastagImportModal } from './FastagImportModal';
import { formatExpenseSubtypeLabel, formatPaymentMethodLabel } from './expenseCategories';

interface ExpensesPanelProps {
  vehicleId: string;
  currencyCode: string;
  distanceUnit: string;
  currentOdometer?: number;
  volumeUnit?: string;
  registrationNumber?: string;
}

export function ExpensesPanel({
  vehicleId,
  currencyCode,
  distanceUnit,
  currentOdometer = 0,
  volumeUnit = 'L',
  registrationNumber = '',
}: ExpensesPanelProps) {
  const queryClient = useQueryClient();
  const [modalOpen, setModalOpen] = useState(false);
  const [editingExpense, setEditingExpense] = useState<ExpenseEntry | null>(null);
  const [fastagModalOpen, setFastagModalOpen] = useState(false);

  const { data: expenses = [] } = useQuery({
    queryKey: ['vehicle-expenses', vehicleId],
    queryFn: () => expensesApi.listForVehicle(vehicleId),
  });

  const { data: tco } = useQuery({
    queryKey: ['vehicle-tco', vehicleId],
    queryFn: () => analyticsApi.getVehicleTco(vehicleId),
  });

  const handleDelete = async (expenseId: string) => {
    await expensesApi.deleteManual(vehicleId, expenseId);
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['vehicle-expenses', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['vehicle-tco', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['dashboard-analytics'] }),
    ]);
  };

  const handleOpenReceipt = async (docId: string) => {
    const res = await documentsApi.getDownloadUrl(vehicleId, docId);
    await openExternalSafeUrl(res.downloadUrl);
  };

  return (
    <section className="space-y-5 rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2">
          <Wallet className="h-4 w-4 text-teal-400" />
          <h3 className="text-sm font-semibold uppercase tracking-wider text-[#A6A0B5]">
            Expenses &amp; Total Cost of Ownership
          </h3>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => setFastagModalOpen(true)}
            className="inline-flex items-center gap-1.5 rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-xs font-medium text-[#F8F7FC] hover:border-teal-400"
          >
            <FileUp className="h-3.5 w-3.5 text-teal-400" />
            Import FASTag CSV
          </button>
          <button
            type="button"
            onClick={() => {
              setEditingExpense(null);
              setModalOpen(true);
            }}
            className="inline-flex items-center gap-1.5 rounded-xl bg-teal-500 px-3.5 py-2 text-xs font-semibold text-white hover:bg-teal-400"
          >
            <Plus className="h-3.5 w-3.5" />
            Add Expense
          </button>
        </div>
      </div>

      {tco && (
        <div className="space-y-4">
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <div className="rounded-xl border border-[#762BFF]/25 bg-[#111426] p-3.5">
              <div className="text-xs text-[#A6A0B5]">Operating Spend</div>
              <div className="mt-1 text-xl font-bold text-[#F8F7FC]">
                {currencyCode} {Number(tco.operatingSpend).toLocaleString()}
              </div>
            </div>
            <div className="rounded-xl border border-[#762BFF]/25 bg-[#111426] p-3.5">
              <div className="text-xs text-[#A6A0B5]">Total TCO (incl. Purchase)</div>
              <div className="mt-1 text-xl font-bold text-[#FF278B]">
                {currencyCode} {Number(tco.totalCostOfOwnership).toLocaleString()}
              </div>
            </div>
            <div className="rounded-xl border border-[#762BFF]/25 bg-[#111426] p-3.5">
              <div className="text-xs text-[#A6A0B5]">Operating Cost / {distanceUnit.toLowerCase()}</div>
              <div className="mt-1 text-xl font-bold text-[#F8F7FC]">
                {tco.operatingCostPerKm != null
                  ? `${currencyCode} ${Number(tco.operatingCostPerKm).toFixed(2)}`
                  : '—'}
              </div>
            </div>
            <div className="rounded-xl border border-[#762BFF]/25 bg-[#111426] p-3.5">
              <div className="text-xs text-[#A6A0B5]">Tracked Distance</div>
              <div className="mt-1 text-xl font-bold text-[#F8F7FC]">
                {tco.trackedDistance.toLocaleString()} {distanceUnit.toLowerCase()}
              </div>
            </div>
          </div>

          {tco.expenseForecast && (
            <div className="rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-3.5">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h4 className="text-xs font-semibold uppercase tracking-wider text-[#A6A0B5]">
                  Ownership Expense Forecast
                </h4>
                <span className="rounded-full border border-[#FFB547]/40 bg-[#FFB547]/15 px-2 py-0.5 text-[10px] font-medium text-[#FFB547]">
                  Non-Guaranteed Estimate ({tco.expenseForecast.basedOnMonthsCount} mo history)
                </span>
              </div>
              <div className="mt-3 grid gap-3 sm:grid-cols-3">
                <div className="rounded-lg border border-[#762BFF]/25/80 vc-glass-panel px-3 py-2">
                  <div className="text-[11px] text-[#A6A0B5]">Estimated Next Month</div>
                  <div className="mt-0.5 text-sm font-semibold text-[#F8F7FC]">
                    {currencyCode} {Number(tco.expenseForecast.estimatedNextMonth).toLocaleString()}
                  </div>
                </div>
                <div className="rounded-lg border border-[#762BFF]/25/80 vc-glass-panel px-3 py-2">
                  <div className="text-[11px] text-[#A6A0B5]">Estimated Next Quarter</div>
                  <div className="mt-0.5 text-sm font-semibold text-[#F8F7FC]">
                    {currencyCode} {Number(tco.expenseForecast.estimatedNextQuarter).toLocaleString()}
                  </div>
                </div>
                <div className="rounded-lg border border-[#762BFF]/25/80 vc-glass-panel px-3 py-2">
                  <div className="text-[11px] text-[#A6A0B5]">Estimated Next Year</div>
                  <div className="mt-0.5 text-sm font-semibold text-[#FF278B]">
                    {currencyCode} {Number(tco.expenseForecast.estimatedNextYear).toLocaleString()}
                  </div>
                </div>
              </div>
              <p className="mt-2 text-[11px] text-[#A6A0B5]">{tco.expenseForecast.disclaimer}</p>
            </div>
          )}

          {tco.periodCostPerKm && tco.periodCostPerKm.length > 0 && (
            <div className="rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-3.5">
              <h4 className="mb-2.5 text-xs font-semibold uppercase tracking-wider text-[#A6A0B5]">
                Monthly Cost per {distanceUnit.toLowerCase()} History
              </h4>
              <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
                {tco.periodCostPerKm.slice(-6).reverse().map((point) => (
                  <div
                    key={point.period}
                    className="flex items-center justify-between rounded-lg border border-[#762BFF]/25 vc-glass-panel px-3 py-2 text-xs"
                  >
                    <div>
                      <div className="font-medium text-[#F8F7FC]">{point.period}</div>
                      <div className="text-[11px] text-[#A6A0B5]">
                        {currencyCode} {Number(point.spend).toLocaleString()} ·{' '}
                        {point.distanceKm.toLocaleString()} {distanceUnit.toLowerCase()}
                      </div>
                    </div>
                    <div className="text-right font-semibold text-[#FF278B]">
                      {point.costPerKm != null
                        ? `${currencyCode} ${Number(point.costPerKm).toFixed(2)}/${distanceUnit.toLowerCase()}`
                        : '—'}
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      )}

      {expenses.length === 0 ? (
        <p className="text-sm text-[#A6A0B5]">
          No expenses recorded yet. Fuel, servicing, insurance, PUC, and manual costs appear here automatically.
        </p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-[#762BFF]/25 text-[#A6A0B5]">
              <tr>
                <th className="py-2 pr-3 font-medium">Date</th>
                <th className="py-2 pr-3 font-medium">Category</th>
                <th className="py-2 pr-3 font-medium">Details</th>
                <th className="py-2 pr-3 font-medium">Payment</th>
                <th className="py-2 pr-3 font-medium">Source</th>
                <th className="py-2 pr-3 font-medium">Amount</th>
                <th className="py-2 text-right font-medium">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-white/10">
              {expenses.map((exp) => (
                <tr key={exp.id} className="text-[#F8F7FC]">
                  <td className="py-2.5 pr-3 whitespace-nowrap">{exp.incurredDate}</td>
                  <td className="py-2.5 pr-3">
                    <span className="inline-block rounded bg-[#171027] px-1.5 py-0.5 text-[10px] font-medium text-[#F8F7FC]">
                      {formatExpenseSubtypeLabel(exp.expenseSubtype, exp.category)}
                    </span>
                  </td>
                  <td className="py-2.5 pr-3">
                    <div>{exp.title}</div>
                    {exp.notes && <div className="text-[11px] text-[#A6A0B5]">{exp.notes}</div>}
                  </td>
                  <td className="py-2.5 pr-3 text-[11px] text-[#A6A0B5]">
                    {formatPaymentMethodLabel(exp.paymentMethod)}
                  </td>
                  <td className="py-2.5 pr-3 text-[11px] text-[#A6A0B5]">
                    <div>{exp.sourceType}</div>
                    {exp.provenance === 'IMPORTED' && (
                      <span className="inline-block rounded bg-[#FF278B]/15 px-1.5 py-0.5 text-[10px] text-[#FF278B]">
                        IMPORTED
                      </span>
                    )}
                  </td>
                  <td className="py-2.5 pr-3 font-semibold text-[#F8F7FC] whitespace-nowrap">
                    {currencyCode} {Number(exp.amount).toFixed(2)}
                  </td>
                  <td className="py-2.5 text-right whitespace-nowrap">
                    <div className="inline-flex items-center gap-2">
                      {exp.receiptDocId && (
                        <button
                          type="button"
                          onClick={() => void handleOpenReceipt(exp.receiptDocId!)}
                          className="text-teal-400 hover:text-[#FF278B]"
                          title="View receipt / invoice"
                        >
                          <FileText className="inline h-3.5 w-3.5" />
                        </button>
                      )}
                      {exp.sourceType === 'MANUAL' && (
                        <button
                          type="button"
                          onClick={() => {
                            setEditingExpense(exp);
                            setModalOpen(true);
                          }}
                          className="text-[#A6A0B5] hover:text-[#FF278B]"
                          aria-label={`Edit ${exp.title}`}
                          title="Edit manual expense"
                        >
                          <Pencil className="inline h-3.5 w-3.5" />
                        </button>
                      )}
                      {exp.sourceType === 'MANUAL' || exp.sourceType === 'FASTAG_IMPORT' ? (
                        <button
                          type="button"
                          onClick={() => void handleDelete(exp.id)}
                          className="text-[#A6A0B5] hover:text-[#FF4D68]"
                          aria-label={`Delete ${exp.title}`}
                          title="Delete expense"
                        >
                          <Trash2 className="inline h-3.5 w-3.5" />
                        </button>
                      ) : (
                        <span className="text-[10px] text-[#A6A0B5]">Synced</span>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {modalOpen && (
        <AddExpenseModal
          vehicleId={vehicleId}
          currentOdometer={currentOdometer}
          currencyCode={currencyCode}
          distanceUnit={distanceUnit}
          volumeUnit={volumeUnit}
          registrationNumber={registrationNumber}
          initialExpense={editingExpense}
          onClose={() => {
            setModalOpen(false);
            setEditingExpense(null);
          }}
        />
      )}

      {fastagModalOpen && (
        <FastagImportModal
          vehicleId={vehicleId}
          onClose={() => setFastagModalOpen(false)}
        />
      )}
    </section>
  );
}
