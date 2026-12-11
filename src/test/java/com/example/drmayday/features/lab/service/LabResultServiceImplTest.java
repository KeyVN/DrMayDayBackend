package com.example.drmayday.features.lab.service;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.entity.AcuteClinicalTestResult;
import com.example.drmayday.entity.ChronicClinicalTestResult;
import com.example.drmayday.entity.ClinicalTestResult;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.MedicalVisit;
import com.example.drmayday.features.lab.dto.LabResultResponse;
import com.example.drmayday.features.lab.dto.UpsertLabResultsRequest;
import com.example.drmayday.features.lab.service.impl.LabResultServiceImpl;
import com.example.drmayday.repository.AcuteClinicalTestResultRepository;
import com.example.drmayday.repository.ChronicClinicalTestResultRepository;
import com.example.drmayday.repository.ClinicalTestResultRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.MedicalVisitRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LabResultServiceImplTest {

    private static final long RECORD_ID = 1L;
    private static final long VISIT_ID = 10L;
    private static final long RESULT_ID = 500L;
    private static final long PATIENT_ID = 5L;

    @Mock private MedicalRecordRepository medicalRecordRepository;
    @Mock private MedicalVisitRepository medicalVisitRepository;
    @Mock private ClinicalTestResultRepository clinicalTestResultRepository;
    @Mock private AcuteClinicalTestResultRepository acuteRepository;
    @Mock private ChronicClinicalTestResultRepository chronicRepository;

    @InjectMocks private LabResultServiceImpl service;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    // ── Fixtures ──

    private void givenVisit(String type) {
        when(medicalRecordRepository.findByIdForUpdate(RECORD_ID)).thenReturn(Optional.of(
                MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(PATIENT_ID).medicalRecordType(type).build()));
        when(medicalVisitRepository.findById(VISIT_ID)).thenReturn(Optional.of(visit(type)));
    }

    private static MedicalVisit visit(String type) {
        return MedicalVisit.builder().medicalVisitId(VISIT_ID).medicalRecordId(RECORD_ID).medicalRecordType(type).build();
    }

    private static UpsertLabResultsRequest.UpsertLabResultsRequestBuilder request() {
        return UpsertLabResultsRequest.builder().recordId(RECORD_ID).phienKhamId(VISIT_ID);
    }

    private static ClinicalTestResult parent(String type) {
        return ClinicalTestResult.builder()
                .clinicalTestResultId(RESULT_ID).medicalVisitId(VISIT_ID).clinicalTestResultType(type)
                .crp(new BigDecimal("3.5")).build();
    }

    private void givenNoExistingResult() {
        when(clinicalTestResultRepository.findFirstByMedicalVisitIdOrderByClinicalTestResultIdAsc(VISIT_ID))
                .thenReturn(Optional.empty());
        when(clinicalTestResultRepository.saveAndFlush(any(ClinicalTestResult.class))).thenAnswer(inv -> {
            ClinicalTestResult p = inv.getArgument(0);
            p.setClinicalTestResultId(RESULT_ID);
            return p;
        });
    }

    private void givenExistingResult(String type) {
        when(clinicalTestResultRepository.findFirstByMedicalVisitIdOrderByClinicalTestResultIdAsc(VISIT_ID))
                .thenReturn(Optional.of(parent(type)));
        when(clinicalTestResultRepository.saveAndFlush(any(ClinicalTestResult.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private void loginAsPatient(long patientId) {
        UserPrincipal principal = UserPrincipal.create(patientId, patientId, "0912345678", "benh_nhan");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private void loginAsPatient(long userId, long personId, String role) {
        UserPrincipal principal = UserPrincipal.create(userId, personId, "0912345678", role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private static void assertError(ErrorCode expected, Executable call) {
        AppException ex = assertThrows(AppException.class, call);
        assertEquals(expected, ex.getErrorCode());
    }

    // ── LAB_UPSERT_LAB_RESULTS ──

    @Nested
    @DisplayName("LAB_UPSERT_LAB_RESULTS")
    class UpsertLabResults {

        @Test
        @DisplayName("[Happy Path] Creates acute result")
        void upsertLabResults_creates_acute_result() {
            givenVisit("CAP");
            givenNoExistingResult();
            when(acuteRepository.findById(RESULT_ID)).thenReturn(Optional.empty());
            when(acuteRepository.saveAndFlush(any(AcuteClinicalTestResult.class))).thenAnswer(inv -> {
                AcuteClinicalTestResult cap = inv.getArgument(0);
                cap.setNeutrophilToLymphocyteRatio(new BigDecimal("2.000000")); // computed by the DB
                return cap;
            });

            LabResultResponse res = service.upsertLabResults(request()
                    .wbc(new BigDecimal("8.1")).neu(new BigDecimal("4")).lym(new BigDecimal("2")).plt(new BigDecimal("250"))
                    .build());

            assertTrue(res.isCreated());
            assertEquals("CAP", res.getLoai());
            assertEquals(String.valueOf(RESULT_ID), res.getLabResultId());
            assertEquals(String.valueOf(RECORD_ID), res.getRecordId());
            assertEquals(new BigDecimal("4"), res.getNeu());
            assertEquals(new BigDecimal("2.000000"), res.getNlr());

            ArgumentCaptor<ClinicalTestResult> parent = ArgumentCaptor.forClass(ClinicalTestResult.class);
            verify(clinicalTestResultRepository).saveAndFlush(parent.capture());
            assertEquals("CAP", parent.getValue().getClinicalTestResultType());
            ArgumentCaptor<AcuteClinicalTestResult> cap = ArgumentCaptor.forClass(AcuteClinicalTestResult.class);
            verify(acuteRepository).saveAndFlush(cap.capture());
            assertEquals(RESULT_ID, cap.getValue().getClinicalTestResultId());
        }

        @Test
        @DisplayName("[Happy Path] Replaces existing result")
        void upsertLabResults_replaces_existing_result() {
            givenVisit("CAP");
            givenExistingResult("CAP");
            AcuteClinicalTestResult existingCap = AcuteClinicalTestResult.builder()
                    .clinicalTestResultId(RESULT_ID).lymphocytes(new BigDecimal("2")).build();
            when(acuteRepository.findById(RESULT_ID)).thenReturn(Optional.of(existingCap));
            when(acuteRepository.saveAndFlush(any(AcuteClinicalTestResult.class))).thenAnswer(inv -> inv.getArgument(0));

            LabResultResponse res = service.upsertLabResults(request().crp(new BigDecimal("12.5")).build());

            assertFalse(res.isCreated());
            assertEquals(new BigDecimal("12.5"), res.getCrp());
            // PUT replaces the result, so the subtype field that was not sent is cleared.
            assertNull(res.getLym());
        }

        @Test
        @DisplayName("[Alternate Path] Saves chronic result")
        void upsertLabResults_saves_chronic_result() {
            givenVisit("MAN");
            givenNoExistingResult();
            when(chronicRepository.findById(RESULT_ID)).thenReturn(Optional.empty());
            when(chronicRepository.saveAndFlush(any(ChronicClinicalTestResult.class))).thenAnswer(inv -> inv.getArgument(0));

            LabResultResponse res = service.upsertLabResults(request()
                    .testHuyetThanhTuThan("Chua lam").anaHep2("Am tinh").tsh(new BigDecimal("1.2")).build());

            assertTrue(res.isCreated());
            assertEquals("MAN", res.getLoai());
            assertEquals("Chua lam", res.getTestHuyetThanhTuThan());
            assertEquals(new BigDecimal("1.2"), res.getTsh());
            verify(acuteRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Alternate Path] Accepts asst with positive serum test")
        void upsertLabResults_accepts_asst_with_positive_serum_test() {
            givenVisit("MAN");
            givenNoExistingResult();
            when(chronicRepository.findById(RESULT_ID)).thenReturn(Optional.empty());
            when(chronicRepository.saveAndFlush(any(ChronicClinicalTestResult.class))).thenAnswer(inv -> inv.getArgument(0));

            LabResultResponse res = service.upsertLabResults(request()
                    .testHuyetThanhTuThan("Duong tinh").asstDuongKinhMm(new BigDecimal("5")).build());

            assertEquals(new BigDecimal("5"), res.getAsstDuongKinhMm());
        }

        @Test
        @DisplayName("[Unhappy Path] Chronic visit with acute fields")
        void upsertLabResults_chronic_visit_with_acute_fields() {
            givenVisit("MAN");

            AppException ex = assertThrows(AppException.class, () -> service.upsertLabResults(
                    request().lym(new BigDecimal("2")).neu(new BigDecimal("4")).build()));

            assertEquals(ErrorCode.LAB_RESULT_FIELD_TYPE_MISMATCH, ex.getErrorCode());
            assertTrue(ex.getMessage().contains("lym, neu"));
            verify(clinicalTestResultRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Acute visit with chronic fields")
        void upsertLabResults_acute_visit_with_chronic_fields() {
            givenVisit("CAP");

            assertError(ErrorCode.LAB_RESULT_FIELD_TYPE_MISMATCH,
                    () -> service.upsertLabResults(request().tsh(new BigDecimal("1")).build()));
        }

        @Test
        @DisplayName("[Unhappy Path] Asst without positive serum test")
        void upsertLabResults_asst_without_positive_serum_test() {
            givenVisit("MAN");

            assertError(ErrorCode.ASST_REQUIRES_POSITIVE_SERUM_TEST, () -> service.upsertLabResults(request()
                    .testHuyetThanhTuThan("Am tinh").asstDuongKinhMm(new BigDecimal("5")).build()));
        }

        @Test
        @DisplayName("[Unhappy Path] Negative value")
        void upsertLabResults_negative_value() {
            givenVisit("CAP");

            AppException ex = assertThrows(AppException.class,
                    () -> service.upsertLabResults(request().plt(new BigDecimal("-1")).build()));

            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, ex.getErrorCode());
            assertTrue(ex.getMessage().contains("plt"));
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid qualitative result")
        void upsertLabResults_invalid_qualitative_result() {
            givenVisit("MAN");

            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.upsertLabResults(request().batKetQua("Dương tính").build()));
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid ana hep2")
        void upsertLabResults_invalid_ana_hep2() {
            givenVisit("MAN");

            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.upsertLabResults(request().anaHep2("Chua lam").build()));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing record id")
        void upsertLabResults_missing_record_id() {
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    () -> service.upsertLabResults(request().recordId(null).build()));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing visit id")
        void upsertLabResults_missing_visit_id() {
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    () -> service.upsertLabResults(request().phienKhamId(null).build()));
        }

        @Test
        @DisplayName("[Exception Path] Record not found")
        void upsertLabResults_record_not_found() {
            when(medicalRecordRepository.findByIdForUpdate(RECORD_ID)).thenReturn(Optional.empty());

            assertError(ErrorCode.MEDICAL_RECORD_NOT_FOUND, () -> service.upsertLabResults(request().build()));
        }

        @Test
        @DisplayName("[Exception Path] Visit not in record")
        void upsertLabResults_visit_not_in_record() {
            when(medicalRecordRepository.findByIdForUpdate(RECORD_ID)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(PATIENT_ID).build()));
            MedicalVisit otherVisit = visit("CAP");
            otherVisit.setMedicalRecordId(2L);
            when(medicalVisitRepository.findById(VISIT_ID)).thenReturn(Optional.of(otherVisit));

            assertError(ErrorCode.EXAM_NOT_FOUND, () -> service.upsertLabResults(request().build()));
        }

        @Test
        @DisplayName("[Unhappy Path & Security] Closed record throws SLIDE_CONFLICT and unassigned doctor throws SLIDE_FORBIDDEN")
        void upsertLabResults_closedRecordOrUnassignedDoctor_throwsExpectedError() {
            when(medicalRecordRepository.findByIdForUpdate(RECORD_ID)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(PATIENT_ID).status("completed").build()));
            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.upsertLabResults(request().build()));

            loginAsPatient(30L, 42L, "DOCTOR");
            when(medicalRecordRepository.findByIdForUpdate(RECORD_ID)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(PATIENT_ID).status("in_progress").assignedDoctorId(99L).build()));
            assertError(ErrorCode.SLIDE_FORBIDDEN, () -> service.upsertLabResults(request().build()));
        }
    }

    // ── LAB_GET_LAB_RESULTS ──

    @Nested
    @DisplayName("LAB_GET_LAB_RESULTS")
    class GetLabResults {

        @Test
        @DisplayName("[Happy Path] Returns acute result")
        void getLabResults_returns_acute_result() {
            loginAsPatient(30L, 99L, "DOCTOR");
            when(clinicalTestResultRepository.findFirstByMedicalVisitIdOrderByClinicalTestResultIdAsc(VISIT_ID))
                    .thenReturn(Optional.of(parent("CAP")));
            when(medicalVisitRepository.findById(VISIT_ID)).thenReturn(Optional.of(visit("CAP")));
            when(acuteRepository.findById(RESULT_ID)).thenReturn(Optional.of(AcuteClinicalTestResult.builder()
                    .clinicalTestResultId(RESULT_ID).neutrophils(new BigDecimal("4")).lymphocytes(new BigDecimal("2"))
                    .neutrophilToLymphocyteRatio(new BigDecimal("2")).plateletToLymphocyteRatio(new BigDecimal("125"))
                    .build()));

            LabResultResponse res = service.getLabResults(VISIT_ID);

            assertEquals("CAP", res.getLoai());
            assertEquals(new BigDecimal("3.5"), res.getCrp());
            assertEquals(new BigDecimal("2"), res.getNlr());
            assertEquals(new BigDecimal("125"), res.getPlr());
            assertEquals(String.valueOf(RECORD_ID), res.getRecordId());
        }

        @Test
        @DisplayName("[Happy Path] Returns chronic result")
        void getLabResults_returns_chronic_result() {
            loginAsPatient(30L, 99L, "DOCTOR");
            when(clinicalTestResultRepository.findFirstByMedicalVisitIdOrderByClinicalTestResultIdAsc(VISIT_ID))
                    .thenReturn(Optional.of(parent("MAN")));
            when(medicalVisitRepository.findById(VISIT_ID)).thenReturn(Optional.of(visit("MAN")));
            when(chronicRepository.findById(RESULT_ID)).thenReturn(Optional.of(ChronicClinicalTestResult.builder()
                    .clinicalTestResultId(RESULT_ID).tsh(new BigDecimal("1.1")).anaHep2Result("Am tinh").build()));

            LabResultResponse res = service.getLabResults(VISIT_ID);

            assertEquals("MAN", res.getLoai());
            assertEquals(new BigDecimal("1.1"), res.getTsh());
            assertEquals("Am tinh", res.getAnaHep2());
            assertNull(res.getNlr());
        }

        @Test
        @DisplayName("[Exception Path] Result not found")
        void getLabResults_result_not_found() {
            when(clinicalTestResultRepository.findFirstByMedicalVisitIdOrderByClinicalTestResultIdAsc(VISIT_ID))
                    .thenReturn(Optional.empty());

            assertError(ErrorCode.LAB_RESULT_NOT_FOUND, () -> service.getLabResults(VISIT_ID));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing visit id")
        void getLabResults_missing_visit_id() {
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, () -> service.getLabResults(null));
        }

        @Test
        @DisplayName("[Exception Path] Patient reads another patients result")
        void getLabResults_patient_reads_another_patients_result() {
            loginAsPatient(99L);
            when(clinicalTestResultRepository.findFirstByMedicalVisitIdOrderByClinicalTestResultIdAsc(VISIT_ID))
                    .thenReturn(Optional.of(parent("CAP")));
            when(medicalVisitRepository.findById(VISIT_ID)).thenReturn(Optional.of(visit("CAP")));
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(PATIENT_ID).build()));

            assertError(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, () -> service.getLabResults(VISIT_ID));
        }

        @Test
        @DisplayName("[Happy Path] Patient with personId != userId reads own result via personId")
        void getLabResults_patientWithDistinctPersonId_readsOwnResult() {
            loginAsPatient(500L, PATIENT_ID, "PATIENT");
            when(clinicalTestResultRepository.findFirstByMedicalVisitIdOrderByClinicalTestResultIdAsc(VISIT_ID))
                    .thenReturn(Optional.of(parent("CAP")));
            when(medicalVisitRepository.findById(VISIT_ID)).thenReturn(Optional.of(visit("CAP")));
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(PATIENT_ID).build()));
            when(acuteRepository.findById(RESULT_ID)).thenReturn(Optional.empty());

            LabResultResponse res = service.getLabResults(VISIT_ID);

            assertEquals("CAP", res.getLoai());
            assertEquals(String.valueOf(RECORD_ID), res.getRecordId());
        }

        @Test
        @DisplayName("[Exception Path] Patient whose userId matches owner but personId differs is rejected with 3106")
        void getLabResults_patientWithMatchingUserIdButDifferentPersonId_rejected3106() {
            loginAsPatient(PATIENT_ID, 999L, "PATIENT");
            when(clinicalTestResultRepository.findFirstByMedicalVisitIdOrderByClinicalTestResultIdAsc(VISIT_ID))
                    .thenReturn(Optional.of(parent("CAP")));
            when(medicalVisitRepository.findById(VISIT_ID)).thenReturn(Optional.of(visit("CAP")));
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(PATIENT_ID).build()));

            assertError(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, () -> service.getLabResults(VISIT_ID));
        }

        @Test
        @DisplayName("[Exception Path] Unprivileged custom role cannot read another patient's lab result")
        void getLabResults_unprivilegedCustomRole_rejected3106() {
            loginAsPatient(500L, 999L, "guest");
            when(clinicalTestResultRepository.findFirstByMedicalVisitIdOrderByClinicalTestResultIdAsc(VISIT_ID))
                    .thenReturn(Optional.of(parent("CAP")));
            when(medicalVisitRepository.findById(VISIT_ID)).thenReturn(Optional.of(visit("CAP")));
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(PATIENT_ID).build()));

            assertError(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, () -> service.getLabResults(VISIT_ID));
        }
    }
}
