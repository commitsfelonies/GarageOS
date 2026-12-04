package com.garageos.identity.internal;

interface SmsOtpGateway {

    String providerMode();

    void sendOtp(String phoneE164, String otp, int expiryMinutes);
}
