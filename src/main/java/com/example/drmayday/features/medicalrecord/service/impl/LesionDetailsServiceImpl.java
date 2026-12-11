package com.example.drmayday.features.medicalrecord.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.entity.*;
import com.example.drmayday.features.medicalrecord.dto.AddLesionDetailsBulkRequest;
import com.example.drmayday.features.medicalrecord.dto.LesionDetailItemRequest;
import com.example.drmayday.features.medicalrecord.dto.LesionDetailResponse;
import com.example.drmayday.features.medicalrecord.dto.UpdateLesionDetailRequest;
import com.example.drmayday.features.medicalrecord.service.LesionDetailsService;
import com.example.drmayday.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class LesionDetailsServiceImpl implements LesionDetailsService {

    private static final Set<String> TERMINAL_RECORD_STATUSES = Set.of("completed", "cancelled");

    private final MedicalVisitRepository medicalVisitRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final AcuteLesionDetailRepository acuteLesionDetailRepository;
    private final WhealLesionDetailRepository whealLesionDetailRepository;
    private final WhealFeatureRepository whealFeatureRepository;
    public LesionDetailsServiceImpl(MedicalVisitRepository medicalVisitRepository,
                                    MedicalRecordRepository medicalRecordRepository,
                                    AcuteLesionDetailRepository acuteLesionDetailRepository,
                                    WhealLesionDetailRepository whealLesionDetailRepository,
                                    WhealFeatureRepository whealFeatureRepository) {
        this.medicalVisitRepository = medicalVisitRepository;
        this.medicalRecordRepository = medicalRecordRepository;
        this.acuteLesionDetailRepository = acuteLesionDetailRepository;
        this.whealLesionDetailRepository = whealLesionDetailRepository;
        this.whealFeatureRepository = whealFeatureRepository;
    }

    /** MEDICAL_RECORDS_ADD_LESION_DETAILS_BULK - Adds one or more lesion-detail entries to an exam and routes each entry to the CAP or MAN storage table based on the exam's record type. */
    @Override
    @Transactional
    public List<LesionDetailResponse> addLesionDetailsBulk(AddLesionDetailsBulkRequest req) {
        if (req == null || req.getExamId() == null || req.getExamId().isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: exam_id");
        }
        if (req.getItems() == null || req.getItems().isEmpty()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: items không thể để trống");
        }

        Long examIdLong;
        try {
            examIdLong = Long.parseLong(req.getExamId().trim());
        } catch (NumberFormatException e) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Tham số exam_id phải là giá trị số");
        }

        MedicalVisit visit = medicalVisitRepository.findById(examIdLong)
                .orElseThrow(() -> new AppException(ErrorCode.EXAM_NOT_FOUND, "Không tìm thấy phiên khám: " + examIdLong));
        assertVisitRecordMutableAndAuthorized(visit.getMedicalRecordId());

        String loaiBenhAn = visit.getMedicalRecordType() != null ? visit.getMedicalRecordType().toUpperCase() : "CAP";
        List<LesionDetailResponse> result = new ArrayList<>();

        if ("CAP".equals(loaiBenhAn)) {
            for (LesionDetailItemRequest item : req.getItems()) {
                String viTri = item.getViTriTonThuong() != null ? item.getViTriTonThuong() : item.getViTri();
                BigDecimal maximumSize = item.getMaximumSizeMm() != null ? item.getMaximumSizeMm() : item.getKichThuocMm();
                if (isNegative(maximumSize) || isNegative(item.getMinimumSizeMm()) || isNegative(item.getUniformSizeMm())
                        || isNegative(item.getThoiGianTonTaiGio())
                        || (item.getWhealCount() != null && item.getWhealCount() < 0)) {
                    throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Lesion dimensions, duration, and count must be non-negative");
                }
                if (item.getMinimumSizeMm() != null && maximumSize != null
                        && item.getMinimumSizeMm().compareTo(maximumSize) > 0) {
                    throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "minimum_size_mm must not exceed maximum_size_mm");
                }

                AcuteLesionDetail entity = AcuteLesionDetail.builder()
                        .medicalVisitId(examIdLong)
                        .location(viTri)
                        .lesionType(item.getLoaiTonThuong())
                        .otherLesionType(item.getMauSac())
                        .maximumSizeMm(maximumSize)
                        .minimumSizeMm(item.getMinimumSizeMm())
                        .uniformSizeMm(item.getUniformSizeMm() != null ? item.getUniformSizeMm() : item.getKichThuocMm())
                        .sizeType(item.getSizeType())
                        .averageLesionDuration(item.getThoiGianTonTaiGio())
                        .lesionCourse(item.getProgression())
                        .whealCount(item.getWhealCount())
                        .angioedemaPresent(item.getAssociatedAngioedema())
                        .specialLocationDescription(item.getMoTaChiTiet())
                        .build();

                AcuteLesionDetail saved = acuteLesionDetailRepository.save(entity);
                result.add(mapAcuteToResponse(saved));
            }
        } else if ("MAN".equals(loaiBenhAn)) {
            for (LesionDetailItemRequest item : req.getItems()) {
                if (isNegative(item.getSize()) || isNegative(item.getDuration())
                        || (item.getQuantity() != null && item.getQuantity() < 0)) {
                    throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "size, duration, and quantity must be non-negative");
                }

                final Long featureId;
                if (item.getMaDacDiemSanPhu() != null && !item.getMaDacDiemSanPhu().isBlank()) {
                    try {
                        featureId = Long.parseLong(item.getMaDacDiemSanPhu().trim());
                    } catch (NumberFormatException e) {
                        throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "wheal_characteristic_id must be numeric");
                    }
                } else {
                    featureId = null;
                }
                String featureName = featureId == null ? null : whealFeatureRepository.findById(featureId)
                        .orElseThrow(() -> new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Unknown wheal_characteristic_id: " + featureId))
                        .getName();

                WhealLesionDetail entity = WhealLesionDetail.builder()
                        .medicalVisitId(examIdLong)
                        .whealFeatureId(featureId)
                        .lesionType(item.getLoaiTonThuong() != null ? item.getLoaiTonThuong() : item.getGiaTriGhiNhan())
                        .size(item.getSize())
                        .lesionDuration(item.getDuration())
                        .timestamp(item.getMeasuredAt())
                        .medicationStatus(item.getMedicationStatus())
                        .quantity(item.getQuantity())
                        .location(item.getViTriGhiNhan() != null ? item.getViTriGhiNhan()
                                : item.getViTriTonThuong() != null ? item.getViTriTonThuong() : item.getViTri())
                        .build();

                WhealLesionDetail saved = whealLesionDetailRepository.save(entity);
                result.add(mapWhealToResponse(saved, featureName, item.getGhiChu()));
            }
        } else {
            throw new AppException(ErrorCode.RECORD_TYPE_MISMATCH, "Loại bệnh án không được hỗ trợ: " + loaiBenhAn);
        }

        return result;
    }

    /** MEDICAL_RECORDS_GET_LIST_LESION_DETAILS - Returns lesion details for an exam from the CAP or MAN storage table selected by the exam's record type. */
    @Override
    @Transactional(readOnly = true)
    public List<LesionDetailResponse> getListLesionDetails(String examId) {
        if (examId == null || examId.isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: exam_id");
        }

        Long examIdLong;
        try {
            examIdLong = Long.parseLong(examId.trim());
        } catch (NumberFormatException e) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Tham số exam_id phải là giá trị số");
        }

        MedicalVisit visit = medicalVisitRepository.findById(examIdLong)
                .orElseThrow(() -> new AppException(ErrorCode.EXAM_NOT_FOUND, "Không tìm thấy phiên khám: " + examIdLong));

        // Verify ownership when the caller is a patient.
        if (SecurityUtils.hasRole("patient") && !SecurityUtils.hasRole("doctor") && !SecurityUtils.hasRole("admin")) {
            MedicalRecord record = medicalRecordRepository.findById(visit.getMedicalRecordId())
                    .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy hồ sơ bệnh án: " + visit.getMedicalRecordId()));

            if (!record.getPatientId().equals(SecurityUtils.getCurrentPersonId())) {
                throw new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA, "Người dùng không có quyền truy cập dữ liệu của người khác");
            }
        }

        String loaiBenhAn = visit.getMedicalRecordType() != null ? visit.getMedicalRecordType().toUpperCase() : "CAP";

        if ("CAP".equals(loaiBenhAn)) {
            List<AcuteLesionDetail> list = acuteLesionDetailRepository.findByMedicalVisitId(examIdLong);
            return list.stream().map(this::mapAcuteToResponse).collect(Collectors.toList());
        } else {
            List<WhealLesionDetail> list = whealLesionDetailRepository.findByMedicalVisitId(examIdLong);
            Map<Long, String> featureNames = new java.util.HashMap<>();
            for (WhealFeature feature : whealFeatureRepository.findAll()) {
                if (feature != null && feature.getWhealFeatureId() != null) {
                    featureNames.put(feature.getWhealFeatureId(), feature.getName());
                }
            }

            return list.stream().map(w -> {
                String featureName = w.getWhealFeatureId() != null ? featureNames.get(w.getWhealFeatureId()) : null;
                return mapWhealToResponse(w, featureName, null);
            }).collect(Collectors.toList());
        }
    }

    /** MEDICAL_RECORDS_UPDATE_LESION_DETAIL - Updates one lesion-detail entry by identifier in the CAP or MAN storage table selected by the supplied record type. */
    @Override
    @Transactional
    public LesionDetailResponse updateLesionDetail(String id, String loaiBenhAn, UpdateLesionDetailRequest req) {
        if (loaiBenhAn == null || loaiBenhAn.isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: loại bệnh án");
        }

        String normalizedType = loaiBenhAn.trim().toUpperCase();
        if (!"CAP".equals(normalizedType) && !"MAN".equals(normalizedType)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Loại bệnh án phải là CAP hoặc MAN");
        }

        Long idLong;
        try {
            idLong = Long.parseLong(id.trim());
        } catch (NumberFormatException e) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Tham số id phải là giá trị số");
        }

        if ("CAP".equals(normalizedType)) {
            AcuteLesionDetail entity = acuteLesionDetailRepository.findById(idLong)
                    .orElseThrow(() -> new AppException(ErrorCode.LESION_DETAIL_NOT_FOUND, "Không tìm thấy chi tiết tổn thương với id: " + idLong));
            if (entity.getMedicalVisitId() != null) {
                medicalVisitRepository.findById(entity.getMedicalVisitId())
                        .ifPresent(v -> assertVisitRecordMutableAndAuthorized(v.getMedicalRecordId()));
            }

            BigDecimal maximumSize = req.getKichThuocMm();
            if (isNegative(maximumSize) || isNegative(req.getMinimumSizeMm()) || isNegative(req.getUniformSizeMm())
                    || isNegative(req.getThoiGianTonTaiGio()) || (req.getWhealCount() != null && req.getWhealCount() < 0)) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Lesion dimensions, duration, and count must be non-negative");
            }
            BigDecimal effectiveMin = req.getMinimumSizeMm() != null ? req.getMinimumSizeMm() : entity.getMinimumSizeMm();
            BigDecimal effectiveMax = maximumSize != null ? maximumSize : entity.getMaximumSizeMm();
            if (effectiveMin != null && effectiveMax != null && effectiveMin.compareTo(effectiveMax) > 0) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "minimum_size_mm must not exceed maximum_size_mm");
            }

            String viTri = req.getViTriTonThuong() != null ? req.getViTriTonThuong() : req.getViTri();
            if (viTri != null) entity.setLocation(viTri);
            if (req.getLoaiTonThuong() != null) entity.setLesionType(req.getLoaiTonThuong());
            if (req.getKichThuocMm() != null) entity.setMaximumSizeMm(req.getKichThuocMm());
            if (req.getMinimumSizeMm() != null) entity.setMinimumSizeMm(req.getMinimumSizeMm());
            if (req.getUniformSizeMm() != null) entity.setUniformSizeMm(req.getUniformSizeMm());
            if (req.getSizeType() != null) entity.setSizeType(req.getSizeType());
            if (req.getProgression() != null) entity.setLesionCourse(req.getProgression());
            if (req.getWhealCount() != null) entity.setWhealCount(req.getWhealCount());
            if (req.getAssociatedAngioedema() != null) entity.setAngioedemaPresent(req.getAssociatedAngioedema());
            if (req.getMauSac() != null) entity.setOtherLesionType(req.getMauSac());
            if (req.getThoiGianTonTaiGio() != null) entity.setAverageLesionDuration(req.getThoiGianTonTaiGio());
            if (req.getMoTaChiTiet() != null) entity.setSpecialLocationDescription(req.getMoTaChiTiet());

            AcuteLesionDetail saved = acuteLesionDetailRepository.save(entity);
            return mapAcuteToResponse(saved);
        } else {
            WhealLesionDetail entity = whealLesionDetailRepository.findById(idLong)
                    .orElseThrow(() -> new AppException(ErrorCode.LESION_DETAIL_NOT_FOUND, "Không tìm thấy chi tiết tổn thương với id: " + idLong));
            if (entity.getMedicalVisitId() != null) {
                medicalVisitRepository.findById(entity.getMedicalVisitId())
                        .ifPresent(v -> assertVisitRecordMutableAndAuthorized(v.getMedicalRecordId()));
            }

            String featureName = null;
            if (req.getMaDacDiemSanPhu() != null && !req.getMaDacDiemSanPhu().isBlank()) {
                Long featureId;
                try {
                    featureId = Long.parseLong(req.getMaDacDiemSanPhu().trim());
                } catch (NumberFormatException e) {
                    throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Mã đặc điểm sẩn phù phải là giá trị số");
                }
                WhealFeature feature = whealFeatureRepository.findById(featureId)
                        .orElseThrow(() -> new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Không tìm thấy mã đặc điểm sẩn phù: " + featureId));
                entity.setWhealFeatureId(featureId);
                featureName = feature.getName();
            } else if (entity.getWhealFeatureId() != null) {
                featureName = whealFeatureRepository.findById(entity.getWhealFeatureId())
                        .map(feature -> feature != null ? feature.getName() : null).orElse(null);
            }

            if (isNegative(req.getSize()) || isNegative(req.getDuration())
                    || (req.getQuantity() != null && req.getQuantity() < 0)) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "size, duration, and quantity must be non-negative");
            }
            String lesionType = req.getLoaiTonThuong() != null ? req.getLoaiTonThuong() : req.getGiaTriGhiNhan();
            if (lesionType != null) entity.setLesionType(lesionType);
            String location = req.getViTriGhiNhan() != null
                    ? req.getViTriGhiNhan() : req.getViTriTonThuong() != null ? req.getViTriTonThuong() : req.getViTri();
            if (location != null) entity.setLocation(location);
            if (req.getSize() != null) entity.setSize(req.getSize());
            if (req.getDuration() != null) entity.setLesionDuration(req.getDuration());
            if (req.getMeasuredAt() != null) entity.setTimestamp(req.getMeasuredAt());
            if (req.getMedicationStatus() != null) entity.setMedicationStatus(req.getMedicationStatus());
            if (req.getQuantity() != null) entity.setQuantity(req.getQuantity());

            WhealLesionDetail saved = whealLesionDetailRepository.save(entity);
            return mapWhealToResponse(saved, featureName, req.getGhiChu());
        }
    }

    /** MEDICAL_RECORDS_DELETE_LESION_DETAIL - Deletes one lesion-detail entry by identifier from the CAP or MAN storage table selected by the supplied record type. */
    @Override
    @Transactional
    public void deleteLesionDetail(String id, String loaiBenhAn) {
        if (loaiBenhAn == null || loaiBenhAn.isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: loai_benh_an");
        }

        String normalizedType = loaiBenhAn.trim().toUpperCase();
        if (!"CAP".equals(normalizedType) && !"MAN".equals(normalizedType)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Loại bệnh án phải là cấp tính hoặc mạn tính");
        }

        Long idLong;
        try {
            idLong = Long.parseLong(id.trim());
        } catch (NumberFormatException e) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "id phải là giá trị số");
        }

        if ("CAP".equals(normalizedType)) {
            AcuteLesionDetail entity = acuteLesionDetailRepository.findById(idLong)
                    .orElseThrow(() -> new AppException(ErrorCode.LESION_DETAIL_NOT_FOUND, "Không tìm thấy chi tiết tổn thương với id: " + idLong));
            if (entity.getMedicalVisitId() != null) {
                medicalVisitRepository.findById(entity.getMedicalVisitId())
                        .ifPresent(v -> assertVisitRecordMutableAndAuthorized(v.getMedicalRecordId()));
            }
            acuteLesionDetailRepository.deleteById(idLong);
        } else {
            WhealLesionDetail entity = whealLesionDetailRepository.findById(idLong)
                    .orElseThrow(() -> new AppException(ErrorCode.LESION_DETAIL_NOT_FOUND, "Không tìm thấy chi tiết tổn thương với id: " + idLong));
            if (entity.getMedicalVisitId() != null) {
                medicalVisitRepository.findById(entity.getMedicalVisitId())
                        .ifPresent(v -> assertVisitRecordMutableAndAuthorized(v.getMedicalRecordId()));
            }
            whealLesionDetailRepository.deleteById(idLong);
        }
    }

    private void assertVisitRecordMutableAndAuthorized(Long recordId) {
        if (recordId == null) {
            return;
        }
        MedicalRecord record = medicalRecordRepository.findById(recordId).orElse(null);
        if (record == null) {
            return;
        }
        if (record.getStatus() != null
                && TERMINAL_RECORD_STATUSES.contains(record.getStatus().toLowerCase(Locale.ROOT))) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Hồ sơ bệnh án đã hoàn tất hoặc đã hủy, không thể chỉnh sửa chi tiết tổn thương");
        }
        if (org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication() != null
                && !SecurityUtils.hasRole("ADMIN")
                && !SecurityUtils.hasRole("QUAN_TRI")) {
            if (SecurityUtils.hasRole("DOCTOR") || SecurityUtils.hasRole("BAC_SI")) {
                Long callerPersonId = SecurityUtils.getCurrentPersonId();
                if (record.getAssignedDoctorId() != null
                        && !Objects.equals(record.getAssignedDoctorId(), callerPersonId)) {
                    throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                            "Chỉ bác sĩ phụ trách hồ sơ mới có quyền chỉnh sửa chi tiết tổn thương");
                }
                return;
            }
            throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                    "Không có quyền chỉnh sửa chi tiết tổn thương");
        }
    }

    private LesionDetailResponse mapAcuteToResponse(AcuteLesionDetail entity) {
        return LesionDetailResponse.builder()
                .lesionDetailId(entity.getAcuteLesionDetailId())
                .examId(entity.getMedicalVisitId())
                .loaiBenhAn("CAP")
                .viTriTonThuong(entity.getLocation())
                .loaiTonThuong(entity.getLesionType())
                .kichThuocMm(entity.getMaximumSizeMm())
                .mauSac(entity.getOtherLesionType())
                .thoiGianTonTaiGio(entity.getAverageLesionDuration())
                .moTaChiTiet(entity.getSpecialLocationDescription())
                .minimumSizeMm(entity.getMinimumSizeMm())
                .uniformSizeMm(entity.getUniformSizeMm())
                .sizeType(entity.getSizeType())
                .progression(entity.getLesionCourse())
                .whealCount(entity.getWhealCount())
                .associatedAngioedema(entity.getAngioedemaPresent())
                .build();
    }

    private LesionDetailResponse mapWhealToResponse(WhealLesionDetail entity, String featureName, String ghiChu) {
        return LesionDetailResponse.builder()
                .lesionDetailId(entity.getWhealLesionDetailId())
                .examId(entity.getMedicalVisitId())
                .loaiBenhAn("MAN")
                .maDacDiemSanPhu(entity.getWhealFeatureId())
                .tenDacDiem(featureName)
                .loaiTonThuong(entity.getLesionType())
                .viTriTonThuong(entity.getLocation())
                .ghiChu(ghiChu)
                .size(entity.getSize())
                .duration(entity.getLesionDuration())
                .measuredAt(entity.getTimestamp())
                .medicationStatus(entity.getMedicationStatus())
                .quantity(entity.getQuantity())
                .build();
    }

    private boolean isNegative(BigDecimal value) {
        return value != null && value.signum() < 0;
    }
}
