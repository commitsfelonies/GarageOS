package com.garageos;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class AuthAndVehicleIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void registersUserLogsInRotatesRefreshTokenAndEnforcesVehicleIsolation() throws Exception {
        String ownerEmail = "owner-" + UUID.randomUUID() + "@garageos.test";
        MvcResult registerResult = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", ownerEmail,
                    "password", "StrongPass!2026",
                    "fullName", "Aarav Mehta",
                    "phone", "+919876543210"
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.user.accounts[0].accountType").value("PERSONAL"))
            .andReturn();

        Cookie refreshCookie1 = registerResult.getResponse().getCookie("garageos_refresh_token");
        assertThat(refreshCookie1).isNotNull();
        assertThat(refreshCookie1.isHttpOnly()).isTrue();

        JsonNode registerJson = objectMapper.readTree(registerResult.getResponse().getContentAsString());
        String ownerToken = registerJson.get("accessToken").asText();
        String accountId = registerJson.get("user").get("accounts").get(0).get("id").asText();

        // Rotate refresh token
        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                .cookie(refreshCookie1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andReturn();

        Cookie refreshCookie2 = refreshResult.getResponse().getCookie("garageos_refresh_token");
        assertThat(refreshCookie2).isNotNull();
        assertThat(refreshCookie2.getValue()).isNotEqualTo(refreshCookie1.getValue());

        // Reusing rotated token must fail and revoke family
        mockMvc.perform(post("/api/v1/auth/refresh")
                .cookie(refreshCookie1))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/refresh")
                .cookie(refreshCookie2))
            .andExpect(status().isUnauthorized());

        // Register a vehicle manually
        MvcResult createVehicleResult = mockMvc.perform(post("/api/v1/vehicles")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.ofEntries(
                    Map.entry("accountId", accountId),
                    Map.entry("vehicleType", "CAR"),
                    Map.entry("nickname", "Daily Hatch"),
                    Map.entry("manufacturer", "Hyundai"),
                    Map.entry("model", "i20"),
                    Map.entry("variant", "Asta (O)"),
                    Map.entry("manufacturingYear", 2023),
                    Map.entry("fuelType", "PETROL"),
                    Map.entry("transmission", "MANUAL"),
                    Map.entry("registrationNumber", "MH12AB1234"),
                    Map.entry("currentOdometer", 14250)
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.registrationNumber").value("MH12AB1234"))
            .andExpect(jsonPath("$.currentOdometer").value(14250))
            .andReturn();

        String vehicleId = objectMapper.readTree(createVehicleResult.getResponse().getContentAsString())
            .get("id").asText();

        // Monotonic odometer: lower value rejected with 409, higher value accepted
        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/odometer-logs")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("readingValue", 14000))))
            .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/odometer-logs")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("readingValue", 14800))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.readingValue").value(14800));

        // Second independent user must be blocked from accessing Owner's vehicle (BOLA/IDOR)
        String intruderEmail = "intruder-" + UUID.randomUUID() + "@garageos.test";
        MvcResult intruderRegister = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", intruderEmail,
                    "password", "IntruderPass!2026",
                    "fullName", "Other User"
                ))))
            .andExpect(status().isCreated())
            .andReturn();

        String intruderToken = objectMapper.readTree(intruderRegister.getResponse().getContentAsString())
            .get("accessToken").asText();

        mockMvc.perform(get("/api/v1/vehicles/" + vehicleId)
                .header("Authorization", "Bearer " + intruderToken))
            .andExpect(status().isForbidden());
    }
}
