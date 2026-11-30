package com.example.drmayday.features.medicalrecord.controller;

import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.medicalrecord.dto.*;
import com.example.drmayday.features.medicalrecord.service.ExamService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ExamControllerTest {

    private MockMvc mockMvc;
    @Mock private ExamService examService;
    @InjectMocks private ExamController examController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(examController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_CREATE_EXAM")
    class CreateExamTests {
        @Test
        @DisplayName("[Happy Path] Valid exam request returns created exam")
        void createExam_validRequest_returnsCreated() throws Exception {
            when(examService.createExam(any(CreateExamRequest.class))).thenReturn(
                    ExamResponse.builder().examId(12L).recordId(3L).recordType("CAP").build());

            mockMvc.perform(post("/api/v1/exams")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"record_id\":3}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.exam_id").value(12))
                    .andExpect(jsonPath("$.data.record_type").value("CAP"));
        }
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_GET_LIST_EXAMS")
    class GetListExamsTests {
        @Test
        @DisplayName("[Happy Path] Existing record returns its exams")
        void getListExams_existingRecord_returnsList() throws Exception {
            when(examService.getListExams(3L)).thenReturn(List.of(
                    ExamSummaryResponse.builder().examId(12L).recordId(3L).recordType("CAP")
                            .doctor(ExamDoctorResponse.builder().doctorId(42L).doctorName("Doctor").build())
                            .build()));

            mockMvc.perform(get("/api/v1/exams").param("record_id", "3"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[0].exam_id").value(12))
                    .andExpect(jsonPath("$.data[0].doctor.doctor_id").value(42))
                    .andExpect(jsonPath("$.data[0].doctor_id").doesNotExist());
        }

        @Test
        @DisplayName("[Alternate Path] Pagination parameters return a page of exam summaries")
        void getListExams_paginationRequested_returnsPageContent() throws Exception {
            ExamSummaryResponse summary = ExamSummaryResponse.builder().examId(12L).recordId(3L).recordType("CAP").build();
            when(examService.getListExams(3L, 1, 1)).thenReturn(
                    new PageImpl<>(List.of(summary), PageRequest.of(0, 1), 1));

            mockMvc.perform(get("/api/v1/exams")
                            .param("record_id", "3")
                            .param("page", "1")
                            .param("page_size", "1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[0].exam_id").value(12));
        }
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_GET_EXAM_DETAILS")
    class GetExamDetailsTests {
        @Test
        @DisplayName("[Happy Path] Existing exam returns flattened exam and clinical findings")
        void getExamDetails_existingExam_returnsDetail() throws Exception {
            when(examService.getExamDetails(12L)).thenReturn(ExamDetailResponse.builder()
                    .examId(12L)
                    .recordId(3L)
                    .recordType("CAP")
                    .doctor(ExamDoctorResponse.builder().doctorId(42L).doctorName("Doctor").build())
                    .clinicalFindings(AcuteExamFindingsResponse.builder().examId(12L).loaiBenhAn("CAP").build())
                    .build());

            mockMvc.perform(get("/api/v1/exams/12"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.exam_id").value(12))
                    .andExpect(jsonPath("$.data.clinical_findings.record_type").value("CAP"));
        }
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_UPDATE_EXAM")
    class UpdateExamTests {
        @Test
        @DisplayName("[Happy Path] Valid exam changes return the updated exam")
        void updateExam_validRequest_returnsUpdatedExam() throws Exception {
            when(examService.updateExam(any(Long.class), any(UpdateExamRequest.class))).thenReturn(
                    ExamResponse.builder().examId(12L).recordId(3L).recordType("MAN").build());

            mockMvc.perform(put("/api/v1/exams/12")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"visit_summary\":\"Follow-up\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.exam_id").value(12))
                    .andExpect(jsonPath("$.data.record_type").value("MAN"));
        }
    }
}
