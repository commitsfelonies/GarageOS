import { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Bell, CarFront, Fuel, Gauge, Plus, Search, Settings2 } from 'lucide-react';
import { documentsApi, remindersApi, vehiclesApi } from '../../api/endpoints';
import type { Vehicle } from '../../api/types';
import { useAuth } from '../auth/authContextValue';
import { AddVehicleModal } from './AddVehicleModal';

function VehicleThumbnail({ vehicle }: { vehicle: Vehicle }) {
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
        className="h-40 w-full rounded-xl border border-[#762BFF]/30 object-cover"
      />
    );
  }

  return (
    <div className="flex h-40 w-full items-center justify-center rounded-xl border border-[#762BFF]/25 bg-gradient-to-br from-[#09070F] to-[#171027] text-[#FF278B]">
      <CarFront className="h-11 w-11 opacity-85" />
    </div>
  );
}

export function GaragePage() {
  const { activeAccount, activeAccountId } = useAuth();
  const queryClient = useQueryClient();
  const [showAddModal, setShowAddModal] = useState(false);
  const [searchTerm, setSearchTerm] = useState('');
  const [statusFilter, setStatusFilter] = useState<'ALL' | 'ACTIVE' | 'ARCHIVED'>('ALL');

  const { data: vehicles = [], isLoading } = useQuery({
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

  const canWrite =
    activeAccount?.role === 'OWNER' ||
    activeAccount?.role === 'CO_OWNER' ||
    activeAccount?.role === 'FLEET_ADMIN' ||
    activeAccount?.role === 'DRIVER';

  const activeVehiclesCount = vehicles.filter((v) => v.status === 'ACTIVE').length;

  const filteredVehicles = useMemo(() => {
    const q = searchTerm.trim().toLowerCase();
    return vehicles.filter((v) => {
      if (statusFilter !== 'ALL' && v.status !== statusFilter) return false;
      if (!q) return true;
      return `${v.manufacturer} ${v.model} ${v.nickname ?? ''} ${v.registrationNumber} ${v.fuelType}`
        .toLowerCase()
        .includes(q);
    });
  }, [vehicles, searchTerm, statusFilter]);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[#F8F7FC]">
            Vehicles &amp; Fleet Directory
          </h1>
          <p className="mt-0.5 text-sm text-[#A6A0B5]">
            {activeVehiclesCount} active vehicle{activeVehiclesCount === 1 ? '' : 's'} in{' '}
            <strong className="text-[#F8F7FC]">{activeAccount?.name}</strong> ({activeAccount?.role ?? 'OWNER'})
          </p>
        </div>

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
      </div>

      {/* Filter & Search Bar */}
      <div className="vc-glass-panel flex flex-wrap items-center justify-between gap-3 rounded-2xl p-3.5">
        <div className="relative min-w-60 flex-1">
          <Search className="pointer-events-none absolute top-2.5 left-3 h-4 w-4 text-[#A6A0B5]" />
          <input
            type="text"
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
            placeholder="Filter by model, registration number, or fuel type..."
            className="w-full rounded-xl border border-[#762BFF]/35 bg-[#09070F]/80 py-2 pr-3 pl-9 text-sm text-[#F8F7FC] placeholder-[#A6A0B5]/65 focus:border-[#FF278B] focus:outline-none"
          />
        </div>

        <div className="inline-flex rounded-xl border border-white/10 bg-[#09070F]/80 p-1 text-xs">
          {(['ALL', 'ACTIVE', 'ARCHIVED'] as const).map((tab) => (
            <button
              key={tab}
              type="button"
              onClick={() => setStatusFilter(tab)}
              className={`rounded-lg px-3 py-1.5 font-semibold transition ${
                statusFilter === tab
                  ? 'bg-gradient-to-r from-[#FF278B]/25 to-[#762BFF]/30 text-[#F8F7FC] ring-1 ring-[#FF278B]/40'
                  : 'text-[#A6A0B5] hover:text-[#F8F7FC]'
              }`}
            >
              {tab === 'ALL' ? `All (${vehicles.length})` : tab}
            </button>
          ))}
        </div>
      </div>

      {upcomingReminders.length > 0 && (
        <section className="rounded-2xl border border-[#FFB547]/35 bg-[#FFB547]/8 p-4">
          <div className="mb-2.5 flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-[#FFB547]">
            <Bell className="h-3.5 w-3.5" />
            Upcoming Maintenance &amp; Compliance Alerts ({upcomingReminders.length})
          </div>
          <div className="grid gap-2.5 sm:grid-cols-2 lg:grid-cols-3">
            {upcomingReminders.slice(0, 6).map((rem) => (
              <Link
                key={rem.id}
                to={`/vehicles/${rem.vehicleId}`}
                className="flex items-center justify-between rounded-xl border border-white/10 bg-[#09070F]/80 px-3.5 py-2.5 text-xs hover:border-[#FF278B]/50"
              >
                <div className="min-w-0">
                  <div className="truncate font-semibold text-[#F8F7FC]">{rem.title}</div>
                  <div className="text-[11px] text-[#A6A0B5]">
                    {rem.vehicleDisplayName} ({rem.registrationNumber})
                  </div>
                </div>
                <span
                  className={`ml-2 shrink-0 rounded-full px-2 py-0.5 text-[10px] font-semibold ${
                    rem.status === 'DUE'
                      ? 'bg-[#FF4D68]/20 text-[#FF4D68]'
                      : 'bg-[#762BFF]/20 text-[#35D9E8]'
                  }`}
                >
                  {rem.status === 'DUE' ? 'DUE' : rem.dueDate || `${rem.dueOdometer} km`}
                </span>
              </Link>
            ))}
          </div>
        </section>
      )}

      {isLoading ? (
        <div className="vc-glass-panel rounded-2xl p-10 text-center text-sm text-[#A6A0B5]">
          Loading vehicles...
        </div>
      ) : filteredVehicles.length === 0 ? (
        <div className="vc-glass-panel rounded-2xl border-dashed p-12 text-center">
          <CarFront className="mx-auto h-10 w-10 text-[#FF278B]" />
          <h3 className="mt-3 text-base font-semibold text-[#F8F7FC]">
            {vehicles.length === 0 ? 'Your garage is empty' : 'No matching vehicles'}
          </h3>
          <p className="mt-1 text-sm text-[#A6A0B5]">
            {vehicles.length === 0
              ? 'Register your first car or two-wheeler to track service logs, fuel efficiency, and compliance.'
              : 'Try adjusting your search query or status filter.'}
          </p>
          {vehicles.length === 0 && canWrite && activeAccountId && (
            <button
              type="button"
              onClick={() => setShowAddModal(true)}
              className="mt-5 inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-semibold vc-btn-primary"
            >
              <Plus className="h-4 w-4" />
              Register First Vehicle
            </button>
          )}
        </div>
      ) : (
        <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {filteredVehicles.map((vehicle) => (
            <Link
              key={vehicle.id}
              to={`/vehicles/${vehicle.id}`}
              className="vc-glass-panel group rounded-2xl p-4 transition hover:-translate-y-0.5 hover:border-[#FF278B]/55"
            >
              <VehicleThumbnail vehicle={vehicle} />

              <div className="mt-4 flex items-start justify-between gap-2">
                <div className="min-w-0">
                  <h3 className="truncate font-bold text-[#F8F7FC] group-hover:text-[#FF278B]">
                    {vehicle.nickname || `${vehicle.manufacturer} ${vehicle.model}`}
                  </h3>
                  <p className="truncate text-xs text-[#A6A0B5]">
                    {vehicle.manufacturingYear} {vehicle.manufacturer} {vehicle.model}
                    {vehicle.variant ? ` · ${vehicle.variant}` : ''}
                  </p>
                </div>
                <span className="shrink-0 rounded-lg border border-[#35D9E8]/35 bg-[#35D9E8]/10 px-2 py-0.5 font-mono text-xs font-semibold text-[#35D9E8]">
                  {vehicle.registrationNumber}
                </span>
              </div>

              <div className="mt-4 grid grid-cols-3 gap-2 border-t border-white/10 pt-3 text-xs text-[#A6A0B5]">
                <div className="flex items-center gap-1.5">
                  <Gauge className="h-3.5 w-3.5 text-[#42D99A]" />
                  <span className="truncate font-medium text-[#F8F7FC]">
                    {vehicle.currentOdometer.toLocaleString()} km
                  </span>
                </div>
                <div className="flex items-center gap-1.5">
                  <Fuel className="h-3.5 w-3.5 text-[#FF7847]" />
                  <span className="truncate">{vehicle.fuelType}</span>
                </div>
                <div className="flex items-center gap-1.5">
                  <Settings2 className="h-3.5 w-3.5 text-[#762BFF]" />
                  <span className="truncate">{vehicle.transmission}</span>
                </div>
              </div>
            </Link>
          ))}
        </div>
      )}

      {showAddModal && activeAccountId && (
        <AddVehicleModal
          accountId={activeAccountId}
          onClose={() => setShowAddModal(false)}
          onCreated={async () => {
            setShowAddModal(false);
            await queryClient.invalidateQueries({ queryKey: ['vehicles'] });
            await queryClient.invalidateQueries({ queryKey: ['dashboard-analytics'] });
          }}
        />
      )}
    </div>
  );
}
