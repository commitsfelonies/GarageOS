import { describe, expect, it } from 'vitest';
import type { InsuranceProvider } from '../../api/types';
import { filterInsurers } from './insurerFilter';

const SAMPLE_PROVIDERS: InsuranceProvider[] = [
  {
    code: 'ICICI_LOMBARD',
    displayName: 'ICICI Lombard',
    legalName: 'ICICI Lombard General Insurance Company Limited',
    irdaiRegNo: '115',
    apiLookupSupported: false,
  },
  {
    code: 'HDFC_ERGO',
    displayName: 'HDFC ERGO',
    legalName: 'HDFC ERGO General Insurance Company Limited',
    irdaiRegNo: '146',
    apiLookupSupported: false,
  },
  {
    code: 'BAJAJ_GENERAL',
    displayName: 'Bajaj General Insurance',
    legalName: 'Bajaj Allianz General Insurance Company Limited',
    irdaiRegNo: '113',
    apiLookupSupported: true,
  },
];

describe('filterInsurers', () => {
  it('returns all insurers when query is blank', () => {
    expect(filterInsurers(SAMPLE_PROVIDERS, '')).toHaveLength(3);
  });

  it('matches by display name, legal name, and code case-insensitively', () => {
    expect(filterInsurers(SAMPLE_PROVIDERS, 'hdfc')).toHaveLength(1);
    expect(filterInsurers(SAMPLE_PROVIDERS, 'allianz')).toHaveLength(1);
    expect(filterInsurers(SAMPLE_PROVIDERS, 'icici_lombard')).toHaveLength(1);
  });
});
