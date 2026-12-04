package com.garageos;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class PhaseAOwnershipIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    private static HttpServer mockS3Server;
    private static int s3Port;

    @BeforeAll
    static void startMockS3() throws IOException {
        mockS3Server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s3Port = mockS3Server.getAddress().getPort();
        mockS3Server.createContext("/", exchange -> {
            if ("HEAD".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().add("Content-Length", "2048");
                exchange.getResponseHeaders().add("Content-Type", "application/pdf");
                exchange.sendResponseHeaders(200, -1);
            } else {
                exchange.sendResponseHeaders(200, 0);
            }
            exchange.close();
        });
        mockS3Server.start();
    }

    @AfterAll
    static void stopMockS3() {
        if (mockS3Server != null) {
            mockS3Server.stop(0);
        }
    }

    @DynamicPropertySource
    static void configureMockS3(DynamicPropertyRegistry registry) {
        String endpoint = "http://127.0.0.1:" + s3Port;
        registry.add("garageos.storage.endpoint", () -> endpoint);
        registry.add("garageos.storage.public-endpoint", () -> endpoint);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void deliversGloveboxEmergencyOdometerIntelligenceComponentInspectionsSharingInvitesAndAuditFeed()
        throws Exception {
        // 1. Register Owner + create a FAMILY account
        String ownerEmail = "phasea-owner-" + UUID.randomUUID() + "@garageos.test";
        MvcResult ownerReg = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", ownerEmail,
                    "password", "PhaseAPass!2026",
                    "fullName", "Meera Iyer"
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        String ownerToken = objectMapper.readTree(ownerReg.getResponse().getContentAsString())
            .get("accessToken").asText();

        MvcResult familyAccRes = mockMvc.perform(post("/api/v1/accounts")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "name", "Iyer Family Garage",
                    "accountType", "FAMILY"
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        String familyAccountId = objectMapper.readTree(familyAccRes.getResponse().getContentAsString())
            .get("id").asText();

        // 2. Create two vehicles in the family account
        String carAId = createVehicle(ownerToken, familyAccountId, "Hyundai", "i20", "KA01AA1001", 10000L);
        String carBId = createVehicle(ownerToken, familyAccountId, "Kia", "Seltos", "KA01BB2002", 25000L);

        // 3. Emergency Info persistence
        mockMvc.perform(put("/api/v1/vehicles/" + carAId + "/emergency-info")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "rsaProvider", "Allianz RSA",
                    "rsaPhone", "1800-103-5555",
                    "insuranceHelpline", "1800-266-7780",
                    "emergencyContactName", "Arjun Iyer",
                    "emergencyContactPhone", "+91-9811122334"
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.rsaProvider").value("Allianz RSA"))
            .andExpect(jsonPath("$.emergencyContactName").value("Arjun Iyer"));

        mockMvc.perform(get("/api/v1/vehicles/" + carAId + "/emergency-info")
                .header("Authorization", "Bearer " + ownerToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.rsaPhone").value("1800-103-5555"));

        // 4. Glovebox upload URL + confirm + metadata update supports WARRANTY_DOCUMENT + expiryDate
        MvcResult uploadUrlRes = mockMvc.perform(post("/api/v1/vehicles/" + carAId + "/documents/upload-url")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "docType", "WARRANTY_DOCUMENT",
                    "originalFilename", "battery-warranty.pdf",
                    "mimeType", "application/pdf",
                    "sizeBytes", 2048,
                    "expiryDate", "2028-11-30",
                    "notes", "Amaron 48-month warranty"
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.documentId").isNotEmpty())
            .andReturn();
        String warrantyDocId = objectMapper.readTree(uploadUrlRes.getResponse().getContentAsString())
            .get("documentId").asText();

        mockMvc.perform(post("/api/v1/vehicles/" + carAId + "/documents/" + warrantyDocId + "/confirm")
                .header("Authorization", "Bearer " + ownerToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.docType").value("WARRANTY_DOCUMENT"))
            .andExpect(jsonPath("$.expiryDate").value("2028-11-30"))
            .andExpect(jsonPath("$.notes").value("Amaron 48-month warranty"));

        mockMvc.perform(patch("/api/v1/vehicles/" + carAId + "/documents/" + warrantyDocId)
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "expiryDate", "2029-05-31",
                    "notes", "Extended pro-rata warranty"
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.expiryDate").value("2029-05-31"))
            .andExpect(jsonPath("$.notes").value("Extended pro-rata warranty"));

        // 5. Odometer intelligence: duplicate rejected (409), large jump flagged, correction lowers reading
        mockMvc.perform(post("/api/v1/vehicles/" + carAId + "/odometer-logs")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("readingValue", 10000L))))
            .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/vehicles/" + carAId + "/odometer-logs")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("readingValue", 19000L))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.anomalyFlag").value(true))
            .andExpect(jsonPath("$.anomalyReason").isNotEmpty());

        mockMvc.perform(post("/api/v1/vehicles/" + carAId + "/odometer-corrections")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "correctedReading", 10900L,
                    "reason", "Typed 19000 instead of 10900"
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.sourceType").value("CORRECTION"))
            .andExpect(jsonPath("$.readingValue").value(10900));

        mockMvc.perform(get("/api/v1/vehicles/" + carAId)
                .header("Authorization", "Bearer " + ownerToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currentOdometer").value(10900));

        // 6. Expanded Component Health (ENGINE_OIL) + Inspection History
        MvcResult compRes = mockMvc.perform(post("/api/v1/vehicles/" + carAId + "/component-health")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "componentType", "ENGINE_OIL",
                    "brandModel", "Shell Helix Ultra 5W-40",
                    "installedDate", "2026-10-01",
                    "installedOdometer", 10200,
                    "conditionStatus", "GOOD",
                    "expectedIntervalKm", 10000,
                    "expectedIntervalMonths", 12,
                    "replacementCost", 3200.00
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.componentType").value("ENGINE_OIL"))
            .andExpect(jsonPath("$.expectedIntervalKm").value(10000))
            .andReturn();
        String componentId = objectMapper.readTree(compRes.getResponse().getContentAsString())
            .get("id").asText();

        mockMvc.perform(post("/api/v1/vehicles/" + carAId + "/component-health/" + componentId + "/inspections")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "inspectedDate", "2026-12-01",
                    "odometerAtInspection", 10900,
                    "conditionStatus", "MONITOR",
                    "notes", "Oil colour slightly dark; monitor at 15,000 km",
                    "inspectionCost", 0.00
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.conditionStatus").value("MONITOR"));

        mockMvc.perform(get("/api/v1/vehicles/" + carAId + "/component-health/" + componentId + "/inspections")
                .header("Authorization", "Bearer " + ownerToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));

        // 7. Invite unregistered family member, register, accept, and test per-vehicle NONE override & admin correction guard
        String familyEmail = "phasea-driver-" + UUID.randomUUID() + "@garageos.test";
        MvcResult inviteRes = mockMvc.perform(post("/api/v1/accounts/" + familyAccountId + "/invitations")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", familyEmail,
                    "role", "DRIVER"
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.outcome").value("PENDING_INVITE"))
            .andReturn();
        String inviteToken = objectMapper.readTree(inviteRes.getResponse().getContentAsString())
            .get("invitation").get("token").asText();

        MvcResult familyMemberReg = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", familyEmail,
                    "password", "DriverPass!2026",
                    "fullName", "Riya Iyer"
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode familyMemberJson = objectMapper.readTree(familyMemberReg.getResponse().getContentAsString());
        String familyToken = familyMemberJson.get("accessToken").asText();
        String familyUserId = familyMemberJson.get("user").get("id").asText();

        mockMvc.perform(get("/api/v1/accounts/invitations/pending")
                .header("Authorization", "Bearer " + familyToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(post("/api/v1/accounts/invitations/" + inviteToken + "/accept")
                .header("Authorization", "Bearer " + familyToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("DRIVER"));

        // Owner hides Car B from Riya
        mockMvc.perform(put("/api/v1/vehicles/" + carBId + "/shares")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "userId", familyUserId,
                    "accessLevel", "NONE"
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessLevel").value("NONE"));

        mockMvc.perform(get("/api/v1/vehicles?accountId=" + familyAccountId)
                .header("Authorization", "Bearer " + familyToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(carAId));

        mockMvc.perform(get("/api/v1/vehicles/" + carBId)
                .header("Authorization", "Bearer " + familyToken))
            .andExpect(status().isForbidden());

        // DRIVER cannot invoke ADMIN-only odometer correction
        mockMvc.perform(post("/api/v1/vehicles/" + carAId + "/odometer-corrections")
                .header("Authorization", "Bearer " + familyToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "correctedReading", 1000L,
                    "reason", "Attempted unauthorized rollback"
                ))))
            .andExpect(status().isForbidden());

        // 8. Account Activity Audit Feed captures domain actions
        mockMvc.perform(get("/api/v1/accounts/" + familyAccountId + "/activity")
                .header("Authorization", "Bearer " + ownerToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.action == 'ODOMETER_CORRECTED')]").isNotEmpty())
            .andExpect(jsonPath("$[?(@.action == 'INVITATION_ACCEPTED')]").isNotEmpty())
            .andExpect(jsonPath("$[?(@.action == 'VEHICLE_SHARE_UPDATED')]").isNotEmpty())
            .andExpect(jsonPath("$[?(@.action == 'COMPONENT_INSPECTED')]").isNotEmpty());
    }

    private String createVehicle(
        String token,
        String accountId,
        String manufacturer,
        String model,
        String regNumber,
        long odometer
    ) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/vehicles")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.ofEntries(
                    Map.entry("accountId", accountId),
                    Map.entry("vehicleType", "CAR"),
                    Map.entry("manufacturer", manufacturer),
                    Map.entry("model", model),
                    Map.entry("manufacturingYear", 2024),
                    Map.entry("fuelType", "PETROL"),
                    Map.entry("transmission", "MANUAL"),
                    Map.entry("registrationNumber", regNumber),
                    Map.entry("currentOdometer", odometer)
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText();
    }
}
