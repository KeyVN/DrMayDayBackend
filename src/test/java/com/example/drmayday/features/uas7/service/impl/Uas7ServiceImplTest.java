package com.example.drmayday.features.uas7.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.entity.DailyUasLog;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.Person;
import com.example.drmayday.entity.Uas7TrackingCycle;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.uas7.dto.CreateUas7CycleRequest;
import com.example.drmayday.features.uas7.dto.CreateUas7ScoreRequest;
import com.example.drmayday.features.uas7.dto.SlideSubmitUas7ScoreRequest;
import com.example.drmayday.features.uas7.dto.SlideUas7EligibilityResponse;
import com.example.drmayday.features.uas7.dto.SlideUas7HistoryEntryResponse;
import com.example.drmayday.features.uas7.dto.Uas7CycleDetailResponse;
import com.example.drmayday.features.uas7.dto.Uas7CycleResponse;
import com.example.drmayday.features.uas7.dto.Uas7EligibilityResponse;
import com.example.drmayday.features.uas7.dto.Uas7ScoreResponse;
import com.example.drmayday.features.uas7.dto.UpdateUas7CycleStatusRequest;
import com.example.drmayday.features.uas7.dto.UpdateUas7DailyScoreRequest;
import com.example.drmayday.repository.ChronicUrticariaRecordRepository;
import com.example.drmayday.repository.DailyUasLogRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.PatientRepository;
import com.example.drmayday.repository.Uas7TrackingCycleRepository;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class Uas7ServiceImplTest {

    private static final long ACCOUNT_ID = 10L;
    private static final long PATIENT_ID = 2L;
    private static final long OTHER_PATIENT_ID = 99L;
    private static final long RECORD_ID = 20L;
    private static final long CYCLE_ID = 30L;
    private static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Mock
    private MedicalRecordRepository medicalRecordRepository;

    @Mock
    private ChronicUrticariaRecordRepository chronicUrticariaRecordRepository;

    @Mock
    private Uas7TrackingCycleRepository cycleRepository;

    @Mock
    private DailyUasLogRepository dailyUasLogRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private UserAccountRepository userAccountRepository;

    @InjectMocks
    private Uas7ServiceImpl service;

    @BeforeEach
    void setUp() {
        authenticateAs(ACCOUNT_ID, "benh_nhan");
        lenient().when(userAccountRepository.findById(ACCOUNT_ID)).thenReturn(Optional.of(
                UserAccount.builder()
                        .accountId(ACCOUNT_ID)
                        .person(Person.builder().personId(PATIENT_ID).build())
                        .build()
        ));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(Long userId, String role) {
        UserPrincipal principal = UserPrincipal.create(userId, "0912345678", role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())
        );
    }

    private static MedicalRecord chronicRecord(Long patientId, String status) {
        return MedicalRecord.builder()
                .medicalRecordId(RECORD_ID)
                .patientId(patientId)
                .medicalRecordType("MAN")
                .status(status)
                .build();
    }

    private static Uas7TrackingCycle activeCycle(LocalDate startDate) {
        OffsetDateTime now = OffsetDateTime.now();
        return Uas7TrackingCycle.builder()
                .trackingCycleId(CYCLE_ID)
                .patientId(PATIENT_ID)
                .startDate(startDate)
                .endDate(startDate.plusDays(6))
                .cycleStatus("DANG_THEO_DOI")
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    private static void assertError(ErrorCode expected, org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action)
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(expected));
    }

    @Nested
    @DisplayName("USA7_SCORE_GET_USA7SCORES_ELIGIBILITY")
    class CheckEligibilityTests {

        @Test
        @DisplayName("[Happy Path] Active MAN record and cycle covering today, not scored today")
        void checkEligibility_eligible_with_cycle_not_scored_today() {
            LocalDate today = LocalDate.now(CLINIC_ZONE);
            LocalDate cycleStart = today.minusDays(2);
            when(medicalRecordRepository.findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
                    eq(PATIENT_ID), eq("MAN"), any())).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "in_progress")));
            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(true);
            when(cycleRepository.findFirstByPatientIdAndCycleStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByStartDateDesc(
                    PATIENT_ID, "DANG_THEO_DOI", today, today)).thenReturn(Optional.of(activeCycle(cycleStart)));
            when(dailyUasLogRepository.findByPatientIdAndScoreDate(PATIENT_ID, today)).thenReturn(Optional.empty());

            Uas7EligibilityResponse response = service.checkEligibility();

            assertThat(response.isEligible()).isTrue();
            assertThat(response.getActiveRecordId()).isEqualTo(String.valueOf(RECORD_ID));
            assertThat(response.getActiveCycleId()).isEqualTo(String.valueOf(CYCLE_ID));
            assertThat(response.getCurrentDayInCycle()).isEqualTo(3);
            assertThat(response.isScoredToday()).isFalse();
            assertThat(response.getTodayScoreId()).isNull();
        }

        @Test
        @DisplayName("[Alternate Path] Eligible already scored today")
        void checkEligibility_eligible_already_scored_today() {
            LocalDate today = LocalDate.now(CLINIC_ZONE);
            when(medicalRecordRepository.findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
                    eq(PATIENT_ID), eq("MAN"), any())).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "in_progress")));
            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(true);
            when(cycleRepository.findFirstByPatientIdAndCycleStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByStartDateDesc(
                    PATIENT_ID, "DANG_THEO_DOI", today, today)).thenReturn(Optional.of(activeCycle(today)));
            when(dailyUasLogRepository.findByPatientIdAndScoreDate(PATIENT_ID, today))
                    .thenReturn(Optional.of(DailyUasLog.builder().dailyUasLogId(555L).build()));

            Uas7EligibilityResponse response = service.checkEligibility();

            assertThat(response.isEligible()).isTrue();
            assertThat(response.isScoredToday()).isTrue();
            assertThat(response.getTodayScoreId()).isEqualTo("555");
            assertThat(response.getCurrentDayInCycle()).isEqualTo(1);
        }

        @Test
        @DisplayName("[Alternate Path] Eligible without cycle")
        void checkEligibility_eligible_without_cycle() {
            LocalDate today = LocalDate.now(CLINIC_ZONE);
            when(medicalRecordRepository.findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
                    eq(PATIENT_ID), eq("MAN"), any())).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "draft")));
            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(true);
            when(cycleRepository.findFirstByPatientIdAndCycleStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByStartDateDesc(
                    PATIENT_ID, "DANG_THEO_DOI", today, today)).thenReturn(Optional.empty());
            when(dailyUasLogRepository.findByPatientIdAndScoreDate(PATIENT_ID, today)).thenReturn(Optional.empty());

            Uas7EligibilityResponse response = service.checkEligibility();

            assertThat(response.isEligible()).isTrue();
            assertThat(response.getActiveCycleId()).isNull();
            assertThat(response.getCurrentDayInCycle()).isNull();
            assertThat(response.isScoredToday()).isFalse();
        }

        @Test
        @DisplayName("[Unhappy Path] No active chronic record throws5004")
        void checkEligibility_no_active_chronic_record_throws5004() {
            when(medicalRecordRepository.findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
                    eq(PATIENT_ID), eq("MAN"), any())).thenReturn(Optional.empty());

            assertError(ErrorCode.UAS7_NO_ACTIVE_RECORD, () -> service.checkEligibility());
        }
    }

    @Nested
    @DisplayName("USA7_SCORE_CREATE_USA7SCORES")
    class CreateScoreTests {

        @Test
        @DisplayName("[Happy Path] Create score auto creates cycle")
        void createScore_auto_creates_cycle() {
            LocalDate scoreDate = LocalDate.of(2026, 11, 20);
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "in_progress")));
            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(true);
            when(dailyUasLogRepository.existsByPatientIdAndScoreDate(PATIENT_ID, scoreDate)).thenReturn(false);
            when(cycleRepository.findFirstByPatientIdAndCycleStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByStartDateDesc(
                    PATIENT_ID, "DANG_THEO_DOI", scoreDate, scoreDate)).thenReturn(Optional.empty());
            when(cycleRepository.existsOverlappingActive(PATIENT_ID, scoreDate, scoreDate.plusDays(6))).thenReturn(false);
            when(cycleRepository.saveAndFlush(any(Uas7TrackingCycle.class))).thenAnswer(inv -> {
                Uas7TrackingCycle c = inv.getArgument(0);
                c.setTrackingCycleId(77L);
                return c;
            });
            when(dailyUasLogRepository.saveAndFlush(any(DailyUasLog.class))).thenAnswer(inv -> {
                DailyUasLog log = inv.getArgument(0);
                log.setDailyUasLogId(101L);
                log.setDailyUasScore((short) 5);
                return log;
            });

            Uas7ScoreResponse response = service.createScore(CreateUas7ScoreRequest.builder()
                    .recordId(RECORD_ID)
                    .hssScore(2)
                    .issScore(3)
                    .date(scoreDate)
                    .trangThaiDungThuoc("DUNG_DEU")
                    .build());

            assertThat(response.getUas7Id()).isEqualTo("101");
            assertThat(response.getCycleId()).isEqualTo("77");
            assertThat(response.getTotalScore()).isEqualTo(5);
            assertThat(response.getNgayThuMayTrongChuKy()).isEqualTo(1);
            assertThat(response.getTrangThaiNgay()).isEqualTo("HOP_LE");
        }

        @Test
        @DisplayName("[Happy Path & Timezone] Default date uses Asia/Ho_Chi_Minh clinic zone when UTC is previous day")
        void createScore_defaultDateUsesClinicTimezoneAndCreatedAtField() {
            Clock utcEveningClock = Clock.fixed(Instant.parse("2026-12-10T18:30:00Z"), ZoneOffset.UTC);
            Uas7ServiceImpl zonedService = new Uas7ServiceImpl(
                    medicalRecordRepository, chronicUrticariaRecordRepository, cycleRepository,
                    dailyUasLogRepository, patientRepository, userAccountRepository, utcEveningClock);
            LocalDate ictDate = LocalDate.of(2026, 12, 11);
            OffsetDateTime createdAt = OffsetDateTime.parse("2026-12-11T01:30:00+07:00");
            OffsetDateTime updatedAt = OffsetDateTime.parse("2026-12-11T02:00:00+07:00");

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "in_progress")));
            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(true);
            when(dailyUasLogRepository.existsByPatientIdAndScoreDate(PATIENT_ID, ictDate)).thenReturn(false);
            when(cycleRepository.findFirstByPatientIdAndCycleStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByStartDateDesc(
                    PATIENT_ID, "DANG_THEO_DOI", ictDate, ictDate)).thenReturn(Optional.of(activeCycle(ictDate)));
            when(dailyUasLogRepository.saveAndFlush(any(DailyUasLog.class))).thenAnswer(inv -> {
                DailyUasLog log = inv.getArgument(0);
                log.setDailyUasLogId(105L);
                log.setCreatedAt(createdAt);
                log.setUpdatedAt(updatedAt);
                return log;
            });

            Uas7ScoreResponse response = zonedService.createScore(CreateUas7ScoreRequest.builder()
                    .recordId(RECORD_ID).hssScore(2).issScore(2).build());

            assertThat(response.getNgayChamDiem()).isEqualTo(ictDate);
            assertThat(response.getCreatedAt()).isEqualTo(createdAt);
        }

        @Test
        @DisplayName("[Unhappy Path] Rejects future score_date in clinic timezone")
        void createScore_futureDate_throwsInvalidParameterValue() {
            LocalDate tomorrow = LocalDate.now(CLINIC_ZONE).plusDays(1);
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "in_progress")));
            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(true);

            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.createScore(CreateUas7ScoreRequest.builder()
                            .recordId(RECORD_ID).hssScore(1).issScore(1).date(tomorrow).build()));
        }

        @Test
        @DisplayName("[Happy Path] Create score existing cycle day4")
        void createScore_existing_cycle_day4() {
            LocalDate start = LocalDate.of(2026, 11, 10);
            LocalDate scoreDate = LocalDate.of(2026, 11, 13);
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "in_progress")));
            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(true);
            when(dailyUasLogRepository.existsByPatientIdAndScoreDate(PATIENT_ID, scoreDate)).thenReturn(false);
            when(cycleRepository.findFirstByPatientIdAndCycleStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByStartDateDesc(
                    PATIENT_ID, "DANG_THEO_DOI", scoreDate, scoreDate)).thenReturn(Optional.of(activeCycle(start)));
            when(dailyUasLogRepository.saveAndFlush(any(DailyUasLog.class))).thenAnswer(inv -> {
                DailyUasLog log = inv.getArgument(0);
                log.setDailyUasLogId(102L);
                return log;
            });

            Uas7ScoreResponse response = service.createScore(CreateUas7ScoreRequest.builder()
                    .recordId(RECORD_ID)
                    .hssScore(1)
                    .issScore(2)
                    .date(scoreDate)
                    .build());

            assertThat(response.getCycleId()).isEqualTo(String.valueOf(CYCLE_ID));
            assertThat(response.getNgayThuMayTrongChuKy()).isEqualTo(4);
            assertThat(response.getTotalScore()).isEqualTo(3);
            verify(cycleRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("[Unhappy Path] Create score duplicate day throws5002")
        void createScore_duplicate_day_throws5002() {
            LocalDate scoreDate = LocalDate.of(2026, 11, 20);
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "in_progress")));
            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(true);
            when(dailyUasLogRepository.existsByPatientIdAndScoreDate(PATIENT_ID, scoreDate)).thenReturn(true);

            assertError(ErrorCode.UAS7_RECORD_ALREADY_EXISTS_TODAY,
                    () -> service.createScore(CreateUas7ScoreRequest.builder()
                            .recordId(RECORD_ID).hssScore(2).issScore(2).date(scoreDate).build()));
        }

        @Test
        @DisplayName("[Unhappy Path] Create score out of range throws5003")
        void createScore_out_of_range_throws5003() {
            assertError(ErrorCode.UAS7_SCORE_OUT_OF_RANGE,
                    () -> service.createScore(CreateUas7ScoreRequest.builder()
                            .recordId(RECORD_ID).hssScore(2).issScore(5).build()));
            assertError(ErrorCode.UAS7_SCORE_OUT_OF_RANGE,
                    () -> service.createScore(CreateUas7ScoreRequest.builder()
                            .recordId(RECORD_ID).hssScore(-1).issScore(2).build()));
            assertError(ErrorCode.UAS7_SCORE_OUT_OF_RANGE,
                    () -> service.createScore(CreateUas7ScoreRequest.builder()
                            .recordId(RECORD_ID).hssScore(4).issScore(1).build()));
        }

        @Test
        @DisplayName("[Unhappy Path] Create score missing required throws2001")
        void createScore_missing_required_throws2001() {
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, () -> service.createScore(null));
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    () -> service.createScore(CreateUas7ScoreRequest.builder().hssScore(1).issScore(1).build()));
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    () -> service.createScore(CreateUas7ScoreRequest.builder().recordId(RECORD_ID).issScore(1).build()));
        }

        @Test
        @DisplayName("[Unhappy Path] Create score invalid record throws5004")
        void createScore_invalid_record_throws5004() {
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.empty());
            assertError(ErrorCode.UAS7_NO_ACTIVE_RECORD,
                    () -> service.createScore(CreateUas7ScoreRequest.builder()
                            .recordId(RECORD_ID).hssScore(1).issScore(1).build()));

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "completed")));
            assertError(ErrorCode.UAS7_NO_ACTIVE_RECORD,
                    () -> service.createScore(CreateUas7ScoreRequest.builder()
                            .recordId(RECORD_ID).hssScore(1).issScore(1).build()));

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(
                    MedicalRecord.builder().medicalRecordId(RECORD_ID).patientId(PATIENT_ID).medicalRecordType("CAP").status("in_progress").build()));
            assertError(ErrorCode.UAS7_NO_ACTIVE_RECORD,
                    () -> service.createScore(CreateUas7ScoreRequest.builder()
                            .recordId(RECORD_ID).hssScore(1).issScore(1).build()));

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(OTHER_PATIENT_ID, "in_progress")));
            assertError(ErrorCode.UAS7_NO_ACTIVE_RECORD,
                    () -> service.createScore(CreateUas7ScoreRequest.builder()
                            .recordId(RECORD_ID).hssScore(1).issScore(1).build()));
        }

        @Test
        @DisplayName("[Unhappy Path] Create score overlapping auto cycle throws5006")
        void createScore_overlapping_auto_cycle_throws5006() {
            LocalDate scoreDate = LocalDate.of(2026, 11, 15);
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "in_progress")));
            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(true);
            when(dailyUasLogRepository.existsByPatientIdAndScoreDate(PATIENT_ID, scoreDate)).thenReturn(false);
            when(cycleRepository.findFirstByPatientIdAndCycleStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByStartDateDesc(
                    PATIENT_ID, "DANG_THEO_DOI", scoreDate, scoreDate)).thenReturn(Optional.empty());
            when(cycleRepository.existsOverlappingActive(PATIENT_ID, scoreDate, scoreDate.plusDays(6))).thenReturn(true);

            assertError(ErrorCode.UAS7_OVERLAPPING_CYCLE,
                    () -> service.createScore(CreateUas7ScoreRequest.builder()
                            .recordId(RECORD_ID).hssScore(1).issScore(1).date(scoreDate).build()));
        }
    }

    @Nested
    @DisplayName("USA7_SCORE_GET_USA7SCORES_PATIENT")
    class GetPatientScoresTests {

        @Test
        @DisplayName("[Happy Path] Owner patient fetches history with filters")
        void getPatientScores_owner_success() {
            LocalDate from = LocalDate.of(2026, 11, 1);
            LocalDate to = LocalDate.of(2026, 11, 30);
            when(patientRepository.existsById(PATIENT_ID)).thenReturn(true);
            when(dailyUasLogRepository.findByPatientIdFiltered(PATIENT_ID, from, to, CYCLE_ID)).thenReturn(List.of(
                    DailyUasLog.builder()
                            .dailyUasLogId(1L)
                            .chronicMedicalRecordId(RECORD_ID)
                            .trackingCycleId(CYCLE_ID)
                            .patientId(PATIENT_ID)
                            .scoreDate(LocalDate.of(2026, 11, 12))
                            .cycleDay((short) 3)
                            .whealScoreHss((short) 2)
                            .itchScoreIss((short) 1)
                            .dailyUasScore((short) 3)
                            .dayStatus("HOP_LE")
                            .build()
            ));

            List<Uas7ScoreResponse> result = service.getPatientScores(String.valueOf(PATIENT_ID), from, to, String.valueOf(CYCLE_ID));

            assertThat(result).hasSize(1);
            assertThat(result.get(0).getUas7Id()).isEqualTo("1");
            assertThat(result.get(0).getTotalScore()).isEqualTo(3);
        }

        @Test
        @DisplayName("[Alternate Path] Doctor reads any patient's scores")
        void getPatientScores_doctor_allowed() {
            authenticateAs(999L, "bac_si");
            when(patientRepository.existsById(PATIENT_ID)).thenReturn(true);
            when(dailyUasLogRepository.findByPatientIdFiltered(PATIENT_ID, null, null, null)).thenReturn(List.of());

            assertThat(service.getPatientScores(String.valueOf(PATIENT_ID), null, null, null)).isEmpty();
        }

        @Test
        @DisplayName("[Unhappy Path] Get patient scores missing patient throws3007")
        void getPatientScores_missing_patient_throws3007() {
            when(patientRepository.existsById(9999L)).thenReturn(false);

            assertError(ErrorCode.USER_ACCOUNT_NOT_FOUND, () -> service.getPatientScores("9999", null, null, null));
        }

        @Test
        @DisplayName("[Unhappy Path] Get patient scores foreign patient throws3106")
        void getPatientScores_foreign_patient_throws3106() {
            when(patientRepository.existsById(OTHER_PATIENT_ID)).thenReturn(true);

            assertError(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    () -> service.getPatientScores(String.valueOf(OTHER_PATIENT_ID), null, null, null));
        }

        @Test
        @DisplayName("[Unhappy Path] Get patient scores invalid params throws2003")
        void getPatientScores_invalid_params_throws2003() {
            when(patientRepository.existsById(PATIENT_ID)).thenReturn(true);

            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.getPatientScores(String.valueOf(PATIENT_ID),
                            LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 10), null));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.getPatientScores(String.valueOf(PATIENT_ID), null, null, "not-a-number"));
        }
    }

    @Nested
    @DisplayName("USA7_SCORE_CREATE_USA7_CYCLE")
    class CreateCycleTests {

        @Test
        @DisplayName("[Happy Path] Creates 7-day cycle with end_date = start_date + 6")
        void createCycle_validRequest_returnsCreatedCycle() {
            LocalDate start = LocalDate.of(2026, 10, 20);
            when(patientRepository.existsById(PATIENT_ID)).thenReturn(true);
            when(medicalRecordRepository.findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
                    eq(PATIENT_ID), eq("MAN"), any())).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "in_progress")));
            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(true);
            when(cycleRepository.existsOverlappingActive(PATIENT_ID, start, start.plusDays(6))).thenReturn(false);
            when(cycleRepository.saveAndFlush(any(Uas7TrackingCycle.class))).thenAnswer(inv -> {
                Uas7TrackingCycle c = inv.getArgument(0);
                c.setTrackingCycleId(CYCLE_ID);
                return c;
            });

            Uas7CycleResponse response = service.createCycle(String.valueOf(PATIENT_ID),
                    CreateUas7CycleRequest.builder().ngayBatDau(start).build());

            assertThat(response.getCycleId()).isEqualTo(String.valueOf(CYCLE_ID));
            assertThat(response.getNgayBatDau()).isEqualTo(LocalDate.of(2026, 10, 20));
            assertThat(response.getNgayKetThuc()).isEqualTo(LocalDate.of(2026, 10, 26));
            assertThat(response.getTrangThaiChuKy()).isEqualTo("DANG_THEO_DOI");
            assertThat(response.getSoNgayHopLe()).isZero();
        }

        @Test
        @DisplayName("[Unhappy Path] Create cycle without active MAN record throws UAS7_NO_ACTIVE_RECORD")
        void createCycle_withoutActiveManRecord_throws5004() {
            LocalDate start = LocalDate.of(2026, 10, 20);
            when(patientRepository.existsById(PATIENT_ID)).thenReturn(true);
            when(medicalRecordRepository.findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
                    eq(PATIENT_ID), eq("MAN"), any())).thenReturn(Optional.empty());

            assertError(ErrorCode.UAS7_NO_ACTIVE_RECORD,
                    () -> service.createCycle(String.valueOf(PATIENT_ID),
                            CreateUas7CycleRequest.builder().ngayBatDau(start).build()));
        }

        @Test
        @DisplayName("[Unhappy Path] Create cycle overlap throws5006")
        void createCycle_overlap_throws5006() {
            LocalDate start = LocalDate.of(2026, 10, 20);
            when(patientRepository.existsById(PATIENT_ID)).thenReturn(true);
            when(medicalRecordRepository.findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
                    eq(PATIENT_ID), eq("MAN"), any())).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "in_progress")));
            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(true);
            when(cycleRepository.existsOverlappingActive(PATIENT_ID, start, start.plusDays(6))).thenReturn(true);

            assertError(ErrorCode.UAS7_OVERLAPPING_CYCLE,
                    () -> service.createCycle(String.valueOf(PATIENT_ID),
                            CreateUas7CycleRequest.builder().ngayBatDau(start).build()));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing patient / foreign patient / missing ngay_bat_dau")
        void createCycle_validation_errors() {
            when(patientRepository.existsById(999L)).thenReturn(false);
            assertError(ErrorCode.USER_ACCOUNT_NOT_FOUND,
                    () -> service.createCycle("999", CreateUas7CycleRequest.builder().ngayBatDau(LocalDate.now()).build()));

            when(patientRepository.existsById(OTHER_PATIENT_ID)).thenReturn(true);
            assertError(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    () -> service.createCycle(String.valueOf(OTHER_PATIENT_ID),
                            CreateUas7CycleRequest.builder().ngayBatDau(LocalDate.now()).build()));

            when(patientRepository.existsById(PATIENT_ID)).thenReturn(true);
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    () -> service.createCycle(String.valueOf(PATIENT_ID), new CreateUas7CycleRequest()));
        }
    }

    @Nested
    @DisplayName("USA7_SCORE_GET_LIST_USA7_CYCLES")
    class GetPatientCyclesTests {

        @Test
        @DisplayName("[Happy Path] Returns cycles with batch-counted valid days (7 and 3)")
        void getPatientCycles_returns_counts() {
            when(patientRepository.existsById(PATIENT_ID)).thenReturn(true);
            Uas7TrackingCycle c1 = activeCycle(LocalDate.of(2026, 11, 10));
            c1.setTrackingCycleId(101L);
            c1.setCycleStatus("HOAN_THANH");
            Uas7TrackingCycle c2 = activeCycle(LocalDate.of(2026, 11, 18));
            c2.setTrackingCycleId(102L);
            when(cycleRepository.findByPatientIdOrderByStartDateDescTrackingCycleIdDesc(PATIENT_ID))
                    .thenReturn(List.of(c2, c1));
            when(dailyUasLogRepository.countByTrackingCycleIdsAndDayStatus(List.of(102L, 101L), "HOP_LE"))
                    .thenReturn(List.of(new Object[]{101L, 7L}, new Object[]{102L, 3L}));

            List<Uas7CycleResponse> result = service.getPatientCycles(String.valueOf(PATIENT_ID));

            assertThat(result).hasSize(2);
            assertThat(result.get(0).getCycleId()).isEqualTo("102");
            assertThat(result.get(0).getSoNgayHopLe()).isEqualTo(3);
            assertThat(result.get(1).getCycleId()).isEqualTo("101");
            assertThat(result.get(1).getSoNgayHopLe()).isEqualTo(7);
        }

        @Test
        @DisplayName("[Alternate Path] No cycles returns empty list")
        void getPatientCycles_noCycles_returnsEmptyList() {
            when(patientRepository.existsById(PATIENT_ID)).thenReturn(true);
            when(cycleRepository.findByPatientIdOrderByStartDateDescTrackingCycleIdDesc(PATIENT_ID)).thenReturn(List.of());

            assertThat(service.getPatientCycles(String.valueOf(PATIENT_ID))).isEmpty();
        }

        @Test
        @DisplayName("[Unhappy Path] Missing or foreign patient")
        void getPatientCycles_invalidPatient_returnsExpectedError() {
            when(patientRepository.existsById(999L)).thenReturn(false);
            assertError(ErrorCode.USER_ACCOUNT_NOT_FOUND, () -> service.getPatientCycles("999"));

            when(patientRepository.existsById(OTHER_PATIENT_ID)).thenReturn(true);
            assertError(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    () -> service.getPatientCycles(String.valueOf(OTHER_PATIENT_ID)));
        }
    }

    @Nested
    @DisplayName("USA7_SCORE_GET_USA7_CYCLE_DETAIL")
    class GetCycleDetailTests {

        @Test
        @DisplayName("[Happy Path] Returns cycle detail with logs ASC and valid count")
        void getCycleDetail_existingCycle_returnsDetails() {
            Uas7TrackingCycle cycle = activeCycle(LocalDate.of(2026, 11, 1));
            when(cycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(cycle));
            when(dailyUasLogRepository.findByTrackingCycleIdOrderByScoreDateAsc(CYCLE_ID)).thenReturn(List.of(
                    DailyUasLog.builder().dailyUasLogId(1L).trackingCycleId(CYCLE_ID).chronicMedicalRecordId(RECORD_ID)
                            .patientId(PATIENT_ID).scoreDate(LocalDate.of(2026, 11, 1)).cycleDay((short) 1)
                            .whealScoreHss((short) 2).itchScoreIss((short) 2).dailyUasScore((short) 4).dayStatus("HOP_LE").build(),
                    DailyUasLog.builder().dailyUasLogId(2L).trackingCycleId(CYCLE_ID).chronicMedicalRecordId(RECORD_ID)
                            .patientId(PATIENT_ID).scoreDate(LocalDate.of(2026, 11, 2)).cycleDay((short) 2)
                            .whealScoreHss((short) 1).itchScoreIss((short) 1).dailyUasScore((short) 2).dayStatus("HOP_LE").build()
            ));

            Uas7CycleDetailResponse detail = service.getCycleDetail(String.valueOf(CYCLE_ID));

            assertThat(detail.getCycleId()).isEqualTo(String.valueOf(CYCLE_ID));
            assertThat(detail.getSoNgayHopLe()).isEqualTo(2);
            assertThat(detail.getLogs()).hasSize(2);
            assertThat(detail.getLogs().get(0).getNgayChamDiem()).isEqualTo(LocalDate.of(2026, 11, 1));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing cycle throws 5005; foreign patient throws 3106")
        void getCycleDetail_missingOrForeignCycle_returnsExpectedError() {
            when(cycleRepository.findById(999L)).thenReturn(Optional.empty());
            assertError(ErrorCode.UAS7_CYCLE_NOT_FOUND, () -> service.getCycleDetail("999"));

            Uas7TrackingCycle foreignCycle = activeCycle(LocalDate.of(2026, 11, 1));
            foreignCycle.setPatientId(OTHER_PATIENT_ID);
            when(cycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(foreignCycle));
            assertError(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    () -> service.getCycleDetail(String.valueOf(CYCLE_ID)));
        }
    }

    @Nested
    @DisplayName("USA7_SCORE_UPDATE_USA7_CYCLE_STATUS")
    class UpdateCycleStatusTests {

        @Test
        @DisplayName("[Happy Path] DANG_THEO_DOI -> HOAN_THANH and DANG_THEO_DOI -> HUY")
        void updateCycleStatus_valid_transitions() {
            Uas7TrackingCycle cycle = activeCycle(LocalDate.of(2026, 11, 1));
            when(cycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(cycle));
            when(cycleRepository.saveAndFlush(any(Uas7TrackingCycle.class))).thenAnswer(inv -> inv.getArgument(0));
            when(dailyUasLogRepository.countByTrackingCycleIdAndDayStatus(CYCLE_ID, "HOP_LE")).thenReturn(7L);

            Uas7CycleResponse completed = service.updateCycleStatus(String.valueOf(CYCLE_ID),
                    UpdateUas7CycleStatusRequest.builder().trangThaiChuKy("HOAN_THANH").build());

            assertThat(completed.getTrangThaiChuKy()).isEqualTo("HOAN_THANH");
            assertThat(completed.getSoNgayHopLe()).isEqualTo(7);
            assertThat(completed.getThoiDiemCapNhat()).isNotNull();

            Uas7TrackingCycle cycle2 = activeCycle(LocalDate.of(2026, 11, 10));
            when(cycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(cycle2));
            Uas7CycleResponse cancelled = service.updateCycleStatus(String.valueOf(CYCLE_ID),
                    UpdateUas7CycleStatusRequest.builder().trangThaiChuKy("HUY").build());
            assertThat(cancelled.getTrangThaiChuKy()).isEqualTo("HUY");
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid transitions throw 5007; unknown enum throws 2003")
        void updateCycleStatus_invalid_transitions() {
            Uas7TrackingCycle completedCycle = activeCycle(LocalDate.of(2026, 11, 1));
            completedCycle.setCycleStatus("HOAN_THANH");
            when(cycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(completedCycle));

            assertError(ErrorCode.UAS7_INVALID_CYCLE_STATUS_TRANSITION,
                    () -> service.updateCycleStatus(String.valueOf(CYCLE_ID),
                            UpdateUas7CycleStatusRequest.builder().trangThaiChuKy("DANG_THEO_DOI").build()));

            Uas7TrackingCycle cancelledCycle = activeCycle(LocalDate.of(2026, 11, 1));
            cancelledCycle.setCycleStatus("HUY");
            when(cycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(cancelledCycle));
            assertError(ErrorCode.UAS7_INVALID_CYCLE_STATUS_TRANSITION,
                    () -> service.updateCycleStatus(String.valueOf(CYCLE_ID),
                            UpdateUas7CycleStatusRequest.builder().trangThaiChuKy("HOAN_THANH").build()));

            Uas7TrackingCycle active = activeCycle(LocalDate.of(2026, 11, 1));
            when(cycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(active));
            assertError(ErrorCode.UAS7_INVALID_CYCLE_STATUS_TRANSITION,
                    () -> service.updateCycleStatus(String.valueOf(CYCLE_ID),
                            UpdateUas7CycleStatusRequest.builder().trangThaiChuKy("DANG_THEO_DOI").build()));

            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.updateCycleStatus(String.valueOf(CYCLE_ID),
                            UpdateUas7CycleStatusRequest.builder().trangThaiChuKy("UNKNOWN").build()));

            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    () -> service.updateCycleStatus(String.valueOf(CYCLE_ID),
                            UpdateUas7CycleStatusRequest.builder().trangThaiChuKy(" ").build()));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing cycle throws 5005; foreign patient throws 3106")
        void updateCycleStatus_not_found_or_forbidden() {
            when(cycleRepository.findById(999L)).thenReturn(Optional.empty());
            assertError(ErrorCode.UAS7_CYCLE_NOT_FOUND,
                    () -> service.updateCycleStatus("999",
                            UpdateUas7CycleStatusRequest.builder().trangThaiChuKy("HOAN_THANH").build()));

            Uas7TrackingCycle foreignCycle = activeCycle(LocalDate.of(2026, 11, 1));
            foreignCycle.setPatientId(OTHER_PATIENT_ID);
            when(cycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(foreignCycle));
            assertError(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    () -> service.updateCycleStatus(String.valueOf(CYCLE_ID),
                            UpdateUas7CycleStatusRequest.builder().trangThaiChuKy("HOAN_THANH").build()));
        }
    }

    @Nested
    @DisplayName("SLIDE_UAS701_ELIGIBILITY")
    class SlideEligibilityTests {

        @Test
        @DisplayName("[Happy Path] Active chronic MAN record returns eligible true with medical_record_id")
        void checkSlideEligibility_activeChronicRecord_returnsEligible() {
            when(medicalRecordRepository.findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
                    eq(PATIENT_ID), eq("MAN"), any())).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "in_progress")));
            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(true);

            SlideUas7EligibilityResponse response = service.checkSlideEligibility(null);

            assertThat(response.isEligible()).isTrue();
            assertThat(response.getMedicalRecordId()).isEqualTo(String.valueOf(RECORD_ID));
            assertThat(response.getReason()).isNull();
        }

        @Test
        @DisplayName("[Alternate Path] No active chronic record returns eligible false with reason")
        void checkSlideEligibility_noActiveRecord_returnsIneligibleWithReason() {
            when(medicalRecordRepository.findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
                    eq(PATIENT_ID), eq("MAN"), any())).thenReturn(Optional.empty());
            when(medicalRecordRepository.findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
                    eq(PATIENT_ID), eq("CAP"), any())).thenReturn(Optional.empty());

            SlideUas7EligibilityResponse response = service.checkSlideEligibility(null);

            assertThat(response.isEligible()).isFalse();
            assertThat(response.getMedicalRecordId()).isNull();
            assertThat(response.getReason()).isEqualTo("Bạn chưa có hồ sơ mề đay mạn tính đang hoạt động.");
        }

        @Test
        @DisplayName("[Alternate Path] Active acute CAP record returns eligible false with CAP reason")
        void checkSlideEligibility_onlyActiveAcuteRecord_returnsIneligible() {
            when(medicalRecordRepository.findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
                    eq(PATIENT_ID), eq("MAN"), any())).thenReturn(Optional.empty());
            when(medicalRecordRepository.findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
                    eq(PATIENT_ID), eq("CAP"), any())).thenReturn(Optional.of(
                    MedicalRecord.builder()
                            .medicalRecordId(91L)
                            .patientId(PATIENT_ID)
                            .medicalRecordType("CAP")
                            .status("pending")
                            .build()));

            SlideUas7EligibilityResponse response = service.checkSlideEligibility(null);

            assertThat(response.isEligible()).isFalse();
            assertThat(response.getMedicalRecordId()).isNull();
            assertThat(response.getReason()).isNotBlank();
        }

        @Test
        @DisplayName("[Alternate Path] Doctor without patient_id returns eligible false gracefully")
        void checkSlideEligibility_doctorWithoutPatientId_returnsIneligibleGracefully() {
            authenticateAs(999L, "bac_si");

            SlideUas7EligibilityResponse response = service.checkSlideEligibility(null);

            assertThat(response.isEligible()).isFalse();
            assertThat(response.getMedicalRecordId()).isNull();
            assertThat(response.getReason()).isNotBlank();
        }

        @Test
        @DisplayName("[Alternate Path] Doctor with account-id patient_id fallback resolves personId and checks eligibility")
        void checkSlideEligibility_doctorWithAccountIdFallback_resolvesAndChecks() {
            authenticateAs(999L, "DOCTOR");
            when(patientRepository.existsById(ACCOUNT_ID)).thenReturn(false);
            when(patientRepository.existsById(PATIENT_ID)).thenReturn(true);
            when(medicalRecordRepository.findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
                    eq(PATIENT_ID), eq("MAN"), any())).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "pending")));
            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(true);

            SlideUas7EligibilityResponse response = service.checkSlideEligibility(String.valueOf(ACCOUNT_ID));

            assertThat(response.isEligible()).isTrue();
            assertThat(response.getMedicalRecordId()).isEqualTo(String.valueOf(RECORD_ID));
        }

        @Test
        @DisplayName("[Unhappy Path] Patient querying another patient_id throws 1009")
        void checkSlideEligibility_patientQueryingOtherPatient_throws1009() {
            when(patientRepository.existsById(OTHER_PATIENT_ID)).thenReturn(true);

            assertError(ErrorCode.SLIDE_FORBIDDEN,
                    () -> service.checkSlideEligibility(String.valueOf(OTHER_PATIENT_ID)));
        }
    }

    @Nested
    @DisplayName("SLIDE_UAS702_SUBMIT_SCORE")
    class SlideSubmitScoreTests {

        @Test
        @DisplayName("[Happy Path] Submits score with note and attaches active cycle without auto-creating")
        void submitSlideScore_withActiveCycleAndNote_persistsAndMapsAllFields() {
            LocalDate cycleStart = LocalDate.now(CLINIC_ZONE).minusDays(2);
            LocalDate scoreDate = LocalDate.now(CLINIC_ZONE);
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "in_progress")));
            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(true);
            when(dailyUasLogRepository.existsByPatientIdAndScoreDate(PATIENT_ID, scoreDate)).thenReturn(false);
            when(cycleRepository.findFirstByPatientIdAndCycleStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByStartDateDesc(
                    PATIENT_ID, "DANG_THEO_DOI", scoreDate, scoreDate)).thenReturn(Optional.of(activeCycle(cycleStart)));
            when(dailyUasLogRepository.saveAndFlush(any(DailyUasLog.class))).thenAnswer(inv -> {
                DailyUasLog log = inv.getArgument(0);
                log.setDailyUasLogId(15L);
                log.setDailyUasScore((short) 3);
                return log;
            });

            SlideUas7HistoryEntryResponse response = service.submitSlideScore(SlideSubmitUas7ScoreRequest.builder()
                    .medicalRecordId(String.valueOf(RECORD_ID))
                    .scoreDate(scoreDate)
                    .hss7(2)
                    .iss7(1)
                    .note("  Ngứa nhẹ buổi tối  ")
                    .build());

            org.mockito.ArgumentCaptor<DailyUasLog> captor = org.mockito.ArgumentCaptor.forClass(DailyUasLog.class);
            verify(dailyUasLogRepository).saveAndFlush(captor.capture());
            DailyUasLog persisted = captor.getValue();
            assertThat(persisted.getTrackingCycleId()).isEqualTo(CYCLE_ID);
            assertThat(persisted.getCycleDay()).isEqualTo((short) 3);
            assertThat(persisted.getChronicMedicalRecordId()).isEqualTo(RECORD_ID);
            assertThat(persisted.getNote()).isEqualTo("Ngứa nhẹ buổi tối");
            assertThat(persisted.getCreatedAt()).isNotNull();
            assertThat(persisted.getUpdatedAt()).isNotNull();

            assertThat(response.getId()).isEqualTo("15");
            assertThat(response.getMedicalRecordId()).isEqualTo(String.valueOf(RECORD_ID));
            assertThat(response.getScoreDate()).isEqualTo(scoreDate);
            assertThat(response.getHss7()).isEqualTo(2);
            assertThat(response.getIss7()).isEqualTo(1);
            assertThat(response.getDailyTotal()).isEqualTo(3);
            assertThat(response.getNote()).isEqualTo("Ngứa nhẹ buổi tối");
            assertThat(response.getCreatedAt()).isNotNull();
        }

        @Test
        @DisplayName("[Alternate Path] Submits score without active cycle (soft null) and computes daily_total fallback")
        void submitSlideScore_withoutActiveCycleAndNullGeneratedScore_attachesNullCycleAndComputesFallback() {
            LocalDate pastDate = LocalDate.now(CLINIC_ZONE).minusDays(3);
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "draft")));
            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(true);
            when(dailyUasLogRepository.existsByPatientIdAndScoreDate(PATIENT_ID, pastDate)).thenReturn(false);
            when(cycleRepository.findFirstByPatientIdAndCycleStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByStartDateDesc(
                    PATIENT_ID, "DANG_THEO_DOI", pastDate, pastDate)).thenReturn(Optional.empty());
            when(dailyUasLogRepository.saveAndFlush(any(DailyUasLog.class))).thenAnswer(inv -> {
                DailyUasLog log = inv.getArgument(0);
                log.setDailyUasLogId(16L);
                // Keep dailyUasScore null to simulate Mockito / pre-generated state
                return log;
            });

            SlideUas7HistoryEntryResponse response = service.submitSlideScore(SlideSubmitUas7ScoreRequest.builder()
                    .medicalRecordId(String.valueOf(RECORD_ID))
                    .scoreDate(pastDate)
                    .hss7(3)
                    .iss7(2)
                    .note("   ")
                    .build());

            org.mockito.ArgumentCaptor<DailyUasLog> captor = org.mockito.ArgumentCaptor.forClass(DailyUasLog.class);
            verify(dailyUasLogRepository).saveAndFlush(captor.capture());
            assertThat(captor.getValue().getTrackingCycleId()).isNull();
            assertThat(captor.getValue().getCycleDay()).isNull();
            assertThat(captor.getValue().getNote()).isNull();
            verify(cycleRepository, never()).saveAndFlush(any());

            assertThat(response.getDailyTotal()).isEqualTo(5);
            assertThat(response.getNote()).isNull();
        }

        @Test
        @DisplayName("[Unhappy Path] Future score_date or out-of-range hss7/iss7 throws 2003; missing required throws 2001")
        void submitSlideScore_validationErrors_throwExpectedCodes() {
            LocalDate today = LocalDate.now(CLINIC_ZONE);
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, () -> service.submitSlideScore(null));
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    () -> service.submitSlideScore(SlideSubmitUas7ScoreRequest.builder()
                            .medicalRecordId(" ").scoreDate(today).hss7(1).iss7(1).build()));
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    () -> service.submitSlideScore(SlideSubmitUas7ScoreRequest.builder()
                            .medicalRecordId("20").scoreDate(null).hss7(1).iss7(1).build()));
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    () -> service.submitSlideScore(SlideSubmitUas7ScoreRequest.builder()
                            .medicalRecordId("20").scoreDate(today).hss7(null).iss7(1).build()));

            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.submitSlideScore(SlideSubmitUas7ScoreRequest.builder()
                            .medicalRecordId("20").scoreDate(today.plusDays(1)).hss7(1).iss7(1).build()));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.submitSlideScore(SlideSubmitUas7ScoreRequest.builder()
                            .medicalRecordId("20").scoreDate(today).hss7(-1).iss7(1).build()));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.submitSlideScore(SlideSubmitUas7ScoreRequest.builder()
                            .medicalRecordId("20").scoreDate(today).hss7(1).iss7(4).build()));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.submitSlideScore(SlideSubmitUas7ScoreRequest.builder()
                            .medicalRecordId("abc").scoreDate(today).hss7(1).iss7(1).build()));
        }

        @Test
        @DisplayName("[Unhappy Path] Record missing or CAP throws 9994; foreign patient throws 1009; closed throws 1010")
        void submitSlideScore_recordErrors_throwCanonicalSlideCodes() {
            LocalDate today = LocalDate.now(CLINIC_ZONE);
            SlideSubmitUas7ScoreRequest req = SlideSubmitUas7ScoreRequest.builder()
                    .medicalRecordId(String.valueOf(RECORD_ID))
                    .scoreDate(today)
                    .hss7(1)
                    .iss7(2)
                    .build();

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.empty());
            assertError(ErrorCode.SLIDE_NOT_FOUND, () -> service.submitSlideScore(req));

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(OTHER_PATIENT_ID, "in_progress")));
            assertError(ErrorCode.SLIDE_FORBIDDEN, () -> service.submitSlideScore(req));

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(
                    MedicalRecord.builder()
                            .medicalRecordId(RECORD_ID)
                            .patientId(PATIENT_ID)
                            .medicalRecordType("CAP")
                            .status("in_progress")
                            .build()));
            assertError(ErrorCode.SLIDE_NOT_FOUND, () -> service.submitSlideScore(req));

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "in_progress")));
            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(false);
            assertError(ErrorCode.SLIDE_NOT_FOUND, () -> service.submitSlideScore(req));

            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(true);
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "completed")));
            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.submitSlideScore(req));

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "cancelled")));
            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.submitSlideScore(req));
        }

        @Test
        @DisplayName("[Unhappy Path] Duplicate score_date or constraint violation throws 1010 SLIDE_CONFLICT")
        void submitSlideScore_duplicateSameDay_throws1010() {
            LocalDate today = LocalDate.now(CLINIC_ZONE);
            SlideSubmitUas7ScoreRequest req = SlideSubmitUas7ScoreRequest.builder()
                    .medicalRecordId(String.valueOf(RECORD_ID))
                    .scoreDate(today)
                    .hss7(2)
                    .iss7(2)
                    .build();

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "in_progress")));
            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(true);
            when(dailyUasLogRepository.existsByPatientIdAndScoreDate(PATIENT_ID, today)).thenReturn(true);
            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.submitSlideScore(req));

            when(dailyUasLogRepository.existsByPatientIdAndScoreDate(PATIENT_ID, today)).thenReturn(false);
            when(cycleRepository.findFirstByPatientIdAndCycleStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByStartDateDesc(
                    PATIENT_ID, "DANG_THEO_DOI", today, today)).thenReturn(Optional.empty());
            when(dailyUasLogRepository.saveAndFlush(any(DailyUasLog.class)))
                    .thenThrow(new DataIntegrityViolationException(
                            "ERROR: duplicate key value violates unique constraint \"uq_nhatkyuas_benhnhan_ngay\""));

            assertError(ErrorCode.SLIDE_CONFLICT, () -> service.submitSlideScore(req));
        }

        @Test
        @DisplayName("[Timezone] Clinic zone Asia/Ho_Chi_Minh accepts today and rejects plusDays(1) with 2003")
        void submitSlideScore_clinicZoneAsiaHoChiMinh_acceptsTodayAndRejectsTomorrow() {
            LocalDate clinicToday = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
            assertThat(service.todayInClinicZone()).isEqualTo(clinicToday);

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "in_progress")));
            when(chronicUrticariaRecordRepository.existsById(RECORD_ID)).thenReturn(true);
            when(dailyUasLogRepository.existsByPatientIdAndScoreDate(PATIENT_ID, clinicToday)).thenReturn(false);
            when(cycleRepository.findFirstByPatientIdAndCycleStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByStartDateDesc(
                    PATIENT_ID, "DANG_THEO_DOI", clinicToday, clinicToday)).thenReturn(Optional.empty());
            when(dailyUasLogRepository.saveAndFlush(any(DailyUasLog.class))).thenAnswer(inv -> {
                DailyUasLog log = inv.getArgument(0);
                log.setDailyUasLogId(77L);
                return log;
            });

            SlideUas7HistoryEntryResponse accepted = service.submitSlideScore(SlideSubmitUas7ScoreRequest.builder()
                    .medicalRecordId(String.valueOf(RECORD_ID))
                    .scoreDate(clinicToday)
                    .hss7(1)
                    .iss7(2)
                    .build());
            assertThat(accepted.getScoreDate()).isEqualTo(clinicToday);

            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.submitSlideScore(SlideSubmitUas7ScoreRequest.builder()
                            .medicalRecordId(String.valueOf(RECORD_ID))
                            .scoreDate(clinicToday.plusDays(1))
                            .hss7(1)
                            .iss7(2)
                            .build()));
        }
    }

    @Nested
    @DisplayName("SLIDE_UAS704_GET_HISTORY")
    class SlideHistoryTests {

        @Test
        @DisplayName("[Happy Path] Patient fetches own history ASC including legacy null recordId and fallbacks")
        void getSlideHistory_patientOwnHistory_returnsAscWithFallbacks() {
            OffsetDateTime fallbackUpdated = OffsetDateTime.parse("2026-11-28T10:00:00Z");
            OffsetDateTime created = OffsetDateTime.parse("2026-11-29T10:00:00Z");
            when(dailyUasLogRepository.findSlideHistoryFiltered(PATIENT_ID, null, null, null)).thenReturn(List.of(
                    DailyUasLog.builder()
                            .dailyUasLogId(1L)
                            .chronicMedicalRecordId(null)
                            .patientId(PATIENT_ID)
                            .scoreDate(LocalDate.of(2026, 11, 28))
                            .whealScoreHss((short) 2)
                            .itchScoreIss((short) 1)
                            .dailyUasScore(null)
                            .note(null)
                            .createdAt(null)
                            .updatedAt(fallbackUpdated)
                            .build(),
                    DailyUasLog.builder()
                            .dailyUasLogId(2L)
                            .chronicMedicalRecordId(RECORD_ID)
                            .patientId(PATIENT_ID)
                            .scoreDate(LocalDate.of(2026, 11, 29))
                            .whealScoreHss((short) 1)
                            .itchScoreIss((short) 2)
                            .dailyUasScore((short) 3)
                            .note("Ổn hơn")
                            .createdAt(created)
                            .updatedAt(created)
                            .build()
            ));

            List<SlideUas7HistoryEntryResponse> entries = service.getSlideHistory(null, null, null, null);

            assertThat(entries).hasSize(2);
            assertThat(entries.get(0).getId()).isEqualTo("1");
            assertThat(entries.get(0).getMedicalRecordId()).isNull();
            assertThat(entries.get(0).getDailyTotal()).isEqualTo(3);
            assertThat(entries.get(0).getCreatedAt()).isEqualTo(fallbackUpdated);
            assertThat(entries.get(1).getId()).isEqualTo("2");
            assertThat(entries.get(1).getMedicalRecordId()).isEqualTo(String.valueOf(RECORD_ID));
            assertThat(entries.get(1).getNote()).isEqualTo("Ổn hơn");
        }

        @Test
        @DisplayName("[Happy Path] Patient filters own medical_record_id and date range")
        void getSlideHistory_patientWithRecordAndDateRange_filtersCorrectly() {
            LocalDate from = LocalDate.of(2026, 11, 20);
            LocalDate to = LocalDate.of(2026, 11, 30);
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "in_progress")));
            when(dailyUasLogRepository.findSlideHistoryFiltered(PATIENT_ID, RECORD_ID, from, to)).thenReturn(List.of());

            List<SlideUas7HistoryEntryResponse> entries =
                    service.getSlideHistory(String.valueOf(RECORD_ID), null, from, to);

            assertThat(entries).isEmpty();
            verify(dailyUasLogRepository).findSlideHistoryFiltered(PATIENT_ID, RECORD_ID, from, to);
        }

        @Test
        @DisplayName("[Alternate Path] Doctor fetches history by direct patient_id, account_id fallback, or medical_record_id")
        void getSlideHistory_doctorQueriesPatientOrRecord_succeeds() {
            authenticateAs(999L, "bac_si");

            // 1) Direct ma_benh_nhan
            when(patientRepository.existsById(PATIENT_ID)).thenReturn(true);
            when(dailyUasLogRepository.findSlideHistoryFiltered(PATIENT_ID, null, null, null)).thenReturn(List.of());
            assertThat(service.getSlideHistory(null, String.valueOf(PATIENT_ID), null, null)).isEmpty();

            // 2) Fallback taikhoan.ma_tai_khoan -> ma_nguoi
            when(patientRepository.existsById(ACCOUNT_ID)).thenReturn(false);
            assertThat(service.getSlideHistory(null, String.valueOf(ACCOUNT_ID), null, null)).isEmpty();
            verify(dailyUasLogRepository, org.mockito.Mockito.times(2))
                    .findSlideHistoryFiltered(PATIENT_ID, null, null, null);

            // 3) By medical_record_id
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(PATIENT_ID, "in_progress")));
            when(dailyUasLogRepository.findSlideHistoryFiltered(PATIENT_ID, RECORD_ID, null, null)).thenReturn(List.of());
            assertThat(service.getSlideHistory(String.valueOf(RECORD_ID), null, null, null)).isEmpty();

            // 4) Mismatched medical_record_id and patient_id returns empty without throwing
            when(patientRepository.existsById(OTHER_PATIENT_ID)).thenReturn(true);
            assertThat(service.getSlideHistory(String.valueOf(RECORD_ID), String.valueOf(OTHER_PATIENT_ID), null, null))
                    .isEmpty();
        }

        @Test
        @DisplayName("[Unhappy Path] Patient accessing foreign patient_id or medical_record_id throws 1009")
        void getSlideHistory_patientAccessingForeignData_throws1009() {
            when(patientRepository.existsById(OTHER_PATIENT_ID)).thenReturn(true);
            assertError(ErrorCode.SLIDE_FORBIDDEN,
                    () -> service.getSlideHistory(null, String.valueOf(OTHER_PATIENT_ID), null, null));

            // Even if foreign patientId is unstubbed/absent, patient must still receive 1009 (no ID enumeration)
            assertError(ErrorCode.SLIDE_FORBIDDEN,
                    () -> service.getSlideHistory(null, "8888", null, null));

            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(chronicRecord(OTHER_PATIENT_ID, "in_progress")));
            assertError(ErrorCode.SLIDE_FORBIDDEN,
                    () -> service.getSlideHistory(String.valueOf(RECORD_ID), null, null, null));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing resource throws 9994; invalid params throw 2003; doctor without filter throws 2001")
        void getSlideHistory_validationAndNotFound_throwsExpectedCodes() {
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.getSlideHistory(null, null, LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 1)));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.getSlideHistory("not-a-number", null, null, null));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.getSlideHistory(null, "not-a-number", null, null));

            when(medicalRecordRepository.findById(999L)).thenReturn(Optional.empty());
            assertError(ErrorCode.SLIDE_NOT_FOUND, () -> service.getSlideHistory("999", null, null, null));

            authenticateAs(999L, "DOCTOR");
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER, () -> service.getSlideHistory(null, null, null, null));
            when(patientRepository.existsById(9999L)).thenReturn(false);
            assertError(ErrorCode.SLIDE_NOT_FOUND, () -> service.getSlideHistory(null, "9999", null, null));
        }
    }

    @Nested
    @DisplayName("UAS7_SCORE_UPDATE_DAILY_SCORE")
    class UpdateDailyScoreTests {

        @Test
        @DisplayName("[Happy Path] Updating HSS preserves unspecified fields and recalculates the daily total")
        void updateDailyScore_hssOnly_updatesScoreAndPreservesFields() {
            DailyUasLog score = DailyUasLog.builder()
                    .dailyUasLogId(101L)
                    .trackingCycleId(CYCLE_ID)
                    .chronicMedicalRecordId(RECORD_ID)
                    .patientId(PATIENT_ID)
                    .scoreDate(LocalDate.of(2026, 11, 20))
                    .cycleDay((short) 4)
                    .whealScoreHss((short) 1)
                    .itchScoreIss((short) 2)
                    .dailyUasScore((short) 3)
                    .medicationAdherenceStatus("DUNG_DEU")
                    .dayStatus("HOP_LE")
                    .build();
            when(dailyUasLogRepository.findById(101L)).thenReturn(Optional.of(score));
            when(dailyUasLogRepository.saveAndFlush(any(DailyUasLog.class))).thenAnswer(invocation -> {
                DailyUasLog saved = invocation.getArgument(0);
                saved.setDailyUasScore((short) (saved.getWhealScoreHss() + saved.getItchScoreIss()));
                return saved;
            });

            var response = service.updateDailyScore(101L,
                    UpdateUas7DailyScoreRequest.builder().hssScore(3).build());

            assertThat(response.getUas7ScoreId()).isEqualTo(101L);
            assertThat(response.getDailyUasScore()).isEqualTo(5);
            assertThat(response.getIssScore()).isEqualTo(2);
            assertThat(response.getScoreDate()).isEqualTo(LocalDate.of(2026, 11, 20));
            assertThat(response.getCycleDayNumber()).isEqualTo(4);
            assertThat(response.getMedicationAdherenceStatus()).isEqualTo("DUNG_DEU");
            assertThat(response.getDailyStatus()).isEqualTo("HOP_LE");
            assertThat(response.getUpdatedAt()).isNotNull();
        }

        @Test
        @DisplayName("[Alternate Path] Updating medication and daily status leaves score values unchanged")
        void updateDailyScore_statusFields_updatesStatusesOnly() {
            DailyUasLog score = DailyUasLog.builder()
                    .dailyUasLogId(101L)
                    .trackingCycleId(CYCLE_ID)
                    .chronicMedicalRecordId(RECORD_ID)
                    .patientId(PATIENT_ID)
                    .scoreDate(LocalDate.of(2026, 11, 20))
                    .cycleDay((short) 1)
                    .whealScoreHss((short) 2)
                    .itchScoreIss((short) 1)
                    .dailyUasScore((short) 3)
                    .build();
            when(dailyUasLogRepository.findById(101L)).thenReturn(Optional.of(score));
            when(dailyUasLogRepository.saveAndFlush(any(DailyUasLog.class))).thenAnswer(invocation -> invocation.getArgument(0));

            var response = service.updateDailyScore(101L, UpdateUas7DailyScoreRequest.builder()
                    .medicationAdherenceStatus("  DUNG_DEU ")
                    .dailyStatus("KHONG_HOP_LE")
                    .build());

            assertThat(response.getHssScore()).isEqualTo(2);
            assertThat(response.getIssScore()).isEqualTo(1);
            assertThat(response.getMedicationAdherenceStatus()).isEqualTo("DUNG_DEU");
            assertThat(response.getDailyStatus()).isEqualTo("KHONG_HOP_LE");
        }

        @Test
        @DisplayName("[Unhappy Path] Missing fields, invalid score, status, identifier, or owner are rejected")
        void updateDailyScore_invalidInputOrOwner_throwsExpectedErrors() {
            assertError(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    () -> service.updateDailyScore(101L, new UpdateUas7DailyScoreRequest()));

            DailyUasLog score = DailyUasLog.builder()
                    .dailyUasLogId(101L)
                    .patientId(PATIENT_ID)
                    .whealScoreHss((short) 2)
                    .itchScoreIss((short) 2)
                    .build();
            when(dailyUasLogRepository.findById(101L)).thenReturn(Optional.of(score));
            assertError(ErrorCode.UAS7_SCORE_OUT_OF_RANGE,
                    () -> service.updateDailyScore(101L, UpdateUas7DailyScoreRequest.builder().issScore(4).build()));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.updateDailyScore(101L, UpdateUas7DailyScoreRequest.builder()
                            .dailyStatus("UNKNOWN").build()));
            assertError(ErrorCode.INVALID_PARAMETER_VALUE,
                    () -> service.updateDailyScore(101L, UpdateUas7DailyScoreRequest.builder()
                            .medicationAdherenceStatus(" ".repeat(51)).build()));

            when(dailyUasLogRepository.findById(999L)).thenReturn(Optional.empty());
            assertError(ErrorCode.RESOURCE_NOT_FOUND,
                    () -> service.updateDailyScore(999L, UpdateUas7DailyScoreRequest.builder().hssScore(1).build()));

            score.setPatientId(OTHER_PATIENT_ID);
            assertError(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    () -> service.updateDailyScore(101L, UpdateUas7DailyScoreRequest.builder().hssScore(1).build()));
        }

        @Test
        @DisplayName("[Exception Path] Repository failure propagates without returning a successful response")
        void updateDailyScore_repositoryFailure_propagatesException() {
            DailyUasLog score = DailyUasLog.builder().dailyUasLogId(101L).patientId(PATIENT_ID).build();
            when(dailyUasLogRepository.findById(101L)).thenReturn(Optional.of(score));
            when(dailyUasLogRepository.saveAndFlush(any(DailyUasLog.class)))
                    .thenThrow(new IllegalStateException("database unavailable"));

            assertThatThrownBy(() -> service.updateDailyScore(101L,
                            UpdateUas7DailyScoreRequest.builder().hssScore(1).build()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("database unavailable");
        }

        @Test
        @DisplayName("[Happy Path] Recalculates daily total from updated HSS and ISS even when entity holds stale generated score")
        void updateDailyScore_staleGeneratedTotal_recalculatesFromHssAndIss() {
            DailyUasLog score = DailyUasLog.builder()
                    .dailyUasLogId(101L)
                    .trackingCycleId(CYCLE_ID)
                    .chronicMedicalRecordId(RECORD_ID)
                    .patientId(PATIENT_ID)
                    .scoreDate(LocalDate.of(2026, 11, 20))
                    .cycleDay((short) 4)
                    .whealScoreHss((short) 1)
                    .itchScoreIss((short) 2)
                    .dailyUasScore((short) 3)
                    .medicationAdherenceStatus("DUNG_DEU")
                    .dayStatus("HOP_LE")
                    .build();
            when(dailyUasLogRepository.findById(101L)).thenReturn(Optional.of(score));
            when(dailyUasLogRepository.saveAndFlush(any(DailyUasLog.class))).thenAnswer(invocation -> invocation.getArgument(0));

            var response = service.updateDailyScore(101L,
                    UpdateUas7DailyScoreRequest.builder().hssScore(3).build());

            assertThat(response.getHssScore()).isEqualTo(3);
            assertThat(response.getIssScore()).isEqualTo(2);
            assertThat(response.getDailyUasScore()).isEqualTo(5);
        }

        @Test
        @DisplayName("[Security] Unassigned doctor cannot mutate daily UAS7 score; assigned doctor succeeds")
        void updateDailyScore_checksAssignedDoctorOwnership() {
            DailyUasLog score = DailyUasLog.builder()
                    .dailyUasLogId(101L)
                    .chronicMedicalRecordId(RECORD_ID)
                    .patientId(PATIENT_ID)
                    .whealScoreHss((short) 1)
                    .itchScoreIss((short) 2)
                    .build();
            MedicalRecord record = chronicRecord(PATIENT_ID, "in_progress");
            record.setAssignedDoctorId(77L);
            when(dailyUasLogRepository.findById(101L)).thenReturn(Optional.of(score));
            when(medicalRecordRepository.findById(RECORD_ID)).thenReturn(Optional.of(record));

            UserPrincipal otherDoctor = UserPrincipal.create(88L, 88L, "0900000088", "bac_si");
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(otherDoctor, null, otherDoctor.getAuthorities()));
            assertError(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                    () -> service.updateDailyScore(101L, UpdateUas7DailyScoreRequest.builder().hssScore(2).build()));

            UserPrincipal assignedDoctor = UserPrincipal.create(77L, 77L, "0900000077", "bac_si");
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(assignedDoctor, null, assignedDoctor.getAuthorities()));
            when(dailyUasLogRepository.saveAndFlush(any(DailyUasLog.class))).thenAnswer(inv -> inv.getArgument(0));
            var updated = service.updateDailyScore(101L, UpdateUas7DailyScoreRequest.builder().hssScore(2).build());
            assertThat(updated.getHssScore()).isEqualTo(2);
        }
    }
}
