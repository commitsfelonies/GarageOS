import { useState, type ChangeEvent, type FormEvent } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Activity,
  ClipboardCheck,
  ExternalLink,
  FileUp,
  Pencil,
  Plus,
  Trash2,
  Wrench,
  X,
} from 'lucide-react';
import { ApiClientError, uploadPresignedFile } from '../../api/client';
import { documentsApi, maintenanceApi } from '../../api/endpoints';
import { ModalPortal } from '../../components/ModalPortal';
import { openExternalSafeUrl } from '../../desktop/tauriBridge';
import type {
  ComponentConditionStatus,
  ComponentHealthRecord,
  ComponentType,
  MaintenanceCategory,
  MaintenanceRecord,
} from '../../api/types';

interface MaintenancePanelProps {
  vehicleId: string;
  currentOdometer: number;
  currencyCode: string;
  distanceUnit: string;
}

const CATEGORIES: MaintenanceCategory[] = [
  'GENERAL_SERVICE',
  'OIL_CHANGE',
  'TYRES',
  'BRAKES',
  'BATTERY',
  'REPAIR',
  'INSPECTION',
  'OTHER',
];

const COMPONENT_TYPES: ComponentType[] = [
  'ENGINE_OIL',
  'COOLANT',
  'BATTERY',
  'BRAKE_PADS',
  'TYRE_FL',
  'TYRE_FR',
  'TYRE_RL',
  'TYRE_RR',
  'TYRE_FRONT',
  'TYRE_REAR',
  'CLUTCH',
  'TRANSMISSION',
  'SUSPENSION',
  'AIR_CONDITIONING',
  'OTHER',
];

const CONDITION_STATUSES: ComponentConditionStatus[] = [
  'GOOD',
  'MONITOR',
  'REPLACE_SOON',
  'CRITICAL',
];

function conditionBadgeClass(status: ComponentConditionStatus): string {
  switch (status) {
    case 'GOOD':
      return 'bg-[#FF278B]/15 text-[#FF278B]';
    case 'MONITOR':
      return 'bg-[#FF278B]/15 text-[#FF278B]';
    case 'REPLACE_SOON':
      return 'bg-[#FFB547]/15 text-[#FFB547]';
    case 'CRITICAL':
      return 'bg-[#FF4D68]/15 text-[#FF4D68]';
  }
}

