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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class FuelIntegrationTest {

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
    void logsFuelComputesEfficiencyUpdatesOdometerAndSyncsExpenseLedger() throws Exception {
        String email = "fuel-owner-" + UUID.randomUUID() + "@garageos.test";
        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", email,
                    "password", "FuelPass!2026",
                    "fullName", "Rohan Kulkarni"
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
                    Map.entry("manufacturer", "Tata"),
                    Map.entry("model", "Nexon"),
                    Map.entry("manufacturingYear", 2024),
                    Map.entry("fuelType", "PETROL"),
                    Map.entry("transmission", "MANUAL"),
                    Map.entry("registrationNumber", "MH14CD5678"),
                    Map.entry("currentOdometer", 5000)
                ))))
            .andExpect(status().isCreated())
            .andReturn();

        String vehicleId = objectMapper.readTree(vehicleRes.getResponse().getContentAsString())
            .get("id").asText();

        // 1. Baseline full tank at 5,000 km
        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/fuel-logs")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "odometerReading", 5000,
                    "quantity", 30.0,
                    "unitPrice", 100.0,
                    "isFullTank", true,
                    "stationName", "IndianOil",
                    "fueledAt", "2026-11-01T08:00:00Z"
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.totalAmount").value(3000.0))
            .andExpect(jsonPath("$.calculatedEfficiency").isEmpty());

        // 2. Partial fill at 5,200 km (10 L)
        MvcResult partialRes = mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/fuel-logs")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "odometerReading", 5200,
                    "quantity", 10.0,
                    "totalAmount", 1050.0,
                    "isFullTank", false,
                    "stationName", "Shell",
                    "fueledAt", "2026-11-05T08:00:00Z"
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.unitPrice").value(105.0))
            .andExpect(jsonPath("$.calculatedEfficiency").isEmpty())
            .andReturn();

        String partialLogId = objectMapper.readTree(partialRes.getResponse().getContentAsString())
            .get("id").asText();

        // 3. Second full tank at 5,600 km (30 L -> total 40 L over 600 km => 15.0 km/L)
        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/fuel-logs")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "odometerReading", 5600,
                    "quantity", 30.0,
                    "unitPrice", 100.0,
                    "isFullTank", true,
                    "stationName", "BPCL",
                    "fueledAt", "2026-11-10T08:00:00Z"
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.calculatedEfficiency").value(15.0));

        // Verify vehicle currentOdometer synced to 5,600 km
        mockMvc.perform(get("/api/v1/vehicles/" + vehicleId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currentOdometer").value(5600));

        // Verify trends endpoint
        mockMvc.perform(get("/api/v1/vehicles/" + vehicleId + "/fuel-logs/trends")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalFuelSpend").value(7050.0))
            .andExpect(jsonPath("$.averageEfficiency").value(15.0))
            .andExpect(jsonPath("$.logCount").value(3));

        // Verify unified expense_entries ledger has 3 synced FUEL entries
        Integer syncedCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM expense_entries WHERE vehicle_id = ?::uuid AND source_type = 'FUEL_LOG'",
            Integer.class,
            vehicleId
        );
        assertThat(syncedCount).isEqualTo(3);

        // Delete the partial fill -> efficiency should recalculate cleanly (600 km / 30 L = 20.0 km/L)
        // and expense_entries should drop to 2 rows
        mockMvc.perform(delete("/api/v1/vehicles/" + vehicleId + "/fuel-logs/" + partialLogId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/vehicles/" + vehicleId + "/fuel-logs/trends")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.averageEfficiency").value(20.0))
            .andExpect(jsonPath("$.logCount").value(2));

        Integer remainingExpenses = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM expense_entries WHERE vehicle_id = ?::uuid AND source_type = 'FUEL_LOG'",
            Integer.class,
            vehicleId
        );
        assertThat(remainingExpenses).isEqualTo(2);
    }
}
