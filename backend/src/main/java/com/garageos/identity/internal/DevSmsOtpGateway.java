package com.garageos.identity.internal;

import com.garageos.shared.web.DomainException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Safe development/test SMS OTP fallback.
 * Refuses execution under 'prod' profile, never sends live SMS, and never logs plaintext OTPs.
 */
@Component
class DevSmsOtpGateway {

    private static final Logger log = LoggerFactory.getLogger(DevSmsOtpGateway.class);

    private final Environment environment;
    private final DevOtpCapture devOtpCapture;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    DevSmsOtpGateway(
        Environment environment,
        DevOtpCapture devOtpCapture,
        ObjectProvider<JavaMailSender> mailSenderProvider
    ) {
        this.environment = environment;
        this.devOtpCapture = devOtpCapture;
        this.mailSenderProvider = mailSenderProvider;
    }

    void dispatch(String phoneE164, String otp, int expiryMinutes) {
        if (environment.acceptsProfiles(Profiles.of("prod"))) {
            throw new IllegalStateException("Development SMS OTP fallback is strictly forbidden in prod profile.");
        }

        devOtpCapture.recordSmsOtp(phoneE164, otp);
        log.info("Dispatched local development SMS OTP challenge for {} (mode=DEV_LOCAL)",
            IndianPhoneNormalizer.maskE164(phoneE164));

        // Best-effort delivery to local Mailpit inbox so interactive devs/E2E can inspect dev codes safely.
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender != null) {
            try {
                SimpleMailMessage msg = new SimpleMailMessage();
                msg.setFrom("noreply@garageos.local");
                String digits = phoneE164.replaceAll("[^0-9]", "");
                msg.setTo("dev-sms-" + digits + "@mailpit.local");
                msg.setSubject("[GarageOS Dev SMS] Login verification code for " + phoneE164);
                msg.setText(
                    "Your GarageOS local development verification code is: " + otp + "\n"
                        + "Valid for " + expiryMinutes + " minute(s).\n"
                        + "Note: Real SMS delivery is disabled because AUTH_OTP_PROVIDER=dev."
                );
                mailSender.send(msg);
            } catch (Exception ignored) {
                // Mailpit optional in unit/MockMvc runs
            }
        }
    }

    String resolveModeLabel() {
        if (environment.acceptsProfiles(Profiles.of("prod"))) {
            throw DomainException.badRequest("SMS gateway unavailable");
        }
        return "DEV_LOCAL";
    }
}
