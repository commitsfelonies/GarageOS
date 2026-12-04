import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowRight,
  Calendar,
  CarFront,
  ChevronRight,
  FileUp,
  Fuel,
  Gauge,
  Layers,
  Plus,
  Radar,
  Receipt,
  ShieldCheck,
  Wallet,
  Wrench,
} from 'lucide-react';
import {
  analyticsApi,
  documentsApi,
  fuelApi,
  remindersApi,
  vehiclesApi,
} from '../../api/endpoints';
import type { Vehicle } from '../../api/types';
import { useAuth } from '../auth/authContextValue';
import { VerificationBadge } from '../compliance/VerificationBadge';
import { AddVehicleModal } from '../garage/AddVehicleModal';
import {
  ExpenseBreakdownDonutChart,
  FuelConsumptionChart,
  MonthlyExpensesBarChart,
} from './DashboardCharts';

function VehicleRowThumb({ vehicle }: { vehicle: Vehicle }) {
  const { data } = useQuery({
    queryKey: ['doc-download', vehicle.id, vehicle.primaryPhotoDocId],
    queryFn: () => documentsApi.getDownloadUrl(vehicle.id, vehicle.primaryPhotoDocId!),
    enabled: Boolean(vehicle.primaryPhotoDocId),
    staleTime: 60_000,
  });

  const src = data?.downloadUrl || vehicle.cataloguePhotoUrl;
  if (src) {
    return (
      <img
        src={src}
        alt={`${vehicle.manufacturer} ${vehicle.model}`}
        className="h-11 w-16 shrink-0 rounded-lg border border-[#762BFF]/35 object-cover"
      />
    );
  }
  return (
    <div className="flex h-11 w-16 shrink-0 items-center justify-center rounded-lg border border-[#FF278B]/30 bg-[#171027] text-[#FF278B]">
      <CarFront className="h-5 w-5" />
    </div>
  );
}

function getGreeting(): string {
  const hour = new Date().getHours();
  if (hour < 12) return 'Good Morning';
  if (hour < 17) return 'Good Afternoon';
  return 'Good Evening';
}

