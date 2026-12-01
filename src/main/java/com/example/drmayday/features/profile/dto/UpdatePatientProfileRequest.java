package com.example.drmayday.features.profile.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class UpdatePatientProfileRequest {

    @JsonProperty("person_id")
    @NotNull(message = "2001")
    private Long personId;

    @JsonProperty("his_code")
    @Size(max = 50, message = "2003")
    private String hisCode;

    @JsonProperty("occupation")
    @Pattern(regexp = "^(Cong nhan|Nong dan|Hoc sinh - Sinh vien|Can bo cong chuc|Khac)$", message = "2003")
    private String occupation;

    @JsonProperty("ethnicity")
    @Size(max = 50, message = "2003")
    private String ethnicity;

    @JsonProperty("health_insurance_number")
    @Size(max = 30, message = "2003")
    @Pattern(regexp = ".*\\S.*", message = "2003")
    private String healthInsuranceNumber;

    @JsonProperty("health_insurance_valid_until")
    private LocalDate healthInsuranceValidUntil;

    @JsonProperty("emergency_contact_name_and_address")
    @JsonAlias("emergency_contact_name_address")
    private String emergencyContactNameAndAddress;

    @JsonProperty("emergency_contact_phone_number")
    @JsonAlias("emergency_contact_phone")
    @Pattern(regexp = "^[0-9]{10}$", message = "2004")
    private String emergencyContactPhoneNumber;

    @JsonProperty("work_place")
    @Size(max = 255, message = "2003")
    private String workPlace;

    public Long getPersonId() {
        return personId;
    }

    public void setPersonId(Long personId) {
        this.personId = personId;
    }

    public String getHisCode() {
        return hisCode;
    }

    public void setHisCode(String hisCode) {
        this.hisCode = hisCode;
    }

    public String getOccupation() {
        return occupation;
    }

    public void setOccupation(String occupation) {
        this.occupation = occupation;
    }

    public String getEthnicity() {
        return ethnicity;
    }

    public void setEthnicity(String ethnicity) {
        this.ethnicity = ethnicity;
    }

    public String getHealthInsuranceNumber() {
        return healthInsuranceNumber;
    }

    public void setHealthInsuranceNumber(String healthInsuranceNumber) {
        this.healthInsuranceNumber = healthInsuranceNumber;
    }

    public LocalDate getHealthInsuranceValidUntil() {
        return healthInsuranceValidUntil;
    }

    public void setHealthInsuranceValidUntil(LocalDate healthInsuranceValidUntil) {
        this.healthInsuranceValidUntil = healthInsuranceValidUntil;
    }

    public String getEmergencyContactNameAndAddress() {
        return emergencyContactNameAndAddress;
    }

    public void setEmergencyContactNameAndAddress(String emergencyContactNameAndAddress) {
        this.emergencyContactNameAndAddress = emergencyContactNameAndAddress;
    }

    public String getEmergencyContactPhoneNumber() {
        return emergencyContactPhoneNumber;
    }

    public void setEmergencyContactPhoneNumber(String emergencyContactPhoneNumber) {
        this.emergencyContactPhoneNumber = emergencyContactPhoneNumber;
    }

    public String getWorkPlace() {
        return workPlace;
    }

    public void setWorkPlace(String workPlace) {
        this.workPlace = workPlace;
    }

}