export function MaintenancePanel({
  vehicleId,
  currentOdometer,
  currencyCode,
  distanceUnit,
}: MaintenancePanelProps) {
  const queryClient = useQueryClient();

  // Maintenance record modal state
  const [recordModalOpen, setRecordModalOpen] = useState(false);
  const [editingRecord, setEditingRecord] = useState<MaintenanceRecord | null>(null);
  const [category, setCategory] = useState<MaintenanceCategory>('GENERAL_SERVICE');
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [serviceDate, setServiceDate] = useState(new Date().toISOString().slice(0, 10));
  const [odometerAtService, setOdometerAtService] = useState(String(currentOdometer));
  const [providerName, setProviderName] = useState('');
  const [providerLocation, setProviderLocation] = useState('');
  const [totalCost, setTotalCost] = useState('');
  const [invoiceDocId, setInvoiceDocId] = useState<string | undefined>(undefined);
  const [invoiceFilename, setInvoiceFilename] = useState<string | null>(null);
  const [nextDueDate, setNextDueDate] = useState('');
  const [nextDueOdometer, setNextDueOdometer] = useState('');
  const [recordError, setRecordError] = useState<string | null>(null);
  const [uploadingInvoice, setUploadingInvoice] = useState(false);
  const [savingRecord, setSavingRecord] = useState(false);

  // Component health modal state
  const [componentModalOpen, setComponentModalOpen] = useState(false);
  const [editingComponent, setEditingComponent] = useState<ComponentHealthRecord | null>(null);
  const [componentType, setComponentType] = useState<ComponentType>('BATTERY');
  const [brandModel, setBrandModel] = useState('');
  const [installedDate, setInstalledDate] = useState('');
  const [installedOdometer, setInstalledOdometer] = useState('');
  const [conditionStatus, setConditionStatus] = useState<ComponentConditionStatus>('GOOD');
  const [warrantyExpiryDate, setWarrantyExpiryDate] = useState('');
  const [componentNotes, setComponentNotes] = useState('');
  const [expectedIntervalKm, setExpectedIntervalKm] = useState('');
  const [expectedIntervalMonths, setExpectedIntervalMonths] = useState('');
  const [replacementCost, setReplacementCost] = useState('');
  const [componentError, setComponentError] = useState<string | null>(null);
  const [savingComponent, setSavingComponent] = useState(false);

  // Component inspection history modal state
  const [inspectingComponent, setInspectingComponent] = useState<ComponentHealthRecord | null>(null);
  const [inspectedDate, setInspectedDate] = useState(new Date().toISOString().slice(0, 10));
  const [inspectionOdometer, setInspectionOdometer] = useState(String(currentOdometer));
  const [inspectionStatus, setInspectionStatus] = useState<ComponentConditionStatus>('GOOD');
  const [inspectionCost, setInspectionCost] = useState('');
  const [inspectionNotes, setInspectionNotes] = useState('');
  const [inspectionError, setInspectionError] = useState<string | null>(null);

  const { data: records = [], isLoading: recordsLoading } = useQuery({
    queryKey: ['maintenance-records', vehicleId],
    queryFn: () => maintenanceApi.listRecords(vehicleId),
  });

  const { data: components = [], isLoading: componentsLoading } = useQuery({
    queryKey: ['component-health', vehicleId],
    queryFn: () => maintenanceApi.listComponents(vehicleId),
  });

  const { data: inspections = [] } = useQuery({
    queryKey: ['component-inspections', vehicleId, inspectingComponent?.id],
    queryFn: () => maintenanceApi.listInspections(vehicleId, inspectingComponent!.id),
    enabled: Boolean(inspectingComponent),
  });

  const openCreateRecord = () => {
    setEditingRecord(null);
    setCategory('GENERAL_SERVICE');
    setTitle('');
    setDescription('');
    setServiceDate(new Date().toISOString().slice(0, 10));
    setOdometerAtService(String(currentOdometer));
    setProviderName('');
    setProviderLocation('');
    setTotalCost('');
    setInvoiceDocId(undefined);
    setInvoiceFilename(null);
    setNextDueDate('');
    setNextDueOdometer('');
    setRecordError(null);
    setRecordModalOpen(true);
  };

  const openEditRecord = (record: MaintenanceRecord) => {
    setEditingRecord(record);
    setCategory(record.category);
    setTitle(record.title);
    setDescription(record.description ?? '');
    setServiceDate(record.serviceDate);
    setOdometerAtService(record.odometerAtService != null ? String(record.odometerAtService) : '');
    setProviderName(record.providerName ?? '');
    setProviderLocation(record.providerLocation ?? '');
    setTotalCost(String(record.totalCost));
    setInvoiceDocId(record.invoiceDocId ?? undefined);
    setInvoiceFilename(record.invoiceDocId ? 'Attached invoice' : null);
    setNextDueDate(record.nextDueDate ?? '');
    setNextDueOdometer(record.nextDueOdometer != null ? String(record.nextDueOdometer) : '');
    setRecordError(null);
    setRecordModalOpen(true);
  };

  const handleInvoiceUpload = async (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setRecordError(null);
    setUploadingInvoice(true);
    try {
      const presigned = await documentsApi.requestUploadUrl(vehicleId, {
        docType: 'SERVICE_INVOICE',
        originalFilename: file.name,
        mimeType: file.type,
        sizeBytes: file.size,
      });

      const uploadRes = await uploadPresignedFile(presigned.uploadUrl, file);
      if (!uploadRes.ok) {
        throw new Error('Invoice upload to object storage failed');
      }

      const confirmed = await documentsApi.confirmUpload(vehicleId, presigned.documentId, false);
      setInvoiceDocId(confirmed.id);
      setInvoiceFilename(confirmed.originalFilename);
      await queryClient.invalidateQueries({ queryKey: ['vehicle-documents', vehicleId] });
    } catch (err) {
      setRecordError(err instanceof Error ? err.message : 'Failed to upload service invoice');
    } finally {
      setUploadingInvoice(false);
      e.target.value = '';
    }
  };

  const handleSaveRecord = async (e: FormEvent) => {
    e.preventDefault();
    setRecordError(null);
    setSavingRecord(true);
    try {
      const payload = {
        category,
        title: title.trim(),
        description: description.trim() || undefined,
        serviceDate,
        odometerAtService: odometerAtService ? Number(odometerAtService) : undefined,
        providerName: providerName.trim() || undefined,
        providerLocation: providerLocation.trim() || undefined,
        totalCost: totalCost ? Number(totalCost) : 0,
        invoiceDocId,
        nextDueDate: nextDueDate || undefined,
        nextDueOdometer: nextDueOdometer ? Number(nextDueOdometer) : undefined,
      };

      if (editingRecord) {
        await maintenanceApi.updateRecord(vehicleId, editingRecord.id, payload);
      } else {
        await maintenanceApi.createRecord(vehicleId, payload);
      }

      setRecordModalOpen(false);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['maintenance-records', vehicleId] }),
        queryClient.invalidateQueries({ queryKey: ['vehicle', vehicleId] }),
        queryClient.invalidateQueries({ queryKey: ['odometer-logs', vehicleId] }),
        queryClient.invalidateQueries({ queryKey: ['vehicles'] }),
      ]);
    } catch (err) {
      setRecordError(err instanceof ApiClientError ? err.message : 'Failed to save service record');
    } finally {
      setSavingRecord(false);
    }
  };

  const handleDeleteRecord = async (recordId: string) => {
    await maintenanceApi.deleteRecord(vehicleId, recordId);
    await queryClient.invalidateQueries({ queryKey: ['maintenance-records', vehicleId] });
  };

  const handleOpenInvoice = async (docId: string) => {
    const res = await documentsApi.getDownloadUrl(vehicleId, docId);
    await openExternalSafeUrl(res.downloadUrl);
  };

  const openCreateComponent = () => {
    setEditingComponent(null);
    setComponentType('BATTERY');
    setBrandModel('');
    setInstalledDate('');
    setInstalledOdometer('');
    setConditionStatus('GOOD');
    setWarrantyExpiryDate('');
    setComponentNotes('');
    setExpectedIntervalKm('');
    setExpectedIntervalMonths('');
    setReplacementCost('');
    setComponentError(null);
    setComponentModalOpen(true);
  };

  const openEditComponent = (component: ComponentHealthRecord) => {
    setEditingComponent(component);
    setComponentType(component.componentType);
    setBrandModel(component.brandModel ?? '');
    setInstalledDate(component.installedDate ?? '');
    setInstalledOdometer(
      component.installedOdometer != null ? String(component.installedOdometer) : '',
    );
    setConditionStatus(component.conditionStatus);
    setWarrantyExpiryDate(component.warrantyExpiryDate ?? '');
    setComponentNotes(component.notes ?? '');
    setExpectedIntervalKm(
      component.expectedIntervalKm != null ? String(component.expectedIntervalKm) : '',
    );
    setExpectedIntervalMonths(
      component.expectedIntervalMonths != null ? String(component.expectedIntervalMonths) : '',
    );
    setReplacementCost(
      component.replacementCost != null ? String(component.replacementCost) : '',
    );
    setComponentError(null);
    setComponentModalOpen(true);
  };

  const handleSaveComponent = async (e: FormEvent) => {
    e.preventDefault();
    setComponentError(null);
    setSavingComponent(true);
    try {
      const payload = {
        componentType,
        brandModel: brandModel.trim() || undefined,
        installedDate: installedDate || undefined,
        installedOdometer: installedOdometer ? Number(installedOdometer) : undefined,
        conditionStatus,
        warrantyExpiryDate: warrantyExpiryDate || undefined,
        notes: componentNotes.trim() || undefined,
        expectedIntervalKm: expectedIntervalKm ? Number(expectedIntervalKm) : undefined,
        expectedIntervalMonths: expectedIntervalMonths ? Number(expectedIntervalMonths) : undefined,
        replacementCost: replacementCost ? Number(replacementCost) : undefined,
      };
      if (editingComponent) {
        await maintenanceApi.updateComponent(vehicleId, editingComponent.id, payload);
      } else {
        await maintenanceApi.createComponent(vehicleId, payload);
      }
      setComponentModalOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['component-health', vehicleId] });
    } catch (err) {
      setComponentError(
        err instanceof ApiClientError ? err.message : 'Failed to save component record',
      );
    } finally {
      setSavingComponent(false);
    }
  };

  const openInspectionDrawer = (component: ComponentHealthRecord) => {
    setInspectingComponent(component);
    setInspectedDate(new Date().toISOString().slice(0, 10));
    setInspectionOdometer(String(currentOdometer));
    setInspectionStatus(component.conditionStatus);
    setInspectionCost('');
    setInspectionNotes('');
    setInspectionError(null);
  };

  const handleLogInspection = async (e: FormEvent) => {
    e.preventDefault();
    if (!inspectingComponent) return;
    setInspectionError(null);
    try {
      await maintenanceApi.createInspection(vehicleId, inspectingComponent.id, {
        inspectedDate,
        odometerAtInspection: inspectionOdometer ? Number(inspectionOdometer) : undefined,
        conditionStatus: inspectionStatus,
        notes: inspectionNotes.trim() || undefined,
        inspectionCost: inspectionCost ? Number(inspectionCost) : 0,
      });
      setInspectionNotes('');
      setInspectionCost('');
      await Promise.all([
        queryClient.invalidateQueries({
          queryKey: ['component-inspections', vehicleId, inspectingComponent.id],
        }),
        queryClient.invalidateQueries({ queryKey: ['component-health', vehicleId] }),
      ]);
    } catch (err) {
      setInspectionError(
        err instanceof ApiClientError ? err.message : 'Failed to record component inspection',
      );
    }
  };

  const handleDeleteComponent = async (componentId: string) => {
    await maintenanceApi.deleteComponent(vehicleId, componentId);
    await queryClient.invalidateQueries({ queryKey: ['component-health', vehicleId] });
  };

  const totalMaintSpend = records.reduce((sum, r) => sum + Number(r.totalCost), 0);

  return (
    <section className="space-y-6 rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <div className="flex items-center gap-2">
            <Wrench className="h-4 w-4 text-amber-400" />
            <h3 className="text-sm font-semibold uppercase tracking-wider text-[#A6A0B5]">
              Maintenance History &amp; Component Health
            </h3>
          </div>
          <p className="mt-1 text-xs text-[#A6A0B5]">
            Total recorded servicing spend: {currencyCode} {totalMaintSpend.toLocaleString()} across{' '}
            {records.length} record{records.length === 1 ? '' : 's'}
          </p>
        </div>

        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={openCreateComponent}
            className="inline-flex items-center gap-1.5 rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-xs font-medium text-[#F8F7FC] hover:border-amber-400"
          >
            <Activity className="h-3.5 w-3.5 text-amber-400" />
            Track Component
          </button>
          <button
            type="button"
            onClick={openCreateRecord}
            className="inline-flex items-center gap-1.5 rounded-xl bg-amber-400 px-3.5 py-2 text-xs font-semibold text-white transition hover:bg-amber-300"
          >
            <Plus className="h-3.5 w-3.5" />
            Log Service
          </button>
        </div>
      </div>

      {/* Component Health Cards */}
      <div>
        <h4 className="mb-2.5 text-xs font-semibold uppercase tracking-wider text-[#A6A0B5]">
          Battery, Tyres &amp; Wear Components
        </h4>
        {componentsLoading ? (
          <p className="text-xs text-[#A6A0B5]">Loading component health...</p>
        ) : components.length === 0 ? (
          <p className="text-xs text-[#A6A0B5]">
            No wear components tracked yet. Add your battery, tyres, or brake pads to track warranties and condition.
          </p>
        ) : (
          <div className="grid gap-3 sm:grid-cols-2">
            {components.map((comp) => (
              <div
                key={comp.id}
                className="flex items-start justify-between rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-3.5"
              >
                <div>
                  <div className="flex items-center gap-2">
                    <span className="text-xs font-semibold text-[#F8F7FC]">{comp.componentType}</span>
                    <span
                      className={`rounded-md px-1.5 py-0.5 text-[10px] font-medium ${conditionBadgeClass(
                        comp.conditionStatus,
                      )}`}
                    >
                      {comp.conditionStatus}
                    </span>
                  </div>
                  <p className="mt-1 text-xs text-[#A6A0B5]">
                    {comp.brandModel || 'Brand / model not specified'}
                  </p>
                  <p className="mt-0.5 text-[11px] text-[#A6A0B5]">
                    {comp.installedOdometer != null
                      ? `Installed @ ${comp.installedOdometer.toLocaleString()} ${distanceUnit.toLowerCase()}`
                      : 'Install odometer unset'}
                    {comp.expectedIntervalKm != null
                      ? ` · Interval ${comp.expectedIntervalKm.toLocaleString()} ${distanceUnit.toLowerCase()}`
                      : ''}
                    {comp.expectedIntervalMonths != null
                      ? ` / ${comp.expectedIntervalMonths}mo`
                      : ''}
                    {comp.lastInspectedDate ? ` · Inspected ${comp.lastInspectedDate}` : ''}
                    {comp.warrantyExpiryDate ? ` · Warranty until ${comp.warrantyExpiryDate}` : ''}
                    {comp.replacementCost != null
                      ? ` · Cost ${currencyCode} ${Number(comp.replacementCost).toLocaleString()}`
                      : ''}
                  </p>
                </div>

                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => openInspectionDrawer(comp)}
                    className="text-[#A6A0B5] hover:text-[#FF278B]"
                    title="Inspection history & log inspection"
                  >
                    <ClipboardCheck className="h-3.5 w-3.5" />
                  </button>
                  <button
                    type="button"
                    onClick={() => openEditComponent(comp)}
                    className="text-[#A6A0B5] hover:text-[#F8F7FC]"
                    title="Edit component"
                  >
                    <Pencil className="h-3.5 w-3.5" />
                  </button>
                  <button
                    type="button"
                    onClick={() => handleDeleteComponent(comp.id)}
                    className="text-[#A6A0B5] hover:text-[#FF4D68]"
                    title="Delete component"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Maintenance Timeline */}
      <div>
        <h4 className="mb-2.5 text-xs font-semibold uppercase tracking-wider text-[#A6A0B5]">
          Service History Timeline
        </h4>
        {recordsLoading ? (
          <p className="text-xs text-[#A6A0B5]">Loading maintenance timeline...</p>
        ) : records.length === 0 ? (
          <p className="text-sm text-[#A6A0B5]">
            No service history recorded yet. Log oil changes, tyre replacements, brake servicing, or repairs.
          </p>
        ) : (
          <div className="space-y-3">
            {records.map((rec) => (
              <div
                key={rec.id}
                className="rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-4"
              >
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="rounded-md bg-[#FFB547]/15 px-2 py-0.5 text-[10px] font-medium text-[#FFB547]">
                        {rec.category}
                      </span>
                      <span className="font-medium text-[#F8F7FC]">{rec.title}</span>
                    </div>
                    <p className="mt-1 text-xs text-[#A6A0B5]">
                      {rec.serviceDate}
                      {rec.odometerAtService != null
                        ? ` · ${rec.odometerAtService.toLocaleString()} ${distanceUnit.toLowerCase()}`
                        : ''}
                      {rec.providerName
                        ? ` · Service centre: ${rec.providerName}${rec.providerLocation ? ` (${rec.providerLocation})` : ''}`
                        : ''}
                    </p>
                  </div>

                  <div className="flex items-center gap-3">
                    <span className="font-semibold text-[#F8F7FC]">
                      {currencyCode} {Number(rec.totalCost).toFixed(2)}
                    </span>
                    {rec.invoiceDocId && (
                      <button
                        type="button"
                        onClick={() => handleOpenInvoice(rec.invoiceDocId!)}
                        className="inline-flex items-center gap-1 rounded-lg border border-[#762BFF]/40 px-2 py-1 text-[11px] text-[#FF278B] hover:border-sky-500"
                      >
                        <ExternalLink className="h-3 w-3" />
                        Invoice
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={() => openEditRecord(rec)}
                      className="text-[#A6A0B5] hover:text-[#F8F7FC]"
                      title="Edit service record"
                    >
                      <Pencil className="h-3.5 w-3.5" />
                    </button>
                    <button
                      type="button"
                      onClick={() => handleDeleteRecord(rec.id)}
                      className="text-[#A6A0B5] hover:text-[#FF4D68]"
                      title="Delete service record"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                </div>

                {rec.description && (
                  <p className="mt-2 text-xs text-[#A6A0B5]">{rec.description}</p>
                )}

                {(rec.nextDueDate || rec.nextDueOdometer != null) && (
                  <p className="mt-2 text-[11px] text-[#A6A0B5]">
                    Next recommended:{' '}
                    {rec.nextDueDate ? rec.nextDueDate : ''}
                    {rec.nextDueDate && rec.nextDueOdometer != null ? ' or ' : ''}
                    {rec.nextDueOdometer != null
                      ? `${rec.nextDueOdometer.toLocaleString()} ${distanceUnit.toLowerCase()}`
                      : ''}
                  </p>
                )}
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Add/Edit Service Modal */}
      {recordModalOpen && (
        <ModalPortal>
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#09070F]/80 p-3 backdrop-blur-sm sm:p-4">
          <div className="max-h-[90dvh] w-full max-w-xl overflow-y-auto overscroll-contain rounded-2xl border border-[#762BFF]/25 bg-[#111426] p-5 shadow-2xl sm:p-6">
            <div className="mb-4 flex items-center justify-between">
              <h4 className="text-base font-semibold text-[#F8F7FC]">
                {editingRecord ? 'Edit Service Record' : 'Log Vehicle Service'}
              </h4>
              <button
                type="button"
                onClick={() => setRecordModalOpen(false)}
                className="rounded-lg p-1 text-[#A6A0B5] hover:bg-[#171027] hover:text-[#F8F7FC]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <form onSubmit={handleSaveRecord} className="grid gap-3.5 sm:grid-cols-2">
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Category *</label>
                <select
                  value={category}
                  onChange={(e) => setCategory(e.target.value as MaintenanceCategory)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                >
                  {CATEGORIES.map((c) => (
                    <option key={c} value={c}>
                      {c}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Service Date *</label>
                <input
                  type="date"
                  required
                  value={serviceDate}
                  onChange={(e) => setServiceDate(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div className="sm:col-span-2">
                <label className="mb-1 block text-xs text-[#A6A0B5]">Title *</label>
                <input
                  required
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder="40,000 km Periodic Service & Synthetic Oil Change"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Odometer ({distanceUnit.toLowerCase()})
                </label>
                <input
                  type="number"
                  min={0}
                  value={odometerAtService}
                  onChange={(e) => setOdometerAtService(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Total Cost ({currencyCode})
                </label>
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  value={totalCost}
                  onChange={(e) => setTotalCost(e.target.value)}
                  placeholder="6450.00"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Service Centre <span className="text-[#A6A0B5]">(historical note)</span>
                </label>
                <input
                  value={providerName}
                  onChange={(e) => setProviderName(e.target.value)}
                  placeholder="Authorized Hyundai / Independent Workshop"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Centre Location</label>
                <input
                  value={providerLocation}
                  onChange={(e) => setProviderLocation(e.target.value)}
                  placeholder="Baner, Pune"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Next Due Date</label>
                <input
                  type="date"
                  value={nextDueDate}
                  onChange={(e) => setNextDueDate(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Next Due Odometer ({distanceUnit.toLowerCase()})
                </label>
                <input
                  type="number"
                  min={0}
                  value={nextDueOdometer}
                  onChange={(e) => setNextDueOdometer(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div className="sm:col-span-2">
                <label className="mb-1 block text-xs text-[#A6A0B5]">Notes / Work Done</label>
                <textarea
                  rows={2}
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                  placeholder="Engine oil 5W-30, oil filter, air filter, brake pad inspection..."
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div className="sm:col-span-2 flex flex-wrap items-center justify-between gap-2 rounded-xl border border-[#762BFF]/25 bg-[#111426] px-3.5 py-2.5">
                <span className="text-xs text-[#A6A0B5]">
                  {invoiceFilename ? `Invoice: ${invoiceFilename}` : 'Attach service invoice (PDF/Image)'}
                </span>
                <label className="inline-flex cursor-pointer items-center gap-1.5 rounded-lg border border-[#762BFF]/40 px-3 py-1.5 text-xs text-[#F8F7FC] hover:border-amber-400">
                  <FileUp className="h-3.5 w-3.5 text-amber-400" />
                  <span>{uploadingInvoice ? 'Uploading...' : invoiceDocId ? 'Replace Invoice' : 'Upload Invoice'}</span>
                  <input
                    type="file"
                    accept="image/*,application/pdf,.pdf"
                    onChange={handleInvoiceUpload}
                    disabled={uploadingInvoice}
                    className="hidden"
                  />
                </label>
              </div>

              {recordError && (
                <div className="sm:col-span-2 rounded-xl border border-[#FF4D68]/40 bg-[#FF4D68]/15 px-3 py-2 text-xs text-[#FF4D68]">
                  {recordError}
                </div>
              )}

              <div className="sm:col-span-2 flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setRecordModalOpen(false)}
                  className="rounded-xl border border-[#762BFF]/40 px-4 py-2 text-xs text-[#A6A0B5] hover:bg-[#171027]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={savingRecord || uploadingInvoice}
                  className="rounded-xl bg-amber-400 px-4 py-2 text-xs font-semibold text-white hover:bg-amber-300 disabled:opacity-60"
                >
                  {savingRecord ? 'Saving...' : editingRecord ? 'Update Service' : 'Save Service'}
                </button>
              </div>
            </form>
          </div>
        </div>
        </ModalPortal>
      )}

      {/* Add/Edit Component Health Modal */}
      {componentModalOpen && (
        <ModalPortal>
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#09070F]/80 p-3 backdrop-blur-sm sm:p-4">
          <div className="max-h-[90dvh] w-full max-w-lg overflow-y-auto overscroll-contain rounded-2xl border border-[#762BFF]/25 bg-[#111426] p-5 shadow-2xl sm:p-6">
            <div className="mb-4 flex items-center justify-between">
              <h4 className="text-base font-semibold text-[#F8F7FC]">
                {editingComponent ? 'Update Component Health' : 'Track Component Health'}
              </h4>
              <button
                type="button"
                onClick={() => setComponentModalOpen(false)}
                className="rounded-lg p-1 text-[#A6A0B5] hover:bg-[#171027] hover:text-[#F8F7FC]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <form onSubmit={handleSaveComponent} className="grid gap-3.5 sm:grid-cols-2">
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Component *</label>
                <select
                  value={componentType}
                  onChange={(e) => setComponentType(e.target.value as ComponentType)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                >
                  {COMPONENT_TYPES.map((t) => (
                    <option key={t} value={t}>
                      {t}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Condition Status *</label>
                <select
                  value={conditionStatus}
                  onChange={(e) => setConditionStatus(e.target.value as ComponentConditionStatus)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                >
                  {CONDITION_STATUSES.map((s) => (
                    <option key={s} value={s}>
                      {s}
                    </option>
                  ))}
                </select>
              </div>

              <div className="sm:col-span-2">
                <label className="mb-1 block text-xs text-[#A6A0B5]">Brand &amp; Model</label>
                <input
                  value={brandModel}
                  onChange={(e) => setBrandModel(e.target.value)}
                  placeholder="Amaron Flo 42B20L / Michelin Primacy 4"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Installed Date</label>
                <input
                  type="date"
                  value={installedDate}
                  onChange={(e) => setInstalledDate(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Installed Odometer ({distanceUnit.toLowerCase()})
                </label>
                <input
                  type="number"
                  min={0}
                  value={installedOdometer}
                  onChange={(e) => setInstalledOdometer(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Warranty Expiry Date</label>
                <input
                  type="date"
                  value={warrantyExpiryDate}
                  onChange={(e) => setWarrantyExpiryDate(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Replacement Cost ({currencyCode})
                </label>
                <input
                  type="number"
                  min={0}
                  step="0.01"
                  value={replacementCost}
                  onChange={(e) => setReplacementCost(e.target.value)}
                  placeholder="Optional"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Replacement Interval ({distanceUnit.toLowerCase()})
                </label>
                <input
                  type="number"
                  min={1}
                  value={expectedIntervalKm}
                  onChange={(e) => setExpectedIntervalKm(e.target.value)}
                  placeholder="e.g. 10000"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Replacement Interval (Months)
                </label>
                <input
                  type="number"
                  min={1}
                  value={expectedIntervalMonths}
                  onChange={(e) => setExpectedIntervalMonths(e.target.value)}
                  placeholder="e.g. 12"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div className="sm:col-span-2">
                <label className="mb-1 block text-xs text-[#A6A0B5]">Notes</label>
                <input
                  value={componentNotes}
                  onChange={(e) => setComponentNotes(e.target.value)}
                  placeholder="Tread depth 5mm / voltage 12.6V"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              {componentError && (
                <div className="sm:col-span-2 rounded-xl border border-[#FF4D68]/40 bg-[#FF4D68]/15 px-3 py-2 text-xs text-[#FF4D68]">
                  {componentError}
                </div>
              )}

              <div className="sm:col-span-2 flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setComponentModalOpen(false)}
                  className="rounded-xl border border-[#762BFF]/40 px-4 py-2 text-xs text-[#A6A0B5] hover:bg-[#171027]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={savingComponent}
                  className="rounded-xl bg-amber-400 px-4 py-2 text-xs font-semibold text-white hover:bg-amber-300 disabled:opacity-60"
                >
                  {savingComponent ? 'Saving...' : 'Save Component'}
                </button>
              </div>
            </form>
          </div>
        </div>
        </ModalPortal>
      )}

      {/* Component Inspection History & Log Modal */}
      {inspectingComponent && (
        <ModalPortal>
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#09070F]/80 p-3 backdrop-blur-sm sm:p-4">
          <div className="max-h-[90dvh] w-full max-w-lg overflow-y-auto overscroll-contain rounded-2xl border border-[#762BFF]/25 bg-[#111426] p-5 shadow-2xl sm:p-6">
            <div className="mb-4 flex items-center justify-between">
              <div>
                <h4 className="text-base font-semibold text-[#F8F7FC]">
                  {inspectingComponent.componentType} Inspections
                </h4>
                <p className="text-xs text-[#A6A0B5]">
                  {inspectingComponent.brandModel || 'Track inspection checks over time'}
                </p>
              </div>
              <button
                type="button"
                onClick={() => setInspectingComponent(null)}
                className="rounded-lg p-1 text-[#A6A0B5] hover:bg-[#171027] hover:text-[#F8F7FC]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <form
              onSubmit={handleLogInspection}
              className="mb-5 grid gap-3 rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-3.5 sm:grid-cols-2"
            >
              <div>
                <label className="mb-1 block text-[11px] text-[#A6A0B5]">Inspection Date</label>
                <input
                  type="date"
                  required
                  value={inspectedDate}
                  onChange={(e) => setInspectedDate(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-2.5 py-1.5 text-xs text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-[11px] text-[#A6A0B5]">Condition Status</label>
                <select
                  value={inspectionStatus}
                  onChange={(e) => setInspectionStatus(e.target.value as ComponentConditionStatus)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-2.5 py-1.5 text-xs text-[#F8F7FC]"
                >
                  {CONDITION_STATUSES.map((s) => (
                    <option key={s} value={s}>
                      {s}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="mb-1 block text-[11px] text-[#A6A0B5]">
                  Odometer ({distanceUnit.toLowerCase()})
                </label>
                <input
                  type="number"
                  min={0}
                  value={inspectionOdometer}
                  onChange={(e) => setInspectionOdometer(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-2.5 py-1.5 text-xs text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-[11px] text-[#A6A0B5]">
                  Check Fee ({currencyCode})
                </label>
                <input
                  type="number"
                  min={0}
                  step="0.01"
                  value={inspectionCost}
                  onChange={(e) => setInspectionCost(e.target.value)}
                  placeholder="0.00"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-2.5 py-1.5 text-xs text-[#F8F7FC]"
                />
              </div>
              <div className="sm:col-span-2">
                <label className="mb-1 block text-[11px] text-[#A6A0B5]">Inspection Notes</label>
                <input
                  value={inspectionNotes}
                  onChange={(e) => setInspectionNotes(e.target.value)}
                  placeholder="Voltage 12.7V, terminals cleaned..."
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-2.5 py-1.5 text-xs text-[#F8F7FC]"
                />
              </div>
              {inspectionError && (
                <div className="sm:col-span-2 text-xs text-[#FF4D68]">{inspectionError}</div>
              )}
              <div className="sm:col-span-2 flex justify-end">
                <button
                  type="submit"
                  className="rounded-xl bg-gradient-to-r from-[#FF278B] to-[#762BFF] px-3.5 py-1.5 text-xs font-semibold text-white hover:brightness-110"
                >
                  Record Inspection
                </button>
              </div>
            </form>

            <h5 className="mb-2 text-xs font-semibold uppercase tracking-wider text-[#A6A0B5]">
              History ({inspections.length})
            </h5>
            {inspections.length === 0 ? (
              <p className="text-xs text-[#A6A0B5]">No inspection history logged yet.</p>
            ) : (
              <ul className="space-y-2 text-xs">
                {inspections.map((ins) => (
                  <li
                    key={ins.id}
                    className="rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-3"
                  >
                    <div className="flex items-center justify-between gap-2">
                      <div className="flex items-center gap-2">
                        <span className="font-medium text-[#F8F7FC]">{ins.inspectedDate}</span>
                        <span
                          className={`rounded px-1.5 py-0.5 text-[10px] font-medium ${conditionBadgeClass(
                            ins.conditionStatus,
                          )}`}
                        >
                          {ins.conditionStatus}
                        </span>
                      </div>
                      <span className="font-mono text-[11px] text-[#A6A0B5]">
                        {ins.odometerAtInspection != null
                          ? `${ins.odometerAtInspection.toLocaleString()} ${distanceUnit.toLowerCase()}`
                          : ''}
                      </span>
                    </div>
                    {ins.notes && <p className="mt-1 text-[#A6A0B5]">{ins.notes}</p>}
                  </li>
                ))}
              </ul>
            )}
          </div>
        </div>
        </ModalPortal>
      )}
    </section>
  );
}
