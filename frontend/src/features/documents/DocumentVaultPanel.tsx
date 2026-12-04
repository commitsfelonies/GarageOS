import { useState, type ChangeEvent, type FormEvent } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  CalendarClock,
  ExternalLink,
  Eye,
  FileText,
  FolderLock,
  Pencil,
  Trash2,
  Upload,
  X,
} from 'lucide-react';
import { ApiClientError, uploadPresignedFile } from '../../api/client';
import { documentsApi } from '../../api/endpoints';
import type { DocumentType, VehicleDocument } from '../../api/types';
import { ModalPortal } from '../../components/ModalPortal';
import { openExternalSafeUrl, resolveDesktopPreviewUrl } from '../../desktop/tauriBridge';

interface DocumentVaultPanelProps {
  vehicleId: string;
}

const VAULT_DOC_TYPES: DocumentType[] = [
  'REGISTRATION_RC',
  'INSURANCE_POLICY',
  'PUC_CERTIFICATE',
  'SERVICE_INVOICE',
  'WARRANTY_DOCUMENT',
  'PURCHASE_INVOICE',
  'EXPENSE_RECEIPT',
  'OTHER',
];

function docExpiryBadge(expiryDate: string | null): { label: string; className: string } | null {
  if (!expiryDate) return null;
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  const exp = new Date(`${expiryDate}T00:00:00`);
  const diffDays = Math.ceil((exp.getTime() - today.getTime()) / 86_400_000);
  if (diffDays < 0) {
    return {
      label: `Expired ${Math.abs(diffDays)}d ago`,
      className: 'bg-[#FF4D68]/15 text-[#FF4D68]',
    };
  }
  if (diffDays <= 30) {
    return {
      label: `Expires in ${diffDays}d`,
      className: 'bg-[#FFB547]/15 text-[#FFB547]',
    };
  }
  return {
    label: `Expires ${expiryDate}`,
    className: 'bg-[#FF278B]/15 text-[#FF278B]',
  };
}

