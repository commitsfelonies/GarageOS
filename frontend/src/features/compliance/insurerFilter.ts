import type { InsuranceProvider } from '../../api/types';

export function filterInsurers(
  providers: InsuranceProvider[],
  query: string,
): InsuranceProvider[] {
  const normalized = query.trim().toLowerCase();
  if (!normalized) {
    return providers;
  }
  return providers.filter(
    (p) =>
      p.displayName.toLowerCase().includes(normalized) ||
      p.legalName.toLowerCase().includes(normalized) ||
      p.code.toLowerCase().includes(normalized),
  );
}
