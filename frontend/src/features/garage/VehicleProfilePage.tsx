import { useState, type ChangeEvent, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { AlertTriangle, ArrowLeft, Camera, Gauge, Trash2, Wrench, X } from 'lucide-react';
import { ApiClientError, uploadPresignedFile } from '../../api/client';
import { documentsApi, vehiclesApi } from '../../api/endpoints';
import type { VehicleDocument } from '../../api/types';
import { ModalPortal } from '../../components/ModalPortal';
import { VehicleHealthScoreCard } from '../analytics/VehicleHealthScoreCard';
import { AssistantPanel } from '../assistant/AssistantPanel';
import { useAuth } from '../auth/authContextValue';
import { CompliancePanel } from '../compliance/CompliancePanel';
import { DocumentVaultPanel } from '../documents/DocumentVaultPanel';
import { ExpensesPanel } from '../expenses/ExpensesPanel';
import { FuelPanel } from '../fuel/FuelPanel';
import { MaintenancePanel } from '../maintenance/MaintenancePanel';
import { ObdPanel } from '../obd/ObdPanel';
import { RemindersPanel } from '../reminders/RemindersPanel';
import { TripsPanel } from '../trips/TripsPanel';
import { EmergencyInfoCard } from './EmergencyInfoCard';
import { ValuationCard } from './ValuationCard';
import { Vehicle3DViewer } from './Vehicle3DViewer';
import { VehicleAssignmentsCard } from './VehicleAssignmentsCard';
import { VehicleSharesCard } from './VehicleSharesCard';

type ProfileTab =
  | 'overview'
  | 'fuel'
  | 'maintenance'
  | 'compliance'
  | 'expenses'
  | 'documents'
  | 'reminders';

const PROFILE_TABS: Array<{ id: ProfileTab; label: string }> = [
  { id: 'overview', label: 'Overview & 3D' },
  { id: 'fuel', label: 'Fuel & Trips' },
  { id: 'maintenance', label: 'Maintenance & OBD' },
  { id: 'compliance', label: 'Insurance & PUC' },
  { id: 'expenses', label: 'Expenses' },
  { id: 'documents', label: 'Documents' },
  { id: 'reminders', label: 'Reminders & Access' },
];

function VehiclePhotoTile({
  vehicleId,
  doc,
  isPrimary,
  onDelete,
}: {
  vehicleId: string;
  doc: VehicleDocument;
  isPrimary: boolean;
  onDelete: (docId: string) => void;
}) {
  const { data } = useQuery({
    queryKey: ['doc-download', vehicleId, doc.id],
    queryFn: () => documentsApi.getDownloadUrl(vehicleId, doc.id),
    staleTime: 60_000,
  });

  return (
    <div className="relative overflow-hidden rounded-xl border border-[#762BFF]/30 bg-[#09070F]/80">
      {data?.downloadUrl ? (
        <img
          src={data.downloadUrl}
          alt={doc.originalFilename}
          className="h-40 w-full object-cover"
        />
      ) : (
        <div className="flex h-40 items-center justify-center bg-[#171027] text-xs text-[#A6A0B5]">
          Loading preview...
        </div>
      )}
      <div className="flex items-center justify-between border-t border-white/10 px-3 py-2 text-xs">
        <span className="truncate font-medium text-[#F8F7FC]">
          {isPrimary ? 'Primary · ' : ''}
          {doc.originalFilename}
        </span>
        <button
          type="button"
          onClick={() => onDelete(doc.id)}
          className="text-[#A6A0B5] hover:text-[#FF4D68]"
          title="Delete photo"
        >
          <Trash2 className="h-3.5 w-3.5" />
        </button>
      </div>
    </div>
  );
}

export function VehicleProfilePage() {
  const { vehicleId } = useParams<{ vehicleId: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { activeAccount } = useAuth();

  const [activeTab, setActiveTab] = useState<ProfileTab>('overview');
  const [newOdometer, setNewOdometer] = useState('');
  const [odometerError, setOdometerError] = useState<string | null>(null);
  const [correctionOpen, setCorrectionOpen] = useState(false);
  const [correctedReading, setCorrectedReading] = useState('');
  const [correctionReason, setCorrectionReason] = useState('');
  const [correctionError, setCorrectionError] = useState<string | null>(null);
  const [uploadError, setUploadError] = useState<string | null>(null);
  const [isUploading, setIsUploading] = useState(false);

  const canAdmin =
    activeAccount?.role === 'OWNER' ||
    activeAccount?.role === 'CO_OWNER' ||
    activeAccount?.role === 'FLEET_ADMIN';

  const { data: vehicle, isLoading } = useQuery({
    queryKey: ['vehicle', vehicleId],
    queryFn: () => vehiclesApi.get(vehicleId!),
    enabled: Boolean(vehicleId),
  });

  const { data: odometerLogs = [] } = useQuery({
    queryKey: ['odometer-logs', vehicleId],
    queryFn: () => vehiclesApi.listOdometerLogs(vehicleId!),
    enabled: Boolean(vehicleId),
  });

  const { data: photos = [] } = useQuery({
    queryKey: ['vehicle-photos', vehicleId],
    queryFn: () => documentsApi.list(vehicleId!, 'VEHICLE_PHOTO'),
    enabled: Boolean(vehicleId),
  });

  const handleOdometerSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!vehicleId) return;
    setOdometerError(null);
    try {
      await vehiclesApi.recordOdometer(vehicleId, Number(newOdometer));
      setNewOdometer('');
      await queryClient.invalidateQueries({ queryKey: ['vehicle', vehicleId] });
      await queryClient.invalidateQueries({ queryKey: ['odometer-logs', vehicleId] });
      await queryClient.invalidateQueries({ queryKey: ['vehicles'] });
    } catch (err) {
      setOdometerError(err instanceof ApiClientError ? err.message : 'Failed to update odometer');
    }
  };

  const handleCorrectionSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!vehicleId) return;
    setCorrectionError(null);
    try {
      await vehiclesApi.correctOdometer(
        vehicleId,
        Number(correctedReading),
        correctionReason.trim(),
      );
      setCorrectionOpen(false);
      setCorrectedReading('');
      setCorrectionReason('');
      await queryClient.invalidateQueries({ queryKey: ['vehicle', vehicleId] });
      await queryClient.invalidateQueries({ queryKey: ['odometer-logs', vehicleId] });
      await queryClient.invalidateQueries({ queryKey: ['vehicles'] });
    } catch (err) {
      setCorrectionError(
        err instanceof ApiClientError ? err.message : 'Failed to apply odometer correction',
      );
    }
  };

  const handlePhotoUpload = async (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file || !vehicleId) return;
    setUploadError(null);
    setIsUploading(true);

    try {
      const presigned = await documentsApi.requestUploadUrl(vehicleId, {
        docType: 'VEHICLE_PHOTO',
        originalFilename: file.name,
        mimeType: file.type,
        sizeBytes: file.size,
      });

      const uploadResponse = await uploadPresignedFile(presigned.uploadUrl, file);

      if (!uploadResponse.ok) {
        throw new Error('Object storage upload failed');
      }

      await documentsApi.confirmUpload(vehicleId, presigned.documentId, photos.length === 0);
      await queryClient.invalidateQueries({ queryKey: ['vehicle-photos', vehicleId] });
      await queryClient.invalidateQueries({ queryKey: ['vehicle', vehicleId] });
      await queryClient.invalidateQueries({ queryKey: ['vehicles'] });
    } catch (err) {
      setUploadError(err instanceof Error ? err.message : 'Photo upload failed');
    } finally {
      setIsUploading(false);
      e.target.value = '';
    }
  };

  const handleDeletePhoto = async (docId: string) => {
    if (!vehicleId) return;
    await documentsApi.delete(vehicleId, docId);
    await queryClient.invalidateQueries({ queryKey: ['vehicle-photos', vehicleId] });
    await queryClient.invalidateQueries({ queryKey: ['vehicle', vehicleId] });
  };

  const handleArchiveVehicle = async () => {
    if (!vehicleId) return;
    await vehiclesApi.archive(vehicleId);
    await queryClient.invalidateQueries({ queryKey: ['vehicles'] });
    navigate('/vehicles');
  };

  if (isLoading || !vehicle) {
    return (
      <div className="vc-glass-panel rounded-2xl p-10 text-center text-sm text-[#A6A0B5]">
        Loading vehicle profile...
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* Header Bar */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <Link
            to="/vehicles"
            className="rounded-xl border border-[#762BFF]/35 bg-[#171027]/80 p-2 text-[#A6A0B5] transition hover:border-[#FF278B]/50 hover:text-[#F8F7FC]"
          >
            <ArrowLeft className="h-4 w-4" />
          </Link>
          <div>
            <div className="flex flex-wrap items-center gap-2.5">
              <h1 className="text-2xl font-bold tracking-tight text-[#F8F7FC]">
                {vehicle.nickname || `${vehicle.manufacturer} ${vehicle.model}`}
              </h1>
              <span className="rounded-lg border border-[#35D9E8]/35 bg-[#35D9E8]/10 px-2.5 py-0.5 font-mono text-xs font-semibold text-[#35D9E8]">
                {vehicle.registrationNumber}
              </span>
              <span
                className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                  vehicle.status === 'ACTIVE'
                    ? 'border border-[#42D99A]/35 bg-[#42D99A]/15 text-[#42D99A]'
                    : 'bg-white/10 text-[#A6A0B5]'
                }`}
              >
                {vehicle.status}
              </span>
            </div>
            <p className="mt-0.5 text-sm text-[#A6A0B5]">
              {vehicle.manufacturingYear} {vehicle.manufacturer} {vehicle.model}
              {vehicle.variant ? ` · ${vehicle.variant}` : ''} ·{' '}
              {vehicle.currentOdometer.toLocaleString()} km
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={handleArchiveVehicle}
          className="rounded-xl border border-[#FF4D68]/40 bg-[#FF4D68]/12 px-3.5 py-2 text-xs font-semibold text-[#FF4D68] transition hover:bg-[#FF4D68]/20"
        >
          Archive Vehicle
        </button>
      </div>

      {/* Section Tabs */}
      <div className="vc-glass-panel flex flex-wrap gap-1.5 rounded-2xl p-1.5">
        {PROFILE_TABS.map((tab) => (
          <button
            key={tab.id}
            type="button"
            onClick={() => setActiveTab(tab.id)}
            className={`min-h-[40px] rounded-xl px-3.5 py-2 text-xs font-semibold transition sm:px-4 ${
              activeTab === tab.id
                ? 'vc-btn-primary'
                : 'text-[#A6A0B5] hover:bg-[#171027] hover:text-[#F8F7FC]'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {activeTab === 'overview' && (
        <div className="grid gap-6 lg:grid-cols-3">
          <div className="space-y-6 lg:col-span-2">
            <Vehicle3DViewer vehicle={vehicle} />

            <section className="vc-glass-panel rounded-2xl p-5">
              <h3 className="text-xs font-bold uppercase tracking-wider text-[#A6A0B5]">
                Specifications &amp; Registration
              </h3>
              <dl className="mt-4 grid grid-cols-2 gap-4 text-sm sm:grid-cols-3">
                <div>
                  <dt className="text-xs text-[#A6A0B5]">Vehicle Type</dt>
                  <dd className="mt-0.5 font-semibold text-[#F8F7FC]">
                    {vehicle.vehicleType} ({vehicle.bodyStyle})
                  </dd>
                </div>
                <div>
                  <dt className="text-xs text-[#A6A0B5]">Generation</dt>
                  <dd className="mt-0.5 font-semibold text-[#F8F7FC]">
                    {vehicle.generation || 'Standard'}
                  </dd>
                </div>
                <div>
                  <dt className="text-xs text-[#A6A0B5]">Fuel Type</dt>
                  <dd className="mt-0.5 font-semibold text-[#F8F7FC]">{vehicle.fuelType}</dd>
                </div>
                <div>
                  <dt className="text-xs text-[#A6A0B5]">Transmission</dt>
                  <dd className="mt-0.5 font-semibold text-[#F8F7FC]">{vehicle.transmission}</dd>
                </div>
                <div>
                  <dt className="text-xs text-[#A6A0B5]">Exterior Colour</dt>
                  <dd className="mt-0.5 font-semibold text-[#F8F7FC]">
                    {vehicle.exteriorColor || 'Not specified'}
                  </dd>
                </div>
                <div>
                  <dt className="text-xs text-[#A6A0B5]">RTO Region (Parsed)</dt>
                  <dd className="mt-0.5 font-semibold text-[#F8F7FC]">
                    {vehicle.rtoState
                      ? `${vehicle.rtoState}${vehicle.rtoOffice ? ` · ${vehicle.rtoOffice}` : ''}`
                      : 'Not identified'}
                  </dd>
                </div>
                <div>
                  <dt className="text-xs text-[#A6A0B5]">VIN / Chassis</dt>
                  <dd className="mt-0.5 font-mono text-[#F8F7FC]">{vehicle.vin || 'Not set'}</dd>
                </div>
                <div>
                  <dt className="text-xs text-[#A6A0B5]">Purchase Date</dt>
                  <dd className="mt-0.5 text-[#F8F7FC]">{vehicle.purchaseDate || 'Not set'}</dd>
                </div>
                <div>
                  <dt className="text-xs text-[#A6A0B5]">Status</dt>
                  <dd className="mt-0.5 font-semibold text-[#42D99A]">{vehicle.status}</dd>
                </div>
              </dl>
            </section>

            <section className="vc-glass-panel rounded-2xl p-5">
              <div className="flex items-center justify-between">
                <h3 className="text-xs font-bold uppercase tracking-wider text-[#A6A0B5]">
                  Vehicle Photos
                </h3>
                <label className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-[#FF278B]/40 bg-[#FF278B]/12 px-3 py-1.5 text-xs font-semibold text-[#FF278B] transition hover:bg-[#FF278B]/20">
                  <Camera className="h-3.5 w-3.5" />
                  <span>{isUploading ? 'Uploading...' : 'Upload Photo'}</span>
                  <input
                    type="file"
                    accept="image/*"
                    onChange={handlePhotoUpload}
                    disabled={isUploading}
                    className="hidden"
                  />
                </label>
              </div>

              {uploadError && <p className="mt-2 text-xs text-[#FF4D68]">{uploadError}</p>}

              {photos.length === 0 ? (
                <p className="mt-4 text-sm text-[#A6A0B5]">
                  No photos uploaded yet. Photos are stored privately in encrypted S3/MinIO storage.
                </p>
              ) : (
                <div className="mt-4 grid gap-4 sm:grid-cols-2">
                  {photos.map((doc) => (
                    <VehiclePhotoTile
                      key={doc.id}
                      vehicleId={vehicle.id}
                      doc={doc}
                      isPrimary={doc.id === vehicle.primaryPhotoDocId}
                      onDelete={handleDeletePhoto}
                    />
                  ))}
                </div>
              )}
            </section>

            <VehicleHealthScoreCard vehicleId={vehicle.id} />
          </div>

          <div className="space-y-6">
            <section className="vc-glass-panel rounded-2xl p-5">
              <div className="flex items-center justify-between gap-2">
                <div className="flex items-center gap-2 text-[#A6A0B5]">
                  <Gauge className="h-4 w-4 text-[#FF278B]" />
                  <h3 className="text-xs font-bold uppercase tracking-wider">Odometer</h3>
                </div>
                {canAdmin && (
                  <button
                    type="button"
                    onClick={() => {
                      setCorrectedReading(String(vehicle.currentOdometer));
                      setCorrectionReason('');
                      setCorrectionError(null);
                      setCorrectionOpen(true);
                    }}
                    className="inline-flex items-center gap-1 rounded-lg border border-white/10 bg-[#171027] px-2 py-1 text-[11px] font-medium text-[#A6A0B5] hover:border-[#FFB547] hover:text-[#FFB547]"
                    title="Correct odometer reading (Admin)"
                  >
                    <Wrench className="h-3 w-3" />
                    Correct
                  </button>
                )}
              </div>
              <p className="mt-2 text-3xl font-bold text-[#F8F7FC]">
                {vehicle.currentOdometer.toLocaleString()}{' '}
                <span className="text-sm font-normal text-[#A6A0B5]">km</span>
              </p>

              <form onSubmit={handleOdometerSubmit} className="mt-4 space-y-2">
                <input
                  type="number"
                  required
                  min={vehicle.currentOdometer + 1}
                  value={newOdometer}
                  onChange={(e) => setNewOdometer(e.target.value)}
                  placeholder={`> ${vehicle.currentOdometer}`}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#09070F]/80 px-3 py-2 text-sm text-[#F8F7FC] placeholder-[#A6A0B5]/65 focus:border-[#FF278B] focus:outline-none"
                />
                {odometerError && <p className="text-xs text-[#FF4D68]">{odometerError}</p>}
                <button
                  type="submit"
                  className="w-full rounded-xl px-3 py-2 text-xs font-semibold vc-btn-primary"
                >
                  Log Odometer Reading
                </button>
              </form>

              <div className="mt-5 border-t border-white/10 pt-4">
                <h4 className="mb-2 text-xs font-semibold text-[#A6A0B5]">Recent Odometer History</h4>
                <ul className="space-y-2 text-xs">
                  {odometerLogs.slice(0, 8).map((log) => (
                    <li
                      key={log.id}
                      className="rounded-xl border border-white/5 bg-[#09070F]/70 px-3 py-2"
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span className="font-mono font-semibold text-[#F8F7FC]">
                          {log.readingValue.toLocaleString()} km
                        </span>
                        <div className="flex items-center gap-1.5">
                          {log.anomalyFlag && (
                            <span
                              className="inline-flex items-center gap-1 rounded bg-[#FFB547]/20 px-1.5 py-0.5 text-[10px] font-semibold text-[#FFB547]"
                              title={log.anomalyReason ?? 'Unusual mileage jump or correction'}
                            >
                              <AlertTriangle className="h-3 w-3" />
                              Flagged
                            </span>
                          )}
                          <span className="text-[#A6A0B5]">
                            {log.sourceType} · {new Date(log.recordedAt).toLocaleDateString()}
                          </span>
                        </div>
                      </div>
                      {log.anomalyReason && (
                        <p className="mt-1 text-[10px] text-[#FFB547]">{log.anomalyReason}</p>
                      )}
                    </li>
                  ))}
                </ul>
              </div>
            </section>

            <EmergencyInfoCard vehicleId={vehicle.id} />

            <ValuationCard
              vehicleId={vehicle.id}
              currencyCode={activeAccount?.currencyCode ?? 'INR'}
            />
          </div>
        </div>
      )}

      {activeTab === 'fuel' && (
        <div className="space-y-6">
          <FuelPanel
            vehicleId={vehicle.id}
            currentOdometer={vehicle.currentOdometer}
            currencyCode={activeAccount?.currencyCode ?? 'INR'}
            distanceUnit={activeAccount?.distanceUnit ?? 'KM'}
            volumeUnit={activeAccount?.volumeUnit ?? 'L'}
          />
          <TripsPanel
            vehicleId={vehicle.id}
            currentOdometer={vehicle.currentOdometer}
            currencyCode={activeAccount?.currencyCode ?? 'INR'}
            distanceUnit={activeAccount?.distanceUnit ?? 'KM'}
          />
        </div>
      )}

      {activeTab === 'maintenance' && (
        <div className="space-y-6">
          <MaintenancePanel
            vehicleId={vehicle.id}
            currentOdometer={vehicle.currentOdometer}
            currencyCode={activeAccount?.currencyCode ?? 'INR'}
            distanceUnit={activeAccount?.distanceUnit ?? 'KM'}
          />
          <ObdPanel vehicleId={vehicle.id} currentOdometer={vehicle.currentOdometer} />
          <AssistantPanel vehicleId={vehicle.id} />
        </div>
      )}

      {activeTab === 'compliance' && (
        <CompliancePanel
          vehicleId={vehicle.id}
          currencyCode={activeAccount?.currencyCode ?? 'INR'}
          registrationNumber={vehicle.registrationNumber}
        />
      )}

      {activeTab === 'expenses' && (
        <ExpensesPanel
          vehicleId={vehicle.id}
          currencyCode={activeAccount?.currencyCode ?? 'INR'}
          distanceUnit={activeAccount?.distanceUnit ?? 'KM'}
          currentOdometer={vehicle.currentOdometer}
          volumeUnit={activeAccount?.volumeUnit ?? 'L'}
          registrationNumber={vehicle.registrationNumber}
        />
      )}

      {activeTab === 'documents' && <DocumentVaultPanel vehicleId={vehicle.id} />}

      {activeTab === 'reminders' && (
        <div className="grid gap-6 lg:grid-cols-2">
          <RemindersPanel
            vehicleId={vehicle.id}
            currentOdometer={vehicle.currentOdometer}
            distanceUnit={activeAccount?.distanceUnit ?? 'KM'}
          />
          <div className="space-y-6">
            <VehicleSharesCard
              vehicleId={vehicle.id}
              accountId={vehicle.accountId}
              canAdmin={canAdmin}
            />
            <VehicleAssignmentsCard vehicleId={vehicle.id} accountId={vehicle.accountId} />
          </div>
        </div>
      )}

      {correctionOpen && (
        <ModalPortal>
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#09070F]/80 p-3 backdrop-blur-sm sm:p-4">
          <div className="max-h-[90dvh] w-full max-w-md overflow-y-auto overscroll-contain rounded-2xl border border-[#FF278B]/40 bg-[#111426] p-5 shadow-2xl sm:p-6">
            <div className="mb-4 flex items-center justify-between">
              <h4 className="text-base font-bold text-[#F8F7FC]">Correct Odometer Reading</h4>
              <button
                type="button"
                onClick={() => setCorrectionOpen(false)}
                className="rounded-lg p-1 text-[#A6A0B5] hover:bg-[#171027] hover:text-white"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <p className="mb-3 text-xs text-[#A6A0B5]">
              Admin-only audited correction for fixing typos or instrument cluster replacements.
            </p>
            <form onSubmit={handleCorrectionSubmit} className="space-y-3.5">
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                  Corrected Reading ({activeAccount?.distanceUnit ?? 'KM'}) *
                </label>
                <input
                  type="number"
                  required
                  min={0}
                  value={correctedReading}
                  onChange={(e) => setCorrectedReading(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#09070F] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">Reason *</label>
                <input
                  type="text"
                  required
                  value={correctionReason}
                  onChange={(e) => setCorrectionReason(e.target.value)}
                  placeholder="e.g. Fixed digit typo from previous entry"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#09070F] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              {correctionError && (
                <p className="rounded-lg bg-[#FF4D68]/15 px-3 py-2 text-xs text-[#FF4D68]">
                  {correctionError}
                </p>
              )}
              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setCorrectionOpen(false)}
                  className="rounded-xl border border-white/15 px-3.5 py-2 text-xs font-medium text-[#A6A0B5] hover:text-[#F8F7FC]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="rounded-xl px-4 py-2 text-xs font-semibold vc-btn-primary"
                >
                  Apply Correction
                </button>
              </div>
            </form>
          </div>
        </div>
        </ModalPortal>
      )}
    </div>
  );
}
