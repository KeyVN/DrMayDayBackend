package com.example.drmayday.features.profile.controller;

import com.example.drmayday.features.profile.dto.EmployeeProfileResponse;
import com.example.drmayday.features.profile.dto.PatientProfileResponse;
import com.example.drmayday.features.profile.dto.PersonProfileResponse;
import com.example.drmayday.features.profile.dto.UpdateEmployeeProfileRequest;
import com.example.drmayday.features.profile.dto.UpdatePatientProfileRequest;
import com.example.drmayday.features.profile.dto.UpdatePersonProfileRequest;
import com.example.drmayday.features.profile.service.ProfileService;
import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.common.security.SecurityUtils;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Controller for profile APIs belonging to the authenticated user.
 */
@RestController
@RequestMapping("/api/v1/profile")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    /**
     * PROFILE_PERSON_GET - Retrieves the person record linked to the authenticated account.
     */
    @GetMapping("/person")
    public ResponseEntity<BaseResponse<PersonProfileResponse>> getPersonProfile() {
        PersonProfileResponse response = profileService.getPersonProfile(SecurityUtils.getCurrentUserId());
        return ResponseEntity.ok(BaseResponse.success(response));
    }

    /**
     * PROFILE_PERSON_PUT - Updates the personal details of the person linked to the authenticated account.
     */
    @PutMapping("/person")
    public ResponseEntity<BaseResponse<PersonProfileResponse>> updatePersonProfile(
            @Valid @RequestBody UpdatePersonProfileRequest request) {
        PersonProfileResponse response = profileService.updatePersonProfile(
                SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(BaseResponse.success("Cập nhật thông tin thành công", response));
    }

    /**
     * PROFILE_PATIENT_GET - Retrieves the patient record linked to the authenticated account.
     */
    @GetMapping("/patient")
    public ResponseEntity<BaseResponse<PatientProfileResponse>> getPatientProfile() {
        PatientProfileResponse response = profileService.getPatientProfile(SecurityUtils.getCurrentUserId());
        return ResponseEntity.ok(BaseResponse.success(response));
    }

    /**
     * PROFILE_PATIENT_PUT - Updates the patient record linked to the authenticated account; the request's person ID must belong to that account.
     */
    @PutMapping("/patient")
    public ResponseEntity<BaseResponse<PatientProfileResponse>> updatePatientProfile(
            @Valid @RequestBody UpdatePatientProfileRequest request) {
        PatientProfileResponse response = profileService.updatePatientProfile(
                SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(BaseResponse.success("Cập nhật thông tin Bệnh nhân thành công", response));
    }

    /**
     * PROFILE_EMPLOYEE_GET - Retrieves the employee record linked to the authenticated account.
     */
    @GetMapping("/employee")
    public ResponseEntity<BaseResponse<EmployeeProfileResponse>> getEmployeeProfile() {
        EmployeeProfileResponse response = profileService.getEmployeeProfile(SecurityUtils.getCurrentUserId());
        return ResponseEntity.ok(BaseResponse.success(response));
    }

    /**
     * PROFILE_EMPLOYEE_PUT - Updates the branch assignment on the employee record linked to the authenticated account; the request's person ID must belong to that account.
     */
    @PutMapping("/employee")
    public ResponseEntity<BaseResponse<EmployeeProfileResponse>> updateEmployeeProfile(
            @Valid @RequestBody UpdateEmployeeProfileRequest request) {
        EmployeeProfileResponse response = profileService.updateEmployeeProfile(
                SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(BaseResponse.success("Cập nhật thông tin Nhân viên thành công", response));
    }
}
