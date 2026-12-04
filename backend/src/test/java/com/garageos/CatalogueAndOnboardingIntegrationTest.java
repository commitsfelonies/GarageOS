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

import java.util.List;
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
class CatalogueAndOnboardingIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void supportsLocalRtoPrefixLookupSeeded19OemCataloguePrioritizedGlbAssetsAndMissingModelTracking()
        throws Exception {
        // 1. Public local Indian registration validation & State/RTO prefix lookup (zero external VAHAN/gov calls)
        mockMvc.perform(get("/api/v1/catalogue/rto-prefix").param("registration", "mh 12 ab 1234"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.validFormat").value(true))
            .andExpect(jsonPath("$.normalizedRegistration").value("MH12AB1234"))
            .andExpect(jsonPath("$.stateName").value("Maharashtra"))
            .andExpect(jsonPath("$.rtoOffice").value("Pune RTO"));

        mockMvc.perform(get("/api/v1/catalogue/rto-prefix").param("registration", "24BH1234AA"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.validFormat").value(true))
            .andExpect(jsonPath("$.bhSeries").value(true));

        // 2. Register user & obtain token
        MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", "cat-" + UUID.randomUUID() + "@garageos.test",
                    "password", "CataloguePass!2026",
                    "fullName", "Ananya Sharma"
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode regJson = objectMapper.readTree(regRes.getResponse().getContentAsString());
        String token = regJson.get("accessToken").asText();
        String accountId = regJson.get("user").get("accounts").get(0).get("id").asText();

        // 3. Verify 19 OEM coverage & searchability
        MvcResult mfgRes = mockMvc.perform(get("/api/v1/catalogue/manufacturers")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();
        List<?> manufacturers = objectMapper.readValue(mfgRes.getResponse().getContentAsString(), List.class);
        assertThat(manufacturers.size()).isGreaterThanOrEqualTo(19);

        MvcResult nexonSearch = mockMvc.perform(get("/api/v1/catalogue/models")
                .header("Authorization", "Bearer " + token)
                .param("query", "Nexon"))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode nexonList = objectMapper.readTree(nexonSearch.getResponse().getContentAsString());
        assertThat(nexonList).isNotEmpty();
        String nexonModelId = nexonList.get(0).get("id").asText();

        // 4. Create vehicle linked to catalogue model (before GLB exists -> MISSING fallback)
        MvcResult createVehRes = mockMvc.perform(post("/api/v1/vehicles")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.ofEntries(
                    Map.entry("accountId", accountId),
                    Map.entry("vehicleType", "SUV"),
                    Map.entry("manufacturer", "Tata Motors"),
                    Map.entry("model", "Nexon"),
                    Map.entry("variant", "Fearless+ S"),
                    Map.entry("manufacturingYear", 2024),
                    Map.entry("fuelType", "PETROL"),
                    Map.entry("transmission", "DCT"),
                    Map.entry("registrationNumber", "MH12AB1234"),
                    Map.entry("currentOdometer", 1200),
                    Map.entry("catalogueModelId", nexonModelId),
                    Map.entry("exteriorColor", "Fearless Purple")
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.rtoState").value("Maharashtra"))
            .andExpect(jsonPath("$.rtoOffice").value("Pune RTO"))
            .andExpect(jsonPath("$.bodyStyle").value("SUV"))
            .andExpect(jsonPath("$.assetAvailabilityStatus").value("MISSING"))
            .andReturn();
        String vehicleId = objectMapper.readTree(createVehRes.getResponse().getContentAsString()).get("id").asText();

        // 5. Register licensed EXACT_MODEL GLB asset & verify vehicle automatically prioritizes it
        mockMvc.perform(post("/api/v1/catalogue/assets")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "catalogueModelId", nexonModelId,
                    "assetLocation", "https://cdn.garageos.local/3d/tata-nexon-2023.glb",
                    "fileFormat", "GLB",
                    "compressionCodec", "DRACO",
                    "licenseType", "COMMERCIAL_OEM_LICENSE",
                    "availabilityStatus", "EXACT_MODEL",
                    "qualityStatus", "PRODUCTION_READY"
                ))))
            .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/vehicles/" + vehicleId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.assetAvailabilityStatus").value("EXACT_MODEL"))
            .andExpect(jsonPath("$.assetLocation").value("https://cdn.garageos.local/3d/tata-nexon-2023.glb"));

        // 6. Track missing model request count cleanly
        mockMvc.perform(post("/api/v1/catalogue/missing-models")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "manufacturer", "Mahindra",
                    "model", "BE 6e",
                    "generation", "2025",
                    "bodyStyle", "SUV"
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.requestCount").value(1));

        mockMvc.perform(post("/api/v1/catalogue/missing-models")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "manufacturer", "Mahindra",
                    "model", "BE 6e",
                    "generation", "2025",
                    "bodyStyle", "SUV"
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.requestCount").value(2));
    }
}
