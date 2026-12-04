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

import java.time.LocalDate;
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
class PhaseCHardeningIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void enforcesConsentDeduplicatedFastagImportRolePiiMaskingReportExportsAndAccountDeletion()
        throws Exception {
        String ownerEmail = "phasec-owner-" + UUID.randomUUID() + "@garageos.test";
        JsonNode owner = register(ownerEmail, "PhaseCPass!2026", "Vikram Nair");
        String ownerToken = owner.get("accessToken").asText();
        String accountId = owner.get("user").get("accounts").get(0).get("id").asText();

        String viewerEmail = "phasec-viewer-" + UUID.randomUUID() + "@garageos.test";
        JsonNode viewer = register(viewerEmail, "PhaseCPass!2026", "Read Viewer");
        String viewerToken = viewer.get("accessToken").asText();

        mockMvc.perform(post("/api/v1/accounts/" + accountId + "/members")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", viewerEmail,
                    "role", "VIEWER"
                ))))
            .andExpect(status().isOk());

        // 1. Vehicle with sensitive VIN + Insurance policy number
        MvcResult vRes = mockMvc.perform(post("/api/v1/vehicles")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.ofEntries(
                    Map.entry("accountId", accountId),
                    Map.entry("vehicleType", "CAR"),
                    Map.entry("manufacturer", "Tata"),
                    Map.entry("model", "Nexon"),
                    Map.entry("manufacturingYear", 2025),
                    Map.entry("fuelType", "PETROL"),
                    Map.entry("transmission", "AUTOMATIC"),
                    Map.entry("registrationNumber", "MH12CD4567"),
                    Map.entry("vin", "MAT627001R1239876"),
                    Map.entry("currentOdometer", 5000)
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        String vehicleId = objectMapper.readTree(vRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/insurance-policies")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "insurerName", "HDFC ERGO",
                    "policyNumber", "HDFC2026998811",
                    "policyType", "COMPREHENSIVE",
                    "startDate", LocalDate.now().minusMonths(1).toString(),
                    "expiryDate", LocalDate.now().plusMonths(11).toString(),
                    "premiumAmount", 14500.00
                ))))
            .andExpect(status().isCreated());

        // 2. Role-based PII masking: OWNER sees full VIN/policyNumber; VIEWER sees masked strings
        mockMvc.perform(get("/api/v1/vehicles/" + vehicleId)
                .header("Authorization", "Bearer " + ownerToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.vin").value("MAT627001R1239876"));

        mockMvc.perform(get("/api/v1/vehicles/" + vehicleId)
                .header("Authorization", "Bearer " + viewerToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.vin").value("MA***9876"));

        mockMvc.perform(get("/api/v1/vehicles/" + vehicleId + "/insurance-policies")
                .header("Authorization", "Bearer " + viewerToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].policyNumber").value("HD***8811"));

        // 3. FASTag CSV import: requires DPDP consent and deduplicates on external_txn_id
        String csv = "transaction_id,date,plaza,amount\n"
            + "FTG-9001,2026-12-01,Khed Shivapur Plaza,110.00\n"
            + "FTG-9002,2026-12-02,Khalapur Toll Plaza,240.00\n";

        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/expenses/import-fastag")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "csvContent", csv,
                    "sourceName", "ICICI FASTag",
                    "consentGranted", false
                ))))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/expenses/import-fastag")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "csvContent", csv,
                    "sourceName", "ICICI FASTag",
                    "consentGranted", true
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.importedCount").value(2))
            .andExpect(jsonPath("$.skippedDuplicatesCount").value(0))
            .andExpect(jsonPath("$.importedItems[0].provenance").value("IMPORTED"));

        // Re-importing the exact CSV skips both rows as duplicates
        mockMvc.perform(post("/api/v1/vehicles/" + vehicleId + "/expenses/import-fastag")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "csvContent", csv,
                    "sourceName", "ICICI FASTag",
                    "consentGranted", true
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.importedCount").value(0))
            .andExpect(jsonPath("$.skippedDuplicatesCount").value(2));

        // 4. Excel (.xlsx), PDF (.pdf), and Data Portability Archive (.zip)
        byte[] xlsxBytes = mockMvc.perform(get("/api/v1/analytics/fleet/" + accountId + "/expenses.xlsx")
                .header("Authorization", "Bearer " + ownerToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsByteArray();
        assertThat(xlsxBytes.length).isGreaterThan(500);
        assertThat(xlsxBytes[0]).isEqualTo((byte) 'P');
        assertThat(xlsxBytes[1]).isEqualTo((byte) 'K');

        byte[] pdfBytes = mockMvc.perform(get("/api/v1/analytics/fleet/" + accountId + "/report.pdf")
                .header("Authorization", "Bearer " + ownerToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdfBytes, 0, 5)).isEqualTo("%PDF-");

        // VIEWER cannot export full account portability archive
        mockMvc.perform(get("/api/v1/analytics/accounts/" + accountId + "/export.zip")
                .header("Authorization", "Bearer " + viewerToken))
            .andExpect(status().isForbidden());

        byte[] zipBytes = mockMvc.perform(get("/api/v1/analytics/accounts/" + accountId + "/export.zip")
                .header("Authorization", "Bearer " + ownerToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsByteArray();
        assertThat(zipBytes[0]).isEqualTo((byte) 'P');
        assertThat(zipBytes[1]).isEqualTo((byte) 'K');

        // 6. Account Erasure blocks sole owner of shared multi-member account, then deletes solo viewer cleanly
        mockMvc.perform(delete("/api/v1/auth/me")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("password", "PhaseCPass!2026"))))
            .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/v1/auth/me")
                .header("Authorization", "Bearer " + viewerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("password", "PhaseCPass!2026"))))
            .andExpect(status().isNoContent());

        // After viewer deletion, owner's account is solo and can also be erased cleanly
        mockMvc.perform(delete("/api/v1/auth/me")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("password", "PhaseCPass!2026"))))
            .andExpect(status().isNoContent());
    }

    private JsonNode register(String email, String password, String fullName) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", email,
                    "password", password,
                    "fullName", fullName
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString());
    }
}
