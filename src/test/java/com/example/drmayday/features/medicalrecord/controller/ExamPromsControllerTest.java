package com.example.drmayday.features.medicalrecord.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.features.medicalrecord.dto.PromsResultResponse;
import com.example.drmayday.features.medicalrecord.dto.UpsertPromsRequest;
import com.example.drmayday.features.medicalrecord.service.ExamService;
import com.example.drmayday.features.medicalrecord.service.PromsService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = ExamPromsControllerTest.TestWebConfiguration.class)
class ExamPromsControllerTest {

    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    @EnableMethodSecurity(prePostEnabled = true)
    @Import({ExamController.class, GlobalExceptionHandler.class})
    static class TestWebConfiguration {

        @Bean
        SecurityFilterChain examPromsTestSecurityFilterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                    .build();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ExamService examService;

    @MockitoBean
    private PromsService promsService;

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
    @DisplayName("[Security] PATIENT can GET /{exam_id}/proms but PUT returns 403 Forbidden")
    void patientCanGetButCannotPutProms() throws Exception {
        when(promsService.getExamProms(12L)).thenReturn(PromsResultResponse.builder()
                .promsResultId(3L)
                .examId(12L)
                .uctScore(11)
                .build());

        mockMvc.perform(get("/api/v1/exams/12/proms").with(user(patientUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data.uct_score").value(11));

        mockMvc.perform(put("/api/v1/exams/12/proms")
                        .with(user(patientUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"uct_score\":12}"))
                .andExpect(status().isForbidden());

        verify(promsService, never()).upsertExamProms(any(), any());
    }

    @Test
    @DisplayName("[Happy & Unhappy Paths] DOCTOR and ADMIN can PUT /{exam_id}/proms and error codes propagate")
    void doctorAndAdminCanPutAndErrorsPropagate() throws Exception {
        when(promsService.upsertExamProms(eq(12L), any(UpsertPromsRequest.class)))
                .thenReturn(PromsResultResponse.builder().promsResultId(9L).examId(12L).aectScore(12).build());

        mockMvc.perform(put("/api/v1/exams/12/proms")
                        .with(user(doctorUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aect_score\":12}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data.aect_score").value(12));

        when(promsService.upsertExamProms(eq(99L), any(UpsertPromsRequest.class)))
                .thenThrow(new AppException(ErrorCode.RECORD_TYPE_MISMATCH));

        mockMvc.perform(put("/api/v1/exams/99/proms")
                        .with(user(adminUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aect_score\":12}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("4008"));
    }
}
