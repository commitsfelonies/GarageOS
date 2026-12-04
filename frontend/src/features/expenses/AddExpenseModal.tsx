import { useState, type ChangeEvent, type FormEvent } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { Info, Upload, X } from 'lucide-react';
import { ApiClientError, uploadPresignedFile } from '../../api/client';
import {
  complianceApi,
  documentsApi,
  expensesApi,
  fuelApi,
  maintenanceApi,
} from '../../api/endpoints';
import type {
  DocumentType,
  EmissionResult,
  ExpenseEntry,
  ExpenseSubtype,
  PaymentMethod,
  PolicyType,
} from '../../api/types';
import { InsurerAutocomplete } from '../compliance/InsurerAutocomplete';
import {
  EXPENSE_CATEGORY_CATALOG,
  PAYMENT_METHOD_OPTIONS,
  getExpenseCategoryDefinition,
} from './expenseCategories';

interface AddExpenseModalProps {
  vehicleId: string;
  currentOdometer: number;
  currencyCode: string;
  distanceUnit: string;
  volumeUnit: string;
  registrationNumber?: string;
  initialExpense?: ExpenseEntry | null;
  onClose: () => void;
}

function addMonthsIso(baseDate: string, months: number): string {
  const date = new Date(`${baseDate}T00:00:00Z`);
  if (Number.isNaN(date.getTime())) {
    return baseDate;
  }
  date.setUTCMonth(date.getUTCMonth() + months);
  return date.toISOString().slice(0, 10);
}

function addOneYearMinusDayIso(baseDate: string): string {
  const date = new Date(`${baseDate}T00:00:00Z`);
  if (Number.isNaN(date.getTime())) {
    return baseDate;
  }
  date.setUTCFullYear(date.getUTCFullYear() + 1);
  date.setUTCDate(date.getUTCDate() - 1);
  return date.toISOString().slice(0, 10);
}

