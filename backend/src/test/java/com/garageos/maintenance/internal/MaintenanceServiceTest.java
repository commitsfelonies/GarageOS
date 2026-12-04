package com.garageos.maintenance.internal;

import com.garageos.documents.DocumentAccessApi;
import com.garageos.garage.VehicleAccessApi;
import com.garageos.maintenance.MaintenanceCategory;
import com.garageos.shared.web.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MaintenanceServiceTest {

    @Mock
    private MaintenanceRecordRepository maintenanceRepository;

    @Mock
    private ComponentHealthRepository componentHealthRepository;

    @Mock
    private VehicleAccessApi vehicleAccessApi;

    @Mock
    private DocumentAccessApi documentAccessApi;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private MaintenanceService maintenanceService;

    @Test
    void rejectsInvoiceDocumentThatDoesNotBelongToVehicle() {
        UUID userId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        UUID vehicleId = UUID.randomUUID();
        UUID foreignDocId = UUID.randomUUID();

        when(vehicleAccessApi.findAccountIdForVehicle(vehicleId)).thenReturn(Optional.of(accountId));
        when(documentAccessApi.isActiveDocumentForVehicle(vehicleId, foreignDocId)).thenReturn(false);

        var cmd = new MaintenanceService.MaintenanceCommand(
            MaintenanceCategory.GENERAL_SERVICE,
            "Annual Service",
            null,
            LocalDate.of(2026, 11, 20),
            15000L,
            "City Motors",
            "Pune",
            new BigDecimal("4500.00"),
            foreignDocId,
            null,
            null
        );

        assertThatThrownBy(() -> maintenanceService.createMaintenanceRecord(userId, vehicleId, cmd))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("invoice document");
    }
}
