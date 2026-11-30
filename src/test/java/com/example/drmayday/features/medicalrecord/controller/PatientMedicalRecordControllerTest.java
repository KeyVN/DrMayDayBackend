package com.example.drmayday.features.medicalrecord.controller;

import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.medicalrecord.dto.ExamHistoryResponse;
import com.example.drmayday.features.medicalrecord.dto.CreateMedicalRecordRequest;
import com.example.drmayday.features.medicalrecord.dto.MedicalRecordResponse;
import com.example.drmayday.features.medicalrecord.service.MedicalRecordService;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PatientMedicalRecordControllerTest {

    private MockMvc mockMvc;
    @Mock private MedicalRecordService medicalRecordService;
    @InjectMocks private PatientMedicalRecordController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_CREATE_MEDICAL_RECORD")
    class CreateMedicalRecordTests {
        @Test
        @DisplayName("[Happy Path] Path patient id and English request fields create the record")
        void createMedicalRecord_validRequest_usesPathPatientId() throws Exception {
            when(medicalRecordService.createMedicalRecord(any())).thenAnswer(invocation -> {
                CreateMedicalRecordRequest request = invocation.getArgument(0);
                org.junit.jupiter.api.Assertions.assertEquals(9L, request.getPatientId());
                org.junit.jupiter.api.Assertions.assertEquals("CAP", request.getLoaiBenhAn());
                return MedicalRecordResponse.builder().recordId(101L).patientId(9L).loaiBenhAn("CAP").build();
            });

            mockMvc.perform(post("/api/v1/patients/9/medical-records")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"record_type\":\"CAP\",\"status\":\"draft\",\"family_history\":\"Khong\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.record_id").value(101))
                    .andExpect(jsonPath("$.data.record_type").value("CAP"));
        }
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_GET_PATIENT_RECORD_HISTORY")
    class GetPatientRecordHistoryTests {
        @Test
        @DisplayName("[Happy Path] Patient history is returned using the specified patient id")
        void getPatientRecordHistory_existingPatient_returnsExamHistory() throws Exception {
            when(medicalRecordService.getPatientRecordHistory("9")).thenReturn(List.of(
                    ExamHistoryResponse.builder().recordId(101L).examId(12L).loaiBenhAn("CAP").build()));

            mockMvc.perform(get("/api/v1/patients/9/medical-records/history"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[0].record_id").value(101))
                    .andExpect(jsonPath("$.data[0].exam_id").value(12));
        }
    }
}
