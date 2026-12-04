import { useState, type ChangeEvent, type FormEvent } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ExternalLink,
  FileCheck2,
  FileUp,
  Pencil,
  Plus,
  ShieldCheck,
  Trash2,
  X,
} from 'lucide-react';
import { ApiClientError, uploadPresignedFile } from '../../api/client';
import { complianceApi, documentsApi } from '../../api/endpoints';
import { ModalPortal } from '../../components/ModalPortal';
import { openExternalSafeUrl } from '../../desktop/tauriBridge';
import type {
  EmissionResult,
  InsurancePolicy,
  PolicyType,
  PucCertificate,
} from '../../api/types';
import { InsurerAutocomplete } from './InsurerAutocomplete';
import { VerificationBadge } from './VerificationBadge';

interface CompliancePanelProps {
  vehicleId: string;
  currencyCode: string;
  registrationNumber?: string;
}

function expiryBadge(expiryDate: string): { label: string; className: string } {
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  const exp = new Date(`${expiryDate}T00:00:00`);
  const diffDays = Math.ceil((exp.getTime() - today.getTime()) / 86_400_000);

  if (diffDays < 0) {
    return { label: `Expired ${Math.abs(diffDays)}d ago`, className: 'bg-[#FF4D68]/15 text-[#FF4D68]' };
  }
  if (diffDays <= 15) {
    return { label: `Expires in ${diffDays}d`, className: 'bg-[#FFB547]/15 text-[#FFB547]' };
  }
  return { label: `Valid (${diffDays}d left)`, className: 'bg-[#FF278B]/15 text-[#FF278B]' };
}

