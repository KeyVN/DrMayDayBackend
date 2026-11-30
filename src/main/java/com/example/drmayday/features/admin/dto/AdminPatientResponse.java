package com.example.drmayday.features.admin.dto;

import com.example.drmayday.entity.Patient;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;

public record AdminPatientResponse(
        @JsonProperty("person_id") Long personId,
        @JsonProperty("full_name") String fullName,
        @JsonProperty("date_of_birth") LocalDate dateOfBirth,
        @JsonProperty("gender") String gender,
        @JsonProperty("phone_number") String phoneNumber,
        @JsonProperty("province_city") String provinceCity,
        @JsonProperty("ward_commune") String wardCommune,
        @JsonProperty("street_address") String streetAddress,
        @JsonProperty("his_code") String hisCode,
        @JsonProperty("occupation") String occupation,
        @JsonProperty("ethnicity") String ethnicity,
        @JsonProperty("health_insurance_number") String healthInsuranceNumber,
        @JsonProperty("health_insurance_valid_until") LocalDate healthInsuranceValidUntil,
        @JsonProperty("emergency_contact_name_and_address") String emergencyContactNameAndAddress,
        @JsonProperty("emergency_contact_phone_number") String emergencyContactPhoneNumber) {

    public static AdminPatientResponse from(Patient patient) {
        var person = patient.getPerson();
        return new AdminPatientResponse(patient.getPatientId(), person.getFullName(), person.getBirthDate(),
                person.getGender(), person.getPhoneNumber(), person.getProvinceCity(), person.getCommuneWard(),
                person.getStreetAddress(), patient.getHisCode(), patient.getOccupation(), patient.getEthnicity(),
                patient.getHealthInsuranceNumber(), patient.getHealthInsuranceValidUntil(),
                patient.getEmergencyContactNameAndAddress(), patient.getEmergencyContactPhone());
    }
}