export function AddExpenseModal({
  vehicleId,
  currentOdometer,
  currencyCode,
  distanceUnit,
  volumeUnit,
  initialExpense = null,
  onClose,
}: AddExpenseModalProps) {
  const queryClient = useQueryClient();
  const today = new Date().toISOString().slice(0, 10);
  const isEditingManual = Boolean(initialExpense);
  const initSubtype: ExpenseSubtype = initialExpense?.expenseSubtype ?? 'FASTAG_TOLL';
  const initMeta = initialExpense?.metadata ?? {};

  const [subtype, setSubtype] = useState<ExpenseSubtype>(initSubtype);
  const categoryDef = getExpenseCategoryDefinition(subtype);

  // Common fields
  const [amount, setAmount] = useState(
    initialExpense ? String(initialExpense.amount) : ''
  );
  const [incurredDate, setIncurredDate] = useState(
    initialExpense?.incurredDate ?? today
  );
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>(
    initialExpense?.paymentMethod ?? categoryDef.defaultPaymentMethod
  );
  const [notes, setNotes] = useState(initialExpense?.notes ?? '');
  const [receiptDocId, setReceiptDocId] = useState<string | undefined>(
    initialExpense?.receiptDocId ?? undefined
  );
  const [receiptFilename, setReceiptFilename] = useState<string | null>(
    initialExpense?.receiptDocId ? 'Attached receipt' : null
  );
  const [uploadingReceipt, setUploadingReceipt] = useState(false);

  // Shared contextual fields
  const [customTitle, setCustomTitle] = useState(
    initSubtype === 'CUSTOM' && initialExpense ? initialExpense.title : ''
  );
  const [providerOrVendor, setProviderOrVendor] = useState(
    initMeta.providerName ?? initMeta.vendorName ?? ''
  );
  const [location, setLocation] = useState(
    initMeta.tollPlaza ?? initMeta.location ?? initMeta.authority ?? ''
  );
  const [itemOrWorkDetails, setItemOrWorkDetails] = useState(initMeta.itemDetails ?? '');
  const [reasonOrViolation, setReasonOrViolation] = useState(
    initMeta.reason ?? initMeta.violation ?? ''
  );
  const [odometerReading, setOdometerReading] = useState(String(currentOdometer));

  // Fuel-specific fields
  const [fuelQuantity, setFuelQuantity] = useState('');
  const [fuelUnitPrice, setFuelUnitPrice] = useState('');
  const [fuelGrade, setFuelGrade] = useState('');
  const [isFullTank, setIsFullTank] = useState(true);

  // PUC-specific fields
  const [certificateNumber, setCertificateNumber] = useState('');
  const [pucExpiryDate, setPucExpiryDate] = useState(() => addMonthsIso(today, 6));
  const [emissionResult, setEmissionResult] = useState<EmissionResult>('PASS');

  // Insurance-specific fields
  const [policyNumber, setPolicyNumber] = useState('');
  const [policyType, setPolicyType] = useState<PolicyType>('COMPREHENSIVE');
  const [insuranceExpiryDate, setInsuranceExpiryDate] = useState(() =>
    addOneYearMinusDayIso(today)
  );
  const [insuredDeclaredValue, setInsuredDeclaredValue] = useState('');

  // Road tax / washing / RSA helper field
  const [serviceOrTaxType, setServiceOrTaxType] = useState('');

  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleCategoryChange = (nextSubtype: ExpenseSubtype) => {
    const nextDef = getExpenseCategoryDefinition(nextSubtype);
    setSubtype(nextSubtype);
    setPaymentMethod(nextDef.defaultPaymentMethod);
    setError(null);
  };

  const handleDateChange = (nextDate: string) => {
    setIncurredDate(nextDate);
    if (subtype === 'PUC_CERTIFICATE') {
      setPucExpiryDate(addMonthsIso(nextDate, 6));
    } else if (subtype === 'INSURANCE_PREMIUM') {
      setInsuranceExpiryDate(addOneYearMinusDayIso(nextDate));
    }
  };

  const handleReceiptUpload = async (e: ChangeEvent<HTMLInputElement>, docType: DocumentType) => {
    const file = e.target.files?.[0];
    if (!file) {
      return;
    }
    setUploadingReceipt(true);
    setError(null);
    try {
      const presigned = await documentsApi.requestUploadUrl(vehicleId, {
        docType,
        originalFilename: file.name,
        mimeType: file.type || 'application/octet-stream',
        sizeBytes: file.size,
      });

      const uploadRes = await uploadPresignedFile(presigned.uploadUrl, file);
      if (!uploadRes.ok) {
        throw new Error(`Upload failed with status ${uploadRes.status}`);
      }

      const confirmed = await documentsApi.confirmUpload(vehicleId, presigned.documentId, false);
      setReceiptDocId(confirmed.id);
      setReceiptFilename(confirmed.originalFilename);
      await queryClient.invalidateQueries({ queryKey: ['vehicle-documents', vehicleId] });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to upload receipt');
    } finally {
      setUploadingReceipt(false);
      e.target.value = '';
    }
  };

  const buildStandaloneMetadata = (): Record<string, string> | undefined => {
    const entries: Record<string, string> = {};
    const trimmedLocation = location.trim();
    const trimmedProvider = providerOrVendor.trim();
    const trimmedItem = itemOrWorkDetails.trim();
    const trimmedReason = reasonOrViolation.trim();
    const trimmedType = serviceOrTaxType.trim();

    if (subtype === 'FASTAG_TOLL' && trimmedLocation) {
      entries.tollPlaza = trimmedLocation;
    }
    if (subtype === 'TOWING') {
      if (trimmedProvider) entries.providerName = trimmedProvider;
      if (trimmedReason) entries.reason = trimmedReason;
      if (trimmedLocation) entries.location = trimmedLocation;
    }
    if (subtype === 'PARKING') {
      if (trimmedLocation) entries.location = trimmedLocation;
      if (trimmedType) entries.duration = trimmedType;
    }
    if (subtype === 'WASHING_DETAILING') {
      if (trimmedProvider) entries.vendorName = trimmedProvider;
      if (trimmedType) entries.serviceType = trimmedType;
    }
    if (subtype === 'SPARE_PARTS' || subtype === 'ACCESSORIES') {
      if (trimmedItem) entries.itemDetails = trimmedItem;
      if (trimmedProvider) entries.vendorName = trimmedProvider;
    }
    if (subtype === 'ROADSIDE_ASSISTANCE') {
      if (trimmedProvider) entries.providerName = trimmedProvider;
      if (trimmedReason) entries.reason = trimmedReason;
    }
    if (subtype === 'ROAD_TAX_REGISTRATION') {
      if (trimmedType) entries.taxType = trimmedType;
      if (trimmedLocation) entries.authority = trimmedLocation;
    }
    if (subtype === 'TRAFFIC_FINES') {
      if (trimmedReason) entries.violation = trimmedReason;
      if (trimmedLocation) entries.location = trimmedLocation;
    }
    if (subtype === 'CUSTOM' && trimmedProvider) {
      entries.vendorName = trimmedProvider;
    }

    return Object.keys(entries).length > 0 ? entries : undefined;
  };

  const invalidateAllRelatedQueries = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['vehicle-expenses', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['vehicle-tco', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['dashboard-analytics'] }),
      queryClient.invalidateQueries({ queryKey: ['fuel-logs', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['fuel-trends', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['maintenance-records', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['insurance-policies', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['puc-certificates', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['reminders', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['upcoming-reminders'] }),
      queryClient.invalidateQueries({ queryKey: ['vehicle', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['odometer-logs', vehicleId] }),
      queryClient.invalidateQueries({ queryKey: ['vehicles'] }),
    ]);
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);

    const parsedAmount = amount ? Number(amount) : NaN;
    if (!Number.isFinite(parsedAmount) || parsedAmount <= 0) {
      setError('Please enter a valid positive amount.');
      return;
    }

    setSaving(true);
    try {
      if (categoryDef.routingTarget === 'FUEL') {
        const qty = Number(fuelQuantity);
        if (!Number.isFinite(qty) || qty <= 0) {
          throw new Error(`Please enter a valid fuel quantity (${volumeUnit}).`);
        }
        await fuelApi.create(vehicleId, {
          odometerReading: Number(odometerReading),
          quantity: qty,
          unitPrice: fuelUnitPrice ? Number(fuelUnitPrice) : undefined,
          totalAmount: parsedAmount,
          isFullTank,
          fuelGrade: fuelGrade.trim() || undefined,
          stationName: providerOrVendor.trim() || undefined,
          fueledAt: `${incurredDate}T12:00:00Z`,
          notes: notes.trim() || undefined,
        });
      } else if (categoryDef.routingTarget === 'PUC') {
        await complianceApi.createPuc(vehicleId, {
          certificateNumber: certificateNumber.trim(),
          testingCentreName: providerOrVendor.trim() || undefined,
          issueDate: incurredDate,
          expiryDate: pucExpiryDate,
          emissionResult,
          testCost: parsedAmount,
          certificateDocId: receiptDocId,
        });
      } else if (categoryDef.routingTarget === 'INSURANCE') {
        await complianceApi.createInsurance(vehicleId, {
          insurerName: providerOrVendor.trim(),
          policyNumber: policyNumber.trim(),
          policyType,
          startDate: incurredDate,
          expiryDate: insuranceExpiryDate,
          premiumAmount: parsedAmount,
          insuredDeclaredValue: insuredDeclaredValue ? Number(insuredDeclaredValue) : undefined,
          policyDocId: receiptDocId,
        });
      } else if (categoryDef.routingTarget === 'MAINTENANCE') {
        const fallbackTitle = categoryDef.label;
        const resolvedTitle = itemOrWorkDetails.trim() || fallbackTitle;
        await maintenanceApi.createRecord(vehicleId, {
          category: categoryDef.maintenanceCategory ?? 'GENERAL_SERVICE',
          title: resolvedTitle,
          description: notes.trim() || undefined,
          serviceDate: incurredDate,
          odometerAtService: odometerReading ? Number(odometerReading) : undefined,
          providerName: providerOrVendor.trim() || undefined,
          providerLocation: location.trim() || undefined,
          totalCost: parsedAmount,
          invoiceDocId: receiptDocId,
        });
      } else {
        if (subtype === 'CUSTOM' && !customTitle.trim()) {
          throw new Error('Please enter a custom expense description.');
        }
        const manualPayload = {
          category: categoryDef.defaultCategory,
          expenseSubtype: subtype,
          paymentMethod,
          amount: parsedAmount,
          incurredDate,
          title: subtype === 'CUSTOM' ? customTitle.trim() : undefined,
          notes: notes.trim() || undefined,
          receiptDocId,
          metadata: buildStandaloneMetadata(),
        };
        if (initialExpense) {
          await expensesApi.updateManual(vehicleId, initialExpense.id, manualPayload);
        } else {
          await expensesApi.createManual(vehicleId, manualPayload);
        }
      }

      await invalidateAllRelatedQueries();
      onClose();
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.message);
      } else if (err instanceof Error) {
        setError(err.message);
      } else {
        setError('Failed to save expense');
      }
    } finally {
      setSaving(false);
    }
  };

  const supportsDocumentUpload = categoryDef.routingTarget !== 'FUEL';

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-[#09070F]/80 p-3 backdrop-blur-sm sm:p-4"
      role="dialog"
      aria-modal="true"
      aria-label={isEditingManual ? 'Edit Expense' : 'Add Expense'}
    >
      <div className="max-h-[90dvh] w-full max-w-lg overflow-y-auto overscroll-contain rounded-2xl border border-[#762BFF]/25 bg-[#111426] p-5 shadow-2xl sm:p-6">
        <div className="mb-4 flex items-center justify-between">
          <div>
            <h4 className="text-base font-semibold text-[#F8F7FC]">
              {isEditingManual ? 'Edit Expense' : 'Add Expense'}
            </h4>
            <p className="text-xs text-[#A6A0B5]">
              Select a category to see tailored fields and keep your expense ledger unified.
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close modal"
            className="rounded-lg p-1 text-[#A6A0B5] hover:bg-[#171027] hover:text-[#F8F7FC]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4">
          {/* 1. Category Selection */}
          <div>
            <label
              htmlFor="expense-subtype-select"
              className="mb-1 block text-xs font-medium text-[#A6A0B5]"
            >
              Expense Type
            </label>
            <select
              id="expense-subtype-select"
              value={subtype}
              onChange={(e) => handleCategoryChange(e.target.value as ExpenseSubtype)}
              className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2.5 text-sm text-[#F8F7FC] focus:border-teal-500 focus:outline-none"
            >
              {(isEditingManual
                ? EXPENSE_CATEGORY_CATALOG.filter((item) => item.routingTarget === 'EXPENSE')
                : EXPENSE_CATEGORY_CATALOG
              ).map((item) => (
                <option key={item.subtype} value={item.subtype}>
                  {item.label}
                </option>
              ))}
            </select>
            <p className="mt-1 text-[11px] text-[#A6A0B5]">{categoryDef.description}</p>
            {categoryDef.syncSourceLabel && (
              <div className="mt-2 flex items-start gap-2 rounded-xl border border-teal-500/30 bg-teal-500/10 px-3 py-2 text-[11px] text-teal-200">
                <Info className="mt-0.5 h-3.5 w-3.5 shrink-0 text-teal-400" />
                <span>{categoryDef.syncSourceLabel}</span>
              </div>
            )}
          </div>

          {/* 2. Common Top Fields: Amount + Date (+ Payment Method for standalone) */}
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                Amount ({currencyCode}) *
              </label>
              <input
                type="number"
                required
                min={0.01}
                step="0.01"
                value={amount}
                onChange={(e) => setAmount(e.target.value)}
                placeholder="0.00"
                className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                {subtype === 'PUC_CERTIFICATE' || subtype === 'INSURANCE_PREMIUM'
                  ? 'Start / Issue Date *'
                  : 'Date *'}
              </label>
              <input
                type="date"
                required
                value={incurredDate}
                onChange={(e) => handleDateChange(e.target.value)}
                className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
              />
            </div>
          </div>

          {categoryDef.routingTarget === 'EXPENSE' && (
            <div>
              <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                Payment Method
              </label>
              <select
                value={paymentMethod}
                onChange={(e) => setPaymentMethod(e.target.value as PaymentMethod)}
                className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
              >
                {PAYMENT_METHOD_OPTIONS.map((option) => (
                  <option key={option.value} value={option.value}>
                    {option.label}
                  </option>
                ))}
              </select>
            </div>
          )}

          {/* 3. Dynamic Category-Specific Fields */}
          {subtype === 'FASTAG_TOLL' && (
            <div>
              <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                Toll Plaza / Location
              </label>
              <input
                type="text"
                value={location}
                onChange={(e) => setLocation(e.target.value)}
                placeholder="e.g. Kherki Daula Toll Plaza, NH-48"
                className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
              />
            </div>
          )}

          {subtype === 'PUC_CERTIFICATE' && (
            <div className="space-y-3 rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-3.5">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                    Certificate Number *
                  </label>
                  <input
                    type="text"
                    required
                    value={certificateNumber}
                    onChange={(e) => setCertificateNumber(e.target.value)}
                    placeholder="e.g. PUC-MH12-9012"
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                    Valid Until (Expiry) *
                  </label>
                  <input
                    type="date"
                    required
                    value={pucExpiryDate}
                    onChange={(e) => setPucExpiryDate(e.target.value)}
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                    Testing Centre
                  </label>
                  <input
                    type="text"
                    value={providerOrVendor}
                    onChange={(e) => setProviderOrVendor(e.target.value)}
                    placeholder="e.g. HP Auto Emission Centre"
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                    Emission Result
                  </label>
                  <select
                    value={emissionResult}
                    onChange={(e) => setEmissionResult(e.target.value as EmissionResult)}
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  >
                    <option value="PASS">PASS</option>
                    <option value="FAIL">FAIL</option>
                  </select>
                </div>
              </div>
            </div>
          )}

          {subtype === 'TOWING' && (
            <div className="space-y-3 rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-3.5">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                    Towing Service Provider
                  </label>
                  <input
                    type="text"
                    value={providerOrVendor}
                    onChange={(e) => setProviderOrVendor(e.target.value)}
                    placeholder="e.g. Crossroads RSA"
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                    Reason
                  </label>
                  <input
                    type="text"
                    value={reasonOrViolation}
                    onChange={(e) => setReasonOrViolation(e.target.value)}
                    placeholder="e.g. Alternator failure"
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                  Pickup / Drop Location
                </label>
                <input
                  type="text"
                  value={location}
                  onChange={(e) => setLocation(e.target.value)}
                  placeholder="e.g. Outer Ring Road to Service Centre"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
            </div>
          )}

          {subtype === 'FUEL' && (
            <div className="space-y-3 rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-3.5">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                    Odometer ({distanceUnit}) *
                  </label>
                  <input
                    type="number"
                    required
                    min={0}
                    value={odometerReading}
                    onChange={(e) => setOdometerReading(e.target.value)}
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                    Quantity ({volumeUnit}) *
                  </label>
                  <input
                    type="number"
                    required
                    min={0.01}
                    step="0.001"
                    value={fuelQuantity}
                    onChange={(e) => setFuelQuantity(e.target.value)}
                    placeholder="e.g. 32.5"
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
              </div>
              <div className="grid grid-cols-3 gap-3">
                <div>
                  <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                    Unit Price
                  </label>
                  <input
                    type="number"
                    min={0.01}
                    step="0.01"
                    value={fuelUnitPrice}
                    onChange={(e) => setFuelUnitPrice(e.target.value)}
                    placeholder="Auto"
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                    Station
                  </label>
                  <input
                    type="text"
                    value={providerOrVendor}
                    onChange={(e) => setProviderOrVendor(e.target.value)}
                    placeholder="e.g. IndianOil"
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                    Fuel Grade
                  </label>
                  <input
                    type="text"
                    value={fuelGrade}
                    onChange={(e) => setFuelGrade(e.target.value)}
                    placeholder="e.g. XP95"
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
              </div>
              <label className="flex items-center gap-2 text-xs text-[#A6A0B5]">
                <input
                  type="checkbox"
                  checked={isFullTank}
                  onChange={(e) => setIsFullTank(e.target.checked)}
                  className="h-4 w-4 rounded border-[#762BFF]/40 bg-[#111426] accent-teal-500"
                />
                Full tank refill (enables mileage tracking)
              </label>
            </div>
          )}

          {subtype === 'INSURANCE_PREMIUM' && (
            <div className="space-y-3 rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-3.5">
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                  Insurer Name *
                </label>
                <InsurerAutocomplete
                  value={providerOrVendor}
                  onChange={(val) => setProviderOrVendor(val)}
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                    Policy Number *
                  </label>
                  <input
                    type="text"
                    required
                    value={policyNumber}
                    onChange={(e) => setPolicyNumber(e.target.value)}
                    placeholder="e.g. POL-2026-8841"
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                    Policy Type
                  </label>
                  <select
                    value={policyType}
                    onChange={(e) => setPolicyType(e.target.value as PolicyType)}
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  >
                    <option value="COMPREHENSIVE">Comprehensive</option>
                    <option value="THIRD_PARTY">Third Party</option>
                    <option value="OWN_DAMAGE">Own Damage</option>
                  </select>
                </div>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                    Expiry Date *
                  </label>
                  <input
                    type="date"
                    required
                    value={insuranceExpiryDate}
                    onChange={(e) => setInsuranceExpiryDate(e.target.value)}
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                    IDV ({currencyCode})
                  </label>
                  <input
                    type="number"
                    min={0}
                    step="0.01"
                    value={insuredDeclaredValue}
                    onChange={(e) => setInsuredDeclaredValue(e.target.value)}
                    placeholder="Optional"
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
              </div>
            </div>
          )}

          {categoryDef.routingTarget === 'MAINTENANCE' && (
            <div className="space-y-3 rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-3.5">
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                  {subtype === 'TYRES_PUNCTURE' || subtype === 'BATTERY_REPLACEMENT'
                    ? 'Item / Work Details *'
                    : subtype === 'OIL_LUBRICANTS'
                      ? 'Oil / Lubricant Used *'
                      : 'Work Performed *'}
                </label>
                <input
                  type="text"
                  required
                  value={itemOrWorkDetails}
                  onChange={(e) => setItemOrWorkDetails(e.target.value)}
                  placeholder={
                    subtype === 'TYRES_PUNCTURE'
                      ? 'e.g. Rear right puncture patch & balancing'
                      : subtype === 'BATTERY_REPLACEMENT'
                        ? 'e.g. Amaron Flo DIN50 12V battery'
                        : subtype === 'OIL_LUBRICANTS'
                          ? 'e.g. 5W-30 synthetic engine oil + filter'
                          : 'e.g. Brake caliper & pad inspection'
                  }
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                    {subtype === 'TYRES_PUNCTURE' || subtype === 'BATTERY_REPLACEMENT'
                      ? 'Vendor / Shop Name'
                      : 'Mechanic / Workshop Name'}
                  </label>
                  <input
                    type="text"
                    value={providerOrVendor}
                    onChange={(e) => setProviderOrVendor(e.target.value)}
                    placeholder="e.g. Bosch Car Service"
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                    Odometer ({distanceUnit})
                  </label>
                  <input
                    type="number"
                    min={0}
                    value={odometerReading}
                    onChange={(e) => setOdometerReading(e.target.value)}
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
              </div>
              {(subtype === 'LOCAL_MECHANIC_REPAIR' || subtype === 'GENERAL_MAINTENANCE') && (
                <div>
                  <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                    Workshop Location
                  </label>
                  <input
                    type="text"
                    value={location}
                    onChange={(e) => setLocation(e.target.value)}
                    placeholder="e.g. Indiranagar 100ft Road"
                    className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                  />
                </div>
              )}
            </div>
          )}

          {subtype === 'PARKING' && (
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                  Parking Location
                </label>
                <input
                  type="text"
                  value={location}
                  onChange={(e) => setLocation(e.target.value)}
                  placeholder="e.g. Terminal 2 Multi-level Parking"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                  Duration / Notes
                </label>
                <input
                  type="text"
                  value={serviceOrTaxType}
                  onChange={(e) => setServiceOrTaxType(e.target.value)}
                  placeholder="e.g. 6 hours"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
            </div>
          )}

          {subtype === 'WASHING_DETAILING' && (
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                  Service Package
                </label>
                <input
                  type="text"
                  value={serviceOrTaxType}
                  onChange={(e) => setServiceOrTaxType(e.target.value)}
                  placeholder="e.g. Foam wash + interior vacuum"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                  Studio / Wash Bay
                </label>
                <input
                  type="text"
                  value={providerOrVendor}
                  onChange={(e) => setProviderOrVendor(e.target.value)}
                  placeholder="e.g. 3M Car Care"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
            </div>
          )}

          {(subtype === 'SPARE_PARTS' || subtype === 'ACCESSORIES') && (
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                  Item Details
                </label>
                <input
                  type="text"
                  value={itemOrWorkDetails}
                  onChange={(e) => setItemOrWorkDetails(e.target.value)}
                  placeholder={
                    subtype === 'SPARE_PARTS'
                      ? 'e.g. Bosch AeroTwin Wiper Blades'
                      : 'e.g. 70mai A500S Dashcam'
                  }
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                  Vendor / Store
                </label>
                <input
                  type="text"
                  value={providerOrVendor}
                  onChange={(e) => setProviderOrVendor(e.target.value)}
                  placeholder="e.g. Boodmo / Amazon"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
            </div>
          )}

          {subtype === 'ROADSIDE_ASSISTANCE' && (
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                  RSA Provider
                </label>
                <input
                  type="text"
                  value={providerOrVendor}
                  onChange={(e) => setProviderOrVendor(e.target.value)}
                  placeholder="e.g. Allianz / OEM RSA"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                  Service / Plan Details
                </label>
                <input
                  type="text"
                  value={reasonOrViolation}
                  onChange={(e) => setReasonOrViolation(e.target.value)}
                  placeholder="e.g. Annual RSA renewal"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
            </div>
          )}

          {subtype === 'ROAD_TAX_REGISTRATION' && (
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                  Tax / Fee Type
                </label>
                <input
                  type="text"
                  value={serviceOrTaxType}
                  onChange={(e) => setServiceOrTaxType(e.target.value)}
                  placeholder="e.g. State Road Tax / RC Transfer"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                  RTO / Authority
                </label>
                <input
                  type="text"
                  value={location}
                  onChange={(e) => setLocation(e.target.value)}
                  placeholder="e.g. Parivahan / KA-01 RTO"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
            </div>
          )}

          {subtype === 'TRAFFIC_FINES' && (
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                  Violation / Challan Type
                </label>
                <input
                  type="text"
                  value={reasonOrViolation}
                  onChange={(e) => setReasonOrViolation(e.target.value)}
                  placeholder="e.g. Overspeeding camera challan"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                  Location / Challan Ref
                </label>
                <input
                  type="text"
                  value={location}
                  onChange={(e) => setLocation(e.target.value)}
                  placeholder="e.g. Bandra-Worli Sea Link"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
            </div>
          )}

          {subtype === 'CUSTOM' && (
            <div className="space-y-3">
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                  Custom Expense Description *
                </label>
                <input
                  type="text"
                  required
                  value={customTitle}
                  onChange={(e) => setCustomTitle(e.target.value)}
                  placeholder="e.g. Key fob battery & spare key programming"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                  Vendor / Payee (Optional)
                </label>
                <input
                  type="text"
                  value={providerOrVendor}
                  onChange={(e) => setProviderOrVendor(e.target.value)}
                  placeholder="e.g. Auto Keys Studio"
                  className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
                />
              </div>
            </div>
          )}

          {/* 4. Consistent Common Bottom Fields: Notes & Receipt Upload */}
          {categoryDef.routingTarget !== 'PUC' && categoryDef.routingTarget !== 'INSURANCE' && (
            <div>
              <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">Notes</label>
              <textarea
                rows={2}
                value={notes}
                onChange={(e) => setNotes(e.target.value)}
                placeholder="Optional additional remarks..."
                className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC]"
              />
            </div>
          )}

          {supportsDocumentUpload ? (
            <div>
              <label className="mb-1 block text-xs font-medium text-[#A6A0B5]">
                Receipt / Invoice Upload (Optional)
              </label>
              <label className="flex cursor-pointer items-center justify-between rounded-xl border border-dashed border-[#762BFF]/40 bg-[#09070F]/75 px-3 py-2.5 text-xs text-[#A6A0B5] hover:border-teal-500/60">
                <span className="truncate">
                  {uploadingReceipt
                    ? 'Uploading to secure storage...'
                    : receiptFilename
                      ? `Attached: ${receiptFilename}`
                      : 'Attach PDF or image receipt'}
                </span>
                <Upload className="ml-2 h-4 w-4 shrink-0 text-teal-400" />
                <input
                  type="file"
                  accept="image/*,.pdf"
                  disabled={uploadingReceipt}
                  onChange={(e) => void handleReceiptUpload(e, categoryDef.uploadDocType)}
                  className="hidden"
                />
              </label>
            </div>
          ) : (
            <p className="text-[11px] text-[#A6A0B5]">
              Fuel slips can be archived anytime in the Document Vault section below.
            </p>
          )}

          {error && (
            <p className="rounded-lg bg-[#FF4D68]/15 px-3 py-2 text-xs text-[#FF4D68]">{error}</p>
          )}

          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={onClose}
              className="rounded-xl border border-[#762BFF]/40 px-4 py-2 text-xs text-[#A6A0B5] hover:bg-[#171027]"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={saving || uploadingReceipt}
              className="rounded-xl bg-teal-500 px-4 py-2 text-xs font-semibold text-white hover:bg-teal-400 disabled:opacity-60"
            >
              {saving ? 'Saving...' : 'Save Expense'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
