package com.garageos.garage.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "vehicle_emergency_contacts")
class EmergencyInfoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "vehicle_id", nullable = false, unique = true)
    private UUID vehicleId;

    @Column(name = "rsa_provider", length = 150)
    private String rsaProvider;

    @Column(name = "rsa_phone", length = 40)
    private String rsaPhone;

    @Column(name = "rsa_membership_number", length = 100)
    private String rsaMembershipNumber;

    @Column(name = "insurance_helpline", length = 40)
    private String insuranceHelpline;

    @Column(name = "towing_contact_name", length = 150)
    private String towingContactName;

    @Column(name = "towing_phone", length = 40)
    private String towingPhone;

    @Column(name = "emergency_contact_name", length = 150)
    private String emergencyContactName;

    @Column(name = "emergency_contact_phone", length = 40)
    private String emergencyContactPhone;

    @Column(name = "medical_notes", columnDefinition = "TEXT")
    private String medicalNotes;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected EmergencyInfoEntity() {
    }

    EmergencyInfoEntity(UUID vehicleId) {
        this.vehicleId = vehicleId;
    }

    void update(
        String rsaProvider,
        String rsaPhone,
        String rsaMembershipNumber,
        String insuranceHelpline,
        String towingContactName,
        String towingPhone,
        String emergencyContactName,
        String emergencyContactPhone,
        String medicalNotes
    ) {
        this.rsaProvider = trimOrNull(rsaProvider);
        this.rsaPhone = trimOrNull(rsaPhone);
        this.rsaMembershipNumber = trimOrNull(rsaMembershipNumber);
        this.insuranceHelpline = trimOrNull(insuranceHelpline);
        this.towingContactName = trimOrNull(towingContactName);
        this.towingPhone = trimOrNull(towingPhone);
        this.emergencyContactName = trimOrNull(emergencyContactName);
        this.emergencyContactPhone = trimOrNull(emergencyContactPhone);
        this.medicalNotes = trimOrNull(medicalNotes);
        this.updatedAt = Instant.now();
    }

    private static String trimOrNull(String val) {
        return val != null && !val.isBlank() ? val.trim() : null;
    }

    UUID getId() {
        return id;
    }

    UUID getVehicleId() {
        return vehicleId;
    }

    String getRsaProvider() {
        return rsaProvider;
    }

    String getRsaPhone() {
        return rsaPhone;
    }

    String getRsaMembershipNumber() {
        return rsaMembershipNumber;
    }

    String getInsuranceHelpline() {
        return insuranceHelpline;
    }

    String getTowingContactName() {
        return towingContactName;
    }

    String getTowingPhone() {
        return towingPhone;
    }

    String getEmergencyContactName() {
        return emergencyContactName;
    }

    String getEmergencyContactPhone() {
        return emergencyContactPhone;
    }

    String getMedicalNotes() {
        return medicalNotes;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }
}
