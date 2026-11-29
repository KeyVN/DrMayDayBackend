package com.example.drmayday.features.medicalrecord.service;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.UserPrincipal;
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
    @InjectMocks private ExamServiceImpl examService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Nested
    @DisplayName("MEDICAL_RECORDS_CREATE_EXAM")
    class CreateExamTests {
        @Test
        @DisplayName("[Happy Path] Missing visit number is generated and doctor comes from principal")
        void createExam_visitNumberMissing_generatesNextNumber() {
            UserPrincipal principal = UserPrincipal.create(5L, 42L, "doctor", "DOCTOR");
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
            when(recordRepository.findById(3L)).thenReturn(Optional.of(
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
        }

        @Test
        @DisplayName("[Unhappy Path] Duplicate visit number is rejected")
        void createExam_duplicateVisitNumber_throwsConflict() {
            UserPrincipal principal = UserPrincipal.create(5L, 42L, "doctor", "DOCTOR");
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
            when(recordRepository.findById(3L)).thenReturn(Optional.of(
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
    }
}
