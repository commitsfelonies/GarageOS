package com.garageos;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class FleetAndHardeningIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void enforcesFleetRbacVehicleAssignmentsCsvExportAndAuditLogging() throws Exception {
        // 1. Register Owner, Driver, Viewer, and Outsider
        JsonNode owner = registerUser("fleet-owner-" + UUID.randomUUID() + "@garageos.test", "Fleet Owner");
        String ownerToken = owner.get("accessToken").asText();

        String driverEmail = "fleet-driver-" + UUID.randomUUID() + "@garageos.test";
        JsonNode driver = registerUser(driverEmail, "Fleet Driver");
        String driverToken = driver.get("accessToken").asText();
        String driverId = driver.get("user").get("id").asText();

        String viewerEmail = "fleet-viewer-" + UUID.randomUUID() + "@garageos.test";
        JsonNode viewer = registerUser(viewerEmail, "Fleet Viewer");
        String viewerToken = viewer.get("accessToken").asText();

        JsonNode outsider = registerUser("outsider-" + UUID.randomUUID() + "@garageos.test", "Outsider");
        String outsiderId = outsider.get("user").get("id").asText();

        // 2. Create ORGANISATION account & add DRIVER + VIEWER
        MvcResult orgRes = mockMvc.perform(post("/api/v1/accounts")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "name", "Apex Logistics Fleet",
                    "accountType", "ORGANISATION",
                    "currencyCode", "INR",
                    "distanceUnit", "KM",
                    "volumeUnit", "L"
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.accountType").value("ORGANISATION"))
            .andReturn();

        String orgAccountId = objectMapper.readTree(orgRes.getResponse().getContentAsString())
            .get("id").asText();

        mockMvc.perform(post("/api/v1/accounts/" + orgAccountId + "/members")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", driverEmail, "role", "DRIVER"))))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/accounts/" + orgAccountId + "/members")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", viewerEmail, "role", "VIEWER"))))
            .andExpect(status().isOk());

        // 3. Register fleet vehicle
        MvcResult vehicleRes = mockMvc.perform(post("/api/v1/vehicles")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.ofEntries(
                    Map.entry("accountId", orgAccountId),
                    Map.entry("vehicleType", "TRUCK"),
                    Map.entry("nickname", "Cargo Van 01"),
                    Map.entry("manufacturer", "Tata"),
                    Map.entry("model", "Ace Gold"),
                    Map.entry("manufacturingYear", 2025),
                    Map.entry("fuelType", "DIESEL"),
                    Map.entry("transmission", "MANUAL"),
                    Map.entry("registrationNumber", "MH12TR0001"),
                    Map.entry("currentOdometer", 2500)
                ))))
            .andExpect(status().isCreated())
            .andReturn();

        String vehicleId = objectMapper.readTree(vehicleRes.getResponse().getContentAsString())
            .get("id").asText();

        // 4. Reject assigning to an outsider, then assign to DRIVER
        mockMvc.perform(put("/api/v1/vehicles/" + vehicleId + "/assignments")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("assignedUserId", outsiderId))))
            .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/v1/vehicles/" + vehicleId + "/assignments")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "assignedUserId", driverId,
                    "notes", "Pune North route"
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.assignedUserName").value("Fleet Driver"))
            .andExpect(jsonPath("$.active").value(true));

        // 5. RBAC checks:
        // - VIEWER can read dashboard, cannot write fuel or assign vehicles
        mockMvc.perform(get("/api/v1/analytics/dashboard?accountId=" + orgAccountId)
                .header("Authorization", "Bearer " + viewerToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.vehicleComparison[0].assignedUserName").value("Fleet Driver"));

        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/fuel-logs")
                .header("Authorization", "Bearer " + viewerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "odometerReading", 2600,
                    "quantity", 15.0,
                    "unitPrice", 92.0,
                    "isFullTank", true
                ))))
            .andExpect(status().isForbidden());

        // - DRIVER can log fuel (WRITE), cannot assign or archive vehicles (ADMIN)
        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/fuel-logs")
                .header("Authorization", "Bearer " + driverToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "odometerReading", 2700,
                    "quantity", 18.0,
                    "unitPrice", 92.0,
                    "isFullTank", true,
                    "stationName", "=FORMULA_TEST"
                ))))
            .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/v1/vehicles/" + vehicleId)
                .header("Authorization", "Bearer " + driverToken))
            .andExpect(status().isForbidden());

        // 6. Verify Fleet CSV Export neutralizes formula prefix (=) and includes assigned driver
        MvcResult csvRes = mockMvc.perform(get("/api/v1/analytics/fleet/" + orgAccountId + "/expenses.csv")
                .header("Authorization", "Bearer " + ownerToken))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith("text/csv"))
            .andReturn();

        String csvBody = csvRes.getResponse().getContentAsString();
        assertThat(csvBody).contains("Date,Vehicle,Registration,Driver,Category,Source,Title,Amount");
        assertThat(csvBody).contains("Fleet Driver");
        assertThat(csvBody).contains("Fuel · =FORMULA_TEST");

        // 7. Verify security audit logs recorded membership + assignment events
        Integer auditCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM audit_logs WHERE account_id = ?::uuid AND action IN ('MEMBER_UPSERTED', 'VEHICLE_ASSIGNED')",
            Integer.class,
            orgAccountId
        );
        assertThat(auditCount).isGreaterThanOrEqualTo(3);
    }

    private JsonNode registerUser(String email, String fullName) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", email,
                    "password", "SecurePass!2026",
                    "fullName", fullName
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString());
    }
}
