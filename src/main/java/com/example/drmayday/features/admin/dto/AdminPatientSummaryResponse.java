package com.example.drmayday.features.admin.dto;

import com.example.drmayday.entity.Patient;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;

public record AdminPatientSummaryResponse(
        @JsonProperty("person_id") Long personId,
        @JsonProperty("full_name") String fullName,
        @JsonProperty("phone_number") String phoneNumber,
        @JsonProperty("his_code") String hisCode,
        @JsonProperty("occupation") String occupation,
        @JsonProperty("ethnicity") String ethnicity,
        @JsonProperty("health_insurance_number") String healthInsuranceNumber,
        @JsonProperty("health_insurance_valid_until") LocalDate healthInsuranceValidUntil,
        @JsonProperty("emergency_contact_name_and_address") String emergencyContactNameAndAddress,
        @JsonProperty("emergency_contact_phone_number") String emergencyContactPhoneNumber) {

    public static AdminPatientSummaryResponse from(Patient patient) {
        var person = patient.getPerson();
        return new AdminPatientSummaryResponse(patient.getPatientId(), person.getFullName(), person.getPhoneNumber(),
                patient.getHisCode(), patient.getOccupation(), patient.getEthnicity(),
                patient.getHealthInsuranceNumber(), patient.getHealthInsuranceValidUntil(),
                patient.getEmergencyContactNameAndAddress(), patient.getEmergencyContactPhone());
    }
}
