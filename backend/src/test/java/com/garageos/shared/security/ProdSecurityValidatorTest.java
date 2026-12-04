package com.garageos.shared.security;

import com.garageos.shared.config.GarageOsProperties;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProdSecurityValidatorTest {

    @Test
    void rejectsDevSecretInsecureCookiesOrWildcardCorsInProd() {
        GarageOsProperties.Security badSecret = validProdSecurity();
        badSecret.setJwtSecret("dev-only-change-me-at-least-64-chars-long-secret-key-for-local-jwt");
        assertThatThrownBy(() -> ProdSecurityValidator.validateSecurity(badSecret))
            .isInstanceOf(IllegalStateException.class);

        GarageOsProperties.Security shortSecret = validProdSecurity();
        shortSecret.setJwtSecret("too-short");
        assertThatThrownBy(() -> ProdSecurityValidator.validateSecurity(shortSecret))
            .isInstanceOf(IllegalStateException.class);

        GarageOsProperties.Security insecureCookie = validProdSecurity();
        insecureCookie.setCookieSecure(false);
        assertThatThrownBy(() -> ProdSecurityValidator.validateSecurity(insecureCookie))
            .isInstanceOf(IllegalStateException.class);

        GarageOsProperties.Security wildcardCors = validProdSecurity();
        wildcardCors.setCorsAllowedOrigins(List.of("*"));
        assertThatThrownBy(() -> ProdSecurityValidator.validateSecurity(wildcardCors))
            .isInstanceOf(IllegalStateException.class);

        assertThatCode(() -> ProdSecurityValidator.validateSecurity(validProdSecurity()))
            .doesNotThrowAnyException();
    }

    @Test
    void rejectsDevOtpProviderAndMissingMsg91CredentialsInProd() {
        GarageOsProperties.Auth devAuth = new GarageOsProperties.Auth();
        devAuth.getOtp().setProvider("dev");
        assertThatThrownBy(() -> ProdSecurityValidator.validateAuth(devAuth))
            .isInstanceOf(IllegalStateException.class);

        GarageOsProperties.Auth incompleteMsg91 = new GarageOsProperties.Auth();
        incompleteMsg91.getOtp().setProvider("msg91");
        assertThatThrownBy(() -> ProdSecurityValidator.validateAuth(incompleteMsg91))
            .isInstanceOf(IllegalStateException.class);

        GarageOsProperties.Auth validMsg91 = new GarageOsProperties.Auth();
        validMsg91.getOtp().setProvider("msg91");
        validMsg91.getOtp().getMsg91().setAuthKey("test-auth-key");
        validMsg91.getOtp().getMsg91().setTemplateId("test-template-id");
        assertThatCode(() -> ProdSecurityValidator.validateAuth(validMsg91))
            .doesNotThrowAnyException();
    }

    private static GarageOsProperties.Security validProdSecurity() {
        GarageOsProperties.Security s = new GarageOsProperties.Security();
        s.setJwtSecret("a".repeat(64));
        s.setCookieSecure(true);
        s.setCorsAllowedOrigins(List.of("https://garageos.example.com"));
        return s;
    }
}
