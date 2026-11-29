package com.example.drmayday.features.admin.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.admin.dto.*;
import com.example.drmayday.features.admin.service.AdminUserService;
import com.example.drmayday.features.profile.dto.EmployeeProfileResponse;
import com.example.drmayday.features.profile.dto.PatientProfileResponse;
import com.example.drmayday.features.profile.dto.PersonProfileResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AdminUserControllerTest {

    private MockMvc mockMvc;

    @Mock
    private AdminUserService adminUserService;

    @InjectMocks
    private AdminUserController adminUserController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(adminUserController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("ADMIN_CREATE_PERSON: creates the person record")
    void createPerson_success() throws Exception {
        OffsetDateTime now = OffsetDateTime.parse("2026-10-11T10:00:00Z");
        when(adminUserService.createPerson(any())).thenReturn(
                new PersonProfileResponse(17L, "Nguyễn Văn A", LocalDate.of(1990, 1, 2), "Nam",
                        "0911111111", "Hà Nội", "Phường A", "Số 1", now, now));

        mockMvc.perform(post("/api/v1/admin/persons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"full_name":"Nguyễn Văn A","phone_number":"0911111111",
                                 "date_of_birth":"1990-01-02","gender":"Nam","street_address":"Số 1"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("1001"))
                .andExpect(jsonPath("$.message").value("Created successfully"))
                .andExpect(jsonPath("$.data.person_id").value(17))
                .andExpect(jsonPath("$.data.street_address").value("Số 1"));
    }

    @Test
    @DisplayName("ADMIN_LIST_PERSONS: applies keyword and returns pagination metadata")
    void listPersons_filtersAndReturnsPage() throws Exception {
        when(adminUserService.listPersons("Nguyễn", 1, 20))
                .thenReturn(new AdminPageResponse<>(List.of(
                        new AdminPersonSummaryResponse(17L, "Nguyễn Văn A", null, "Nam", "0911111111",
                                null, null, null)), 1, 20, 1, 1));

        mockMvc.perform(get("/api/v1/admin/persons")
                        .param("keyword", "Nguyễn"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].person_id").value(17))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.page_size").value(20))
                .andExpect(jsonPath("$.data.total_items").value(1))
                .andExpect(jsonPath("$.data.items[0].street_address").doesNotExist());
    }

    @Test
    @DisplayName("ADMIN_GET_PERSON: returns 404 when person is missing")
    void getPerson_notFound() throws Exception {
        when(adminUserService.getPerson(999L)).thenThrow(new AppException(ErrorCode.PERSON_NOT_FOUND));

        mockMvc.perform(get("/api/v1/admin/persons/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("3014"));
    }

    @Test
    @DisplayName("ADMIN_UPDATE_PERSON: binds optional fields")
    void updatePerson_success() throws Exception {
        OffsetDateTime now = OffsetDateTime.parse("2026-10-11T10:00:00Z");
        when(adminUserService.updatePerson(any(Long.class), any())).thenReturn(
                new PersonProfileResponse(17L, "Updated", null, null, "0911111111",
                        null, null, null, now, now));

        mockMvc.perform(put("/api/v1/admin/persons/17")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"full_name\":\"Updated\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.full_name").value("Updated"));
    }

    @Test
    @DisplayName("ADMIN_CREATE_USER: creates an account for an existing person")
    void createUser_success() throws Exception {
        OffsetDateTime timestamp = OffsetDateTime.parse("2026-10-11T10:00:00Z");
        when(adminUserService.createUser(any())).thenReturn(
                new CreatedUserResponse(3L, 17L, 2L, "doctor.17", true, timestamp, timestamp));

        mockMvc.perform(post("/api/v1/admin/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"person_id":17,"role_id":2,"username":"doctor.17",
                                 "password":"Password123@","is_active":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("1001"))
                .andExpect(jsonPath("$.message").value("Created successfully"))
                .andExpect(jsonPath("$.data.user_id").value(3))
                .andExpect(jsonPath("$.data.password").doesNotExist());
    }

    @Test
    @DisplayName("ADMIN_LIST_USERS: applies filters and returns items pagination shape")
    void listUsers_filtersAndReturnsPage() throws Exception {
        when(adminUserService.listUsers("doctor", 2L, true, 2, 10))
                .thenReturn(new AdminPageResponse<>(List.of(
                        new AdminUserResponse(3L, 17L, "doctor.17", "Nguyễn Văn A", "0911111111",
                                2L, "bac_si", true, null, null)), 2, 10, 11, 2));

        mockMvc.perform(get("/api/v1/admin/users")
                        .param("keyword", "doctor")
                        .param("role_id", "2")
                        .param("is_active", "true")
                        .param("page", "2")
                        .param("page_size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].username").value("doctor.17"))
                .andExpect(jsonPath("$.data.items[0].phone_number").value("0911111111"))
                .andExpect(jsonPath("$.data.page").value(2))
                .andExpect(jsonPath("$.data.total_pages").value(2));
    }

    @Test
    @DisplayName("ADMIN_GET_USER: returns account, person and role details")
    void getUser_success() throws Exception {
        when(adminUserService.getUser(3L)).thenReturn(
                new AdminUserDetailsResponse(3L, 17L, "doctor.17", "Nguyễn Văn A",
                        LocalDate.of(1990, 1, 2), "Nam", "0911111111",
                        2L, "bac_si", true, null, null));

        mockMvc.perform(get("/api/v1/admin/users/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.person_id").value(17))
                .andExpect(jsonPath("$.data.username").value("doctor.17"))
                .andExpect(jsonPath("$.data.role_name").value("bac_si"))
                .andExpect(jsonPath("$.data.password_hash").doesNotExist());
    }

    @Test
    @DisplayName("ADMIN_UPDATE_USER: updates username and active status")
    void updateUser_success() throws Exception {
        when(adminUserService.updateUser(any(Long.class), any())).thenReturn(
                new AdminUserUpdateResponse(3L, 17L, "doctor.new", 2L, false, null));

        mockMvc.perform(put("/api/v1/admin/users/3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"doctor.new\",\"is_active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("doctor.new"))
                .andExpect(jsonPath("$.data.is_active").value(false));
    }

    @Test
    @DisplayName("ADMIN_UPDATE_USER: rejects an empty update")
    void updateUser_emptyBody_returnsBadRequest() throws Exception {
        mockMvc.perform(put("/api/v1/admin/users/3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("2001"));
    }

    @Test
    @DisplayName("ADMIN_DELETE_USER: deactivates instead of deleting the account")
    void deactivateUser_success() throws Exception {
        doNothing().when(adminUserService).deactivateUser(3L);

        mockMvc.perform(delete("/api/v1/admin/users/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"));

        verify(adminUserService).deactivateUser(3L);
    }

    @Test
    @DisplayName("ADMIN_ASSIGN_USER_ROLE: updates the role using the dedicated route")
    void assignUserRole_success() throws Exception {
        when(adminUserService.assignUserRole(3L, 4L))
                .thenReturn(new AssignedUserRoleResponse(3L, 17L, 4L, "benh_nhan", null));

        mockMvc.perform(put("/api/v1/admin/users/3/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role_id\":4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role_id").value(4))
                .andExpect(jsonPath("$.data.role_name").value("benh_nhan"));
    }

    @Test
    @DisplayName("ADMIN_CREATE_PATIENT: creates patient profile with the specified contract")
    void createPatient_success() throws Exception {
        when(adminUserService.createPatient(any())).thenReturn(
                new PatientProfileResponse(17L, "HIS-17", "Nong dan", "Kinh", "BHYT-17",
                        LocalDate.of(2030, 1, 1), "Contact, address", "0987654321"));

        mockMvc.perform(post("/api/v1/admin/patients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"person_id":17,"his_code":"HIS-17","occupation":"Nong dan",
                                 "emergency_contact_name_and_address":"Contact, address",
                                 "emergency_contact_phone_number":"0987654321"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.person_id").value(17))
                .andExpect(jsonPath("$.data.emergency_contact_name_and_address").value("Contact, address"));
    }

    @Test
    @DisplayName("ADMIN_LIST_PATIENTS: returns joined person and patient fields")
    void listPatients_success() throws Exception {
        when(adminUserService.listPatients("HIS", "Nong dan", 1, 20))
                .thenReturn(new AdminPageResponse<>(List.of(
                        new AdminPatientSummaryResponse(17L, "Nguyễn Văn A", "0911111111",
                                "HIS-17", "Nong dan", "Kinh", null, null, null, null)),
                        1, 20, 1, 1));

        mockMvc.perform(get("/api/v1/admin/patients")
                        .param("keyword", "HIS")
                        .param("occupation", "Nong dan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].his_code").value("HIS-17"))
                .andExpect(jsonPath("$.data.items[0].full_name").value("Nguyễn Văn A"));
    }

    @Test
    @DisplayName("ADMIN_GET_PATIENT: returns 404 when the profile is missing")
    void getPatient_notFound() throws Exception {
        when(adminUserService.getPatient(17L)).thenThrow(new AppException(ErrorCode.PATIENT_PROFILE_NOT_FOUND));

        mockMvc.perform(get("/api/v1/admin/patients/17"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("3009"));
    }

    @Test
    @DisplayName("ADMIN_UPDATE_PATIENT: updates patient-specific fields")
    void updatePatient_success() throws Exception {
        when(adminUserService.updatePatient(any(Long.class), any())).thenReturn(
                new PatientProfileResponse(17L, "HIS-17", "Nong dan", "Kinh", "BHYT-17",
                        null, null, null));

        mockMvc.perform(put("/api/v1/admin/patients/17")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"occupation\":\"Nong dan\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.occupation").value("Nong dan"));
    }

    @Test
    @DisplayName("ADMIN_UPDATE_PATIENT: rejects an empty update")
    void updatePatient_emptyBody_returnsBadRequest() throws Exception {
        mockMvc.perform(put("/api/v1/admin/patients/17")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("2001"));
    }

    @Test
    @DisplayName("ADMIN_CREATE_STAFF: creates employee profile")
    void createStaff_success() throws Exception {
        when(adminUserService.createStaff(any())).thenReturn(new EmployeeProfileResponse(17L, 4L));

        mockMvc.perform(post("/api/v1/admin/staff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"person_id\":17,\"branch_id\":4}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.person_id").value(17))
                .andExpect(jsonPath("$.data.branch_id").value(4));
    }

    @Test
    @DisplayName("ADMIN_LIST_STAFF: filters by branch")
    void listStaff_success() throws Exception {
        when(adminUserService.listStaff(4L, "Nguyễn", 1, 20))
                .thenReturn(new AdminPageResponse<>(List.of(
                        new AdminStaffResponse(17L, "Nguyễn Văn A", "0911111111", 4L, "Hà Nội")),
                        1, 20, 1, 1));

        mockMvc.perform(get("/api/v1/admin/staff")
                        .param("branch_id", "4")
                        .param("keyword", "Nguyễn"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].branch_name").value("Hà Nội"));
    }

    @Test
    @DisplayName("ADMIN_GET_STAFF: returns employee details")
    void getStaff_success() throws Exception {
        when(adminUserService.getStaff(17L))
                .thenReturn(new AdminStaffResponse(17L, "Nguyễn Văn A", "0911111111", 4L, "Hà Nội"));

        mockMvc.perform(get("/api/v1/admin/staff/17"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.person_id").value(17))
                .andExpect(jsonPath("$.data.branch_name").value("Hà Nội"));
    }

    @Test
    @DisplayName("ADMIN_UPDATE_STAFF: changes the assigned branch")
    void updateStaff_success() throws Exception {
        when(adminUserService.updateStaff(any(Long.class), any()))
                .thenReturn(new UpdatedAdminStaffResponse(17L, 5L, "Hồ Chí Minh"));

        mockMvc.perform(put("/api/v1/admin/staff/17")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"branch_id\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.branch_id").value(5));
    }

    @Test
    @DisplayName("ADMIN_CREATE_USER: rejects missing required fields")
    void createUser_missingRequiredField() throws Exception {
        mockMvc.perform(post("/api/v1/admin/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"person_id\":17,\"role_id\":2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("2001"));
    }

    @Test
    @DisplayName("ADMIN_DELETE_USER: returns 404 when account does not exist")
    void deactivateUser_notFound() throws Exception {
        doThrow(new AppException(ErrorCode.USER_ACCOUNT_NOT_FOUND))
                .when(adminUserService).deactivateUser(999L);

        mockMvc.perform(delete("/api/v1/admin/users/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("3007"));
    }
}
