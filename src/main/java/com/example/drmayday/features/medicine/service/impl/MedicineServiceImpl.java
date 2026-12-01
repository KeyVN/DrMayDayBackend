package com.example.drmayday.features.medicine.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.Medication;
import com.example.drmayday.features.medicine.dto.CreateMedicineRequest;
import com.example.drmayday.features.medicine.dto.MedicineResponse;
import com.example.drmayday.features.medicine.dto.UpdateMedicineRequest;
import com.example.drmayday.features.medicine.service.MedicineService;
import com.example.drmayday.repository.MedicationRepository;
import com.example.drmayday.repository.PrescriptionItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class MedicineServiceImpl implements MedicineService {

    private static final int MEDICINE_ID_MAX_LENGTH = 50;
    private static final int MEDICINE_TEXT_MAX_LENGTH = 255;
    private static final Pattern URL_SAFE_MEDICINE_ID = Pattern.compile("[A-Za-z0-9_-]+");
    private static final Set<String> TREATMENT_GROUPS = Set.of(
            "Khang histamine H1 TH2",
            "Sinh hoc/dich",
            "Uc che mien dich",
            "Corticosteroid toan than",
            "Khac");

    private final MedicationRepository medicationRepository;
    private final PrescriptionItemRepository prescriptionItemRepository;

    /** MEDICINE_CREATE - Creates a catalog medicine. */
    @Override
    @Transactional
    public MedicineResponse createMedicine(CreateMedicineRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        String medicineId = validateMedicineId(request.getMedicineId());
        String medicineName = validateMedicineName(request.getMedicineName());
        String activeIngredient = validateOptionalText(request.getActiveIngredient(), "active_ingredient");
        String treatmentGroup = validateTreatmentGroup(request.getTreatmentGroup());

        if (medicationRepository.existsById(medicineId)) {
            throw medicineConflict("Medicine ID already exists");
        }

        OffsetDateTime now = OffsetDateTime.now();
        Medication medicine = Medication.builder()
                .medicationId(medicineId)
                .medicationName(medicineName)
                .activeIngredient(activeIngredient)
                .treatmentGroup(treatmentGroup)
                .createdAt(now)
                .updatedAt(now)
                .build();

        try {
            return toResponse(medicationRepository.saveAndFlush(medicine));
        } catch (DataIntegrityViolationException exception) {
            if (containsConstraint(exception, "pk_thuoc")) {
                throw medicineConflict("Medicine ID already exists");
            }
            throw exception;
        }
    }

    /** MEDICINE_LIST - Returns medicines ordered by their catalog ID. */
    @Override
    @Transactional(readOnly = true)
    public List<MedicineResponse> getMedicines(String treatmentGroup) {
        String normalizedGroup = validateTreatmentGroup(treatmentGroup);
        List<Medication> medicines = normalizedGroup == null
                ? medicationRepository.findAllByOrderByMedicationIdAsc()
                : medicationRepository.findByTreatmentGroupOrderByMedicationIdAsc(normalizedGroup);
        return medicines.stream().map(this::toResponse).toList();
    }

    /** MEDICINE_GET - Returns one catalog medicine by ID. */
    @Override
    @Transactional(readOnly = true)
    public MedicineResponse getMedicine(String medicineId) {
        String validatedMedicineId = validateMedicineId(medicineId);
        return medicationRepository.findById(validatedMedicineId)
                .map(this::toResponse)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Medicine not found"));
    }

    /** MEDICINE_UPDATE - Updates catalog medicine fields. */
    @Override
    @Transactional
    public MedicineResponse updateMedicine(String medicineId, UpdateMedicineRequest request) {
        String validatedMedicineId = validateMedicineId(medicineId);
        Medication medicine = medicationRepository.findById(validatedMedicineId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Medicine not found"));
        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        medicine.setMedicationName(validateMedicineName(request.getMedicineName()));
        medicine.setActiveIngredient(validateOptionalText(request.getActiveIngredient(), "active_ingredient"));
        medicine.setTreatmentGroup(validateTreatmentGroup(request.getTreatmentGroup()));

        OffsetDateTime now = OffsetDateTime.now();
        if (medicine.getUpdatedAt() != null && now.isBefore(medicine.getUpdatedAt())) {
            now = medicine.getUpdatedAt();
        }
        medicine.setUpdatedAt(now);

        return toResponse(medicationRepository.saveAndFlush(medicine));
    }

    /** MEDICINE_DELETE - Deletes a medicine only when no prescription references it. */
    @Override
    @Transactional
    public void deleteMedicine(String medicineId) {
        String validatedMedicineId = validateMedicineId(medicineId);
        Medication medicine = medicationRepository.findById(validatedMedicineId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Medicine not found"));
        if (prescriptionItemRepository.existsByMedicationId(validatedMedicineId)) {
            throw medicineConflict("Medicine is referenced by a prescription");
        }

        try {
            medicationRepository.delete(medicine);
            medicationRepository.flush();
        } catch (DataIntegrityViolationException exception) {
            if (containsConstraint(exception, "fk_chitietdonthuoc_thuoc")) {
                throw medicineConflict("Medicine is referenced by a prescription");
            }
            throw exception;
        }
    }

    private String validateMedicineId(String rawMedicineId) {
        if (rawMedicineId == null || rawMedicineId.isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        if (rawMedicineId.length() > MEDICINE_ID_MAX_LENGTH
                || !URL_SAFE_MEDICINE_ID.matcher(rawMedicineId).matches()) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "medicine_id must be at most 50 URL-safe letters, digits, hyphens, or underscores");
        }
        return rawMedicineId;
    }

    private String validateMedicineName(String rawMedicineName) {
        if (rawMedicineName == null || rawMedicineName.isBlank()) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        String medicineName = rawMedicineName.trim();
        if (medicineName.length() > MEDICINE_TEXT_MAX_LENGTH) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "medicine_name must not exceed 255 characters");
        }
        return medicineName;
    }

    private String validateOptionalText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > MEDICINE_TEXT_MAX_LENGTH) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    fieldName + " must not exceed 255 characters");
        }
        return trimmed;
    }

    private String validateTreatmentGroup(String rawTreatmentGroup) {
        if (rawTreatmentGroup == null || rawTreatmentGroup.isBlank()) {
            return null;
        }
        String treatmentGroup = rawTreatmentGroup.trim();
        if (!TREATMENT_GROUPS.contains(treatmentGroup)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "treatment_group is not a supported value");
        }
        return treatmentGroup;
    }

    private AppException medicineConflict(String message) {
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

    private MedicineResponse toResponse(Medication medicine) {
        return MedicineResponse.builder()
                .medicineId(medicine.getMedicationId())
                .medicineName(medicine.getMedicationName())
                .activeIngredient(medicine.getActiveIngredient())
                .treatmentGroup(medicine.getTreatmentGroup())
                .createdAt(medicine.getCreatedAt())
                .updatedAt(medicine.getUpdatedAt())
                .build();
    }
}
