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

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class PhaseDObdAssistantAndPortabilityTest {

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
    void deliversObdDtcDecoderAiAssistantValuationBreakdownDistributedRateLimitAndCompleteZipExport()
        throws Exception {
        String email = "phased-owner-" + UUID.randomUUID() + "@garageos.test";
        MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", email,
                    "password", "PhaseDPass!2026",
                    "fullName", "Rohan Kulkarni"
                ))))
            .andExpect(status().isCreated())
            .andReturn();

        JsonNode regJson = objectMapper.readTree(regRes.getResponse().getContentAsString());
        String token = regJson.get("accessToken").asText();
        String accountId = regJson.get("user").get("accounts").get(0).get("id").asText();

        // Distributed JDBC rate limiter populated PostgreSQL rate_limit_buckets
        Integer bucketRows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM rate_limit_buckets", Integer.class);
        assertThat(bucketRows).isNotNull().isGreaterThan(0);

        // 1. Create vehicle with purchase price/date for Valuation Heuristic breakdown
        MvcResult vRes = mockMvc.perform(post("/api/v1/vehicles")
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
                    Map.entry("registrationNumber", "KA01XZ8899"),
                    Map.entry("currentOdometer", 42000),
                    Map.entry("purchaseDate", LocalDate.now().minusYears(3).toString()),
                    Map.entry("purchasePrice", 1400000.00)
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        String vehicleId = objectMapper.readTree(vRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/api/v1/vehicles/" + vehicleId + "/valuations")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.heuristicEstimatedValue").isNumber())
            .andExpect(jsonPath("$.heuristicRangeMin").isNumber())
            .andExpect(jsonPath("$.heuristicRangeMax").isNumber())
            .andExpect(jsonPath("$.heuristicBreakdown.ageYears").value(3))
            .andExpect(jsonPath("$.heuristicBreakdown.methodology").isNotEmpty());

        // 2. OBD-II DTC lookup & scan ingestion (syncs higher odometer too)
        mockMvc.perform(get("/api/v1/obd/dtc-lookup?code=P0420")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("P0420"))
            .andExpect(jsonPath("$.subsystem").value("Emissions / Exhaust"));

        MvcResult obdRes = mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/obd-telemetry")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "sourceAdapter", "ELM327_BLE",
                    "rpm", 820,
                    "coolantTempC", 92,
                    "batteryVoltage", 11.8,
                    "odometerKm", 42150,
                    "dtcCodes", List.of("P0300", "P0562"),
                    "notes", "Cold start vibration scan"
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.decodedDtcs[0].code").value("P0300"))
            .andReturn();
        String snapshotId = objectMapper.readTree(obdRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/api/v1/vehicles/" + vehicleId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currentOdometer").value(42150));

        // 3. AI Maintenance Assistant combines symptoms + OBD DTCs + low battery with PII stripping & disclaimer
        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/assistant/consult")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "symptomQuery", "Engine vibrates at idle and check engine light flashed"
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.urgency").value("URGENT"))
            .andExpect(jsonPath("$.providerMode").value("RULE_BASED_HEURISTIC"))
            .andExpect(jsonPath("$.piiStripped").value(true))
            .andExpect(jsonPath("$.disclaimer").isNotEmpty())
            .andExpect(jsonPath("$.possibleCauses").isNotEmpty())
            .andExpect(jsonPath("$.recommendedChecks").isNotEmpty());

        mockMvc.perform(get("/api/v1/vehicles/" + vehicleId + "/assistant/history")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].urgency").value("URGENT"));

        // 4. Complete Data Portability ZIP contains all 13 domain artifacts
        byte[] zipBytes = mockMvc.perform(get("/api/v1/analytics/accounts/" + accountId + "/export.zip")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsByteArray();

        Set<String> entryNames = new HashSet<>();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                entryNames.add(entry.getName());
            }
        }
        assertThat(entryNames).containsExactlyInAnyOrder(
            "manifest.json",
            "dashboard_summary.json",
            "vehicles.json",
            "expenses.json",
            "expenses.csv",
            "fuel_logs.json",
            "maintenance_records.json",
            "trips.json",
            "reminders.json",
            "compliance_records.json",
            "obd_telemetry.json",
            "consent_grants.json",
            "audit_logs.json"
        );

        mockMvc.perform(delete("/api/v1/vehicles/" + vehicleId + "/obd-telemetry/" + snapshotId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isNoContent());
    }
}
