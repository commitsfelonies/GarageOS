import { useState, type FormEvent } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Bot, ShieldCheck, Sparkles } from 'lucide-react';
import { ApiClientError } from '../../api/client';
import { assistantApi } from '../../api/endpoints';

interface AssistantPanelProps {
  vehicleId: string;
}

const SYMPTOM_CHIPS = [
  'Engine vibrates on cold start',
  'Drop in fuel mileage recently',
  'Squealing noise when braking',
  'Slow crank / hard starting',
  'Coolant temperature rising in traffic',
];

export function AssistantPanel({ vehicleId }: AssistantPanelProps) {
  const queryClient = useQueryClient();
  const [symptomQuery, setSymptomQuery] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const { data: history = [] } = useQuery({
    queryKey: ['assistant-history', vehicleId],
    queryFn: () => assistantApi.listHistory(vehicleId),
  });

  const handleAsk = async (e: FormEvent) => {
    e.preventDefault();
    if (!symptomQuery.trim()) return;
    setError(null);
    setSubmitting(true);
    try {
      await assistantApi.consult(vehicleId, symptomQuery.trim());
      setSymptomQuery('');
      await queryClient.invalidateQueries({ queryKey: ['assistant-history', vehicleId] });
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Assistant request failed');
    } finally {
      setSubmitting(false);
    }
  };

  const latest = history[0];

  return (
    <section className="space-y-4 rounded-2xl border border-[#762BFF]/25 vc-glass-panel p-5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-[#A6A0B5]">
          <Bot className="h-4 w-4 text-indigo-400" />
          <h3 className="text-sm font-semibold uppercase tracking-wider">
            AI Maintenance Assistant
          </h3>
        </div>
        <span className="inline-flex items-center gap-1 rounded-full border border-indigo-500/30 bg-indigo-500/10 px-2.5 py-0.5 text-[10px] font-medium text-indigo-200">
          <ShieldCheck className="h-3 w-3" />
          PII-Stripped Telemetry Context
        </span>
      </div>

      <div className="flex flex-wrap gap-1.5">
        {SYMPTOM_CHIPS.map((chip) => (
          <button
            key={chip}
            type="button"
            onClick={() => setSymptomQuery(chip)}
            className="rounded-lg border border-[#762BFF]/40 bg-[#111426] px-2.5 py-1 text-[11px] text-[#A6A0B5] hover:border-indigo-400 hover:text-[#F8F7FC]"
          >
            {chip}
          </button>
        ))}
      </div>

      <form onSubmit={handleAsk} className="flex flex-wrap gap-2">
        <input
          value={symptomQuery}
          onChange={(e) => setSymptomQuery(e.target.value)}
          required
          placeholder="Describe a symptom, warning light, or noise..."
          aria-label="Describe maintenance symptom"
          className="flex-1 rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 text-sm text-[#F8F7FC] placeholder-slate-500"
        />
        <button
          type="submit"
          disabled={submitting}
          className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-500 px-4 py-2 text-xs font-semibold text-[#F8F7FC] hover:bg-indigo-400 disabled:opacity-60"
        >
          <Sparkles className="h-3.5 w-3.5" />
          {submitting ? 'Analyzing...' : 'Analyze Symptom'}
        </button>
      </form>

      {error && <p className="text-xs text-[#FF4D68]">{error}</p>}

      {latest && (
        <div className="space-y-3 rounded-xl border border-[#762BFF]/25 bg-[#111426] p-4 text-xs">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="font-semibold text-[#F8F7FC]">Latest Assessment: {latest.symptomQuery}</span>
            <div className="flex items-center gap-2">
              <span className="rounded bg-[#171027] px-1.5 py-0.5 text-[10px] text-[#A6A0B5]">
                {latest.providerMode}
              </span>
              <span
                className={`rounded px-2 py-0.5 text-[10px] font-semibold ${
                  latest.urgency === 'URGENT'
                    ? 'bg-[#FF4D68]/20 text-[#FF4D68]'
                    : latest.urgency === 'MODERATE'
                      ? 'bg-[#FFB547]/150/20 text-[#FFB547]'
                      : 'bg-[#FF278B]/12 text-[#FF278B]'
                }`}
              >
                {latest.urgency}
              </span>
            </div>
          </div>

          <p className="text-[#F8F7FC]">{latest.summary}</p>

          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <div className="mb-1 font-semibold text-[#A6A0B5]">Possible Causes</div>
              <ul className="list-disc space-y-1 pl-4 text-[#A6A0B5]">
                {latest.possibleCauses.map((c, idx) => (
                  <li key={idx}>{c}</li>
                ))}
              </ul>
            </div>
            <div>
              <div className="mb-1 font-semibold text-[#A6A0B5]">Recommended Checks</div>
              <ul className="list-disc space-y-1 pl-4 text-[#A6A0B5]">
                {latest.recommendedChecks.map((r, idx) => (
                  <li key={idx}>{r}</li>
                ))}
              </ul>
            </div>
          </div>

          <p className="border-t border-[#762BFF]/25 pt-2 text-[11px] text-[#FFB547]/90">
            {latest.disclaimer}
          </p>
        </div>
      )}
    </section>
  );
}
