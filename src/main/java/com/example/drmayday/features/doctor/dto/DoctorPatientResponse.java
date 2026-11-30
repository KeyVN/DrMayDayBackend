package com.example.drmayday.features.doctor.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;
import java.time.OffsetDateTime;

public record DoctorPatientResponse(
        @JsonProperty("id") String id,
        @JsonProperty("full_name") String fullName,
        @JsonProperty("phone") String phone,
        @JsonProperty("gender") String gender,
        @JsonProperty("year_of_birth") int yearOfBirth,
        @JsonProperty("career") String career,
        @JsonProperty("ethnic") String ethnic,
        @JsonProperty("hamlet_address") String hamletAddress,
        @JsonProperty("commune_address") String communeAddress,
        @JsonProperty("city_address") String cityAddress,
        @JsonProperty("work_place") String workPlace,
        @JsonProperty("health_insurance_number") String healthInsuranceNumber,
        @JsonProperty("health_insurance_validate") LocalDate healthInsuranceValidate,
        @JsonProperty("next_of_kin_name") String nextOfKinName,
        @JsonProperty("next_of_kin_phone") String nextOfKinPhone,
        @JsonProperty("first_visit") boolean firstVisit,
        @JsonProperty("created_at") OffsetDateTime createdAt
) {
}
