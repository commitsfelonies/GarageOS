package com.garageos;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.garageos.identity.internal.DevOtpCapture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class MobileOtpAndPasskeyIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DevOtpCapture devOtpCapture;

    @Test
    void enforcesOtpCooldownControlledRegistrationEmailVerificationRecoveryAndPasskeyOptions()
        throws Exception {
        String rawPhone = "+9198765" + String.format("%05d", (int) (Math.random() * 90000 + 10000));
        String email = "mobile-" + UUID.randomUUID() + "@garageos.test";

        // 1. Send Mobile OTP in safe DEV_LOCAL mode & verify anti-enumeration response
        mockMvc.perform(post("/api/v1/auth/mobile/otp/send")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("phone", rawPhone))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("OTP_SENT"))
            .andExpect(jsonPath("$.providerMode").value("DEV_LOCAL"));

        // 2. Cooldown blocks immediate resend
        mockMvc.perform(post("/api/v1/auth/mobile/otp/send")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("phone", rawPhone))))
            .andExpect(status().isTooManyRequests());

        // 3. Invalid OTP is rejected cleanly without authenticating
        mockMvc.perform(post("/api/v1/auth/mobile/otp/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("phone", rawPhone, "otp", "000000"))))
            .andExpect(status().isUnauthorized());

        // 4. Valid OTP for unseen mobile returns REGISTRATION_REQUIRED + signed registrationToken
        String otp = devOtpCapture.getLatestSmsOtp(rawPhone).orElseThrow();
        MvcResult verifyRes = mockMvc.perform(post("/api/v1/auth/mobile/otp/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("phone", rawPhone, "otp", otp))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("REGISTRATION_REQUIRED"))
            .andReturn();
        String regToken = objectMapper.readTree(verifyRes.getResponse().getContentAsString())
            .get("registrationToken").asText();
        assertThat(regToken).contains(".");

        // Replay of same OTP is rejected immediately
        mockMvc.perform(post("/api/v1/auth/mobile/otp/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("phone", rawPhone, "otp", otp))))
            .andExpect(status().isUnauthorized());

        // 5. Controlled new-user registration runs separate email verification code
        mockMvc.perform(post("/api/v1/auth/mobile/register/email-code")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "registrationToken", regToken,
                    "fullName", "Siddharth Nair",
                    "email", email
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("EMAIL_CODE_SENT"));

        String emailCode = devOtpCapture.getLatestEmailCode(email).orElseThrow();
        MvcResult completeRes = mockMvc.perform(post("/api/v1/auth/mobile/register/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "registrationToken", regToken,
                    "fullName", "Siddharth Nair",
                    "email", email,
                    "emailCode", emailCode
                ))))
            .andExpect(status().isCreated())
            .andExpect(cookie().exists("garageos_refresh_token"))
            .andExpect(jsonPath("$.user.phoneVerified").value(true))
            .andExpect(jsonPath("$.user.emailVerified").value(true))
            .andReturn();

        String accessToken = objectMapper.readTree(completeRes.getResponse().getContentAsString())
            .get("accessToken").asText();

        // 6. Account recovery works cleanly with generic anti-enumeration initiation
        mockMvc.perform(post("/api/v1/auth/recovery/initiate")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "nobody-" + UUID.randomUUID() + "@test.local"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("RECOVERY_SENT"));

        mockMvc.perform(post("/api/v1/auth/recovery/initiate")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", email))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("RECOVERY_SENT"));

        String recoveryCode = devOtpCapture.getLatestEmailCode(email).orElseThrow();
        mockMvc.perform(post("/api/v1/auth/recovery/confirm")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", email,
                    "recoveryCode", recoveryCode,
                    "newPassword", "RecoveredPass!2026"
                ))))
            .andExpect(status().isOk())
            .andExpect(cookie().exists("garageos_refresh_token"))
            .andExpect(jsonPath("$.user.hasPassword").value(true));

        // 7. WebAuthn Passkey registration/login challenge issuance & invalid assertion rejection
        MvcResult regOpts = mockMvc.perform(post("/api/v1/auth/passkeys/register/options")
                .header("Authorization", "Bearer " + accessToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.challenge").isNotEmpty())
            .andExpect(jsonPath("$.rp.id").value("localhost"))
            .andReturn();
        JsonNode optsNode = objectMapper.readTree(regOpts.getResponse().getContentAsString());
        assertThat(optsNode.get("user").get("name").asText()).isEqualTo(email);

        mockMvc.perform(post("/api/v1/auth/passkeys/login/options")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.challenge").isNotEmpty());

        mockMvc.perform(post("/api/v1/auth/passkeys/login/finish")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("credentialJson", "{invalid}"))))
            .andExpect(status().isUnauthorized());
    }
}
