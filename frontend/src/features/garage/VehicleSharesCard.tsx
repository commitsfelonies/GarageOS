import { useState, type FormEvent } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Shield, Trash2 } from 'lucide-react';
import { ApiClientError } from '../../api/client';
import { accountsApi, vehiclesApi } from '../../api/endpoints';
import type { VehicleShareAccessLevel } from '../../api/types';

interface VehicleSharesCardProps {
  vehicleId: string;
  accountId: string;
  canAdmin: boolean;
}

const ACCESS_OPTIONS: Array<{ value: VehicleShareAccessLevel; label: string }> = [
  { value: 'READ', label: 'READ (View Only)' },
  { value: 'WRITE', label: 'WRITE (Log Fuel/Maint/Exp)' },
  { value: 'ADMIN', label: 'ADMIN (Full Vehicle Control)' },
  { value: 'NONE', label: 'NONE (Hide This Vehicle)' },
];

export function VehicleSharesCard({ vehicleId, accountId, canAdmin }: VehicleSharesCardProps) {
  const queryClient = useQueryClient();
  const [selectedUserId, setSelectedUserId] = useState('');
  const [accessLevel, setAccessLevel] = useState<VehicleShareAccessLevel>('READ');
  const [error, setError] = useState<string | null>(null);

  const { data: shares = [] } = useQuery({
    queryKey: ['vehicle-shares', vehicleId],
    queryFn: () => vehiclesApi.listShares(vehicleId),
    enabled: canAdmin,
  });

  const { data: members = [] } = useQuery({
    queryKey: ['account-members', accountId],
    queryFn: () => accountsApi.listMembers(accountId),
    enabled: canAdmin,
  });

  if (!canAdmin) {
    return null;
  }

  const nonOwnerMembers = members.filter((m) => m.role !== 'OWNER');

  const handleSaveShare = async (e: FormEvent) => {
    e.preventDefault();
    if (!selectedUserId) return;
    setError(null);
    try {
      await vehiclesApi.upsertShare(vehicleId, {
        userId: selectedUserId,
        accessLevel,
      });
      setSelectedUserId('');
      await queryClient.invalidateQueries({ queryKey: ['vehicle-shares', vehicleId] });
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to update vehicle share');
    }
  };

  const handleRemove = async (userId: string) => {
    await vehiclesApi.removeShare(vehicleId, userId);
    await queryClient.invalidateQueries({ queryKey: ['vehicle-shares', vehicleId] });
  };

  return (
    <section className="rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-5">
      <div className="flex items-center gap-2 text-[#A6A0B5]">
        <Shield className="h-4 w-4 text-[#FF278B]" />
        <h3 className="text-sm font-semibold uppercase tracking-wider">Per-Vehicle Sharing</h3>
      </div>
      <p className="mt-1 text-xs text-[#A6A0B5]">
        Override a family or team member&rsquo;s default account role specifically for this vehicle.
      </p>

      {shares.length > 0 && (
        <ul className="mt-3 space-y-2">
          {shares.map((s) => (
            <li
              key={s.id}
              className="flex items-center justify-between rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 px-3 py-2 text-xs"
            >
              <div>
                <div className="font-medium text-[#F8F7FC]">{s.userName}</div>
                <div className="text-[10px] text-[#A6A0B5]">{s.userEmail}</div>
              </div>
              <div className="flex items-center gap-2">
                <span className="rounded bg-[#171027] px-1.5 py-0.5 text-[10px] font-medium text-[#FF278B]">
                  {s.accessLevel}
                </span>
                <button
                  type="button"
                  onClick={() => void handleRemove(s.userId)}
                  className="text-[#A6A0B5] hover:text-[#FF4D68]"
                  title="Reset to account default role"
                >
                  <Trash2 className="h-3.5 w-3.5" />
                </button>
              </div>
            </li>
          ))}
        </ul>
      )}

      {nonOwnerMembers.length === 0 ? (
        <p className="mt-3 text-xs text-[#A6A0B5]">
          Invite co-owners, drivers, or viewers on the Accounts page to customize per-vehicle permissions.
        </p>
      ) : (
        <form onSubmit={handleSaveShare} className="mt-3 space-y-2 border-t border-[#762BFF]/25 pt-3">
          <select
            required
            value={selectedUserId}
            onChange={(e) => setSelectedUserId(e.target.value)}
            className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-xs text-[#F8F7FC]"
          >
            <option value="">Select account member...</option>
            {nonOwnerMembers.map((m) => (
              <option key={m.userId} value={m.userId}>
                {m.fullName} ({m.role})
              </option>
            ))}
          </select>
          <select
            value={accessLevel}
            onChange={(e) => setAccessLevel(e.target.value as VehicleShareAccessLevel)}
            className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-xs text-[#F8F7FC]"
          >
            {ACCESS_OPTIONS.map((opt) => (
              <option key={opt.value} value={opt.value}>
                {opt.label}
              </option>
            ))}
          </select>
          {error && <p className="text-xs text-[#FF4D68]">{error}</p>}
          <button
            type="submit"
            className="w-full rounded-xl border border-[#762BFF]/35 bg-[#FF278B]/15 px-3 py-2 text-xs font-medium text-sky-200 hover:bg-gradient-to-r from-[#FF278B] to-[#762BFF]/25"
          >
            Save Vehicle Access Override
          </button>
        </form>
      )}
    </section>
  );
}
