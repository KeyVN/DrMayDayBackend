package com.example.drmayday.features.topology.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.features.security.JwtAuthenticationFilter;
import com.example.drmayday.features.security.JwtTokenProvider;
import com.example.drmayday.features.security.SecurityConfig;
import com.example.drmayday.features.topology.dto.CreateDepartmentRequest;
import com.example.drmayday.features.topology.dto.DepartmentResponse;
import com.example.drmayday.features.topology.dto.TopologyPageResponse;
import com.example.drmayday.features.topology.dto.UpdateDepartmentRequest;
import com.example.drmayday.features.topology.service.DepartmentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = DepartmentControllerTest.TestWebConfiguration.class)
class DepartmentControllerTest {

    @Configuration(proxyBeanMethods = false)
    @Import({DepartmentController.class, GlobalExceptionHandler.class, SecurityConfig.class, JwtAuthenticationFilter.class})
    static class TestWebConfiguration {
    }

    private static final String BRANCH_DEPARTMENTS_URL = "/api/v1/branches/7/departments";
    private static final String DEPARTMENT_URL = "/api/v1/departments/15";
    private static final OffsetDateTime TIMESTAMP = OffsetDateTime.parse("2026-12-10T01:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DepartmentService departmentService;

    @MockitoBean
    private JwtTokenProvider jwtTokenProvider;

    private static UserPrincipal adminUser() {
        return UserPrincipal.create(1L, 1L, "0900000001", "ADMIN");
    }

    private static UserPrincipal doctorUser() {
        return UserPrincipal.create(2L, 2L, "0900000002", "DOCTOR");
    }

    private static DepartmentResponse department(long id, boolean active) {
        return new DepartmentResponse(
                id,
                7L,
                "Khoa Da liễu",
                "Khám và điều trị da liễu",
                active,
                TIMESTAMP,
                TIMESTAMP);
    }

    @Nested
    @DisplayName("TOPOLOGY_CREATE_DEPARTMENT")
    class CreateDepartment {

        @Test
        @DisplayName("[Happy Path] ADMIN valid request — returns 201 and created department")
        void createDepartment_adminValid_returnsCreated() throws Exception {
            when(departmentService.createDepartment(eq(7L), any(CreateDepartmentRequest.class)))
                    .thenReturn(department(15L, true));

            mockMvc.perform(post(BRANCH_DEPARTMENTS_URL)
                            .with(user(adminUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name":"Khoa Da liễu","description":"Khám và điều trị da liễu","active":true}
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.department_id").value(15))
                    .andExpect(jsonPath("$.data.branch_id").value(7))
                    .andExpect(jsonPath("$.data.name").value("Khoa Da liễu"))
                    .andExpect(jsonPath("$.data.description").value("Khám và điều trị da liễu"))
                    .andExpect(jsonPath("$.data.active").value(true))
                    .andExpect(jsonPath("$.data.created_at").value("2026-12-10T01:00:00Z"))
                    .andExpect(jsonPath("$.data.updated_at").value("2026-12-10T01:00:00Z"));
        }

        @Test
        @DisplayName("[Security] Non-ADMIN role — returns 403 code 1009")
        void createDepartment_doctor_returnsForbidden() throws Exception {
            mockMvc.perform(post(BRANCH_DEPARTMENTS_URL)
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Khoa Da liễu\"}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));
            verifyNoInteractions(departmentService);
        }

        @Test
        @DisplayName("[Unhappy Path] Missing name — returns 400 code 2001")
        void createDepartment_missingName_returnsBadRequest() throws Exception {
            mockMvc.perform(post(BRANCH_DEPARTMENTS_URL)
                            .with(user(adminUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
            verify(departmentService, never()).createDepartment(any(), any());
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_LIST_DEPARTMENTS")
    class ListDepartments {

        @Test
        @DisplayName("[Happy Path] Authenticated user — returns paginated departments")
        void listDepartments_authenticated_returnsPage() throws Exception {
            when(departmentService.listDepartments(7L, true, "da", 1, 10))
                    .thenReturn(new TopologyPageResponse<>(List.of(department(15L, true)), 1, 10, 1, 1));

            mockMvc.perform(get(BRANCH_DEPARTMENTS_URL)
                            .with(user(doctorUser()))
                            .param("active", "true")
                            .param("keyword", "da")
                            .param("page", "1")
                            .param("page_size", "10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.items[0].department_id").value(15))
                    .andExpect(jsonPath("$.data.page").value(1))
                    .andExpect(jsonPath("$.data.total_items").value(1));
        }

        @Test
        @DisplayName("[Security] Unauthenticated user — returns 401")
        void listDepartments_unauthenticated_returnsUnauthorized() throws Exception {
            mockMvc.perform(get(BRANCH_DEPARTMENTS_URL))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("3003"));
            verifyNoInteractions(departmentService);
        }

        @Test
        @DisplayName("[Unhappy Path] Branch not found — returns 404 code 3020")
        void listDepartments_missingBranch_returnsNotFound() throws Exception {
            when(departmentService.listDepartments(7L, null, null, 1, 20))
                    .thenThrow(new AppException(ErrorCode.BRANCH_NOT_FOUND));

            mockMvc.perform(get(BRANCH_DEPARTMENTS_URL).with(user(doctorUser())))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("3020"));
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_GET_DEPARTMENT")
    class GetDepartment {

        @Test
        @DisplayName("[Happy Path] Authenticated user — returns department details")
        void getDepartment_existing_returnsDetails() throws Exception {
            when(departmentService.getDepartment(15L)).thenReturn(department(15L, true));

            mockMvc.perform(get(DEPARTMENT_URL).with(user(doctorUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.department_id").value(15))
                    .andExpect(jsonPath("$.data.name").value("Khoa Da liễu"));
        }

        @Test
        @DisplayName("[Unhappy Path] Department not found — returns 404 code 2006")
        void getDepartment_missing_returnsNotFound() throws Exception {
            when(departmentService.getDepartment(15L))
                    .thenThrow(new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy khoa"));

            mockMvc.perform(get(DEPARTMENT_URL).with(user(doctorUser())))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("2006"));
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_UPDATE_DEPARTMENT")
    class UpdateDepartment {

        @Test
        @DisplayName("[Happy Path] ADMIN valid update — returns updated department")
        void updateDepartment_adminValid_returnsUpdated() throws Exception {
            when(departmentService.updateDepartment(eq(15L), any(UpdateDepartmentRequest.class)))
                    .thenReturn(department(15L, false));

            mockMvc.perform(put(DEPARTMENT_URL)
                            .with(user(adminUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"active\":false}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.active").value(false));
        }

        @Test
        @DisplayName("[Security] Non-ADMIN role — returns 403 code 1009")
        void updateDepartment_doctor_returnsForbidden() throws Exception {
            mockMvc.perform(put(DEPARTMENT_URL)
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Khoa mới\"}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));
            verifyNoInteractions(departmentService);
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_DELETE_DEPARTMENT")
    class DeleteDepartment {

        @Test
        @DisplayName("[Happy Path] ADMIN deletes unused department — returns 200 code 1000")
        void deleteDepartment_adminUnused_returnsOk() throws Exception {
            mockMvc.perform(delete(DEPARTMENT_URL).with(user(adminUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));
            verify(departmentService).deleteDepartment(15L);
        }

        @Test
        @DisplayName("[Security] Non-ADMIN role — returns 403 code 1009")
        void deleteDepartment_doctor_returnsForbidden() throws Exception {
            mockMvc.perform(delete(DEPARTMENT_URL).with(user(doctorUser())))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));
            verifyNoInteractions(departmentService);
        }

        @Test
        @DisplayName("[Unhappy Path] Department has clinics — returns 409 code 1010")
        void deleteDepartment_hasClinics_returnsConflict() throws Exception {
            doThrow(new AppException(ErrorCode.SLIDE_CONFLICT, "Khoa vẫn còn phòng khám trực thuộc"))
                    .when(departmentService).deleteDepartment(15L);

            mockMvc.perform(delete(DEPARTMENT_URL).with(user(adminUser())))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("1010"));
        }
    }
}
