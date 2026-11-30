package com.example.drmayday.features.labrequest.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.features.labrequest.dto.CreateLabRequestPayload;
import com.example.drmayday.features.labrequest.dto.LabRequestItemResultResponse;
import com.example.drmayday.features.labrequest.dto.LabRequestRecordResponse;
import com.example.drmayday.features.labrequest.dto.UpdateLabResultRequest;
import com.example.drmayday.features.labrequest.service.LabRequestService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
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
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = LabRequestControllerTest.TestWebConfiguration.class)
class LabRequestControllerTest {

    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    @EnableMethodSecurity(prePostEnabled = true)
    @Import({LabRequestController.class, GlobalExceptionHandler.class})
    static class TestWebConfiguration {

        @Bean
        SecurityFilterChain labRequestTestSecurityFilterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                    .build();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LabRequestService labRequestService;

    private static UserPrincipal patientUser() {
        return UserPrincipal.create(50L, 9L, "0912345678", "benh_nhan");
    }

    private static UserPrincipal doctorUser() {
        return UserPrincipal.create(30L, 12L, "0900000002", "bac_si");
    }

    @Nested
    @DisplayName("LAB01_POST_LAB_REQUESTS")
    class CreateLabRequestTests {

        @Test
        @DisplayName("[Happy Path] POST /api/v1/lab-requests returns 201 (1001) matching Mobile LabRequestRecord")
        void createLabRequest_doctor_returns201() throws Exception {
            OffsetDateTime ts = OffsetDateTime.parse("2026-12-01T05:00:00Z");
            LabRequestRecordResponse response = LabRequestRecordResponse.builder()
                    .id("10")
                    .medicalRecordId("101")
                    .note("Kiểm tra dị ứng")
                    .createdAt(ts)
                    .items(List.of(
                            LabRequestItemResultResponse.builder()
                                    .id("21")
                                    .testName("IgE toàn phần")
                                    .description("Lấy máu buổi sáng")
                                    .resultId(null)
                                    .resultValue(null)
                                    .resultNote(null)
                                    .updatedAt(ts)
                                    .build()
                    ))
                    .build();

            when(labRequestService.createLabRequest(any(CreateLabRequestPayload.class))).thenReturn(response);

            mockMvc.perform(post("/api/v1/lab-requests")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "medical_record_id": "101",
                                      "note": "Kiểm tra dị ứng",
                                      "items": [
                                        {
                                          "test_name": "IgE toàn phần",
                                          "description": "Lấy máu buổi sáng"
                                        }
                                      ]
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.id").value("10"))
                    .andExpect(jsonPath("$.data.medical_record_id").value("101"))
                    .andExpect(jsonPath("$.data.note").value("Kiểm tra dị ứng"))
                    .andExpect(jsonPath("$.data.created_at").value("2026-12-01T05:00:00Z"))
                    .andExpect(jsonPath("$.data.items[0].id").value("21"))
                    .andExpect(jsonPath("$.data.items[0].test_name").value("IgE toàn phần"))
                    .andExpect(jsonPath("$.data.items[0].result_id").value(nullValue()))
                    .andExpect(jsonPath("$.data.items[0].updated_at").value("2026-12-01T05:00:00Z"));
        }

        @Test
        @DisplayName("[Security] POST /api/v1/lab-requests returns 403 code 1009 for PATIENT")
        void createLabRequest_patient_returns403Code1009() throws Exception {
            mockMvc.perform(post("/api/v1/lab-requests")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "medical_record_id": "101",
                                      "items": [{ "test_name": "CRP" }]
                                    }
                                    """))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));

            verifyNoInteractions(labRequestService);
        }

        @Test
        @DisplayName("[Unhappy Path] Validation errors return 400 code 2001 and service errors map 9994/1009/1010")
        void createLabRequest_validationAndErrors() throws Exception {
            mockMvc.perform(post("/api/v1/lab-requests")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "medical_record_id": "101",
                                      "items": []
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));

            mockMvc.perform(post("/api/v1/lab-requests")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "medical_record_id": "101",
                                      "items": [{ "test_name": "   " }]
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));

            when(labRequestService.createLabRequest(any(CreateLabRequestPayload.class)))
                    .thenThrow(new AppException(ErrorCode.SLIDE_NOT_FOUND));
            mockMvc.perform(post("/api/v1/lab-requests")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "medical_record_id": "999",
                                      "items": [{ "test_name": "CRP" }]
                                    }
                                    """))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("9994"));

