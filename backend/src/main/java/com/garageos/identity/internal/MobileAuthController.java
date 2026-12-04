package com.garageos.identity.internal;

import com.garageos.shared.config.GarageOsProperties;
import com.garageos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
class MobileAuthController {

    private final MobileAuthService mobileAuthService;
    private final GarageOsProperties properties;

    MobileAuthController(MobileAuthService mobileAuthService, GarageOsProperties properties) {
        this.mobileAuthService = mobileAuthService;
        this.properties = properties;
    }

    @PostMapping("/mobile/otp/send")
    MobileAuthService.OtpSendResult sendMobileOtp(@Valid @RequestBody SendOtpRequest request) {
        return mobileAuthService.sendLoginOtp(request.phone());
    }

    @PostMapping("/mobile/otp/verify")
    ResponseEntity<MobileVerifyResponse> verifyMobileOtp(@Valid @RequestBody VerifyOtpRequest request) {
        MobileAuthService.MobileVerifyResult result = mobileAuthService.verifyLoginOtp(request.phone(), request.otp());
        if ("AUTHENTICATED".equals(result.status())) {
            return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE,
                    RefreshCookieSupport.buildRefreshCookie(properties, result.rawRefreshToken()).toString())
                .body(new MobileVerifyResponse(result.status(), result.accessToken(), result.user(), null));
        }
        return ResponseEntity.ok(new MobileVerifyResponse(
            result.status(),
            null,
            null,
            result.registrationToken()
        ));
    }

    @PostMapping("/mobile/register/email-code")
    MobileAuthService.EmailCodeResult sendRegistrationEmailCode(
        @Valid @RequestBody RegistrationEmailCodeRequest request
    ) {
        return mobileAuthService.sendRegistrationEmailCode(
            request.registrationToken(),
            request.fullName(),
            request.email()
        );
    }

    @PostMapping("/mobile/register/complete")
    ResponseEntity<AuthController.AuthResponse> completeMobileRegistration(
        @Valid @RequestBody CompleteMobileRegistrationRequest request
    ) {
        AuthService.AuthResult result = mobileAuthService.completeMobileRegistration(
            request.registrationToken(),
            request.fullName(),
            request.email(),
            request.emailCode()
        );
        return ResponseEntity.status(HttpStatus.CREATED)
            .header(HttpHeaders.SET_COOKIE,
                RefreshCookieSupport.buildRefreshCookie(properties, result.rawRefreshToken()).toString())
            .body(new AuthController.AuthResponse(result.accessToken(), result.user()));
    }

    @PostMapping("/mobile/link/send")
    MobileAuthService.OtpSendResult sendLinkMobileOtp(@Valid @RequestBody SendOtpRequest request) {
        return mobileAuthService.sendLinkMobileOtp(SecurityUtils.requireCurrentUserId(), request.phone());
    }

    @PostMapping("/mobile/link/confirm")
    AuthService.UserProfile confirmLinkMobileOtp(@Valid @RequestBody VerifyOtpRequest request) {
        return mobileAuthService.confirmLinkMobileOtp(
            SecurityUtils.requireCurrentUserId(),
            request.phone(),
            request.otp()
        );
    }

    @PostMapping("/recovery/initiate")
    MobileAuthService.EmailCodeResult initiateRecovery(@Valid @RequestBody RecoveryInitiateRequest request) {
        return mobileAuthService.initiateRecovery(request.email());
    }

    @PostMapping("/recovery/confirm")
    ResponseEntity<AuthController.AuthResponse> confirmRecovery(@Valid @RequestBody RecoveryConfirmRequest request) {
        AuthService.AuthResult result = mobileAuthService.confirmRecovery(
            request.email(),
            request.recoveryCode(),
            request.newPassword()
        );
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE,
                RefreshCookieSupport.buildRefreshCookie(properties, result.rawRefreshToken()).toString())
            .body(new AuthController.AuthResponse(result.accessToken(), result.user()));
    }

    record SendOtpRequest(@NotBlank @Size(max = 30) String phone) {
    }

    record VerifyOtpRequest(
        @NotBlank @Size(max = 30) String phone,
        @NotBlank @Size(min = 4, max = 12) String otp
    ) {
    }

    record RegistrationEmailCodeRequest(
        @NotBlank String registrationToken,
        @NotBlank @Size(min = 2, max = 150) String fullName,
        @NotBlank @Email String email
    ) {
    }

    record CompleteMobileRegistrationRequest(
        @NotBlank String registrationToken,
        @NotBlank @Size(min = 2, max = 150) String fullName,
        @NotBlank @Email String email,
        @NotBlank @Size(min = 4, max = 12) String emailCode
    ) {
    }

    record RecoveryInitiateRequest(@NotBlank @Email String email) {
    }

    record RecoveryConfirmRequest(
        @NotBlank @Email String email,
        @NotBlank @Size(min = 4, max = 12) String recoveryCode,
        @Size(max = 128) String newPassword
    ) {
    }

    record MobileVerifyResponse(
        String status,
        String accessToken,
        AuthService.UserProfile user,
        String registrationToken
    ) {
    }
}
