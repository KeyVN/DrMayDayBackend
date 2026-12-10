package com.example.drmayday.features.prescription.event;

/**
 * Internal domain event emitted whenever a prescription is created for a medical record.
 */
public record PrescriptionCreatedEvent(
        Long medicalRecordId,
        Long patientPersonId,
        Long prescriptionId,
        int itemCount
) {
}
