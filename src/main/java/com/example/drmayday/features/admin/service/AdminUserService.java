package com.example.drmayday.features.admin.service;

import com.example.drmayday.features.admin.dto.AdminPageResponse;
import com.example.drmayday.features.admin.dto.AdminPatientResponse;
import com.example.drmayday.features.admin.dto.AdminPatientSummaryResponse;
import com.example.drmayday.features.admin.dto.AdminPersonSummaryResponse;
import com.example.drmayday.features.admin.dto.AdminStaffResponse;
import com.example.drmayday.features.admin.dto.AdminUserDetailsResponse;
import com.example.drmayday.features.admin.dto.AdminUserResponse;
import com.example.drmayday.features.admin.dto.AdminUserUpdateResponse;
import com.example.drmayday.features.admin.dto.AssignedUserRoleResponse;
import com.example.drmayday.features.admin.dto.UpdateAdminPatientRequest;
import com.example.drmayday.features.admin.dto.UpdateAdminStaffRequest;
import com.example.drmayday.features.admin.dto.UpdateAdminUserRequest;
import com.example.drmayday.features.admin.dto.UpdatedAdminStaffResponse;
import com.example.drmayday.features.admin.dto.CreatePatientRequest;
import com.example.drmayday.features.admin.dto.CreatePersonRequest;
import com.example.drmayday.features.admin.dto.CreateStaffRequest;
import com.example.drmayday.features.admin.dto.CreateUserRequest;
import com.example.drmayday.features.admin.dto.CreatedUserResponse;
import com.example.drmayday.features.profile.dto.EmployeeProfileResponse;
import com.example.drmayday.features.profile.dto.PatientProfileResponse;
import com.example.drmayday.features.profile.dto.PersonProfileResponse;
import com.example.drmayday.features.profile.dto.UpdatePersonProfileRequest;

public interface AdminUserService {

    /** ADMIN_LIST_PERSONS - Searches people by name or phone with one-based pagination. */
    AdminPageResponse<AdminPersonSummaryResponse> listPersons(String keyword, int page, int pageSize);

    /** ADMIN_GET_PERSON - Returns a person by ID. */
    PersonProfileResponse getPerson(Long personId);

    /** ADMIN_UPDATE_PERSON - Updates supplied person fields without changing the person ID. */
    PersonProfileResponse updatePerson(Long personId, UpdatePersonProfileRequest request);

    /** ADMIN_LIST_USERS - Lists accounts with linked person and role data; supports search, filtering, and pagination. */
    AdminPageResponse<AdminUserResponse> listUsers(
            String keyword, Long roleId, Boolean active, int page, int pageSize);

    /** ADMIN_GET_USER - Returns account details and linked person and role information without password data. */
    AdminUserDetailsResponse getUser(Long userId);

    /** ADMIN_UPDATE_USER - Updates username and active status; role changes use ADMIN_ASSIGN_USER_ROLE. */
    AdminUserUpdateResponse updateUser(Long userId, UpdateAdminUserRequest request);

    /** ADMIN_DELETE_USER - Deactivates an account while retaining person and medical records. */
    void deactivateUser(Long userId);

    /** ADMIN_ASSIGN_USER_ROLE - Changes only the account's role without creating or changing patient/staff profiles. */
    AssignedUserRoleResponse assignUserRole(Long userId, Long roleId);

    /** ADMIN_LIST_PATIENTS - Lists patient profiles joined with person data. */
    AdminPageResponse<AdminPatientSummaryResponse> listPatients(
            String keyword, String occupation, int page, int pageSize);

    /** ADMIN_GET_PATIENT - Returns person and patient details. */
    AdminPatientResponse getPatient(Long personId);

    /** ADMIN_UPDATE_PATIENT - Updates patient-specific administrative fields only. */
    PatientProfileResponse updatePatient(Long personId, UpdateAdminPatientRequest request);

    /** ADMIN_LIST_STAFF - Lists staff joined with person and branch data. */
    AdminPageResponse<AdminStaffResponse> listStaff(Long branchId, String keyword, int page, int pageSize);

    /** ADMIN_GET_STAFF - Returns staff and branch details. */
    AdminStaffResponse getStaff(Long personId);

    /** ADMIN_UPDATE_STAFF - Changes the branch assigned to an existing staff profile. */
    UpdatedAdminStaffResponse updateStaff(Long personId, UpdateAdminStaffRequest request);

    /**
     * ADMIN_CREATE_USER - Creates an account for an existing person without creating a new person record.
     *
     * @param request Data for the new user
     * @return The created user's details
     */
    CreatedUserResponse createUser(CreateUserRequest request);

    /**
     * ADMIN_CREATE_PERSON - Creates a person record; its ID is database-generated, without creating an account or patient/staff profile.
     *
     * @param request Data for the new person
     * @return The created person's profile
     */
    PersonProfileResponse createPerson(CreatePersonRequest request);

    /**
     * ADMIN_CREATE_PATIENT - Creates a patient record for an existing person; the person ID is also the patient record's primary key.
     *
     * @param request Data for the patient record
     * @return The created patient's profile
     */
    PatientProfileResponse createPatient(CreatePatientRequest request);

    /**
     * ADMIN_CREATE_STAFF - Creates a staff record for an existing person; create the user account separately with ADMIN_CREATE_USER.
     *
     * @param request Data for the staff record
     * @return The created staff profile
     */
    EmployeeProfileResponse createStaff(CreateStaffRequest request);

}