export function DocumentVaultPanel({ vehicleId }: DocumentVaultPanelProps) {
  const queryClient = useQueryClient();
  const [selectedType, setSelectedType] = useState<DocumentType>('REGISTRATION_RC');
  const [uploadExpiryDate, setUploadExpiryDate] = useState('');
  const [uploadNotes, setUploadNotes] = useState('');
  const [filterType, setFilterType] = useState<string>('ALL');
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Preview modal state
  const [previewDoc, setPreviewDoc] = useState<{
    doc: VehicleDocument;
    url: string;
    externalUrl: string;
    revoke: boolean;
  } | null>(null);

  const closePreview = () => {
    if (previewDoc?.revoke) {
      URL.revokeObjectURL(previewDoc.url);
    }
    setPreviewDoc(null);
  };

  // Edit metadata modal state
  const [editingDoc, setEditingDoc] = useState<VehicleDocument | null>(null);
  const [editExpiryDate, setEditExpiryDate] = useState('');
  const [editNotes, setEditNotes] = useState('');

  const { data: documents = [], isLoading } = useQuery({
    queryKey: ['vehicle-documents', vehicleId],
    queryFn: () => documentsApi.list(vehicleId),
  });

  const vaultDocs = documents.filter(
    (d) =>
      d.docType !== 'VEHICLE_PHOTO' &&
      (filterType === 'ALL' || d.docType === filterType),
  );

  const handleUpload = async (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setError(null);
    setUploading(true);
    try {
      const contentType = file.type || 'application/octet-stream';
      const presigned = await documentsApi.requestUploadUrl(vehicleId, {
        docType: selectedType,
        originalFilename: file.name,
        mimeType: contentType,
        sizeBytes: file.size,
        expiryDate: uploadExpiryDate || undefined,
        notes: uploadNotes.trim() || undefined,
      });

      const uploadRes = await uploadPresignedFile(presigned.uploadUrl, file);

      if (!uploadRes.ok) {
        throw new Error('Object storage upload failed');
      }

      await documentsApi.confirmUpload(vehicleId, presigned.documentId, false);
      setUploadExpiryDate('');
      setUploadNotes('');
      await queryClient.invalidateQueries({ queryKey: ['vehicle-documents', vehicleId] });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Document upload failed');
    } finally {
      setUploading(false);
      e.target.value = '';
    }
  };

  const handlePreview = async (doc: VehicleDocument) => {
    try {
      const res = await documentsApi.getDownloadUrl(vehicleId, doc.id);
      const resolved = await resolveDesktopPreviewUrl(res.downloadUrl);
      setPreviewDoc({ doc, url: resolved.url, externalUrl: res.downloadUrl, revoke: resolved.revoke });
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Unable to load preview');
    }
  };

  const handleOpenExternal = async (docId: string) => {
    const res = await documentsApi.getDownloadUrl(vehicleId, docId);
    await openExternalSafeUrl(res.downloadUrl);
  };

  const handleDelete = async (docId: string) => {
    await documentsApi.delete(vehicleId, docId);
    await queryClient.invalidateQueries({ queryKey: ['vehicle-documents', vehicleId] });
  };

  const handleSaveMetadata = async (e: FormEvent) => {
    e.preventDefault();
    if (!editingDoc) return;
    setError(null);
    try {
      await documentsApi.updateMetadata(vehicleId, editingDoc.id, {
        expiryDate: editExpiryDate || null,
        notes: editNotes.trim() || null,
      });
      setEditingDoc(null);
      await queryClient.invalidateQueries({ queryKey: ['vehicle-documents', vehicleId] });
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to update metadata');
    }
  };

  return (
    <section className="space-y-4 rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2">
          <FolderLock className="h-4 w-4 text-violet-400" />
          <h3 className="text-sm font-semibold uppercase tracking-wider text-[#A6A0B5]">
            Digital Glovebox &amp; Document Vault
          </h3>
        </div>
      </div>

      {/* Upload bar with category, expiry date, notes */}
      <div className="grid gap-2.5 rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-3.5 sm:grid-cols-4">
        <div>
          <label className="mb-1 block text-[11px] text-[#A6A0B5]">Document Category</label>
          <select
            value={selectedType}
            onChange={(e) => setSelectedType(e.target.value as DocumentType)}
            className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-2.5 py-2 text-xs text-[#F8F7FC]"
          >
            {VAULT_DOC_TYPES.map((t) => (
              <option key={t} value={t}>
                {t.replace(/_/g, ' ')}
              </option>
            ))}
          </select>
        </div>

        <div>
          <label className="mb-1 block text-[11px] text-[#A6A0B5]">Expiry Date (Optional)</label>
          <input
            type="date"
            value={uploadExpiryDate}
            onChange={(e) => setUploadExpiryDate(e.target.value)}
            className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-2.5 py-2 text-xs text-[#F8F7FC]"
          />
        </div>

        <div>
          <label className="mb-1 block text-[11px] text-[#A6A0B5]">Notes (Optional)</label>
          <input
            type="text"
            value={uploadNotes}
            onChange={(e) => setUploadNotes(e.target.value)}
            placeholder="e.g. Extended battery warranty"
            className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-2.5 py-2 text-xs text-[#F8F7FC]"
          />
        </div>

        <div className="flex items-end">
          <label className="inline-flex min-h-[44px] w-full cursor-pointer items-center justify-center gap-1.5 rounded-xl bg-violet-500 px-3 py-2 text-xs font-semibold text-white hover:bg-violet-400">
            <Upload className="h-3.5 w-3.5" />
            <span>{uploading ? 'Uploading...' : 'Upload Document'}</span>
            <input
              type="file"
              accept="image/*,application/pdf,.pdf"
              onChange={handleUpload}
              disabled={uploading}
              className="hidden"
            />
          </label>
        </div>
      </div>

      {/* Category Filter Pills */}
      <div className="flex flex-wrap gap-1.5">
        {['ALL', ...VAULT_DOC_TYPES].map((type) => (
          <button
            key={type}
            type="button"
            onClick={() => setFilterType(type)}
            className={`rounded-lg px-2.5 py-1 text-[11px] transition ${
              filterType === type
                ? 'bg-violet-500/25 font-medium text-violet-200'
                : 'border border-[#762BFF]/25 bg-[#111426] text-[#A6A0B5] hover:text-[#F8F7FC]'
            }`}
          >
            {type.replace(/_/g, ' ')}
          </button>
        ))}
      </div>

      {error && (
        <div className="rounded-xl border border-[#FF4D68]/40 bg-[#FF4D68]/15 px-3 py-2 text-xs text-[#FF4D68]">
          {error}
        </div>
      )}

      {isLoading ? (
        <p className="text-xs text-[#A6A0B5]">Loading documents...</p>
      ) : vaultDocs.length === 0 ? (
        <p className="text-sm text-[#A6A0B5]">
          No documents uploaded for this filter. Store your RC, insurance copy, warranty cards, purchase invoice, or service bills privately.
        </p>
      ) : (
        <div className="space-y-2.5">
          {vaultDocs.map((doc) => {
            const expBadge = docExpiryBadge(doc.expiryDate);
            return (
              <div
                key={doc.id}
                className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 px-4 py-3 text-xs"
              >
                <div className="flex items-center gap-3">
                  <FileText className="h-4 w-4 text-violet-400" />
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-medium text-[#F8F7FC]">{doc.originalFilename}</span>
                      <span className="rounded bg-[#171027] px-1.5 py-0.5 text-[10px] text-[#A6A0B5]">
                        {doc.docType}
                      </span>
                      {expBadge && (
                        <span
                          className={`inline-flex items-center gap-1 rounded px-1.5 py-0.5 text-[10px] font-medium ${expBadge.className}`}
                        >
                          <CalendarClock className="h-3 w-3" />
                          {expBadge.label}
                        </span>
                      )}
                    </div>
                    <div className="mt-0.5 text-[11px] text-[#A6A0B5]">
                      {(doc.sizeBytes / 1024).toFixed(1)} KB · Uploaded{' '}
                      {new Date(doc.uploadedAt).toLocaleDateString()}
                      {doc.notes ? ` · ${doc.notes}` : ''}
                    </div>
                  </div>
                </div>

                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => void handlePreview(doc)}
                    className="inline-flex items-center gap-1 rounded-lg border border-[#762BFF]/40 px-2.5 py-1 text-[#F8F7FC] hover:border-violet-400"
                    title="Preview document inline"
                  >
                    <Eye className="h-3 w-3" />
                    Preview
                  </button>
                  <button
                    type="button"
                    onClick={() => void handleOpenExternal(doc.id)}
                    className="inline-flex items-center gap-1 rounded-lg border border-[#762BFF]/40 px-2.5 py-1 text-[#F8F7FC] hover:border-violet-400"
                    title="Download / open in new tab"
                  >
                    <ExternalLink className="h-3 w-3" />
                    Open
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setEditingDoc(doc);
                      setEditExpiryDate(doc.expiryDate ?? '');
                      setEditNotes(doc.notes ?? '');
                    }}
                    className="text-[#A6A0B5] hover:text-[#F8F7FC]"
                    title="Edit expiry date / notes"
                  >
                    <Pencil className="h-3.5 w-3.5" />
                  </button>
                  <button
                    type="button"
                    onClick={() => void handleDelete(doc.id)}
                    className="text-[#A6A0B5] hover:text-[#FF4D68]"
                    title="Delete document"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* Inline Preview Modal */}
      {previewDoc && (
        <ModalPortal>
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#111426]/85 p-3 backdrop-blur-sm sm:p-4">
          <div className="flex h-[85dvh] max-h-[90dvh] w-full max-w-4xl flex-col rounded-2xl border border-[#762BFF]/25 bg-[#111426] p-4 shadow-2xl">
            <div className="mb-3 flex flex-wrap items-center justify-between gap-2 border-b border-[#762BFF]/25 pb-3">
              <div className="min-w-0 flex-1">
                <h4 className="truncate text-sm font-semibold text-[#F8F7FC]">
                  {previewDoc.doc.originalFilename}
                </h4>
                <p className="text-[11px] text-[#A6A0B5]">
                  {previewDoc.doc.docType.replace(/_/g, ' ')}
                  {previewDoc.doc.expiryDate ? ` · Expires ${previewDoc.doc.expiryDate}` : ''}
                </p>
              </div>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => void openExternalSafeUrl(previewDoc.externalUrl)}
                  className="inline-flex items-center gap-1 rounded-lg border border-[#762BFF]/40 px-3 py-1.5 text-xs text-[#F8F7FC] hover:border-violet-400"
                >
                  <ExternalLink className="h-3.5 w-3.5" />
                  Open Original
                </button>
                <button
                  type="button"
                  onClick={closePreview}
                  className="rounded-lg p-1 text-[#A6A0B5] hover:bg-[#171027] hover:text-[#F8F7FC]"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>
            </div>

            <div className="flex flex-1 items-center justify-center overflow-auto rounded-xl bg-[#111426] p-2">
              {previewDoc.doc.mimeType.startsWith('image/') ? (
                <img
                  src={previewDoc.url}
                  alt={previewDoc.doc.originalFilename}
                  className="max-h-full max-w-full rounded object-contain"
                />
              ) : (
                <iframe
                  title={previewDoc.doc.originalFilename}
                  src={previewDoc.url}
                  className="h-full w-full rounded border-0"
                />
              )}
            </div>
          </div>
        </div>
        </ModalPortal>
      )}

      {/* Edit Metadata Modal */}
      {editingDoc && (
        <ModalPortal>
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#09070F]/80 p-3 backdrop-blur-sm sm:p-4">
          <div className="max-h-[90dvh] w-full max-w-md overflow-y-auto overscroll-contain rounded-2xl border border-[#762BFF]/25 bg-[#111426] p-5 shadow-2xl sm:p-6">
            <div className="mb-4 flex items-center justify-between">
              <h4 className="text-base font-semibold text-[#F8F7FC]">Update Document Details</h4>
              <button
                type="button"
                onClick={() => setEditingDoc(null)}
                className="rounded-lg p-1 text-[#A6A0B5] hover:bg-[#171027] hover:text-[#F8F7FC]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <form onSubmit={handleSaveMetadata} className="space-y-3.5">
              <p className="text-xs text-[#A6A0B5]">{editingDoc.originalFilename}</p>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Expiry Date</label>
                <input
                  type="date"
                  value={editExpiryDate}
                  onChange={(e) => setEditExpiryDate(e.target.value)}
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs text-[#A6A0B5]">Notes</label>
                <input
                  type="text"
                  value={editNotes}
                  onChange={(e) => setEditNotes(e.target.value)}
                  placeholder="Optional reference notes"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setEditingDoc(null)}
                  className="rounded-xl border border-[#762BFF]/40 px-4 py-2 text-xs text-[#A6A0B5] hover:bg-[#171027]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="rounded-xl bg-violet-500 px-4 py-2 text-xs font-semibold text-white hover:bg-violet-400"
                >
                  Save Details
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
