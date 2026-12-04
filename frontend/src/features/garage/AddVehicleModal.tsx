import { useEffect, useState, type FormEvent } from 'react';
import { CheckCircle2, MapPin, Search, X } from 'lucide-react';
import { ApiClientError } from '../../api/client';
import { catalogueApi, vehiclesApi } from '../../api/endpoints';
import type {
  BodyStyle,
  CatalogueModel,
  FuelType,
  ParsedRtoPrefix,
  TransmissionType,
  Vehicle,
  VehicleType,
} from '../../api/types';

interface AddVehicleModalProps {
  accountId: string;
  onClose: () => void;
  onCreated: (vehicle: Vehicle) => void;
}

const VEHICLE_TYPES: VehicleType[] = ['CAR', 'SUV', 'EV', 'MOTORCYCLE', 'SCOOTER', 'TRUCK', 'OTHER'];
const BODY_STYLES: BodyStyle[] = [
  'SUV',
  'SEDAN',
  'HATCHBACK',
  'MPV',
  'PICKUP',
  'COUPE',
  'CONVERTIBLE',
  'MOTORCYCLE',
  'SCOOTER',
  'OTHER',
];
const FUEL_TYPES: FuelType[] = ['PETROL', 'DIESEL', 'CNG', 'ELECTRIC', 'HYBRID', 'OTHER'];
const TRANSMISSIONS: TransmissionType[] = [
  'MANUAL',
  'AUTOMATIC',
  'AMT',
  'CVT',
  'DCT',
  'EV_SINGLE_SPEED',
  'OTHER',
];

