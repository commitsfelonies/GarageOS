import { useState, type FormEvent } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Ambulance, Pencil, PhoneCall, X } from 'lucide-react';
import { ApiClientError } from '../../api/client';
import { vehiclesApi } from '../../api/endpoints';
import { ModalPortal } from '../../components/ModalPortal';

interface EmergencyInfoCardProps {
  vehicleId: string;
}

export function EmergencyInfoCard({ vehicleId }: EmergencyInfoCardProps) {
  const queryClient = useQueryClient();
  const [modalOpen, setModalOpen] = useState(false);

  const [rsaProvider, setRsaProvider] = useState('');
  const [rsaPhone, setRsaPhone] = useState('');
  const [rsaMembershipNumber, setRsaMembershipNumber] = useState('');
  const [insuranceHelpline, setInsuranceHelpline] = useState('');
  const [towingContactName, setTowingContactName] = useState('');
  const [towingPhone, setTowingPhone] = useState('');
  const [emergencyContactName, setEmergencyContactName] = useState('');
  const [emergencyContactPhone, setEmergencyContactPhone] = useState('');
  const [medicalNotes, setMedicalNotes] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const { data: info } = useQuery({
    queryKey: ['vehicle-emergency-info', vehicleId],
    queryFn: () => vehiclesApi.getEmergencyInfo(vehicleId),
  });

  const openModal = () => {
    setRsaProvider(info?.rsaProvider ?? '');
    setRsaPhone(info?.rsaPhone ?? '');
    setRsaMembershipNumber(info?.rsaMembershipNumber ?? '');
    setInsuranceHelpline(info?.insuranceHelpline ?? '');
    setTowingContactName(info?.towingContactName ?? '');
    setTowingPhone(info?.towingPhone ?? '');
    setEmergencyContactName(info?.emergencyContactName ?? '');
    setEmergencyContactPhone(info?.emergencyContactPhone ?? '');
    setMedicalNotes(info?.medicalNotes ?? '');
    setError(null);
    setModalOpen(true);
  };

  const handleSave = async (e: FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setError(null);
    try {
      await vehiclesApi.upsertEmergencyInfo(vehicleId, {
        rsaProvider: rsaProvider.trim() || undefined,
        rsaPhone: rsaPhone.trim() || undefined,
        rsaMembershipNumber: rsaMembershipNumber.trim() || undefined,
        insuranceHelpline: insuranceHelpline.trim() || undefined,
        towingContactName: towingContactName.trim() || undefined,
        towingPhone: towingPhone.trim() || undefined,
        emergencyContactName: emergencyContactName.trim() || undefined,
        emergencyContactPhone: emergencyContactPhone.trim() || undefined,
        medicalNotes: medicalNotes.trim() || undefined,
      });
      setModalOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['vehicle-emergency-info', vehicleId] });
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to save emergency info');
    } finally {
      setSaving(false);
    }
  };

  const hasAnyInfo = Boolean(
    info?.rsaProvider ||
      info?.rsaPhone ||
      info?.insuranceHelpline ||
      info?.towingPhone ||
      info?.emergencyContactPhone ||
      info?.medicalNotes,
  );

  return (
    <section className="rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-5">
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-[#A6A0B5]">
          <Ambulance className="h-4 w-4 text-[#FF4D68]" />
          <h3 className="text-sm font-semibold uppercase tracking-wider">Emergency &amp; RSA</h3>
        </div>
        <button
          type="button"
          onClick={openModal}
          className="inline-flex items-center gap-1 rounded-lg border border-[#762BFF]/40 px-2.5 py-1 text-xs text-[#A6A0B5] hover:border-rose-400 hover:text-[#F8F7FC]"
        >
          <Pencil className="h-3 w-3" />
          {hasAnyInfo ? 'Edit' : 'Set Up'}
        </button>
      </div>

      {!hasAnyInfo ? (
        <p className="mt-3 text-xs text-[#A6A0B5]">
          Store roadside assistance numbers, towing contacts, claims helplines, and family SOS contacts for quick breakdown access.
        </p>
      ) : (
        <div className="mt-3 space-y-2.5 text-xs">
          {(info?.rsaProvider || info?.rsaPhone) && (
            <div className="rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-3">
              <div className="text-[11px] text-[#A6A0B5]">
                Roadside Assistance{info.rsaProvider ? ` · ${info.rsaProvider}` : ''}
              </div>
              {info.rsaMembershipNumber && (
                <div className="mt-0.5 font-mono text-[11px] text-[#A6A0B5]">
                  Plan ID: {info.rsaMembershipNumber}
                </div>
              )}
              {info.rsaPhone && (
                <a
                  href={`tel:${info.rsaPhone}`}
                  className="mt-1 inline-flex items-center gap-1.5 font-semibold text-[#FF4D68] hover:underline"
                >
                  <PhoneCall className="h-3 w-3" />
                  {info.rsaPhone}
                </a>
              )}
            </div>
          )}

          {info?.insuranceHelpline && (
            <div className="flex items-center justify-between rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 px-3 py-2.5">
              <span className="text-[#A6A0B5]">Insurance Claims</span>
              <a
                href={`tel:${info.insuranceHelpline}`}
                className="inline-flex items-center gap-1 font-semibold text-[#FF278B] hover:underline"
              >
                <PhoneCall className="h-3 w-3" />
                {info.insuranceHelpline}
              </a>
            </div>
          )}

          {(info?.towingContactName || info?.towingPhone) && (
            <div className="flex items-center justify-between rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 px-3 py-2.5">
              <span className="text-[#A6A0B5]">{info.towingContactName || 'Towing Dispatch'}</span>
              {info.towingPhone ? (
                <a
                  href={`tel:${info.towingPhone}`}
                  className="inline-flex items-center gap-1 font-semibold text-[#FFB547] hover:underline"
                >
                  <PhoneCall className="h-3 w-3" />
                  {info.towingPhone}
                </a>
              ) : (
                <span className="text-[#A6A0B5]">No number</span>
              )}
            </div>
          )}

          {(info?.emergencyContactName || info?.emergencyContactPhone) && (
            <div className="flex items-center justify-between rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 px-3 py-2.5">
              <span className="text-[#A6A0B5]">
                {info.emergencyContactName || 'Emergency Contact'}
              </span>
              {info.emergencyContactPhone && (
                <a
                  href={`tel:${info.emergencyContactPhone}`}
                  className="inline-flex items-center gap-1 font-semibold text-[#FF278B] hover:underline"
                >
                  <PhoneCall className="h-3 w-3" />
                  {info.emergencyContactPhone}
                </a>
              )}
            </div>
          )}

          {info?.medicalNotes && (
            <p className="rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-3 text-[11px] text-[#A6A0B5]">
              {info.medicalNotes}
            </p>
          )}
        </div>
      )}

      {modalOpen && (
        <ModalPortal>
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#09070F]/80 p-3 backdrop-blur-sm sm:p-4">
          <div className="max-h-[90dvh] w-full max-w-lg overflow-y-auto overscroll-contain rounded-2xl border border-[#762BFF]/25 bg-[#111426] p-5 shadow-2xl sm:p-6">
            <div className="mb-4 flex items-center justify-between">
              <h4 className="text-base font-semibold text-[#F8F7FC]">Emergency &amp; RSA Details</h4>
              <button
                type="button"
                onClick={() => setModalOpen(false)}
                className="rounded-lg p-1 text-[#A6A0B5] hover:bg-[#171027] hover:text-[#F8F7FC]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <form onSubmit={handleSave} className="grid gap-3.5 sm:grid-cols-2">
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">RSA Provider</label>
                <input
                  value={rsaProvider}
                  onChange={(e) => setRsaProvider(e.target.value)}
                  placeholder="Allianz / Manufacturer RSA"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">RSA Helpline Phone</label>
                <input
                  value={rsaPhone}
                  onChange={(e) => setRsaPhone(e.target.value)}
                  placeholder="1800-103-5555"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">RSA Membership / Plan ID</label>
                <input
                  value={rsaMembershipNumber}
                  onChange={(e) => setRsaMembershipNumber(e.target.value)}
                  placeholder="RSA-2026-441"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Insurance Claims Helpline</label>
                <input
                  value={insuranceHelpline}
                  onChange={(e) => setInsuranceHelpline(e.target.value)}
                  placeholder="1800-266-7780"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Towing Contact / Garage</label>
                <input
                  value={towingContactName}
                  onChange={(e) => setTowingContactName(e.target.value)}
                  placeholder="Metro Flatbed Recovery"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Towing Phone</label>
                <input
                  value={towingPhone}
                  onChange={(e) => setTowingPhone(e.target.value)}
                  placeholder="+91 98200 12345"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Personal Emergency Contact</label>
                <input
                  value={emergencyContactName}
                  onChange={(e) => setEmergencyContactName(e.target.value)}
                  placeholder="Spouse / Family Member"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Emergency Phone</label>
                <input
                  value={emergencyContactPhone}
                  onChange={(e) => setEmergencyContactPhone(e.target.value)}
                  placeholder="+91 98111 22334"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div className="sm:col-span-2">
                <label className="mb-1 block text-xs text-[#A6A0B5]">Important Vehicle / SOS Notes</label>
                <textarea
                  rows={2}
                  value={medicalNotes}
                  onChange={(e) => setMedicalNotes(e.target.value)}
                  placeholder="Wheel lock socket in boot, spare key location, battery cutoff notes..."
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
                  disabled={saving}
                  className="rounded-xl bg-[#FF4D68]/150 px-4 py-2 text-xs font-semibold text-[#F8F7FC] hover:bg-rose-400 disabled:opacity-60"
                >
                  {saving ? 'Saving...' : 'Save Emergency Info'}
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
