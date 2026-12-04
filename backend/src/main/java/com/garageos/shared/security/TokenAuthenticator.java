package com.garageos.shared.security;

import java.util.Optional;

public interface TokenAuthenticator {
    Optional<AuthenticatedPrincipal> authenticateBearerToken(String token);
}
