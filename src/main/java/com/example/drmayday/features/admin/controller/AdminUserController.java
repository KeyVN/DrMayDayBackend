package com.example.drmayday.features.admin.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.admin.dto.*;
import com.example.drmayday.features.admin.service.AdminUserService;
import com.example.drmayday.features.profile.dto.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    /** ADMIN_CREATE_PERSON - Creates a person record; its ID is database-generated, without creating an account or patient/staff profile. */
    @PostMapping("/persons")
    public ResponseEntity<BaseResponse<PersonProfileResponse>> createPerson(
            @Valid @RequestBody CreatePersonRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created("Created successfully", adminUserService.createPerson(request)));
    }

    /** ADMIN_LIST_PERSONS - Searches people by name or phone with one-based pagination. */
    @GetMapping("/persons")
    public ResponseEntity<BaseResponse<AdminPageResponse<AdminPersonSummaryResponse>>> listPersons(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(name = "page_size", defaultValue = "20") int pageSize) {
        return ResponseEntity.ok(BaseResponse.success(adminUserService.listPersons(keyword, page, pageSize)));
    }

    /** ADMIN_GET_PERSON - Returns a person by ID. */
    @GetMapping("/persons/{person_id}")
    public ResponseEntity<BaseResponse<PersonProfileResponse>> getPerson(@PathVariable("person_id") Long personId) {
        return ResponseEntity.ok(BaseResponse.success(adminUserService.getPerson(personId)));
    }

    /** ADMIN_UPDATE_PERSON - Updates supplied person fields without changing the person ID. */
    @PutMapping("/persons/{person_id}")
    public ResponseEntity<BaseResponse<PersonProfileResponse>> updatePerson(
            @PathVariable("person_id") Long personId,
            @Valid @RequestBody UpdatePersonProfileRequest request) {
        return ResponseEntity.ok(BaseResponse.success(adminUserService.updatePerson(personId, request)));
    }

    /** ADMIN_CREATE_USER - Creates an account for an existing person without creating a new person record. */
    @PostMapping("/users")
    public ResponseEntity<BaseResponse<CreatedUserResponse>> createUser(
            @Valid @RequestBody CreateUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created("Created successfully", adminUserService.createUser(request)));
    }

    /** ADMIN_LIST_USERS - Lists accounts with linked person and role data; supports search, filtering, and pagination. */
    @GetMapping("/users")
    public ResponseEntity<BaseResponse<AdminPageResponse<AdminUserResponse>>> listUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(name = "role_id", required = false) Long roleId,
            @RequestParam(name = "is_active", required = false) Boolean isActive,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(name = "page_size", defaultValue = "20") int pageSize) {
        return ResponseEntity.ok(BaseResponse.success(
                adminUserService.listUsers(keyword, roleId, isActive, page, pageSize)));
    }

    /** ADMIN_GET_USER - Returns account details and linked person and role information without password data. */
    @GetMapping("/users/{user_id}")
    public ResponseEntity<BaseResponse<AdminUserDetailsResponse>> getUser(
            @PathVariable("user_id") Long userId) {
        return ResponseEntity.ok(BaseResponse.success(adminUserService.getUser(userId)));
    }

    /** ADMIN_UPDATE_USER - Updates username and active status; role changes use ADMIN_ASSIGN_USER_ROLE. */
    @PutMapping("/users/{user_id}")
    public ResponseEntity<BaseResponse<AdminUserUpdateResponse>> updateUser(
            @PathVariable("user_id") Long userId,
            @Valid @RequestBody UpdateAdminUserRequest request) {
        return ResponseEntity.ok(BaseResponse.success(adminUserService.updateUser(userId, request)));
    }

    /** ADMIN_DELETE_USER - Deactivates an account while retaining person and medical records. */
    @DeleteMapping("/users/{user_id}")
    public ResponseEntity<BaseResponse<Void>> deactivateUser(@PathVariable("user_id") Long userId) {
        adminUserService.deactivateUser(userId);
        return ResponseEntity.ok(BaseResponse.ok());
    }

    /** ADMIN_ASSIGN_USER_ROLE - Changes only the account's role without creating or changing patient/staff profiles. */
    @PutMapping("/users/{user_id}/role")
    public ResponseEntity<BaseResponse<AssignedUserRoleResponse>> assignUserRole(
            @PathVariable("user_id") Long userId,
            @Valid @RequestBody AssignUserRoleRequest request) {
        return ResponseEntity.ok(BaseResponse.success(
                adminUserService.assignUserRole(userId, request.roleId())));
    }

    /** ADMIN_CREATE_PATIENT - Creates a patient record for an existing person; the person ID is also the patient record's primary key. */
    @PostMapping("/patients")
    public ResponseEntity<BaseResponse<PatientProfileResponse>> createPatient(
            @Valid @RequestBody CreatePatientRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created("Created successfully", adminUserService.createPatient(request)));
    }

    /** ADMIN_LIST_PATIENTS - Lists patient profiles joined with person data. */
    @GetMapping("/patients")
    public ResponseEntity<BaseResponse<AdminPageResponse<AdminPatientSummaryResponse>>> listPatients(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String occupation,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(name = "page_size", defaultValue = "20") int pageSize) {
        return ResponseEntity.ok(BaseResponse.success(
                adminUserService.listPatients(keyword, occupation, page, pageSize)));
    }

    /** ADMIN_GET_PATIENT - Returns person and patient details. */
    @GetMapping("/patients/{person_id}")
    public ResponseEntity<BaseResponse<AdminPatientResponse>> getPatient(
            @PathVariable("person_id") Long personId) {
        return ResponseEntity.ok(BaseResponse.success(adminUserService.getPatient(personId)));
    }

    /** ADMIN_UPDATE_PATIENT - Updates patient-specific administrative fields only. */
    @PutMapping("/patients/{person_id}")
    public ResponseEntity<BaseResponse<PatientProfileResponse>> updatePatient(
            @PathVariable("person_id") Long personId,
            @Valid @RequestBody UpdateAdminPatientRequest request) {
        return ResponseEntity.ok(BaseResponse.success(adminUserService.updatePatient(personId, request)));
    }

    /** ADMIN_CREATE_STAFF - Creates a staff record for an existing person; create the user account separately with ADMIN_CREATE_USER. */
    @PostMapping("/staff")
    public ResponseEntity<BaseResponse<EmployeeProfileResponse>> createStaff(
            @Valid @RequestBody CreateStaffRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created("Created successfully", adminUserService.createStaff(request)));
    }

    /** ADMIN_LIST_STAFF - Lists staff joined with person and branch data. */
    @GetMapping("/staff")
    public ResponseEntity<BaseResponse<AdminPageResponse<AdminStaffResponse>>> listStaff(
            @RequestParam(name = "branch_id", required = false) Long branchId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(name = "page_size", defaultValue = "20") int pageSize) {
        return ResponseEntity.ok(BaseResponse.success(
                adminUserService.listStaff(branchId, keyword, page, pageSize)));
    }

    /** ADMIN_GET_STAFF - Returns staff and branch details. */
    @GetMapping("/staff/{person_id}")
    public ResponseEntity<BaseResponse<AdminStaffResponse>> getStaff(
            @PathVariable("person_id") Long personId) {
        return ResponseEntity.ok(BaseResponse.success(adminUserService.getStaff(personId)));
    }

    /** ADMIN_UPDATE_STAFF - Changes the branch assigned to an existing staff profile. */
    @PutMapping("/staff/{person_id}")
    public ResponseEntity<BaseResponse<UpdatedAdminStaffResponse>> updateStaff(
            @PathVariable("person_id") Long personId,
            @Valid @RequestBody UpdateAdminStaffRequest request) {
        return ResponseEntity.ok(BaseResponse.success(adminUserService.updateStaff(personId, request)));
    }
}
