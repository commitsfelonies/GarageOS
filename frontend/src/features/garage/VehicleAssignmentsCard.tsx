import { useState, type FormEvent } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { UserCheck, UserMinus } from 'lucide-react';
import { ApiClientError } from '../../api/client';
import { accountsApi, vehiclesApi } from '../../api/endpoints';
import { useAuth } from '../auth/authContextValue';

interface VehicleAssignmentsCardProps {
  vehicleId: string;
  accountId: string;
}

export function VehicleAssignmentsCard({ vehicleId, accountId }: VehicleAssignmentsCardProps) {
  const { activeAccount } = useAuth();
  const queryClient = useQueryClient();
  const [selectedUserId, setSelectedUserId] = useState('');
  const [notes, setNotes] = useState('');
  const [error, setError] = useState<string | null>(null);

  const canAdmin =
    activeAccount?.role === 'OWNER' ||
    activeAccount?.role === 'CO_OWNER' ||
    activeAccount?.role === 'FLEET_ADMIN';

  const { data: assignments = [] } = useQuery({
    queryKey: ['vehicle-assignments', vehicleId],
    queryFn: () => vehiclesApi.listAssignments(vehicleId),
  });

  const { data: members = [] } = useQuery({
    queryKey: ['account-members', accountId],
    queryFn: () => accountsApi.listMembers(accountId),
    enabled: canAdmin,
  });

  const activeAssignment = assignments.find((a) => a.active);

  const invalidate = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['vehicle-assignments', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['dashboard-analytics'] }),
    ]);
  };

  const handleAssign = async (e: FormEvent) => {
    e.preventDefault();
    if (!selectedUserId) return;
    setError(null);
    try {
      await vehiclesApi.assign(vehicleId, {
        assignedUserId: selectedUserId,
        notes: notes.trim() || undefined,
      });
      setNotes('');
      await invalidate();
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Assignment failed');
    }
  };

  const handleUnassign = async () => {
    await vehiclesApi.unassign(vehicleId);
    await invalidate();
  };

  return (
    <section className="rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-5">
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-[#A6A0B5]">
          <UserCheck className="h-4 w-4 text-[#FF278B]" />
          <h3 className="text-sm font-semibold uppercase tracking-wider">Driver Assignment</h3>
        </div>
        {canAdmin && activeAssignment && (
          <button
            type="button"
            onClick={handleUnassign}
            className="inline-flex items-center gap-1 rounded-lg border border-[#762BFF]/40 px-2 py-1 text-[11px] text-[#A6A0B5] hover:border-rose-400 hover:text-[#FF4D68]"
          >
            <UserMinus className="h-3 w-3" />
            Unassign
          </button>
        )}
      </div>

      {activeAssignment ? (
        <div className="mt-3 rounded-xl border border-[#762BFF]/35 bg-[#FF278B]/15 p-3 text-xs">
          <div className="font-semibold text-[#F8F7FC]">{activeAssignment.assignedUserName}</div>
          <div className="text-[11px] text-[#A6A0B5]">
            Assigned since {activeAssignment.assignedFrom}
            {activeAssignment.notes ? ` · ${activeAssignment.notes}` : ''}
          </div>
        </div>
      ) : (
        <p className="mt-3 text-xs text-[#A6A0B5]">No active driver assigned to this vehicle.</p>
      )}

      {canAdmin && members.length > 0 && (
        <form onSubmit={handleAssign} className="mt-4 space-y-2 border-t border-[#762BFF]/25 pt-3">
          <select
            required
            value={selectedUserId}
            onChange={(e) => setSelectedUserId(e.target.value)}
            className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-xs text-[#F8F7FC]"
          >
            <option value="">Select member / employee...</option>
            {members.map((m) => (
              <option key={m.userId} value={m.userId}>
                {m.fullName} ({m.role})
              </option>
            ))}
          </select>
          <input
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder="Route / assignment note (optional)"
            className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-xs text-[#F8F7FC]"
          />
          {error && <p className="text-xs text-[#FF4D68]">{error}</p>}
          <button
            type="submit"
            className="w-full rounded-xl bg-gradient-to-r from-[#FF278B] to-[#762BFF] px-3 py-2 text-xs font-semibold text-white hover:brightness-110"
          >
            {activeAssignment ? 'Reassign Driver' : 'Assign Driver'}
          </button>
        </form>
      )}

      {assignments.length > 0 && (
        <div className="mt-4 border-t border-[#762BFF]/25 pt-3">
          <h4 className="mb-2 text-[11px] font-medium text-[#A6A0B5]">Assignment History</h4>
          <ul className="space-y-1.5 text-[11px]">
            {assignments.slice(0, 5).map((a) => (
              <li key={a.id} className="flex items-center justify-between text-[#A6A0B5]">
                <span>{a.assignedUserName}</span>
                <span className="text-[#A6A0B5]">
                  {a.assignedFrom} → {a.assignedTo ?? 'Present'}
                </span>
              </li>
            ))}
          </ul>
        </div>
      )}
    </section>
  );
}
