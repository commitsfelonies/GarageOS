import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import {
  AlertTriangle,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  HeartPulse,
  HelpCircle,
  Info,
  ShieldCheck,
  Wrench,
} from 'lucide-react';
import { analyticsApi } from '../../api/endpoints';
import type { HealthFactor } from '../../api/types';

interface VehicleHealthScoreCardProps {
  vehicleId: string;
}

function bandStyle(band: string): string {
  switch (band) {
    case 'HEALTHY':
      return 'bg-[#FF278B]/15 text-[#FF278B] border-[#762BFF]/35';
    case 'ATTENTION_NEEDED':
      return 'bg-[#FFB547]/15 text-[#FFB547] border-[#FFB547]/40';
    default:
      return 'bg-[#FF4D68]/15 text-[#FF4D68] border-[#FF4D68]/40';
  }
}

function factorBadge(status: HealthFactor['status']) {
  switch (status) {
    case 'POSITIVE':
      return <CheckCircle2 className="h-3.5 w-3.5 shrink-0 text-[#FF278B]" />;
    case 'WARNING':
      return <AlertTriangle className="h-3.5 w-3.5 shrink-0 text-amber-400" />;
    case 'CRITICAL':
      return <AlertTriangle className="h-3.5 w-3.5 shrink-0 text-[#FF4D68]" />;
    default:
      return <HelpCircle className="h-3.5 w-3.5 shrink-0 text-[#A6A0B5]" />;
  }
}

export function VehicleHealthScoreCard({ vehicleId }: VehicleHealthScoreCardProps) {
  const [expanded, setExpanded] = useState(false);

  const { data: score, isLoading } = useQuery({
    queryKey: ['vehicle-health-score', vehicleId],
    queryFn: () => analyticsApi.getVehicleHealthScore(vehicleId),
  });

  if (isLoading || !score) {
    return (
      <section className="rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-5 text-xs text-[#A6A0B5]">
        Calculating vehicle health &amp; compliance index...
      </section>
    );
  }

  return (
    <section className="space-y-4 rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2">
          <HeartPulse className="h-4 w-4 text-[#FF278B]" />
          <h3 className="text-sm font-semibold uppercase tracking-wider text-[#A6A0B5]">
            Vehicle Health &amp; Readiness Index
          </h3>
        </div>

        <div className="flex items-center gap-2">
          <span
            className={`rounded-lg border px-2.5 py-0.5 text-[11px] font-semibold ${bandStyle(
              score.summaryBand,
            )}`}
          >
            {score.overallScore}/100 · {score.summaryBand.replace(/_/g, ' ')}
          </span>
          <span className="rounded-lg bg-[#171027] px-2 py-0.5 text-[10px] text-[#A6A0B5]">
            Confidence: {score.confidenceLevel}
          </span>
        </div>
      </div>

      {/* Separated Administrative Compliance vs Mechanical Condition Bars */}
      <div className="grid gap-3 sm:grid-cols-2">
        <div className="rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-3.5">
          <div className="flex items-center justify-between text-xs">
            <span className="inline-flex items-center gap-1.5 text-[#A6A0B5]">
              <ShieldCheck className="h-3.5 w-3.5 text-[#FF278B]" />
              Administrative Compliance (40%)
            </span>
            <span className="font-bold text-[#F8F7FC]">{score.complianceScore}/100</span>
          </div>
          <div className="mt-2 h-2 overflow-hidden rounded-full bg-[#171027]">
            <div
              style={{ width: `${score.complianceScore}%` }}
              className="h-full rounded-full bg-gradient-to-r from-[#FF278B] to-[#762BFF]"
            />
          </div>
        </div>

        <div className="rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 p-3.5">
          <div className="flex items-center justify-between text-xs">
            <span className="inline-flex items-center gap-1.5 text-[#A6A0B5]">
              <Wrench className="h-3.5 w-3.5 text-amber-400" />
              Mechanical &amp; Service Condition (60%)
            </span>
            <span className="font-bold text-[#F8F7FC]">{score.mechanicalScore}/100</span>
          </div>
          <div className="mt-2 h-2 overflow-hidden rounded-full bg-[#171027]">
            <div
              style={{ width: `${score.mechanicalScore}%` }}
              className="h-full rounded-full bg-gradient-to-r from-[#FF278B] to-[#762BFF]"
            />
          </div>
        </div>
      </div>

      {score.missingDataSignals.length > 0 && (
        <div className="rounded-xl border border-[#FFB547]/40 bg-[#FFB547]/15 px-3.5 py-2.5 text-xs text-[#FFB547]">
          <span className="font-medium">Missing Signals:</span>{' '}
          {score.missingDataSignals.join(' · ')}
        </div>
      )}

      {score.recommendations.length > 0 && (
        <ul className="space-y-1 text-xs text-[#A6A0B5]">
          {score.recommendations.map((rec) => (
            <li key={rec} className="flex items-start gap-2">
              <span className="text-[#FF278B]">•</span>
              <span>{rec}</span>
            </li>
          ))}
        </ul>
      )}

      <div>
        <button
          type="button"
          onClick={() => setExpanded((prev) => !prev)}
          className="inline-flex items-center gap-1 text-xs font-medium text-[#FF278B] hover:text-sky-200"
        >
          {expanded ? (
            <>
              <ChevronUp className="h-3.5 w-3.5" /> Hide transparent scoring factors
            </>
          ) : (
            <>
              <ChevronDown className="h-3.5 w-3.5" /> View transparent scoring factors (
              {score.factors.length})
            </>
          )}
        </button>

        {expanded && (
          <div className="mt-3 space-y-2">
            {score.factors.map((f, idx) => (
              <div
                key={`${f.label}-${idx}`}
                className="flex items-start justify-between gap-3 rounded-xl border border-[#762BFF]/25 bg-[#09070F]/75 px-3 py-2 text-xs"
              >
                <div className="flex items-start gap-2">
                  {factorBadge(f.status)}
                  <div>
                    <div className="font-medium text-[#F8F7FC]">
                      {f.label}{' '}
                      <span className="text-[10px] font-normal text-[#A6A0B5]">
                        ({f.category})
                      </span>
                    </div>
                    <div className="text-[11px] text-[#A6A0B5]">{f.explanation}</div>
                  </div>
                </div>
                <span className="font-mono text-[11px] text-[#A6A0B5]">
                  {f.impactPoints > 0 ? `+${f.impactPoints}` : f.impactPoints} pts
                </span>
              </div>
            ))}
          </div>
        )}
      </div>

      <p className="flex items-start gap-1.5 text-[11px] text-[#A6A0B5]">
        <Info className="mt-0.5 h-3.5 w-3.5 shrink-0" />
        <span>{score.disclaimer}</span>
      </p>
    </section>
  );
}
