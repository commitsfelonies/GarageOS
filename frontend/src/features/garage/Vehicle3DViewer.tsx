import { lazy, Suspense, useEffect, useState } from 'react';
import { Box, Camera, Check, Palette, RotateCw } from 'lucide-react';
import { catalogueApi, documentsApi } from '../../api/endpoints';
import type { BodyStyle, Vehicle } from '../../api/types';
import type { CameraPreset } from './Vehicle3DCanvas';

const LazyVehicle3DCanvas = lazy(() => import('./Vehicle3DCanvas'));

const PAINT_SWATCHES: Array<{ name: string; hex: string }> = [
  { name: 'Miami Pink', hex: '#FF278B' },
  { name: 'Electric Violet', hex: '#762BFF' },
  { name: 'Sunset Copper', hex: '#FF7847' },
  { name: 'Ocean Cyan', hex: '#35D9E8' },
  { name: 'Pristine White', hex: '#F8F7FC' },
  { name: 'Steel Silver', hex: '#94A3B8' },
  { name: 'Midnight Onyx', hex: '#1E1B2E' },
];

function resolveInitialHex(exteriorColor: string | null): string {
  if (!exteriorColor) return '#FF278B';
  if (/white/i.test(exteriorColor)) return '#F8F7FC';
  if (/black|dark|onyx/i.test(exteriorColor)) return '#1E1B2E';
  if (/red|pink|purple|maroon/i.test(exteriorColor)) return '#FF278B';
  if (/blue|cyan/i.test(exteriorColor)) return '#35D9E8';
  if (/silver|grey|gray|titanium/i.test(exteriorColor)) return '#94A3B8';
  if (/orange|gold|yellow|bronze/i.test(exteriorColor)) return '#FF7847';
  return '#762BFF';
}

