package com.garageos.identity.internal;

import com.garageos.shared.config.GarageOsProperties;
import com.garageos.shared.web.DomainException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
class Msg91SmsOtpGateway implements SmsOtpGateway {

    private static final Logger log = LoggerFactory.getLogger(Msg91SmsOtpGateway.class);

    private final GarageOsProperties properties;
    private final DevSmsOtpGateway devSmsOtpGateway;
    private final RestClient.Builder restClientBuilder;

    Msg91SmsOtpGateway(
        GarageOsProperties properties,
        DevSmsOtpGateway devSmsOtpGateway,
        RestClient.Builder restClientBuilder
    ) {
        this.properties = properties;
        this.devSmsOtpGateway = devSmsOtpGateway;
        this.restClientBuilder = restClientBuilder;
    }

    @Override
    public String providerMode() {
        String provider = properties.getAuth().getOtp().getProvider();
        return "msg91".equalsIgnoreCase(provider) ? "MSG91_SMS" : devSmsOtpGateway.resolveModeLabel();
    }

    @Override
    public void sendOtp(String phoneE164, String otp, int expiryMinutes) {
        GarageOsProperties.Auth.Otp otpConfig = properties.getAuth().getOtp();
        if (!"msg91".equalsIgnoreCase(otpConfig.getProvider())) {
            devSmsOtpGateway.dispatch(phoneE164, otp, expiryMinutes);
            return;
        }

        GarageOsProperties.Auth.Msg91 msg91 = otpConfig.getMsg91();
        if (msg91.getAuthKey() == null || msg91.getAuthKey().isBlank()
            || msg91.getTemplateId() == null || msg91.getTemplateId().isBlank()) {
            throw new DomainException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "SMS Service Unconfigured",
                "SMS verification is temporarily unavailable."
            );
        }

        String mobileWithoutPlus = phoneE164.startsWith("+") ? phoneE164.substring(1) : phoneE164;
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("template_id", msg91.getTemplateId().trim());
        body.put("mobile", mobileWithoutPlus);
        body.put("otp", otp);
        body.put("otp_expiry", expiryMinutes);
        if (msg91.getSenderId() != null && !msg91.getSenderId().isBlank()) {
            body.put("sender", msg91.getSenderId().trim());
        }
        if (msg91.getDltEntityId() != null && !msg91.getDltEntityId().isBlank()) {
            body.put("DLT_TE_ID", msg91.getDltEntityId().trim());
        }

        try {
            RestClient client = restClientBuilder.baseUrl(msg91.getBaseUrl()).build();
            client.post()
                .uri("/api/v5/otp")
                .header("authkey", msg91.getAuthKey().trim())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity();
            log.info("MSG91 OTP request dispatched for {}", IndianPhoneNormalizer.maskE164(phoneE164));
        } catch (Exception ex) {
            log.warn("MSG91 OTP dispatch failed for {}: {}",
                IndianPhoneNormalizer.maskE164(phoneE164), ex.getClass().getSimpleName());
            throw new DomainException(
                HttpStatus.BAD_GATEWAY,
                "SMS Delivery Failed",
                "Unable to send verification code at this moment. Please retry shortly."
            );
        }
    }
}
