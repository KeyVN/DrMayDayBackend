package com.example.drmayday.features.doctor.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.features.doctor.dto.CreateDoctorPatientRequest;
import com.example.drmayday.features.doctor.dto.DoctorPatientPageResponse;
import com.example.drmayday.features.doctor.dto.DoctorPatientResponse;
import com.example.drmayday.features.doctor.service.DoctorPatientService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = DoctorPatientControllerTest.TestWebConfiguration.class)
class DoctorPatientControllerTest {

    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    @EnableMethodSecurity(prePostEnabled = true)
    @Import({DoctorPatientController.class, GlobalExceptionHandler.class})
    static class TestWebConfiguration {

        @Bean
        SecurityFilterChain doctorPatientTestSecurityFilterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                    .build();
        }
    }

    private static final String BASE_URL = "/api/v1/doctor/patients";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DoctorPatientService doctorPatientService;

    private static UserPrincipal doctorUser() {
        return UserPrincipal.create(2L, 20L, "0900000002", "bac_si");
    }

    private static UserPrincipal doctorEnglishUser() {
        return UserPrincipal.create(3L, 30L, "0900000003", "DOCTOR");
    }

    private static UserPrincipal adminUser() {
        return UserPrincipal.create(1L, 10L, "0900000001", "admin");
    }

    private static UserPrincipal patientUser() {
        return UserPrincipal.create(4L, 40L, "0912345678", "benh_nhan");
    }

    private static UserPrincipal patientEnglishUser() {
        return UserPrincipal.create(5L, 50L, "0912345679", "PATIENT");
    }

    private static DoctorPatientResponse samplePatient() {
        return new DoctorPatientResponse(
                "15",
                "Nguyễn Văn An",
                "0901234501",
                "male",
                1985,
                "Khac",
                "Kinh",
                "12 Lý Thường Kiệt",
                "Phường Hàng Bài",
                "Hà Nội",
                "Công ty Xây dựng Sông Đà",
                "DN4012345678901",
                LocalDate.of(2027, 12, 31),
                "Nguyễn Thị Lan",
                "0909888701",
                true,
                OffsetDateTime.parse("2026-01-10T08:00:00Z"));
    }

    @Nested
    @DisplayName("DOCPAT01_SEARCH")
    class SearchPatientsEndpointTests {

        @Test
        @DisplayName("[Happy Path] DOCTOR filters by keyword, gender, min_year, max_year and receives Slide page JSON")
        void searchPatients_doctorWithFilters_returns200() throws Exception {
            when(doctorPatientService.searchPatients(2, 5, "An", "male", 1980, 1995))
                    .thenReturn(new DoctorPatientPageResponse(List.of(samplePatient()), 2, 5, 6L, 2));

            mockMvc.perform(get(BASE_URL)
                            .with(user(doctorUser()))
                            .param("page", "2")
                            .param("limit", "5")
                            .param("keyword", "An")
                            .param("gender", "male")
                            .param("min_year", "1980")
                            .param("max_year", "1995"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.page").value(2))
                    .andExpect(jsonPath("$.data.limit").value(5))
                    .andExpect(jsonPath("$.data.total_records").value(6))
                    .andExpect(jsonPath("$.data.total_pages").value(2))
                    .andExpect(jsonPath("$.data.items[0].id").value("15"))
                    .andExpect(jsonPath("$.data.items[0].full_name").value("Nguyễn Văn An"))
                    .andExpect(jsonPath("$.data.items[0].phone").value("0901234501"))
                    .andExpect(jsonPath("$.data.items[0].gender").value("male"))
                    .andExpect(jsonPath("$.data.items[0].year_of_birth").value(1985))
                    .andExpect(jsonPath("$.data.items[0].career").value("Khac"))
                    .andExpect(jsonPath("$.data.items[0].hamlet_address").value("12 Lý Thường Kiệt"))
                    .andExpect(jsonPath("$.data.items[0].commune_address").value("Phường Hàng Bài"))
                    .andExpect(jsonPath("$.data.items[0].city_address").value("Hà Nội"))
                    .andExpect(jsonPath("$.data.items[0].work_place").value("Công ty Xây dựng Sông Đà"))
                    .andExpect(jsonPath("$.data.items[0].health_insurance_number").value("DN4012345678901"))
                    .andExpect(jsonPath("$.data.items[0].health_insurance_validate").value("2027-12-31"))
                    .andExpect(jsonPath("$.data.items[0].next_of_kin_name").value("Nguyễn Thị Lan"))
                    .andExpect(jsonPath("$.data.items[0].next_of_kin_phone").value("0909888701"))
                    .andExpect(jsonPath("$.data.items[0].first_visit").value(true))
                    .andExpect(jsonPath("$.data.items[0].created_at").exists());

            verify(doctorPatientService).searchPatients(2, 5, "An", "male", 1980, 1995);
        }

        @Test
        @DisplayName("[Happy Path] ADMIN role can search patients with default page=1 limit=10")
        void searchPatients_adminDefaultParams_returns200() throws Exception {
            when(doctorPatientService.searchPatients(1, 10, null, null, null, null))
                    .thenReturn(new DoctorPatientPageResponse(List.of(), 1, 10, 0L, 0));

            mockMvc.perform(get(BASE_URL).with(user(adminUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.page").value(1))
                    .andExpect(jsonPath("$.data.limit").value(10));
        }

        @Test
        @DisplayName("[Unhappy Path] PATIENT or BENH_NHAN role is forbidden with 403")
        void searchPatients_patientRole_returns403() throws Exception {
            mockMvc.perform(get(BASE_URL).with(user(patientUser())))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get(BASE_URL).with(user(patientEnglishUser())))
                    .andExpect(status().isForbidden());

            verify(doctorPatientService, never()).searchPatients(any(Integer.class), any(Integer.class), any(), any(), any(), any());
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid min_year > max_year returns 400 code 2003; non-numeric year returns 2002")
        void searchPatients_invalidQueryParams_returns400() throws Exception {
            when(doctorPatientService.searchPatients(1, 10, null, null, 2000, 1990))
                    .thenThrow(new AppException(ErrorCode.INVALID_PARAMETER_VALUE));

            mockMvc.perform(get(BASE_URL)
                            .with(user(doctorEnglishUser()))
                            .param("min_year", "2000")
                            .param("max_year", "1990"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"));

            mockMvc.perform(get(BASE_URL)
                            .with(user(doctorEnglishUser()))
                            .param("min_year", "abc"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2002"));
        }
    }

    @Nested
    @DisplayName("DOCPAT02_CREATE")
    class CreatePatientEndpointTests {

        @Test
        @DisplayName("[Happy Path] DOCTOR creates patient and receives 201 Created with code 1001")
        void createPatient_validRequest_returns201() throws Exception {
            when(doctorPatientService.createPatient(any(CreateDoctorPatientRequest.class)))
                    .thenReturn(samplePatient());

            mockMvc.perform(post(BASE_URL)
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "full_name": "Nguyễn Văn An",
                                      "phone": "0901234501",
                                      "gender": "male",
                                      "year_of_birth": 1985,
                                      "career": "Kỹ sư xây dựng",
                                      "ethnic": "Kinh",
                                      "hamlet_address": "12 Lý Thường Kiệt",
                                      "commune_address": "Phường Hàng Bài",
                                      "city_address": "Hà Nội",
                                      "work_place": "Công ty Xây dựng Sông Đà",
                                      "health_insurance_number": "DN4012345678901",
                                      "health_insurance_validate": "2027-12-31",
                                      "next_of_kin_name": "Nguyễn Thị Lan",
                                      "next_of_kin_phone": "0909888701",
                                      "first_visit": true
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.id").value("15"))
                    .andExpect(jsonPath("$.data.full_name").value("Nguyễn Văn An"))
                    .andExpect(jsonPath("$.data.year_of_birth").value(1985))
                    .andExpect(jsonPath("$.data.work_place").value("Công ty Xây dựng Sông Đà"))
                    .andExpect(jsonPath("$.data.first_visit").value(true));

            ArgumentCaptor<CreateDoctorPatientRequest> captor = ArgumentCaptor.forClass(CreateDoctorPatientRequest.class);
            verify(doctorPatientService).createPatient(captor.capture());
            assertThat(captor.getValue().career()).isEqualTo("Kỹ sư xây dựng");
            assertThat(captor.getValue().workPlace()).isEqualTo("Công ty Xây dựng Sông Đà");
            assertThat(captor.getValue().yearOfBirth()).isEqualTo(1985);
        }

        @Test
        @DisplayName("[Happy Path] ADMIN role can create patient -> 201 Created")
        void createPatient_adminRole_returns201() throws Exception {
            when(doctorPatientService.createPatient(any(CreateDoctorPatientRequest.class)))
                    .thenReturn(samplePatient());

            mockMvc.perform(post(BASE_URL)
                            .with(user(adminUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "full_name": "Nguyễn Văn An",
                                      "phone": "0901234501",
                                      "gender": "male",
                                      "year_of_birth": 1985
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"));
        }

        @Test
        @DisplayName("[Unhappy Path] PATIENT or BENH_NHAN role cannot create patient -> 403 Forbidden")
        void createPatient_patientRole_returns403() throws Exception {
            mockMvc.perform(post(BASE_URL)
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "full_name": "Nguyễn Văn An",
                                      "phone": "0901234501",
                                      "gender": "male",
                                      "year_of_birth": 1985
                                    }
                                    """))
                    .andExpect(status().isForbidden());

            verify(doctorPatientService, never()).createPatient(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing required fields -> 2001, bad phone -> 2004, duplicate -> 409 code 1010")
        void createPatient_validationAndConflictErrors_returnExpectedCodes() throws Exception {
            mockMvc.perform(post(BASE_URL)
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "full_name": "",
                                      "phone": "0901234501",
                                      "gender": "male",
                                      "year_of_birth": 1985
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));

            mockMvc.perform(post(BASE_URL)
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "full_name": "Nguyễn Văn An",
                                      "phone": "12345",
                                      "gender": "male",
                                      "year_of_birth": 1985
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2004"));

            mockMvc.perform(post(BASE_URL)
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "full_name": "Nguyễn Văn An",
                                      "phone": "0901234501",
                                      "gender": "male",
                                      "year_of_birth": 1985,
                                      "next_of_kin_phone": "09098"
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2004"));

            verify(doctorPatientService, never()).createPatient(any());

            when(doctorPatientService.createPatient(any()))
                    .thenThrow(new AppException(ErrorCode.SLIDE_CONFLICT));

            mockMvc.perform(post(BASE_URL)
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "full_name": "Nguyễn Văn An",
                                      "phone": "0901234501",
                                      "gender": "male",
                                      "year_of_birth": 1985
                                    }
                                    """))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("1010"));
        }
    }
}