            when(labRequestService.createLabRequest(any(CreateLabRequestPayload.class)))
                    .thenThrow(new AppException(ErrorCode.SLIDE_CONFLICT));
            mockMvc.perform(post("/api/v1/lab-requests")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "medical_record_id": "101",
                                      "items": [{ "test_name": "CRP" }]
                                    }
                                    """))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("1010"));

            when(labRequestService.createLabRequest(any(CreateLabRequestPayload.class)))
                    .thenThrow(new AppException(ErrorCode.SLIDE_FORBIDDEN));
            mockMvc.perform(post("/api/v1/lab-requests")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "medical_record_id": "101",
                                      "items": [{ "test_name": "CRP" }]
                                    }
                                    """))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));
        }
    }

    @Nested
    @DisplayName("LAB02_GET_LAB_REQUESTS_BY_MEDICAL_RECORD")
    class GetLabRequestsByMedicalRecordTests {

        @Test
        @DisplayName("[Happy Path] GET /api/v1/lab-requests/medical-record/{id} returns records and omits null updated_at")
        void getLabRequests_returnsListAndOmitsNullUpdatedAt() throws Exception {
            OffsetDateTime ts = OffsetDateTime.parse("2026-12-01T05:30:00Z");
            when(labRequestService.getLabRequestsByMedicalRecord("101")).thenReturn(List.of(
                    LabRequestRecordResponse.builder()
                            .id("10")
                            .medicalRecordId("101")
                            .note(null)
                            .createdAt(ts)
                            .items(List.of(
                                    LabRequestItemResultResponse.builder()
                                            .id("21")
                                            .testName("CRP")
                                            .description(null)
                                            .resultId("lab-res-21")
                                            .resultValue("4.2 mg/L")
                                            .resultNote("Bình thường")
                                            .updatedAt(ts)
                                            .build(),
                                    LabRequestItemResultResponse.builder()
                                            .id("22")
                                            .testName("TSH")
                                            .description("Theo dõi tuyến giáp")
                                            .resultId(null)
                                            .resultValue(null)
                                            .resultNote(null)
                                            .updatedAt(null)
                                            .build()
                            ))
                            .build()
            ));

            mockMvc.perform(get("/api/v1/lab-requests/medical-record/101").with(user(patientUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.length()").value(1))
                    .andExpect(jsonPath("$.data[0].id").value("10"))
                    .andExpect(jsonPath("$.data[0].created_at").value("2026-12-01T05:30:00Z"))
                    .andExpect(jsonPath("$.data[0].items[0].result_id").value("lab-res-21"))
                    .andExpect(jsonPath("$.data[0].items[0].result_value").value("4.2 mg/L"))
                    .andExpect(jsonPath("$.data[0].items[0].updated_at").value("2026-12-01T05:30:00Z"))
                    .andExpect(jsonPath("$.data[0].items[1].result_id").value(nullValue()))
                    .andExpect(jsonPath("$.data[0].items[1].updated_at").doesNotExist());

            mockMvc.perform(get("/api/v1/lab-requests/medical-record/101").with(user(doctorUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].id").value("10"));
        }

        @Test
        @DisplayName("[Unhappy Path] Forbidden returns 1009 and missing record returns 9994")
        void getLabRequests_errors() throws Exception {
            when(labRequestService.getLabRequestsByMedicalRecord("101"))
                    .thenThrow(new AppException(ErrorCode.SLIDE_FORBIDDEN));
            mockMvc.perform(get("/api/v1/lab-requests/medical-record/101").with(user(patientUser())))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));

            when(labRequestService.getLabRequestsByMedicalRecord("999"))
                    .thenThrow(new AppException(ErrorCode.SLIDE_NOT_FOUND));
            mockMvc.perform(get("/api/v1/lab-requests/medical-record/999").with(user(doctorUser())))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("9994"));
        }
    }

    @Nested
    @DisplayName("PUT_LAB_REQUEST_ITEM_RESULT")
    class UpdateLabResultTests {

        @Test
        @DisplayName("[Happy Path] PUT /api/v1/lab-requests/items/{id}/result accepts optional lab_request_item_id and returns 200")
        void updateLabResult_acceptsOptionalLabRequestItemIdAndReturns200() throws Exception {
            OffsetDateTime ts = OffsetDateTime.parse("2026-12-01T06:00:00Z");
            when(labRequestService.updateLabResult(eq("21"), any(UpdateLabResultRequest.class)))
                    .thenReturn(LabRequestItemResultResponse.builder()
                            .id("21")
                            .testName("CRP")
                            .resultId("lab-res-21")
                            .resultValue("5.8 mg/L")
                            .resultNote("Hơi tăng")
                            .updatedAt(ts)
                            .build());

            String fullMobilePayload = """
                    {
                      "lab_request_item_id": "21",
                      "result_value": "5.8 mg/L",
                      "result_note": "Hơi tăng"
                    }
                    """;

            JsonMapper strictMapper = JsonMapper.builder()
                    .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .build();
            UpdateLabResultRequest parsed = strictMapper.readValue(fullMobilePayload, UpdateLabResultRequest.class);
            assertThat(parsed.getLabRequestItemId()).isEqualTo("21");
            assertThat(parsed.getResultValue()).isEqualTo("5.8 mg/L");

            mockMvc.perform(put("/api/v1/lab-requests/items/21/result")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(fullMobilePayload))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.id").value("21"))
                    .andExpect(jsonPath("$.data.result_id").value("lab-res-21"))
                    .andExpect(jsonPath("$.data.result_value").value("5.8 mg/L"))
                    .andExpect(jsonPath("$.data.result_note").value("Hơi tăng"))
                    .andExpect(jsonPath("$.data.updated_at").value("2026-12-01T06:00:00Z"));

            verify(labRequestService).updateLabResult(eq("21"), any(UpdateLabResultRequest.class));
        }

        @Test
        @DisplayName("[Security & Unhappy Path] Patient forbidden 1009, blank result_value 2001, and 9994/1009/1010")
        void updateLabResult_securityAndErrors() throws Exception {
            mockMvc.perform(put("/api/v1/lab-requests/items/21/result")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "result_value": "Am tinh"
                                    }
                                    """))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));

            mockMvc.perform(put("/api/v1/lab-requests/items/21/result")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "result_value": "  "
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));

            when(labRequestService.updateLabResult(eq("999"), any(UpdateLabResultRequest.class)))
                    .thenThrow(new AppException(ErrorCode.SLIDE_NOT_FOUND));
            mockMvc.perform(put("/api/v1/lab-requests/items/999/result")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"result_value\":\"Am tinh\"}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("9994"));

            when(labRequestService.updateLabResult(eq("21"), any(UpdateLabResultRequest.class)))
                    .thenThrow(new AppException(ErrorCode.SLIDE_CONFLICT));
            mockMvc.perform(put("/api/v1/lab-requests/items/21/result")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"result_value\":\"Am tinh\"}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("1010"));

            when(labRequestService.updateLabResult(eq("21"), any(UpdateLabResultRequest.class)))
                    .thenThrow(new AppException(ErrorCode.SLIDE_FORBIDDEN));
            mockMvc.perform(put("/api/v1/lab-requests/items/21/result")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"result_value\":\"Am tinh\"}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));
        }
    }
}
