import { useState, type ChangeEvent, type FormEvent } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { FileUp, X } from 'lucide-react';
import { ApiClientError } from '../../api/client';
import { expensesApi } from '../../api/endpoints';
import type { FastagImportResponse } from '../../api/types';

interface FastagImportModalProps {
  vehicleId: string;
  onClose: () => void;
}

const SAMPLE_CSV =
  'transaction_id,date,plaza,amount\nFTG-1001,2026-12-01,Attibele Toll Plaza,85.00\nFTG-1002,2026-12-02,Hosur Expressway,115.00';

export function FastagImportModal({ vehicleId, onClose }: FastagImportModalProps) {
  const queryClient = useQueryClient();
  const [sourceName, setSourceName] = useState('FASTag Bank Statement');
  const [csvContent, setCsvContent] = useState('');
  const [consentGranted, setConsentGranted] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<FastagImportResponse | null>(null);

  const handleFileChange = async (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const text = await file.text();
    setCsvContent(text);
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!consentGranted) {
      setError('Please confirm consent before importing FASTag transactions.');
      return;
    }
    setError(null);
    setSubmitting(true);
    try {
      const res = await expensesApi.importFastagCsv(vehicleId, {
        csvContent,
        sourceName: sourceName.trim() || undefined,
        consentGranted,
      });
      setResult(res);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['vehicle-expenses', vehicleId] }),
        queryClient.invalidateQueries({ queryKey: ['vehicle-tco', vehicleId] }),
        queryClient.invalidateQueries({ queryKey: ['dashboard-analytics'] }),
        queryClient.invalidateQueries({ queryKey: ['account-activity'] }),
      ]);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Could not import FASTag CSV');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#09070F]/80 p-3 backdrop-blur-sm sm:p-4">
      <div className="max-h-[90dvh] w-full max-w-lg overflow-y-auto overscroll-contain rounded-2xl border border-[#762BFF]/25 bg-[#111426] p-5 shadow-2xl sm:p-6">
        <div className="mb-4 flex items-center justify-between">
          <div>
            <h4 className="text-base font-semibold text-[#F8F7FC]">Import FASTag CSV Statement</h4>
            <p className="text-xs text-[#A6A0B5]">
              Deduplicates by transaction ID and tags entries with IMPORTED provenance.
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg p-1 text-[#A6A0B5] hover:bg-[#171027] hover:text-[#F8F7FC]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-3.5 text-xs">
          <div>
            <label className="mb-1 block text-[#A6A0B5]">Statement Provider / Bank Label</label>
            <input
              value={sourceName}
              onChange={(e) => setSourceName(e.target.value)}
              placeholder="ICICI FASTag / HDFC FASTag"
              className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
            />
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2">
            <label className="inline-flex cursor-pointer items-center gap-1.5 rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-[#F8F7FC] hover:border-teal-400">
              <FileUp className="h-3.5 w-3.5 text-teal-400" />
              <span>Choose CSV File</span>
              <input type="file" accept=".csv,text/csv" onChange={handleFileChange} className="hidden" />
            </label>
            <button
              type="button"
              onClick={() => setCsvContent(SAMPLE_CSV)}
              className="text-[#FF278B] hover:text-sky-200"
            >
              Load Sample Format
            </button>
          </div>

          <div>
            <label className="mb-1 block text-[#A6A0B5]">
              CSV Content (columns: transaction_id, date, plaza, amount) *
            </label>
            <textarea
              required
              rows={5}
              value={csvContent}
              onChange={(e) => setCsvContent(e.target.value)}
              placeholder={SAMPLE_CSV}
              className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 font-mono text-xs text-[#F8F7FC]"
            />
          </div>

          <label className="flex items-start gap-2 rounded-xl border border-[#762BFF]/25 bg-[#111426] p-3 text-[#A6A0B5]">
            <input
              type="checkbox"
              checked={consentGranted}
              onChange={(e) => setConsentGranted(e.target.checked)}
              className="mt-0.5 rounded border-[#762BFF]/40"
            />
            <span>
              I consent to GarageOS importing these toll statement entries and logging this DPDP consent grant.
            </span>
          </label>

          {error && (
            <p className="rounded-xl border border-[#FF4D68]/40 bg-[#FF4D68]/15 px-3 py-2 text-[#FF4D68]">
              {error}
            </p>
          )}

          {result && (
            <div className="rounded-xl border border-[#762BFF]/35 bg-[#FF278B]/15 px-3 py-2 text-[#FF278B]">
              Imported <strong>{result.importedCount}</strong> toll entries (skipped{' '}
              {result.skippedDuplicatesCount} duplicates, {result.skippedInvalidCount} invalid rows).
            </div>
          )}

          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={onClose}
              className="rounded-xl border border-[#762BFF]/40 px-4 py-2 text-[#A6A0B5] hover:bg-[#171027]"
            >
              Close
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="rounded-xl bg-teal-500 px-4 py-2 font-semibold text-white hover:bg-teal-400 disabled:opacity-60"
            >
              {submitting ? 'Importing...' : 'Import Statement'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
