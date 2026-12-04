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

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ComplianceAndRemindersIntegrationTest {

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
    void tracksComplianceWithProvenanceSyncsExpensesAndAutoTriggersOdometerReminders() throws Exception {
        String email = "comp-owner-" + UUID.randomUUID() + "@garageos.test";
        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", email,
                    "password", "CompPass!2026",
                    "fullName", "Vikram Joshi"
                ))))
            .andExpect(status().isCreated())
            .andReturn();

        JsonNode regJson = objectMapper.readTree(regResult.getResponse().getContentAsString());
        String token = regJson.get("accessToken").asText();
        String accountId = regJson.get("user").get("accounts").get(0).get("id").asText();

        MvcResult vehicleRes = mockMvc.perform(post("/api/v1/vehicles")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.ofEntries(
                    Map.entry("accountId", accountId),
                    Map.entry("vehicleType", "CAR"),
                    Map.entry("manufacturer", "Honda"),
                    Map.entry("model", "City"),
                    Map.entry("manufacturingYear", 2023),
                    Map.entry("fuelType", "PETROL"),
                    Map.entry("transmission", "CVT"),
                    Map.entry("registrationNumber", "MH01HC7788"),
                    Map.entry("currentOdometer", 10000)
                ))))
            .andExpect(status().isCreated())
            .andReturn();

        String vehicleId = objectMapper.readTree(vehicleRes.getResponse().getContentAsString())
            .get("id").asText();

        // 1. Add insurance expiring in 10 days -> USER_ENTERED provenance, syncs expense + DUE reminder
        LocalDate today = LocalDate.now();
        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/insurance-policies")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "insurerName", "HDFC ERGO",
                    "policyNumber", "POL-2026-100",
                    "policyType", "COMPREHENSIVE",
                    "startDate", today.minusDays(355).toString(),
                    "expiryDate", today.plusDays(10).toString(),
                    "premiumAmount", 14500.00
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.verificationStatus").value("USER_ENTERED"));

        // 2. Add PUC expiring in 90 days -> USER_ENTERED, syncs expense + ACTIVE reminder
        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/puc-certificates")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "certificateNumber", "PUC-9901",
                    "testingCentreName", "Green Check Centre",
                    "issueDate", today.toString(),
                    "expiryDate", today.plusDays(90).toString(),
                    "emissionResult", "PASS",
                    "testCost", 120.00
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.verificationStatus").value("USER_ENTERED"));

        Integer complianceExpenseCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM expense_entries WHERE vehicle_id = ?::uuid AND category IN ('INSURANCE', 'PUC')",
            Integer.class,
            vehicleId
        );
        assertThat(complianceExpenseCount).isEqualTo(2);

        // 3. Create recurring odometer reminder at 11,000 km (+5,000 km interval)
        MvcResult remRes = mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/reminders")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "title", "Oil & Filter Service",
                    "reminderType", "MAINTENANCE",
                    "triggerMode", "ODOMETER",
                    "dueOdometer", 11000,
                    "intervalDistance", 5000
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("ACTIVE"))
            .andReturn();

        String reminderId = objectMapper.readTree(remRes.getResponse().getContentAsString())
            .get("id").asText();

        // 4. Advance odometer past 11,000 -> reminder automatically promotes to DUE
        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/odometer-logs")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("readingValue", 11200))))
            .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/accounts/" + accountId + "/reminders/upcoming")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id == '" + reminderId + "')].status").value("DUE"));

        // 5. Complete recurring reminder -> schedules next ACTIVE reminder at 11200 + 5000 = 16200 km
        mockMvc.perform(patch("/api/v1/reminders/" + reminderId)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("action", "COMPLETE"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(get("/api/v1/vehicles/" + vehicleId + "/reminders")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.status == 'ACTIVE' && @.dueOdometer == 16200)]").isNotEmpty());

        // 6. Insurer directory search includes seeded Indian insurers and renamed aliases
        mockMvc.perform(get("/api/v1/compliance/insurers")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.displayName == 'ICICI Lombard')]").isNotEmpty())
            .andExpect(jsonPath("$[?(@.displayName == 'Bajaj General Insurance')]").isNotEmpty())
            .andExpect(jsonPath("$[?(@.displayName == 'Zuno General Insurance')]").isNotEmpty());

        mockMvc.perform(get("/api/v1/compliance/insurers?q=Edelweiss")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].displayName").value("Zuno General Insurance"));

        // 7. Dashboard compliance overview exposes provenance statuses
        mockMvc.perform(get("/api/v1/analytics/dashboard?accountId=" + accountId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.complianceOverview[0].insuranceVerificationStatus").value("USER_ENTERED"))
            .andExpect(jsonPath("$.complianceOverview[0].pucVerificationStatus").value("USER_ENTERED"));
    }
}
