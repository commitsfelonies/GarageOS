import { useState } from 'react';
import type { FuelTrendPoint, PeriodSpendPoint } from '../../api/types';

const NEON_PALETTE = ['#FF278B', '#762BFF', '#FF7847', '#35D9E8', '#FFB17A'];

export function FuelConsumptionChart({
  points,
  unitLabel,
}: {
  points: FuelTrendPoint[];
  unitLabel: string;
}) {
  const [hoveredIdx, setHoveredIdx] = useState<number | null>(null);
  const validPoints = points.filter((p) => p.calculatedEfficiency != null).slice(-8);

  if (validPoints.length === 0) {
    return (
      <div className="flex h-48 flex-col items-center justify-center rounded-xl border border-dashed border-[#762BFF]/30 bg-[#09070F]/60 px-4 text-center text-xs text-[#A6A0B5]">
        Log at least two full-tank refuels to plot your fuel economy trendline.
      </div>
    );
  }

  const values = validPoints.map((p) => Number(p.calculatedEfficiency ?? 0));
  const minVal = Math.max(0, Math.floor(Math.min(...values) * 0.85));
  const maxVal = Math.max(minVal + 2, Math.ceil(Math.max(...values) * 1.15));
  const width = 360;
  const height = 165;
  const padX = 32;
  const padY = 18;
  const innerW = width - padX * 2;
  const innerH = height - padY * 2;

  const coords = validPoints.map((p, idx) => {
    const x =
      validPoints.length === 1
        ? padX + innerW / 2
        : padX + (idx / (validPoints.length - 1)) * innerW;
    const ratio = (Number(p.calculatedEfficiency) - minVal) / Math.max(maxVal - minVal, 1);
    const y = padY + innerH - ratio * innerH;
    return { x, y, point: p };
  });

  const linePath = coords.map((c, idx) => `${idx === 0 ? 'M' : 'L'} ${c.x} ${c.y}`).join(' ');
  const areaPath =
    coords.length > 0
      ? `${linePath} L ${coords[coords.length - 1].x} ${padY + innerH} L ${coords[0].x} ${padY + innerH} Z`
      : '';

  const hovered = hoveredIdx != null ? coords[hoveredIdx] : null;

  return (
    <div className="relative rounded-xl border border-white/5 bg-[#09070F]/65 p-3">
      <svg viewBox={`0 0 ${width} ${height}`} className="h-44 w-full overflow-visible">
        <defs>
          <linearGradient id="vcFuelArea" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#FF278B" stopOpacity="0.35" />
            <stop offset="100%" stopColor="#762BFF" stopOpacity="0.02" />
          </linearGradient>
          <linearGradient id="vcFuelStroke" x1="0" y1="0" x2="1" y2="0">
            <stop offset="0%" stopColor="#FF278B" />
            <stop offset="100%" stopColor="#FF7847" />
          </linearGradient>
        </defs>

        {[0, 0.5, 1].map((t) => {
          const y = padY + innerH * (1 - t);
          const tickVal = (minVal + (maxVal - minVal) * t).toFixed(0);
          return (
            <g key={t}>
              <line
                x1={padX}
                x2={width - padX / 2}
                y1={y}
                y2={y}
                stroke="rgba(166,160,181,0.16)"
                strokeDasharray="3 3"
              />
              <text x={padX - 6} y={y + 3} textAnchor="end" fontSize="9" fill="#A6A0B5">
                {tickVal}
              </text>
            </g>
          );
        })}

        {coords.length > 1 && <path d={areaPath} fill="url(#vcFuelArea)" />}
        {coords.length > 1 && (
          <path
            d={linePath}
            fill="none"
            stroke="url(#vcFuelStroke)"
            strokeWidth="2.6"
            strokeLinecap="round"
          />
        )}

        {coords.map((c, idx) => (
          <g
            key={c.point.fuelLogId || `${c.point.fueledAt}-${idx}`}
            onMouseEnter={() => setHoveredIdx(idx)}
            onMouseLeave={() => setHoveredIdx(null)}
            onClick={() => setHoveredIdx((prev) => (prev === idx ? null : idx))}
            className="cursor-pointer"
          >
            <circle cx={c.x} cy={c.y} r={14} fill="transparent" />
            <circle
              cx={c.x}
              cy={c.y}
              r={hoveredIdx === idx ? 5.5 : 3.8}
              fill="#09070F"
              stroke={hoveredIdx === idx ? '#35D9E8' : '#FF278B'}
              strokeWidth="2.4"
            />
            <text x={c.x} y={height - 2} textAnchor="middle" fontSize="8.5" fill="#A6A0B5">
              {c.point.fueledAt.slice(5, 10)}
            </text>
          </g>
        ))}
      </svg>

      {hovered && (
        <div className="mt-1.5 rounded-lg border border-[#FF278B]/35 bg-[#171027]/95 px-2.5 py-1 text-[11px] text-[#F8F7FC]">
          <strong>{hovered.point.fueledAt.slice(0, 10)}</strong>:{' '}
          <span className="font-semibold text-[#FF278B]">
            {Number(hovered.point.calculatedEfficiency).toFixed(2)} {unitLabel}
          </span>{' '}
          <span className="text-[#A6A0B5]">({hovered.point.odometerReading.toLocaleString()} km)</span>
        </div>
      )}
    </div>
  );
}

