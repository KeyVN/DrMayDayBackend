package com.example.drmayday.features.stimulation.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.MedicalVisit;
import com.example.drmayday.entity.Person;
import com.example.drmayday.entity.ProvocationTestResult;
import com.example.drmayday.entity.ProvocationTestSession;
import com.example.drmayday.entity.ProvocationTestType;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.stimulation.dto.CreateStimulationTestResultsRequest;
import com.example.drmayday.features.stimulation.dto.StimulationTestResultInput;
import com.example.drmayday.features.stimulation.dto.StimulationTestResultResponse;
import com.example.drmayday.features.stimulation.dto.StimulationTestSessionDetailResponse;
import com.example.drmayday.features.stimulation.dto.StimulationTestSessionResponse;
import com.example.drmayday.features.stimulation.dto.UpsertStimulationTestSessionRequest;
import com.example.drmayday.features.stimulation.dto.UpdateStimulationTestResultRequest;
import com.example.drmayday.repository.ChronicVisitRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.MedicalVisitRepository;
import com.example.drmayday.repository.ProvocationTestResultRepository;
import com.example.drmayday.repository.ProvocationTestSessionRepository;
import com.example.drmayday.repository.ProvocationTestTypeRepository;
import com.example.drmayday.repository.UserAccountRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StimulationTestServiceImplTest {

    private static final Long RECORD_ID = 2L;
    private static final Long EXAM_ID = 10L;
    private static final Long SESSION_ID = 55L;
    private static final Long RESULT_ID = 101L;
    private static final Long PERSON_ID = 5L;

    @Mock private MedicalRecordRepository medicalRecordRepository;
    @Mock private MedicalVisitRepository medicalVisitRepository;
    @Mock private ChronicVisitRepository chronicVisitRepository;
    @Mock private ProvocationTestTypeRepository testTypeRepository;
    @Mock private ProvocationTestSessionRepository sessionRepository;
    @Mock private ProvocationTestResultRepository resultRepository;
    @Mock private UserAccountRepository userAccountRepository;

    @InjectMocks
    private StimulationTestServiceImpl stimulationService;

    @BeforeEach
    void setUpAdmin() {
        UserPrincipal principal = UserPrincipal.create(PERSON_ID, "0900000002", "admin");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    private void stubChronicExam() {
        when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(
                MedicalRecord.builder()
                        .medicalRecordId(RECORD_ID)
                        .patientId(20L)
                        .medicalRecordType("MAN")
                        .build()));
        when(medicalVisitRepository.findById(EXAM_ID)).thenReturn(Optional.of(
                MedicalVisit.builder()
                        .medicalVisitId(EXAM_ID)
                        .medicalRecordId(RECORD_ID)
                        .physicianId(PERSON_ID)
                        .medicalRecordType("MAN")
                        .build()));
        when(chronicVisitRepository.existsById(EXAM_ID)).thenReturn(true);
    }

    private UpsertStimulationTestSessionRequest validSessionRequest() {
        return UpsertStimulationTestSessionRequest.builder()
                .antihistamineDiscontinued(true)
                .antihistamineDiscontinuationDays(7)
                .corticosteroidDiscontinued(false)
                .build();
    }

    private void stubSession() {
        when(sessionRepository.findByMedicalVisitId(EXAM_ID)).thenReturn(Optional.of(
                ProvocationTestSession.builder()
                        .provocationTestSessionId(SESSION_ID)
                        .medicalVisitId(EXAM_ID)
                        .stoppedAntihistamines(true)
                        .histamineDiscontinuationDays(BigDecimal.valueOf(7))
                        .stoppedCorticosteroids(false)
                        .build()));
    }

    @Nested
    @DisplayName("STIM_TEST_SESSION_UPSERT")
    class UpsertSessionTests {

        @Test
        @DisplayName("[Happy Path] Creates a session for a matching MAN record and exam")
        void upsertSession_validManExam_savesDiscontinuationDetails() {
            stubChronicExam();
            when(sessionRepository.findByMedicalVisitId(EXAM_ID)).thenReturn(Optional.empty());
            when(sessionRepository.saveAndFlush(any(ProvocationTestSession.class))).thenAnswer(invocation -> {
                ProvocationTestSession session = invocation.getArgument(0);
                session.setProvocationTestSessionId(SESSION_ID);
                return session;
            });

            StimulationTestSessionResponse response = stimulationService.upsertSession(
                    RECORD_ID, EXAM_ID, validSessionRequest());

            assertEquals(SESSION_ID, response.getStimulationTestSessionId());
            assertEquals(EXAM_ID, response.getExamId());
            assertEquals(7, response.getAntihistamineDiscontinuationDays());
            assertFalse(response.getCorticosteroidDiscontinued());
        }

        @Test
        @DisplayName("[Alternate Path] Updates an existing session without changing its identity")
        void upsertSession_existingSession_updatesDetails() {
            stubChronicExam();
            ProvocationTestSession existing = ProvocationTestSession.builder()
                    .provocationTestSessionId(SESSION_ID)
                    .medicalVisitId(EXAM_ID)
                    .build();
            when(sessionRepository.findByMedicalVisitId(EXAM_ID)).thenReturn(Optional.of(existing));
            when(sessionRepository.saveAndFlush(existing)).thenReturn(existing);

            StimulationTestSessionResponse response = stimulationService.upsertSession(
                    RECORD_ID, EXAM_ID, validSessionRequest());

            assertEquals(SESSION_ID, response.getStimulationTestSessionId());
            assertEquals(BigDecimal.valueOf(7), existing.getHistamineDiscontinuationDays());
        }

        @Test
        @DisplayName("[Unhappy Path] Rejects mismatched record ownership and non-MAN exams")
        void upsertSession_recordMismatchOrWrongType_throwsDomainError() {
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(
                    MedicalRecord.builder()
                            .medicalRecordId(RECORD_ID)
                            .patientId(20L)
                            .medicalRecordType("MAN")
                            .build()));
            when(medicalVisitRepository.findById(EXAM_ID)).thenReturn(Optional.of(
                    MedicalVisit.builder()
                            .medicalVisitId(EXAM_ID)
                            .medicalRecordId(999L)
                            .medicalRecordType("MAN")
                            .build())).thenReturn(Optional.of(
                    MedicalVisit.builder()
                            .medicalVisitId(EXAM_ID)
                            .medicalRecordId(RECORD_ID)
                            .medicalRecordType("CAP")
                            .build()));
            AppException ownershipError = assertThrows(AppException.class, () ->
                    stimulationService.upsertSession(RECORD_ID, EXAM_ID, validSessionRequest()));
            assertEquals(ErrorCode.MEDICAL_RECORD_NOT_FOUND, ownershipError.getErrorCode());

            AppException typeError = assertThrows(AppException.class, () ->
                    stimulationService.upsertSession(RECORD_ID, EXAM_ID, validSessionRequest()));
            assertEquals(ErrorCode.RECORD_TYPE_MISMATCH, typeError.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Requires both flags and consistent non-negative day values")
        void upsertSession_invalidDiscontinuationValues_throwsValidationErrors() {
            stubChronicExam();
            UpsertStimulationTestSessionRequest missingDays = UpsertStimulationTestSessionRequest.builder()
                    .antihistamineDiscontinued(true)
                    .corticosteroidDiscontinued(false)
                    .build();
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, assertThrows(AppException.class, () ->
                    stimulationService.upsertSession(RECORD_ID, EXAM_ID, missingDays)).getErrorCode());

            UpsertStimulationTestSessionRequest extraDays = UpsertStimulationTestSessionRequest.builder()
                    .antihistamineDiscontinued(false)
                    .antihistamineDiscontinuationDays(1)
                    .corticosteroidDiscontinued(false)
                    .build();
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    stimulationService.upsertSession(RECORD_ID, EXAM_ID, extraDays)).getErrorCode());

            UpsertStimulationTestSessionRequest negativeDays = UpsertStimulationTestSessionRequest.builder()
                    .antihistamineDiscontinued(true)
                    .antihistamineDiscontinuationDays(-1)
                    .corticosteroidDiscontinued(false)
                    .build();
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    stimulationService.upsertSession(RECORD_ID, EXAM_ID, negativeDays)).getErrorCode());
        }
    }

    @Nested
    @DisplayName("STIM_TEST_SESSION_GET")
    class GetSessionTests {

        @Test
        @DisplayName("[Happy Path] Returns session fields and ordered result details")
        void getSessionDetail_existingSession_returnsSessionAndResults() {
            stubChronicExam();
            stubSession();
            when(resultRepository.findByProvocationTestSessionIdOrderByProvocationTestResultIdAsc(SESSION_ID))
                    .thenReturn(List.of(ProvocationTestResult.builder()
                            .provocationTestResultId(RESULT_ID)
                            .provocationTestSessionId(SESSION_ID)
                            .provocationTestTypeId(4L)
                            .testResult("Duong tinh")
                            .numericThreshold(new BigDecimal("2.5"))
                            .measurementUnit("phut")
                            .build()));
            when(testTypeRepository.findAllById(any()))
                    .thenReturn(List.of(ProvocationTestType.builder()
                            .provocationTestId(4L)
                            .testName("Cold stimulation")
                            .otherCause(false)
                            .build()));

            StimulationTestSessionDetailResponse response =
                    stimulationService.getSessionDetail(RECORD_ID, EXAM_ID);

            assertEquals(SESSION_ID, response.getStimulationTestSessionId());
            assertEquals(7, response.getAntihistamineDiscontinuationDays());
            assertEquals(1, response.getResults().size());
            assertEquals("Cold stimulation", response.getResults().get(0).getTestTypeName());
            assertEquals(new BigDecimal("2.5"), response.getResults().get(0).getNumericThreshold());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing session, exam, or patient ownership is rejected")
        void getSessionDetail_missingResourcesOrForeignPatient_throwsDomainError() {
            stubChronicExam();
            when(sessionRepository.findByMedicalVisitId(EXAM_ID)).thenReturn(Optional.empty());
            assertEquals(ErrorCode.MEDICAL_RECORD_NOT_FOUND, assertThrows(AppException.class, () ->
                    stimulationService.getSessionDetail(RECORD_ID, EXAM_ID)).getErrorCode());

            UserPrincipal patient = UserPrincipal.create(99L, "0999999999", "benh_nhan");
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(patient, null, patient.getAuthorities()));
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(
                    MedicalRecord.builder()
                            .medicalRecordId(RECORD_ID)
                            .patientId(20L)
                            .medicalRecordType("MAN")
                            .build()));
            when(userAccountRepository.findById(99L)).thenReturn(Optional.of(
                    UserAccount.builder()
                            .accountId(99L)
                            .person(Person.builder().personId(99L).build())
                            .build()));

            assertEquals(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, assertThrows(AppException.class, () ->
                    stimulationService.getSessionDetail(RECORD_ID, EXAM_ID)).getErrorCode());
        }
    }

    @Nested
    @DisplayName("STIM_TEST_RESULTS_BULK_CREATE")
    class CreateResultsTests {

        @Test
        @DisplayName("[Happy Path] Persists multiple results and derives other-cause from the catalog")
        void createResultsBulk_validItems_persistsResults() {
            stubChronicExam();
            stubSession();
            when(testTypeRepository.findById(4L)).thenReturn(Optional.of(
                    ProvocationTestType.builder()
                            .provocationTestId(4L)
                            .testName("Cold stimulation")
                            .otherCause(false)
                            .build()));
            when(testTypeRepository.findById(9L)).thenReturn(Optional.of(
                    ProvocationTestType.builder()
                            .provocationTestId(9L)
                            .testName("Other cause")
                            .otherCause(true)
                            .build()));
            when(resultRepository.saveAllAndFlush(anyList())).thenAnswer(invocation -> {
                List<ProvocationTestResult> results = invocation.getArgument(0);
                results.get(0).setProvocationTestResultId(RESULT_ID);
                results.get(1).setProvocationTestResultId(RESULT_ID + 1);
                return results;
            });
            CreateStimulationTestResultsRequest request = new CreateStimulationTestResultsRequest(List.of(
                    StimulationTestResultInput.builder()
                            .testTypeId(4L)
                            .result("Duong tinh")
                            .itchNrsScore(0)
                            .painNrsScore(10)
                            .burningNrsScore(5)
                            .build(),
                    StimulationTestResultInput.builder()
                            .testTypeId(9L)
                            .result("Am tinh")
                            .otherTriggerName("Vibration")
                            .textThreshold("No reaction")
                            .unit("diem")
                            .build()));

            List<StimulationTestResultResponse> response =
                    stimulationService.createResultsBulk(RECORD_ID, EXAM_ID, request);

            assertEquals(2, response.size());
            assertEquals(RESULT_ID, response.get(0).getStimulationTestResultId());
            assertEquals("Vibration", response.get(1).getOtherTriggerName());
            assertEquals(0, response.get(0).getItchNrsScore());
            assertEquals(10, response.get(0).getPainNrsScore());
        }

        @Test
        @DisplayName("[Unhappy Path] Rejects empty items, invalid threshold combinations, and NRS outside 0-10")
        void createResultsBulk_invalidItems_throwsValidationErrors() {
            stubChronicExam();
            stubSession();
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, assertThrows(AppException.class, () ->
                    stimulationService.createResultsBulk(RECORD_ID, EXAM_ID,
                            new CreateStimulationTestResultsRequest(List.of()))).getErrorCode());

            when(testTypeRepository.findById(4L)).thenReturn(Optional.of(
                    ProvocationTestType.builder()
                            .provocationTestId(4L)
                            .testName("Cold stimulation")
                            .otherCause(false)
                            .build()));
            StimulationTestResultInput bothThresholds = StimulationTestResultInput.builder()
                    .testTypeId(4L)
                    .result("Duong tinh")
                    .numericThreshold(BigDecimal.ONE)
                    .textThreshold("One")
                    .unit("phut")
                    .build();
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, assertThrows(AppException.class, () ->
                    stimulationService.createResultsBulk(RECORD_ID, EXAM_ID,
                            new CreateStimulationTestResultsRequest(List.of(bothThresholds))))
                    .getErrorCode());

            StimulationTestResultInput invalidScore = StimulationTestResultInput.builder()
                    .testTypeId(4L)
                    .result("Duong tinh")
                    .itchNrsScore(11)
                    .build();
            assertEquals(ErrorCode.SYMPTOM_SCORE_OUT_OF_RANGE, assertThrows(AppException.class, () ->
                    stimulationService.createResultsBulk(RECORD_ID, EXAM_ID,
                            new CreateStimulationTestResultsRequest(List.of(invalidScore))))
                    .getErrorCode());

            StimulationTestResultInput negativeScore = StimulationTestResultInput.builder()
                    .testTypeId(4L)
                    .result("Duong tinh")
                    .itchNrsScore(-1)
                    .build();
            assertEquals(ErrorCode.SYMPTOM_SCORE_OUT_OF_RANGE, assertThrows(AppException.class, () ->
                    stimulationService.createResultsBulk(RECORD_ID, EXAM_ID,
                            new CreateStimulationTestResultsRequest(List.of(negativeScore))))
                    .getErrorCode());

            StimulationTestResultInput thresholdWithoutUnit = StimulationTestResultInput.builder()
                    .testTypeId(4L)
                    .result("Duong tinh")
                    .numericThreshold(BigDecimal.ONE)
                    .build();
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, assertThrows(AppException.class, () ->
                    stimulationService.createResultsBulk(RECORD_ID, EXAM_ID,
                            new CreateStimulationTestResultsRequest(List.of(thresholdWithoutUnit))))
                    .getErrorCode());
        }

        @Test
        @DisplayName("[Exception Path] Propagates persistence failure without returning success-shaped data")
        void createResultsBulk_persistenceFails_propagatesException() {
            stubChronicExam();
            stubSession();
            when(testTypeRepository.findById(4L)).thenReturn(Optional.of(
                    ProvocationTestType.builder()
                            .provocationTestId(4L)
                            .testName("Cold stimulation")
                            .otherCause(false)
                            .build()));
            when(resultRepository.saveAllAndFlush(anyList()))
                    .thenThrow(new IllegalStateException("database unavailable"));

            CreateStimulationTestResultsRequest request = new CreateStimulationTestResultsRequest(
                    List.of(StimulationTestResultInput.builder()
                            .testTypeId(4L)
                            .result("Duong tinh")
                            .build()));

            assertThrows(IllegalStateException.class, () ->
                    stimulationService.createResultsBulk(RECORD_ID, EXAM_ID, request));
        }
    }

    @Nested
    @DisplayName("STIM_TEST_RESULT_UPDATE")
    class UpdateResultTests {

        @Test
        @DisplayName("[Happy Path] Applies only supplied fields and allows clearing nullable values")
        void updateResult_partialFieldsAndExplicitNull_updatesExistingResult() {
            stubChronicExam();
            ProvocationTestResult existing = ProvocationTestResult.builder()
                    .provocationTestResultId(RESULT_ID)
                    .provocationTestSessionId(SESSION_ID)
                    .provocationTestTypeId(4L)
                    .testResult("Duong tinh")
                    .numericThreshold(new BigDecimal("3.0"))
                    .measurementUnit("phut")
                    .build();
            when(resultRepository.findById(RESULT_ID)).thenReturn(Optional.of(existing));
            when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(
                    ProvocationTestSession.builder()
                            .provocationTestSessionId(SESSION_ID)
                            .medicalVisitId(EXAM_ID)
                            .build()));
            when(testTypeRepository.findById(4L)).thenReturn(Optional.of(
                    ProvocationTestType.builder()
                            .provocationTestId(4L)
                            .testName("Cold stimulation")
                            .otherCause(false)
                            .build()));
            when(resultRepository.saveAndFlush(existing)).thenReturn(existing);

            UpdateStimulationTestResultRequest request = new UpdateStimulationTestResultRequest();
            request.setResult("Am tinh");
            request.setNumericThreshold(null);
            request.setUnit(null);

            StimulationTestResultResponse response = stimulationService.updateResult(RESULT_ID, request);

            assertEquals("Am tinh", response.getResult());
            assertNull(response.getNumericThreshold());
            assertTrue(request.isNumericThresholdPresent());
        }

        @Test
        @DisplayName("[Unhappy Path] Rejects an unknown result")
        void updateResult_unknownResult_throwsNotFound() {
            when(resultRepository.findById(RESULT_ID)).thenReturn(Optional.empty());
            assertEquals(ErrorCode.STIMULATION_TEST_RESULT_NOT_FOUND, assertThrows(AppException.class, () ->
                    stimulationService.updateResult(RESULT_ID, new UpdateStimulationTestResultRequest()))
                    .getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Rejects an empty partial-update request")
        void updateResult_noFieldsProvided_throwsMissingParameter() {
            stubChronicExam();
            when(resultRepository.findById(RESULT_ID)).thenReturn(Optional.of(
                    ProvocationTestResult.builder()
                            .provocationTestResultId(RESULT_ID)
                            .provocationTestSessionId(SESSION_ID)
                            .provocationTestTypeId(4L)
                            .build()));
            when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(
                    ProvocationTestSession.builder()
                            .provocationTestSessionId(SESSION_ID)
                            .medicalVisitId(EXAM_ID)
                            .build()));
            UpdateStimulationTestResultRequest emptyRequest = new UpdateStimulationTestResultRequest();
            assertFalse(emptyRequest.hasUpdates());
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, assertThrows(AppException.class, () ->
                    stimulationService.updateResult(RESULT_ID, emptyRequest)).getErrorCode());
        }
    }

    @Nested
    @DisplayName("STIM_TEST_RESULT_DELETE")
    class DeleteResultTests {

        @Test
        @DisplayName("[Happy Path] Deletes an existing result after validating its exam")
        void deleteResult_existingResult_deletesItem() {
            stubChronicExam();
            when(resultRepository.findById(RESULT_ID)).thenReturn(Optional.of(
                    ProvocationTestResult.builder()
                            .provocationTestResultId(RESULT_ID)
                            .provocationTestSessionId(SESSION_ID)
                            .build()));
            when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(
                    ProvocationTestSession.builder()
                            .provocationTestSessionId(SESSION_ID)
                            .medicalVisitId(EXAM_ID)
                            .build()));

            stimulationService.deleteResult(RESULT_ID);

            verify(resultRepository).delete(any(ProvocationTestResult.class));
            verify(resultRepository).flush();
        }

        @Test
        @DisplayName("[Unhappy Path] Unknown result returns the stimulation-result not-found code")
        void deleteResult_unknownResult_throwsNotFound() {
            when(resultRepository.findById(RESULT_ID)).thenReturn(Optional.empty());

            assertEquals(ErrorCode.STIMULATION_TEST_RESULT_NOT_FOUND, assertThrows(AppException.class, () ->
                    stimulationService.deleteResult(RESULT_ID)).getErrorCode());
        }
    }
}
