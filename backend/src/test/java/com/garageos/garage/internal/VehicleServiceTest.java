package com.garageos.garage.internal;

import com.garageos.garage.FuelType;
import com.garageos.garage.TransmissionType;
import com.garageos.garage.VehicleType;
import com.garageos.identity.AccessLevel;
import com.garageos.identity.AccountAccessApi;
import com.garageos.shared.audit.AuditService;
import com.garageos.shared.web.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VehicleServiceTest {

    @Mock
    private VehicleRepository vehicleRepository;

    @Mock
    private OdometerLogRepository odometerLogRepository;

    @Mock
    private VehicleAssignmentRepository assignmentRepository;

    @Mock
    private EmergencyInfoRepository emergencyInfoRepository;

    @Mock
    private VehicleShareRepository vehicleShareRepository;

    @Mock
    private VehicleValuationRepository valuationRepository;

    @Mock
    private AccountAccessApi accountAccessApi;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private VehicleService vehicleService;

    @Test
    void createVehicleRejectsUnauthorizedAccount() {
        UUID userId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        when(accountAccessApi.hasAccountAccess(userId, accountId, AccessLevel.WRITE)).thenReturn(false);

        var cmd = new VehicleService.CreateVehicleCommand(
            accountId,
            VehicleType.CAR,
            "City Hatch",
            "Honda",
            "Jazz",
            "VX",
            2022,
            FuelType.PETROL,
            TransmissionType.CVT,
            "KA01AB1234",
            null,
            10000L,
            null,
            null
        );

        assertThatThrownBy(() -> vehicleService.createVehicle(userId, cmd))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("permission");
    }

    @Test
    void recordOdometerReadingRejectsLowerValueAndAcceptsHigherValue() {
        UUID userId = UUID.randomUUID();
        UUID vehicleId = UUID.randomUUID();
        VehicleEntity vehicle = new VehicleEntity(
            UUID.randomUUID(),
            VehicleType.MOTORCYCLE,
            "Cruiser",
            "Royal Enfield",
            "Classic 350",
            "Signals",
            2024,
            FuelType.PETROL,
            TransmissionType.MANUAL,
            "MH14XY9999",
            null,
            5200L,
            null,
            null
        );

        when(vehicleRepository.findById(vehicleId)).thenReturn(Optional.of(vehicle));

        assertThatThrownBy(() -> vehicleService.recordOdometerReading(userId, vehicleId, 4900L, null))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("cannot be lower");

        assertThatThrownBy(() -> vehicleService.recordOdometerReading(userId, vehicleId, 5200L, null))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("Duplicate odometer reading");

        when(vehicleRepository.save(any(VehicleEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(odometerLogRepository.save(any(OdometerLogEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        VehicleService.OdometerLogResponse log = vehicleService.recordOdometerReading(userId, vehicleId, 5600L, null);
        assertThat(log.readingValue()).isEqualTo(5600L);
        assertThat(vehicle.getCurrentOdometer()).isEqualTo(5600L);
        verify(odometerLogRepository).save(any(OdometerLogEntity.class));
    }
}
