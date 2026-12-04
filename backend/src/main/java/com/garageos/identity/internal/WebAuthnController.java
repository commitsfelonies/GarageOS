package com.garageos.identity.internal;

import com.garageos.shared.config.GarageOsProperties;
import com.garageos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/auth/passkeys")
class WebAuthnController {

    private final WebAuthnService webAuthnService;
    private final GarageOsProperties properties;

    WebAuthnController(WebAuthnService webAuthnService, GarageOsProperties properties) {
        this.webAuthnService = webAuthnService;
        this.properties = properties;
    }

    @GetMapping
    List<WebAuthnService.PasskeySummary> listPasskeys() {
        return webAuthnService.listPasskeys(SecurityUtils.requireCurrentUserId());
    }

    @PostMapping("/register/options")
    WebAuthnService.RegistrationOptionsResponse beginRegistration() {
        return webAuthnService.beginRegistration(SecurityUtils.requireCurrentUserId());
    }

    @PostMapping("/register/finish")
    ResponseEntity<WebAuthnService.PasskeySummary> finishRegistration(
        @Valid @RequestBody FinishPasskeyRegistrationRequest request
    ) {
        WebAuthnService.PasskeySummary created = webAuthnService.finishRegistration(
            SecurityUtils.requireCurrentUserId(),
            request.label(),
            request.credentialJson()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/{passkeyId}")
    ResponseEntity<Void> deletePasskey(@PathVariable UUID passkeyId) {
        webAuthnService.deletePasskey(SecurityUtils.requireCurrentUserId(), passkeyId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/login/options")
    WebAuthnService.AuthenticationOptionsResponse beginAuthentication(
        @RequestBody(required = false) BeginPasskeyLoginRequest request
    ) {
        return webAuthnService.beginAuthentication(request != null ? request.email() : null);
    }

    @PostMapping("/login/finish")
    ResponseEntity<AuthController.AuthResponse> finishAuthentication(
        @Valid @RequestBody FinishPasskeyLoginRequest request
    ) {
        AuthService.AuthResult result = webAuthnService.finishAuthentication(request.credentialJson());
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE,
                RefreshCookieSupport.buildRefreshCookie(properties, result.rawRefreshToken()).toString())
            .body(new AuthController.AuthResponse(result.accessToken(), result.user()));
    }

    record FinishPasskeyRegistrationRequest(
        @Size(max = 120) String label,
        @NotBlank String credentialJson
    ) {
    }

    record BeginPasskeyLoginRequest(String email) {
    }

    record FinishPasskeyLoginRequest(@NotBlank String credentialJson) {
    }
}
