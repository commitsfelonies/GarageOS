package com.garageos.shared.security;

import com.garageos.shared.config.GarageOsProperties;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Fail-fast production configuration guard verifying secrets and cookie/CORS settings.
 */
@Component
@Profile("prod")
public class ProdSecurityValidator implements ApplicationRunner {

    private final GarageOsProperties properties;

    public ProdSecurityValidator(GarageOsProperties properties) {
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        validateSecurity(properties.getSecurity());
        validateAuth(properties.getAuth());
    }

    public static void validateAuth(GarageOsProperties.Auth auth) {
        if (auth == null || auth.getOtp() == null) {
            return;
        }
        String provider = auth.getOtp().getProvider();
        if (provider == null || "dev".equalsIgnoreCase(provider.trim())) {
            throw new IllegalStateException(
                "Production startup blocked: AUTH_OTP_PROVIDER cannot be 'dev' in prod profile."
            );
        }
        if ("msg91".equalsIgnoreCase(provider.trim())) {
            GarageOsProperties.Auth.Msg91 msg91 = auth.getOtp().getMsg91();
            if (msg91 == null || msg91.getAuthKey() == null || msg91.getAuthKey().isBlank()
                || msg91.getTemplateId() == null || msg91.getTemplateId().isBlank()) {
                throw new IllegalStateException(
                    "Production startup blocked: MSG91_AUTH_KEY and MSG91_TEMPLATE_ID must be configured when using msg91."
                );
            }
        }
    }

    public static void validateSecurity(GarageOsProperties.Security security) {
        String jwtSecret = security.getJwtSecret();
        if (jwtSecret == null || jwtSecret.length() < 64 || jwtSecret.contains("dev-only-change-me")) {
            throw new IllegalStateException(
                "Production startup blocked: JWT_SECRET must be at least 64 characters and not the dev default."
            );
        }
        if (!security.isCookieSecure()) {
            throw new IllegalStateException(
                "Production startup blocked: COOKIE_SECURE must be true in prod profile."
            );
        }
        List<String> origins = security.getCorsAllowedOrigins();
        if (origins == null || origins.isEmpty() || origins.stream().anyMatch(o -> "*".equals(o.trim()))) {
            throw new IllegalStateException(
                "Production startup blocked: CORS_ALLOWED_ORIGINS must list explicit origins without wildcard '*'."
            );
        }
    }
}