export function MonthlyExpensesBarChart({
  series,
  currency,
}: {
  series: PeriodSpendPoint[];
  currency: string;
}) {
  const [hoveredIdx, setHoveredIdx] = useState<number | null>(null);
  const items = series.slice(-7);

  if (items.length === 0) {
    return (
      <div className="flex h-48 flex-col items-center justify-center rounded-xl border border-dashed border-[#762BFF]/30 bg-[#09070F]/60 px-4 text-center text-xs text-[#A6A0B5]">
        No expenditure history recorded yet for this period.
      </div>
    );
  }

  const maxAmount = Math.max(...items.map((p) => Number(p.amount)), 1);
  const width = 360;
  const height = 165;
  const padX = 38;
  const padY = 18;
  const innerW = width - padX - 10;
  const innerH = height - padY * 2;
  const step = innerW / items.length;
  const barW = Math.min(28, step * 0.58);

  return (
    <div className="relative rounded-xl border border-white/5 bg-[#09070F]/65 p-3">
      <svg viewBox={`0 0 ${width} ${height}`} className="h-44 w-full overflow-visible">
        <defs>
          <linearGradient id="vcExpenseBar" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#FF278B" />
            <stop offset="100%" stopColor="#762BFF" />
          </linearGradient>
          <linearGradient id="vcExpenseBarHover" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#FF7847" />
            <stop offset="100%" stopColor="#FF278B" />
          </linearGradient>
        </defs>

        {[0, 0.5, 1].map((t) => {
          const y = padY + innerH * (1 - t);
          const tickVal = Math.round(maxAmount * t);
          const formatted = tickVal >= 1000 ? `${Math.round(tickVal / 1000)}k` : `${tickVal}`;
          return (
            <g key={t}>
              <line
                x1={padX}
                x2={width - 8}
                y1={y}
                y2={y}
                stroke="rgba(166,160,181,0.16)"
                strokeDasharray="3 3"
              />
              <text x={padX - 6} y={y + 3} textAnchor="end" fontSize="9" fill="#A6A0B5">
                {formatted}
              </text>
            </g>
          );
        })}

        {items.map((point, idx) => {
          const amount = Number(point.amount);
          const barH = Math.max(4, (amount / maxAmount) * innerH);
          const x = padX + idx * step + (step - barW) / 2;
          const y = padY + innerH - barH;
          const active = hoveredIdx === idx;
          return (
            <g
              key={point.label}
              onMouseEnter={() => setHoveredIdx(idx)}
              onMouseLeave={() => setHoveredIdx(null)}
              onClick={() => setHoveredIdx((prev) => (prev === idx ? null : idx))}
              className="cursor-pointer"
            >
              <rect x={x - 4} y={padY} width={barW + 8} height={innerH} fill="transparent" />
              <rect
                x={x}
                y={y}
                width={barW}
                height={barH}
                rx={5}
                fill={active ? 'url(#vcExpenseBarHover)' : 'url(#vcExpenseBar)'}
              />
              <text x={x + barW / 2} y={height - 2} textAnchor="middle" fontSize="8.5" fill="#A6A0B5">
                {point.label.slice(-5)}
              </text>
            </g>
          );
        })}
      </svg>

      {hoveredIdx != null && items[hoveredIdx] && (
        <div className="mt-1.5 rounded-lg border border-[#762BFF]/40 bg-[#171027]/95 px-2.5 py-1 text-[11px] text-[#F8F7FC]">
          <strong>{items[hoveredIdx].label}</strong>:{' '}
          <span className="font-semibold text-[#FFB17A]">
            {currency} {Number(items[hoveredIdx].amount).toLocaleString()}
          </span>
        </div>
      )}
    </div>
  );
}

