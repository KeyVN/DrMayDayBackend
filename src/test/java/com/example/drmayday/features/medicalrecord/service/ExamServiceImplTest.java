package com.example.drmayday.features.medicalrecord.service;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.entity.AcuteVisit;
import com.example.drmayday.entity.ChronicVisit;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.MedicalVisit;
import com.example.drmayday.features.medicalrecord.dto.CreateExamRequest;
import com.example.drmayday.features.medicalrecord.service.impl.ExamServiceImpl;
import com.example.drmayday.repository.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExamServiceImplTest {

    @Mock private MedicalVisitRepository visitRepository;
    @Mock private MedicalRecordRepository recordRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private ClinicRoomRepository clinicRoomRepository;
    @Mock private ExamFindingsService examFindingsService;
    @Mock private AcuteVisitRepository acuteVisitRepository;
    @Mock private ChronicVisitRepository chronicVisitRepository;
    @InjectMocks private ExamServiceImpl examService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_CREATE_EXAM")
    class CreateExamTests {
        @Test
        @DisplayName("[Happy Path] Missing visit number is generated and doctor comes from principal with CAP subtype bridge")
        void createExam_visitNumberMissing_generatesNextNumber() {
            UserPrincipal principal = UserPrincipal.create(5L, 42L, "doctor", "DOCTOR");
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
            when(recordRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(3L).medicalRecordType("CAP").build()));
            when(employeeRepository.existsById(42L)).thenReturn(true);
            when(visitRepository.findMaxVisitNumberByMedicalRecordId(3L)).thenReturn(2);
            when(visitRepository.existsByMedicalRecordIdAndVisitNumber(3L, 3)).thenReturn(false);
            when(visitRepository.saveAndFlush(any(MedicalVisit.class))).thenAnswer(invocation -> {
                MedicalVisit visit = invocation.getArgument(0);
                visit.setMedicalVisitId(12L);
                return visit;
            });

            CreateExamRequest request = new CreateExamRequest();
            request.setRecordId(3L);
            var response = examService.createExam(request);

            assertEquals(12L, response.getExamId());
            assertEquals(Integer.valueOf(3), response.getVisitNumber());
            assertEquals(42L, response.getDoctorId());
            verify(acuteVisitRepository).saveAndFlush(any(AcuteVisit.class));
            verify(chronicVisitRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Happy Path] MAN record exam also inserts ChronicVisit subtype row")
        void createExam_manRecord_createsChronicVisitSubtype() {
            UserPrincipal principal = UserPrincipal.create(5L, 42L, "doctor", "DOCTOR");
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
            when(recordRepository.findByIdForUpdate(4L)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(4L).medicalRecordType("MAN").build()));
            when(employeeRepository.existsById(42L)).thenReturn(true);
            when(visitRepository.findMaxVisitNumberByMedicalRecordId(4L)).thenReturn(0);
            when(visitRepository.existsByMedicalRecordIdAndVisitNumber(4L, 1)).thenReturn(false);
            when(visitRepository.saveAndFlush(any(MedicalVisit.class))).thenAnswer(invocation -> {
                MedicalVisit visit = invocation.getArgument(0);
                visit.setMedicalVisitId(20L);
                return visit;
            });

            CreateExamRequest request = new CreateExamRequest();
            request.setRecordId(4L);
            var response = examService.createExam(request);

            assertEquals(20L, response.getExamId());
            verify(chronicVisitRepository).saveAndFlush(any(ChronicVisit.class));
            verify(acuteVisitRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Duplicate visit number is rejected")
        void createExam_duplicateVisitNumber_throwsConflict() {
            UserPrincipal principal = UserPrincipal.create(5L, 42L, "doctor", "DOCTOR");
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
            when(recordRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(3L).medicalRecordType("CAP").build()));
            when(employeeRepository.existsById(42L)).thenReturn(true);
            when(visitRepository.existsByMedicalRecordIdAndVisitNumber(3L, 1)).thenReturn(true);

            CreateExamRequest request = new CreateExamRequest();
            request.setRecordId(3L);
            request.setVisitNumber(1);
            AppException exception = assertThrows(AppException.class, () -> examService.createExam(request));

            assertEquals(ErrorCode.DUPLICATE_EXAM_SEQUENCE, exception.getErrorCode());
            verify(visitRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Unhappy Path & Security] Closed record throws SLIDE_CONFLICT and unassigned doctor throws SLIDE_FORBIDDEN")
        void createExam_closedRecordOrUnassignedDoctor_throwsExpectedError() {
            UserPrincipal principal = UserPrincipal.create(5L, 42L, "doctor", "DOCTOR");
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));

            when(recordRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(3L).medicalRecordType("CAP").status("completed").build()));
            CreateExamRequest req = new CreateExamRequest();
            req.setRecordId(3L);
            assertEquals(ErrorCode.SLIDE_CONFLICT, assertThrows(AppException.class, () -> examService.createExam(req)).getErrorCode());

            when(recordRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(3L).medicalRecordType("CAP").status("in_progress").assignedDoctorId(99L).build()));
            assertEquals(ErrorCode.SLIDE_FORBIDDEN, assertThrows(AppException.class, () -> examService.createExam(req)).getErrorCode());
        }
    }

    @Nested
    @DisplayName("ENSURE_PRIMARY_VISIT_BRIDGE")
    class EnsurePrimaryVisitBridgeTests {

        @Test
        @DisplayName("[Happy Path] Creates visit #1 and AcuteVisit for CAP record when no visit exists")
        void ensurePrimaryVisitBridge_capRecordNoVisit_createsVisitAndAcuteSubtype() {
            when(recordRepository.findById(10L)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(10L).medicalRecordType("CAP").build()));
            when(visitRepository.findFirstByMedicalRecordIdOrderByVisitNumberDescMedicalVisitIdDesc(10L))
                    .thenReturn(Optional.empty());
            when(employeeRepository.existsById(42L)).thenReturn(true);
            when(visitRepository.saveAndFlush(any(MedicalVisit.class))).thenAnswer(invocation -> {
                MedicalVisit visit = invocation.getArgument(0);
                visit.setMedicalVisitId(99L);
                return visit;
            });

            MedicalVisit visit = examService.ensurePrimaryVisitBridge(10L, 42L);

            assertEquals(99L, visit.getMedicalVisitId());
            assertEquals(1, visit.getVisitNumber());
            assertEquals("CAP", visit.getMedicalRecordType());
            assertEquals(42L, visit.getPhysicianId());
            verify(acuteVisitRepository).saveAndFlush(any(AcuteVisit.class));
        }

        @Test
        @DisplayName("[Happy Path] Creates visit #1 and ChronicVisit for MAN record when no visit exists")
        void ensurePrimaryVisitBridge_manRecordNoVisit_createsVisitAndChronicSubtype() {
            when(recordRepository.findById(11L)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(11L).medicalRecordType("MAN").build()));
            when(visitRepository.findFirstByMedicalRecordIdOrderByVisitNumberDescMedicalVisitIdDesc(11L))
                    .thenReturn(Optional.empty());
            when(employeeRepository.existsById(42L)).thenReturn(true);
            when(visitRepository.saveAndFlush(any(MedicalVisit.class))).thenAnswer(invocation -> {
                MedicalVisit visit = invocation.getArgument(0);
                visit.setMedicalVisitId(100L);
                return visit;
            });

            MedicalVisit visit = examService.ensurePrimaryVisitBridge(11L, 42L);

            assertEquals(100L, visit.getMedicalVisitId());
            assertEquals("MAN", visit.getMedicalRecordType());
            verify(chronicVisitRepository).saveAndFlush(any(ChronicVisit.class));
        }

        @Test
        @DisplayName("[Alternate Path] Reuses existing visit and ensures subtype row without duplicate insert")
        void ensurePrimaryVisitBridge_existingVisit_reusesVisit() {
            MedicalVisit existing = MedicalVisit.builder()
                    .medicalVisitId(77L)
                    .medicalRecordId(12L)
                    .physicianId(42L)
                    .medicalRecordType("MAN")
                    .visitNumber(1)
                    .build();
            when(recordRepository.findById(12L)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(12L).medicalRecordType("MAN").build()));
            when(visitRepository.findFirstByMedicalRecordIdOrderByVisitNumberDescMedicalVisitIdDesc(12L))
                    .thenReturn(Optional.of(existing));
            when(chronicVisitRepository.existsById(77L)).thenReturn(true);

            MedicalVisit result = examService.ensurePrimaryVisitBridge(12L, 42L);

            assertEquals(77L, result.getMedicalVisitId());
            verify(visitRepository, never()).saveAndFlush(any());
            verify(chronicVisitRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing medical record throws SLIDE_NOT_FOUND 9994")
        void ensurePrimaryVisitBridge_missingRecord_throws9994() {
            when(recordRepository.findById(999L)).thenReturn(Optional.empty());

            AppException ex = assertThrows(AppException.class,
                    () -> examService.ensurePrimaryVisitBridge(999L, 42L));

            assertEquals(ErrorCode.SLIDE_NOT_FOUND, ex.getErrorCode());
        }
    }
}
