package com.example.drmayday.features.uas7.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.entity.DailyUasLog;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.Uas7TrackingCycle;
import com.example.drmayday.entity.UserAccount;
import com.example.drmayday.features.uas7.dto.CreateUas7CycleRequest;
import com.example.drmayday.features.uas7.dto.CreateUas7ScoreRequest;
import com.example.drmayday.features.uas7.dto.SlideSubmitUas7ScoreRequest;
import com.example.drmayday.features.uas7.dto.SlideUas7EligibilityResponse;
import com.example.drmayday.features.uas7.dto.SlideUas7HistoryEntryResponse;
import com.example.drmayday.features.uas7.dto.Uas7CycleDetailResponse;
import com.example.drmayday.features.uas7.dto.Uas7CycleResponse;
import com.example.drmayday.features.uas7.dto.Uas7DailyScoreResponse;
import com.example.drmayday.features.uas7.dto.Uas7EligibilityResponse;
import com.example.drmayday.features.uas7.dto.Uas7ScoreResponse;
import com.example.drmayday.features.uas7.dto.UpdateUas7CycleStatusRequest;
import com.example.drmayday.features.uas7.dto.UpdateUas7DailyScoreRequest;
import com.example.drmayday.features.uas7.service.Uas7Service;
import com.example.drmayday.repository.ChronicUrticariaRecordRepository;
import com.example.drmayday.repository.DailyUasLogRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.PatientRepository;
import com.example.drmayday.repository.Uas7TrackingCycleRepository;
import com.example.drmayday.repository.UserAccountRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class Uas7ServiceImpl implements Uas7Service {

    private static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String RECORD_TYPE_ACUTE = "CAP";
    private static final String RECORD_TYPE_CHRONIC = "MAN";
    private static final Set<String> TERMINAL_RECORD_STATUSES = Set.of("completed", "cancelled");
    private static final String CYCLE_STATUS_ACTIVE = "DANG_THEO_DOI";
    private static final String CYCLE_STATUS_COMPLETED = "HOAN_THANH";
    private static final String CYCLE_STATUS_CANCELLED = "HUY";
    private static final Set<String> VALID_CYCLE_STATUSES =
            Set.of(CYCLE_STATUS_ACTIVE, CYCLE_STATUS_COMPLETED, CYCLE_STATUS_CANCELLED);
    private static final String DAY_STATUS_VALID = "HOP_LE";
    private static final int MEDICATION_STATUS_MAX_LENGTH = 50;

    private final MedicalRecordRepository medicalRecordRepository;
    private final ChronicUrticariaRecordRepository chronicUrticariaRecordRepository;
    private final Uas7TrackingCycleRepository cycleRepository;
    private final DailyUasLogRepository dailyUasLogRepository;
    private final PatientRepository patientRepository;
    private final UserAccountRepository userAccountRepository;
    private final Clock clock;

    public Uas7ServiceImpl(MedicalRecordRepository medicalRecordRepository,
                           ChronicUrticariaRecordRepository chronicUrticariaRecordRepository,
                           Uas7TrackingCycleRepository cycleRepository,
                           DailyUasLogRepository dailyUasLogRepository,
                           PatientRepository patientRepository,
                           UserAccountRepository userAccountRepository) {
        this(medicalRecordRepository, chronicUrticariaRecordRepository, cycleRepository,
                dailyUasLogRepository, patientRepository, userAccountRepository, Clock.system(CLINIC_ZONE));
    }

    @Autowired
    public Uas7ServiceImpl(MedicalRecordRepository medicalRecordRepository,
                           ChronicUrticariaRecordRepository chronicUrticariaRecordRepository,
                           Uas7TrackingCycleRepository cycleRepository,
                           DailyUasLogRepository dailyUasLogRepository,
                           PatientRepository patientRepository,
                           UserAccountRepository userAccountRepository,
                           Clock clock) {
        this.medicalRecordRepository = medicalRecordRepository;
        this.chronicUrticariaRecordRepository = chronicUrticariaRecordRepository;
        this.cycleRepository = cycleRepository;
        this.dailyUasLogRepository = dailyUasLogRepository;
        this.patientRepository = patientRepository;
        this.userAccountRepository = userAccountRepository;
        this.clock = clock != null ? clock : Clock.system(CLINIC_ZONE);
    }

    @Override
    @Transactional(readOnly = true)
    public Uas7EligibilityResponse checkEligibility() {
        Long patientId = resolveCurrentPatientId();
        MedicalRecord activeRecord = medicalRecordRepository
                .findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
                        patientId, RECORD_TYPE_CHRONIC, TERMINAL_RECORD_STATUSES)
                .filter(record -> chronicUrticariaRecordRepository.existsById(record.getMedicalRecordId()))
                .orElseThrow(() -> new AppException(ErrorCode.UAS7_NO_ACTIVE_RECORD));

        LocalDate today = todayInClinicZone();
        Uas7TrackingCycle activeCycle = cycleRepository
                .findFirstByPatientIdAndCycleStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByStartDateDesc(
                        patientId, CYCLE_STATUS_ACTIVE, today, today)
                .orElse(null);

        Integer currentDayInCycle = activeCycle != null
                ? (int) ChronoUnit.DAYS.between(activeCycle.getStartDate(), today) + 1
                : null;

        DailyUasLog todayLog = dailyUasLogRepository.findByPatientIdAndScoreDate(patientId, today).orElse(null);

        return Uas7EligibilityResponse.builder()
                .eligible(true)
                .activeRecordId(String.valueOf(activeRecord.getMedicalRecordId()))
                .activeCycleId(activeCycle != null ? String.valueOf(activeCycle.getTrackingCycleId()) : null)
                .currentDayInCycle(currentDayInCycle)
                .scoredToday(todayLog != null)
                .todayScoreId(todayLog != null ? String.valueOf(todayLog.getDailyUasLogId()) : null)
                .build();
    }

    @Override
    @Transactional
    public Uas7ScoreResponse createScore(CreateUas7ScoreRequest request) {
        if (request == null || request.getRecordId() == null
                || request.getHssScore() == null || request.getIssScore() == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        int hss = request.getHssScore();
        int iss = request.getIssScore();
        if (hss < 0 || hss > 3 || iss < 0 || iss > 3) {
            throw new AppException(ErrorCode.UAS7_SCORE_OUT_OF_RANGE);
        }

        String medicationStatus = trimToNull(request.getTrangThaiDungThuoc());
        if (medicationStatus != null && medicationStatus.length() > MEDICATION_STATUS_MAX_LENGTH) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "trang_thai_dung_thuoc không được dài quá 50 ký tự");
        }

        Long patientId = resolveCurrentPatientId();
        MedicalRecord record = medicalRecordRepository.findById(request.getRecordId()).orElse(null);
        if (record == null
                || !patientId.equals(record.getPatientId())
                || !RECORD_TYPE_CHRONIC.equals(record.getMedicalRecordType())
                || TERMINAL_RECORD_STATUSES.contains(record.getStatus())
                || !chronicUrticariaRecordRepository.existsById(record.getMedicalRecordId())) {
            throw new AppException(ErrorCode.UAS7_NO_ACTIVE_RECORD);
        }

        LocalDate today = todayInClinicZone();
        LocalDate scoreDate = request.getDate() != null ? request.getDate() : today;
        if (scoreDate.isAfter(today)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Ngày chấm điểm UAS7 không được ở tương lai");
        }
        if (dailyUasLogRepository.existsByPatientIdAndScoreDate(patientId, scoreDate)) {
            throw new AppException(ErrorCode.UAS7_RECORD_ALREADY_EXISTS_TODAY);
        }

        Uas7TrackingCycle cycle = cycleRepository
                .findFirstByPatientIdAndCycleStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByStartDateDesc(
                        patientId, CYCLE_STATUS_ACTIVE, scoreDate, scoreDate)
                .orElseGet(() -> createAutomaticCycle(patientId, scoreDate));

        short cycleDay = (short) (ChronoUnit.DAYS.between(cycle.getStartDate(), scoreDate) + 1);
        OffsetDateTime now = nowInClinicZone();

        DailyUasLog logEntry = DailyUasLog.builder()
                .trackingCycleId(cycle.getTrackingCycleId())
                .chronicMedicalRecordId(record.getMedicalRecordId())
                .patientId(patientId)
                .scoreDate(scoreDate)
                .cycleDay(cycleDay)
                .whealScoreHss((short) hss)
                .itchScoreIss((short) iss)
                .medicationAdherenceStatus(medicationStatus)
                .dayStatus(DAY_STATUS_VALID)
                .updatedAt(now)
                .build();

        try {
            DailyUasLog saved = dailyUasLogRepository.saveAndFlush(logEntry);
            return toScoreResponse(saved);
        } catch (DataIntegrityViolationException ex) {
            if (hasConstraint(ex, "uq_nhatkyuas_benhnhan_ngay")) {
                throw new AppException(ErrorCode.UAS7_RECORD_ALREADY_EXISTS_TODAY);
            }
            throw ex;
        }
    }

    /** UAS7_SCORE_UPDATE_DAILY_SCORE - Updates supplied HSS7, ISS7, medication-adherence, or daily-status fields without changing the score date or cycle day. */
    @Override
    @Transactional
    public Uas7DailyScoreResponse updateDailyScore(Long uas7ScoreId, UpdateUas7DailyScoreRequest request) {
        if (uas7ScoreId == null || request == null
                || (request.getHssScore() == null
                && request.getIssScore() == null
                && request.getMedicationAdherenceStatus() == null
                && request.getDailyStatus() == null)) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        DailyUasLog logEntry = dailyUasLogRepository.findById(uas7ScoreId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        checkDailyScoreWriteAccess(logEntry);

        if ((request.getHssScore() != null && (request.getHssScore() < 0 || request.getHssScore() > 3))
                || (request.getIssScore() != null && (request.getIssScore() < 0 || request.getIssScore() > 3))) {
            throw new AppException(ErrorCode.UAS7_SCORE_OUT_OF_RANGE);
        }

        String medicationStatus = trimToNull(request.getMedicationAdherenceStatus());
        if (request.getMedicationAdherenceStatus() != null
                && (medicationStatus == null || medicationStatus.length() > MEDICATION_STATUS_MAX_LENGTH)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "medication_adherence_status must contain 1 to 50 non-whitespace characters");
        }

        String dayStatus = trimToNull(request.getDailyStatus());
        if (request.getDailyStatus() != null
                && (dayStatus == null || !Set.of(DAY_STATUS_VALID, "KHONG_HOP_LE").contains(dayStatus))) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "daily_status must be HOP_LE or KHONG_HOP_LE");
        }

        if (request.getHssScore() != null) {
            logEntry.setWhealScoreHss(request.getHssScore().shortValue());
        }
        if (request.getIssScore() != null) {
            logEntry.setItchScoreIss(request.getIssScore().shortValue());
        }
        if (request.getMedicationAdherenceStatus() != null) {
            logEntry.setMedicationAdherenceStatus(medicationStatus);
        }
        if (request.getDailyStatus() != null) {
            logEntry.setDayStatus(dayStatus);
        }
        logEntry.setUpdatedAt(nowInClinicZone());

        return toDailyScoreResponse(dailyUasLogRepository.saveAndFlush(logEntry));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Uas7ScoreResponse> getPatientScores(String patientIdStr,
                                                    LocalDate fromDate,
                                                    LocalDate toDate,
                                                    String cycleIdStr) {
        Long patientId = parseId(patientIdStr, ErrorCode.USER_ACCOUNT_NOT_FOUND);
        requirePatientExists(patientId);
        checkPatientOwnership(patientId, true);

        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "from_date phải nhỏ hơn hoặc bằng to_date");
        }

        Long cycleId = null;
        if (cycleIdStr != null && !cycleIdStr.isBlank()) {
            cycleId = parseId(cycleIdStr, ErrorCode.INVALID_PARAMETER_VALUE);
        }

        return dailyUasLogRepository.findByPatientIdFiltered(patientId, fromDate, toDate, cycleId).stream()
                .map(this::toScoreResponse)
                .toList();
    }

    @Override
    @Transactional
    public Uas7CycleResponse createCycle(String patientIdStr, CreateUas7CycleRequest request) {
        Long patientId = parseId(patientIdStr, ErrorCode.USER_ACCOUNT_NOT_FOUND);
        requirePatientExists(patientId);
        checkPatientOwnership(patientId, false);

        if (request == null || request.getNgayBatDau() == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        requireActiveChronicRecord(patientId);

        LocalDate start = request.getNgayBatDau();
        LocalDate end = start.plusDays(6);
        if (cycleRepository.existsOverlappingActive(patientId, start, end)) {
            throw new AppException(ErrorCode.UAS7_OVERLAPPING_CYCLE);
        }

        OffsetDateTime now = nowInClinicZone();
        Uas7TrackingCycle saved = cycleRepository.saveAndFlush(Uas7TrackingCycle.builder()
                .patientId(patientId)
                .startDate(start)
                .endDate(end)
                .cycleStatus(CYCLE_STATUS_ACTIVE)
                .createdAt(now)
                .updatedAt(now)
                .build());

        return toCycleResponse(saved, 0, false);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Uas7CycleResponse> getPatientCycles(String patientIdStr) {
        Long patientId = parseId(patientIdStr, ErrorCode.USER_ACCOUNT_NOT_FOUND);
        requirePatientExists(patientId);
        checkPatientOwnership(patientId, true);

        List<Uas7TrackingCycle> cycles = cycleRepository
                .findByPatientIdOrderByStartDateDescTrackingCycleIdDesc(patientId);
        if (cycles.isEmpty()) {
            return List.of();
        }

        List<Long> cycleIds = cycles.stream()
                .map(cycle -> cycle.getTrackingCycleId())
                .toList();
        Map<Long, Integer> validDaysByCycle = new HashMap<>();
        for (Object[] row : dailyUasLogRepository.countByTrackingCycleIdsAndDayStatus(cycleIds, DAY_STATUS_VALID)) {
            Long id = ((Number) row[0]).longValue();
            Integer count = ((Number) row[1]).intValue();
            validDaysByCycle.put(id, count);
        }

        return cycles.stream()
                .map(c -> toCycleResponse(c, validDaysByCycle.getOrDefault(c.getTrackingCycleId(), 0), false))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Uas7CycleDetailResponse getCycleDetail(String cycleIdStr) {
        Long cycleId = parseId(cycleIdStr, ErrorCode.UAS7_CYCLE_NOT_FOUND);
        Uas7TrackingCycle cycle = cycleRepository.findById(cycleId)
                .orElseThrow(() -> new AppException(ErrorCode.UAS7_CYCLE_NOT_FOUND));
        checkPatientOwnership(cycle.getPatientId(), true);

        List<DailyUasLog> logs = dailyUasLogRepository.findByTrackingCycleIdOrderByScoreDateAsc(cycleId);
        int validDays = (int) logs.stream()
                .filter(logEntry -> DAY_STATUS_VALID.equals(logEntry.getDayStatus()))
                .count();

        return Uas7CycleDetailResponse.builder()
                .cycleId(String.valueOf(cycle.getTrackingCycleId()))
                .patientId(String.valueOf(cycle.getPatientId()))
                .ngayBatDau(cycle.getStartDate())
                .ngayKetThuc(cycle.getEndDate())
                .trangThaiChuKy(cycle.getCycleStatus())
                .soNgayHopLe(validDays)
                .thoiDiemTao(cycle.getCreatedAt())
                .logs(logs.stream().map(this::toScoreResponse).toList())
                .build();
    }

    @Override
    @Transactional
    public Uas7CycleResponse updateCycleStatus(String cycleIdStr, UpdateUas7CycleStatusRequest request) {
        Long cycleId = parseId(cycleIdStr, ErrorCode.UAS7_CYCLE_NOT_FOUND);
        Uas7TrackingCycle cycle = cycleRepository.findById(cycleId)
                .orElseThrow(() -> new AppException(ErrorCode.UAS7_CYCLE_NOT_FOUND));
        checkPatientOwnership(cycle.getPatientId(), false);

        if (request == null || request.getTrangThaiChuKy() == null || request.getTrangThaiChuKy().isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        String nextStatus = request.getTrangThaiChuKy().trim();
        if (!VALID_CYCLE_STATUSES.contains(nextStatus)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "trang_thai_chu_ky không hợp lệ, chỉ chấp nhận: DANG_THEO_DOI, HOAN_THANH, HUY");
        }

        if (!CYCLE_STATUS_ACTIVE.equals(cycle.getCycleStatus()) || CYCLE_STATUS_ACTIVE.equals(nextStatus)) {
            throw new AppException(ErrorCode.UAS7_INVALID_CYCLE_STATUS_TRANSITION);
        }

        cycle.setCycleStatus(nextStatus);
        cycle.setUpdatedAt(nowInClinicZone());
        Uas7TrackingCycle saved = cycleRepository.saveAndFlush(cycle);
        int validDays = (int) dailyUasLogRepository.countByTrackingCycleIdAndDayStatus(cycleId, DAY_STATUS_VALID);

        return toCycleResponse(saved, validDays, true);
    }

    @Override
    @Transactional(readOnly = true)
    public SlideUas7EligibilityResponse checkSlideEligibility(String patientIdParam) {
        String normalizedPatientParam = trimToNull(patientIdParam);
        Long targetPatientId = resolvePatientIdForEligibility(normalizedPatientParam);
        if (targetPatientId == null) {
            String reason = (normalizedPatientParam == null && isPrivilegedCaller())
                    ? "Cần cung cấp patient_id để kiểm tra điều kiện UAS7."
                    : (!isPatientCaller() && normalizedPatientParam == null)
                            ? "Chỉ tài khoản bệnh nhân hoặc truy vấn theo patient_id mới kiểm tra được điều kiện UAS7."
                            : "Không tìm thấy hồ sơ bệnh nhân.";
            return SlideUas7EligibilityResponse.builder()
                    .eligible(false)
                    .medicalRecordId(null)
                    .reason(reason)
                    .build();
        }

        MedicalRecord activeChronic = medicalRecordRepository
                .findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
                        targetPatientId, RECORD_TYPE_CHRONIC, TERMINAL_RECORD_STATUSES)
                .filter(record -> chronicUrticariaRecordRepository.existsById(record.getMedicalRecordId()))
                .orElse(null);

        if (activeChronic != null) {
            return SlideUas7EligibilityResponse.builder()
                    .eligible(true)
                    .medicalRecordId(String.valueOf(activeChronic.getMedicalRecordId()))
                    .reason(null)
                    .build();
        }

        boolean hasActiveAcute = medicalRecordRepository
                .findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
                        targetPatientId, RECORD_TYPE_ACUTE, TERMINAL_RECORD_STATUSES)
                .isPresent();

        String reason = hasActiveAcute
                ? "Thang điểm UAS7 chỉ áp dụng cho hồ sơ mề đay mạn tính đang hoạt động."
                : "Bạn chưa có hồ sơ mề đay mạn tính đang hoạt động.";

        return SlideUas7EligibilityResponse.builder()
                .eligible(false)
                .medicalRecordId(null)
                .reason(reason)
                .build();
    }

    @Override
    @Transactional
    public SlideUas7HistoryEntryResponse submitSlideScore(SlideSubmitUas7ScoreRequest request) {
        if (request == null || trimToNull(request.getMedicalRecordId()) == null
                || request.getScoreDate() == null
                || request.getHss7() == null
                || request.getIss7() == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        int hss = request.getHss7();
        int iss = request.getIss7();
        if (hss < 0 || hss > 3 || iss < 0 || iss > 3) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Điểm HSS7 và ISS7 phải nằm trong khoảng từ 0 đến 3");
        }

        LocalDate scoreDate = request.getScoreDate();
        if (scoreDate.isAfter(todayInClinicZone())) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Ngày chấm điểm không được lớn hơn ngày hiện tại");
        }

        Long recordId = parsePositiveId(request.getMedicalRecordId(), "medical_record_id");
        Long patientId = resolveCurrentPatientId();

        MedicalRecord record = medicalRecordRepository.findById(recordId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy hồ sơ bệnh án: " + recordId));

        if (!patientId.equals(record.getPatientId())) {
            throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                    "Không có quyền chấm điểm UAS7 cho hồ sơ của bệnh nhân khác");
        }
        if (!RECORD_TYPE_CHRONIC.equals(record.getMedicalRecordType())
                || !chronicUrticariaRecordRepository.existsById(record.getMedicalRecordId())) {
            throw new AppException(ErrorCode.SLIDE_NOT_FOUND,
                    "Hồ sơ bệnh án không phải loại mề đay mạn tính hợp lệ");
        }
        if (isTerminalRecordStatus(record.getStatus())) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Hồ sơ bệnh án đã đóng, không thể chấm điểm UAS7 mới");
        }

        if (dailyUasLogRepository.existsByPatientIdAndScoreDate(patientId, scoreDate)) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Bạn đã chấm điểm UAS7 cho ngày này rồi. Mỗi ngày chỉ được gửi một lần.");
        }

        Uas7TrackingCycle activeCycle = cycleRepository
                .findFirstByPatientIdAndCycleStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByStartDateDesc(
                        patientId, CYCLE_STATUS_ACTIVE, scoreDate, scoreDate)
                .orElse(null);

        Long cycleId = null;
        Short cycleDay = null;
        if (activeCycle != null) {
            long dayOffset = ChronoUnit.DAYS.between(activeCycle.getStartDate(), scoreDate) + 1;
            if (dayOffset >= 1 && dayOffset <= 7) {
                cycleId = activeCycle.getTrackingCycleId();
                cycleDay = (short) dayOffset;
            }
        }

        OffsetDateTime now = nowInClinicZone();
        DailyUasLog logEntry = DailyUasLog.builder()
                .trackingCycleId(cycleId)
                .chronicMedicalRecordId(record.getMedicalRecordId())
                .patientId(patientId)
                .scoreDate(scoreDate)
                .cycleDay(cycleDay)
                .whealScoreHss((short) hss)
                .itchScoreIss((short) iss)
                .dayStatus(DAY_STATUS_VALID)
                .note(trimToNull(request.getNote()))
                .createdAt(now)
                .updatedAt(now)
                .build();

        try {
            DailyUasLog saved = dailyUasLogRepository.saveAndFlush(logEntry);
            return toSlideHistoryEntryResponse(saved);
        } catch (DataIntegrityViolationException ex) {
            if (isDuplicateScoreConstraintViolation(ex)) {
                throw new AppException(ErrorCode.SLIDE_CONFLICT,
                        "Bạn đã chấm điểm UAS7 cho ngày này rồi. Mỗi ngày chỉ được gửi một lần.");
            }
            throw ex;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<SlideUas7HistoryEntryResponse> getSlideHistory(String medicalRecordIdStr,
                                                               String patientIdStr,
                                                               LocalDate fromDate,
                                                               LocalDate toDate) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "from_date phải nhỏ hơn hoặc bằng to_date");
        }

        String normalizedRecordId = trimToNull(medicalRecordIdStr);
        String normalizedPatientId = trimToNull(patientIdStr);
        Long recordId = normalizedRecordId != null ? parsePositiveId(normalizedRecordId, "medical_record_id") : null;
        boolean privileged = isPrivilegedCaller();
        Long requestedPatientId = resolveRequestedPatientIdForHistory(normalizedPatientId, privileged);

        Long targetPatientId = requestedPatientId;
        if (recordId != null) {
            MedicalRecord record = medicalRecordRepository.findById(recordId)
                    .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                            "Không tìm thấy hồ sơ bệnh án: " + recordId));
            if (!privileged && !resolveCurrentPatientId().equals(record.getPatientId())) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Không có quyền xem lịch sử UAS7 của hồ sơ khác");
            }
            if (targetPatientId != null && !targetPatientId.equals(record.getPatientId())) {
                return List.of();
            }
            targetPatientId = record.getPatientId();
        } else if (targetPatientId == null) {
            targetPatientId = resolveDefaultHistoryPatientId(privileged);
        }

        return dailyUasLogRepository.findSlideHistoryFiltered(targetPatientId, recordId, fromDate, toDate)
                .stream()
                .map(this::toSlideHistoryEntryResponse)
                .toList();
    }

    private Long resolveRequestedPatientIdForHistory(String normalizedPatientId, boolean privileged) {
        if (normalizedPatientId == null) {
            return null;
        }
        Long parsedCandidate = parsePositiveId(normalizedPatientId, "patient_id");
        Long resolvedPatientId = tryResolveSlidePatientId(normalizedPatientId);
        if (!privileged) {
            if (!isPatientCaller()) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Không có quyền xem lịch sử UAS7 của bệnh nhân khác");
            }
            Long currentPatientId = resolveCurrentPatientId();
            Long effectiveId = resolvedPatientId != null ? resolvedPatientId : parsedCandidate;
            if (!currentPatientId.equals(effectiveId)) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Không có quyền xem lịch sử UAS7 của bệnh nhân khác");
            }
            return currentPatientId;
        }
        if (resolvedPatientId == null) {
            throw new AppException(ErrorCode.SLIDE_NOT_FOUND,
                    "Không tìm thấy bệnh nhân: " + normalizedPatientId);
        }
        return resolvedPatientId;
    }

    private Long resolveDefaultHistoryPatientId(boolean privileged) {
        if (isPatientCaller()) {
            return resolveCurrentPatientId();
        }
        if (!privileged) {
            throw new AppException(ErrorCode.SLIDE_FORBIDDEN, "Không có quyền xem lịch sử UAS7");
        }
        throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER,
                "Cần cung cấp patient_id hoặc medical_record_id để tra cứu lịch sử UAS7");
    }

    private Long resolvePatientIdForEligibility(String normalizedPatientParam) {
        if (isPrivilegedCaller()) {
            if (normalizedPatientParam == null) {
                return isPatientCaller() ? resolveCurrentPatientId() : null;
            }
            return tryResolveSlidePatientId(normalizedPatientParam);
        }

        if (!isPatientCaller()) {
            if (normalizedPatientParam != null) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Không có quyền kiểm tra điều kiện UAS7 của bệnh nhân khác");
            }
            return null;
        }

        Long currentPatientId = resolveCurrentPatientId();
        if (normalizedPatientParam != null) {
            Long parsedCandidate = parsePositiveId(normalizedPatientParam, "patient_id");
            Long resolved = tryResolveSlidePatientId(normalizedPatientParam);
            Long effectiveId = resolved != null ? resolved : parsedCandidate;
            if (!currentPatientId.equals(effectiveId)) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Không có quyền kiểm tra điều kiện UAS7 của bệnh nhân khác");
            }
        }
        return currentPatientId;
    }

    private Long tryResolveSlidePatientId(String rawPatientId) {
        Long candidateId = parsePositiveIdOrNull(rawPatientId);
        if (candidateId == null) {
            return null;
        }
        if (patientRepository.existsById(candidateId)) {
            return candidateId;
        }
        UserAccount account = userAccountRepository.findById(candidateId).orElse(null);
        if (account != null && account.getPerson() != null
                && patientRepository.existsById(account.getPerson().getPersonId())) {
            return account.getPerson().getPersonId();
        }
        return null;
    }

    private Long parsePositiveIdOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            long parsed = Long.parseLong(value.trim());
            return parsed > 0 ? parsed : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private boolean isPrivilegedCaller() {
        return SecurityUtils.hasRole("ADMIN")
                || SecurityUtils.hasRole("QUAN_TRI")
                || SecurityUtils.hasRole("DOCTOR")
                || SecurityUtils.hasRole("BAC_SI")
                || SecurityUtils.hasRole("NURSE")
                || SecurityUtils.hasRole("DIEU_DUONG");
    }

    private boolean isPatientCaller() {
        return SecurityUtils.hasRole("PATIENT") || SecurityUtils.hasRole("BENH_NHAN");
    }

    private boolean isTerminalRecordStatus(String status) {
        return status != null && TERMINAL_RECORD_STATUSES.contains(status.toLowerCase(Locale.ROOT));
    }

    private Long parsePositiveId(String rawId, String paramName) {
        Long parsed = parsePositiveIdOrNull(rawId);
        if (parsed == null) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, paramName + " không hợp lệ: " + rawId);
        }
        return parsed;
    }

    private boolean isDuplicateScoreConstraintViolation(DataIntegrityViolationException ex) {
        return hasConstraint(ex, "uq_nhatkyuas_benhnhan_ngay")
                || hasConstraint(ex, "duplicate key")
                || hasConstraint(ex, "unique constraint")
                || hasConstraint(ex, "violates unique");
    }

    private SlideUas7HistoryEntryResponse toSlideHistoryEntryResponse(DailyUasLog logEntry) {
        int hss = logEntry.getWhealScoreHss() != null ? logEntry.getWhealScoreHss().intValue() : 0;
        int iss = logEntry.getItchScoreIss() != null ? logEntry.getItchScoreIss().intValue() : 0;
        int dailyTotal = logEntry.getDailyUasScore() != null
                ? logEntry.getDailyUasScore().intValue()
                : (hss + iss);
        OffsetDateTime createdAt = logEntry.getCreatedAt() != null
                ? logEntry.getCreatedAt()
                : logEntry.getUpdatedAt();

        return SlideUas7HistoryEntryResponse.builder()
                .id(logEntry.getDailyUasLogId() != null ? String.valueOf(logEntry.getDailyUasLogId()) : null)
                .medicalRecordId(logEntry.getChronicMedicalRecordId() != null
                        ? String.valueOf(logEntry.getChronicMedicalRecordId())
                        : null)
                .scoreDate(logEntry.getScoreDate())
                .hss7(hss)
                .iss7(iss)
                .dailyTotal(dailyTotal)
                .note(logEntry.getNote())
                .createdAt(createdAt)
                .build();
    }

    private Uas7TrackingCycle createAutomaticCycle(Long patientId, LocalDate startDate) {
        LocalDate endDate = startDate.plusDays(6);
        if (cycleRepository.existsOverlappingActive(patientId, startDate, endDate)) {
            throw new AppException(ErrorCode.UAS7_OVERLAPPING_CYCLE);
        }
        OffsetDateTime now = nowInClinicZone();
        return cycleRepository.saveAndFlush(Uas7TrackingCycle.builder()
                .patientId(patientId)
                .startDate(startDate)
                .endDate(endDate)
                .cycleStatus(CYCLE_STATUS_ACTIVE)
                .createdAt(now)
                .updatedAt(now)
                .build());
    }

    private Long resolveCurrentPatientId() {
        UserPrincipal principal = SecurityUtils.getCurrentUser();
        if (principal.getPersonId() != null) {
            return principal.getPersonId();
        }
        Long currentUserId = principal.getUserId();
        UserAccount account = userAccountRepository.findById(currentUserId).orElse(null);
        if (account == null || account.getPerson() == null || account.getPerson().getPersonId() == null) {
            throw new AppException(ErrorCode.USER_NOT_AUTHENTICATED);
        }
        return account.getPerson().getPersonId();
    }

    private void checkDailyScoreWriteAccess(DailyUasLog logEntry) {
        if (SecurityUtils.hasRole("ADMIN") || SecurityUtils.hasRole("QUAN_TRI")) {
            return;
        }
        if (SecurityUtils.hasRole("BAC_SI") || SecurityUtils.hasRole("DOCTOR")) {
            Long doctorPersonId = SecurityUtils.getCurrentPersonId();
            MedicalRecord record = logEntry.getChronicMedicalRecordId() != null
                    ? medicalRecordRepository.findById(logEntry.getChronicMedicalRecordId()).orElse(null)
                    : medicalRecordRepository
                            .findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
                                    logEntry.getPatientId(), RECORD_TYPE_CHRONIC, TERMINAL_RECORD_STATUSES)
                            .orElse(null);
            if (record == null || !Objects.equals(record.getAssignedDoctorId(), doctorPersonId)) {
                throw new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA,
                        "Chỉ bác sĩ phụ trách hồ sơ mới có quyền cập nhật điểm UAS7");
            }
            return;
        }
        checkPatientOwnership(logEntry.getPatientId(), false);
    }

    private MedicalRecord requireActiveChronicRecord(Long patientId) {
        return medicalRecordRepository
                .findFirstByPatientIdAndMedicalRecordTypeAndStatusNotInOrderByMedicalRecordIdDesc(
                        patientId, RECORD_TYPE_CHRONIC, TERMINAL_RECORD_STATUSES)
                .filter(record -> chronicUrticariaRecordRepository.existsById(record.getMedicalRecordId()))
                .orElseThrow(() -> new AppException(ErrorCode.UAS7_NO_ACTIVE_RECORD));
    }

    private void checkPatientOwnership(Long targetPatientId, boolean allowClinicalStaff) {
        if (SecurityUtils.hasRole("ADMIN")) {
            return;
        }
        if (allowClinicalStaff && (SecurityUtils.hasRole("BAC_SI")
                || SecurityUtils.hasRole("DOCTOR")
                || SecurityUtils.hasRole("DIEU_DUONG")
                || SecurityUtils.hasRole("NURSE"))) {
            return;
        }
        Long currentPatientId = resolveCurrentPatientId();
        if (!targetPatientId.equals(currentPatientId)) {
            throw new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA);
        }
    }

    private void requirePatientExists(Long patientId) {
        if (!patientRepository.existsById(patientId)) {
            throw new AppException(ErrorCode.USER_ACCOUNT_NOT_FOUND);
        }
    }

    private Long parseId(String value, ErrorCode errorCode) {
        if (value == null || value.isBlank()) {
            throw new AppException(errorCode);
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ex) {
            throw new AppException(errorCode);
        }
    }

    LocalDate todayInClinicZone() {
        return LocalDate.now(clock.withZone(CLINIC_ZONE));
    }

    private OffsetDateTime nowInClinicZone() {
        return OffsetDateTime.now(clock.withZone(CLINIC_ZONE));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private boolean hasConstraint(Throwable throwable, String constraintName) {
        for (Throwable cause = throwable; cause != null; cause = cause.getCause()) {
            String message = cause.getMessage();
            if (message != null && message.toLowerCase(Locale.ROOT).contains(constraintName)) {
                return true;
            }
        }
        return false;
    }

    private Uas7ScoreResponse toScoreResponse(DailyUasLog logEntry) {
        int hss = logEntry.getWhealScoreHss() != null ? logEntry.getWhealScoreHss().intValue() : 0;
        int iss = logEntry.getItchScoreIss() != null ? logEntry.getItchScoreIss().intValue() : 0;
        int total = logEntry.getDailyUasScore() != null ? logEntry.getDailyUasScore().intValue() : (hss + iss);

        return Uas7ScoreResponse.builder()
                .uas7Id(String.valueOf(logEntry.getDailyUasLogId()))
                .recordId(logEntry.getChronicMedicalRecordId() != null
                        ? String.valueOf(logEntry.getChronicMedicalRecordId())
                        : null)
                .cycleId(logEntry.getTrackingCycleId() != null
                        ? String.valueOf(logEntry.getTrackingCycleId())
                        : null)
                .hssScore(hss)
                .issScore(iss)
                .totalScore(total)
                .ngayChamDiem(logEntry.getScoreDate())
                .ngayThuMayTrongChuKy(logEntry.getCycleDay() != null ? logEntry.getCycleDay().intValue() : null)
                .trangThaiNgay(logEntry.getDayStatus())
                .trangThaiDungThuoc(logEntry.getMedicationAdherenceStatus())
                .createdAt(logEntry.getCreatedAt())
                .build();
    }

    private Uas7DailyScoreResponse toDailyScoreResponse(DailyUasLog logEntry) {
        int hss = logEntry.getWhealScoreHss() != null ? logEntry.getWhealScoreHss().intValue() : 0;
        int iss = logEntry.getItchScoreIss() != null ? logEntry.getItchScoreIss().intValue() : 0;
        int total = hss + iss;

        return Uas7DailyScoreResponse.builder()
                .uas7ScoreId(logEntry.getDailyUasLogId())
                .cycleId(logEntry.getTrackingCycleId())
                .chronicRecordId(logEntry.getChronicMedicalRecordId())
                .patientId(logEntry.getPatientId())
                .scoreDate(logEntry.getScoreDate())
                .cycleDayNumber(logEntry.getCycleDay() != null ? logEntry.getCycleDay().intValue() : null)
                .hssScore(hss)
                .issScore(iss)
                .dailyUasScore(total)
                .medicationAdherenceStatus(logEntry.getMedicationAdherenceStatus())
                .dailyStatus(logEntry.getDayStatus())
                .updatedAt(logEntry.getUpdatedAt())
                .build();
    }

    private Uas7CycleResponse toCycleResponse(Uas7TrackingCycle cycle, int validDays, boolean includeUpdatedAt) {
        return Uas7CycleResponse.builder()
                .cycleId(String.valueOf(cycle.getTrackingCycleId()))
                .patientId(String.valueOf(cycle.getPatientId()))
                .ngayBatDau(cycle.getStartDate())
                .ngayKetThuc(cycle.getEndDate())
                .trangThaiChuKy(cycle.getCycleStatus())
                .soNgayHopLe(validDays)
                .thoiDiemTao(includeUpdatedAt ? null : cycle.getCreatedAt())
                .thoiDiemCapNhat(includeUpdatedAt ? cycle.getUpdatedAt() : null)
                .build();
    }
}
