package com.example.drmayday.features.testtype.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.ProvocationTestType;
import com.example.drmayday.features.testtype.dto.CreateTestTypeRequest;
import com.example.drmayday.features.testtype.dto.TestTypeResponse;
import com.example.drmayday.features.testtype.dto.UpdateTestTypeRequest;
import com.example.drmayday.repository.ProvocationTestResultRepository;
import com.example.drmayday.repository.ProvocationTestTypeRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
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
class TestTypeServiceImplTest {

    @Mock
    private ProvocationTestTypeRepository testTypeRepository;

    @Mock
    private ProvocationTestResultRepository testResultRepository;

    @InjectMocks
    private TestTypeServiceImpl testTypeService;

    @Nested
    @DisplayName("TEST_TYPE_CREATE")
    class CreateTestTypeTests {

        @Test
        @DisplayName("[Happy Path] Trims values, accepts decimal duration, and stores the internal default flag")
        void createTestType_validRequest_savesAndReturnsResponse() {
            when(testTypeRepository.existsByTestName("Pressure test")).thenReturn(false);
            when(testTypeRepository.saveAndFlush(any(ProvocationTestType.class))).thenAnswer(invocation -> {
                ProvocationTestType saved = invocation.getArgument(0);
                saved.setProvocationTestId(10L);
                return saved;
            });

            TestTypeResponse response = testTypeService.createTestType(CreateTestTypeRequest.builder()
                    .testTypeName("  Pressure test  ")
                    .procedureMethod("  Weight suspension  ")
                    .standardDuration(new BigDecimal("15.5"))
                    .build());

            assertEquals(10L, response.getTestTypeId());
            assertEquals("Pressure test", response.getTestTypeName());
            assertEquals("Weight suspension", response.getProcedureMethod());
            assertEquals(new BigDecimal("15.50"), response.getStandardDuration());
            verify(testTypeRepository).saveAndFlush(argThat(type ->
                    Boolean.FALSE.equals(type.getOtherCause())));
        }

        @Test
        @DisplayName("[Alternate Path] Zero duration is accepted and omitted optional values remain null")
        void createTestType_zeroDuration_savesValidResponse() {
            when(testTypeRepository.existsByTestName("Cold test")).thenReturn(false);
            when(testTypeRepository.saveAndFlush(any(ProvocationTestType.class))).thenAnswer(invocation -> {
                ProvocationTestType saved = invocation.getArgument(0);
                saved.setProvocationTestId(11L);
                return saved;
            });

            TestTypeResponse response = testTypeService.createTestType(CreateTestTypeRequest.builder()
                    .testTypeName("Cold test")
                    .standardDuration(BigDecimal.ZERO)
                    .build());

            assertEquals(BigDecimal.ZERO.setScale(2), response.getStandardDuration());
            assertNull(response.getProcedureMethod());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing request or blank name returns required-parameter error")
        void createTestType_missingRequestOrName_throwsRequiredParameter() {
            AppException missingRequest = assertThrows(AppException.class,
                    () -> testTypeService.createTestType(null));
            AppException blankName = assertThrows(AppException.class,
                    () -> testTypeService.createTestType(CreateTestTypeRequest.builder()
                            .testTypeName("  ").build()));

            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, missingRequest.getErrorCode());
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, blankName.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Name over 150 characters or invalid duration returns value error")
        void createTestType_invalidValues_throwsInvalidParameterValue() {
            AppException longName = assertThrows(AppException.class,
                    () -> testTypeService.createTestType(CreateTestTypeRequest.builder()
                            .testTypeName("x".repeat(151)).build()));
            AppException negativeDuration = assertThrows(AppException.class,
                    () -> testTypeService.createTestType(CreateTestTypeRequest.builder()
                            .testTypeName("Cold test")
                            .standardDuration(new BigDecimal("-0.01"))
                            .build()));
            AppException durationOverflow = assertThrows(AppException.class,
                    () -> testTypeService.createTestType(CreateTestTypeRequest.builder()
                            .testTypeName("Cold test")
                            .standardDuration(new BigDecimal("100000000"))
                            .build()));

            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, longName.getErrorCode());
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, negativeDuration.getErrorCode());
            assertEquals(ErrorCode.INVALID_PARAMETER_VALUE, durationOverflow.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Existing trimmed name returns duplicate-name conflict")
        void createTestType_duplicateName_throwsConflict() {
            when(testTypeRepository.existsByTestName("Skin writing")).thenReturn(true);

            AppException exception = assertThrows(AppException.class,
                    () -> testTypeService.createTestType(CreateTestTypeRequest.builder()
                            .testTypeName(" Skin writing ").build()));

            assertEquals(ErrorCode.TEST_TYPE_ALREADY_EXISTS, exception.getErrorCode());
        }

        @Test
        @DisplayName("[Exception Path] Concurrent duplicate insert maps the unique constraint to conflict")
        void createTestType_concurrentDuplicate_throwsConflict() {
            when(testTypeRepository.existsByTestName("Pressure test")).thenReturn(false);
            when(testTypeRepository.saveAndFlush(any(ProvocationTestType.class)))
                    .thenThrow(new DataIntegrityViolationException(
                            "duplicate key violates uq_loai_nghiem_phap_ten"));

            AppException exception = assertThrows(AppException.class,
                    () -> testTypeService.createTestType(CreateTestTypeRequest.builder()
                            .testTypeName("Pressure test").build()));

            assertEquals(ErrorCode.TEST_TYPE_ALREADY_EXISTS, exception.getErrorCode());
        }
    }

