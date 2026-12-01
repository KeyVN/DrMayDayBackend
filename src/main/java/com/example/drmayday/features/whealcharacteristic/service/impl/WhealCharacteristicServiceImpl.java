package com.example.drmayday.features.whealcharacteristic.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.WhealFeature;
import com.example.drmayday.features.whealcharacteristic.dto.CreateWhealCharacteristicRequest;
import com.example.drmayday.features.whealcharacteristic.dto.UpdateWhealCharacteristicRequest;
import com.example.drmayday.features.whealcharacteristic.dto.WhealCharacteristicResponse;
import com.example.drmayday.features.whealcharacteristic.service.WhealCharacteristicService;
import com.example.drmayday.repository.WhealFeatureRepository;
import com.example.drmayday.repository.WhealLesionDetailRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class WhealCharacteristicServiceImpl implements WhealCharacteristicService {

    private static final int CHARACTERISTIC_NAME_MAX_LENGTH = 150;
    private static final String UNIQUE_NAME_CONSTRAINT = "dacdiemsanphu_ten_dac_diem_key";
    private static final String LESION_REFERENCE_CONSTRAINT = "fk_sanphu_dacdiem";

    private final WhealFeatureRepository whealFeatureRepository;
    private final WhealLesionDetailRepository whealLesionDetailRepository;

    /** WHEAL_CREATE - Creates a wheal characteristic after normalizing its name. */
    @Override
    @Transactional
    public WhealCharacteristicResponse createWhealCharacteristic(CreateWhealCharacteristicRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        String name = validateName(request.getCharacteristicName());
        if (whealFeatureRepository.existsByName(name)) {
            throw characteristicConflict("Characteristic name already exists");
        }

        WhealFeature feature = WhealFeature.builder()
                .name(name)
                .description(request.getDescription())
                .build();
        try {
            return toResponse(whealFeatureRepository.saveAndFlush(feature));
        } catch (DataIntegrityViolationException exception) {
            if (containsConstraint(exception, UNIQUE_NAME_CONSTRAINT)) {
                throw characteristicConflict("Characteristic name already exists");
            }
            throw exception;
        }
    }

    /** WHEAL_LIST - Returns all characteristics in generated-ID order. */
    @Override
    @Transactional(readOnly = true)
    public List<WhealCharacteristicResponse> getWhealCharacteristics() {
        return whealFeatureRepository.findAllByOrderByWhealFeatureIdAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    /** WHEAL_UPDATE - Updates the normalized name and description. */
    @Override
    @Transactional
    public WhealCharacteristicResponse updateWhealCharacteristic(
            Long characteristicId, UpdateWhealCharacteristicRequest request) {
        WhealFeature feature = whealFeatureRepository.findById(characteristicId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND,
                        "Wheal characteristic not found"));
        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        String name = validateName(request.getCharacteristicName());
        if (whealFeatureRepository.existsByNameAndWhealFeatureIdNot(name, characteristicId)) {
            throw characteristicConflict("Characteristic name already exists");
        }

        feature.setName(name);
        feature.setDescription(request.getDescription());
        try {
            return toResponse(whealFeatureRepository.saveAndFlush(feature));
        } catch (DataIntegrityViolationException exception) {
            if (containsConstraint(exception, UNIQUE_NAME_CONSTRAINT)) {
                throw characteristicConflict("Characteristic name already exists");
            }
            throw exception;
        }
    }

    /** WHEAL_DELETE - Deletes a characteristic only when no lesion references it. */
    @Override
    @Transactional
    public void deleteWhealCharacteristic(Long characteristicId) {
        WhealFeature feature = whealFeatureRepository.findById(characteristicId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND,
                        "Wheal characteristic not found"));
        if (whealLesionDetailRepository.existsByWhealFeatureId(characteristicId)) {
            throw characteristicConflict("Wheal characteristic is referenced by a lesion");
        }

        try {
            whealFeatureRepository.delete(feature);
            whealFeatureRepository.flush();
        } catch (DataIntegrityViolationException exception) {
            if (containsConstraint(exception, LESION_REFERENCE_CONSTRAINT)) {
                throw characteristicConflict("Wheal characteristic is referenced by a lesion");
            }
            throw exception;
        }
    }

    private String validateName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        String name = rawName.trim();
        if (name.length() > CHARACTERISTIC_NAME_MAX_LENGTH) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "characteristic_name must not exceed 150 characters");
        }
        return name;
    }

    private AppException characteristicConflict(String message) {
        return new AppException(ErrorCode.RESOURCE_CONFLICT, message);
    }

    private boolean containsConstraint(Throwable exception, String constraintName) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            String message = cause.getMessage();
            if (message != null && message.toLowerCase().contains(constraintName.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    private WhealCharacteristicResponse toResponse(WhealFeature feature) {
        return WhealCharacteristicResponse.builder()
                .whealCharacteristicId(feature.getWhealFeatureId())
                .characteristicName(feature.getName())
                .description(feature.getDescription())
                .build();
    }
}
