package com.example.drmayday.features.whealcharacteristic.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.WhealFeature;
import com.example.drmayday.features.whealcharacteristic.dto.CreateWhealCharacteristicRequest;
import com.example.drmayday.features.whealcharacteristic.dto.UpdateWhealCharacteristicRequest;
import com.example.drmayday.features.whealcharacteristic.dto.WhealCharacteristicResponse;
import com.example.drmayday.repository.WhealFeatureRepository;
import com.example.drmayday.repository.WhealLesionDetailRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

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
class WhealCharacteristicServiceImplTest {

    @Mock
    private WhealFeatureRepository whealFeatureRepository;

    @Mock
    private WhealLesionDetailRepository whealLesionDetailRepository;

    @InjectMocks
    private WhealCharacteristicServiceImpl whealCharacteristicService;

    @Nested
    @DisplayName("WHEAL_CREATE")
    class CreateWhealCharacteristicTests {

        @Test
        @DisplayName("[Happy Path] Trims the name and persists the optional description")
        void createWhealCharacteristic_validRequest_savesAndReturnsCharacteristic() {
            when(whealFeatureRepository.existsByName("Raised wheal")).thenReturn(false);
            when(whealFeatureRepository.saveAndFlush(any(WhealFeature.class)))
                    .thenAnswer(invocation -> {
                        WhealFeature feature = invocation.getArgument(0);
                        feature.setWhealFeatureId(10L);
                        return feature;
                    });

            WhealCharacteristicResponse response = whealCharacteristicService.createWhealCharacteristic(
                    createRequest("  Raised wheal  ", "Raised and pale"));

            assertEquals(10L, response.getWhealCharacteristicId());
            assertEquals("Raised wheal", response.getCharacteristicName());
            assertEquals("Raised and pale", response.getDescription());
            verify(whealFeatureRepository).saveAndFlush(argThat(feature ->
                    "Raised wheal".equals(feature.getName())
                            && "Raised and pale".equals(feature.getDescription())));
        }

