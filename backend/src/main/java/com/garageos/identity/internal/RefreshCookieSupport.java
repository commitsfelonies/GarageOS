package com.garageos.identity.internal;

import com.garageos.shared.config.GarageOsProperties;
import org.springframework.http.ResponseCookie;

import java.time.Duration;

final class RefreshCookieSupport {

    static final String REFRESH_COOKIE_NAME = "garageos_refresh_token";

    private RefreshCookieSupport() {
    }

    static ResponseCookie buildRefreshCookie(GarageOsProperties properties, String rawToken) {
        return ResponseCookie.from(REFRESH_COOKIE_NAME, rawToken)
            .httpOnly(true)
            .secure(properties.getSecurity().isCookieSecure())
            .sameSite("Strict")
            .path("/api/v1/auth")
            .maxAge(Duration.ofDays(properties.getSecurity().getRefreshTokenTtlDays()))
            .build();
    }

    static ResponseCookie clearRefreshCookie(GarageOsProperties properties) {
        return ResponseCookie.from(REFRESH_COOKIE_NAME, "")
            .httpOnly(true)
            .secure(properties.getSecurity().isCookieSecure())
            .sameSite("Strict")
            .path("/api/v1/auth")
            .maxAge(Duration.ZERO)
            .build();
    }
}
