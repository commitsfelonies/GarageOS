package com.garageos.compliance.internal;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/compliance")
class ComplianceDirectoryController {

    private final ComplianceDirectoryService directoryService;

    ComplianceDirectoryController(ComplianceDirectoryService directoryService) {
        this.directoryService = directoryService;
    }

    @GetMapping("/insurers")
    List<ComplianceDirectoryService.InsuranceProviderDto> listInsurers(
        @RequestParam(required = false) String q
    ) {
        return directoryService.listActiveInsurers(q);
    }
}
