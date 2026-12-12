package com.example.drmayday.features.doctor.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.entity.FormTemplate;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.MedicalVisit;
import com.example.drmayday.entity.Patient;
import com.example.drmayday.entity.Person;
import com.example.drmayday.features.doctor.dto.DoctorScheduleItemResponse;
import com.example.drmayday.features.doctor.dto.DoctorScheduleResponse;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.MedicalVisitRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DoctorScheduleServiceImplTest {

    @Mock
    private MedicalRecordRepository medicalRecordRepository;

    @Mock
    private MedicalVisitRepository medicalVisitRepository;

    private DoctorScheduleServiceImpl service;

    // 2026-05-10T18:30:00Z = 2026-05-11T01:30:00+07:00 in Asia/Ho_Chi_Minh
    private static final Clock FIXED_UTC_CLOCK = Clock.fixed(Instant.parse("2026-05-10T18:30:00Z"), ZoneOffset.UTC);
    private static final LocalDate CLINIC_TODAY = LocalDate.of(2026, 5, 11);

    @BeforeEach
    void setUp() {
        service = new DoctorScheduleServiceImpl(medicalRecordRepository, medicalVisitRepository, FIXED_UTC_CLOCK);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(Long userId, Long personId, String phone, String role) {
        UserPrincipal principal = UserPrincipal.create(userId, personId, phone, role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private MedicalRecord buildRecord(Long recordId, Long patientId, String patientName,
                                      String recordType, String status, Long assignedDoctorId,
                                      String templateName, OffsetDateTime createdAt) {
        Person person = patientName != null ? Person.builder().personId(patientId).fullName(patientName).build() : null;
        Patient patient = person != null ? Patient.builder().patientId(patientId).person(person).build() : null;
        FormTemplate template = templateName != null
                ? FormTemplate.builder().templateId("tpl-" + recordId).name(templateName).build()
                : null;
        return MedicalRecord.builder()
                .medicalRecordId(recordId)
                .patientId(patientId)
                .patient(patient)
                .medicalRecordType(recordType)
                .status(status)
                .assignedDoctorId(assignedDoctorId)
                .formTemplate(template)
                .createdAt(createdAt)
                .build();
    }

    @Test
    @DisplayName("[Happy Path] Supports all 4 filters, latest-visit precedence, follow-up precedence, sorting, and single batch visit query (zero N+1)")
    void getSchedule_allFourFiltersAndBatching_behaveCorrectly() {
        authenticateAs(2L, 20L, "0900000002", "DOCTOR");

        // Record 10: MAN, 2 visits (v1 and v2); latest v2 has followUpDate = 2026-05-11 (today) -> follow_up
        MedicalRecord rec10 = buildRecord(10L, 101L, "Nguyễn Văn A", "MAN", "in_progress", 20L,
                "Bệnh án mạn", OffsetDateTime.parse("2026-04-01T08:00:00Z"));
        MedicalVisit rec10v2 = MedicalVisit.builder()
                .medicalVisitId(202L).medicalRecordId(10L).visitNumber(2)
                .visitDate(LocalDate.of(2026, 5, 1))
                .followUpDate(LocalDate.of(2026, 5, 11))
                .visitSummary("Tái khám CSU kiểm soát tốt")
                .build();
        MedicalVisit rec10v1 = MedicalVisit.builder()
                .medicalVisitId(201L).medicalRecordId(10L).visitNumber(1)
                .visitDate(LocalDate.of(2026, 4, 1))
                .followUpDate(LocalDate.of(2026, 4, 15))
                .visitSummary("Khám lần đầu")
                .build();

        // Record 2: CAP, no visits yet, createdAt 2026-05-10T18:00:00Z (= 2026-05-11 in +07:00), no patient person -> fallback name & template name
        // Also tests numeric sort: recordId 2 sorts BEFORE recordId 10 on same date 2026-05-11!
        MedicalRecord rec2 = buildRecord(2L, 102L, null, "CAP", "pending", null,
                "Bệnh án mày đay cấp", OffsetDateTime.parse("2026-05-10T18:00:00Z"));

        // Record 3: MAN, visit #2 on 2026-05-15 (within 7-day week window), no followUpDate -> follow_up because visitNumber > 1
        MedicalRecord rec3 = buildRecord(3L, 103L, "Trần Thị B", "MAN", "in_progress", 20L,
                "Bệnh án mạn", OffsetDateTime.parse("2026-04-20T08:00:00Z"));
        MedicalVisit rec3v2HighId = MedicalVisit.builder()
                .medicalVisitId(305L).medicalRecordId(3L).visitNumber(2)
                .visitDate(LocalDate.of(2026, 5, 15))
                .visitSummary("Đánh giá lại sau 2 tuần")
                .build();
        MedicalVisit rec3v2LowId = MedicalVisit.builder()
                .medicalVisitId(304L).medicalRecordId(3L).visitNumber(2)
                .visitDate(LocalDate.of(2026, 5, 14))
                .visitSummary("Bản cũ hơn cùng lần khám")
                .build();

        // Record 4: CAP, visit #1 on 2026-05-25 (outside 7-day week window), no followUpDate -> first_visit
        MedicalRecord rec4 = buildRecord(4L, 104L, "Lê Văn C", "CAP", "in_progress", 20L,
                "Mẫu cấp tính", OffsetDateTime.parse("2026-05-25T02:00:00Z"));
        MedicalVisit rec4v1 = MedicalVisit.builder()
                .medicalVisitId(401L).medicalRecordId(4L).visitNumber(1)
                .visitDate(LocalDate.of(2026, 5, 25))
                .visitSummary("   ")
                .build();

        List<MedicalRecord> activeRecords = List.of(rec10, rec2, rec3, rec4);
        List<MedicalVisit> allVisits = List.of(rec10v2, rec10v1, rec3v2HighId, rec3v2LowId, rec4v1);

        when(medicalRecordRepository.findActiveForDoctorSchedule(20L, false)).thenReturn(activeRecords);
        when(medicalVisitRepository.findByMedicalRecordIdInOrderByVisitNumberDescMedicalVisitIdDesc(List.of(10L, 2L, 3L, 4L)))
                .thenReturn(allVisits);

        // 1) filter = all (with null date -> defaults to clinic today 2026-05-11)
        DoctorScheduleResponse allRes = service.getSchedule(null, null);
        assertThat(allRes.referenceDate()).isEqualTo(CLINIC_TODAY);
        assertThat(allRes.filter()).isEqualTo("all");
        assertThat(allRes.total()).isEqualTo(4);
        assertThat(allRes.items()).extracting(DoctorScheduleItemResponse::medicalRecordId)
                .containsExactly("2", "10", "3", "4");

        // Verify record 2 (initial, no exam, fallback patient name & template summary)
        DoctorScheduleItemResponse item2 = allRes.items().get(0);
        assertThat(item2.id()).isEqualTo("schedule-2-initial");
        assertThat(item2.examId()).isNull();
        assertThat(item2.patientName()).isEqualTo("Bệnh nhân #102");
        assertThat(item2.visitType()).isEqualTo("first_visit");
        assertThat(item2.visitNumber()).isEqualTo(1);
        assertThat(item2.scheduledDate()).isEqualTo(LocalDate.of(2026, 5, 11));
        assertThat(item2.scheduledTime()).isNull();
        assertThat(item2.diagnosisSummary()).isEqualTo("Bệnh án mày đay cấp");
        assertThat(item2.recordType()).isEqualTo("CAP");

        // Verify record 10 (follow_up_date takes precedence over visitDate)
        DoctorScheduleItemResponse item10 = allRes.items().get(1);
        assertThat(item10.id()).isEqualTo("schedule-10-202");
        assertThat(item10.examId()).isEqualTo("202");
        assertThat(item10.patientName()).isEqualTo("Nguyễn Văn A");
        assertThat(item10.visitType()).isEqualTo("follow_up");
        assertThat(item10.visitNumber()).isEqualTo(2);
        assertThat(item10.scheduledDate()).isEqualTo(LocalDate.of(2026, 5, 11));
        assertThat(item10.diagnosisSummary()).isEqualTo("Tái khám CSU kiểm soát tốt");

        // Verify record 3 (tie-break picked visit 305 over 304)
        DoctorScheduleItemResponse item3 = allRes.items().get(2);
        assertThat(item3.examId()).isEqualTo("305");
        assertThat(item3.visitType()).isEqualTo("follow_up");
        assertThat(item3.scheduledDate()).isEqualTo(LocalDate.of(2026, 5, 15));

        // Verify record 4 (blank visitSummary falls back to template name)
        DoctorScheduleItemResponse item4 = allRes.items().get(3);
        assertThat(item4.diagnosisSummary()).isEqualTo("Mẫu cấp tính");
        assertThat(item4.visitType()).isEqualTo("first_visit");

        // Verify single batch visit query (zero N+1)
        verify(medicalVisitRepository, times(1))
                .findByMedicalRecordIdInOrderByVisitNumberDescMedicalVisitIdDesc(List.of(10L, 2L, 3L, 4L));
        verifyNoMoreInteractions(medicalVisitRepository);

        // 2) filter = today
        DoctorScheduleResponse todayRes = service.getSchedule("TODAY", "2026-05-11");
        assertThat(todayRes.filter()).isEqualTo("today");
        assertThat(todayRes.total()).isEqualTo(2);
        assertThat(todayRes.items()).extracting(DoctorScheduleItemResponse::medicalRecordId)
                .containsExactly("2", "10");

        // 3) filter = week (2026-05-11 .. 2026-05-18 inclusive)
        DoctorScheduleResponse weekRes = service.getSchedule("week", "2026-05-11");
        assertThat(weekRes.filter()).isEqualTo("week");
        assertThat(weekRes.total()).isEqualTo(3);
        assertThat(weekRes.items()).extracting(DoctorScheduleItemResponse::medicalRecordId)
                .containsExactly("2", "10", "3");

        // 4) filter = follow_up
        DoctorScheduleResponse followUpRes = service.getSchedule("Follow_Up", "2026-05-11");
        assertThat(followUpRes.filter()).isEqualTo("follow_up");
        assertThat(followUpRes.total()).isEqualTo(2);
        assertThat(followUpRes.items()).extracting(DoctorScheduleItemResponse::medicalRecordId)
                .containsExactly("10", "3");
    }

    @Test
    @DisplayName("[Happy Path] ADMIN passes includeAll=true and empty records skips second query")
    void getSchedule_adminScopingAndEmptyRecords_skipsVisitQuery() {
        authenticateAs(1L, 10L, "0900000001", "ADMIN");
        when(medicalRecordRepository.findActiveForDoctorSchedule(10L, true)).thenReturn(List.of());

        DoctorScheduleResponse response = service.getSchedule("all", "2026-05-11");

        assertThat(response.total()).isZero();
        assertThat(response.items()).isEmpty();
        verify(medicalRecordRepository).findActiveForDoctorSchedule(10L, true);
        verify(medicalVisitRepository, never()).findByMedicalRecordIdInOrderByVisitNumberDescMedicalVisitIdDesc(any());
    }

    @Test
    @DisplayName("[Unhappy Path] Invalid filter or date throws INVALID_PARAMETER_VALUE 2003")
    void getSchedule_invalidFilterOrDate_throws2003() {
        authenticateAs(2L, 20L, "0900000002", "DOCTOR");

        assertThatThrownBy(() -> service.getSchedule("month", "2026-05-11"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INVALID_PARAMETER_VALUE));

        assertThatThrownBy(() -> service.getSchedule("today", "11/05/2026"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INVALID_PARAMETER_VALUE));

        verify(medicalRecordRepository, never()).findActiveForDoctorSchedule(any(), eq(false));
    }
}
