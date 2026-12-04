package com.garageos.compliance.internal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
class ComplianceDirectoryService {

    private final InsuranceProviderRepository providerRepository;

    ComplianceDirectoryService(InsuranceProviderRepository providerRepository) {
        this.providerRepository = providerRepository;
    }

    List<InsuranceProviderDto> listActiveInsurers(String query) {
        String normalizedQuery = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";

        return providerRepository.findAllByActiveTrueOrderByDisplayOrderAscDisplayNameAsc()
            .stream()
            .filter(p -> normalizedQuery.isEmpty() || matches(p, normalizedQuery))
            .map(p -> new InsuranceProviderDto(
                p.getCode(),
                p.getDisplayName(),
                p.getLegalName(),
                p.getIrdaiRegNo(),
                p.isApiLookupSupported()
            ))
            .toList();
    }

    private static boolean matches(InsuranceProviderEntity provider, String query) {
        return contains(provider.getDisplayName(), query)
            || contains(provider.getLegalName(), query)
            || contains(provider.getAliasesText(), query)
            || contains(provider.getCode(), query);
    }

    private static boolean contains(String field, String query) {
        return field != null && field.toLowerCase(Locale.ROOT).contains(query);
    }

    record InsuranceProviderDto(
        String code,
        String displayName,
        String legalName,
        String irdaiRegNo,
        boolean apiLookupSupported
    ) {
    }
}