export function Vehicle3DViewer({ vehicle }: { vehicle: Vehicle }) {
  const hasExactGlb = vehicle.assetAvailabilityStatus === 'EXACT_MODEL' && Boolean(vehicle.assetLocation);

  const [viewMode, setViewMode] = useState<'EXACT_3D' | 'PHOTO' | 'SILHOUETTE'>(
    hasExactGlb ? 'EXACT_3D' : 'PHOTO',
  );
  const [glbFailed, setGlbFailed] = useState(false);
  const [uploadedPhotoUrl, setUploadedPhotoUrl] = useState<string | null>(null);
  const [cameraPreset, setCameraPreset] = useState<CameraPreset>('iso');
  const [autoRotate, setAutoRotate] = useState(true);
  const [paintHex, setPaintHex] = useState(() => resolveInitialHex(vehicle.exteriorColor));
  const [requestedModel, setRequestedModel] = useState(false);

  useEffect(() => {
    let active = true;
    if (!vehicle.primaryPhotoDocId) {
      setUploadedPhotoUrl(null);
      return;
    }
    documentsApi
      .getDownloadUrl(vehicle.id, vehicle.primaryPhotoDocId)
      .then((res) => {
        if (active) setUploadedPhotoUrl(res.downloadUrl);
      })
      .catch(() => {
        if (active) setUploadedPhotoUrl(null);
      });
    return () => {
      active = false;
    };
  }, [vehicle.id, vehicle.primaryPhotoDocId]);

  const effectivePhotoUrl = uploadedPhotoUrl || vehicle.cataloguePhotoUrl;
  const active3dMode = viewMode === 'EXACT_3D' && hasExactGlb && !glbFailed ? 'EXACT_GLB' : 'SILHOUETTE';
  const show3dCanvas = viewMode === 'EXACT_3D' || viewMode === 'SILHOUETTE';

  const handleRequestMissingModel = async () => {
    try {
      await catalogueApi.reportMissingModel({
        manufacturer: vehicle.manufacturer,
        model: vehicle.model,
        generation: vehicle.generation ?? undefined,
        bodyStyle: vehicle.bodyStyle as BodyStyle,
      });
      setRequestedModel(true);
    } catch {
      setRequestedModel(true);
    }
  };

  return (
    <section className="vc-glass-panel overflow-hidden rounded-2xl">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-white/10 px-5 py-3.5">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h3 className="text-sm font-bold text-[#F8F7FC]">3D Studio &amp; Visual Preview</h3>
            {hasExactGlb && !glbFailed ? (
              <span className="rounded-full border border-[#42D99A]/35 bg-[#42D99A]/15 px-2.5 py-0.5 text-[11px] font-semibold text-[#42D99A]">
                Licensed 3D Model Available
              </span>
            ) : (
              <span className="rounded-full border border-[#FFB547]/35 bg-[#FFB547]/15 px-2.5 py-0.5 text-[11px] font-semibold text-[#FFB547]">
                {viewMode === 'SILHOUETTE'
                  ? `Generic ${vehicle.bodyStyle} Silhouette Representation`
                  : 'Primary Photograph Fallback (Exact GLB Pending)'}
              </span>
            )}
          </div>
          <p className="mt-0.5 text-xs text-[#A6A0B5]">
            {vehicle.generation
              ? `${vehicle.manufacturer} ${vehicle.model} · ${vehicle.generation}`
              : `${vehicle.manufacturer} ${vehicle.model}`}
            {vehicle.rtoState ? ` · ${vehicle.rtoState}${vehicle.rtoOffice ? ` (${vehicle.rtoOffice})` : ''}` : ''}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-1 rounded-xl border border-white/10 bg-[#09070F]/80 p-1">
          {hasExactGlb && !glbFailed && (
            <button
              type="button"
              onClick={() => setViewMode('EXACT_3D')}
              className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-semibold transition ${
                viewMode === 'EXACT_3D' ? 'vc-btn-primary' : 'text-[#A6A0B5] hover:text-[#F8F7FC]'
              }`}
            >
              <Box className="h-3.5 w-3.5" />
              3D Model
            </button>
          )}
          <button
            type="button"
            onClick={() => setViewMode('PHOTO')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-semibold transition ${
              viewMode === 'PHOTO'
                ? 'bg-[#171027] text-[#FF278B] ring-1 ring-[#FF278B]/40'
                : 'text-[#A6A0B5] hover:text-[#F8F7FC]'
            }`}
          >
            <Camera className="h-3.5 w-3.5" />
            Vehicle Photo
          </button>
          <button
            type="button"
            onClick={() => setViewMode('SILHOUETTE')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-semibold transition ${
              viewMode === 'SILHOUETTE'
                ? 'bg-[#171027] text-[#35D9E8] ring-1 ring-[#35D9E8]/40'
                : 'text-[#A6A0B5] hover:text-[#F8F7FC]'
            }`}
          >
            <Box className="h-3.5 w-3.5" />
            3D Silhouette ({vehicle.bodyStyle})
          </button>
        </div>
      </div>

      {show3dCanvas ? (
        <div className="relative">
          {active3dMode === 'SILHOUETTE' && (
            <div className="border-b border-[#FFB547]/25 bg-[#FFB547]/10 px-4 py-2 text-xs text-[#FFB17A]">
              <strong>Generic Representation:</strong> This interactive 360&deg; studio shape reflects the{' '}
              <strong>{vehicle.bodyStyle}</strong> body style — not an exact OEM body mesh for{' '}
              {vehicle.manufacturer} {vehicle.model}.
            </div>
          )}
          <div className="h-56 w-full touch-none bg-[#09070F] sm:h-72 lg:h-80">
            <Suspense
              fallback={
                <div className="flex h-full items-center justify-center text-xs text-[#A6A0B5]">
                  Loading interactive 3D studio...
                </div>
              }
            >
              <LazyVehicle3DCanvas
                mode={active3dMode}
                assetLocation={vehicle.assetLocation}
                bodyStyle={vehicle.bodyStyle}
                paintHex={paintHex}
                cameraPreset={cameraPreset}
                autoRotate={autoRotate}
                onGlbError={() => setGlbFailed(true)}
              />
            </Suspense>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-white/10 bg-[#09070F]/85 px-4 py-2.5 text-xs">
            <span className="w-full text-[11px] text-[#A6A0B5] sm:hidden">
              Touch inside viewer: drag to rotate, pinch to zoom.
            </span>
            <div className="flex flex-wrap items-center gap-1.5">
              {(['iso', 'front', 'side', 'rear'] as CameraPreset[]).map((preset) => (
                <button
                  key={preset}
                  type="button"
                  onClick={() => setCameraPreset(preset)}
                  className={`rounded-lg px-2.5 py-1 font-medium capitalize transition ${
                    cameraPreset === preset
                      ? 'bg-[#FF278B]/20 font-semibold text-[#FF278B] ring-1 ring-[#FF278B]/40'
                      : 'border border-white/10 bg-[#171027] text-[#A6A0B5] hover:text-[#F8F7FC]'
                  }`}
                >
                  {preset === 'iso' ? '360° Iso' : preset}
                </button>
              ))}
              <button
                type="button"
                onClick={() => setAutoRotate((v) => !v)}
                className={`inline-flex items-center gap-1 rounded-lg px-2.5 py-1 font-medium transition ${
                  autoRotate
                    ? 'bg-[#762BFF]/25 text-[#F8F7FC] ring-1 ring-[#762BFF]/40'
                    : 'border border-white/10 bg-[#171027] text-[#A6A0B5] hover:text-[#F8F7FC]'
                }`}
              >
                <RotateCw className="h-3 w-3" />
                {autoRotate ? 'Auto-Spin On' : 'Auto-Spin Off'}
              </button>
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <Palette className="h-3.5 w-3.5 text-[#A6A0B5]" />
              {PAINT_SWATCHES.map((swatch) => (
                <button
                  key={swatch.name}
                  type="button"
                  title={swatch.name}
                  aria-label={`Paint color ${swatch.name}`}
                  onClick={() => setPaintHex(swatch.hex)}
                  style={{ backgroundColor: swatch.hex }}
                  className={`h-6 w-6 rounded-full border transition sm:h-5 sm:w-5 ${
                    paintHex === swatch.hex
                      ? 'scale-110 border-[#FF278B] ring-2 ring-[#FF278B]/40'
                      : 'border-white/25'
                  }`}
                />
              ))}
            </div>
          </div>
        </div>
      ) : (
        <div className="bg-[#09070F]/65 p-6">
          {effectivePhotoUrl ? (
            <div className="flex flex-col items-center gap-4 sm:flex-row">
              <img
                src={effectivePhotoUrl}
                alt={`${vehicle.manufacturer} ${vehicle.model}`}
                className="h-52 w-full rounded-xl border border-[#762BFF]/35 object-cover sm:w-80"
              />
              <div className="flex-1 space-y-2 text-sm">
                <div className="font-bold text-[#F8F7FC]">
                  {vehicle.manufacturingYear} {vehicle.manufacturer} {vehicle.model}
                </div>
                <p className="text-xs text-[#A6A0B5]">
                  {uploadedPhotoUrl
                    ? 'Showing your uploaded primary vehicle photograph.'
                    : `Showing manufacturer catalogue photograph (${vehicle.generation || 'Standard'}).`}
                </p>
                {!hasExactGlb && (
                  <div className="flex flex-wrap items-center gap-2 pt-2">
                    <button
                      type="button"
                      onClick={() => setViewMode('SILHOUETTE')}
                      className="rounded-lg border border-[#35D9E8]/40 bg-[#35D9E8]/15 px-3 py-1.5 text-xs font-semibold text-[#35D9E8] hover:bg-[#35D9E8]/25"
                    >
                      Open Generic 3D {vehicle.bodyStyle} Silhouette
                    </button>
                    <button
                      type="button"
                      disabled={requestedModel}
                      onClick={() => void handleRequestMissingModel()}
                      className="inline-flex items-center gap-1 rounded-lg border border-white/10 bg-[#171027] px-3 py-1.5 text-xs font-medium text-[#A6A0B5] hover:text-[#F8F7FC] disabled:text-[#42D99A]"
                    >
                      {requestedModel ? (
                        <>
                          <Check className="h-3.5 w-3.5" />
                          Logged for 3D Catalogue Expansion
                        </>
                      ) : (
                        'Request Exact 3D Model'
                      )}
                    </button>
                  </div>
                )}
              </div>
            </div>
          ) : (
            <div className="flex flex-col items-center justify-between gap-4 rounded-xl border border-dashed border-[#762BFF]/35 bg-[#171027]/50 p-6 text-center sm:flex-row sm:text-left">
              <div className="space-y-1.5">
                <div className="inline-flex items-center gap-2 text-sm font-bold text-[#F8F7FC]">
                  <Camera className="h-4 w-4 text-[#FF278B]" />
                  {vehicle.manufacturingYear} {vehicle.manufacturer} {vehicle.model}{' '}
                  {vehicle.generation ? `(${vehicle.generation})` : ''}
                </div>
                <p className="text-xs text-[#A6A0B5]">
                  No vehicle photograph uploaded yet and exact OEM GLB model is not licensed yet. Upload a vehicle photo or preview the generic <strong>{vehicle.bodyStyle}</strong> 3D silhouette.
                </p>
              </div>
              <div className="flex shrink-0 flex-wrap items-center gap-2">
                <button
                  type="button"
                  onClick={() => setViewMode('SILHOUETTE')}
                  className="rounded-xl px-3.5 py-2 text-xs font-semibold vc-btn-primary"
                >
                  Open Generic 3D Silhouette
                </button>
                {!hasExactGlb && (
                  <button
                    type="button"
                    disabled={requestedModel}
                    onClick={() => void handleRequestMissingModel()}
                    className="inline-flex items-center gap-1 rounded-xl border border-white/15 bg-[#111426] px-3 py-2 text-xs font-medium text-[#A6A0B5] hover:text-[#F8F7FC] disabled:text-[#42D99A]"
                  >
                    {requestedModel ? 'Requested ✓' : 'Request 3D Model'}
                  </button>
                )}
              </div>
            </div>
          )}
        </div>
      )}
    </section>
  );
}
