package com.example.drmayday.features.medicalrecord.service;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.entity.ChronicVisit;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.MedicalVisit;
import com.example.drmayday.entity.PromsResult;
import com.example.drmayday.features.medicalrecord.dto.PromsResultResponse;
import com.example.drmayday.features.medicalrecord.dto.UpsertPromsRequest;
import com.example.drmayday.features.medicalrecord.service.impl.PromsServiceImpl;
import com.example.drmayday.repository.ChronicVisitRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.MedicalVisitRepository;
import com.example.drmayday.repository.PromsResultRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PromsServiceImplTest {

    @Mock
    private MedicalVisitRepository medicalVisitRepository;
    @Mock
    private MedicalRecordRepository medicalRecordRepository;
    @Mock
    private ChronicVisitRepository chronicVisitRepository;
    @Mock
    private PromsResultRepository promsResultRepository;

    @InjectMocks
    private PromsServiceImpl promsService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(Long userId, Long personId, String phone, String role) {
        UserPrincipal principal = UserPrincipal.create(userId, personId, phone, role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private MedicalVisit manVisit(Long examId, Long recordId) {
        return MedicalVisit.builder()
                .medicalVisitId(examId)
                .medicalRecordId(recordId)
                .medicalRecordType("MAN")
                .build();
    }

    private MedicalVisit capVisit(Long examId, Long recordId) {
        return MedicalVisit.builder()
                .medicalVisitId(examId)
                .medicalRecordId(recordId)
                .medicalRecordType("CAP")
                .build();
    }

    private MedicalRecord activeRecord(Long recordId, Long patientId, Long assignedDoctorId, String type) {
        return MedicalRecord.builder()
                .medicalRecordId(recordId)
                .patientId(patientId)
                .assignedDoctorId(assignedDoctorId)
                .medicalRecordType(type)
                .status("in_progress")
                .build();
    }

    @Nested
    @DisplayName("GET_EXAM_PROMS")
    class GetExamPromsTests {

        @Test
        @DisplayName("[Happy Path] MAN exam with no saved PROMs returns empty response")
        void getExamProms_manWithoutData_returnsEmpty() {
            authenticateAs(2L, 42L, "0900000002", "DOCTOR");
            when(medicalVisitRepository.findById(100L)).thenReturn(Optional.of(manVisit(100L, 10L)));
            when(medicalRecordRepository.findById(10L)).thenReturn(Optional.of(activeRecord(10L, 50L, 42L, "MAN")));
            when(promsResultRepository.findFirstByChronicVisitIdOrderByUpdatedAtDescPromsResultIdDesc(100L))
                    .thenReturn(Optional.empty());

            PromsResultResponse res = promsService.getExamProms(100L);

            assertEquals(100L, res.getExamId());
            assertNull(res.getPromsResultId());
            assertNull(res.getUctScore());
            assertNull(res.getAectScore());
            assertNull(res.getActLegacyScore());
            assertNull(res.getDlqiScore());
            assertNull(res.getCuQ2olScore());
            assertNull(res.getUpdatedAt());
        }

        @Test
        @DisplayName("[Happy Path] MAN exam with saved PROMs returns populated scores")
        void getExamProms_manWithData_returnsPopulated() {
            authenticateAs(4L, 50L, "0912345678", "PATIENT");
            OffsetDateTime updatedAt = OffsetDateTime.parse("2026-05-10T09:15:00Z");
            PromsResult saved = PromsResult.builder()
                    .promsResultId(7L)
                    .chronicVisitId(100L)
                    .uctScore((short) 12)
                    .aectScore((short) 10)
                    .actLegacyScore((short) 11)
                    .dlqiScore((short) 8)
                    .cuQ2olScore(new BigDecimal("35.50"))
                    .updatedAt(updatedAt)
                    .build();

            when(medicalVisitRepository.findById(100L)).thenReturn(Optional.of(manVisit(100L, 10L)));
            when(medicalRecordRepository.findById(10L)).thenReturn(Optional.of(activeRecord(10L, 50L, 42L, "MAN")));
            when(promsResultRepository.findFirstByChronicVisitIdOrderByUpdatedAtDescPromsResultIdDesc(100L))
                    .thenReturn(Optional.of(saved));

            PromsResultResponse res = promsService.getExamProms(100L);

            assertEquals(7L, res.getPromsResultId());
            assertEquals(100L, res.getExamId());
            assertEquals(12, res.getUctScore());
            assertEquals(10, res.getAectScore());
            assertEquals(11, res.getActLegacyScore());
            assertEquals(8, res.getDlqiScore());
            assertEquals(new BigDecimal("35.50"), res.getCuQ2olScore());
            assertEquals(updatedAt, res.getUpdatedAt());
        }

        @Test
        @DisplayName("[Alternate Path] CAP exam returns empty response without querying proms table")
        void getExamProms_capExam_returnsEmpty() {
            authenticateAs(2L, 42L, "0900000002", "DOCTOR");
            when(medicalVisitRepository.findById(101L)).thenReturn(Optional.of(capVisit(101L, 11L)));
            when(medicalRecordRepository.findById(11L)).thenReturn(Optional.of(activeRecord(11L, 50L, 42L, "CAP")));

            PromsResultResponse res = promsService.getExamProms(101L);

            assertEquals(101L, res.getExamId());
            assertNull(res.getPromsResultId());
            assertNull(res.getUctScore());
            verify(promsResultRepository, never()).findFirstByChronicVisitIdOrderByUpdatedAtDescPromsResultIdDesc(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing exam throws EXAM_NOT_FOUND 5008")
        void getExamProms_missingExam_throws5008() {
            when(medicalVisitRepository.findById(999L)).thenReturn(Optional.empty());

            AppException ex = assertThrows(AppException.class, () -> promsService.getExamProms(999L));
            assertEquals(ErrorCode.EXAM_NOT_FOUND, ex.getErrorCode());
            assertEquals("5008", ex.getErrorCode().getCode());
        }

        @Test
        @DisplayName("[Security] Patient reading another patient's exam throws CANNOT_ACCESS_ANOTHER_USER_DATA")
        void getExamProms_otherPatient_throwsForbidden() {
            authenticateAs(4L, 999L, "0912345678", "BENH_NHAN");
            when(medicalVisitRepository.findById(100L)).thenReturn(Optional.of(manVisit(100L, 10L)));
            when(medicalRecordRepository.findById(10L)).thenReturn(Optional.of(activeRecord(10L, 50L, 42L, "MAN")));

            AppException ex = assertThrows(AppException.class, () -> promsService.getExamProms(100L));
            assertEquals(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, ex.getErrorCode());
        }
    }

    @Nested
    @DisplayName("UPSERT_EXAM_PROMS")
    class UpsertExamPromsTests {

        @Test
        @DisplayName("[Happy Path] Creates ChronicVisit bridge if missing and inserts new PromsResult")
        void upsertExamProms_createNew_createsChronicVisitAndProms() {
            authenticateAs(2L, 42L, "0900000002", "DOCTOR");
            when(medicalVisitRepository.findById(100L)).thenReturn(Optional.of(manVisit(100L, 10L)));
            when(medicalRecordRepository.findById(10L)).thenReturn(Optional.of(activeRecord(10L, 50L, 42L, "MAN")));
            when(chronicVisitRepository.existsById(100L)).thenReturn(false);
            when(promsResultRepository.findFirstByChronicVisitIdOrderByUpdatedAtDescPromsResultIdDesc(100L))
                    .thenReturn(Optional.empty());
            when(promsResultRepository.saveAndFlush(any(PromsResult.class))).thenAnswer(inv -> {
                PromsResult entity = inv.getArgument(0);
                entity.setPromsResultId(55L);
                return entity;
            });

            UpsertPromsRequest request = new UpsertPromsRequest();
            request.setUctScore(14);
            request.setAectScore(12);
            request.setActLegacyScore(0);
            request.setDlqiScore(30);
            request.setCuQ2olScore(new BigDecimal("100.00"));

            PromsResultResponse res = promsService.upsertExamProms(100L, request);

            assertEquals(55L, res.getPromsResultId());
            assertEquals(100L, res.getExamId());
            assertEquals(14, res.getUctScore());
            assertEquals(12, res.getAectScore());
            assertEquals(0, res.getActLegacyScore());
            assertEquals(30, res.getDlqiScore());
            assertEquals(new BigDecimal("100.00"), res.getCuQ2olScore());
            assertNotNull(res.getUpdatedAt());

            ArgumentCaptor<ChronicVisit> chronicCaptor = ArgumentCaptor.forClass(ChronicVisit.class);
            verify(chronicVisitRepository).saveAndFlush(chronicCaptor.capture());
            assertEquals(100L, chronicCaptor.getValue().getMedicalVisitId());
            assertTrue(chronicCaptor.getValue().isNew());
        }

        @Test
        @DisplayName("[Happy Path] Partial update modifies only provided scores and preserves existing scores")
        void upsertExamProms_partialUpdate_preservesOtherScores() {
            authenticateAs(2L, 42L, "0900000002", "BAC_SI");
            PromsResult existing = PromsResult.builder()
                    .promsResultId(7L)
                    .chronicVisitId(100L)
                    .uctScore((short) 13)
                    .aectScore((short) 9)
                    .actLegacyScore((short) 10)
                    .dlqiScore((short) 6)
                    .cuQ2olScore(new BigDecimal("22.50"))
                    .updatedAt(OffsetDateTime.parse("2026-05-01T00:00:00Z"))
                    .build();

            when(medicalVisitRepository.findById(100L)).thenReturn(Optional.of(manVisit(100L, 10L)));
            when(medicalRecordRepository.findById(10L)).thenReturn(Optional.of(activeRecord(10L, 50L, 42L, "MAN")));
            when(chronicVisitRepository.existsById(100L)).thenReturn(true);
            when(promsResultRepository.findFirstByChronicVisitIdOrderByUpdatedAtDescPromsResultIdDesc(100L))
                    .thenReturn(Optional.of(existing));
            when(promsResultRepository.saveAndFlush(any(PromsResult.class))).thenAnswer(inv -> inv.getArgument(0));

            UpsertPromsRequest partial = new UpsertPromsRequest();
            partial.setAectScore(15);

            PromsResultResponse res = promsService.upsertExamProms(100L, partial);

            assertEquals(7L, res.getPromsResultId());
            assertEquals(13, res.getUctScore());
            assertEquals(15, res.getAectScore());
            assertEquals(10, res.getActLegacyScore());
            assertEquals(6, res.getDlqiScore());
            assertEquals(new BigDecimal("22.50"), res.getCuQ2olScore());
            verify(chronicVisitRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Happy Path] Explicit null clears targeted score while preserving unset fields")
        void upsertExamProms_explicitNull_clearsTargetScoreOnly() {
            authenticateAs(2L, 42L, "0900000002", "DOCTOR");
            PromsResult existing = PromsResult.builder()
                    .promsResultId(7L)
                    .chronicVisitId(100L)
                    .uctScore((short) 13)
                    .aectScore((short) 12)
                    .dlqiScore((short) 5)
                    .cuQ2olScore(new BigDecimal("18.00"))
                    .build();

            when(medicalVisitRepository.findById(100L)).thenReturn(Optional.of(manVisit(100L, 10L)));
            when(medicalRecordRepository.findById(10L)).thenReturn(Optional.of(activeRecord(10L, 50L, 42L, "MAN")));
            when(chronicVisitRepository.existsById(100L)).thenReturn(true);
            when(promsResultRepository.findFirstByChronicVisitIdOrderByUpdatedAtDescPromsResultIdDesc(100L))
                    .thenReturn(Optional.of(existing));
            when(promsResultRepository.saveAndFlush(any(PromsResult.class))).thenAnswer(inv -> inv.getArgument(0));

            UpsertPromsRequest clearUct = new UpsertPromsRequest();
            clearUct.setUctScore(null);

            PromsResultResponse res = promsService.upsertExamProms(100L, clearUct);

            assertNull(res.getUctScore());
            assertEquals(12, res.getAectScore());
            assertEquals(5, res.getDlqiScore());
            assertEquals(new BigDecimal("18.00"), res.getCuQ2olScore());
        }

        @Test
        @DisplayName("[Unhappy Path] Out-of-range scores throw INVALID_PARAMETER_VALUE 2003")
        void upsertExamProms_outOfRangeScores_throws2003() {
            authenticateAs(2L, 42L, "0900000002", "DOCTOR");
            when(medicalVisitRepository.findById(100L)).thenReturn(Optional.of(manVisit(100L, 10L)));
            when(medicalRecordRepository.findById(10L)).thenReturn(Optional.of(activeRecord(10L, 50L, 42L, "MAN")));

            UpsertPromsRequest badUctLow = new UpsertPromsRequest();
            badUctLow.setUctScore(-1);
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE,
                    assertThrows(AppException.class, () -> promsService.upsertExamProms(100L, badUctLow)).getErrorCode());

            UpsertPromsRequest badUctHigh = new UpsertPromsRequest();
            badUctHigh.setUctScore(17);
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE,
                    assertThrows(AppException.class, () -> promsService.upsertExamProms(100L, badUctHigh)).getErrorCode());

            UpsertPromsRequest badAect = new UpsertPromsRequest();
            badAect.setAectScore(17);
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE,
                    assertThrows(AppException.class, () -> promsService.upsertExamProms(100L, badAect)).getErrorCode());

            UpsertPromsRequest badAct = new UpsertPromsRequest();
            badAct.setActLegacyScore(-2);
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE,
                    assertThrows(AppException.class, () -> promsService.upsertExamProms(100L, badAct)).getErrorCode());

            UpsertPromsRequest badDlqi = new UpsertPromsRequest();
            badDlqi.setDlqiScore(31);
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE,
                    assertThrows(AppException.class, () -> promsService.upsertExamProms(100L, badDlqi)).getErrorCode());

            UpsertPromsRequest badCuLow = new UpsertPromsRequest();
            badCuLow.setCuQ2olScore(new BigDecimal("-0.01"));
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE,
                    assertThrows(AppException.class, () -> promsService.upsertExamProms(100L, badCuLow)).getErrorCode());

            UpsertPromsRequest badCuHigh = new UpsertPromsRequest();
            badCuHigh.setCuQ2olScore(new BigDecimal("100.01"));
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE,
                    assertThrows(AppException.class, () -> promsService.upsertExamProms(100L, badCuHigh)).getErrorCode());

            verify(promsResultRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Unhappy Path] CAP exam throws RECORD_TYPE_MISMATCH 4008")
        void upsertExamProms_capExam_throws4008() {
            authenticateAs(2L, 42L, "0900000002", "DOCTOR");
            when(medicalVisitRepository.findById(101L)).thenReturn(Optional.of(capVisit(101L, 11L)));

            UpsertPromsRequest req = new UpsertPromsRequest();
            req.setUctScore(10);

            AppException ex = assertThrows(AppException.class, () -> promsService.upsertExamProms(101L, req));
            assertEquals(ErrorCode.RECORD_TYPE_MISMATCH, ex.getErrorCode());
            assertEquals("4008", ex.getErrorCode().getCode());
            verify(promsResultRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Security] Non-assigned doctor throws SLIDE_FORBIDDEN 1009; ADMIN succeeds")
        void upsertExamProms_otherDoctorForbiddenAdminAllowed() {
            when(medicalVisitRepository.findById(100L)).thenReturn(Optional.of(manVisit(100L, 10L)));
            when(medicalRecordRepository.findById(10L)).thenReturn(Optional.of(activeRecord(10L, 50L, 99L, "MAN")));

            UpsertPromsRequest req = new UpsertPromsRequest();
            req.setUctScore(12);

            authenticateAs(2L, 42L, "0900000002", "DOCTOR");
            AppException ex = assertThrows(AppException.class, () -> promsService.upsertExamProms(100L, req));
            assertEquals(ErrorCode.SLIDE_FORBIDDEN, ex.getErrorCode());
            assertEquals("1009", ex.getErrorCode().getCode());

            authenticateAs(1L, 10L, "0900000001", "ADMIN");
            when(chronicVisitRepository.existsById(100L)).thenReturn(true);
            when(promsResultRepository.findFirstByChronicVisitIdOrderByUpdatedAtDescPromsResultIdDesc(100L))
                    .thenReturn(Optional.empty());
            when(promsResultRepository.saveAndFlush(any(PromsResult.class))).thenAnswer(inv -> inv.getArgument(0));

            PromsResultResponse res = promsService.upsertExamProms(100L, req);
            assertEquals(12, res.getUctScore());
        }

        @Test
        @DisplayName("[Unhappy Path] Completed or cancelled record throws SLIDE_CONFLICT 1010")
        void upsertExamProms_completedOrCancelledRecord_throws1010() {
            authenticateAs(2L, 42L, "0900000002", "DOCTOR");
            when(medicalVisitRepository.findById(100L)).thenReturn(Optional.of(manVisit(100L, 10L)));

            UpsertPromsRequest req = new UpsertPromsRequest();
            req.setUctScore(12);

            when(medicalRecordRepository.findById(10L)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(10L).medicalRecordType("MAN").status("completed").assignedDoctorId(42L).build()));
            AppException completedEx = assertThrows(AppException.class, () -> promsService.upsertExamProms(100L, req));
            assertEquals(ErrorCode.SLIDE_CONFLICT, completedEx.getErrorCode());
            assertEquals("1010", completedEx.getErrorCode().getCode());

            when(medicalRecordRepository.findById(10L)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(10L).medicalRecordType("MAN").status("cancelled").assignedDoctorId(42L).build()));
            AppException cancelledEx = assertThrows(AppException.class, () -> promsService.upsertExamProms(100L, req));
            assertEquals(ErrorCode.SLIDE_CONFLICT, cancelledEx.getErrorCode());
            assertEquals("1010", cancelledEx.getErrorCode().getCode());
        }
    }
}
