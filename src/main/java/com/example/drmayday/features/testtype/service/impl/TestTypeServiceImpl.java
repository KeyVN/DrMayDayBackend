package com.example.drmayday.features.testtype.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.ProvocationTestType;
import com.example.drmayday.features.testtype.dto.CreateTestTypeRequest;
import com.example.drmayday.features.testtype.dto.TestTypeResponse;
import com.example.drmayday.features.testtype.dto.UpdateTestTypeRequest;
import com.example.drmayday.features.testtype.service.TestTypeService;
import com.example.drmayday.repository.ProvocationTestResultRepository;
import com.example.drmayday.repository.ProvocationTestTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TestTypeServiceImpl implements TestTypeService {

    private static final int TEST_NAME_MAX_LENGTH = 150;
    private static final BigDecimal MAX_STANDARD_DURATION = new BigDecimal("99999999.99");

    private final ProvocationTestTypeRepository testTypeRepository;
    private final ProvocationTestResultRepository testResultRepository;

    @Override
    @Transactional
    public TestTypeResponse createTestType(CreateTestTypeRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        String normalizedName = validateTestName(request.getTestTypeName());
        BigDecimal standardDuration = validateStandardDuration(request.getStandardDuration());

        if (testTypeRepository.existsByTestName(normalizedName)) {
            throw new AppException(ErrorCode.TEST_TYPE_ALREADY_EXISTS);
        }

        OffsetDateTime now = OffsetDateTime.now();
        ProvocationTestType entity = ProvocationTestType.builder()
                .testName(normalizedName)
                .implementationMethod(trimToNull(request.getProcedureMethod()))
                .standardDuration(standardDuration)
                .otherCause(false)
                .createdAt(now)
                .updatedAt(now)
                .build();

        try {
            return toResponse(testTypeRepository.saveAndFlush(entity));
        } catch (DataIntegrityViolationException ex) {
            if (containsConstraint(ex, "uq_loai_nghiem_phap_ten")) {
                throw new AppException(ErrorCode.TEST_TYPE_ALREADY_EXISTS);
            }
            throw ex;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<TestTypeResponse> getTestTypes() {
        return testTypeRepository.findAllByOrderByProvocationTestIdAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TestTypeResponse getTestType(Long testTypeId) {
        ProvocationTestType entity = testTypeRepository.findById(testTypeId)
                .orElseThrow(() -> new AppException(ErrorCode.TEST_TYPE_NOT_FOUND));
        return toResponse(entity);
    }

    @Override
    @Transactional
    public TestTypeResponse updateTestType(Long testTypeId, UpdateTestTypeRequest request) {
        ProvocationTestType entity = testTypeRepository.findById(testTypeId)
                .orElseThrow(() -> new AppException(ErrorCode.TEST_TYPE_NOT_FOUND));

        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        String normalizedName = validateTestName(request.getTestTypeName());
        BigDecimal standardDuration = validateStandardDuration(request.getStandardDuration());

        if (testTypeRepository.existsByTestNameAndProvocationTestIdNot(normalizedName, testTypeId)) {
            throw new AppException(ErrorCode.TEST_TYPE_ALREADY_EXISTS);
        }

        entity.setTestName(normalizedName);
        entity.setImplementationMethod(trimToNull(request.getProcedureMethod()));
        entity.setStandardDuration(standardDuration);

        OffsetDateTime now = OffsetDateTime.now();
        if (entity.getCreatedAt() != null && now.isBefore(entity.getCreatedAt())) {
            now = entity.getCreatedAt();
        }
        entity.setUpdatedAt(now);

        try {
            return toResponse(testTypeRepository.saveAndFlush(entity));
        } catch (DataIntegrityViolationException ex) {
            if (containsConstraint(ex, "uq_loai_nghiem_phap_ten")) {
                throw new AppException(ErrorCode.TEST_TYPE_ALREADY_EXISTS);
            }
            if (containsConstraint(ex, "fk_kqnp_phanloai") || containsConstraint(ex, "fk_chi_tiet_kqnp_loai")) {
                throw new AppException(ErrorCode.TEST_TYPE_IN_USE);
            }
            throw ex;
        }
    }

    @Override
    @Transactional
    public void deleteTestType(Long testTypeId) {
        ProvocationTestType entity = testTypeRepository.findById(testTypeId)
                .orElseThrow(() -> new AppException(ErrorCode.TEST_TYPE_NOT_FOUND));

        if (testResultRepository.existsByProvocationTestTypeId(testTypeId)) {
            throw new AppException(ErrorCode.TEST_TYPE_IN_USE);
        }

        try {
            testTypeRepository.delete(entity);
            testTypeRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            if (containsConstraint(ex, "fk_chi_tiet_kqnp_loai") || containsConstraint(ex, "fk_kqnp_phanloai")) {
                throw new AppException(ErrorCode.TEST_TYPE_IN_USE);
            }
            throw ex;
        }
    }

    private String validateTestName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        String trimmed = rawName.trim();
        if (trimmed.length() > TEST_NAME_MAX_LENGTH) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "test_type_name must not exceed 150 characters");
        }
        return trimmed;
    }

    private BigDecimal validateStandardDuration(BigDecimal standardDuration) {
        if (standardDuration == null) {
            return null;
        }
        if (standardDuration.signum() < 0 || standardDuration.compareTo(MAX_STANDARD_DURATION) > 0) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "standard_duration must be between 0 and 99999999.99");
        }
        return standardDuration.setScale(2, RoundingMode.HALF_UP);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private boolean containsConstraint(Throwable ex, String constraintName) {
        for (Throwable cur = ex; cur != null; cur = cur.getCause()) {
            String msg = cur.getMessage();
            if (msg != null && msg.toLowerCase().contains(constraintName.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    private TestTypeResponse toResponse(ProvocationTestType entity) {
        return TestTypeResponse.builder()
                .testTypeId(entity.getProvocationTestId())
                .testTypeName(entity.getTestName())
                .procedureMethod(entity.getImplementationMethod())
                .standardDuration(entity.getStandardDuration())
                .build();
    }
}
