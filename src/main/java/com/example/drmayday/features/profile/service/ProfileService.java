package com.example.drmayday.features.profile.service;

import com.example.drmayday.features.profile.dto.EmployeeProfileResponse;
import com.example.drmayday.features.profile.dto.PatientProfileResponse;
import com.example.drmayday.features.profile.dto.PersonProfileResponse;
import com.example.drmayday.features.profile.dto.UpdateEmployeeProfileRequest;
import com.example.drmayday.features.profile.dto.UpdatePatientProfileRequest;
import com.example.drmayday.features.profile.dto.UpdatePersonProfileRequest;

public interface ProfileService {
    /**
     * PROFILE_PERSON_GET - Retrieves the person record linked to the authenticated account.
     */
    PersonProfileResponse getPersonProfile(Long accountId);

    /**
     * PROFILE_PERSON_PUT - Updates the personal details of the person linked to the authenticated account.
     */
    PersonProfileResponse updatePersonProfile(Long accountId, UpdatePersonProfileRequest request);

    /**
     * PROFILE_PATIENT_GET - Retrieves the patient record linked to the authenticated account.
     */
    PatientProfileResponse getPatientProfile(Long accountId);

    /**
     * PROFILE_PATIENT_PUT - Updates the patient record linked to the authenticated account; the request's person ID must belong to that account.
     */
    PatientProfileResponse updatePatientProfile(Long accountId, UpdatePatientProfileRequest request);

    /**
     * PROFILE_EMPLOYEE_GET - Retrieves the employee record linked to the authenticated account.
     */
    EmployeeProfileResponse getEmployeeProfile(Long accountId);

    /**
     * PROFILE_EMPLOYEE_PUT - Updates the branch assignment on the employee record linked to the authenticated account; the request's person ID must belong to that account.
     */
    EmployeeProfileResponse updateEmployeeProfile(Long accountId, UpdateEmployeeProfileRequest request);
}
