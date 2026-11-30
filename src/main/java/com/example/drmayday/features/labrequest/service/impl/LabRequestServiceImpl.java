package com.example.drmayday.features.labrequest.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.security.SecurityUtils;
import com.example.drmayday.entity.LabRequest;
import com.example.drmayday.entity.LabRequestItem;
import com.example.drmayday.entity.MedicalRecord;
import com.example.drmayday.features.labrequest.dto.CreateLabRequestPayload;
import com.example.drmayday.features.labrequest.dto.LabRequestItemInputDto;
import com.example.drmayday.features.labrequest.dto.LabRequestItemResultResponse;
import com.example.drmayday.features.labrequest.dto.LabRequestRecordResponse;
import com.example.drmayday.features.labrequest.dto.UpdateLabResultRequest;
import com.example.drmayday.features.labrequest.event.LabResultRecordedEvent;
import com.example.drmayday.features.labrequest.service.LabRequestService;
import com.example.drmayday.repository.LabRequestItemRepository;
import com.example.drmayday.repository.LabRequestRepository;
import com.example.drmayday.repository.MedicalRecordRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class LabRequestServiceImpl implements LabRequestService {

    private static final Set<String> TERMINAL_STATUSES = Set.of("completed", "cancelled");
    private static final int MAX_TEST_NAME_LENGTH = 255;
    private static final String RESULT_ID_PREFIX = "lab-res-";

    private final MedicalRecordRepository medicalRecordRepository;
    private final LabRequestRepository labRequestRepository;
    private final LabRequestItemRepository labRequestItemRepository;
    private final ApplicationEventPublisher eventPublisher;

    public LabRequestServiceImpl(MedicalRecordRepository medicalRecordRepository,
                                 LabRequestRepository labRequestRepository,
                                 LabRequestItemRepository labRequestItemRepository,
                                 ApplicationEventPublisher eventPublisher) {
        this.medicalRecordRepository = medicalRecordRepository;
        this.labRequestRepository = labRequestRepository;
        this.labRequestItemRepository = labRequestItemRepository;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public LabRequestRecordResponse createLabRequest(CreateLabRequestPayload request) {
        validateCreatePayload(request);

        Long recordId = parsePositiveId(request.getMedicalRecordId(), "hồ sơ bệnh án");
        MedicalRecord record = findMedicalRecordOrThrow(recordId);

        Long doctorPersonId = SecurityUtils.getCurrentPersonId();
        assertAssignedDoctor(record, doctorPersonId, "Chỉ bác sĩ phụ trách hồ sơ mới có quyền chỉ định xét nghiệm");
        assertRecordActive(record, "Hồ sơ bệnh án đã kết thúc, không thể tạo chỉ định xét nghiệm");

        OffsetDateTime now = OffsetDateTime.now();
        LabRequest savedRequest = labRequestRepository.saveAndFlush(LabRequest.builder()
                .medicalRecordId(record.getMedicalRecordId())
                .orderingDoctorId(doctorPersonId)
                .note(trimToNull(request.getNote()))
                .createdAt(now)
                .updatedAt(now)
                .build());

        List<LabRequestItem> itemsToSave = request.getItems().stream()
                .map(item -> LabRequestItem.builder()
                        .labRequestId(savedRequest.getLabRequestId())
                        .testName(item.getTestName().trim())
                        .description(trimToNull(item.getDescription()))
                        .createdAt(now)
                        .updatedAt(now)
                        .build())
                .toList();

        List<LabRequestItem> savedItems = labRequestItemRepository.saveAllAndFlush(itemsToSave).stream()
                .sorted(Comparator.comparing(LabRequestItem::getLabRequestItemId, Comparator.nullsLast(Long::compareTo)))
                .toList();

        return toRecordResponse(savedRequest, savedItems);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LabRequestRecordResponse> getLabRequestsByMedicalRecord(String medicalRecordIdStr) {
        Long recordId = parsePositiveId(medicalRecordIdStr, "hồ sơ bệnh án");
        MedicalRecord record = findMedicalRecordOrThrow(recordId);
        assertReadAccess(record);

        List<LabRequest> requests = labRequestRepository
                .findByMedicalRecordIdOrderByCreatedAtDescLabRequestIdDesc(recordId);
        if (requests.isEmpty()) {
            return List.of();
        }

        List<Long> requestIds = requests.stream()
                .map(LabRequest::getLabRequestId)
                .toList();
        Map<Long, List<LabRequestItem>> itemsByRequestId = labRequestItemRepository
                .findByLabRequestIdInOrderByLabRequestItemIdAsc(requestIds)
                .stream()
                .collect(Collectors.groupingBy(
                        LabRequestItem::getLabRequestId,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        return requests.stream()
                .map(req -> toRecordResponse(req, itemsByRequestId.getOrDefault(req.getLabRequestId(), List.of())))
                .toList();
    }

    @Override
    @Transactional
    public LabRequestItemResultResponse updateLabResult(String labRequestItemIdStr, UpdateLabResultRequest request) {
        if (request == null || trimToNull(request.getResultValue()) == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: result_value");
        }

        Long itemId = parsePositiveId(labRequestItemIdStr, "hạng mục xét nghiệm");
        LabRequestItem item = labRequestItemRepository.findById(itemId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy hạng mục xét nghiệm: " + itemId));

        LabRequest labRequest = labRequestRepository.findById(item.getLabRequestId())
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy phiếu xét nghiệm: " + item.getLabRequestId()));

        MedicalRecord record = findMedicalRecordOrThrow(labRequest.getMedicalRecordId());
        assertRecordActive(record, "Hồ sơ bệnh án đã kết thúc, không thể cập nhật kết quả xét nghiệm");

        Long doctorPersonId = SecurityUtils.getCurrentPersonId();
        assertAssignedDoctor(record, doctorPersonId, "Chỉ bác sĩ phụ trách hồ sơ mới có quyền nhập kết quả xét nghiệm");

        OffsetDateTime now = OffsetDateTime.now();
        item.setResultValue(request.getResultValue().trim());
        item.setResultNote(trimToNull(request.getResultNote()));
        item.setConcludingDoctorId(doctorPersonId);
        item.setResultAt(now);
        item.setUpdatedAt(now);

        LabRequestItem savedItem = labRequestItemRepository.saveAndFlush(item);

        eventPublisher.publishEvent(new LabResultRecordedEvent(
                record.getMedicalRecordId(),
                record.getPatientId(),
                savedItem.getLabRequestItemId(),
                savedItem.getTestName(),
                savedItem.getResultValue()
        ));

        return toItemResponse(savedItem);
    }

    private void validateCreatePayload(CreateLabRequestPayload request) {
        if (request == null || trimToNull(request.getMedicalRecordId()) == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Thiếu tham số bắt buộc: medical_record_id");
        }
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Danh sách hạng mục xét nghiệm không được để trống");
        }
        for (LabRequestItemInputDto item : request.getItems()) {
            String trimmedName = item == null ? null : trimToNull(item.getTestName());
            if (trimmedName == null) {
                throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "Tên xét nghiệm không được để trống");
            }
            if (trimmedName.length() > MAX_TEST_NAME_LENGTH) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                        "Tên xét nghiệm không được vượt quá " + MAX_TEST_NAME_LENGTH + " ký tự");
            }
        }
    }

    private MedicalRecord findMedicalRecordOrThrow(Long recordId) {
        return medicalRecordRepository.findById(recordId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy hồ sơ bệnh án: " + recordId));
    }

    private void assertAssignedDoctor(MedicalRecord record, Long doctorPersonId, String message) {
        if (record.getAssignedDoctorId() == null || !record.getAssignedDoctorId().equals(doctorPersonId)) {
            throw new AppException(ErrorCode.SLIDE_FORBIDDEN, message);
        }
    }

    private void assertRecordActive(MedicalRecord record, String message) {
        String status = record.getStatus();
        if (status != null && TERMINAL_STATUSES.contains(status.trim().toLowerCase(Locale.ROOT))) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT, message);
        }
    }

    private void assertReadAccess(MedicalRecord record) {
        if (isPrivilegedCaller()) {
            return;
        }
        if (isPatientCaller()) {
            Long currentPersonId = SecurityUtils.getCurrentPersonId();
            if (!Objects.equals(record.getPatientId(), currentPersonId)) {
                throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                        "Không có quyền xem phiếu xét nghiệm của bệnh nhân khác");
            }
            return;
        }
        throw new AppException(ErrorCode.SLIDE_FORBIDDEN,
                "Không có quyền xem phiếu xét nghiệm của hồ sơ này");
    }

    private boolean isPrivilegedCaller() {
        return SecurityUtils.hasRole("DOCTOR")
                || SecurityUtils.hasRole("BAC_SI")
                || SecurityUtils.hasRole("ADMIN")
                || SecurityUtils.hasRole("QUAN_TRI");
    }

    private boolean isPatientCaller() {
        return SecurityUtils.hasRole("PATIENT") || SecurityUtils.hasRole("BENH_NHAN");
    }

    private LabRequestRecordResponse toRecordResponse(LabRequest request, List<LabRequestItem> items) {
        OffsetDateTime createdAt = firstNonNull(request.getCreatedAt(), request.getUpdatedAt(), OffsetDateTime.now());
        List<LabRequestItemResultResponse> mappedItems = items == null
                ? List.of()
                : items.stream().map(this::toItemResponse).toList();

        return LabRequestRecordResponse.builder()
                .id(String.valueOf(request.getLabRequestId()))
                .medicalRecordId(String.valueOf(request.getMedicalRecordId()))
                .note(request.getNote())
                .createdAt(createdAt)
                .items(mappedItems)
                .build();
    }

    private LabRequestItemResultResponse toItemResponse(LabRequestItem item) {
        String resultId = item.getResultValue() != null
                ? RESULT_ID_PREFIX + item.getLabRequestItemId()
                : null;
        OffsetDateTime updatedAt = firstNonNull(item.getResultAt(), item.getUpdatedAt(), item.getCreatedAt());

        return LabRequestItemResultResponse.builder()
                .id(String.valueOf(item.getLabRequestItemId()))
                .testName(item.getTestName())
                .description(item.getDescription())
                .resultId(resultId)
                .resultValue(item.getResultValue())
                .resultNote(item.getResultNote())
                .updatedAt(updatedAt)
                .build();
    }

    private Long parsePositiveId(String rawId, String resourceLabel) {
        String trimmed = trimToNull(rawId);
        if (trimmed != null) {
            try {
                long parsed = Long.parseLong(trimmed);
                if (parsed > 0) {
                    return parsed;
                }
            } catch (NumberFormatException ignored) {
                // Fall through to unified SLIDE_NOT_FOUND
            }
        }
        throw new AppException(ErrorCode.SLIDE_NOT_FOUND, "Không tìm thấy " + resourceLabel + ": " + rawId);
    }

    @SafeVarargs
    private static <T> T firstNonNull(T... values) {
        for (T value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
