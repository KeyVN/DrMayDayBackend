package com.example.drmayday.features.stimulation.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.MedicalVisit;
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
import com.example.drmayday.features.stimulation.service.StimulationTestService;
import com.example.drmayday.repository.ChronicVisitRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.MedicalVisitRepository;
import com.example.drmayday.repository.ProvocationTestResultRepository;
import com.example.drmayday.repository.ProvocationTestSessionRepository;
import com.example.drmayday.repository.ProvocationTestTypeRepository;
import com.example.drmayday.repository.UserAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StimulationTestServiceImpl implements StimulationTestService {

    private static final String RECORD_TYPE_CHRONIC = "MAN";
    private static final Set<String> TERMINAL_RECORD_STATUSES = Set.of("completed", "cancelled");
    private static final Set<String> VALID_RESULTS = Set.of("Duong tinh", "Am tinh");
    private static final Set<String> NON_NEGATIVE_UNITS = Set.of("phut", "kg", "nm", "diem");
    private static final int UNIT_MAX_LENGTH = 30;
    private static final int NRS_MIN = 0;
    private static final int NRS_MAX = 10;

    private final MedicalRecordRepository medicalRecordRepository;
    private final MedicalVisitRepository medicalVisitRepository;
    private final ChronicVisitRepository chronicVisitRepository;
    private final ProvocationTestTypeRepository testTypeRepository;
    private final ProvocationTestSessionRepository sessionRepository;
    private final ProvocationTestResultRepository resultRepository;
    private final UserAccountRepository userAccountRepository;

    /** STIM_TEST_SESSION_UPSERT - Creates or updates discontinuation details for a chronic exam. */
    @Override
    @Transactional
    public StimulationTestSessionResponse upsertSession(Long recordId, Long examId,
                                                         UpsertStimulationTestSessionRequest request) {
        validateAuthorizedChronicVisit(recordId, examId, true, false);

        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        validateDiscontinuationPair(request.getAntihistamineDiscontinued(),
                request.getAntihistamineDiscontinuationDays(), "antihistamine");
        validateDiscontinuationPair(request.getCorticosteroidDiscontinued(),
                request.getCorticosteroidDiscontinuationDays(), "corticosteroid");

        ProvocationTestSession session = sessionRepository.findByMedicalVisitId(examId)
                .orElseGet(() -> ProvocationTestSession.builder().medicalVisitId(examId).build());
        session.setStoppedAntihistamines(request.getAntihistamineDiscontinued());
        session.setHistamineDiscontinuationDays(toBigDecimal(request.getAntihistamineDiscontinuationDays()));
        session.setStoppedCorticosteroids(request.getCorticosteroidDiscontinued());
        session.setCorticosteroidDiscontinuationDays(toBigDecimal(request.getCorticosteroidDiscontinuationDays()));
        session.setUpdatedAt(OffsetDateTime.now());

        return toSessionResponse(sessionRepository.saveAndFlush(session));
    }

    /** STIM_TEST_SESSION_GET - Returns session details and result items for a chronic exam. */
    @Override
    @Transactional(readOnly = true)
    public StimulationTestSessionDetailResponse getSessionDetail(Long recordId, Long examId) {
        validateAuthorizedChronicVisit(recordId, examId, false, true);

        ProvocationTestSession session = sessionRepository.findByMedicalVisitId(examId)
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND,
                        "Stimulation test session has not been initialized"));
        List<ProvocationTestResult> results = resultRepository
                .findByProvocationTestSessionIdOrderByProvocationTestResultIdAsc(
                        session.getProvocationTestSessionId());

        Set<Long> typeIds = results.stream()
                .map(result -> result.getProvocationTestTypeId())
                .collect(Collectors.toSet());
        Map<Long, ProvocationTestType> typesById = typeIds.isEmpty()
                ? Map.of()
                : testTypeRepository.findAllById(typeIds).stream()
                        .collect(Collectors.toMap(
                                type -> type.getProvocationTestId(),
                                type -> type));
        List<StimulationTestResultResponse> resultResponses = results.stream()
                .map(result -> toResultResponse(result, typesById.get(result.getProvocationTestTypeId())))
                .toList();

        return StimulationTestSessionDetailResponse.builder()
                .stimulationTestSessionId(session.getProvocationTestSessionId())
                .examId(session.getMedicalVisitId())
                .antihistamineDiscontinued(session.getStoppedAntihistamines())
                .antihistamineDiscontinuationDays(toInteger(session.getHistamineDiscontinuationDays()))
                .corticosteroidDiscontinued(session.getStoppedCorticosteroids())
                .corticosteroidDiscontinuationDays(toInteger(session.getCorticosteroidDiscontinuationDays()))
                .results(resultResponses)
                .build();
    }

    /** STIM_TEST_RESULTS_BULK_CREATE - Creates all submitted results under an existing stimulation session. */
    @Override
    @Transactional
    public List<StimulationTestResultResponse> createResultsBulk(
            Long recordId, Long examId, CreateStimulationTestResultsRequest request) {
        validateAuthorizedChronicVisit(recordId, examId, true, false);

        ProvocationTestSession session = sessionRepository.findByMedicalVisitId(examId)
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND,
                        "Stimulation test session has not been initialized"));
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    "items must contain at least one result");
        }

        Map<Long, ProvocationTestType> typeCache = new HashMap<>();
        List<ProvocationTestResult> toSave = new ArrayList<>(request.getItems().size());
        for (StimulationTestResultInput input : request.getItems()) {
            ProvocationTestResult result = ProvocationTestResult.builder()
                    .provocationTestSessionId(session.getProvocationTestSessionId())
                    .build();
            applyAndValidateResult(result, input, typeCache);
            toSave.add(result);
        }

        return resultRepository.saveAllAndFlush(toSave).stream()
                .map(result -> toResultResponse(result, typeCache.get(result.getProvocationTestTypeId())))
                .toList();
    }

    /** STIM_TEST_RESULT_UPDATE - Updates the supplied fields of one result item. */
    @Override
    @Transactional
    public StimulationTestResultResponse updateResult(
            Long resultId, UpdateStimulationTestResultRequest request) {
        ProvocationTestResult existing = resultRepository.findById(resultId)
                .orElseThrow(() -> new AppException(ErrorCode.STIMULATION_TEST_RESULT_NOT_FOUND));
        ProvocationTestSession session = sessionRepository.findById(existing.getProvocationTestSessionId())
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));
        MedicalVisit sessionVisit = medicalVisitRepository.findById(session.getMedicalVisitId())
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));
        validateAuthorizedChronicVisit(sessionVisit.getMedicalRecordId(), session.getMedicalVisitId(), true, false);

        if (request == null || !request.hasUpdates()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    "At least one result field is required");
        }

        StimulationTestResultInput mergedInput = merge(existing, request);
        Map<Long, ProvocationTestType> typeCache = new HashMap<>();
        ProvocationTestType type = applyAndValidateResult(existing, mergedInput, typeCache);
        ProvocationTestResult saved = resultRepository.saveAndFlush(existing);
        return toResultResponse(saved, type);
    }

    /** STIM_TEST_RESULT_DELETE - Deletes one result item. */
    @Override
    @Transactional
    public void deleteResult(Long resultId) {
        ProvocationTestResult existing = resultRepository.findById(resultId)
                .orElseThrow(() -> new AppException(ErrorCode.STIMULATION_TEST_RESULT_NOT_FOUND));
        ProvocationTestSession session = sessionRepository.findById(existing.getProvocationTestSessionId())
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));
        MedicalVisit visit = medicalVisitRepository.findById(session.getMedicalVisitId())
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));
        validateAuthorizedChronicVisit(visit.getMedicalRecordId(), session.getMedicalVisitId(), true, false);

        resultRepository.delete(existing);
        resultRepository.flush();
    }

    private MedicalVisit validateAuthorizedChronicVisit(Long recordId, Long examId, boolean isWrite, boolean forRead) {
        if (recordId == null || examId == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        MedicalRecord record = medicalRecordRepository.findById(recordId)
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));
        MedicalVisit visit = medicalVisitRepository.findById(examId)
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));

        if (!recordId.equals(visit.getMedicalRecordId())) {
            throw new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND);
        }
        if (forRead) {
            checkReadAccess(visit, record);
        } else {
            checkStaffAccess(visit);
        }
        if (!RECORD_TYPE_CHRONIC.equalsIgnoreCase(record.getMedicalRecordType())
                || !RECORD_TYPE_CHRONIC.equalsIgnoreCase(visit.getMedicalRecordType())
                || !chronicVisitRepository.existsById(examId)) {
            throw new AppException(ErrorCode.RECORD_TYPE_MISMATCH);
        }
        if (isWrite && record.getStatus() != null
                && TERMINAL_RECORD_STATUSES.contains(record.getStatus().toLowerCase(Locale.ROOT))) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Hồ sơ bệnh án đã hoàn tất hoặc đã hủy, không thể cập nhật nghiệm pháp kích thích");
        }
        return visit;
    }

    private void checkReadAccess(MedicalVisit visit, MedicalRecord record) {
        if (SecurityUtils.hasRole("ADMIN")
                || SecurityUtils.hasRole("BAC_SI")
                || SecurityUtils.hasRole("DOCTOR")
                || SecurityUtils.hasRole("DIEU_DUONG")
                || SecurityUtils.hasRole("NURSE")) {
            checkStaffAccess(visit);
            return;
        }
        if (!SecurityUtils.hasRole("PATIENT") && !SecurityUtils.hasRole("BENH_NHAN")) {
            throw new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA);
        }

        UserAccount account = userAccountRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA));
        if (account.getPerson() == null || account.getPerson().getPersonId() == null
                || !Objects.equals(record.getPatientId(), account.getPerson().getPersonId())) {
            throw new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA);
        }
    }

    private void checkStaffAccess(MedicalVisit visit) {
        if (SecurityUtils.hasRole("ADMIN")
                || SecurityUtils.hasRole("DIEU_DUONG")
                || SecurityUtils.hasRole("NURSE")) {
            return;
        }
        if (SecurityUtils.hasRole("BAC_SI") || SecurityUtils.hasRole("DOCTOR")) {
            UserAccount account = userAccountRepository.findById(SecurityUtils.getCurrentUserId())
                    .orElseThrow(() -> new AppException(ErrorCode.SLIDE_FORBIDDEN));
            if (account.getPerson() == null
                    || !Objects.equals(visit.getPhysicianId(), account.getPerson().getPersonId())) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Chỉ bác sĩ phụ trách phiên khám mới có quyền thực hiện thao tác này");
            }
            return;
        }
        throw new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA);
    }

    private void validateDiscontinuationPair(Boolean discontinued, Integer days, String label) {
        if (discontinued == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        if (Boolean.TRUE.equals(discontinued)) {
            if (days == null) {
                throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
            }
            if (days < 0) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                        label + "_discontinuation_days must be non-negative");
            }
        } else if (days != null) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    label + "_discontinuation_days must be null when discontinued is false");
        }
    }

    private ProvocationTestType applyAndValidateResult(ProvocationTestResult target,
                                                        StimulationTestResultInput input,
                                                        Map<Long, ProvocationTestType> typeCache) {
        if (input == null || input.getTestTypeId() == null
                || input.getResult() == null || input.getResult().isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        String result = input.getResult().trim();
        if (!VALID_RESULTS.contains(result)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "result must be Duong tinh or Am tinh");
        }

        ProvocationTestType testType = typeCache.computeIfAbsent(input.getTestTypeId(),
                id -> testTypeRepository.findById(id)
                        .orElseThrow(() -> new AppException(ErrorCode.TEST_TYPE_NOT_FOUND)));
        boolean otherCause = Boolean.TRUE.equals(testType.getOtherCause());
        String otherTriggerName = trimToNull(input.getOtherTriggerName());
        if (otherCause && otherTriggerName == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    "other_trigger_name is required for this test type");
        }
        if (!otherCause && otherTriggerName != null) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "other_trigger_name is only allowed for the other-cause test type");
        }

        BigDecimal numericThreshold = input.getNumericThreshold();
        String textThreshold = trimToNull(input.getTextThreshold());
        if (numericThreshold != null && textThreshold != null) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "numeric_threshold and text_threshold cannot both be provided");
        }

        String unit = trimToNull(input.getUnit());
        if ((numericThreshold != null || textThreshold != null) && unit == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER,
                    "unit is required when a threshold is provided");
        }
        if (unit != null && unit.length() > UNIT_MAX_LENGTH) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "unit must not exceed 30 characters");
        }
        if (unit != null && NON_NEGATIVE_UNITS.contains(unit)
                && numericThreshold != null && numericThreshold.signum() < 0) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "numeric_threshold must be non-negative for unit " + unit);
        }

        validateNrsScore(input.getItchNrsScore());
        validateNrsScore(input.getPainNrsScore());
        validateNrsScore(input.getBurningNrsScore());

        target.setProvocationTestTypeId(testType.getProvocationTestId());
        target.setOtherCause(otherCause);
        target.setOtherCauseName(otherTriggerName);
        target.setTestResult(result);
        target.setNumericThreshold(numericThreshold);
        target.setTextThreshold(textThreshold);
        target.setMeasurementUnit(unit);
        target.setItchNrsScore(toShort(input.getItchNrsScore()));
        target.setPainNrsScore(toShort(input.getPainNrsScore()));
        target.setBurningNrsScore(toShort(input.getBurningNrsScore()));
        return testType;
    }

    private StimulationTestResultInput merge(ProvocationTestResult existing,
                                              UpdateStimulationTestResultRequest request) {
        return StimulationTestResultInput.builder()
                .testTypeId(request.isTestTypeIdPresent()
                        ? request.getTestTypeId() : existing.getProvocationTestTypeId())
                .result(request.isResultPresent() ? request.getResult() : existing.getTestResult())
                .otherTriggerName(request.isOtherTriggerNamePresent()
                        ? request.getOtherTriggerName() : existing.getOtherCauseName())
                .numericThreshold(request.isNumericThresholdPresent()
                        ? request.getNumericThreshold() : existing.getNumericThreshold())
                .textThreshold(request.isTextThresholdPresent()
                        ? request.getTextThreshold() : existing.getTextThreshold())
                .unit(request.isUnitPresent() ? request.getUnit() : existing.getMeasurementUnit())
                .itchNrsScore(request.isItchNrsScorePresent()
                        ? request.getItchNrsScore() : toInteger(existing.getItchNrsScore()))
                .painNrsScore(request.isPainNrsScorePresent()
                        ? request.getPainNrsScore() : toInteger(existing.getPainNrsScore()))
                .burningNrsScore(request.isBurningNrsScorePresent()
                        ? request.getBurningNrsScore() : toInteger(existing.getBurningNrsScore()))
                .build();
    }

    private void validateNrsScore(Integer score) {
        if (score != null && (score < NRS_MIN || score > NRS_MAX)) {
            throw new AppException(ErrorCode.SYMPTOM_SCORE_OUT_OF_RANGE);
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private BigDecimal toBigDecimal(Integer value) {
        return value != null ? BigDecimal.valueOf(value) : null;
    }

    private Integer toInteger(BigDecimal value) {
        return value != null ? value.intValue() : null;
    }

    private Short toShort(Integer value) {
        return value != null ? value.shortValue() : null;
    }

    private Integer toInteger(Short value) {
        return value != null ? value.intValue() : null;
    }

    private StimulationTestSessionResponse toSessionResponse(ProvocationTestSession session) {
        return StimulationTestSessionResponse.builder()
                .stimulationTestSessionId(session.getProvocationTestSessionId())
                .examId(session.getMedicalVisitId())
                .antihistamineDiscontinued(session.getStoppedAntihistamines())
                .antihistamineDiscontinuationDays(toInteger(session.getHistamineDiscontinuationDays()))
                .corticosteroidDiscontinued(session.getStoppedCorticosteroids())
                .corticosteroidDiscontinuationDays(toInteger(session.getCorticosteroidDiscontinuationDays()))
                .build();
    }

    private StimulationTestResultResponse toResultResponse(ProvocationTestResult result,
                                                            ProvocationTestType testType) {
        return StimulationTestResultResponse.builder()
                .stimulationTestResultId(result.getProvocationTestResultId())
                .stimulationTestSessionId(result.getProvocationTestSessionId())
                .testTypeId(result.getProvocationTestTypeId())
                .testTypeName(testType != null ? testType.getTestName() : null)
                .result(result.getTestResult())
                .otherTriggerName(result.getOtherCauseName())
                .numericThreshold(result.getNumericThreshold())
                .textThreshold(result.getTextThreshold())
                .unit(result.getMeasurementUnit())
                .itchNrsScore(toInteger(result.getItchNrsScore()))
                .painNrsScore(toInteger(result.getPainNrsScore()))
                .burningNrsScore(toInteger(result.getBurningNrsScore()))
                .build();
    }
}
