package com.garageos.identity.internal;

import com.garageos.shared.config.GarageOsProperties;
import com.garageos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

    private static final String REFRESH_COOKIE_NAME = "garageos_refresh_token";

    private final AuthService authService;
    private final GarageOsProperties properties;

    AuthController(AuthService authService, GarageOsProperties properties) {
        this.authService = authService;
        this.properties = properties;
    }

    @PostMapping("/register")
    ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        AuthService.AuthResult result = authService.register(
            request.email(),
            request.password(),
            request.fullName(),
            request.phone()
        );
        return ResponseEntity.status(HttpStatus.CREATED)
            .header(HttpHeaders.SET_COOKIE, buildRefreshCookie(result.rawRefreshToken()).toString())
            .body(new AuthResponse(result.accessToken(), result.user()));
    }

    @PostMapping("/login")
    ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthService.AuthResult result = authService.login(request.email(), request.password());
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, buildRefreshCookie(result.rawRefreshToken()).toString())
            .body(new AuthResponse(result.accessToken(), result.user()));
    }

    @PostMapping("/refresh")
    ResponseEntity<AuthResponse> refresh(
        @CookieValue(name = REFRESH_COOKIE_NAME, required = false) String refreshToken
    ) {
        AuthService.AuthResult result = authService.refresh(refreshToken);
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, buildRefreshCookie(result.rawRefreshToken()).toString())
            .body(new AuthResponse(result.accessToken(), result.user()));
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(
        @CookieValue(name = REFRESH_COOKIE_NAME, required = false) String refreshToken
    ) {
        authService.logout(refreshToken);
        return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, clearRefreshCookie().toString())
            .build();
    }

    @GetMapping("/me")
    AuthService.UserProfile me() {
        return authService.getProfile(SecurityUtils.requireCurrentUserId());
    }

    @DeleteMapping("/me")
    ResponseEntity<Void> deleteMe(@Valid @RequestBody DeleteAccountRequest request) {
        authService.deleteMyAccount(SecurityUtils.requireCurrentUserId(), request.password());
        return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, clearRefreshCookie().toString())
            .build();
    }

    private ResponseCookie buildRefreshCookie(String rawToken) {
        return RefreshCookieSupport.buildRefreshCookie(properties, rawToken);
    }

    private ResponseCookie clearRefreshCookie() {
        return RefreshCookieSupport.clearRefreshCookie(properties);
    }

    record RegisterRequest(
        @NotBlank @Email String email,
        @NotBlank @Size(min = 8, max = 128) String password,
        @NotBlank @Size(min = 2, max = 150) String fullName,
        @Size(max = 30) String phone
    ) {
    }

    record LoginRequest(
        @NotBlank @Email String email,
        @NotBlank String password
    ) {
    }

    record DeleteAccountRequest(
        @NotBlank String password
    ) {
    }

    record AuthResponse(
        String accessToken,
        AuthService.UserProfile user
    ) {
    }
}
