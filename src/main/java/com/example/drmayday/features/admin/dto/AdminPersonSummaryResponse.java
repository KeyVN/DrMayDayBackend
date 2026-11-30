package com.example.drmayday.features.admin.dto;

import com.example.drmayday.entity.Person;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;

public record AdminPersonSummaryResponse(
        @JsonProperty("person_id") Long personId,
        @JsonProperty("full_name") String fullName,
        @JsonProperty("date_of_birth") LocalDate dateOfBirth,
        @JsonProperty("gender") String gender,
        @JsonProperty("phone_number") String phoneNumber,
        @JsonProperty("province_city") String provinceCity,
        @JsonProperty("ward_commune") String wardCommune,
        @JsonProperty("street_address") String streetAddress) {

    public static AdminPersonSummaryResponse from(Person person) {
        return new AdminPersonSummaryResponse(person.getPersonId(), person.getFullName(), person.getBirthDate(),
                person.getGender(), person.getPhoneNumber(), person.getProvinceCity(), person.getCommuneWard(),
                person.getStreetAddress());
    }
}