export function DashboardPage() {
  const { user, activeAccount, activeAccountId } = useAuth();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const [period, setPeriod] = useState<'monthly' | 'annual'>('monthly');
  const [showAddModal, setShowAddModal] = useState(false);

  const { data: dashboard, isLoading } = useQuery({
    queryKey: ['dashboard-analytics', activeAccountId, period],
    queryFn: () => analyticsApi.getDashboard(activeAccountId!, period),
    enabled: Boolean(activeAccountId),
  });

  const { data: vehicles = [] } = useQuery({
    queryKey: ['vehicles', activeAccountId],
    queryFn: () =>
      vehiclesApi.list(activeAccountId ? { accountId: activeAccountId } : undefined),
    enabled: Boolean(activeAccountId),
  });

  const { data: upcomingReminders = [] } = useQuery({
    queryKey: ['upcoming-reminders', activeAccountId],
    queryFn: () => remindersApi.listUpcomingForAccount(activeAccountId!),
    enabled: Boolean(activeAccountId),
  });

  const primaryVehicleId = vehicles.find((v) => v.status === 'ACTIVE')?.id ?? vehicles[0]?.id;

  const { data: fuelTrends } = useQuery({
    queryKey: ['fuel-trends', primaryVehicleId],
    queryFn: () => fuelApi.trends(primaryVehicleId!),
    enabled: Boolean(primaryVehicleId),
  });

  const canWrite =
    activeAccount?.role === 'OWNER' ||
    activeAccount?.role === 'CO_OWNER' ||
    activeAccount?.role === 'FLEET_ADMIN' ||
    activeAccount?.role === 'DRIVER';

  const currency = activeAccount?.currencyCode ?? 'INR';
  const distUnit = (activeAccount?.distanceUnit ?? 'KM').toLowerCase();
  const volUnit = activeAccount?.volumeUnit ?? 'L';
  const firstName = user?.fullName?.split(' ')[0] ?? 'Driver';
  const todayFormatted = new Date().toLocaleDateString('en-US', {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
  });

  if (isLoading || !dashboard) {
    return (
      <div className="rounded-2xl border border-[#762BFF]/30 bg-[#111426]/75 p-12 text-center text-sm text-[#A6A0B5] backdrop-blur-xl">
        Loading your GarageOS telemetry...
      </div>
    );
  }

  const fuelSpendTotal = Number(dashboard.spendByCategory?.FUEL ?? 0);
  const efficiencyValues = dashboard.vehicleComparison
    .map((v) => v.averageEfficiency)
    .filter((v): v is number => v != null && Number(v) > 0);
  const avgFleetMileage =
    efficiencyValues.length > 0
      ? efficiencyValues.reduce((s, v) => s + Number(v), 0) / efficiencyValues.length
      : fuelTrends?.averageEfficiency ?? null;

  return (
    <div className="space-y-6">
      {/* Cinematic Vice City Garage Hero Section */}
      <section className="relative overflow-hidden rounded-2xl border border-[#FF278B]/35 bg-[#111426] p-6 shadow-[0_18px_50px_rgba(9,7,15,0.75)] sm:p-7">
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-0 bg-cover bg-center opacity-55"
          style={{ backgroundImage: "url('/garage-hero-bg.jpg')" }}
        />
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-0"
          style={{
            background:
              'linear-gradient(90deg, rgba(9,7,15,0.92) 0%, rgba(23,16,39,0.78) 52%, rgba(118,43,255,0.22) 100%)',
          }}
        />

        <div className="relative z-10 flex flex-wrap items-center justify-between gap-5">
          <div className="max-w-xl">
            <div className="mb-2 inline-flex items-center gap-2 rounded-full border border-[#FF278B]/40 bg-[#FF278B]/15 px-3 py-1 text-[11px] font-semibold tracking-wider text-[#FFB17A] uppercase">
              <span>{activeAccount?.name ?? 'Personal Garage'}</span>
              <span>·</span>
              <span>{todayFormatted}</span>
            </div>
            <h1 className="text-2xl font-bold tracking-tight text-[#F8F7FC] sm:text-3xl">
              {getGreeting()}, <span className="text-[#FF278B]">{firstName}</span>
            </h1>
            <p className="mt-1.5 text-sm text-[#A6A0B5]">
              Monitor your fleet performance, service intervals, fuel burn, and compliance readiness in real time.
            </p>
            <div className="mt-4 flex flex-wrap items-center gap-3">
              {canWrite && activeAccountId && (
                <button
                  type="button"
                  onClick={() => setShowAddModal(true)}
                  className="inline-flex items-center gap-1.5 rounded-xl px-4 py-2.5 text-sm font-semibold vc-btn-primary"
                >
                  <Plus className="h-4 w-4" />
                  <span>Add Vehicle</span>
                </button>
              )}
              <Link
                to="/vehicles"
                className="inline-flex items-center gap-1.5 rounded-xl border border-[#762BFF]/45 bg-[#171027]/80 px-4 py-2.5 text-sm font-semibold text-[#F8F7FC] transition hover:border-[#35D9E8] hover:text-[#35D9E8]"
              >
                <CarFront className="h-4 w-4" />
                <span>Open Garage</span>
              </Link>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2.5 self-end sm:self-center">
            <div className="inline-flex items-center gap-1.5 rounded-xl border border-white/10 bg-[#09070F]/80 px-3 py-2 text-xs font-medium text-[#A6A0B5] backdrop-blur">
              <Calendar className="h-3.5 w-3.5 text-[#FF7847]" />
              <span>{todayFormatted}</span>
            </div>

            <div className="inline-flex rounded-xl border border-[#762BFF]/40 bg-[#09070F]/85 p-1 text-xs backdrop-blur">
              <button
                type="button"
                onClick={() => setPeriod('monthly')}
                className={`rounded-lg px-3 py-1.5 font-semibold transition ${
                  period === 'monthly'
                    ? 'bg-gradient-to-r from-[#FF278B]/30 to-[#762BFF]/35 text-[#F8F7FC]'
                    : 'text-[#A6A0B5] hover:text-[#F8F7FC]'
                }`}
              >
                Monthly
              </button>
              <button
                type="button"
                onClick={() => setPeriod('annual')}
                className={`rounded-lg px-3 py-1.5 font-semibold transition ${
                  period === 'annual'
                    ? 'bg-gradient-to-r from-[#FF278B]/30 to-[#762BFF]/35 text-[#F8F7FC]'
                    : 'text-[#A6A0B5] hover:text-[#F8F7FC]'
                }`}
              >
                Annual
              </button>
            </div>
          </div>
        </div>
      </section>

      {/* 5 Dark Glass KPI Cards */}
      <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 sm:gap-4 lg:grid-cols-5">
        <div className="vc-glass-panel rounded-2xl p-4 transition hover:-translate-y-0.5 hover:border-[#FF278B]/50">
          <div className="flex items-start gap-3">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-[#FF278B]/35 bg-[#FF278B]/15 text-[#FF278B]">
              <CarFront className="h-5 w-5" />
            </div>
            <div>
              <div className="text-xs font-medium text-[#A6A0B5]">Total Vehicles</div>
              <div className="mt-1 text-2xl font-bold text-[#F8F7FC]">
                {dashboard.activeVehiclesCount}
              </div>
              <div className="mt-0.5 text-[11px] text-[#A6A0B5]">
                In {activeAccount?.accountType?.toLowerCase() ?? 'your'} garage
              </div>
            </div>
          </div>
        </div>

        <div className="vc-glass-panel rounded-2xl p-4 transition hover:-translate-y-0.5 hover:border-[#FFB547]/50">
          <div className="flex items-start gap-3">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-[#FFB547]/35 bg-[#FFB547]/15 text-[#FFB547]">
              <Wrench className="h-5 w-5" />
            </div>
            <div>
              <div className="text-xs font-medium text-[#A6A0B5]">Upcoming Maintenance</div>
              <div className="mt-1 flex items-baseline gap-2">
                <span className="text-2xl font-bold text-[#F8F7FC]">
                  {dashboard.upcomingRemindersCount + dashboard.dueRemindersCount}
                </span>
                {dashboard.dueRemindersCount > 0 && (
                  <span className="rounded-full bg-[#FF4D68]/20 px-1.5 py-0.5 text-[10px] font-semibold text-[#FF4D68]">
                    {dashboard.dueRemindersCount} due
                  </span>
                )}
              </div>
              <div className="mt-0.5 text-[11px] text-[#A6A0B5]">
                {dashboard.expiringComplianceCount} compliance expiring
              </div>
            </div>
          </div>
        </div>

        <div className="vc-glass-panel rounded-2xl p-4 transition hover:-translate-y-0.5 hover:border-[#FF7847]/50">
          <div className="flex items-start gap-3">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-[#FF7847]/35 bg-[#FF7847]/15 text-[#FF7847]">
              <Fuel className="h-5 w-5" />
            </div>
            <div>
              <div className="text-xs font-medium text-[#A6A0B5]">Monthly Fuel Expenses</div>
              <div className="mt-1 text-2xl font-bold text-[#F8F7FC]">
                {currency} {Math.round(fuelSpendTotal).toLocaleString()}
              </div>
              <div className="mt-0.5 text-[11px] text-[#A6A0B5]">Total logged fuel spend</div>
            </div>
          </div>
        </div>

        <div className="vc-glass-panel rounded-2xl p-4 transition hover:-translate-y-0.5 hover:border-[#762BFF]/60">
          <div className="flex items-start gap-3">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-[#762BFF]/40 bg-[#762BFF]/20 text-[#35D9E8]">
              <Layers className="h-5 w-5" />
            </div>
            <div>
              <div className="text-xs font-medium text-[#A6A0B5]">Total Ownership Expenses</div>
              <div className="mt-1 text-2xl font-bold text-[#F8F7FC]">
                {currency} {Math.round(Number(dashboard.totalOwnershipSpend)).toLocaleString()}
              </div>
              <div className="mt-0.5 text-[11px] text-[#A6A0B5]">
                This month: {currency} {Math.round(Number(dashboard.currentMonthSpend)).toLocaleString()}
              </div>
            </div>
          </div>
        </div>

        <div className="vc-glass-panel rounded-2xl p-4 transition hover:-translate-y-0.5 hover:border-[#42D99A]/50">
          <div className="flex items-start gap-3">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-[#42D99A]/35 bg-[#42D99A]/15 text-[#42D99A]">
              <Gauge className="h-5 w-5" />
            </div>
            <div>
              <div className="text-xs font-medium text-[#A6A0B5]">Average Mileage</div>
              <div className="mt-1 text-2xl font-bold text-[#F8F7FC]">
                {avgFleetMileage != null
                  ? `${Number(avgFleetMileage).toFixed(1)} ${distUnit}/${volUnit}`
                  : '—'}
              </div>
              <div className="mt-0.5 text-[11px] text-[#A6A0B5]">Across tracked vehicles</div>
            </div>
          </div>
        </div>
      </div>

      {/* Main Middle Row: Garage Overview + Maintenance Radar + Quick Actions */}
      <div className="grid gap-5 lg:grid-cols-12">
        <section className="vc-glass-panel rounded-2xl p-5 lg:col-span-5">
          <div className="mb-4 flex items-center justify-between">
            <h2 className="text-base font-bold text-[#F8F7FC]">Fleet Overview</h2>
            <Link
              to="/vehicles"
              className="inline-flex items-center gap-1 text-xs font-semibold text-[#FF278B] hover:text-[#FFB17A]"
            >
              <span>View All</span>
              <ArrowRight className="h-3.5 w-3.5" />
            </Link>
          </div>

          {vehicles.length === 0 ? (
            <div className="rounded-xl border border-dashed border-[#762BFF]/35 bg-[#09070F]/60 p-8 text-center">
              <p className="text-xs text-[#A6A0B5]">No vehicles registered yet.</p>
              {canWrite && (
                <button
                  type="button"
                  onClick={() => setShowAddModal(true)}
                  className="mt-3 inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold vc-btn-primary"
                >
                  <Plus className="h-3.5 w-3.5" />
                  Register First Vehicle
                </button>
              )}
            </div>
          ) : (
            <div className="divide-y divide-white/10">
              {vehicles.slice(0, 4).map((vehicle) => (
                <Link
                  key={vehicle.id}
                  to={`/vehicles/${vehicle.id}`}
                  className="flex items-center justify-between gap-3 py-3 first:pt-0 last:pb-0 transition hover:bg-white/[0.03]"
                >
                  <div className="flex min-w-0 flex-1 items-center gap-3">
                    <VehicleRowThumb vehicle={vehicle} />
                    <div className="min-w-0">
                      <div className="truncate text-sm font-semibold text-[#F8F7FC]">
                        {vehicle.nickname || `${vehicle.manufacturer} ${vehicle.model}`}
                      </div>
                      <div className="truncate font-mono text-xs text-[#35D9E8]">
                        {vehicle.registrationNumber}
                      </div>
                    </div>
                  </div>

                  <div className="flex shrink-0 items-center gap-2 sm:gap-3">
                    <span
                      className={`hidden rounded-full px-2.5 py-0.5 text-[11px] font-semibold sm:inline-flex ${
                        vehicle.status === 'ACTIVE'
                          ? 'border border-[#42D99A]/35 bg-[#42D99A]/15 text-[#42D99A]'
                          : 'bg-white/10 text-[#A6A0B5]'
                      }`}
                    >
                      {vehicle.status === 'ACTIVE' ? 'Active' : vehicle.status}
                    </span>
                    <div className="text-right">
                      <div className="text-sm font-semibold text-[#F8F7FC]">
                        {vehicle.currentOdometer.toLocaleString()} {distUnit}
                      </div>
                      <div className="text-[11px] text-[#A6A0B5]">{vehicle.fuelType}</div>
                    </div>
                  </div>
                </Link>
              ))}
            </div>
          )}
        </section>

        <section className="vc-glass-panel rounded-2xl p-5 lg:col-span-4">
          <div className="mb-4 flex items-center justify-between">
            <div className="flex items-center gap-2">
              <Radar className="h-4 w-4 text-[#FF278B]" />
              <h2 className="text-base font-bold text-[#F8F7FC]">Maintenance Reminders</h2>
            </div>
            <Link
              to="/reminders"
              className="inline-flex items-center gap-1 text-xs font-semibold text-[#35D9E8] hover:underline"
            >
              <span>View All</span>
              <ArrowRight className="h-3.5 w-3.5" />
            </Link>
          </div>

          {upcomingReminders.length === 0 ? (
            <div className="rounded-xl border border-dashed border-[#762BFF]/35 bg-[#09070F]/60 p-8 text-center text-xs text-[#A6A0B5]">
              Radar clear — no overdue or upcoming alerts right now.
            </div>
          ) : (
            <div className="space-y-2.5">
              {upcomingReminders.slice(0, 4).map((rem) => {
                const isDue = rem.status === 'DUE';
                const isCompliance =
                  rem.reminderType === 'INSURANCE_EXPIRY' || rem.reminderType === 'PUC_EXPIRY';
                return (
                  <Link
                    key={rem.id}
                    to={`/vehicles/${rem.vehicleId}`}
                    className={`flex items-center justify-between gap-3 rounded-xl border p-3 transition ${
                      isDue
                        ? 'border-[#FF4D68]/50 bg-[#FF4D68]/12 hover:border-[#FF4D68]'
                        : isCompliance
                          ? 'border-[#35D9E8]/35 bg-[#35D9E8]/10 hover:border-[#35D9E8]'
                          : 'border-[#FFB547]/40 bg-[#FFB547]/10 hover:border-[#FFB547]'
                    }`}
                  >
                    <div className="flex min-w-0 items-center gap-2.5">
                      <div
                        className={`flex h-8 w-8 shrink-0 items-center justify-center rounded-lg ${
                          isDue
                            ? 'bg-[#FF4D68]/20 text-[#FF4D68]'
                            : isCompliance
                              ? 'bg-[#35D9E8]/20 text-[#35D9E8]'
                              : 'bg-[#FFB547]/20 text-[#FFB547]'
                        }`}
                      >
                        <Wrench className="h-4 w-4" />
                      </div>
                      <div className="min-w-0">
                        <div className="truncate text-xs font-bold text-[#F8F7FC]">{rem.title}</div>
                        <div
                          className={`text-[11px] font-medium ${
                            isDue
                              ? 'text-[#FF4D68]'
                              : isCompliance
                                ? 'text-[#35D9E8]'
                                : 'text-[#FFB547]'
                          }`}
                        >
                          {rem.vehicleDisplayName} ·{' '}
                          {isDue
                            ? 'Action Due'
                            : rem.dueDate
                              ? `Due ${rem.dueDate}`
                              : `${rem.dueOdometer} ${distUnit}`}
                        </div>
                      </div>
                    </div>
                    <ChevronRight className="h-4 w-4 shrink-0 text-[#A6A0B5]" />
                  </Link>
                );
              })}
            </div>
          )}
        </section>

        <section className="vc-glass-panel rounded-2xl p-5 lg:col-span-3">
          <h2 className="mb-4 text-base font-bold text-[#F8F7FC]">Quick Actions</h2>
          <div className="grid grid-cols-2 gap-2.5 lg:grid-cols-1 lg:gap-2">
            <button
              type="button"
              onClick={() => navigate('/fuel')}
              className="flex min-h-[44px] w-full items-center gap-2.5 rounded-xl border border-[#FF278B]/45 bg-gradient-to-r from-[#FF278B]/20 to-[#762BFF]/20 px-3 py-2.5 text-left text-xs font-semibold text-[#F8F7FC] transition hover:border-[#FF278B] sm:px-3.5"
            >
              <Fuel className="h-4 w-4 shrink-0 text-[#FF278B]" />
              <span className="truncate">Log Fuel</span>
            </button>
            <button
              type="button"
              onClick={() => navigate('/maintenance')}
              className="flex min-h-[44px] w-full items-center gap-2.5 rounded-xl border border-white/10 bg-[#171027]/75 px-3 py-2.5 text-left text-xs font-semibold text-[#F8F7FC] transition hover:border-[#762BFF]/60 hover:bg-[#171027] sm:px-3.5"
            >
              <Wrench className="h-4 w-4 shrink-0 text-[#FFB547]" />
              <span className="truncate">Add Maintenance</span>
            </button>
            <button
              type="button"
              onClick={() => navigate('/expenses')}
              className="flex min-h-[44px] w-full items-center gap-2.5 rounded-xl border border-white/10 bg-[#171027]/75 px-3 py-2.5 text-left text-xs font-semibold text-[#F8F7FC] transition hover:border-[#762BFF]/60 hover:bg-[#171027] sm:px-3.5"
            >
              <Receipt className="h-4 w-4 shrink-0 text-[#FF7847]" />
              <span className="truncate">Add Expense</span>
            </button>
            <button
              type="button"
              onClick={() => navigate('/documents')}
              className="flex min-h-[44px] w-full items-center gap-2.5 rounded-xl border border-white/10 bg-[#171027]/75 px-3 py-2.5 text-left text-xs font-semibold text-[#F8F7FC] transition hover:border-[#762BFF]/60 hover:bg-[#171027] sm:px-3.5"
            >
              <FileUp className="h-4 w-4 shrink-0 text-[#35D9E8]" />
              <span className="truncate">Upload Document</span>
            </button>
            <button
              type="button"
              onClick={() => navigate('/reminders')}
              className="col-span-2 flex min-h-[44px] w-full items-center gap-2.5 rounded-xl border border-white/10 bg-[#171027]/75 px-3 py-2.5 text-left text-xs font-semibold text-[#F8F7FC] transition hover:border-[#762BFF]/60 hover:bg-[#171027] sm:px-3.5 lg:col-span-1"
            >
              <Radar className="h-4 w-4 shrink-0 text-[#42D99A]" />
              <span className="truncate">Create Reminder</span>
            </button>
          </div>
        </section>
      </div>

      {/* Bottom 3 Neon Charts Row */}
      <div className="grid gap-5 lg:grid-cols-3">
        <section className="vc-glass-panel rounded-2xl p-5">
          <div className="mb-3 flex items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <Fuel className="h-4 w-4 text-[#FF278B]" />
              <h3 className="text-sm font-bold text-[#F8F7FC]">Fuel Consumption</h3>
            </div>
            <span className="rounded-lg border border-white/10 bg-[#171027] px-2 py-0.5 text-[11px] font-medium text-[#FFB17A]">
              {fuelTrends?.averageEfficiency != null
                ? `${Number(fuelTrends.averageEfficiency).toFixed(1)} ${distUnit}/${volUnit}`
                : 'Mileage Trends'}
            </span>
          </div>
          <FuelConsumptionChart
            points={fuelTrends?.points ?? []}
            unitLabel={`${distUnit}/${volUnit}`}
          />
        </section>

        <section className="vc-glass-panel rounded-2xl p-5">
          <div className="mb-3 flex items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <Wallet className="h-4 w-4 text-[#FF7847]" />
              <h3 className="text-sm font-bold text-[#F8F7FC]">
                {period === 'annual' ? 'Annual Expenses' : 'Monthly Expenses'}
              </h3>
            </div>
            <span className="rounded-lg border border-white/10 bg-[#171027] px-2 py-0.5 text-[11px] font-medium text-[#F8F7FC]">
              {currency} {Math.round(Number(dashboard.totalOwnershipSpend)).toLocaleString()}
            </span>
          </div>
          <MonthlyExpensesBarChart series={dashboard.timeSeries} currency={currency} />
        </section>

        <section className="vc-glass-panel rounded-2xl p-5">
          <div className="mb-3 flex items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <Layers className="h-4 w-4 text-[#35D9E8]" />
              <h3 className="text-sm font-bold text-[#F8F7FC]">Expense Breakdown</h3>
            </div>
            <span className="rounded-lg border border-white/10 bg-[#171027] px-2 py-0.5 text-[11px] font-medium text-[#A6A0B5]">
              By Category
            </span>
          </div>
          <ExpenseBreakdownDonutChart
            spendByCategory={dashboard.spendByCategory}
            currency={currency}
          />
        </section>
      </div>

      {/* Compliance Status Matrix */}
      <section className="vc-glass-panel rounded-2xl p-5">
        <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <ShieldCheck className="h-4 w-4 text-[#42D99A]" />
            <h3 className="text-sm font-bold text-[#F8F7FC]">Insurance &amp; PUC Compliance</h3>
          </div>
          <span className="text-xs text-[#A6A0B5]">
            Owner-logged &amp; imported records with expiry visibility
          </span>
        </div>

        {dashboard.complianceOverview.length === 0 ? (
          <p className="text-xs text-[#A6A0B5]">Add a vehicle to track Insurance and PUC readiness.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b border-white/10 text-[#A6A0B5]">
                <tr>
                  <th className="px-3 py-2.5 font-semibold">Vehicle</th>
                  <th className="px-3 py-2.5 font-semibold">Insurance Policy</th>
                  <th className="px-3 py-2.5 font-semibold">Source</th>
                  <th className="px-3 py-2.5 font-semibold">PUC Certificate</th>
                  <th className="px-3 py-2.5 font-semibold">Source</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/5">
                {dashboard.complianceOverview.map((row) => (
                  <tr key={row.vehicleId} className="hover:bg-white/[0.03]">
                    <td className="px-3 py-3">
                      <Link
                        to={`/vehicles/${row.vehicleId}`}
                        className="font-semibold text-[#FF278B] hover:underline"
                      >
                        {row.displayName}
                      </Link>
                      <span className="ml-2 font-mono text-[11px] text-[#35D9E8]">
                        {row.registrationNumber}
                      </span>
                    </td>
                    <td className="px-3 py-3">
                      {row.insuranceExpiryDate ? (
                        <div>
                          <div className="font-medium text-[#F8F7FC]">{row.insurerName}</div>
                          <div className="text-[11px] text-[#A6A0B5]">
                            Expires {row.insuranceExpiryDate}
                          </div>
                        </div>
                      ) : (
                        <span className="text-[#A6A0B5]/60">No policy</span>
                      )}
                    </td>
                    <td className="px-3 py-3">
                      <VerificationBadge
                        status={row.insuranceVerificationStatus}
                        source={row.insuranceVerificationSource}
                        verifiedAt={row.insuranceVerifiedAt}
                      />
                    </td>
                    <td className="px-3 py-3">
                      {row.pucExpiryDate ? (
                        <div>
                          <div className="font-medium text-[#F8F7FC]">
                            {row.pucEmissionResult ?? 'PASS'}
                          </div>
                          <div className="text-[11px] text-[#A6A0B5]">
                            Expires {row.pucExpiryDate}
                          </div>
                        </div>
                      ) : (
                        <span className="text-[#A6A0B5]/60">No PUC</span>
                      )}
                    </td>
                    <td className="px-3 py-3">
                      <VerificationBadge
                        status={row.pucVerificationStatus}
                        source={row.pucVerificationSource}
                        verifiedAt={row.pucVerifiedAt}
                      />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {showAddModal && activeAccountId && (
        <AddVehicleModal
          accountId={activeAccountId}
          onClose={() => setShowAddModal(false)}
          onCreated={async () => {
            setShowAddModal(false);
            await Promise.all([
              queryClient.invalidateQueries({ queryKey: ['vehicles'] }),
              queryClient.invalidateQueries({ queryKey: ['dashboard-analytics'] }),
            ]);
          }}
        />
      )}
    </div>
  );
}
