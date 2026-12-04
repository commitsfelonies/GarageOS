import { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { CarFront, Download, ExternalLink, ShieldCheck } from 'lucide-react';
import { downloadAuthorizedBlob } from '../../api/client';
import { analyticsApi, remindersApi, vehiclesApi } from '../../api/endpoints';
import { VehicleHealthScoreCard } from '../analytics/VehicleHealthScoreCard';
import { useAuth } from '../auth/authContextValue';
import { CompliancePanel } from '../compliance/CompliancePanel';
import { DocumentVaultPanel } from '../documents/DocumentVaultPanel';
import { ExpensesPanel } from '../expenses/ExpensesPanel';
import { FuelPanel } from '../fuel/FuelPanel';
import { ValuationCard } from '../garage/ValuationCard';
import { MaintenancePanel } from '../maintenance/MaintenancePanel';
import { ObdPanel } from '../obd/ObdPanel';
import { RemindersPanel } from '../reminders/RemindersPanel';
import { TripsPanel } from '../trips/TripsPanel';

export type WorkspaceSection =
  | 'fuel'
  | 'maintenance'
  | 'expenses'
  | 'documents'
  | 'reminders'
  | 'reports';

const SECTION_META: Record<WorkspaceSection, { title: string; subtitle: string }> = {
  fuel: {
    title: 'Fuel & Mileage',
    subtitle: 'Track refuels, fuel economy trends, odometer accuracy, and logged trips.',
  },
  maintenance: {
    title: 'Maintenance & Diagnostics',
    subtitle: 'Service history logs, component inspections, and OBD-II diagnostic telemetry.',
  },
  expenses: {
    title: 'Expenses & FASTag Ledger',
    subtitle: 'Categorised ownership expenditure, manual receipts, and FASTag toll imports.',
  },
  documents: {
    title: 'Documents & Compliance',
    subtitle: 'Insurance policies, PUC certificates, RC documents, and private vault files.',
  },
  reminders: {
    title: 'Reminders & Maintenance Radar',
    subtitle: 'Odometer-based and date-based service, insurance, and PUC renewal alerts.',
  },
  reports: {
    title: 'Reports & Analytics',
    subtitle: 'Vehicle health scores, total cost of ownership, valuation estimates, and exports.',
  },
};

export function SectionWorkspacePage({ section }: { section: WorkspaceSection }) {
  const { activeAccount, activeAccountId } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();
  const [exporting, setExporting] = useState(false);

  const { data: vehicles = [], isLoading } = useQuery({
    queryKey: ['vehicles', activeAccountId],
    queryFn: () =>
      vehiclesApi.list(activeAccountId ? { accountId: activeAccountId } : undefined),
    enabled: Boolean(activeAccountId),
  });

  const { data: upcomingReminders = [] } = useQuery({
    queryKey: ['upcoming-reminders', activeAccountId],
    queryFn: () => remindersApi.listUpcomingForAccount(activeAccountId!),
    enabled: Boolean(activeAccountId) && section === 'reminders',
  });

  const { data: dashboard } = useQuery({
    queryKey: ['dashboard-analytics', activeAccountId, 'monthly'],
    queryFn: () => analyticsApi.getDashboard(activeAccountId!, 'monthly'),
    enabled: Boolean(activeAccountId) && section === 'reports',
  });

  const requestedVehicleId = searchParams.get('vehicleId');
  const selectedVehicle =
    vehicles.find((v) => v.id === requestedVehicleId) ??
    vehicles.find((v) => v.status === 'ACTIVE') ??
    vehicles[0] ??
    null;

  const currency = activeAccount?.currencyCode ?? 'INR';
  const distanceUnit = activeAccount?.distanceUnit ?? 'KM';
  const volumeUnit = activeAccount?.volumeUnit ?? 'L';
  const meta = SECTION_META[section];

  const handleFleetDownload = async (endpointSuffix: string, filename: string) => {
    if (!activeAccountId) return;
    setExporting(true);
    try {
      await downloadAuthorizedBlob(
        `/api/v1/analytics/fleet/${activeAccountId}/${endpointSuffix}`,
        filename,
      );
    } finally {
      setExporting(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[#F8F7FC]">{meta.title}</h1>
          <p className="mt-0.5 text-sm text-[#A6A0B5]">{meta.subtitle}</p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          {vehicles.length > 0 && (
            <select
              aria-label="Select Vehicle"
              value={selectedVehicle?.id ?? ''}
              onChange={(e) => setSearchParams({ vehicleId: e.target.value })}
              className="rounded-xl border border-[#762BFF]/40 bg-[#171027]/90 px-3.5 py-2 text-sm font-medium text-[#F8F7FC] focus:border-[#FF278B] focus:outline-none"
            >
              {vehicles.map((v) => (
                <option key={v.id} value={v.id} className="bg-[#111426] text-[#F8F7FC]">
                  {v.nickname || `${v.manufacturer} ${v.model}`} ({v.registrationNumber})
                </option>
              ))}
            </select>
          )}
          {selectedVehicle && (
            <Link
              to={`/vehicles/${selectedVehicle.id}`}
              className="inline-flex items-center gap-1.5 rounded-xl border border-[#762BFF]/40 bg-[#171027]/80 px-3.5 py-2 text-sm font-medium text-[#F8F7FC] transition hover:border-[#35D9E8]"
            >
              <span>Full Vehicle Profile</span>
              <ExternalLink className="h-3.5 w-3.5 text-[#35D9E8]" />
            </Link>
          )}
        </div>
      </div>

      {section === 'reports' && (
        <div className="vc-glass-panel flex flex-wrap items-center justify-between gap-3 rounded-2xl p-4">
          <div className="flex items-center gap-2 text-sm font-medium text-[#F8F7FC]">
            <ShieldCheck className="h-4 w-4 text-[#42D99A]" />
            <span>Account Exports for {activeAccount?.name}</span>
          </div>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              disabled={exporting}
              onClick={() => void handleFleetDownload('expenses.csv', 'garageos-expenses.csv')}
              className="inline-flex items-center gap-1.5 rounded-xl border border-white/15 bg-[#171027] px-3.5 py-1.5 text-xs font-semibold text-[#F8F7FC] hover:border-[#35D9E8]"
            >
              <Download className="h-3.5 w-3.5 text-[#35D9E8]" />
              CSV Ledger
            </button>
            <button
              type="button"
              disabled={exporting}
              onClick={() => void handleFleetDownload('expenses.xlsx', 'garageos-expenses.xlsx')}
              className="inline-flex items-center gap-1.5 rounded-xl border border-white/15 bg-[#171027] px-3.5 py-1.5 text-xs font-semibold text-[#F8F7FC] hover:border-[#42D99A]"
            >
              <Download className="h-3.5 w-3.5 text-[#42D99A]" />
              Excel (.xlsx)
            </button>
            <button
              type="button"
              disabled={exporting}
              onClick={() => void handleFleetDownload('report.pdf', 'garageos-report.pdf')}
              className="inline-flex items-center gap-1.5 rounded-xl px-3.5 py-1.5 text-xs font-semibold vc-btn-primary"
            >
              <Download className="h-3.5 w-3.5" />
              {exporting ? 'Generating...' : 'PDF Summary'}
            </button>
          </div>
        </div>
      )}

      {section === 'reminders' && upcomingReminders.length > 0 && (
        <section className="vc-glass-panel rounded-2xl p-5">
          <h2 className="mb-3 text-sm font-semibold text-[#F8F7FC]">
            All Due &amp; Upcoming Garage Reminders ({upcomingReminders.length})
          </h2>
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {upcomingReminders.map((rem) => {
              const isDue = rem.status === 'DUE';
              return (
                <Link
                  key={rem.id}
                  to={`/vehicles/${rem.vehicleId}`}
                  className={`rounded-xl border p-3.5 transition ${
                    isDue
                      ? 'border-[#FF4D68]/45 bg-[#FF4D68]/12 hover:border-[#FF4D68]'
                      : 'border-[#35D9E8]/30 bg-[#35D9E8]/10 hover:border-[#35D9E8]'
                  }`}
                >
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <div className="truncate text-sm font-semibold text-[#F8F7FC]">{rem.title}</div>
                      <div className="mt-0.5 text-xs text-[#A6A0B5]">
                        {rem.vehicleDisplayName} ({rem.registrationNumber})
                      </div>
                    </div>
                    <span
                      className={`shrink-0 rounded-full px-2 py-0.5 text-[11px] font-semibold ${
                        isDue ? 'bg-[#FF4D68]/20 text-[#FF4D68]' : 'bg-[#35D9E8]/20 text-[#35D9E8]'
                      }`}
                    >
                      {rem.status}
                    </span>
                  </div>
                  <div className="mt-2 text-xs font-medium text-[#A6A0B5]">
                    {rem.dueDate ? `Due ${rem.dueDate}` : rem.dueOdometer ? `Due at ${rem.dueOdometer.toLocaleString()} ${distanceUnit.toLowerCase()}` : ''}
                  </div>
                </Link>
              );
            })}
          </div>
        </section>
      )}

      {isLoading ? (
        <div className="vc-glass-panel rounded-2xl p-10 text-center text-sm text-[#A6A0B5]">
          Loading vehicle data...
        </div>
      ) : !selectedVehicle ? (
        <div className="vc-glass-panel rounded-2xl border-dashed p-12 text-center">
          <CarFront className="mx-auto h-10 w-10 text-[#FF278B]" />
          <h3 className="mt-3 text-base font-semibold text-[#F8F7FC]">No vehicles in this garage yet</h3>
          <p className="mt-1 text-sm text-[#A6A0B5]">
            Add a vehicle first to manage logs, documents, reminders, and analytics.
          </p>
          <Link
            to="/vehicles"
            className="mt-4 inline-flex items-center rounded-xl px-4 py-2 text-sm font-semibold vc-btn-primary"
          >
            Go to Vehicles
          </Link>
        </div>
      ) : (
        <div className="space-y-6">
          {section === 'fuel' && (
            <>
              <FuelPanel
                vehicleId={selectedVehicle.id}
                currentOdometer={selectedVehicle.currentOdometer}
                currencyCode={currency}
                distanceUnit={distanceUnit}
                volumeUnit={volumeUnit}
              />
              <TripsPanel
                vehicleId={selectedVehicle.id}
                currentOdometer={selectedVehicle.currentOdometer}
                currencyCode={currency}
                distanceUnit={distanceUnit}
              />
            </>
          )}

          {section === 'maintenance' && (
            <>
              <MaintenancePanel
                vehicleId={selectedVehicle.id}
                currentOdometer={selectedVehicle.currentOdometer}
                currencyCode={currency}
                distanceUnit={distanceUnit}
              />
              <ObdPanel
                vehicleId={selectedVehicle.id}
                currentOdometer={selectedVehicle.currentOdometer}
              />
            </>
          )}

          {section === 'expenses' && (
            <ExpensesPanel
              vehicleId={selectedVehicle.id}
              currencyCode={currency}
              distanceUnit={distanceUnit}
              currentOdometer={selectedVehicle.currentOdometer}
              volumeUnit={volumeUnit}
              registrationNumber={selectedVehicle.registrationNumber}
            />
          )}

          {section === 'documents' && (
            <>
              <CompliancePanel
                vehicleId={selectedVehicle.id}
                currencyCode={currency}
                registrationNumber={selectedVehicle.registrationNumber}
              />
              <DocumentVaultPanel vehicleId={selectedVehicle.id} />
            </>
          )}

          {section === 'reminders' && (
            <RemindersPanel
              vehicleId={selectedVehicle.id}
              currentOdometer={selectedVehicle.currentOdometer}
              distanceUnit={distanceUnit}
            />
          )}

          {section === 'reports' && (
            <>
              <div className="grid gap-6 lg:grid-cols-2">
                <VehicleHealthScoreCard vehicleId={selectedVehicle.id} />
                <ValuationCard vehicleId={selectedVehicle.id} currencyCode={currency} />
              </div>
              {dashboard && dashboard.vehicleComparison.length > 0 && (
                <section className="vc-glass-panel rounded-2xl p-5">
                  <h3 className="mb-4 text-sm font-semibold text-[#F8F7FC]">
                    Vehicle-Wise Expenditure &amp; Efficiency Comparison
                  </h3>
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-xs">
                      <thead className="border-b border-white/10 text-[#A6A0B5]">
                        <tr>
                          <th className="px-3 py-2.5 font-semibold">Vehicle</th>
                          <th className="px-3 py-2.5 font-semibold">Odometer</th>
                          <th className="px-3 py-2.5 font-semibold">Fuel</th>
                          <th className="px-3 py-2.5 font-semibold">Maintenance</th>
                          <th className="px-3 py-2.5 font-semibold">Insurance/PUC</th>
                          <th className="px-3 py-2.5 font-semibold">Total Spend</th>
                          <th className="px-3 py-2.5 font-semibold">Avg Mileage</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-white/5">
                        {dashboard.vehicleComparison.map((row) => (
                          <tr key={row.vehicleId} className="hover:bg-white/[0.03]">
                            <td className="px-3 py-3 font-medium text-[#FF278B]">
                              <Link to={`/vehicles/${row.vehicleId}`} className="hover:underline">
                                {row.displayName}
                              </Link>{' '}
                              <span className="ml-1 font-mono text-[11px] text-[#35D9E8]">
                                {row.registrationNumber}
                              </span>
                            </td>
                            <td className="px-3 py-3 font-mono text-[#F8F7FC]">
                              {row.currentOdometer.toLocaleString()} {distanceUnit.toLowerCase()}
                            </td>
                            <td className="px-3 py-3 text-[#A6A0B5]">
                              {currency} {Number(row.fuelSpend).toLocaleString()}
                            </td>
                            <td className="px-3 py-3 text-[#A6A0B5]">
                              {currency} {Number(row.maintenanceSpend).toLocaleString()}
                            </td>
                            <td className="px-3 py-3 text-[#A6A0B5]">
                              {currency} {Number(row.complianceSpend).toLocaleString()}
                            </td>
                            <td className="px-3 py-3 font-semibold text-[#F8F7FC]">
                              {currency} {Number(row.totalSpend).toLocaleString()}
                            </td>
                            <td className="px-3 py-3 font-semibold text-[#42D99A]">
                              {row.averageEfficiency != null
                                ? `${Number(row.averageEfficiency).toFixed(2)} ${distanceUnit.toLowerCase()}/${volumeUnit}`
                                : '—'}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </section>
              )}
            </>
          )}
        </div>
      )}
    </div>
  );
}
