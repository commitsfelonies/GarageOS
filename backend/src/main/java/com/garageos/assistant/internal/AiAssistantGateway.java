package com.garageos.assistant.internal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
class AiAssistantGateway {

    private static final Logger log = LoggerFactory.getLogger(AiAssistantGateway.class);

    private final String apiUrl;
    private final String apiKey;
    private final String model;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    AiAssistantGateway(
        @Value("${garageos.assistant.api-url:}") String apiUrl,
        @Value("${garageos.assistant.api-key:}") String apiKey,
        @Value("${garageos.assistant.model:gpt-4o-mini}") String model,
        ObjectMapper objectMapper
    ) {
        this.apiUrl = apiUrl != null ? apiUrl.trim() : "";
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.model = model != null && !model.isBlank() ? model.trim() : "gpt-4o-mini";
        this.objectMapper = objectMapper;

        SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(Duration.ofSeconds(4));
        rf.setReadTimeout(Duration.ofSeconds(12));
        this.restClient = RestClient.builder().requestFactory(rf).build();
    }

    boolean isConfigured() {
        return !apiUrl.isEmpty() && !apiKey.isEmpty();
    }

    Optional<String> consultExternalLlm(String anonymizedContext, String symptomQuery) {
        if (!isConfigured()) {
            return Optional.empty();
        }
        try {
            String systemPrompt = """
                You are GarageOS Maintenance Assistant.
                Provide cautious, structured vehicle maintenance guidance using ONLY possible causes and inspection checks.
                NEVER state a confirmed diagnosis, NEVER ignore safety-critical symptoms (brakes, overheating, misfire),
                and keep output concise (max 150 words).
                """;
            String userPrompt = "Anonymized Vehicle Context:\n" + anonymizedContext + "\n\nOwner Symptom:\n" + symptomQuery;

            Map<String, Object> body = Map.of(
                "model", model,
                "messages", List.of(
                    Map.of("role", "system", "content", systemPrompt),
                    Map.of("role", "user", "content", userPrompt)
                ),
                "temperature", 0.2
            );

            String raw = restClient.post()
                .uri(apiUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + apiKey)
                .body(body)
                .retrieve()
                .body(String.class);

            if (raw == null || raw.isBlank()) {
                return Optional.empty();
            }
            JsonNode root = objectMapper.readTree(raw);
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            return content.isTextual() && !content.asText().isBlank()
                ? Optional.of(content.asText().trim())
                : Optional.empty();
        } catch (Exception ex) {
            log.warn("Configured AI assistant gateway call failed, falling back to heuristic engine: {}", ex.getMessage());
            return Optional.empty();
        }
    }
}
