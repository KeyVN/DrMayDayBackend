package com.example.drmayday.features.stimulation.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.stimulation.dto.StimulationTestResultResponse;
import com.example.drmayday.features.stimulation.dto.StimulationTestSessionDetailResponse;
import com.example.drmayday.features.stimulation.dto.StimulationTestSessionResponse;
import com.example.drmayday.features.stimulation.dto.UpdateStimulationTestResultRequest;
import com.example.drmayday.features.stimulation.service.StimulationTestService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class StimulationTestControllerTest {

    private static final Long RECORD_ID = 2L;
    private static final Long EXAM_ID = 10L;
    private static final Long SESSION_ID = 55L;
    private static final Long RESULT_ID = 101L;

    private MockMvc mockMvc;

    @Mock
    private StimulationTestService stimulationTestService;

    @InjectMocks
    private StimulationTestController stimulationTestController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(stimulationTestController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Nested
    @DisplayName("STIM_TEST_SESSION_UPSERT")
    class UpsertSessionTests {

        @Test
        @DisplayName("[Happy Path] PUT uses record and exam path parameters with the English request contract")
        void upsertStimulationTestSession_validPathAndBody_returnsSavedSession() throws Exception {
            when(stimulationTestService.upsertSession(eq(RECORD_ID), eq(EXAM_ID), any()))
                    .thenReturn(StimulationTestSessionResponse.builder()
                            .stimulationTestSessionId(SESSION_ID)
                            .examId(EXAM_ID)
                            .antihistamineDiscontinued(true)
                            .antihistamineDiscontinuationDays(7)
                            .corticosteroidDiscontinued(false)
                            .build());

            mockMvc.perform(put("/api/v1/medical-records/{record_id}/exams/{exam_id}/stimulation-test-session",
                            RECORD_ID, EXAM_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "antihistamine_discontinued": true,
                                      "antihistamine_discontinuation_days": 7,
                                      "corticosteroid_discontinued": false,
                                      "corticosteroid_discontinuation_days": null
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.stimulation_test_session_id").value(SESSION_ID))
                    .andExpect(jsonPath("$.data.exam_id").value(EXAM_ID))
                    .andExpect(jsonPath("$.data.antihistamine_discontinuation_days").value(7));

            verify(stimulationTestService).upsertSession(eq(RECORD_ID), eq(EXAM_ID), any());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing body fields return the service validation error")
        void upsertStimulationTestSession_invalidBody_returnsBadRequest() throws Exception {
            when(stimulationTestService.upsertSession(eq(RECORD_ID), eq(EXAM_ID), any()))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER));

            mockMvc.perform(put("/api/v1/medical-records/{record_id}/exams/{exam_id}/stimulation-test-session",
                            RECORD_ID, EXAM_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }
    }

    @Nested
    @DisplayName("STIM_TEST_SESSION_GET")
    class GetSessionTests {

        @Test
        @DisplayName("[Happy Path] GET returns session information and result list")
        void getStimulationTestSession_validPath_returnsSessionDetails() throws Exception {
            when(stimulationTestService.getSessionDetail(RECORD_ID, EXAM_ID))
                    .thenReturn(StimulationTestSessionDetailResponse.builder()
                            .stimulationTestSessionId(SESSION_ID)
                            .examId(EXAM_ID)
                            .results(List.of(StimulationTestResultResponse.builder()
                                    .stimulationTestResultId(RESULT_ID)
                                    .testTypeId(4L)
                                    .testTypeName("Cold stimulation")
                                    .result("Duong tinh")
                                    .build()))
                            .build());

            mockMvc.perform(get("/api/v1/medical-records/{record_id}/exams/{exam_id}/stimulation-test-session",
                            RECORD_ID, EXAM_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.stimulation_test_session_id").value(SESSION_ID))
                    .andExpect(jsonPath("$.data.results[0].stimulation_test_result_id").value(RESULT_ID))
                    .andExpect(jsonPath("$.data.results[0].test_type_name").value("Cold stimulation"));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing session is returned as a not-found response")
        void getStimulationTestSession_sessionMissing_returnsNotFound() throws Exception {
            when(stimulationTestService.getSessionDetail(RECORD_ID, EXAM_ID))
                    .thenThrow(new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));

            mockMvc.perform(get("/api/v1/medical-records/{record_id}/exams/{exam_id}/stimulation-test-session",
                            RECORD_ID, EXAM_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("4001"));
        }
    }

    @Nested
    @DisplayName("STIM_TEST_RESULTS_BULK_CREATE")
    class CreateResultsTests {

        @Test
        @DisplayName("[Happy Path] POST accepts an items wrapper and returns created results")
        void createStimulationTestResults_itemsProvided_returnsCreatedResults() throws Exception {
            when(stimulationTestService.createResultsBulk(eq(RECORD_ID), eq(EXAM_ID), any()))
                    .thenReturn(List.of(StimulationTestResultResponse.builder()
                            .stimulationTestResultId(RESULT_ID)
                            .stimulationTestSessionId(SESSION_ID)
                            .testTypeId(4L)
                            .result("Duong tinh")
                            .numericThreshold(new BigDecimal("2.5"))
                            .unit("phut")
                            .build()));

            mockMvc.perform(post("/api/v1/medical-records/{record_id}/exams/{exam_id}/stimulation-test-session/results",
                            RECORD_ID, EXAM_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "items": [
                                        {
                                          "test_type_id": 4,
                                          "result": "Duong tinh",
                                          "numeric_threshold": 2.5,
                                          "unit": "phut"
                                        }
                                      ]
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data[0].stimulation_test_result_id").value(RESULT_ID))
                    .andExpect(jsonPath("$.data[0].numeric_threshold").value(2.5))
                    .andExpect(jsonPath("$.data[0].la_can_nguyen_khac").doesNotExist());
        }

        @Test
        @DisplayName("[Unhappy Path] Empty items returns a bad-request response")
        void createStimulationTestResults_emptyItems_returnsBadRequest() throws Exception {
            when(stimulationTestService.createResultsBulk(eq(RECORD_ID), eq(EXAM_ID), any()))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER));

            mockMvc.perform(post("/api/v1/medical-records/{record_id}/exams/{exam_id}/stimulation-test-session/results",
                            RECORD_ID, EXAM_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"items\": []}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }
    }

    @Nested
    @DisplayName("STIM_TEST_RESULT_UPDATE")
    class UpdateResultTests {

        @Test
        @DisplayName("[Happy Path] PUT accepts a partial update body")
        void updateStimulationTestResult_partialBody_returnsUpdatedResult() throws Exception {
            when(stimulationTestService.updateResult(eq(RESULT_ID), any()))
                    .thenReturn(StimulationTestResultResponse.builder()
                            .stimulationTestResultId(RESULT_ID)
                            .result("Am tinh")
                            .build());

            mockMvc.perform(put("/api/v1/stimulation-test-results/{stimulation_test_result_id}", RESULT_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"result\": \"Am tinh\", \"numeric_threshold\": null}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.result").value("Am tinh"));

            ArgumentCaptor<UpdateStimulationTestResultRequest> requestCaptor =
                    ArgumentCaptor.forClass(UpdateStimulationTestResultRequest.class);
            verify(stimulationTestService).updateResult(eq(RESULT_ID), requestCaptor.capture());
            assertTrue(requestCaptor.getValue().isNumericThresholdPresent());
            assertNull(requestCaptor.getValue().getNumericThreshold());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing update body returns a bad-request response")
        void updateStimulationTestResult_missingBody_returnsBadRequest() throws Exception {
            when(stimulationTestService.updateResult(eq(RESULT_ID), any()))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER));

            mockMvc.perform(put("/api/v1/stimulation-test-results/{stimulation_test_result_id}", RESULT_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }
    }

    @Nested
    @DisplayName("STIM_TEST_RESULT_DELETE")
    class DeleteResultTests {

        @Test
        @DisplayName("[Happy Path] DELETE removes the requested result")
        void deleteStimulationTestResult_existingResult_returnsSuccess() throws Exception {
            doNothing().when(stimulationTestService).deleteResult(RESULT_ID);

            mockMvc.perform(delete("/api/v1/stimulation-test-results/{stimulation_test_result_id}", RESULT_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));
        }

        @Test
        @DisplayName("[Unhappy Path] Unknown result returns not found")
        void deleteStimulationTestResult_missingResult_returnsNotFound() throws Exception {
            doThrow(new AppException(ErrorCode.STIMULATION_TEST_RESULT_NOT_FOUND))
                    .when(stimulationTestService).deleteResult(RESULT_ID);

            mockMvc.perform(delete("/api/v1/stimulation-test-results/{stimulation_test_result_id}", RESULT_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("8304"));
        }
    }
}
