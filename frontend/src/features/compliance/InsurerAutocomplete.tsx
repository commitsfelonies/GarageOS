import { useMemo, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { ChevronDown, ShieldCheck } from 'lucide-react';
import { complianceApi } from '../../api/endpoints';
import { filterInsurers } from './insurerFilter';

interface InsurerAutocompleteProps {
  value: string;
  onChange: (nextValue: string) => void;
  disabled?: boolean;
  required?: boolean;
  placeholder?: string;
}

export function InsurerAutocomplete({
  value,
  onChange,
  disabled = false,
  required = true,
  placeholder = 'Search Indian motor insurer (e.g. HDFC ERGO, ICICI Lombard)',
}: InsurerAutocompleteProps) {
  const [open, setOpen] = useState(false);

  const { data: providers = [] } = useQuery({
    queryKey: ['compliance-insurers'],
    queryFn: () => complianceApi.listInsurers(),
    staleTime: 5 * 60_000,
  });

  const filtered = useMemo(() => filterInsurers(providers, value), [providers, value]);

  return (
    <div className="relative">
      <div className="relative">
        <input
          type="text"
          role="combobox"
          aria-expanded={open}
          aria-autocomplete="list"
          required={required}
          disabled={disabled}
          value={value}
          onFocus={() => {
            if (!disabled) setOpen(true);
          }}
          onBlur={() => {
            window.setTimeout(() => setOpen(false), 150);
          }}
          onChange={(e) => {
            onChange(e.target.value);
            if (!disabled) setOpen(true);
          }}
          placeholder={placeholder}
          className="w-full rounded-xl border border-[#762BFF]/40 bg-[#111426] px-3 py-2 pr-8 text-sm text-[#F8F7FC] disabled:cursor-not-allowed disabled:opacity-65"
        />
        <button
          type="button"
          tabIndex={-1}
          disabled={disabled}
          onMouseDown={(e) => {
            e.preventDefault();
            if (!disabled) setOpen((prev) => !prev);
          }}
          className="absolute inset-y-0 right-2 flex items-center text-[#A6A0B5] hover:text-[#F8F7FC] disabled:opacity-50"
          aria-label="Toggle insurer suggestions"
        >
          <ChevronDown className="h-4 w-4" />
        </button>
      </div>

      {open && !disabled && (
        <div
          role="listbox"
          className="absolute z-30 mt-1 max-h-56 w-full overflow-y-auto rounded-xl border border-[#762BFF]/40 bg-[#111426] p-1 shadow-xl"
        >
          {filtered.length === 0 ? (
            <div className="px-3 py-2 text-xs text-[#A6A0B5]">
              No listed insurer matches &ldquo;{value}&rdquo;. Keeping custom insurer entry.
            </div>
          ) : (
            filtered.map((provider) => (
              <button
                key={provider.code}
                type="button"
                role="option"
                aria-selected={provider.displayName === value}
                onMouseDown={(e) => {
                  e.preventDefault();
                  onChange(provider.displayName);
                  setOpen(false);
                }}
                className="flex w-full items-start justify-between gap-2 rounded-lg px-2.5 py-2 text-left text-xs hover:bg-[#171027]"
              >
                <div>
                  <div className="font-medium text-[#F8F7FC]">{provider.displayName}</div>
                  <div className="text-[10px] text-[#A6A0B5]">
                    {provider.legalName}
                    {provider.irdaiRegNo ? ` · IRDAI #${provider.irdaiRegNo}` : ''}
                  </div>
                </div>
                {provider.apiLookupSupported && (
                  <span className="inline-flex shrink-0 items-center gap-1 rounded bg-[#FF278B]/15 px-1.5 py-0.5 text-[10px] text-[#FF278B]">
                    <ShieldCheck className="h-3 w-3" />
                    API
                  </span>
                )}
              </button>
            ))
          )}
        </div>
      )}
    </div>
  );
}
