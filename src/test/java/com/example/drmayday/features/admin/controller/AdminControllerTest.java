package com.example.drmayday.features.admin.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.admin.dto.*;
import com.example.drmayday.features.admin.service.AdminService;
import com.example.drmayday.features.profile.dto.EmployeeProfileResponse;
import com.example.drmayday.features.profile.dto.PatientProfileResponse;
import com.example.drmayday.features.profile.dto.PersonProfileResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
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
class AdminControllerTest {

    private MockMvc mockMvc;

    @Mock
    private AdminService adminService;

    @InjectMocks
    private AdminController adminController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(adminController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }


    @Nested
    @DisplayName("ADMIN_CREATE_PERSON")
    class Api_ADMIN_CREATE_PERSON_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the person operation for a valid request")
        void createPerson_validRequest_returnsCreated() throws Exception {
            OffsetDateTime now = OffsetDateTime.parse("2026-10-11T10:00:00Z");
            when(adminService.createPerson(any())).thenReturn(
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
    }

    @Nested
    @DisplayName("ADMIN_LIST_PERSONS")
    class Api_ADMIN_LIST_PERSONS_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the persons operation for a keyword filter")
        void listPersons_keyword_returnsPage() throws Exception {
            when(adminService.listPersons("Nguyễn", 1, 20))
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
    }

    @Nested
    @DisplayName("ADMIN_GET_PERSON")
    class Api_ADMIN_GET_PERSON_Tests {

        @Test
        @DisplayName("[Unhappy Path] Exercises the person operation for a missing person")
        void getPerson_missingPerson_returnsNotFound() throws Exception {
            when(adminService.getPerson(999L)).thenThrow(new AppException(ErrorCode.PERSON_NOT_FOUND));

            mockMvc.perform(get("/api/v1/admin/persons/999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("3014"));
        }
    }

    @Nested
    @DisplayName("ADMIN_UPDATE_PERSON")
    class Api_ADMIN_UPDATE_PERSON_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the person operation for optional fields")
        void updatePerson_optionalFields_returnsUpdatedPerson() throws Exception {
            OffsetDateTime now = OffsetDateTime.parse("2026-10-11T10:00:00Z");
            when(adminService.updatePerson(any(Long.class), any())).thenReturn(
                    new PersonProfileResponse(17L, "Updated", null, null, "0911111111",
                            null, null, null, now, now));

            mockMvc.perform(put("/api/v1/admin/persons/17")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"full_name\":\"Updated\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.full_name").value("Updated"));
        }
    }

    @Nested
    @DisplayName("ADMIN_CREATE_USER")
    class Api_ADMIN_CREATE_USER_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the user operation for a valid request")
        void createUser_validRequest_returnsCreated() throws Exception {
            OffsetDateTime timestamp = OffsetDateTime.parse("2026-10-11T10:00:00Z");
            when(adminService.createUser(any())).thenReturn(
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
        @DisplayName("[Unhappy Path] Exercises the user operation for missing required fields")
        void createUser_missingRequiredFields_returnsBadRequest() throws Exception {
            mockMvc.perform(post("/api/v1/admin/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"person_id\":17,\"role_id\":2}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }
    }

    @Nested
    @DisplayName("ADMIN_LIST_USERS")
    class Api_ADMIN_LIST_USERS_Tests {

        @Test
        @DisplayName("[Alternate Path] Exercises the users operation for filters")
        void listUsers_filters_returnsPage() throws Exception {
            when(adminService.listUsers("doctor", 2L, true, 2, 10))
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
    }

    @Nested
    @DisplayName("ADMIN_GET_USER")
    class Api_ADMIN_GET_USER_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the user operation for an existing user")
        void getUser_existingUser_returnsDetails() throws Exception {
            when(adminService.getUser(3L)).thenReturn(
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
    }

    @Nested
    @DisplayName("ADMIN_UPDATE_USER")
    class Api_ADMIN_UPDATE_USER_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the user operation for a valid update")
        void updateUser_validUpdate_returnsUpdatedUser() throws Exception {
            when(adminService.updateUser(any(Long.class), any())).thenReturn(
                    new AdminUserUpdateResponse(3L, 17L, "doctor.new", 2L, false, null));

            mockMvc.perform(put("/api/v1/admin/users/3")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"doctor.new\",\"is_active\":false}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.username").value("doctor.new"))
                    .andExpect(jsonPath("$.data.is_active").value(false));
        }

        @Test
        @DisplayName("[Unhappy Path] Exercises the user operation for an empty body")
        void updateUser_emptyBody_returnsBadRequest() throws Exception {
            mockMvc.perform(put("/api/v1/admin/users/3")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }
    }

    @Nested
    @DisplayName("ADMIN_DELETE_USER")
    class Api_ADMIN_DELETE_USER_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the user operation for an existing user")
        void deactivateUser_existingUser_returnsSuccess() throws Exception {
            doNothing().when(adminService).deactivateUser(3L);

            mockMvc.perform(delete("/api/v1/admin/users/3"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));

            verify(adminService).deactivateUser(3L);
        }

        @Test
        @DisplayName("[Unhappy Path] Exercises the user operation for a missing user")
        void deactivateUser_missingUser_returnsNotFound() throws Exception {
            doThrow(new AppException(ErrorCode.USER_ACCOUNT_NOT_FOUND))
                    .when(adminService).deactivateUser(999L);

            mockMvc.perform(delete("/api/v1/admin/users/999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("3007"));
        }
    }

    @Nested
    @DisplayName("ADMIN_ASSIGN_USER_ROLE")
    class Api_ADMIN_ASSIGN_USER_ROLE_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the user role operation for a valid role")
        void assignUserRole_validRole_returnsAssignment() throws Exception {
            when(adminService.assignUserRole(3L, 4L))
                    .thenReturn(new AssignedUserRoleResponse(3L, 17L, 4L, "benh_nhan", null));

            mockMvc.perform(put("/api/v1/admin/users/3/role")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"role_id\":4}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.role_id").value(4))
                    .andExpect(jsonPath("$.data.role_name").value("benh_nhan"));
        }
    }

    @Nested
    @DisplayName("ADMIN_CREATE_PATIENT")
    class Api_ADMIN_CREATE_PATIENT_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the patient operation for a valid request")
        void createPatient_validRequest_returnsCreated() throws Exception {
            when(adminService.createPatient(any())).thenReturn(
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
    }

    @Nested
    @DisplayName("ADMIN_LIST_PATIENTS")
    class Api_ADMIN_LIST_PATIENTS_Tests {

        @Test
        @DisplayName("[Alternate Path] Exercises the patients operation for filters")
        void listPatients_filters_returnsPage() throws Exception {
            when(adminService.listPatients("HIS", "Nong dan", 1, 20))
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
    }

    @Nested
    @DisplayName("ADMIN_GET_PATIENT")
    class Api_ADMIN_GET_PATIENT_Tests {

        @Test
        @DisplayName("[Unhappy Path] Exercises the patient operation for a missing patient")
        void getPatient_missingPatient_returnsNotFound() throws Exception {
            when(adminService.getPatient(17L)).thenThrow(new AppException(ErrorCode.PATIENT_PROFILE_NOT_FOUND));

            mockMvc.perform(get("/api/v1/admin/patients/17"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("3009"));
        }
    }

    @Nested
    @DisplayName("ADMIN_UPDATE_PATIENT")
    class Api_ADMIN_UPDATE_PATIENT_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the patient operation for a valid update")
        void updatePatient_validUpdate_returnsUpdatedPatient() throws Exception {
            when(adminService.updatePatient(any(Long.class), any())).thenReturn(
                    new PatientProfileResponse(17L, "HIS-17", "Nong dan", "Kinh", "BHYT-17",
                            null, null, null));

            mockMvc.perform(put("/api/v1/admin/patients/17")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"occupation\":\"Nong dan\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.occupation").value("Nong dan"));
        }

        @Test
        @DisplayName("[Unhappy Path] Exercises the patient operation for an empty body")
        void updatePatient_emptyBody_returnsBadRequest() throws Exception {
            mockMvc.perform(put("/api/v1/admin/patients/17")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }
    }

    @Nested
    @DisplayName("ADMIN_CREATE_STAFF")
    class Api_ADMIN_CREATE_STAFF_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the staff operation for a valid request")
        void createStaff_validRequest_returnsCreated() throws Exception {
            when(adminService.createStaff(any())).thenReturn(new EmployeeProfileResponse(17L, 4L));

            mockMvc.perform(post("/api/v1/admin/staff")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"person_id\":17,\"branch_id\":4}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.person_id").value(17))
                    .andExpect(jsonPath("$.data.branch_id").value(4));
        }
    }

    @Nested
    @DisplayName("ADMIN_LIST_STAFF")
    class Api_ADMIN_LIST_STAFF_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the staff operation for a branch filter")
        void listStaff_branchFilter_returnsPage() throws Exception {
            when(adminService.listStaff(4L, "Nguyễn", 1, 20))
                    .thenReturn(new AdminPageResponse<>(List.of(
                            new AdminStaffResponse(17L, "Nguyễn Văn A", "0911111111", 4L, "Hà Nội")),
                            1, 20, 1, 1));

            mockMvc.perform(get("/api/v1/admin/staff")
                            .param("branch_id", "4")
                            .param("keyword", "Nguyễn"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.items[0].branch_name").value("Hà Nội"));
        }
    }

    @Nested
    @DisplayName("ADMIN_GET_STAFF")
    class Api_ADMIN_GET_STAFF_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the staff operation for an existing staff member")
        void getStaff_existingStaff_returnsDetails() throws Exception {
            when(adminService.getStaff(17L))
                    .thenReturn(new AdminStaffResponse(17L, "Nguyễn Văn A", "0911111111", 4L, "Hà Nội"));

            mockMvc.perform(get("/api/v1/admin/staff/17"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.person_id").value(17))
                    .andExpect(jsonPath("$.data.branch_name").value("Hà Nội"));
        }
    }

    @Nested
    @DisplayName("ADMIN_UPDATE_STAFF")
    class Api_ADMIN_UPDATE_STAFF_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the staff operation for a valid branch")
        void updateStaff_validBranch_returnsUpdatedStaff() throws Exception {
            when(adminService.updateStaff(any(Long.class), any()))
                    .thenReturn(new UpdatedAdminStaffResponse(17L, 5L, "Hồ Chí Minh"));

            mockMvc.perform(put("/api/v1/admin/staff/17")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"branch_id\":5}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.branch_id").value(5));
        }
    }

}
