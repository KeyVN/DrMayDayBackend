package com.example.drmayday.features.topology.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.topology.dto.ClinicResponse;
import com.example.drmayday.features.topology.dto.CreateClinicRequest;
import com.example.drmayday.features.topology.dto.UpdateClinicRequest;
import com.example.drmayday.features.topology.service.ClinicService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = ClinicControllerTest.TestWebConfiguration.class)
class ClinicControllerTest {

    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    @Import({ClinicController.class, GlobalExceptionHandler.class})
    static class TestWebConfiguration {
        @Bean
        SecurityFilterChain testSecurityFilterChain(HttpSecurity http) throws Exception {
            return http.csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                    .build();
        }
    }

    private static final String BRANCH_CLINICS_URL = "/api/v1/branches/7/clinics";
    private static final String DEPARTMENT_CLINICS_URL = "/api/v1/departments/15/clinics";
    private static final String CLINIC_URL = "/api/v1/clinics/12";

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private ClinicService clinicService;

    private static ClinicResponse clinic() {
        return new ClinicResponse(12L, 7L, "Clinic A");
    }

    @Nested
    @DisplayName("TOPOLOGY_CREATE_CLINIC")
    class CreateClinic {
        @Test
        @DisplayName("[Happy Path] Valid branch and name — returns created clinic")
        void createClinic_validRequest_returnsCreatedClinic() throws Exception {
            when(clinicService.createClinic(org.mockito.ArgumentMatchers.eq(7L), any(CreateClinicRequest.class)))
                    .thenReturn(clinic());

            mockMvc.perform(post(BRANCH_CLINICS_URL).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"clinic_name\":\"Clinic A\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.clinic_id").value(12))
                    .andExpect(jsonPath("$.data.branch_id").value(7))
                    .andExpect(jsonPath("$.data.clinic_name").value("Clinic A"));
        }

