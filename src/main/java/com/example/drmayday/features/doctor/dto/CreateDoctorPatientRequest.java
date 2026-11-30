package com.example.drmayday.features.doctor.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record CreateDoctorPatientRequest(
        @JsonProperty("full_name")
        @NotBlank(message = "2001")
        String fullName,

        @JsonProperty("phone")
        @NotBlank(message = "2001")
        @Pattern(regexp = "^(?:\\s*|\\s*0[0-9]{9}\\s*)$", message = "2004")
        String phone,

        @JsonProperty("email")
        String email,

        @JsonProperty("gender")
        String gender,

        @JsonProperty("year_of_birth")
        @NotNull(message = "2001")
        @Min(value = 1900, message = "2003")
        Integer yearOfBirth,

        @JsonProperty("career")
        String career,

        @JsonProperty("ethnic")
        String ethnic,

        @JsonProperty("hamlet_address")
        String hamletAddress,

        @JsonProperty("commune_address")
        String communeAddress,

        @JsonProperty("city_address")
        String cityAddress,

        @JsonProperty("work_place")
        String workPlace,

        @JsonProperty("health_insurance_number")
        String healthInsuranceNumber,

        @JsonProperty("health_insurance_validate")
        String healthInsuranceValidate,

        @JsonProperty("next_of_kin_name")
        String nextOfKinName,

        @JsonProperty("next_of_kin_phone")
        @Pattern(regexp = "^(?:\\s*|\\s*0[0-9]{9}\\s*)$", message = "2004")
        String nextOfKinPhone,

        @JsonProperty("first_visit")
        Boolean firstVisit
) {
}
