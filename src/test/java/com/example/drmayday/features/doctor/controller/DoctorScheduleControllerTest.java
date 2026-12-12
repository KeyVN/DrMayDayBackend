package com.example.drmayday.features.doctor.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.features.doctor.dto.DoctorScheduleItemResponse;
import com.example.drmayday.features.doctor.dto.DoctorScheduleResponse;
import com.example.drmayday.features.doctor.service.DoctorScheduleService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = DoctorScheduleControllerTest.TestWebConfiguration.class)
class DoctorScheduleControllerTest {

    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    @EnableMethodSecurity(prePostEnabled = true)
    @Import({DoctorScheduleController.class, GlobalExceptionHandler.class})
    static class TestWebConfiguration {

        @Bean
        SecurityFilterChain doctorScheduleTestSecurityFilterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                    .build();
        }
    }

    private static final String BASE_URL = "/api/v1/doctor/schedule";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DoctorScheduleService doctorScheduleService;

    private static UserPrincipal doctorUser() {
        return UserPrincipal.create(2L, 20L, "0900000002", "bac_si");
    }

    private static UserPrincipal adminUser() {
        return UserPrincipal.create(1L, 10L, "0900000001", "admin");
    }

    private static UserPrincipal patientUser() {
        return UserPrincipal.create(4L, 40L, "0912345678", "benh_nhan");
    }

    @Test
    @DisplayName("[Happy Path] DOCTOR receives snake_case schedule response with filter and date params")
    void getSchedule_doctorWithFilterAndDate_returns200() throws Exception {
        DoctorScheduleItemResponse item = new DoctorScheduleItemResponse(
                "schedule-10-202",
                "10",
                "202",
                "101",
                "Nguyễn Văn A",
                "follow_up",
                2,
                LocalDate.of(2026, 5, 11),
                null,
                "in_progress",
                "Tái khám CSU kiểm soát tốt",
                "MAN");

        when(doctorScheduleService.getSchedule("today", "2026-05-11"))
                .thenReturn(new DoctorScheduleResponse(LocalDate.of(2026, 5, 11), "today", 1, List.of(item)));

        mockMvc.perform(get(BASE_URL)
                        .with(user(doctorUser()))
                        .param("filter", "today")
                        .param("date", "2026-05-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data.reference_date").value("2026-05-11"))
                .andExpect(jsonPath("$.data.filter").value("today"))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value("schedule-10-202"))
                .andExpect(jsonPath("$.data.items[0].medical_record_id").value("10"))
                .andExpect(jsonPath("$.data.items[0].exam_id").value("202"))
                .andExpect(jsonPath("$.data.items[0].patient_id").value("101"))
                .andExpect(jsonPath("$.data.items[0].patient_name").value("Nguyễn Văn A"))
                .andExpect(jsonPath("$.data.items[0].visit_type").value("follow_up"))
                .andExpect(jsonPath("$.data.items[0].visit_number").value(2))
                .andExpect(jsonPath("$.data.items[0].scheduled_date").value("2026-05-11"))
                .andExpect(jsonPath("$.data.items[0].scheduled_time").value(nullValue()))
                .andExpect(jsonPath("$.data.items[0].status").value("in_progress"))
                .andExpect(jsonPath("$.data.items[0].diagnosis_summary").value("Tái khám CSU kiểm soát tốt"))
                .andExpect(jsonPath("$.data.items[0].record_type").value("MAN"));

        verify(doctorScheduleService).getSchedule("today", "2026-05-11");
    }

    @Test
    @DisplayName("[Happy Path] ADMIN uses default filter=all and date=null")
    void getSchedule_adminDefaultParams_returns200() throws Exception {
        when(doctorScheduleService.getSchedule("all", null))
                .thenReturn(new DoctorScheduleResponse(LocalDate.of(2026, 5, 11), "all", 0, List.of()));

        mockMvc.perform(get(BASE_URL).with(user(adminUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data.filter").value("all"))
                .andExpect(jsonPath("$.data.total").value(0));

        verify(doctorScheduleService).getSchedule("all", null);
    }

    @Test
    @DisplayName("[Security] PATIENT role receives 403 Forbidden")
    void getSchedule_patientRole_returns403() throws Exception {
        mockMvc.perform(get(BASE_URL).with(user(patientUser())))
                .andExpect(status().isForbidden());

        verify(doctorScheduleService, never()).getSchedule(any(), any());
    }

    @Test
    @DisplayName("[Unhappy Path] Invalid filter or date returns 400 code 2003")
    void getSchedule_invalidParams_returns400() throws Exception {
        when(doctorScheduleService.getSchedule("invalid", "bad-date"))
                .thenThrow(new AppException(ErrorCode.INVALID_PARAMETER_VALUE));

        mockMvc.perform(get(BASE_URL)
                        .with(user(doctorUser()))
                        .param("filter", "invalid")
                        .param("date", "bad-date"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("2003"));
    }
}