        @Test
        @DisplayName("[Happy Path] Optional department_id provided — returns clinic linked to department")
        void createClinic_withDepartmentId_returnsDepartmentId() throws Exception {
            when(clinicService.createClinic(org.mockito.ArgumentMatchers.eq(7L), any(CreateClinicRequest.class)))
                    .thenReturn(new ClinicResponse(12L, 7L, 15L, "Clinic A"));

            mockMvc.perform(post(BRANCH_CLINICS_URL).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"clinic_name\":\"Clinic A\",\"department_id\":15}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.clinic_id").value(12))
                    .andExpect(jsonPath("$.data.branch_id").value(7))
                    .andExpect(jsonPath("$.data.department_id").value(15));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing clinic name — returns required-parameter error")
        void createClinic_missingName_returnsBadRequest() throws Exception {
            mockMvc.perform(post(BRANCH_CLINICS_URL).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
            verify(clinicService, never()).createClinic(org.mockito.ArgumentMatchers.anyLong(), any());
        }

        @Test
        @DisplayName("[Unhappy Path] Duplicate clinic name — returns conflict")
        void createClinic_duplicateName_returnsConflict() throws Exception {
            when(clinicService.createClinic(org.mockito.ArgumentMatchers.eq(7L), any(CreateClinicRequest.class)))
                    .thenThrow(new AppException(ErrorCode.CLINIC_NAME_ALREADY_EXISTS));

            mockMvc.perform(post(BRANCH_CLINICS_URL).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"clinic_name\":\"Clinic A\"}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("2104"));
        }

        @Test
        @DisplayName("[Exception Path] Service fails — returns standard server error")
        void createClinic_serviceFailure_returnsServerError() throws Exception {
            when(clinicService.createClinic(org.mockito.ArgumentMatchers.eq(7L), any(CreateClinicRequest.class)))
                    .thenThrow(new IllegalStateException("service unavailable"));

            mockMvc.perform(post(BRANCH_CLINICS_URL).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"clinic_name\":\"Clinic A\"}"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("9999"));
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_LIST_CLINICS")
    class ListClinics {
        @Test
        @DisplayName("[Happy Path] Clinics exist — returns list for branch")
        void listClinics_existingClinics_returnsList() throws Exception {
            when(clinicService.listClinics(7L)).thenReturn(List.of(clinic()));

            mockMvc.perform(get(BRANCH_CLINICS_URL))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[0].clinic_id").value(12))
                    .andExpect(jsonPath("$.data[0].branch_id").value(7));
            verify(clinicService).listClinics(7L);
        }

        @Test
        @DisplayName("[Happy Path] department_id query param — delegates to filtered service")
        void listClinics_withDepartmentParam_returnsFilteredClinics() throws Exception {
            when(clinicService.listClinics(7L, 15L))
                    .thenReturn(List.of(new ClinicResponse(12L, 7L, 15L, "Clinic A")));

            mockMvc.perform(get(BRANCH_CLINICS_URL).param("department_id", "15"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[0].clinic_id").value(12))
                    .andExpect(jsonPath("$.data[0].department_id").value(15));
            verify(clinicService).listClinics(7L, 15L);
        }

        @Test
        @DisplayName("[Happy Path] List clinics by department endpoint — returns clinics")
        void listClinicsByDepartment_validDepartment_returnsClinics() throws Exception {
            when(clinicService.listClinicsByDepartment(15L))
                    .thenReturn(List.of(new ClinicResponse(12L, 7L, 15L, "Clinic A")));

            mockMvc.perform(get(DEPARTMENT_CLINICS_URL))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[0].clinic_id").value(12))
                    .andExpect(jsonPath("$.data[0].department_id").value(15));
            verify(clinicService).listClinicsByDepartment(15L);
        }

        @Test
        @DisplayName("[Unhappy Path] List clinics by missing department — returns code 2006")
        void listClinicsByDepartment_missingDepartment_returnsNotFound() throws Exception {
            when(clinicService.listClinicsByDepartment(15L))
                    .thenThrow(new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy khoa"));

            mockMvc.perform(get(DEPARTMENT_CLINICS_URL))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("2006"));
        }

        @Test
        @DisplayName("[Alternate Path] No clinics — returns empty array")
        void listClinics_noClinics_returnsEmptyArray() throws Exception {
            when(clinicService.listClinics(7L)).thenReturn(List.of());

            mockMvc.perform(get(BRANCH_CLINICS_URL))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data").isEmpty());
        }

        @Test
        @DisplayName("[Unhappy Path] Branch not found — returns code 3020")
        void listClinics_missingBranch_returnsNotFound() throws Exception {
            when(clinicService.listClinics(7L)).thenThrow(new AppException(ErrorCode.BRANCH_NOT_FOUND));

            mockMvc.perform(get(BRANCH_CLINICS_URL))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("3020"));
        }

        @Test
        @DisplayName("[Exception Path] Service fails — returns standard server error")
        void listClinics_serviceFailure_returnsServerError() throws Exception {
            when(clinicService.listClinics(7L)).thenThrow(new IllegalStateException("service unavailable"));

            mockMvc.perform(get(BRANCH_CLINICS_URL))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("9999"));
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_GET_CLINIC")
    class GetClinic {
        @Test
        @DisplayName("[Happy Path] Clinic exists — returns details")
        void getClinic_existingClinic_returnsDetails() throws Exception {
            when(clinicService.getClinic(12L)).thenReturn(clinic());

            mockMvc.perform(get(CLINIC_URL))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.clinic_id").value(12))
                    .andExpect(jsonPath("$.data.clinic_name").value("Clinic A"));
        }

        @Test
        @DisplayName("[Unhappy Path] Clinic not found — returns code 3019")
        void getClinic_missingClinic_returnsNotFound() throws Exception {
            when(clinicService.getClinic(12L)).thenThrow(new AppException(ErrorCode.CLINIC_NOT_FOUND));

            mockMvc.perform(get(CLINIC_URL))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("3019"));
        }

        @Test
        @DisplayName("[Exception Path] Service fails — returns standard server error")
        void getClinic_serviceFailure_returnsServerError() throws Exception {
            when(clinicService.getClinic(12L)).thenThrow(new IllegalStateException("service unavailable"));

            mockMvc.perform(get(CLINIC_URL))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("9999"));
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_UPDATE_CLINIC")
    class UpdateClinic {
        @Test
        @DisplayName("[Happy Path] Valid new clinic name — returns updated clinic")
        void updateClinic_validRequest_returnsUpdatedClinic() throws Exception {
            when(clinicService.updateClinic(org.mockito.ArgumentMatchers.eq(12L), any(UpdateClinicRequest.class)))
                    .thenReturn(clinic());

            mockMvc.perform(put(CLINIC_URL).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"clinic_name\":\"Clinic A\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.clinic_name").value("Clinic A"));
        }

        @Test
        @DisplayName("[Happy Path] Valid clinic update with department_id — returns department_id")
        void updateClinic_withDepartmentId_returnsUpdatedClinic() throws Exception {
            when(clinicService.updateClinic(org.mockito.ArgumentMatchers.eq(12L), any(UpdateClinicRequest.class)))
                    .thenReturn(new ClinicResponse(12L, 7L, 15L, "Clinic A"));

            mockMvc.perform(put(CLINIC_URL).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"clinic_name\":\"Clinic A\",\"department_id\":15}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.clinic_name").value("Clinic A"))
                    .andExpect(jsonPath("$.data.department_id").value(15));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing name — returns required-parameter error")
        void updateClinic_missingName_returnsBadRequest() throws Exception {
            mockMvc.perform(put(CLINIC_URL).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
            verify(clinicService, never()).updateClinic(org.mockito.ArgumentMatchers.anyLong(), any());
        }

        @Test
        @DisplayName("[Unhappy Path] Duplicate clinic name — returns conflict")
        void updateClinic_duplicateName_returnsConflict() throws Exception {
            when(clinicService.updateClinic(org.mockito.ArgumentMatchers.eq(12L), any(UpdateClinicRequest.class)))
                    .thenThrow(new AppException(ErrorCode.CLINIC_NAME_ALREADY_EXISTS));

            mockMvc.perform(put(CLINIC_URL).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"clinic_name\":\"Clinic A\"}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("2104"));
        }

        @Test
        @DisplayName("[Exception Path] Service fails — returns standard server error")
        void updateClinic_serviceFailure_returnsServerError() throws Exception {
            when(clinicService.updateClinic(org.mockito.ArgumentMatchers.eq(12L), any(UpdateClinicRequest.class)))
                    .thenThrow(new IllegalStateException("service unavailable"));

            mockMvc.perform(put(CLINIC_URL).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"clinic_name\":\"Clinic B\"}"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("9999"));
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_DELETE_CLINIC")
    class DeleteClinic {
        @Test
        @DisplayName("[Happy Path] Clinic is unused — returns success")
        void deleteClinic_unusedClinic_returnsSuccess() throws Exception {
            mockMvc.perform(delete(CLINIC_URL))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));
            verify(clinicService).deleteClinic(12L);
        }

        @Test
        @DisplayName("[Unhappy Path] Clinic has exam sessions — returns conflict")
        void deleteClinic_referencedClinic_returnsConflict() throws Exception {
            doThrow(new AppException(ErrorCode.CLINIC_HAS_EXAM_SESSIONS)).when(clinicService).deleteClinic(12L);

            mockMvc.perform(delete(CLINIC_URL))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("2105"));
        }

        @Test
        @DisplayName("[Exception Path] Service fails — returns standard server error")
        void deleteClinic_serviceFailure_returnsServerError() throws Exception {
            doThrow(new IllegalStateException("service unavailable")).when(clinicService).deleteClinic(12L);

            mockMvc.perform(delete(CLINIC_URL))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("9999"));
        }
    }
}