export function ExpenseBreakdownDonutChart({
  spendByCategory,
  currency,
}: {
  spendByCategory: Record<string, number>;
  currency: string;
}) {
  const [hoveredCat, setHoveredCat] = useState<string | null>(null);
  const entries = Object.entries(spendByCategory)
    .filter(([, v]) => Number(v) > 0)
    .sort(([, a], [, b]) => Number(b) - Number(a))
    .slice(0, 5);

  const total = entries.reduce((sum, [, val]) => sum + Number(val), 0);

  if (entries.length === 0 || total <= 0) {
    return (
      <div className="flex h-48 flex-col items-center justify-center rounded-xl border border-dashed border-[#762BFF]/30 bg-[#09070F]/60 px-4 text-center text-xs text-[#A6A0B5]">
        No categorised spend recorded yet.
      </div>
    );
  }

  const radius = 52;
  const strokeWidth = 18;
  const circumference = 2 * Math.PI * radius;
  const segments = entries.reduce<
    Array<{
      category: string;
      amount: number;
      pct: number;
      dashLength: number;
      dashOffset: number;
      color: string;
    }>
  >((acc, [cat, raw], idx) => {
    const amount = Number(raw);
    const prevOffset =
      acc.length > 0 ? acc[acc.length - 1].dashOffset + acc[acc.length - 1].dashLength : 0;
    const dashLength = (amount / total) * circumference;
    acc.push({
      category: cat,
      amount,
      pct: Math.round((amount / total) * 100),
      dashLength,
      dashOffset: prevOffset,
      color: NEON_PALETTE[idx % NEON_PALETTE.length],
    });
    return acc;
  }, []);

  return (
    <div className="flex flex-col items-center gap-4 rounded-xl border border-white/5 bg-[#09070F]/65 p-3 sm:flex-row">
      <div className="relative h-36 w-36 shrink-0">
        <svg viewBox="0 0 140 140" className="h-full w-full -rotate-90">
          <circle
            cx="70"
            cy="70"
            r={radius}
            fill="none"
            stroke="rgba(118,43,255,0.18)"
            strokeWidth={strokeWidth}
          />
          {segments.map((seg) => (
            <circle
              key={seg.category}
              cx="70"
              cy="70"
              r={radius}
              fill="none"
              stroke={seg.color}
              strokeWidth={hoveredCat === seg.category ? strokeWidth + 3 : strokeWidth}
              strokeDasharray={`${Math.max(seg.dashLength - 2, 1)} ${circumference}`}
              strokeDashoffset={-seg.dashOffset}
              onMouseEnter={() => setHoveredCat(seg.category)}
              onMouseLeave={() => setHoveredCat(null)}
              onClick={() =>
                setHoveredCat((prev) => (prev === seg.category ? null : seg.category))
              }
              className="cursor-pointer transition-all"
            />
          ))}
        </svg>
        <div className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center text-center">
          <span className="text-[10px] font-medium uppercase tracking-wide text-[#A6A0B5]">
            Total
          </span>
          <span className="text-xs font-bold text-[#F8F7FC]">
            {currency} {Math.round(total).toLocaleString()}
          </span>
        </div>
      </div>

      <ul className="w-full space-y-1.5 text-xs">
        {segments.map((seg) => (
          <li
            key={seg.category}
            onMouseEnter={() => setHoveredCat(seg.category)}
            onMouseLeave={() => setHoveredCat(null)}
            onClick={() =>
              setHoveredCat((prev) => (prev === seg.category ? null : seg.category))
            }
            className={`flex min-h-[36px] cursor-pointer items-center justify-between rounded-lg px-2 py-1 transition ${
              hoveredCat === seg.category ? 'bg-[#762BFF]/20' : ''
            }`}
          >
            <div className="flex items-center gap-2 truncate">
              <span
                className="h-2.5 w-2.5 shrink-0 rounded-xs"
                style={{ backgroundColor: seg.color }}
              />
              <span className="truncate font-medium text-[#F8F7FC]">{seg.category}</span>
            </div>
            <span className="ml-2 shrink-0 font-semibold text-[#F8F7FC]">
              {currency} {Math.round(seg.amount).toLocaleString()}{' '}
              <span className="font-normal text-[#A6A0B5]">({seg.pct}%)</span>
            </span>
          </li>
        ))}
      </ul>
    </div>
  );
}
