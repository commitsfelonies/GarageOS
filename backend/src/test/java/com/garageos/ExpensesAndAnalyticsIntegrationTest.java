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

import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ExpensesAndAnalyticsIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void computesDashboardAnalyticsTcoAndVehicleComparison() throws Exception {
        String email = "analytics-owner-" + UUID.randomUUID() + "@garageos.test";
        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", email,
                    "password", "AnalyticPass!2026",
                    "fullName", "Kabir Sharma"
                ))))
            .andExpect(status().isCreated())
            .andReturn();

        JsonNode regJson = objectMapper.readTree(regResult.getResponse().getContentAsString());
        String token = regJson.get("accessToken").asText();
        String accountId = regJson.get("user").get("accounts").get(0).get("id").asText();

        // Vehicle 1 (Car with purchasePrice)
        MvcResult carRes = mockMvc.perform(post("/api/v1/vehicles")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.ofEntries(
                    Map.entry("accountId", accountId),
                    Map.entry("vehicleType", "CAR"),
                    Map.entry("manufacturer", "Maruti"),
                    Map.entry("model", "Baleno"),
                    Map.entry("manufacturingYear", 2024),
                    Map.entry("fuelType", "PETROL"),
                    Map.entry("transmission", "MANUAL"),
                    Map.entry("registrationNumber", "MH02AA1111"),
                    Map.entry("currentOdometer", 1000),
                    Map.entry("purchasePrice", 850000.00)
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        String carId = objectMapper.readTree(carRes.getResponse().getContentAsString()).get("id").asText();

        // Vehicle 2 (Motorcycle)
        MvcResult bikeRes = mockMvc.perform(post("/api/v1/vehicles")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.ofEntries(
                    Map.entry("accountId", accountId),
                    Map.entry("vehicleType", "MOTORCYCLE"),
                    Map.entry("manufacturer", "Yamaha"),
                    Map.entry("model", "MT-15"),
                    Map.entry("manufacturingYear", 2024),
                    Map.entry("fuelType", "PETROL"),
                    Map.entry("transmission", "MANUAL"),
                    Map.entry("registrationNumber", "MH02BB2222"),
                    Map.entry("currentOdometer", 500)
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        String bikeId = objectMapper.readTree(bikeRes.getResponse().getContentAsString()).get("id").asText();

        // Log 2 fuel fills on Car (1000 -> 1400 km, 20 L => 20.0 km/L, total spend 3000 + 2000 = 5000)
        mockMvc.perform(post("/api/v1/vehicles/" + carId + "/fuel-logs")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "odometerReading", 1000,
                    "quantity", 30.0,
                    "unitPrice", 100.0,
                    "isFullTank", true,
                    "fueledAt", "2026-11-01T10:00:00Z"
                ))))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/vehicles/" + carId + "/fuel-logs")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "odometerReading", 1400,
                    "quantity", 20.0,
                    "unitPrice", 100.0,
                    "isFullTank", true,
                    "fueledAt", "2026-11-10T10:00:00Z"
                ))))
            .andExpect(status().isCreated());

        // Add manual TAX expense on Car (3000.00) -> operatingSpend = 8000, trackedDistance = 400 -> 20.00/km
        MvcResult taxRes = mockMvc.perform(post("/api/v1/vehicles/" + carId + "/expenses")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "category", "TAX",
                    "amount", 3000.00,
                    "incurredDate", "2026-11-12",
                    "title", "Green Tax & FASTag"
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.sourceType").value("MANUAL"))
            .andReturn();
        String taxExpenseId = objectMapper.readTree(taxRes.getResponse().getContentAsString()).get("id").asText();

        // Add maintenance expense on Bike (1500.00)
        mockMvc.perform(post("/api/v1/vehicles/" + bikeId + "/maintenance-records")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "category", "OIL_CHANGE",
                    "title", "First Service",
                    "serviceDate", "2026-11-14",
                    "odometerAtService", 750,
                    "totalCost", 1500.00
                ))))
            .andExpect(status().isCreated());

        // Verify Car TCO
        mockMvc.perform(get("/api/v1/analytics/vehicles/" + carId + "/tco")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.operatingSpend").value(8000.0))
            .andExpect(jsonPath("$.totalCostOfOwnership").value(858000.0))
            .andExpect(jsonPath("$.trackedDistance").value(400))
            .andExpect(jsonPath("$.operatingCostPerKm").value(20.0))
            .andExpect(jsonPath("$.averageEfficiency").value(20.0));

        // Verify Account Dashboard (total = 8000 + 1500 = 9500)
        mockMvc.perform(get("/api/v1/analytics/dashboard?accountId=" + accountId + "&period=monthly")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.activeVehiclesCount").value(2))
            .andExpect(jsonPath("$.totalOwnershipSpend").value(9500.0))
            .andExpect(jsonPath("$.spendByCategory.FUEL").value(5000.0))
            .andExpect(jsonPath("$.spendByCategory.TAX").value(3000.0))
            .andExpect(jsonPath("$.spendByCategory.MAINTENANCE").value(1500.0))
            .andExpect(jsonPath("$.vehicleComparison.length()").value(2));

        // Manual expense can be deleted, while synced FUEL_LOG expense cannot be directly deleted
        mockMvc.perform(delete("/api/v1/vehicles/" + carId + "/expenses/" + taxExpenseId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isNoContent());

        MvcResult expensesListRes = mockMvc.perform(get("/api/v1/vehicles/" + carId + "/expenses")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();
        String syncedFuelExpenseId = objectMapper.readTree(expensesListRes.getResponse().getContentAsString())
            .get(0).get("id").asText();

        mockMvc.perform(delete("/api/v1/vehicles/" + carId + "/expenses/" + syncedFuelExpenseId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isConflict());
    }

    @Test
    void recordsContextualExpenseCategoriesAndRejectsBlankCustomTitle() throws Exception {
        String email = "contextual-exp-" + UUID.randomUUID() + "@garageos.test";
        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", email,
                    "password", "ContextPass!2026",
                    "fullName", "Asha Nair"
                ))))
            .andExpect(status().isCreated())
            .andReturn();

        JsonNode regJson = objectMapper.readTree(regResult.getResponse().getContentAsString());
        String token = regJson.get("accessToken").asText();
        String accountId = regJson.get("user").get("accounts").get(0).get("id").asText();

        MvcResult carRes = mockMvc.perform(post("/api/v1/vehicles")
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
                    Map.entry("registrationNumber", "KA01CD4321"),
                    Map.entry("currentOdometer", 12000)
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        String vehicleId = objectMapper.readTree(carRes.getResponse().getContentAsString()).get("id").asText();

        // 1. Standalone FASTag Toll auto-builds title from subtype + metadata
        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/expenses")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "expenseSubtype", "FASTAG_TOLL",
                    "paymentMethod", "FASTAG",
                    "amount", 240.00,
                    "incurredDate", "2026-11-18",
                    "metadata", Map.of("tollPlaza", "Kherki Daula Toll")
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.category").value("TOLL"))
            .andExpect(jsonPath("$.expenseSubtype").value("FASTAG_TOLL"))
            .andExpect(jsonPath("$.paymentMethod").value("FASTAG"))
            .andExpect(jsonPath("$.title").value("FASTag / Toll Charges · Kherki Daula Toll"))
            .andExpect(jsonPath("$.metadata.tollPlaza").value("Kherki Daula Toll"));

        // 2. Standalone Towing, Washing, Parts, RSA, Fines categories persist cleanly
        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/expenses")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "expenseSubtype", "TOWING",
                    "paymentMethod", "UPI",
                    "amount", 1800.00,
                    "incurredDate", "2026-11-19",
                    "metadata", Map.of("providerName", "Crossroads RSA", "reason", "Alternator failure")
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.category").value("TOWING"))
            .andExpect(jsonPath("$.expenseSubtype").value("TOWING"));

        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/expenses")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "expenseSubtype", "WASHING_DETAILING",
                    "paymentMethod", "UPI",
                    "amount", 650.00,
                    "incurredDate", "2026-11-20",
                    "metadata", Map.of("serviceType", "Full Foam Wash")
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.category").value("WASHING"));

        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/expenses")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "expenseSubtype", "SPARE_PARTS",
                    "paymentMethod", "CARD",
                    "amount", 900.00,
                    "incurredDate", "2026-11-21",
                    "metadata", Map.of("itemDetails", "Wiper Blades")
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.category").value("PARTS"));

        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/expenses")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "expenseSubtype", "TRAFFIC_FINES",
                    "paymentMethod", "UPI",
                    "amount", 500.00,
                    "incurredDate", "2026-11-22",
                    "metadata", Map.of("violation", "Signal Jump Challan")
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.category").value("FINES"));

        // 3. Custom category requires custom title
        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/expenses")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "expenseSubtype", "CUSTOM",
                    "paymentMethod", "CASH",
                    "amount", 350.00,
                    "incurredDate", "2026-11-22"
                ))))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/expenses")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "expenseSubtype", "CUSTOM",
                    "paymentMethod", "CASH",
                    "amount", 350.00,
                    "incurredDate", "2026-11-22",
                    "title", "Key Fob Battery Replacement"
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.category").value("OTHER"))
            .andExpect(jsonPath("$.expenseSubtype").value("CUSTOM"))
            .andExpect(jsonPath("$.title").value("Key Fob Battery Replacement"));

        // 4. Synced module expenses populate expenseSubtype without creating duplicates
        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/fuel-logs")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "odometerReading", 12350,
                    "quantity", 25.0,
                    "unitPrice", 100.0,
                    "isFullTank", true,
                    "fueledAt", "2026-11-23T10:00:00Z"
                ))))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/maintenance-records")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "category", "OIL_CHANGE",
                    "title", "Synthetic Oil Top-up",
                    "serviceDate", "2026-11-24",
                    "odometerAtService", 12400,
                    "totalCost", 2200.00
                ))))
            .andExpect(status().isCreated());

        // 6 manual + 2 synced = 8 ledger rows total (no duplicates)
        mockMvc.perform(get("/api/v1/vehicles/" + vehicleId + "/expenses")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(8))
            .andExpect(jsonPath("$[0].expenseSubtype").value("OIL_LUBRICANTS"))
            .andExpect(jsonPath("$[1].expenseSubtype").value("FUEL"));

        mockMvc.perform(get("/api/v1/analytics/dashboard?accountId=" + accountId + "&period=monthly")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.spendByCategory.TOLL").value(240.0))
            .andExpect(jsonPath("$.spendByCategory.TOWING").value(1800.0))
            .andExpect(jsonPath("$.spendByCategory.WASHING").value(650.0))
            .andExpect(jsonPath("$.spendByCategory.PARTS").value(900.0))
            .andExpect(jsonPath("$.spendByCategory.FINES").value(500.0))
            .andExpect(jsonPath("$.spendByCategory.OTHER").value(350.0))
            .andExpect(jsonPath("$.spendByCategory.FUEL").value(2500.0))
            .andExpect(jsonPath("$.spendByCategory.MAINTENANCE").value(2200.0));
    }
}