    @Nested
    @DisplayName("TEST_TYPE_LIST")
    class ListTestTypesTests {

        @Test
        @DisplayName("[Happy Path] Returns test types in repository ID order")
        void getTestTypes_catalogHasEntries_returnsMappedList() {
            when(testTypeRepository.findAllByOrderByProvocationTestIdAsc()).thenReturn(List.of(
                    ProvocationTestType.builder().provocationTestId(1L).testName("Skin writing")
                            .standardDuration(new BigDecimal("0.75")).build(),
                    ProvocationTestType.builder().provocationTestId(9L).testName("Cold test").build()));

            List<TestTypeResponse> response = testTypeService.getTestTypes();

            assertEquals(2, response.size());
            assertEquals(1L, response.get(0).getTestTypeId());
            assertEquals("Skin writing", response.get(0).getTestTypeName());
            assertEquals(new BigDecimal("0.75"), response.get(0).getStandardDuration());
            assertEquals(9L, response.get(1).getTestTypeId());
        }

        @Test
        @DisplayName("[Alternate Path] Empty catalog returns an empty list")
        void getTestTypes_catalogIsEmpty_returnsEmptyList() {
            when(testTypeRepository.findAllByOrderByProvocationTestIdAsc()).thenReturn(List.of());

            assertTrue(testTypeService.getTestTypes().isEmpty());
        }
    }

    @Nested
    @DisplayName("TEST_TYPE_GET")
    class GetTestTypeTests {

        @Test
        @DisplayName("[Happy Path] Existing ID returns the mapped test type")
        void getTestType_existingId_returnsMappedResponse() {
            when(testTypeRepository.findById(3L)).thenReturn(Optional.of(
                    ProvocationTestType.builder().provocationTestId(3L).testName("Cold test")
                            .implementationMethod("Cold exposure").build()));

            TestTypeResponse response = testTypeService.getTestType(3L);

            assertEquals(3L, response.getTestTypeId());
            assertEquals("Cold test", response.getTestTypeName());
            assertEquals("Cold exposure", response.getProcedureMethod());
            assertNull(response.getStandardDuration());
        }

        @Test
        @DisplayName("[Unhappy Path] Unknown ID throws test-type not-found error")
        void getTestType_unknownId_throwsNotFound() {
            when(testTypeRepository.findById(99L)).thenReturn(Optional.empty());

            AppException exception = assertThrows(AppException.class,
                    () -> testTypeService.getTestType(99L));

            assertEquals(ErrorCode.TEST_TYPE_NOT_FOUND, exception.getErrorCode());
        }
    }

    @Nested
    @DisplayName("TEST_TYPE_UPDATE")
    class UpdateTestTypeTests {

