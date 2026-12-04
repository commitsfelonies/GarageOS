package com.garageos.identity;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface AccountAccessApi {

    boolean hasAccountAccess(UUID userId, UUID accountId, AccessLevel level);

    boolean isAccountOwner(UUID userId, UUID accountId);

    List<AccountSummary> listUserAccounts(UUID userId);

    Set<UUID> listAccessibleAccountIds(UUID userId);

    boolean userExists(UUID userId);

    List<String> listAdminEmailsForAccount(UUID accountId);

    List<AccountMemberSummary> listAccountMembers(UUID accountId);

    record AccountMemberSummary(
        UUID userId,
        String email,
        String fullName,
        AccountRole role
    ) {
    }
}
