package com.example.drmayday.features.medicalrecord.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.medicalrecord.dto.AddVitalSignsRequest;
import com.example.drmayday.features.medicalrecord.dto.VitalSignsResponse;
import com.example.drmayday.features.medicalrecord.service.VitalSignsService;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class VitalSignsControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private VitalSignsService vitalSignsService;

    @InjectMocks
    private VitalSignsController vitalSignsController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(vitalSignsController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_ADD_VITAL_SIGNS")
    class AddVitalSignsTests {

        @Test
        @DisplayName("[Happy Path] Valid vital signs return the created response")
        void addVitalSigns_validRequest_returnsCreatedResponse() throws Exception {
            AddVitalSignsRequest req = AddVitalSignsRequest.builder()
                    .examId("1")
                    .machLanPhut(80)
                    .huyetApTamThu(120)
                    .huyetApTamTruong(80)
                    .nhipThoLanPhut(18)
                    .spo2PhanTram(BigDecimal.valueOf(98))
                    .build();

            VitalSignsResponse response = VitalSignsResponse.builder()
                    .vitalSignId("10")
                    .examId("1")
                    .machLanPhut(80)
                    .huyetApTamThu(120)
                    .huyetApTamTruong(80)
                    .nhipThoLanPhut(18)
                    .spo2PhanTram(BigDecimal.valueOf(98))
                    .build();

            when(vitalSignsService.addVitalSigns(any(AddVitalSignsRequest.class)))
                    .thenReturn(response);

            mockMvc.perform(post("/api/v1/vital-signs")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.vital_sign_id").value("10"))
                    .andExpect(jsonPath("$.data.mach_lan_phut").value(80));
        }
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_GET_LIST_VITAL_SIGNS")
    class GetListVitalSignsTests {

        @Test
        @DisplayName("[Happy Path] Existing vital signs are returned for the exam")
        void getListVitalSigns_existingExam_returnsVitalSigns() throws Exception {
            VitalSignsResponse item = VitalSignsResponse.builder()
                    .vitalSignId("10")
                    .examId("1")
                    .machLanPhut(80)
                    .build();

            when(vitalSignsService.getListVitalSigns("1"))
                    .thenReturn(List.of(item));

            mockMvc.perform(get("/api/v1/vital-signs").param("exam_id", "1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data").isArray())
                    .andExpect(jsonPath("$.data[0].vital_sign_id").value("10"));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing exam_id returns required-parameter error")
        void getListVitalSigns_missingExamId_returnsBadRequest() throws Exception {
            when(vitalSignsService.getListVitalSigns(null))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Missing required parameter: exam_id"));

            mockMvc.perform(get("/api/v1/vital-signs"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }
    }
}
