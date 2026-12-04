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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class MaintenanceIntegrationTest {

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
    void recordsMaintenanceSyncsOdometerAndExpensesAndTracksComponentHealth() throws Exception {
        String email = "maint-owner-" + UUID.randomUUID() + "@garageos.test";
        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", email,
                    "password", "MaintPass!2026",
                    "fullName", "Meera Nair"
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
                    Map.entry("vehicleType", "SUV"),
                    Map.entry("manufacturer", "Mahindra"),
                    Map.entry("model", "XUV700"),
                    Map.entry("manufacturingYear", 2024),
                    Map.entry("fuelType", "DIESEL"),
                    Map.entry("transmission", "AUTOMATIC"),
                    Map.entry("registrationNumber", "KA03MN4321"),
                    Map.entry("currentOdometer", 12000)
                ))))
            .andExpect(status().isCreated())
            .andReturn();

        String vehicleId = objectMapper.readTree(vehicleRes.getResponse().getContentAsString())
            .get("id").asText();

        // 1. Create maintenance record -> syncs odometer + expense_entries
        MvcResult createMaintRes = mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/maintenance-records")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.ofEntries(
                    Map.entry("category", "GENERAL_SERVICE"),
                    Map.entry("title", "20,000 km Periodic Service"),
                    Map.entry("serviceDate", "2026-11-15"),
                    Map.entry("odometerAtService", 12450),
                    Map.entry("providerName", "Sireesh Auto"),
                    Map.entry("providerLocation", "Bengaluru"),
                    Map.entry("totalCost", 6450.00)
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.providerName").value("Sireesh Auto"))
            .andReturn();

        String recordId = objectMapper.readTree(createMaintRes.getResponse().getContentAsString())
            .get("id").asText();

        mockMvc.perform(get("/api/v1/vehicles/" + vehicleId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currentOdometer").value(12450));

        String expenseCategory = jdbcTemplate.queryForObject(
            "SELECT category FROM expense_entries WHERE source_type = 'MAINTENANCE_RECORD' AND source_ref_id = ?::uuid",
            String.class,
            recordId
        );
        assertThat(expenseCategory).isEqualTo("MAINTENANCE");

        // 2. Update to REPAIR -> expense_entries updates to REPAIR
        mockMvc.perform(patch("/api/v1/vehicles/" + vehicleId + "/maintenance-records/" + recordId)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.ofEntries(
                    Map.entry("category", "REPAIR"),
                    Map.entry("title", "Alternator Belt Replacement"),
                    Map.entry("serviceDate", "2026-11-15"),
                    Map.entry("odometerAtService", 12450),
                    Map.entry("totalCost", 8200.00)
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.category").value("REPAIR"));

        String updatedCategory = jdbcTemplate.queryForObject(
            "SELECT category FROM expense_entries WHERE source_type = 'MAINTENANCE_RECORD' AND source_ref_id = ?::uuid",
            String.class,
            recordId
        );
        assertThat(updatedCategory).isEqualTo("REPAIR");

        // 3. Track component health (Battery)
        MvcResult compRes = mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/component-health")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "componentType", "BATTERY",
                    "brandModel", "Amaron Flo",
                    "conditionStatus", "GOOD",
                    "installedOdometer", 12000
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.conditionStatus").value("GOOD"))
            .andReturn();

        String compId = objectMapper.readTree(compRes.getResponse().getContentAsString())
            .get("id").asText();

        mockMvc.perform(patch("/api/v1/vehicles/" + vehicleId + "/component-health/" + compId)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "componentType", "BATTERY",
                    "brandModel", "Amaron Flo",
                    "conditionStatus", "MONITOR"
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.conditionStatus").value("MONITOR"));

        // 4. Delete service record -> removes synced expense entry
        mockMvc.perform(delete("/api/v1/vehicles/" + vehicleId + "/maintenance-records/" + recordId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isNoContent());

        Integer remaining = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM expense_entries WHERE source_type = 'MAINTENANCE_RECORD' AND source_ref_id = ?::uuid",
            Integer.class,
            recordId
        );
        assertThat(remaining).isZero();
    }
}
