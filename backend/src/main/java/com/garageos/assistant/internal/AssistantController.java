package com.garageos.assistant.internal;

import com.garageos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/vehicles/{vehicleId}/assistant")
class AssistantController {

    private final AssistantService assistantService;

    AssistantController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @GetMapping("/history")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    List<AssistantService.ConsultationResponse> history(@PathVariable UUID vehicleId) {
        return assistantService.listHistory(vehicleId);
    }

    @PostMapping("/consult")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    ResponseEntity<AssistantService.ConsultationResponse> consult(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody ConsultRequest request
    ) {
        AssistantService.ConsultationResponse response = assistantService.consult(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            request.symptomQuery()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    record ConsultRequest(
        @NotBlank @Size(max = 1500) String symptomQuery
    ) {
    }
}