export function CompliancePanel({
  vehicleId,
  currencyCode,
}: CompliancePanelProps) {
  const queryClient = useQueryClient();

  // Insurance modal state
  const [insModalOpen, setInsModalOpen] = useState(false);
  const [editingPolicy, setEditingPolicy] = useState<InsurancePolicy | null>(null);
  const [insurerName, setInsurerName] = useState('');
  const [policyNumber, setPolicyNumber] = useState('');
  const [policyType, setPolicyType] = useState<PolicyType>('COMPREHENSIVE');
  const [startDate, setStartDate] = useState(new Date().toISOString().slice(0, 10));
  const [expiryDate, setExpiryDate] = useState('');
  const [premiumAmount, setPremiumAmount] = useState('');
  const [idv, setIdv] = useState('');
  const [policyDocId, setPolicyDocId] = useState<string | undefined>(undefined);
  const [policyDocLabel, setPolicyDocLabel] = useState<string | null>(null);
  const [insError, setInsError] = useState<string | null>(null);
  const [uploadingDoc, setUploadingDoc] = useState(false);

  // PUC modal state
  const [pucModalOpen, setPucModalOpen] = useState(false);
  const [editingPuc, setEditingPuc] = useState<PucCertificate | null>(null);
  const [certificateNumber, setCertificateNumber] = useState('');
  const [testingCentreName, setTestingCentreName] = useState('');
  const [issueDate, setIssueDate] = useState(new Date().toISOString().slice(0, 10));
  const [pucExpiryDate, setPucExpiryDate] = useState('');
  const [emissionResult, setEmissionResult] = useState<EmissionResult>('PASS');
  const [testCost, setTestCost] = useState('');
  const [certificateDocId, setCertificateDocId] = useState<string | undefined>(undefined);
  const [pucDocLabel, setPucDocLabel] = useState<string | null>(null);
  const [pucError, setPucError] = useState<string | null>(null);

  const { data: policies = [] } = useQuery({
    queryKey: ['insurance-policies', vehicleId],
    queryFn: () => complianceApi.listInsurance(vehicleId),
  });

  const { data: pucCertificates = [] } = useQuery({
    queryKey: ['puc-certificates', vehicleId],
    queryFn: () => complianceApi.listPuc(vehicleId),
  });

  const invalidateCompliance = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['insurance-policies', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['puc-certificates', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['reminders', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['upcoming-reminders'] }),
      queryClient.invalidateQueries({ queryKey: ['vehicle-documents', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['vehicle-expenses', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['vehicle-tco', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['dashboard-analytics'] }),
    ]);
  };

  const uploadComplianceDoc = async (
    file: File,
    docType: 'INSURANCE_POLICY' | 'PUC_CERTIFICATE',
  ): Promise<{ id: string; name: string }> => {
    const contentType = file.type || 'application/octet-stream';
    const presigned = await documentsApi.requestUploadUrl(vehicleId, {
      docType,
      originalFilename: file.name,
      mimeType: contentType,
      sizeBytes: file.size,
    });
    const res = await uploadPresignedFile(presigned.uploadUrl, file);
    if (!res.ok) {
      throw new Error('Document upload failed');
    }
    const confirmed = await documentsApi.confirmUpload(vehicleId, presigned.documentId, false);
    return { id: confirmed.id, name: confirmed.originalFilename };
  };

  const handleOpenDoc = async (docId: string) => {
    const res = await documentsApi.getDownloadUrl(vehicleId, docId);
    await openExternalSafeUrl(res.downloadUrl);
  };

  const openCreatePolicy = () => {
    setEditingPolicy(null);
    setInsurerName('');
    setPolicyNumber('');
    setPolicyType('COMPREHENSIVE');
    setStartDate(new Date().toISOString().slice(0, 10));
    setExpiryDate('');
    setPremiumAmount('');
    setIdv('');
    setPolicyDocId(undefined);
    setPolicyDocLabel(null);
    setInsError(null);
    setInsModalOpen(true);
  };

  const openEditPolicy = (policy: InsurancePolicy) => {
    setEditingPolicy(policy);
    setInsurerName(policy.insurerName);
    setPolicyNumber(policy.policyNumber);
    setPolicyType(policy.policyType);
    setStartDate(policy.startDate);
    setExpiryDate(policy.expiryDate);
    setPremiumAmount(String(policy.premiumAmount));
    setIdv(policy.insuredDeclaredValue != null ? String(policy.insuredDeclaredValue) : '');
    setPolicyDocId(policy.policyDocId ?? undefined);
    setPolicyDocLabel(policy.policyDocId ? 'Attached policy document' : null);
    setInsError(null);
    setInsModalOpen(true);
  };

  const handlePolicyDocChange = async (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setInsError(null);
    setUploadingDoc(true);
    try {
      const uploaded = await uploadComplianceDoc(file, 'INSURANCE_POLICY');
      setPolicyDocId(uploaded.id);
      setPolicyDocLabel(uploaded.name);
    } catch (err) {
      setInsError(err instanceof Error ? err.message : 'Policy upload failed');
    } finally {
      setUploadingDoc(false);
      e.target.value = '';
    }
  };

  const handleSavePolicy = async (e: FormEvent) => {
    e.preventDefault();
    setInsError(null);
    try {
      const payload = {
        insurerName: insurerName.trim(),
        policyNumber: policyNumber.trim(),
        policyType,
        startDate,
        expiryDate,
        premiumAmount: premiumAmount ? Number(premiumAmount) : 0,
        insuredDeclaredValue: idv ? Number(idv) : undefined,
        policyDocId,
      };
      if (editingPolicy) {
        await complianceApi.updateInsurance(vehicleId, editingPolicy.id, payload);
      } else {
        await complianceApi.createInsurance(vehicleId, payload);
      }
      setInsModalOpen(false);
      await invalidateCompliance();
    } catch (err) {
      setInsError(err instanceof ApiClientError ? err.message : 'Failed to save policy');
    }
  };

  const handleDeletePolicy = async (policyId: string) => {
    await complianceApi.deleteInsurance(vehicleId, policyId);
    await invalidateCompliance();
  };

  const openCreatePuc = () => {
    setEditingPuc(null);
    setCertificateNumber('');
    setTestingCentreName('');
    setIssueDate(new Date().toISOString().slice(0, 10));
    setPucExpiryDate('');
    setEmissionResult('PASS');
    setTestCost('');
    setCertificateDocId(undefined);
    setPucDocLabel(null);
    setPucError(null);
    setPucModalOpen(true);
  };

  const openEditPuc = (puc: PucCertificate) => {
    setEditingPuc(puc);
    setCertificateNumber(puc.certificateNumber);
    setTestingCentreName(puc.testingCentreName ?? '');
    setIssueDate(puc.issueDate);
    setPucExpiryDate(puc.expiryDate);
    setEmissionResult(puc.emissionResult);
    setTestCost(String(puc.testCost));
    setCertificateDocId(puc.certificateDocId ?? undefined);
    setPucDocLabel(puc.certificateDocId ? 'Attached PUC document' : null);
    setPucError(null);
    setPucModalOpen(true);
  };

  const handlePucDocChange = async (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setPucError(null);
    setUploadingDoc(true);
    try {
      const uploaded = await uploadComplianceDoc(file, 'PUC_CERTIFICATE');
      setCertificateDocId(uploaded.id);
      setPucDocLabel(uploaded.name);
    } catch (err) {
      setPucError(err instanceof Error ? err.message : 'PUC upload failed');
    } finally {
      setUploadingDoc(false);
      e.target.value = '';
    }
  };

  const handleSavePuc = async (e: FormEvent) => {
    e.preventDefault();
    setPucError(null);
    try {
      const payload = {
        certificateNumber: certificateNumber.trim(),
        testingCentreName: testingCentreName.trim() || undefined,
        issueDate,
        expiryDate: pucExpiryDate,
        emissionResult,
        testCost: testCost ? Number(testCost) : 0,
        certificateDocId,
      };
      if (editingPuc) {
        await complianceApi.updatePuc(vehicleId, editingPuc.id, payload);
      } else {
        await complianceApi.createPuc(vehicleId, payload);
      }
      setPucModalOpen(false);
      await invalidateCompliance();
    } catch (err) {
      setPucError(err instanceof ApiClientError ? err.message : 'Failed to save PUC');
    }
  };

  const handleDeletePuc = async (pucId: string) => {
    await complianceApi.deletePuc(vehicleId, pucId);
    await invalidateCompliance();
  };

  return (
    <section className="space-y-6 rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <div className="flex items-center gap-2">
            <ShieldCheck className="h-4 w-4 text-[#FF278B]" />
            <h3 className="text-sm font-semibold uppercase tracking-wider text-[#A6A0B5]">
              Insurance &amp; PUC Compliance
            </h3>
          </div>
          <p className="mt-1 text-xs text-[#A6A0B5]">
            Lookup policies and PUC certificates via authorised APIs when connected, or log manually with provenance badges.
          </p>
        </div>

        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={openCreatePuc}
            className="inline-flex items-center gap-1.5 rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-xs font-medium text-[#F8F7FC] hover:border-[#FF278B]"
          >
            <FileCheck2 className="h-3.5 w-3.5 text-[#FF278B]" />
            Add PUC
          </button>
          <button
            type="button"
            onClick={openCreatePolicy}
            className="inline-flex items-center gap-1.5 rounded-xl bg-gradient-to-r from-[#FF278B] to-[#762BFF] px-3.5 py-2 text-xs font-semibold text-white hover:brightness-110"
          >
            <Plus className="h-3.5 w-3.5" />
            Add Insurance
          </button>
        </div>
      </div>

      {/* Insurance Policies */}
      <div className="space-y-2.5">
        <h4 className="text-xs font-semibold uppercase tracking-wider text-[#A6A0B5]">
          Insurance Policies
        </h4>
        {policies.length === 0 ? (
          <p className="text-xs text-[#A6A0B5]">
            No insurance policy added yet. Adding one automatically schedules an expiry reminder.
          </p>
        ) : (
          <div className="space-y-2.5">
            {policies.map((pol) => {
              const badge = expiryBadge(pol.expiryDate);
              return (
                <div
                  key={pol.id}
                  className="flex flex-wrap items-start justify-between gap-3 rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-4"
                >
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-medium text-[#F8F7FC]">{pol.insurerName}</span>
                      <span className="rounded bg-[#171027] px-1.5 py-0.5 font-mono text-[10px] text-[#F8F7FC]">
                        {pol.policyNumber}
                      </span>
                      <span className={`rounded px-1.5 py-0.5 text-[10px] font-medium ${badge.className}`}>
                        {badge.label}
                      </span>
                      <VerificationBadge
                        status={pol.verificationStatus}
                        source={pol.verificationSource}
                        verifiedAt={pol.verifiedAt}
                      />
                    </div>
                    <p className="mt-1 text-xs text-[#A6A0B5]">
                      {pol.policyType} · {pol.startDate} → {pol.expiryDate}
                      {pol.insuredDeclaredValue != null
                        ? ` · IDV ${currencyCode} ${Number(pol.insuredDeclaredValue).toLocaleString()}`
                        : ''}
                    </p>
                  </div>

                  <div className="flex items-center gap-3 text-xs">
                    <span className="font-semibold text-[#F8F7FC]">
                      {currencyCode} {Number(pol.premiumAmount).toFixed(2)}
                    </span>
                    {pol.policyDocId && (
                      <button
                        type="button"
                        onClick={() => void handleOpenDoc(pol.policyDocId!)}
                        className="inline-flex items-center gap-1 rounded-lg border border-[#762BFF]/40 px-2 py-1 text-[11px] text-[#FF278B] hover:border-[#FF278B]"
                      >
                        <ExternalLink className="h-3 w-3" />
                        Policy
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={() => openEditPolicy(pol)}
                      className="text-[#A6A0B5] hover:text-[#F8F7FC]"
                      title="Edit policy"
                    >
                      <Pencil className="h-3.5 w-3.5" />
                    </button>
                    <button
                      type="button"
                      onClick={() => void handleDeletePolicy(pol.id)}
                      className="text-[#A6A0B5] hover:text-[#FF4D68]"
                      title="Delete policy"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>

      {/* PUC Certificates */}
      <div className="space-y-2.5">
        <h4 className="text-xs font-semibold uppercase tracking-wider text-[#A6A0B5]">
          PUC Certificates
        </h4>
        {pucCertificates.length === 0 ? (
          <p className="text-xs text-[#A6A0B5]">
            No PUC certificates recorded yet. Adding one schedules a PUC renewal reminder automatically.
          </p>
        ) : (
          <div className="space-y-2.5">
            {pucCertificates.map((puc) => {
              const badge = expiryBadge(puc.expiryDate);
              return (
                <div
                  key={puc.id}
                  className="flex flex-wrap items-start justify-between gap-3 rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-4"
                >
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-mono text-xs font-semibold text-[#F8F7FC]">
                        {puc.certificateNumber}
                      </span>
                      <span
                        className={`rounded px-1.5 py-0.5 text-[10px] font-medium ${
                          puc.emissionResult === 'PASS'
                            ? 'bg-[#FF278B]/15 text-[#FF278B]'
                            : 'bg-[#FF4D68]/15 text-[#FF4D68]'
                        }`}
                      >
                        {puc.emissionResult}
                      </span>
                      <span className={`rounded px-1.5 py-0.5 text-[10px] font-medium ${badge.className}`}>
                        {badge.label}
                      </span>
                      <VerificationBadge
                        status={puc.verificationStatus}
                        source={puc.verificationSource}
                        verifiedAt={puc.verifiedAt}
                      />
                    </div>
                    <p className="mt-1 text-xs text-[#A6A0B5]">
                      Issued {puc.issueDate} → Expires {puc.expiryDate}
                      {puc.testingCentreName ? ` · Testing centre: ${puc.testingCentreName}` : ''}
                    </p>
                  </div>

                  <div className="flex items-center gap-3 text-xs">
                    <span className="font-semibold text-[#F8F7FC]">
                      {currencyCode} {Number(puc.testCost).toFixed(2)}
                    </span>
                    {puc.certificateDocId && (
                      <button
                        type="button"
                        onClick={() => void handleOpenDoc(puc.certificateDocId!)}
                        className="inline-flex items-center gap-1 rounded-lg border border-[#762BFF]/40 px-2 py-1 text-[11px] text-[#FF278B] hover:border-[#FF278B]"
                      >
                        <ExternalLink className="h-3 w-3" />
                        PUC
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={() => openEditPuc(puc)}
                      className="text-[#A6A0B5] hover:text-[#F8F7FC]"
                      title="Edit PUC"
                    >
                      <Pencil className="h-3.5 w-3.5" />
                    </button>
                    <button
                      type="button"
                      onClick={() => void handleDeletePuc(puc.id)}
                      className="text-[#A6A0B5] hover:text-[#FF4D68]"
                      title="Delete PUC"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>

      {/* Insurance Modal */}
      {insModalOpen && (
        <ModalPortal>
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#09070F]/80 p-3 backdrop-blur-sm sm:p-4">
          <div className="max-h-[90dvh] w-full max-w-lg overflow-y-auto overscroll-contain rounded-2xl border border-[#762BFF]/25 bg-[#111426] p-5 shadow-2xl sm:p-6">
            <div className="mb-4 flex items-center justify-between">
              <h4 className="text-base font-semibold text-[#F8F7FC]">
                {editingPolicy ? 'Edit Insurance Policy' : 'Add Insurance Policy'}
              </h4>
              <button
                type="button"
                onClick={() => setInsModalOpen(false)}
                className="rounded-lg p-1 text-[#A6A0B5] hover:bg-[#171027] hover:text-[#F8F7FC]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <form onSubmit={handleSavePolicy} className="grid gap-3.5 sm:grid-cols-2">
              <div className="sm:col-span-2">
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Insurer Name (Indian Motor Insurer Directory) *
                </label>
                <InsurerAutocomplete
                  value={insurerName}
                  onChange={(val) => setInsurerName(val)}
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Policy Number *</label>
                <input
                  required
                  value={policyNumber}
                  onChange={(e) => setPolicyNumber(e.target.value)}
                  placeholder="POL-2026-99881"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Policy Type *</label>
                <select
                  value={policyType}
                  onChange={(e) => setPolicyType(e.target.value as PolicyType)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                >
                  <option value="COMPREHENSIVE">COMPREHENSIVE</option>
                  <option value="THIRD_PARTY">THIRD_PARTY</option>
                  <option value="OWN_DAMAGE">OWN_DAMAGE</option>
                </select>
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Premium ({currencyCode})
                </label>
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  value={premiumAmount}
                  onChange={(e) => setPremiumAmount(e.target.value)}
                  placeholder="14500.00"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Start Date *</label>
                <input
                  type="date"
                  required
                  value={startDate}
                  onChange={(e) => setStartDate(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Expiry Date *</label>
                <input
                  type="date"
                  required
                  value={expiryDate}
                  onChange={(e) => setExpiryDate(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div className="sm:col-span-2">
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Insured Declared Value / IDV ({currencyCode})
                </label>
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  value={idv}
                  onChange={(e) => setIdv(e.target.value)}
                  placeholder="750000"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div className="sm:col-span-2 flex items-center justify-between rounded-xl border border-[#762BFF]/25 bg-[#111426] px-3.5 py-2.5 text-xs">
                <span className="text-[#A6A0B5]">
                  {policyDocLabel || 'Attach policy copy (PDF/Image)'}
                </span>
                <label className="inline-flex cursor-pointer items-center gap-1.5 rounded-lg border border-[#762BFF]/40 px-3 py-1.5 text-[#F8F7FC] hover:border-[#FF278B]">
                  <FileUp className="h-3.5 w-3.5 text-[#FF278B]" />
                  <span>{uploadingDoc ? 'Uploading...' : 'Upload'}</span>
                  <input
                    type="file"
                    accept="image/*,application/pdf,.pdf"
                    onChange={handlePolicyDocChange}
                    disabled={uploadingDoc}
                    className="hidden"
                  />
                </label>
              </div>

              {insError && (
                <div className="sm:col-span-2 rounded-xl border border-[#FF4D68]/40 bg-[#FF4D68]/15 px-3 py-2 text-xs text-[#FF4D68]">
                  {insError}
                </div>
              )}

              <div className="sm:col-span-2 flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setInsModalOpen(false)}
                  className="rounded-xl border border-[#762BFF]/40 px-4 py-2 text-xs text-[#A6A0B5] hover:bg-[#171027]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={uploadingDoc}
                  className="rounded-xl bg-gradient-to-r from-[#FF278B] to-[#762BFF] px-4 py-2 text-xs font-semibold text-white hover:brightness-110"
                >
                  Save Policy
                </button>
              </div>
            </form>
          </div>
        </div>
        </ModalPortal>
      )}

      {/* PUC Modal */}
      {pucModalOpen && (
        <ModalPortal>
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#09070F]/80 p-3 backdrop-blur-sm sm:p-4">
          <div className="max-h-[90dvh] w-full max-w-lg overflow-y-auto overscroll-contain rounded-2xl border border-[#762BFF]/25 bg-[#111426] p-5 shadow-2xl sm:p-6">
            <div className="mb-4 flex items-center justify-between">
              <h4 className="text-base font-semibold text-[#F8F7FC]">
                {editingPuc ? 'Edit PUC Certificate' : 'Add PUC Certificate'}
              </h4>
              <button
                type="button"
                onClick={() => setPucModalOpen(false)}
                className="rounded-lg p-1 text-[#A6A0B5] hover:bg-[#171027] hover:text-[#F8F7FC]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <form onSubmit={handleSavePuc} className="grid gap-3.5 sm:grid-cols-2">
              <div className="sm:col-span-2">
                <label className="mb-1 block text-xs text-[#A6A0B5]">Certificate Number *</label>
                <input
                  required
                  value={certificateNumber}
                  onChange={(e) => setCertificateNumber(e.target.value)}
                  placeholder="PUC-MH12-00412"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div className="sm:col-span-2">
                <label className="mb-1 block text-xs text-[#A6A0B5]">Testing Centre</label>
                <input
                  value={testingCentreName}
                  onChange={(e) => setTestingCentreName(e.target.value)}
                  placeholder="Authorized Emission Centre"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Issue Date *</label>
                <input
                  type="date"
                  required
                  value={issueDate}
                  onChange={(e) => setIssueDate(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Expiry Date *</label>
                <input
                  type="date"
                  required
                  value={pucExpiryDate}
                  onChange={(e) => setPucExpiryDate(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Result</label>
                <select
                  value={emissionResult}
                  onChange={(e) => setEmissionResult(e.target.value as EmissionResult)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                >
                  <option value="PASS">PASS</option>
                  <option value="FAIL">FAIL</option>
                </select>
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">
                  Test Fee ({currencyCode})
                </label>
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  value={testCost}
                  onChange={(e) => setTestCost(e.target.value)}
                  placeholder="100.00"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>

              <div className="sm:col-span-2 flex items-center justify-between rounded-xl border border-[#762BFF]/25 bg-[#111426] px-3.5 py-2.5 text-xs">
                <span className="text-[#A6A0B5]">
                  {pucDocLabel || 'Attach PUC certificate (PDF/Image)'}
                </span>
                <label className="inline-flex cursor-pointer items-center gap-1.5 rounded-lg border border-[#762BFF]/40 px-3 py-1.5 text-[#F8F7FC] hover:border-[#FF278B]">
                  <FileUp className="h-3.5 w-3.5 text-[#FF278B]" />
                  <span>{uploadingDoc ? 'Uploading...' : 'Upload'}</span>
                  <input
                    type="file"
                    accept="image/*,application/pdf,.pdf"
                    onChange={handlePucDocChange}
                    disabled={uploadingDoc}
                    className="hidden"
                  />
                </label>
              </div>

              {pucError && (
                <div className="sm:col-span-2 rounded-xl border border-[#FF4D68]/40 bg-[#FF4D68]/15 px-3 py-2 text-xs text-[#FF4D68]">
                  {pucError}
                </div>
              )}

              <div className="sm:col-span-2 flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setPucModalOpen(false)}
                  className="rounded-xl border border-[#762BFF]/40 px-4 py-2 text-xs text-[#A6A0B5] hover:bg-[#171027]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={uploadingDoc}
                  className="rounded-xl bg-gradient-to-r from-[#FF278B] to-[#762BFF] px-4 py-2 text-xs font-semibold text-white hover:brightness-110"
                >
                  Save PUC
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
