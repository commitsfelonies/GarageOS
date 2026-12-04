import { BadgeCheck, UserPen } from 'lucide-react';
import type { VerificationStatus } from '../../api/types';

interface VerificationBadgeProps {
  status: VerificationStatus | null | undefined;
  source?: string | null;
  verifiedAt?: string | null;
}

export function VerificationBadge({ status, source, verifiedAt }: VerificationBadgeProps) {
  if (!status) {
    return <span className="text-[11px] text-[#A6A0B5]">Not recorded</span>;
  }

  if (status === 'VERIFIED_OFFICIAL') {
    const verifiedDateLabel = verifiedAt
      ? new Date(verifiedAt).toLocaleDateString(undefined, {
          day: '2-digit',
          month: 'short',
          year: 'numeric',
        })
      : null;

    return (
      <span
        className="inline-flex items-center gap-1 rounded bg-[#FF278B]/15 px-1.5 py-0.5 text-[10px] font-medium text-[#FF278B]"
        title={[
          'VERIFIED_OFFICIAL',
          source ? `Source: ${source}` : null,
          verifiedDateLabel ? `Verified: ${verifiedDateLabel}` : null,
        ]
          .filter(Boolean)
          .join(' · ')}
      >
        <BadgeCheck className="h-3 w-3 shrink-0" />
        <span>Official Verified</span>
        {source && <span className="text-[#35D9E8]">· {source}</span>}
      </span>
    );
  }

  if (status === 'IMPORTED') {
    return (
      <span
        className="inline-flex items-center gap-1 rounded bg-[#FF278B]/15 px-1.5 py-0.5 text-[10px] font-medium text-[#FF278B]"
        title={source ? `IMPORTED · Source: ${source}` : 'IMPORTED'}
      >
        <span>Imported</span>
        {source && <span className="text-[#35D9E8]">· {source}</span>}
      </span>
    );
  }

  return (
    <span
      className="inline-flex items-center gap-1 rounded bg-[#171027] px-1.5 py-0.5 text-[10px] font-medium text-[#A6A0B5]"
      title="USER_ENTERED: Entered manually by vehicle owner"
    >
      <UserPen className="h-3 w-3 shrink-0 text-[#A6A0B5]" />
      <span>User Entered</span>
    </span>
  );
}
