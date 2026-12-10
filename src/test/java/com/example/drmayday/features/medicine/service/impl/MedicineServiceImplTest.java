package com.example.drmayday.features.medicine.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.Medication;
import com.example.drmayday.features.medicine.dto.CreateMedicineRequest;
import com.example.drmayday.features.medicine.dto.MedicineResponse;
import com.example.drmayday.features.medicine.dto.UpdateMedicineRequest;
import com.example.drmayday.repository.MedicationRepository;
import com.example.drmayday.repository.PrescriptionItemRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MedicineServiceImplTest {

    @Mock
    private MedicationRepository medicationRepository;

    @Mock
    private PrescriptionItemRepository prescriptionItemRepository;

    @InjectMocks
    private MedicineServiceImpl medicineService;

    @Nested
    @DisplayName("MEDICINE_CREATE")
    class CreateMedicineTests {

        @Test
        @DisplayName("[Happy Path] Trims text and persists a URL-safe ID with timestamps")
        void createMedicine_validRequest_savesAndReturnsMedicine() {
            when(medicationRepository.existsById("MED-1")).thenReturn(false);
            when(medicationRepository.saveAndFlush(any(Medication.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            MedicineResponse response = medicineService.createMedicine(CreateMedicineRequest.builder()
                    .medicineId("MED-1")
                    .medicineName("  Cetirizine  ")
                    .activeIngredient("  Cetirizine  ")
                    .treatmentGroup(" Khang histamine H1 TH2 ")
                    .build());

            assertEquals("MED-1", response.getMedicineId());
            assertEquals("Cetirizine", response.getMedicineName());
            assertEquals("Cetirizine", response.getActiveIngredient());
            assertEquals("Khang histamine H1 TH2", response.getTreatmentGroup());
            assertTrue(response.getCreatedAt() != null);
            assertEquals(response.getCreatedAt(), response.getUpdatedAt());
            verify(medicationRepository).saveAndFlush(argThat(medicine ->
                    "MED-1".equals(medicine.getMedicationId())
                            && "Cetirizine".equals(medicine.getMedicationName())));
        }

        @Test
        @DisplayName("[Alternate Path] Optional fields may be omitted")
        void createMedicine_optionalFieldsOmitted_savesNullValues() {
            when(medicationRepository.existsById("M_2")).thenReturn(false);
            when(medicationRepository.saveAndFlush(any(Medication.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            MedicineResponse response = medicineService.createMedicine(CreateMedicineRequest.builder()
                    .medicineId("M_2")
                    .medicineName("Other medicine")
                    .build());

            assertNull(response.getActiveIngredient());
            assertNull(response.getTreatmentGroup());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing required values return required-parameter error")
        void createMedicine_missingRequiredValues_throwsRequiredParameter() {
            AppException missingRequest = assertThrows(AppException.class,
                    () -> medicineService.createMedicine(null));
            AppException missingId = assertThrows(AppException.class,
                    () -> medicineService.createMedicine(createRequest(" ", "Medicine", null, null)));
            AppException missingName = assertThrows(AppException.class,
                    () -> medicineService.createMedicine(createRequest("MED-1", "  ", null, null)));

            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, missingRequest.getErrorCode());
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, missingId.getErrorCode());
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, missingName.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid ID, text length, or treatment group returns invalid-value error")
        void createMedicine_invalidValues_throwsInvalidParameterValue() {
            AppException invalidId = assertThrows(AppException.class,
                    () -> medicineService.createMedicine(createRequest("MED/1", "Medicine", null, null)));
            AppException longId = assertThrows(AppException.class,
                    () -> medicineService.createMedicine(createRequest("M".repeat(51), "Medicine", null, null)));
            AppException longName = assertThrows(AppException.class,
                    () -> medicineService.createMedicine(createRequest("MED-1", "N".repeat(256), null, null)));
            AppException longIngredient = assertThrows(AppException.class,
                    () -> medicineService.createMedicine(createRequest("MED-1", "Medicine",
                            "I".repeat(256), null)));
            AppException invalidGroup = assertThrows(AppException.class,
                    () -> medicineService.createMedicine(createRequest("MED-1", "Medicine", null, "Unknown")));

            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, invalidId.getErrorCode());
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, longId.getErrorCode());
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, longName.getErrorCode());
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, longIngredient.getErrorCode());
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, invalidGroup.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Existing medicine_id returns conflict")
        void createMedicine_duplicateId_throwsConflict() {
            when(medicationRepository.existsById("MED-1")).thenReturn(true);

            AppException exception = assertThrows(AppException.class,
                    () -> medicineService.createMedicine(createRequest("MED-1", "Medicine", null, null)));

            assertEquals(ErrorCode.RESOURCE_CONFLICT, exception.getErrorCode());
            verify(medicationRepository, never()).saveAndFlush(any(Medication.class));
        }

        @Test
        @DisplayName("[Exception Path] Concurrent duplicate insert maps the primary-key violation to conflict")
        void createMedicine_concurrentDuplicate_throwsConflict() {
            when(medicationRepository.existsById("MED-1")).thenReturn(false);
            when(medicationRepository.saveAndFlush(any(Medication.class)))
                    .thenThrow(new DataIntegrityViolationException("duplicate key violates pk_thuoc"));

            AppException exception = assertThrows(AppException.class,
                    () -> medicineService.createMedicine(createRequest("MED-1", "Medicine", null, null)));

            assertEquals(ErrorCode.RESOURCE_CONFLICT, exception.getErrorCode());
        }
    }

    @Nested
    @DisplayName("MEDICINE_LIST")
    class ListMedicinesTests {

        @Test
        @DisplayName("[Happy Path] Returns all medicines in ID order with mapped fields")
        void getMedicines_catalogHasEntries_returnsMappedList() {
            when(medicationRepository.findAllByOrderByMedicationIdAsc())
                    .thenReturn(List.of(medicineEntity("MED-1", "Cetirizine", "Cetirizine", null),
                            medicineEntity("MED-2", "Other", null, null)));

            List<MedicineResponse> response = medicineService.getMedicines(null);

            assertEquals(2, response.size());
            assertEquals("MED-1", response.get(0).getMedicineId());
            assertEquals("Cetirizine", response.get(0).getActiveIngredient());
            assertEquals("MED-2", response.get(1).getMedicineId());
            assertNull(response.get(1).getActiveIngredient());
        }

        @Test
        @DisplayName("[Alternate Path] Valid treatment_group returns filtered catalog")
        void getMedicines_validGroup_returnsFilteredList() {
            when(medicationRepository.findByTreatmentGroupOrderByMedicationIdAsc("Khac"))
                    .thenReturn(List.of(medicineEntity("MED-3", "Other", null, "Khac")));

            List<MedicineResponse> response = medicineService.getMedicines(" Khac ");

            assertEquals(1, response.size());
            assertEquals("Khac", response.get(0).getTreatmentGroup());
            verify(medicationRepository)
                    .findByTreatmentGroupOrderByMedicationIdAsc("Khac");
        }

        @Test
        @DisplayName("[Alternate Path] Empty catalog returns an empty list")
        void getMedicines_emptyCatalog_returnsEmptyList() {
            when(medicationRepository.findAllByOrderByMedicationIdAsc()).thenReturn(List.of());

            assertTrue(medicineService.getMedicines(null).isEmpty());
        }

        @Test
        @DisplayName("[Unhappy Path] Unsupported treatment_group returns invalid-value error")
        void getMedicines_invalidGroup_throwsInvalidParameterValue() {
            AppException exception = assertThrows(AppException.class,
                    () -> medicineService.getMedicines("Unknown"));

            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, exception.getErrorCode());
        }
    }

    @Nested
    @DisplayName("MEDICINE_GET")
    class GetMedicineTests {

        @Test
        @DisplayName("[Happy Path] Existing ID returns the mapped medicine")
        void getMedicine_existingId_returnsMappedResponse() {
            when(medicationRepository.findById("MED-1"))
                    .thenReturn(Optional.of(medicineEntity("MED-1", "Cetirizine", null, null)));

            MedicineResponse response = medicineService.getMedicine("MED-1");

            assertEquals("MED-1", response.getMedicineId());
            assertEquals("Cetirizine", response.getMedicineName());
            assertNull(response.getTreatmentGroup());
        }

        @Test
        @DisplayName("[Unhappy Path] Unknown ID returns resource-not-found error")
        void getMedicine_unknownId_throwsNotFound() {
            when(medicationRepository.findById("missing")).thenReturn(Optional.empty());

            AppException exception = assertThrows(AppException.class,
                    () -> medicineService.getMedicine("missing"));

            assertEquals(ErrorCode.RESOURCE_NOT_FOUND, exception.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid URL-unsafe ID returns invalid-value error")
        void getMedicine_invalidId_throwsInvalidParameterValue() {
            AppException exception = assertThrows(AppException.class,
                    () -> medicineService.getMedicine("MED/1"));

            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, exception.getErrorCode());
        }
    }

    @Nested
    @DisplayName("MEDICINE_UPDATE")
    class UpdateMedicineTests {

        @Test
        @DisplayName("[Happy Path] Updates medicine name and optional fields")
        void updateMedicine_validRequest_updatesEntityAndReturnsResponse() {
            Medication existing = medicineEntity("MED-1", "Old name", null, null);
            when(medicationRepository.findById("MED-1")).thenReturn(Optional.of(existing));
            when(medicationRepository.saveAndFlush(any(Medication.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            MedicineResponse response = medicineService.updateMedicine("MED-1", UpdateMedicineRequest.builder()
                    .medicineName("  Updated name  ")
                    .activeIngredient("  Active  ")
                    .treatmentGroup("Khac")
                    .build());

            assertEquals("Updated name", response.getMedicineName());
            assertEquals("Active", response.getActiveIngredient());
            assertEquals("Khac", response.getTreatmentGroup());
            assertTrue(!response.getUpdatedAt().isBefore(existing.getCreatedAt()));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing request or required name returns required-parameter error")
        void updateMedicine_missingRequestOrName_throwsRequiredParameter() {
            when(medicationRepository.findById("MED-1"))
                    .thenReturn(Optional.of(medicineEntity("MED-1", "Existing", null, null)));

            AppException missingRequest = assertThrows(AppException.class,
                    () -> medicineService.updateMedicine("MED-1", null));
            AppException missingName = assertThrows(AppException.class,
                    () -> medicineService.updateMedicine("MED-1", UpdateMedicineRequest.builder().build()));

            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, missingRequest.getErrorCode());
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, missingName.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid optional field returns invalid-value error")
        void updateMedicine_invalidGroup_throwsInvalidParameterValue() {
            when(medicationRepository.findById("MED-1"))
                    .thenReturn(Optional.of(medicineEntity("MED-1", "Existing", null, null)));

            AppException exception = assertThrows(AppException.class,
                    () -> medicineService.updateMedicine("MED-1", UpdateMedicineRequest.builder()
                            .medicineName("Updated")
                            .treatmentGroup("Unknown")
                            .build()));

            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, exception.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Unknown ID returns resource-not-found error")
        void updateMedicine_unknownId_throwsNotFound() {
            when(medicationRepository.findById("missing")).thenReturn(Optional.empty());

            AppException exception = assertThrows(AppException.class,
                    () -> medicineService.updateMedicine("missing",
                            UpdateMedicineRequest.builder().medicineName("Updated").build()));

            assertEquals(ErrorCode.RESOURCE_NOT_FOUND, exception.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid URL-unsafe ID returns invalid-value error")
        void updateMedicine_invalidId_throwsInvalidParameterValue() {
            AppException exception = assertThrows(AppException.class,
                    () -> medicineService.updateMedicine("MED/1",
                            UpdateMedicineRequest.builder().medicineName("Updated").build()));

            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, exception.getErrorCode());
        }
    }

    @Nested
    @DisplayName("MEDICINE_DELETE")
    class DeleteMedicineTests {

        @Test
        @DisplayName("[Happy Path] Deletes an unreferenced medicine")
        void deleteMedicine_unusedId_deletesMedicine() {
            Medication medicine = medicineEntity("MED-1", "Medicine", null, null);
            when(medicationRepository.findById("MED-1")).thenReturn(Optional.of(medicine));
            when(prescriptionItemRepository.existsByMedicationId("MED-1")).thenReturn(false);

            medicineService.deleteMedicine("MED-1");

            verify(medicationRepository).delete(medicine);
            verify(medicationRepository).flush();
        }

        @Test
        @DisplayName("[Unhappy Path] Referenced medicine returns conflict without deleting")
        void deleteMedicine_referencedId_throwsConflict() {
            when(medicationRepository.findById("MED-1"))
                    .thenReturn(Optional.of(medicineEntity("MED-1", "Medicine", null, null)));
            when(prescriptionItemRepository.existsByMedicationId("MED-1")).thenReturn(true);

            AppException exception = assertThrows(AppException.class,
                    () -> medicineService.deleteMedicine("MED-1"));

            assertEquals(ErrorCode.RESOURCE_CONFLICT, exception.getErrorCode());
            verify(medicationRepository, never()).delete(any(Medication.class));
        }

        @Test
        @DisplayName("[Exception Path] Foreign-key violation maps to conflict")
        void deleteMedicine_concurrentReference_throwsConflict() {
            Medication medicine = medicineEntity("MED-1", "Medicine", null, null);
            when(medicationRepository.findById("MED-1")).thenReturn(Optional.of(medicine));
            when(prescriptionItemRepository.existsByMedicationId("MED-1")).thenReturn(false);
            doThrow(new DataIntegrityViolationException(
                    "violates fk_chitietdonthuoc_thuoc")).when(medicationRepository).flush();

            AppException exception = assertThrows(AppException.class,
                    () -> medicineService.deleteMedicine("MED-1"));

            assertEquals(ErrorCode.RESOURCE_CONFLICT, exception.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Unknown ID returns resource-not-found error")
        void deleteMedicine_unknownId_throwsNotFound() {
            when(medicationRepository.findById("missing")).thenReturn(Optional.empty());

            AppException exception = assertThrows(AppException.class,
                    () -> medicineService.deleteMedicine("missing"));

            assertEquals(ErrorCode.RESOURCE_NOT_FOUND, exception.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Invalid URL-unsafe ID returns invalid-value error")
        void deleteMedicine_invalidId_throwsInvalidParameterValue() {
            AppException exception = assertThrows(AppException.class,
                    () -> medicineService.deleteMedicine("MED/1"));

            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, exception.getErrorCode());
        }
    }

    private CreateMedicineRequest createRequest(String id, String name, String ingredient, String group) {
        return CreateMedicineRequest.builder()
                .medicineId(id)
                .medicineName(name)
                .activeIngredient(ingredient)
                .treatmentGroup(group)
                .build();
    }

    private Medication medicineEntity(String id, String name, String ingredient, String group) {
        OffsetDateTime created = OffsetDateTime.parse("2025-01-01T10:00:00Z");
        return Medication.builder()
                .medicationId(id)
                .medicationName(name)
                .activeIngredient(ingredient)
                .treatmentGroup(group)
                .createdAt(created)
                .updatedAt(created)
                .build();
    }
}
