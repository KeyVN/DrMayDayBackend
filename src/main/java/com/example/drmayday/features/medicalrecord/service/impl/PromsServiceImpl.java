package com.example.drmayday.features.medicalrecord.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.entity.ChronicVisit;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.entity.MedicalVisit;
import com.example.drmayday.entity.PromsResult;
import com.example.drmayday.features.medicalrecord.dto.PromsResultResponse;
import com.example.drmayday.features.medicalrecord.dto.UpsertPromsRequest;
import com.example.drmayday.features.medicalrecord.service.PromsService;
import com.example.drmayday.repository.ChronicVisitRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import com.example.drmayday.repository.MedicalVisitRepository;
import com.example.drmayday.repository.PromsResultRepository;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

@Service
public class PromsServiceImpl implements PromsService {

    private static final Set<String> TERMINAL_RECORD_STATUSES = Set.of("completed", "cancelled");
    private static final BigDecimal CU_Q2OL_MAX = BigDecimal.valueOf(100);

    private final MedicalVisitRepository medicalVisitRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final ChronicVisitRepository chronicVisitRepository;
    private final PromsResultRepository promsResultRepository;

    public PromsServiceImpl(
            MedicalVisitRepository medicalVisitRepository,
            MedicalRecordRepository medicalRecordRepository,
            ChronicVisitRepository chronicVisitRepository,
            PromsResultRepository promsResultRepository) {
        this.medicalVisitRepository = medicalVisitRepository;
        this.medicalRecordRepository = medicalRecordRepository;
        this.chronicVisitRepository = chronicVisitRepository;
        this.promsResultRepository = promsResultRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public PromsResultResponse getExamProms(Long examId) {
        MedicalVisit visit = medicalVisitRepository.findById(examId)
                .orElseThrow(() -> new AppException(ErrorCode.EXAM_NOT_FOUND));
        MedicalRecord record = medicalRecordRepository.findById(visit.getMedicalRecordId())
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));
        checkPatientAccess(record);

        if (!"MAN".equalsIgnoreCase(visit.getMedicalRecordType())) {
            return PromsResultResponse.empty(examId);
        }

        return promsResultRepository
                .findFirstByChronicVisitIdOrderByUpdatedAtDescPromsResultIdDesc(examId)
                .map(PromsResultResponse::from)
                .orElseGet(() -> PromsResultResponse.empty(examId));
    }

    @Override
    @Transactional
    public PromsResultResponse upsertExamProms(Long examId, UpsertPromsRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu dữ liệu điểm PROMs");
        }

        MedicalVisit visit = medicalVisitRepository.findById(examId)
                .orElseThrow(() -> new AppException(ErrorCode.EXAM_NOT_FOUND));

        if (!"MAN".equalsIgnoreCase(visit.getMedicalRecordType())) {
            throw new AppException(ErrorCode.RECORD_TYPE_MISMATCH,
                    "Thang điểm PROMs chỉ áp dụng cho phiên khám mạn tính (MAN)");
        }

        assertVisitRecordMutableAndAuthorized(visit);
        validateScores(request);

        if (!chronicVisitRepository.existsById(examId)) {
            chronicVisitRepository.saveAndFlush(ChronicVisit.builder()
                    .medicalVisitId(examId)
                    .newEntity(true)
                    .build());
        }

        PromsResult entity = promsResultRepository
                .findFirstByChronicVisitIdOrderByUpdatedAtDescPromsResultIdDesc(examId)
                .orElseGet(() -> PromsResult.builder()
                        .chronicVisitId(examId)
                        .build());

        if (request.isUctScoreSet()) {
            entity.setUctScore(toShort(request.getUctScore()));
        }
        if (request.isAectScoreSet()) {
            entity.setAectScore(toShort(request.getAectScore()));
        }
        if (request.isActLegacyScoreSet()) {
            entity.setActLegacyScore(toShort(request.getActLegacyScore()));
        }
        if (request.isDlqiScoreSet()) {
            entity.setDlqiScore(toShort(request.getDlqiScore()));
        }
        if (request.isCuQ2olScoreSet()) {
            entity.setCuQ2olScore(request.getCuQ2olScore());
        }
        entity.setUpdatedAt(OffsetDateTime.now());

        PromsResult saved = promsResultRepository.saveAndFlush(entity);
        return PromsResultResponse.from(saved);
    }

    private void checkPatientAccess(MedicalRecord record) {
        if ((SecurityUtils.hasRole("PATIENT") || SecurityUtils.hasRole("BENH_NHAN"))
                && !Objects.equals(record.getPatientId(), SecurityUtils.getCurrentPersonId())) {
            throw new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA);
        }
    }

    private void assertVisitRecordMutableAndAuthorized(MedicalVisit visit) {
        MedicalRecord record = medicalRecordRepository.findById(visit.getMedicalRecordId())
                .orElseThrow(() -> new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));
        if (record.getStatus() != null
                && TERMINAL_RECORD_STATUSES.contains(record.getStatus().toLowerCase(Locale.ROOT))) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Hồ sơ bệnh án đã hoàn tất hoặc đã hủy, không thể cập nhật điểm PROMs");
        }
        if (SecurityContextHolder.getContext().getAuthentication() != null
                && !SecurityUtils.hasRole("ADMIN")
                && !SecurityUtils.hasRole("QUAN_TRI")) {
            if (SecurityUtils.hasRole("DOCTOR") || SecurityUtils.hasRole("BAC_SI")) {
                Long callerPersonId = SecurityUtils.getCurrentPersonId();
                if (record.getAssignedDoctorId() != null
                        && !Objects.equals(record.getAssignedDoctorId(), callerPersonId)) {
                    throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                            "Chỉ bác sĩ phụ trách hồ sơ mới có quyền cập nhật điểm PROMs");
                }
                return;
            }
            throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                    "Không có quyền cập nhật điểm PROMs");
        }
    }

    private void validateScores(UpsertPromsRequest request) {
        validateIntegerRange(request.getUctScore(), 0, 16, "Điểm UCT phải nằm trong khoảng từ 0 đến 16");
        validateIntegerRange(request.getAectScore(), 0, 16, "Điểm AECT phải nằm trong khoảng từ 0 đến 16");
        validateIntegerRange(request.getActLegacyScore(), 0, 16, "Điểm ACT phải nằm trong khoảng từ 0 đến 16");
        validateIntegerRange(request.getDlqiScore(), 0, 30, "Điểm DLQI phải nằm trong khoảng từ 0 đến 30");
        BigDecimal cuQ2ol = request.getCuQ2olScore();
        if (cuQ2ol != null && (cuQ2ol.compareTo(BigDecimal.ZERO) < 0 || cuQ2ol.compareTo(CU_Q2OL_MAX) > 0)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Điểm CU-Q2oL phải nằm trong khoảng từ 0 đến 100");
        }
    }

    private void validateIntegerRange(Integer value, int min, int max, String message) {
        if (value != null && (value < min || value > max)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, message);
        }
    }

    private Short toShort(Integer value) {
        return value != null ? value.shortValue() : null;
    }
}