export function AddVehicleModal({ accountId, onClose, onCreated }: AddVehicleModalProps) {
  const [registrationNumber, setRegistrationNumber] = useState('');
  const [rtoPreview, setRtoPreview] = useState<ParsedRtoPrefix | null>(null);
  const [checkingPrefix, setCheckingPrefix] = useState(false);

  const [catalogueQuery, setCatalogueQuery] = useState('');
  const [selectedOemFilter, setSelectedOemFilter] = useState('');
  const [manufacturers, setManufacturers] = useState<string[]>([]);
  const [catalogueResults, setCatalogueResults] = useState<CatalogueModel[]>([]);
  const [selectedCatalogueModel, setSelectedCatalogueModel] = useState<CatalogueModel | null>(null);

  const [vehicleType, setVehicleType] = useState<VehicleType>('CAR');
  const [bodyStyle, setBodyStyle] = useState<BodyStyle>('HATCHBACK');
  const [manufacturer, setManufacturer] = useState('');
  const [model, setModel] = useState('');
  const [generation, setGeneration] = useState('');
  const [variant, setVariant] = useState('');
  const [exteriorColor, setExteriorColor] = useState('');
  const [nickname, setNickname] = useState('');
  const [manufacturingYear, setManufacturingYear] = useState(new Date().getFullYear());
  const [fuelType, setFuelType] = useState<FuelType>('PETROL');
  const [transmission, setTransmission] = useState<TransmissionType>('MANUAL');
  const [vin, setVin] = useState('');
  const [currentOdometer, setCurrentOdometer] = useState('0');
  const [purchaseDate, setPurchaseDate] = useState('');
  const [purchasePrice, setPurchasePrice] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    catalogueApi
      .listManufacturers()
      .then(setManufacturers)
      .catch(() => setManufacturers([]));
  }, []);

  useEffect(() => {
    let active = true;
    catalogueApi
      .searchModels({
        query: catalogueQuery.trim() || undefined,
        manufacturer: selectedOemFilter || undefined,
      })
      .then((res) => {
        if (active) setCatalogueResults(res.slice(0, 8));
      })
      .catch(() => {
        if (active) setCatalogueResults([]);
      });
    return () => {
      active = false;
    };
  }, [catalogueQuery, selectedOemFilter]);

  const handleCheckRegistrationPrefix = async () => {
    if (!registrationNumber.trim()) return;
    setCheckingPrefix(true);
    try {
      const parsed = await catalogueApi.parseRtoPrefix(registrationNumber.trim());
      setRtoPreview(parsed);
      if (parsed.normalizedRegistration) {
        setRegistrationNumber(parsed.normalizedRegistration);
      }
    } catch {
      setRtoPreview(null);
    } finally {
      setCheckingPrefix(false);
    }
  };

  const applyCatalogueEntry = (entry: CatalogueModel) => {
    setSelectedCatalogueModel(entry);
    setManufacturer(entry.manufacturer);
    setModel(entry.model);
    setGeneration(entry.generation);
    setBodyStyle(entry.bodyStyle);
    setVehicleType(entry.vehicleType);
    if (entry.variants.length > 0) setVariant(entry.variants[0]);
    if (entry.fuelTypes.length > 0) setFuelType(entry.fuelTypes[0]);
    if (entry.transmissions.length > 0) setTransmission(entry.transmissions[0]);
    if (entry.exteriorColors.length > 0) setExteriorColor(entry.exteriorColors[0]);
    const currentYear = new Date().getFullYear();
    const clampedYear = Math.min(currentYear, Math.max(entry.yearFrom, entry.yearTo ?? currentYear));
    setManufacturingYear(clampedYear);
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setSubmitting(true);

    try {
      const created = await vehiclesApi.create({
        accountId,
        vehicleType,
        nickname: nickname.trim() || undefined,
        manufacturer: manufacturer.trim(),
        model: model.trim(),
        variant: variant.trim() || undefined,
        manufacturingYear: Number(manufacturingYear),
        fuelType,
        transmission,
        registrationNumber: registrationNumber.trim().toUpperCase(),
        vin: vin.trim() || undefined,
        currentOdometer: Number(currentOdometer) || 0,
        purchaseDate: purchaseDate || undefined,
        purchasePrice: purchasePrice ? Number(purchasePrice) : undefined,
        catalogueModelId: selectedCatalogueModel?.id,
        generation: generation.trim() || undefined,
        bodyStyle,
        exteriorColor: exteriorColor.trim() || undefined,
      });
      onCreated(created);
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.message);
      } else {
        setError('Failed to register vehicle');
      }
    } finally {
      setSubmitting(false);
    }
  };

  const inputClass =
    'w-full rounded-xl border border-[#762BFF]/40 bg-[#09070F]/85 px-3 py-2 text-sm text-[#F8F7FC] placeholder-[#A6A0B5]/60 focus:border-[#FF278B] focus:outline-none';

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#09070F]/80 p-3 backdrop-blur-sm sm:p-4">
      <div className="max-h-[90dvh] w-full max-w-3xl overflow-y-auto overscroll-contain rounded-2xl border border-[#FF278B]/40 bg-[#111426] p-4 shadow-2xl sm:p-6">
        <div className="mb-5 flex items-center justify-between border-b border-white/10 pb-4">
          <div>
            <h2 className="text-lg font-bold text-[#F8F7FC]">Add Vehicle to Garage</h2>
            <p className="text-xs text-[#A6A0B5]">
              Validate your Indian registration prefix locally, match from the 19-OEM catalogue, or enter details manually.
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg p-1.5 text-[#A6A0B5] hover:bg-[#171027] hover:text-white"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Step 1: Registration Number + Local State/RTO Prefix Checker */}
        <div className="mb-5 rounded-xl border border-[#762BFF]/30 bg-[#171027]/75 p-4">
          <label className="mb-1.5 block text-xs font-semibold text-[#A6A0B5]">
            1. Indian Vehicle Registration Number *
          </label>
          <div className="flex flex-wrap gap-2">
            <input
              required
              form="add-vehicle-form"
              value={registrationNumber}
              onChange={(e) => {
                setRegistrationNumber(e.target.value);
                setRtoPreview(null);
              }}
              placeholder="MH12AB1234"
              className="flex-1 rounded-xl border border-[#762BFF]/40 bg-[#09070F]/85 px-3 py-2 font-mono text-sm uppercase text-[#F8F7FC] placeholder-[#A6A0B5]/60 focus:border-[#FF278B] focus:outline-none"
            />
            <button
              type="button"
              onClick={() => void handleCheckRegistrationPrefix()}
              disabled={checkingPrefix || !registrationNumber.trim()}
              className="inline-flex items-center gap-1.5 rounded-xl border border-[#35D9E8]/45 bg-[#35D9E8]/15 px-3.5 py-2 text-xs font-semibold text-[#35D9E8] hover:bg-[#35D9E8]/25 disabled:opacity-50"
            >
              <MapPin className="h-3.5 w-3.5" />
              {checkingPrefix ? 'Checking...' : 'Check State & RTO Prefix'}
            </button>
          </div>
          {rtoPreview && (
            <div
              className={`mt-2.5 flex items-center gap-2 rounded-lg px-3 py-2 text-xs ${
                rtoPreview.validFormat
                  ? 'border border-[#42D99A]/40 bg-[#42D99A]/15 text-[#42D99A]'
                  : 'border border-[#FFB547]/40 bg-[#FFB547]/15 text-[#FFB547]'
              }`}
            >
              <CheckCircle2 className="h-4 w-4 shrink-0" />
              <div>
                {rtoPreview.stateName && (
                  <span className="font-semibold">
                    {rtoPreview.stateName}
                    {rtoPreview.rtoOffice ? ` · ${rtoPreview.rtoOffice}` : ''} —{' '}
                  </span>
                )}
                <span>{rtoPreview.validationNote}</span>
              </div>
            </div>
          )}
        </div>

        {/* Step 2: Smart Indian OEM Catalogue Match */}
        <div className="mb-5 space-y-3 rounded-xl border border-[#762BFF]/30 bg-[#171027]/75 p-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h3 className="text-xs font-bold uppercase tracking-wider text-[#F8F7FC]">
                2. Quick Match from GarageOS Indian Catalogue
              </h3>
              <p className="text-[11px] text-[#A6A0B5]">
                Optional — pick a manufacturer/model to prefill generation, body style, fuels &amp; 3D preview settings.
              </p>
            </div>
            {selectedCatalogueModel && (
              <button
                type="button"
                onClick={() => setSelectedCatalogueModel(null)}
                className="text-xs font-medium text-[#FF278B] hover:underline"
              >
                Clear Match (Manual Entry)
              </button>
            )}
          </div>

          <div className="grid gap-2 sm:grid-cols-3">
            <div className="relative sm:col-span-2">
              <Search className="pointer-events-none absolute top-2.5 left-3 h-3.5 w-3.5 text-[#A6A0B5]" />
              <input
                type="text"
                value={catalogueQuery}
                onChange={(e) => setCatalogueQuery(e.target.value)}
                placeholder="Search Nexon, Creta, Swift, XUV700, Atto 3..."
                className="w-full rounded-xl border border-[#762BFF]/40 bg-[#09070F]/85 py-2 pr-3 pl-8 text-xs text-[#F8F7FC] placeholder-[#A6A0B5]/60 focus:border-[#FF278B] focus:outline-none"
              />
            </div>
            <select
              value={selectedOemFilter}
              onChange={(e) => setSelectedOemFilter(e.target.value)}
              className="rounded-xl border border-[#762BFF]/40 bg-[#09070F]/85 px-3 py-2 text-xs text-[#F8F7FC] focus:border-[#FF278B] focus:outline-none"
            >
              <option value="">All 19+ OEMs</option>
              {manufacturers.map((oem) => (
                <option key={oem} value={oem}>
                  {oem}
                </option>
              ))}
            </select>
          </div>

          {catalogueResults.length > 0 && (
            <div className="grid gap-2 sm:grid-cols-2">
              {catalogueResults.map((entry) => {
                const active = selectedCatalogueModel?.id === entry.id;
                return (
                  <button
                    key={entry.id}
                    type="button"
                    onClick={() => applyCatalogueEntry(entry)}
                    className={`flex items-start justify-between rounded-xl border p-2.5 text-left transition ${
                      active
                        ? 'border-[#FF278B] bg-[#FF278B]/15'
                        : 'border-white/10 bg-[#09070F]/70 hover:border-[#762BFF]/60'
                    }`}
                  >
                    <div>
                      <div className="text-xs font-bold text-[#F8F7FC]">
                        {entry.manufacturer} {entry.model}
                      </div>
                      <div className="text-[11px] text-[#A6A0B5]">
                        {entry.generation} · {entry.bodyStyle} · {entry.yearFrom}–{entry.yearTo ?? 'Present'}
                      </div>
                    </div>
                    <span className="shrink-0 rounded bg-[#171027] px-1.5 py-0.5 text-[10px] font-semibold text-[#35D9E8]">
                      {entry.asset3d.availabilityStatus === 'EXACT_MODEL' ? '3D GLB' : 'Photo + 3D'}
                    </span>
                  </button>
                );
              })}
            </div>
          )}
        </div>

        {/* Step 3: Confirm / Manual Vehicle Specifications */}
        <form id="add-vehicle-form" onSubmit={handleSubmit} className="grid gap-4 sm:grid-cols-2">
          <div>
            <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">Vehicle Type</label>
            <select
              value={vehicleType}
              onChange={(e) => setVehicleType(e.target.value as VehicleType)}
              className={inputClass}
            >
              {VEHICLE_TYPES.map((type) => (
                <option key={type} value={type}>
                  {type}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">Body Style</label>
            <select
              value={bodyStyle}
              onChange={(e) => setBodyStyle(e.target.value as BodyStyle)}
              className={inputClass}
            >
              {BODY_STYLES.map((style) => (
                <option key={style} value={style}>
                  {style}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">Manufacturer *</label>
            <input
              required
              value={manufacturer}
              onChange={(e) => setManufacturer(e.target.value)}
              placeholder="Hyundai / Royal Enfield / Tata Motors"
              className={inputClass}
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">Model *</label>
            <input
              required
              value={model}
              onChange={(e) => setModel(e.target.value)}
              placeholder="i20 / Classic 350 / Nexon"
              className={inputClass}
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">Generation</label>
            <input
              value={generation}
              onChange={(e) => setGeneration(e.target.value)}
              placeholder="2023 Facelift / MK2"
              className={inputClass}
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">Variant</label>
            <input
              value={variant}
              onChange={(e) => setVariant(e.target.value)}
              list="catalogue-variants-list"
              placeholder="Asta (O) / Fearless+"
              className={inputClass}
            />
            {selectedCatalogueModel && (
              <datalist id="catalogue-variants-list">
                {selectedCatalogueModel.variants.map((v) => (
                  <option key={v} value={v} />
                ))}
              </datalist>
            )}
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">Exterior Colour</label>
            <input
              value={exteriorColor}
              onChange={(e) => setExteriorColor(e.target.value)}
              list="catalogue-colors-list"
              placeholder="Flame Red / Daytona Grey"
              className={inputClass}
            />
            {selectedCatalogueModel && (
              <datalist id="catalogue-colors-list">
                {selectedCatalogueModel.exteriorColors.map((c) => (
                  <option key={c} value={c} />
                ))}
              </datalist>
            )}
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">Nickname</label>
            <input
              value={nickname}
              onChange={(e) => setNickname(e.target.value)}
              placeholder="Daily Commuter"
              className={inputClass}
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">
              Manufacturing Year *
            </label>
            <input
              type="number"
              required
              min={1900}
              max={2100}
              value={manufacturingYear}
              onChange={(e) => setManufacturingYear(Number(e.target.value))}
              className={inputClass}
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">
              Current Odometer (km) *
            </label>
            <input
              type="number"
              required
              min={0}
              value={currentOdometer}
              onChange={(e) => setCurrentOdometer(e.target.value)}
              className={inputClass}
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">Fuel Type</label>
            <select
              value={fuelType}
              onChange={(e) => setFuelType(e.target.value as FuelType)}
              className={inputClass}
            >
              {FUEL_TYPES.map((type) => (
                <option key={type} value={type}>
                  {type}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">Transmission</label>
            <select
              value={transmission}
              onChange={(e) => setTransmission(e.target.value as TransmissionType)}
              className={inputClass}
            >
              {TRANSMISSIONS.map((tx) => (
                <option key={tx} value={tx}>
                  {tx}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">
              VIN / Chassis Number <span className="font-normal text-[#A6A0B5]/60">(optional)</span>
            </label>
            <input
              value={vin}
              onChange={(e) => setVin(e.target.value)}
              placeholder="Optional"
              className={`${inputClass} uppercase`}
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">Purchase Date</label>
            <input
              type="date"
              value={purchaseDate}
              onChange={(e) => setPurchaseDate(e.target.value)}
              className={inputClass}
            />
          </div>

          <div className="sm:col-span-2">
            <label className="mb-1 block text-xs font-semibold text-[#A6A0B5]">
              Purchase Price <span className="font-normal text-[#A6A0B5]/60">(optional)</span>
            </label>
            <input
              type="number"
              min="0"
              step="0.01"
              value={purchasePrice}
              onChange={(e) => setPurchasePrice(e.target.value)}
              placeholder="0.00"
              className={inputClass}
            />
          </div>

          {error && (
            <div className="sm:col-span-2 rounded-xl border border-[#FF4D68]/50 bg-[#FF4D68]/15 px-3.5 py-2 text-xs text-[#F8F7FC]">
              {error}
            </div>
          )}

          <div className="sm:col-span-2 flex justify-end gap-3 border-t border-white/10 pt-4">
            <button
              type="button"
              onClick={onClose}
              className="rounded-xl border border-white/15 px-4 py-2 text-sm font-medium text-[#A6A0B5] hover:text-[#F8F7FC]"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="rounded-xl px-5 py-2 text-sm font-semibold vc-btn-primary disabled:opacity-60"
            >
              {submitting ? 'Saving...' : 'Save Vehicle'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