        @Test
        @DisplayName("[Alternate Path] Null description is accepted")
        void createWhealCharacteristic_nullDescription_savesWithoutDescription() {
            when(whealFeatureRepository.existsByName("Pale center")).thenReturn(false);
            when(whealFeatureRepository.saveAndFlush(any(WhealFeature.class)))
                    .thenAnswer(invocation -> {
                        WhealFeature feature = invocation.getArgument(0);
                        feature.setWhealFeatureId(11L);
                        return feature;
                    });

            WhealCharacteristicResponse response = whealCharacteristicService.createWhealCharacteristic(
                    createRequest("Pale center", null));

            assertEquals(11L, response.getWhealCharacteristicId());
            assertNull(response.getDescription());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing request or blank name returns required-parameter error")
        void createWhealCharacteristic_missingRequestOrName_throwsRequiredParameter() {
            AppException missingRequest = assertThrows(AppException.class,
                    () -> whealCharacteristicService.createWhealCharacteristic(null));
            AppException blankName = assertThrows(AppException.class,
                    () -> whealCharacteristicService.createWhealCharacteristic(createRequest("   ", null)));

            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, missingRequest.getErrorCode());
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, blankName.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Name longer than 150 characters returns invalid-value error")
        void createWhealCharacteristic_longName_throwsInvalidParameterValue() {
            AppException exception = assertThrows(AppException.class,
                    () -> whealCharacteristicService.createWhealCharacteristic(
                            createRequest("N".repeat(151), null)));

            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, exception.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Duplicate normalized name returns conflict")
        void createWhealCharacteristic_duplicateName_throwsConflict() {
            when(whealFeatureRepository.existsByName("Raised wheal")).thenReturn(true);

            AppException exception = assertThrows(AppException.class,
                    () -> whealCharacteristicService.createWhealCharacteristic(
                            createRequest(" Raised wheal ", null)));

            assertEquals(ErrorCode.RESOURCE_CONFLICT, exception.getErrorCode());
            verify(whealFeatureRepository, never()).saveAndFlush(any(WhealFeature.class));
        }

        @Test
        @DisplayName("[Exception Path] Concurrent duplicate insert maps unique constraint to conflict")
        void createWhealCharacteristic_concurrentDuplicate_throwsConflict() {
            when(whealFeatureRepository.existsByName("Raised wheal")).thenReturn(false);
            when(whealFeatureRepository.saveAndFlush(any(WhealFeature.class)))
                    .thenThrow(new DataIntegrityViolationException(
                            "duplicate key violates dacdiemsanphu_ten_dac_diem_key"));

            AppException exception = assertThrows(AppException.class,
                    () -> whealCharacteristicService.createWhealCharacteristic(
                            createRequest("Raised wheal", null)));

            assertEquals(ErrorCode.RESOURCE_CONFLICT, exception.getErrorCode());
        }
    }

    @Nested
    @DisplayName("WHEAL_LIST")
    class ListWhealCharacteristicsTests {

        @Test
        @DisplayName("[Happy Path] Returns characteristics in generated-ID order")
        void getWhealCharacteristics_catalogHasEntries_returnsMappedList() {
            when(whealFeatureRepository.findAllByOrderByWhealFeatureIdAsc())
                    .thenReturn(List.of(feature(1L, "Raised wheal", "Raised"),
                            feature(5L, "Pale center", null)));

            List<WhealCharacteristicResponse> response =
                    whealCharacteristicService.getWhealCharacteristics();

            assertEquals(2, response.size());
            assertEquals(1L, response.get(0).getWhealCharacteristicId());
            assertEquals("Raised wheal", response.get(0).getCharacteristicName());
            assertEquals(5L, response.get(1).getWhealCharacteristicId());
            assertNull(response.get(1).getDescription());
        }

        @Test
        @DisplayName("[Alternate Path] Empty catalog returns an empty list")
        void getWhealCharacteristics_emptyCatalog_returnsEmptyList() {
            when(whealFeatureRepository.findAllByOrderByWhealFeatureIdAsc()).thenReturn(List.of());

            assertTrue(whealCharacteristicService.getWhealCharacteristics().isEmpty());
        }
    }

    @Nested
    @DisplayName("WHEAL_UPDATE")
    class UpdateWhealCharacteristicTests {

        @Test
        @DisplayName("[Happy Path] Updates the normalized name and description")
        void updateWhealCharacteristic_validRequest_updatesEntityAndReturnsResponse() {
            WhealFeature existing = feature(10L, "Old name", "Old description");
            when(whealFeatureRepository.findById(10L)).thenReturn(Optional.of(existing));
            when(whealFeatureRepository.existsByNameAndWhealFeatureIdNot("Updated wheal", 10L))
                    .thenReturn(false);
            when(whealFeatureRepository.saveAndFlush(any(WhealFeature.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            WhealCharacteristicResponse response = whealCharacteristicService.updateWhealCharacteristic(
                    10L, updateRequest("  Updated wheal  ", "New description"));

            assertEquals(10L, response.getWhealCharacteristicId());
            assertEquals("Updated wheal", response.getCharacteristicName());
            assertEquals("New description", response.getDescription());
        }

        @Test
        @DisplayName("[Alternate Path] Existing name is allowed when updating the same record")
        void updateWhealCharacteristic_sameName_updatesWithoutConflict() {
            WhealFeature existing = feature(10L, "Raised wheal", "Old description");
            when(whealFeatureRepository.findById(10L)).thenReturn(Optional.of(existing));
            when(whealFeatureRepository.existsByNameAndWhealFeatureIdNot("Raised wheal", 10L))
                    .thenReturn(false);
            when(whealFeatureRepository.saveAndFlush(any(WhealFeature.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            WhealCharacteristicResponse response = whealCharacteristicService.updateWhealCharacteristic(
                    10L, updateRequest("Raised wheal", null));

            assertEquals("Raised wheal", response.getCharacteristicName());
            assertNull(response.getDescription());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing request or blank name returns required-parameter error")
        void updateWhealCharacteristic_missingRequestOrName_throwsRequiredParameter() {
            when(whealFeatureRepository.findById(10L)).thenReturn(Optional.of(feature(10L, "Existing", null)));

            AppException missingRequest = assertThrows(AppException.class,
                    () -> whealCharacteristicService.updateWhealCharacteristic(10L, null));
            AppException blankName = assertThrows(AppException.class,
                    () -> whealCharacteristicService.updateWhealCharacteristic(
                            10L, updateRequest("  ", null)));

            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, missingRequest.getErrorCode());
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, blankName.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Name longer than 150 characters returns invalid-value error")
        void updateWhealCharacteristic_longName_throwsInvalidParameterValue() {
            when(whealFeatureRepository.findById(10L)).thenReturn(Optional.of(feature(10L, "Existing", null)));

            AppException exception = assertThrows(AppException.class,
                    () -> whealCharacteristicService.updateWhealCharacteristic(
                            10L, updateRequest("N".repeat(151), null)));

            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, exception.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Duplicate name owned by another record returns conflict")
        void updateWhealCharacteristic_duplicateName_throwsConflict() {
            when(whealFeatureRepository.findById(10L)).thenReturn(Optional.of(feature(10L, "Old", null)));
            when(whealFeatureRepository.existsByNameAndWhealFeatureIdNot("Existing", 10L)).thenReturn(true);

            AppException exception = assertThrows(AppException.class,
                    () -> whealCharacteristicService.updateWhealCharacteristic(
                            10L, updateRequest("Existing", null)));

            assertEquals(ErrorCode.RESOURCE_CONFLICT, exception.getErrorCode());
            verify(whealFeatureRepository, never()).saveAndFlush(any(WhealFeature.class));
        }

        @Test
        @DisplayName("[Unhappy Path] Unknown ID returns resource-not-found error")
        void updateWhealCharacteristic_unknownId_throwsNotFound() {
            when(whealFeatureRepository.findById(999L)).thenReturn(Optional.empty());

            AppException exception = assertThrows(AppException.class,
                    () -> whealCharacteristicService.updateWhealCharacteristic(
                            999L, updateRequest("Updated", null)));

            assertEquals(ErrorCode.RESOURCE_NOT_FOUND, exception.getErrorCode());
        }
    }

    @Nested
    @DisplayName("WHEAL_DELETE")
    class DeleteWhealCharacteristicTests {

        @Test
        @DisplayName("[Happy Path] Deletes a characteristic that is not referenced")
        void deleteWhealCharacteristic_unusedId_deletesFeature() {
            WhealFeature existing = feature(10L, "Old", null);
            when(whealFeatureRepository.findById(10L)).thenReturn(Optional.of(existing));
            when(whealLesionDetailRepository.existsByWhealFeatureId(10L)).thenReturn(false);

            whealCharacteristicService.deleteWhealCharacteristic(10L);

            verify(whealFeatureRepository).delete(existing);
            verify(whealFeatureRepository).flush();
        }

        @Test
        @DisplayName("[Unhappy Path] Referenced characteristic returns conflict without deleting")
        void deleteWhealCharacteristic_referencedId_throwsConflict() {
            when(whealFeatureRepository.findById(10L)).thenReturn(Optional.of(feature(10L, "Used", null)));
            when(whealLesionDetailRepository.existsByWhealFeatureId(10L)).thenReturn(true);

            AppException exception = assertThrows(AppException.class,
                    () -> whealCharacteristicService.deleteWhealCharacteristic(10L));

            assertEquals(ErrorCode.RESOURCE_CONFLICT, exception.getErrorCode());
            verify(whealFeatureRepository, never()).delete(any(WhealFeature.class));
        }

        @Test
        @DisplayName("[Exception Path] Concurrent reference maps the foreign-key violation to conflict")
        void deleteWhealCharacteristic_concurrentReference_throwsConflict() {
            WhealFeature existing = feature(10L, "Used", null);
            when(whealFeatureRepository.findById(10L)).thenReturn(Optional.of(existing));
            when(whealLesionDetailRepository.existsByWhealFeatureId(10L)).thenReturn(false);
            doThrow(new DataIntegrityViolationException("violates fk_sanphu_dacdiem"))
                    .when(whealFeatureRepository).flush();

            AppException exception = assertThrows(AppException.class,
                    () -> whealCharacteristicService.deleteWhealCharacteristic(10L));

            assertEquals(ErrorCode.RESOURCE_CONFLICT, exception.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Unknown ID returns resource-not-found error")
        void deleteWhealCharacteristic_unknownId_throwsNotFound() {
            when(whealFeatureRepository.findById(999L)).thenReturn(Optional.empty());

            AppException exception = assertThrows(AppException.class,
                    () -> whealCharacteristicService.deleteWhealCharacteristic(999L));

            assertEquals(ErrorCode.RESOURCE_NOT_FOUND, exception.getErrorCode());
        }
    }

    private CreateWhealCharacteristicRequest createRequest(String name, String description) {
        return CreateWhealCharacteristicRequest.builder()
                .characteristicName(name)
                .description(description)
                .build();
    }

    private UpdateWhealCharacteristicRequest updateRequest(String name, String description) {
        return UpdateWhealCharacteristicRequest.builder()
                .characteristicName(name)
                .description(description)
                .build();
    }

    private WhealFeature feature(Long id, String name, String description) {
        return WhealFeature.builder()
                .whealFeatureId(id)
                .name(name)
                .description(description)
                .build();
    }
}
