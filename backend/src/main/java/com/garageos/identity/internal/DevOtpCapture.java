package com.garageos.identity.internal;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Non-production verification store used by automated tests when AUTH_OTP_PROVIDER=dev.
 * Never logs plaintext OTP codes.
 */
@Component
public class DevOtpCapture {

    private final Map<String, String> smsOtps = new ConcurrentHashMap<>();
    private final Map<String, String> emailCodes = new ConcurrentHashMap<>();

    void recordSmsOtp(String phoneE164, String otp) {
        smsOtps.put(phoneE164, otp);
    }

    void recordEmailCode(String email, String code) {
        emailCodes.put(email.toLowerCase().trim(), code);
    }

    public Optional<String> getLatestSmsOtp(String phoneE164) {
        return Optional.ofNullable(smsOtps.get(phoneE164));
    }

    public Optional<String> getLatestEmailCode(String email) {
        return Optional.ofNullable(emailCodes.get(email.toLowerCase().trim()));
    }

    public void clear() {
        smsOtps.clear();
        emailCodes.clear();
    }
}
