package com.garageos.shared.security;

import java.util.UUID;

public record AuthenticatedPrincipal(
    UUID userId,
    String email,
    String fullName
) {
}
