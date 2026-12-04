package com.garageos;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class PhaseBIntelligenceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void deliversHealthScoreDepreciationFuelAnomaliesPredictiveEtaForecastsAndTrips()
        throws Exception {
        String email = "phaseb-owner-" + UUID.randomUUID() + "@garageos.test";
        MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", email,
                    "password", "PhaseBPass!2026",
                    "fullName", "Aarav Mehta"
                ))))
            .andExpect(status().isCreated())
            .andReturn();

        JsonNode regJson = objectMapper.readTree(regRes.getResponse().getContentAsString());
        String token = regJson.get("accessToken").asText();
        String accountId = regJson.get("user").get("accounts").get(0).get("id").asText();

        // 1. Create vehicle with purchasePrice and purchaseDate for depreciation analytics
        MvcResult vehicleRes = mockMvc.perform(post("/api/v1/vehicles")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.ofEntries(
                    Map.entry("accountId", accountId),
                    Map.entry("vehicleType", "CAR"),
                    Map.entry("manufacturer", "Hyundai"),
                    Map.entry("model", "Creta"),
                    Map.entry("manufacturingYear", 2024),
                    Map.entry("fuelType", "PETROL"),
                    Map.entry("transmission", "AUTOMATIC"),
                    Map.entry("registrationNumber", "KA03MB9021"),
                    Map.entry("currentOdometer", 10000),
                    Map.entry("purchaseDate", LocalDate.now().minusYears(1).toString()),
                    Map.entry("purchasePrice", 1500000.00)
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        String vehicleId = objectMapper.readTree(vehicleRes.getResponse().getContentAsString()).get("id").asText();

        // 2. Valuations: reject unverified VERIFIED_MARKET spoofing; accept USER_ESTIMATED and compute depreciation
        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/valuations")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "estimatedValue", 1250000.00,
                    "valuationSource", "VERIFIED_MARKET"
                ))))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/valuations")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "estimatedValue", 1200000.00,
                    "valuationSource", "USER_ESTIMATED",
                    "valuationDate", LocalDate.now().toString(),
                    "notes", "Annual resale estimate"
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.valuationSource").value("USER_ESTIMATED"));

        mockMvc.perform(get("/api/v1/vehicles/" + vehicleId + "/valuations")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalDepreciation").value(300000.0))
            .andExpect(jsonPath("$.depreciationPercent").value(20.0))
            .andExpect(jsonPath("$.latestRecordedValuation.estimatedValue").value(1200000.0));

        // 3. Odometer velocity across >= 7 days for predictive maintenance ETA
        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/odometer-logs")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "readingValue", 10600,
                    "recordedAt", Instant.now().minus(30, ChronoUnit.DAYS).toString()
                ))))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/odometer-logs")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "readingValue", 11800,
                    "recordedAt", Instant.now().plusSeconds(1).toString()
                ))))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/reminders")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "title", "Synthetic Oil Service",
                    "reminderType", "MAINTENANCE",
                    "triggerMode", "ODOMETER",
                    "dueOdometer", 16000
                ))))
            .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/vehicles/" + vehicleId + "/reminders")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].estimatedDailyKm").isNumber())
            .andExpect(jsonPath("$[0].predictedDueDateByUsage").isNotEmpty());

        // 4. Fuel economy monthly/yearly stats + efficiency anomaly detection
        long[] odoReadings = {12000, 12500, 13000, 13500, 13700};
        double[] quantities = {30.0, 25.0, 25.0, 25.0, 25.0}; // baseline ~20 km/L, last is 8 km/L
        for (int i = 0; i < odoReadings.length; i++) {
            mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/fuel-logs")
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of(
                        "odometerReading", odoReadings[i],
                        "quantity", quantities[i],
                        "totalAmount", quantities[i] * 100.0,
                        "isFullTank", true,
                        "fueledAt", Instant.now().minus(1, ChronoUnit.DAYS).plus(i, ChronoUnit.HOURS).toString()
                    ))))
                .andExpect(status().isCreated());
        }

        mockMvc.perform(get("/api/v1/vehicles/" + vehicleId + "/fuel-logs/trends")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.monthlyStats").isNotEmpty())
            .andExpect(jsonPath("$.yearlyStats").isNotEmpty())
            .andExpect(jsonPath("$.anomalies").isNotEmpty());

        // 5. Trip logging: updates odometer, records conditional single TRIP_LOG expense without duplicating fuelCost
        MvcResult tripRes = mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/trips")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.ofEntries(
                    Map.entry("purpose", "HIGHWAY_TOUR"),
                    Map.entry("origin", "Bengaluru"),
                    Map.entry("destination", "Mysuru"),
                    Map.entry("tripDate", LocalDate.now().toString()),
                    Map.entry("startOdometer", 13700),
                    Map.entry("endOdometer", 13850),
                    Map.entry("fuelCost", 950.00),
                    Map.entry("otherTripExpense", 320.00),
                    Map.entry("recordOtherExpenseInLedger", true),
                    Map.entry("notes", "Expressway toll")
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.distanceKm").value(150))
            .andReturn();
        String tripId = objectMapper.readTree(tripRes.getResponse().getContentAsString()).get("id").asText();

        MvcResult ledgerBeforeDelete = mockMvc.perform(get("/api/v1/vehicles/" + vehicleId + "/expenses")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode ledgerItems = objectMapper.readTree(ledgerBeforeDelete.getResponse().getContentAsString());
        long tripLogRows = 0;
        for (JsonNode item : ledgerItems) {
            if ("TRIP_LOG".equals(item.get("sourceType").asText())) {
                tripLogRows++;
                assertThat(item.get("amount").asDouble()).isEqualTo(320.0);
            }
        }
        assertThat(tripLogRows).isEqualTo(1);

        // 6. Health Score separates Administrative Compliance vs Mechanical Condition
        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/insurance-policies")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "insurerName", "ICICI Lombard",
                    "policyNumber", "POL-B-1001",
                    "policyType", "COMPREHENSIVE",
                    "startDate", LocalDate.now().minusMonths(1).toString(),
                    "expiryDate", LocalDate.now().plusMonths(11).toString(),
                    "premiumAmount", 18000.00
                ))))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/puc-certificates")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "certificateNumber", "PUC-B-2002",
                    "issueDate", LocalDate.now().minusDays(10).toString(),
                    "expiryDate", LocalDate.now().plusMonths(6).toString(),
                    "emissionResult", "PASS",
                    "testCost", 150.00
                ))))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/component-health")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "componentType", "BRAKE_PADS",
                    "conditionStatus", "CRITICAL",
                    "brandModel", "Brembo"
                ))))
            .andExpect(status().isCreated());

        MvcResult healthRes = mockMvc.perform(get("/api/v1/analytics/vehicles/" + vehicleId + "/health-score")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.overallScore").isNumber())
            .andExpect(jsonPath("$.complianceScore").isNumber())
            .andExpect(jsonPath("$.mechanicalScore").isNumber())
            .andExpect(jsonPath("$.disclaimer").isNotEmpty())
            .andExpect(jsonPath("$.factors").isNotEmpty())
            .andReturn();
        JsonNode healthJson = objectMapper.readTree(healthRes.getResponse().getContentAsString());
        assertThat(healthJson.get("complianceScore").asInt())
            .isGreaterThan(healthJson.get("mechanicalScore").asInt());

        // 7. TCO forecast & period cost/km + Dashboard fleet utilisation
        mockMvc.perform(get("/api/v1/analytics/vehicles/" + vehicleId + "/tco")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.expenseForecast.isEstimate").value(true))
            .andExpect(jsonPath("$.expenseForecast.disclaimer").isNotEmpty())
            .andExpect(jsonPath("$.periodCostPerKm").isNotEmpty());

        mockMvc.perform(get("/api/v1/analytics/dashboard?accountId=" + accountId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalTripsLogged").value(1))
            .andExpect(jsonPath("$.vehicleComparison[0].tripsLoggedCount").value(1))
            .andExpect(jsonPath("$.vehicleComparison[0].tripDistanceKm").value(150))
            .andExpect(jsonPath("$.vehicleComparison[0].fuelAnomaliesCount").value(1))
            .andExpect(jsonPath("$.vehicleComparison[0].healthScore").isNumber());

        // Delete trip and verify TRIP_LOG ledger row cleans up
        mockMvc.perform(delete("/api/v1/vehicles/" + vehicleId + "/trips/" + tripId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isNoContent());

        MvcResult ledgerAfterDelete = mockMvc.perform(get("/api/v1/vehicles/" + vehicleId + "/expenses")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();
        for (JsonNode item : objectMapper.readTree(ledgerAfterDelete.getResponse().getContentAsString())) {
            assertThat(item.get("sourceType").asText()).isNotEqualTo("TRIP_LOG");
        }
    }
}