        @Test
        @DisplayName("[Happy Path] Updates name and optional fields while retaining internal classification")
        void updateTestType_validRequest_updatesEntityAndReturnsResponse() {
            ProvocationTestType existing = testTypeEntity(1L, "Skin writing", true);
            when(testTypeRepository.findById(1L)).thenReturn(Optional.of(existing));
            when(testTypeRepository.existsByTestNameAndProvocationTestIdNot("Skin writing v2", 1L))
                    .thenReturn(false);
            when(testTypeRepository.saveAndFlush(any(ProvocationTestType.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            TestTypeResponse response = testTypeService.updateTestType(1L, UpdateTestTypeRequest.builder()
                    .testTypeName("Skin writing v2")
                    .procedureMethod("Fric test")
                    .standardDuration(new BigDecimal("10.25"))
                    .build());

            assertEquals("Skin writing v2", response.getTestTypeName());
            assertEquals("Fric test", response.getProcedureMethod());
            assertEquals(new BigDecimal("10.25"), response.getStandardDuration());
            assertTrue(existing.getOtherCause());
        }

        @Test
        @DisplayName("[Unhappy Path] Missing request or name returns required-parameter error")
        void updateTestType_missingRequestOrName_throwsRequiredParameter() {
            when(testTypeRepository.findById(1L)).thenReturn(Optional.of(testTypeEntity(1L, "Skin writing", false)));

            AppException missingRequest = assertThrows(AppException.class,
                    () -> testTypeService.updateTestType(1L, null));
            AppException missingName = assertThrows(AppException.class,
                    () -> testTypeService.updateTestType(1L, UpdateTestTypeRequest.builder().build()));

            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, missingRequest.getErrorCode());
            assertEquals(ErrorCode.MISSING_REQUIRED_PARAMETER, missingName.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Duplicate name excluding current ID throws conflict")
        void updateTestType_duplicateName_throwsConflict() {
            when(testTypeRepository.findById(1L)).thenReturn(Optional.of(testTypeEntity(1L, "Old name", false)));
            when(testTypeRepository.existsByTestNameAndProvocationTestIdNot("Existing name", 1L))
                    .thenReturn(true);

            AppException exception = assertThrows(AppException.class,
                    () -> testTypeService.updateTestType(1L, UpdateTestTypeRequest.builder()
                            .testTypeName("Existing name").build()));

            assertEquals(ErrorCode.TEST_TYPE_ALREADY_EXISTS, exception.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Unknown ID throws test-type not-found error")
        void updateTestType_unknownId_throwsNotFound() {
            when(testTypeRepository.findById(99L)).thenReturn(Optional.empty());

            AppException exception = assertThrows(AppException.class,
                    () -> testTypeService.updateTestType(99L, UpdateTestTypeRequest.builder()
                            .testTypeName("New name").build()));

            assertEquals(ErrorCode.TEST_TYPE_NOT_FOUND, exception.getErrorCode());
        }
    }

    @Nested
    @DisplayName("TEST_TYPE_DELETE")
    class DeleteTestTypeTests {

        @Test
        @DisplayName("[Happy Path] Deletes an unused test type")
        void deleteTestType_unusedType_deletesEntity() {
            ProvocationTestType existing = testTypeEntity(1L, "Skin writing", false);
            when(testTypeRepository.findById(1L)).thenReturn(Optional.of(existing));
            when(testResultRepository.existsByProvocationTestTypeId(1L)).thenReturn(false);

            testTypeService.deleteTestType(1L);

            verify(testTypeRepository).delete(existing);
            verify(testTypeRepository).flush();
        }

        @Test
        @DisplayName("[Unhappy Path] Referenced type is rejected and not deleted")
        void deleteTestType_typeHasResults_throwsInUse() {
            ProvocationTestType existing = testTypeEntity(1L, "Skin writing", false);
            when(testTypeRepository.findById(1L)).thenReturn(Optional.of(existing));
            when(testResultRepository.existsByProvocationTestTypeId(1L)).thenReturn(true);

            AppException exception = assertThrows(AppException.class,
                    () -> testTypeService.deleteTestType(1L));

            assertEquals(ErrorCode.TEST_TYPE_IN_USE, exception.getErrorCode());
            verify(testTypeRepository, never()).delete(any());
        }

        @Test
        @DisplayName("[Exception Path] Concurrent reference prevents deletion and maps to in-use conflict")
        void deleteTestType_referenceAddedDuringDelete_throwsInUse() {
            ProvocationTestType existing = testTypeEntity(1L, "Skin writing", false);
            when(testTypeRepository.findById(1L)).thenReturn(Optional.of(existing));
            when(testResultRepository.existsByProvocationTestTypeId(1L)).thenReturn(false);
            doThrow(new DataIntegrityViolationException("violates fk_kqnp_phanloai"))
                    .when(testTypeRepository).flush();

            AppException exception = assertThrows(AppException.class,
                    () -> testTypeService.deleteTestType(1L));

            assertEquals(ErrorCode.TEST_TYPE_IN_USE, exception.getErrorCode());
        }

        @Test
        @DisplayName("[Unhappy Path] Unknown ID throws test-type not-found error")
        void deleteTestType_unknownId_throwsNotFound() {
            when(testTypeRepository.findById(99L)).thenReturn(Optional.empty());

            AppException exception = assertThrows(AppException.class,
                    () -> testTypeService.deleteTestType(99L));

            assertEquals(ErrorCode.TEST_TYPE_NOT_FOUND, exception.getErrorCode());
        }
    }

    private ProvocationTestType testTypeEntity(Long id, String name, boolean otherCause) {
        OffsetDateTime createdAt = OffsetDateTime.now().minusDays(1);
        return ProvocationTestType.builder()
                .provocationTestId(id)
                .testName(name)
                .otherCause(otherCause)
                .createdAt(createdAt)
                .updatedAt(createdAt)
                .build();
    }
}
