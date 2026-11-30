package com.example.drmayday.features.labrequest.event;

/**
 * Internal domain event emitted whenever a doctor records or updates a lab request item result.
 */
public record LabResultRecordedEvent(
        Long medicalRecordId,
        Long patientPersonId,
        Long labRequestItemId,
        String testName,
        String resultValue
) {
}
