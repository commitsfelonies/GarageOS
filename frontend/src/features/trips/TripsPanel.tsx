import { useState, type FormEvent } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { MapPin, Plus, Route, Trash2, X } from 'lucide-react';
import { ApiClientError } from '../../api/client';
import { tripsApi } from '../../api/endpoints';
import type { TripPurpose } from '../../api/types';
import { ModalPortal } from '../../components/ModalPortal';

interface TripsPanelProps {
  vehicleId: string;
  currentOdometer: number;
  currencyCode: string;
  distanceUnit: string;
}

const PURPOSES: TripPurpose[] = [
  'PERSONAL',
  'BUSINESS',
  'COMMUTE',
  'HIGHWAY_TOUR',
  'DELIVERY',
  'OTHER',
];

export function TripsPanel({
  vehicleId,
  currentOdometer,
  currencyCode,
  distanceUnit,
}: TripsPanelProps) {
  const queryClient = useQueryClient();
  const [modalOpen, setModalOpen] = useState(false);

  const [purpose, setPurpose] = useState<TripPurpose>('PERSONAL');
  const [origin, setOrigin] = useState('');
  const [destination, setDestination] = useState('');
  const [tripDate, setTripDate] = useState(new Date().toISOString().slice(0, 10));
  const [startOdometer, setStartOdometer] = useState(String(currentOdometer));
  const [endOdometer, setEndOdometer] = useState('');
  const [fuelCost, setFuelCost] = useState('');
  const [otherTripExpense, setOtherTripExpense] = useState('');
  const [syncOtherToLedger, setSyncOtherToLedger] = useState(false);
  const [notes, setNotes] = useState('');
  const [error, setError] = useState<string | null>(null);

  const { data: trips = [] } = useQuery({
    queryKey: ['vehicle-trips', vehicleId],
    queryFn: () => tripsApi.list(vehicleId),
  });

  const invalidateAll = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['vehicle-trips', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['vehicle', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['odometer-logs', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['vehicle-expenses', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['vehicle-tco', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['dashboard-analytics'] }),
    ]);
  };

  const handleSaveTrip = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    try {
      await tripsApi.create(vehicleId, {
        purpose,
        origin: origin.trim(),
        destination: destination.trim(),
        tripDate,
        startOdometer: Number(startOdometer),
        endOdometer: endOdometer ? Number(endOdometer) : undefined,
        fuelCost: fuelCost ? Number(fuelCost) : 0,
        otherTripExpense: otherTripExpense ? Number(otherTripExpense) : 0,
        recordOtherExpenseInLedger: syncOtherToLedger,
        notes: notes.trim() || undefined,
      });
      setModalOpen(false);
      setOrigin('');
      setDestination('');
      setEndOdometer('');
      setFuelCost('');
      setOtherTripExpense('');
      setSyncOtherToLedger(false);
      setNotes('');
      await invalidateAll();
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to log trip');
    }
  };

  const handleDeleteTrip = async (tripId: string) => {
    await tripsApi.delete(vehicleId, tripId);
    await invalidateAll();
  };

  const totalTripDist = trips.reduce((sum, t) => sum + t.distanceKm, 0);

  return (
    <section className="space-y-4 rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <div className="flex items-center gap-2">
            <Route className="h-4 w-4 text-[#FF278B]" />
            <h3 className="text-sm font-semibold uppercase tracking-wider text-[#A6A0B5]">
              Trip Logs &amp; Journey History
            </h3>
          </div>
          {trips.length > 0 && (
            <p className="mt-1 text-xs text-[#A6A0B5]">
              {trips.length} trip(s) · {totalTripDist.toLocaleString()} {distanceUnit.toLowerCase()} total tracked journeys
            </p>
          )}
        </div>

        <button
          type="button"
          onClick={() => {
            setStartOdometer(String(currentOdometer));
            setError(null);
            setModalOpen(true);
          }}
          className="inline-flex items-center gap-1.5 rounded-xl bg-gradient-to-r from-[#FF278B] to-[#762BFF] px-3.5 py-2 text-xs font-semibold text-white hover:brightness-110"
        >
          <Plus className="h-3.5 w-3.5" />
          Log Trip
        </button>
      </div>

      {trips.length === 0 ? (
        <p className="text-sm text-[#A6A0B5]">
          No journeys logged yet. Record trips to track route distance, odometer deltas, and trip costs.
        </p>
      ) : (
        <div className="space-y-2.5">
          {trips.map((trip) => (
            <div
              key={trip.id}
              className="flex flex-wrap items-start justify-between gap-3 rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-4 text-xs"
            >
              <div>
                <div className="flex flex-wrap items-center gap-2">
                  <span className="inline-flex items-center gap-1 font-semibold text-[#F8F7FC]">
                    <MapPin className="h-3.5 w-3.5 text-[#FF278B]" />
                    {trip.origin} → {trip.destination}
                  </span>
                  <span className="rounded bg-[#171027] px-1.5 py-0.5 text-[10px] text-[#FF278B]">
                    {trip.purpose}
                  </span>
                  <span className="text-[#A6A0B5]">{trip.tripDate}</span>
                </div>
                <p className="mt-1 text-[#A6A0B5]">
                  {trip.startOdometer.toLocaleString()} →{' '}
                  {trip.endOdometer != null ? trip.endOdometer.toLocaleString() : '?'} {distanceUnit.toLowerCase()} ·{' '}
                  <strong className="text-[#F8F7FC]">
                    {trip.distanceKm.toLocaleString()} {distanceUnit.toLowerCase()}
                  </strong>
                  {Number(trip.fuelCost) > 0
                    ? ` · Fuel est. ${currencyCode} ${Number(trip.fuelCost).toFixed(2)}`
                    : ''}
                  {Number(trip.otherTripExpense) > 0
                    ? ` · Other ${currencyCode} ${Number(trip.otherTripExpense).toFixed(2)}${
                        trip.recordOtherExpenseInLedger ? ' (synced)' : ''
                      }`
                    : ''}
                </p>
                {trip.notes && <p className="mt-1 text-[11px] text-[#A6A0B5]">{trip.notes}</p>}
              </div>

              <button
                type="button"
                onClick={() => void handleDeleteTrip(trip.id)}
                className="text-[#A6A0B5] hover:text-[#FF4D68]"
                title="Delete trip"
              >
                <Trash2 className="h-3.5 w-3.5" />
              </button>
            </div>
          ))}
        </div>
      )}

      {modalOpen && (
        <ModalPortal>
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#09070F]/80 p-3 backdrop-blur-sm sm:p-4">
          <div className="max-h-[90dvh] w-full max-w-lg overflow-y-auto overscroll-contain rounded-2xl border border-[#762BFF]/25 bg-[#111426] p-5 shadow-2xl sm:p-6">
            <div className="mb-4 flex items-center justify-between">
              <h4 className="text-base font-semibold text-[#F8F7FC]">Log Journey / Trip</h4>
              <button
                type="button"
                onClick={() => setModalOpen(false)}
                className="rounded-lg p-1 text-[#A6A0B5] hover:bg-[#171027] hover:text-[#F8F7FC]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <form onSubmit={handleSaveTrip} className="grid gap-3.5 sm:grid-cols-2">
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Starting Location *</label>
                <input
                  required
                  value={origin}
                  onChange={(e) => setOrigin(e.target.value)}
                  placeholder="Pune"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Destination *</label>
                <input
                  required
                  value={destination}
                  onChange={(e) => setDestination(e.target.value)}
                  placeholder="Lonavala"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Trip Date *</label>
                <input
                  type="date"
                  required
                  value={tripDate}
                  onChange={(e) => setTripDate(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Purpose</label>
                <select
                  value={purpose}
                  onChange={(e) => setPurpose(e.target.value as TripPurpose)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                >
                  {PURPOSES.map((p) => (
                    <option key={p} value={p}>
                      {p.replace(/_/g, ' ')}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Start Odometer ({distanceUnit.toLowerCase()}) *
                </label>
                <input
                  type="number"
                  required
                  min={0}
                  value={startOdometer}
                  onChange={(e) => setStartOdometer(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  End Odometer ({distanceUnit.toLowerCase()})
                </label>
                <input
                  type="number"
                  min={Number(startOdometer || 0)}
                  value={endOdometer}
                  onChange={(e) => setEndOdometer(e.target.value)}
                  placeholder="Updates vehicle odometer"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Est. Trip Fuel Cost ({currencyCode})
                </label>
                <input
                  type="number"
                  min={0}
                  step="0.01"
                  value={fuelCost}
                  onChange={(e) => setFuelCost(e.target.value)}
                  placeholder="Optional note (log refills in Fuel)"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Other Trip Expenses ({currencyCode})
                </label>
                <input
                  type="number"
                  min={0}
                  step="0.01"
                  value={otherTripExpense}
                  onChange={(e) => setOtherTripExpense(e.target.value)}
                  placeholder="Tolls / parking"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <label className="sm:col-span-2 flex items-center gap-2 text-xs text-[#A6A0B5]">
                <input
                  type="checkbox"
                  checked={syncOtherToLedger}
                  onChange={(e) => setSyncOtherToLedger(e.target.checked)}
                  className="h-4 w-4 rounded border-[#762BFF]/40 bg-[#111426] accent-sky-500"
                />
                Sync &ldquo;Other Trip Expenses&rdquo; to unified Expense Ledger (leave unchecked if tolls were logged via Add Expense)
              </label>

              <div className="sm:col-span-2">
                <label className="mb-1 block text-xs text-[#A6A0B5]">Trip Notes</label>
                <textarea
                  rows={2}
                  value={notes}
                  onChange={(e) => setNotes(e.target.value)}
                  placeholder="Expressway weekend drive..."
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              {error && (
                <div className="sm:col-span-2 rounded-xl border border-[#FF4D68]/40 bg-[#FF4D68]/15 px-3 py-2 text-xs text-[#FF4D68]">
                  {error}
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
                  className="rounded-xl bg-gradient-to-r from-[#FF278B] to-[#762BFF] px-4 py-2 text-xs font-semibold text-white hover:brightness-110"
                >
                  Save Trip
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
