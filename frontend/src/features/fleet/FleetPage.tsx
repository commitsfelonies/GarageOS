import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Building2, Download, ShieldAlert, UserCheck, Users } from 'lucide-react';
import { downloadAuthorizedBlob } from '../../api/client';
import { analyticsApi } from '../../api/endpoints';
import { useAuth } from '../auth/authContextValue';

export function FleetPage() {
  const { activeAccount, activeAccountId } = useAuth();
  const [downloading, setDownloading] = useState(false);

  const { data: dashboard, isLoading } = useQuery({
    queryKey: ['dashboard-analytics', activeAccountId, 'monthly'],
    queryFn: () => analyticsApi.getDashboard(activeAccountId!, 'monthly'),
    enabled: Boolean(activeAccountId),
  });

  const handleDownloadReport = async (endpointSuffix: string, filename: string) => {
    if (!activeAccountId) return;
    setDownloading(true);
    try {
      await downloadAuthorizedBlob(
        `/api/v1/analytics/fleet/${activeAccountId}/${endpointSuffix}`,
        filename,
      );
    } finally {
      setDownloading(false);
    }
  };

  if (isLoading || !dashboard) {
    return (
      <div className="rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-10 text-center text-sm text-[#A6A0B5]">
        Loading fleet overview...
      </div>
    );
  }

  const assignedCount = dashboard.vehicleComparison.filter((v) => Boolean(v.assignedUserId)).length;
  const currency = activeAccount?.currencyCode ?? 'INR';
  const distUnit = (activeAccount?.distanceUnit ?? 'KM').toLowerCase();

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <Building2 className="h-5 w-5 text-[#FF278B]" />
            <h2 className="text-2xl font-semibold text-[#F8F7FC]">Fleet Operations</h2>
          </div>
          <p className="text-sm text-[#A6A0B5]">
            Active driver assignments, compliance status, and fleet expenditure for{' '}
            {activeAccount?.name} ({activeAccount?.accountType}).
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Link
            to="/accounts"
            className="inline-flex items-center gap-1.5 rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3.5 py-2 text-xs font-medium text-[#F8F7FC] hover:border-[#FF278B]"
          >
            <Users className="h-3.5 w-3.5 text-[#FF278B]" />
            Manage Members &amp; Roles
          </Link>
          <button
            type="button"
            onClick={() => void handleDownloadReport('expenses.csv', 'garageos-fleet-expenses.csv')}
            disabled={downloading}
            className="inline-flex items-center gap-1.5 rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-xs font-medium text-[#F8F7FC] hover:border-[#FF278B] disabled:opacity-60"
          >
            <Download className="h-3.5 w-3.5 text-[#FF278B]" />
            CSV
          </button>
          <button
            type="button"
            onClick={() => void handleDownloadReport('expenses.xlsx', 'garageos-fleet-expenses.xlsx')}
            disabled={downloading}
            className="inline-flex items-center gap-1.5 rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-xs font-medium text-[#F8F7FC] hover:border-[#FF278B] disabled:opacity-60"
          >
            <Download className="h-3.5 w-3.5 text-[#FF278B]" />
            Excel (.xlsx)
          </button>
          <button
            type="button"
            onClick={() => void handleDownloadReport('report.pdf', 'garageos-fleet-report.pdf')}
            disabled={downloading}
            className="inline-flex items-center gap-1.5 rounded-xl bg-gradient-to-r from-[#FF278B] to-[#762BFF] px-3.5 py-2 text-xs font-semibold text-white hover:brightness-110 disabled:opacity-60"
          >
            <Download className="h-3.5 w-3.5" />
            {downloading ? 'Exporting...' : 'PDF Report'}
          </button>
        </div>
      </div>

      <div className="grid gap-4 sm:grid-cols-3 lg:grid-cols-6">
        <div className="rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-4">
          <div className="text-xs text-[#A6A0B5]">Fleet Vehicles</div>
          <div className="mt-1.5 text-2xl font-bold text-[#F8F7FC]">{dashboard.activeVehiclesCount}</div>
        </div>
        <div className="rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-4">
          <div className="flex items-center justify-between text-xs text-[#A6A0B5]">
            <span>Assigned to Drivers</span>
            <UserCheck className="h-4 w-4 text-[#FF278B]" />
          </div>
          <div className="mt-1.5 text-2xl font-bold text-[#FF278B]">
            {assignedCount} / {dashboard.activeVehiclesCount}
          </div>
        </div>
        <div className="rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-4">
          <div className="flex items-center justify-between text-xs text-[#A6A0B5]">
            <span>Expiring Insurance / PUC</span>
            <ShieldAlert className="h-4 w-4 text-[#FF4D68]" />
          </div>
          <div className="mt-1.5 text-2xl font-bold text-[#FF4D68]">
            {dashboard.expiringComplianceCount}
          </div>
        </div>
        <div className="rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-4">
          <div className="text-xs text-[#A6A0B5]">Tracked Fleet Distance</div>
          <div className="mt-1.5 text-2xl font-bold text-[#FF278B]">
            {dashboard.totalFleetDistance.toLocaleString()} km
          </div>
        </div>
        <div className="rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-4">
          <div className="text-xs text-[#A6A0B5]">Trips Logged</div>
          <div className="mt-1.5 text-2xl font-bold text-[#F8F7FC]">{dashboard.totalTripsLogged}</div>
        </div>
        <div className="rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-4">
          <div className="text-xs text-[#A6A0B5]">Active Driver Assignments</div>
          <div className="mt-1.5 text-2xl font-bold text-[#FF278B]">
            {dashboard.fleetAssignedVehiclesCount}
          </div>
        </div>
      </div>

      {dashboard.vehicleComparison.length > 0 && (
        <div className="rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-4">
          <h3 className="mb-3 text-sm font-semibold text-[#F8F7FC]">
            Fleet Health &amp; Trip Utilisation
          </h3>
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-[#762BFF]/25 text-[#A6A0B5]">
                  <th className="py-2 pr-3 font-medium">Vehicle</th>
                  <th className="py-2 pr-3 font-medium">Trips</th>
                  <th className="py-2 pr-3 font-medium">Trip Distance</th>
                  <th className="py-2 pr-3 font-medium">Fuel Anomalies</th>
                  <th className="py-2 pr-3 font-medium">Compliance</th>
                  <th className="py-2 pr-3 font-medium">Mechanical</th>
                  <th className="py-2 font-medium text-right">Health Score</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/10">
                {dashboard.vehicleComparison.map((row) => (
                  <tr key={row.vehicleId} className="text-[#F8F7FC]">
                    <td className="py-2 pr-3">
                      <span className="font-medium text-[#F8F7FC]">{row.displayName}</span>
                      <span className="ml-2 text-[#A6A0B5]">{row.registrationNumber}</span>
                    </td>
                    <td className="py-2 pr-3">{row.tripsLoggedCount}</td>
                    <td className="py-2 pr-3">{row.tripDistanceKm.toLocaleString()} km</td>
                    <td className="py-2 pr-3">
                      {row.fuelAnomaliesCount > 0 ? (
                        <span className="rounded bg-[#FFB547]/15 px-1.5 py-0.5 text-[#FFB547]">
                          {row.fuelAnomaliesCount} flagged
                        </span>
                      ) : (
                        <span className="text-[#A6A0B5]">0</span>
                      )}
                    </td>
                    <td className="py-2 pr-3">{row.complianceScore}/100</td>
                    <td className="py-2 pr-3">{row.mechanicalScore}/100</td>
                    <td className="py-2 text-right font-semibold text-[#FF278B]">
                      {row.healthScore}/100
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      <section className="rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-5">
        <h3 className="mb-4 text-xs font-semibold uppercase tracking-wider text-[#A6A0B5]">
          Fleet Vehicle Roster &amp; Driver Assignments
        </h3>

        {dashboard.vehicleComparison.length === 0 ? (
          <p className="text-sm text-[#A6A0B5]">No active vehicles in this account yet.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b border-[#762BFF]/25 text-[#A6A0B5]">
                <tr>
                  <th className="py-2 pr-3 font-medium">Vehicle</th>
                  <th className="py-2 pr-3 font-medium">Assigned Driver</th>
                  <th className="py-2 pr-3 font-medium">Odometer</th>
                  <th className="py-2 pr-3 font-medium">Total Spend</th>
                  <th className="py-2 pr-3 font-medium">Cost/{distUnit}</th>
                  <th className="py-2 text-right font-medium">Manage</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/10">
                {dashboard.vehicleComparison.map((row) => (
                  <tr key={row.vehicleId} className="text-[#F8F7FC]">
                    <td className="py-3 pr-3">
                      <div className="font-medium text-[#F8F7FC]">{row.displayName}</div>
                      <div className="font-mono text-[11px] text-[#A6A0B5]">
                        {row.registrationNumber}
                      </div>
                    </td>
                    <td className="py-3 pr-3">
                      {row.assignedUserName ? (
                        <span className="rounded-md bg-[#FF278B]/15 px-2 py-0.5 text-[#FF278B]">
                          {row.assignedUserName}
                        </span>
                      ) : (
                        <span className="text-[#A6A0B5]">Unassigned</span>
                      )}
                    </td>
                    <td className="py-3 pr-3 font-mono">
                      {row.currentOdometer.toLocaleString()} {distUnit}
                    </td>
                    <td className="py-3 pr-3 font-semibold text-[#F8F7FC]">
                      {currency} {Number(row.totalSpend).toLocaleString()}
                    </td>
                    <td className="py-3 pr-3">
                      {row.costPerKm != null ? `${currency} ${Number(row.costPerKm).toFixed(2)}` : '—'}
                    </td>
                    <td className="py-3 text-right">
                      <Link
                        to={`/vehicles/${row.vehicleId}`}
                        className="rounded-lg border border-[#762BFF]/40 px-2.5 py-1 text-[#F8F7FC] hover:border-[#FF278B]"
                      >
                        Open Profile
                      </Link>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}
